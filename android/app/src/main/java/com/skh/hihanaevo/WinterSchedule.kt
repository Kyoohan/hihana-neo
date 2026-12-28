package com.skh.hihanaevo

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import com.skh.hihanaevo.Timetable.CustomDay
import com.skh.hihanaevo.Timetable.CustomItem
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/**
 * 방학 일정 한 건 — "이정환 통합과학 정규 · 매주 월 · 08:20–10:10 · 1/18~1/29" 처럼 요일마다 되풀이되는 수업·학원(2026-12-19).
 * 삼성 캘린더·iOS 캘린더의 '반복(매주, 요일 여러 개, 종료일)'과 같은 모양으로, 방학 기간 안에서만 타임라인·지금·위젯에 들어갑니다.
 */
data class VacationClass(
    val id: String,
    val title: String,
    val place: String?,
    val start: LocalTime,
    val end: LocalTime,
    /** 1 = 월 … 7 = 일. */
    val weekdays: Set<Int>,
    val from: LocalDate,
    val to: LocalDate,
    /** 장소를 네이버 지도로 찾아가는지 — 학교 안 교실이면 끕니다. 이 값이 없던 예전 일정은 꺼짐. */
    val map: Boolean = false,
) {
    fun occursOn(date: LocalDate): Boolean = !date.isBefore(from) && !date.isAfter(to) && date.dayOfWeek.value in weekdays

    /** "매주 월·수" · "매일" · "평일" — 목록 한 줄. */
    val repeatText: String
        get() = when (weekdays) {
            (1..7).toSet() -> "매일"
            (1..5).toSet() -> "평일 매일"
            setOf(6, 7) -> "주말"
            else -> "매주 " + weekdays.sorted().joinToString("·") { DAY_NAMES[it - 1] }
        }

    internal fun toJson(): JSONObject = JSONObject()
        .put("title", title)
        .put("place", place ?: JSONObject.NULL)
        .put("start", start.toString())
        .put("end", end.toString())
        .put("weekdays", JSONArray(weekdays.sorted()))
        .put("from", from.toString())
        .put("to", to.toString())
        .put("map", map)

    companion object {
        val DAY_NAMES = listOf("월", "화", "수", "목", "금", "토", "일")

        internal fun fromJson(id: String, o: JSONObject): VacationClass? = runCatching {
            val days = o.getJSONArray("weekdays")
            VacationClass(
                id = id,
                title = o.getString("title"),
                place = o.optString("place").takeIf { it.isNotEmpty() && it != "null" },
                start = LocalTime.parse(o.getString("start")),
                end = LocalTime.parse(o.getString("end")),
                weekdays = (0 until days.length()).map { days.getInt(it) }.filter { it in 1..7 }.toSet(),
                from = LocalDate.parse(o.getString("from")),
                to = LocalDate.parse(o.getString("to")),
                map = o.optBoolean("map"),
            )
        }.getOrNull()
    }
}

/** 겨울방학 잔류 — 겨울방과후학교 1기(1/18~1/29)·2기(2/1~2/16) 중 어디에 남는지. 1기만·2기만도 신청할 수 있습니다(포털 공지 4236). */
enum class WinterStay(val key: String, val label: String) {
    NONE("none", "잔류 안 함"),
    FIRST("first", "1기만"),
    SECOND("second", "2기만"),
    BOTH("both", "1·2기 모두");

    companion object {
        fun of(key: String?): WinterStay? = entries.firstOrNull { it.key == key }
    }
}

/**
 * 기말고사 뒤부터 개학까지의 날짜별 일과(2026-12-19). 앱이 [Timetable.installCustomDays] 로 넘기면 그날은 2학기 시간표 대신 이것을 씁니다.
 *
 * - 단축 수업(12/28~1/11, 1·2학년): 학교 배부 「2026년 12월 말~2027년 1월 초 일정 운영(2026.12.01. 기준)」 표 그대로. 교시는 30분
 *   (1교시 08:20~08:50 … 7교시 13:10~13:40), 수업 칸은 그 요일 시간표의 같은 교시 과목(1/5 는 '금요일 시간표 적용'이라 금요일 과목).
 *   오후는 봉사활동·학술제·특강 같은 행사, 10·11교시 자습은 평소 0타임 자리, 면학1 은 평소 1타임 자리. 표에 없는 면학 2타임(21:30)과
 *   아침시간은 평소 일과대로 넣었습니다(추측). 귀가(12/31·1/8)·방학식(1/11) 뒤는 비웁니다.
 * - 방학(1/12~3/1): 잔류하는 기간은 「2026학년도 겨울방과후학교 운영 계획」의 평일·주말 일과표 — 방과후 1~7교시 칸마다 '자습'을
 *   두고 직접 넣은 방과후 수업·방학 일정이 겹치는 칸을 대신합니다. 입소일·퇴소일·설 연휴·주말 귀가는 [stayBase]. 잔류하지 않는
 *   날은 직접 넣은 방학 일정만(없으면 하루가 빔).
 */
object WinterPlan {
    val shortTermStart: LocalDate = LocalDate.of(2026, 12, 28)
    val vacationStart: LocalDate = SemesterCalendar.winterBreakCeremony.plusDays(1)
    val vacationEnd: LocalDate = SemesterCalendar.nextTermStart.minusDays(1)
    val stayFirst: ClosedRange<LocalDate> = LocalDate.of(2027, 1, 18)..LocalDate.of(2027, 1, 29)
    val staySecond: ClosedRange<LocalDate> = LocalDate.of(2027, 2, 1)..LocalDate.of(2027, 2, 16)

    /** 학교 잔류 신청(하이하나 설문) 마감 — 2026-12-18 공지: 12/18~12/27, 정정 없음. */
    val stayApplyEnd: LocalDate = LocalDate.of(2026, 12, 27)

    /** 잔류를 묻는 기간 — 기말고사가 끝난 뒤(오늘)부터 2기가 끝날 때까지. 그 뒤엔 물을 까닭이 없습니다. */
    fun asksStay(today: LocalDate): Boolean = !today.isAfter(staySecond.endInclusive)

    /** 방학 일정을 넣을 수 있는 기간 — 방학 화면의 날짜 고르기 범위. */
    fun inVacation(date: LocalDate): Boolean = !date.isBefore(vacationStart) && !date.isAfter(vacationEnd)

    private fun hm(h: Int, m: Int) = h * 60 + m

    // ---------- 단축 수업 (12/28 ~ 1/11) ----------

    /** 단축 수업 교시 시각 — 일정 운영표 왼쪽 칸. */
    private val shortPeriods: Map<Int, Pair<Int, Int>> = mapOf(
        1 to (hm(8, 20) to hm(8, 50)), 2 to (hm(9, 0) to hm(9, 30)), 3 to (hm(9, 40) to hm(10, 10)),
        4 to (hm(10, 20) to hm(10, 50)), 5 to (hm(11, 0) to hm(11, 30)), 6 to (hm(11, 40) to hm(12, 10)),
        7 to (hm(13, 10) to hm(13, 40)), 8 to (hm(14, 0) to hm(14, 50)), 9 to (hm(15, 0) to hm(15, 50)),
        10 to (hm(16, 0) to hm(16, 50)), 11 to (hm(17, 0) to hm(17, 50)),
    )

    private fun span(periods: IntRange) = shortPeriods.getValue(periods.first).first to shortPeriods.getValue(periods.last).second

    private fun periodsLabel(periods: IntRange) = if (periods.first == periods.last) "${periods.first}교시" else "${periods.first}–${periods.last}교시"

    /** 행사 — 상태 줄은 "8–9교시", 제목은 행사 이름. */
    private fun event(periods: IntRange, title: String) = span(periods).let { (s, e) -> CustomItem.Event(s, e, title, label = periodsLabel(periods)) }

    /** 수업 칸 — [weekday] 요일 시간표의 같은 교시 과목. */
    private fun lessons(periods: IntRange, weekday: Int) = periods.map { p ->
        shortPeriods.getValue(p).let { (s, e) -> CustomItem.Period(s, e, p, weekday) }
    }

    /** 10·11교시 자습 — 평소 0타임 자리(신청한 면학 장소)로. 한 교시만이면 그 교시 시각만. */
    private fun selfStudy(periods: IntRange) = span(periods).let { (s, e) ->
        CustomItem.Study(StudySession("면학 0타임", s, e), PlanSlot.weekday0)
    }

    private val morning = listOf(
        CustomItem.Rest(hm(6, 50), hm(8, 0), "아침시간", Accent.BREAKFAST),
        CustomItem.Rest(hm(8, 0), hm(8, 20), "등교 및 조회", Accent.LESSON),
    )
    private val shortLunch = CustomItem.Rest(hm(12, 10), hm(13, 10), "점심시간", Accent.LUNCH)
    private val shortDinner = CustomItem.Rest(hm(17, 50), hm(19, 0), "저녁시간", Accent.DINNER)

    /** 저녁 뒤 — 면학1(19:00~21:00, 표의 마지막 줄)과 평소의 간식·2타임. [night] 가 행사면 1타임 자리에 그 행사. */
    private fun evening(night: CustomItem? = null) = listOf(
        shortDinner,
        night ?: CustomItem.Study(Timetable.Sessions.weekday1, PlanSlot.weekday1),
        CustomItem.Rest(hm(21, 0), hm(21, 30), "간식시간", Accent.SNACK),
        CustomItem.Study(Timetable.Sessions.weekday2, PlanSlot.weekday2),
    )

    private val nightStudy = Timetable.Sessions.weekday1

    /** 1학년과 2학년의 날짜별 일과 — 일정 운영표 그대로. 3학년은 표에 없어 넣지 않습니다. */
    private fun shortTerm(date: LocalDate, grade: Int): List<CustomItem>? {
        if (grade !in 1..2) return null
        val one = grade == 1
        val mon = 1; val tue = 2; val wed = 3; val thu = 4; val fri = 5
        fun d(m: Int, day: Int) = LocalDate.of(if (m == 12) 2026 else 2027, m, day)
        return when (date) {
            d(12, 28) -> morning + listOf(
                CustomItem.Event(hm(8, 20), hm(12, 10), "전일제 봉사활동", label = "1–6교시"),
                shortLunch,
                event(7..9, "전일제 봉사활동"),
                if (one) selfStudy(10..11) else event(10..11, "지역연계 발표회"),
            ) + evening()
            d(12, 29) -> morning + lessons(1..6, tue) + shortLunch + lessons(7..7, tue) + listOf(
                event(8..9, "학급특색활동 (자율자치연계)"),
                CustomItem.Event(hm(16, 0), hm(17, 50), "주한외국공관 특강", label = "자습"),
            ) + evening()
            d(12, 30) -> morning + listOf(
                CustomItem.Event(hm(8, 20), hm(12, 10), "학술제", label = "1–6교시"),
                shortLunch,
                event(7..9, "학술제"),
                selfStudy(10..11),
            ) + evening()
            d(12, 31) -> morning + lessons(1..6, thu) + shortLunch + lessons(7..7, thu) + listOf(
                CustomItem.Event(hm(14, 0), hm(15, 50), "기말고사 성적확인 및 이의신청", label = "8–9교시"),
                CustomItem.Event(hm(15, 50), hm(16, 0), "담임시간"),
            )
            d(1, 4) -> morning + lessons(1..6, mon) + shortLunch + lessons(7..7, mon) + (
                if (one) listOf(event(8..9, "학년특색활동 (진로연계)"), event(10..10, "학교폭력 예방교육"), selfStudy(11..11))
                else listOf(event(8..9, "학년특색활동 (지역연계)"), selfStudy(10..10), event(11..11, "학교폭력 예방교육"))
            ) + evening(CustomItem.Event(nightStudy.start, nightStudy.end, "경제·법 경시대회", label = "자습"))
            // 1/5(화)는 수업요일 균형을 위해 금요일 시간표(포털 공지 4177).
            d(1, 5) -> morning + lessons(1..6, fri) + shortLunch + lessons(7..7, fri) + listOf(
                event(8..9, "진로특강 (학생특강)"),
                selfStudy(10..11),
            ) + evening()
            d(1, 6) -> morning + lessons(1..6, wed) + shortLunch + listOf(
                event(7..7, "학급특색활동"),
                CustomItem.Event(hm(14, 0), hm(17, 50), "진로특강 (명사특강) 및 기타 활동", label = "8–11교시"),
            ) + evening(CustomItem.Event(nightStudy.start, nightStudy.end, "정기연주회", label = "자습"))
            d(1, 7) -> morning + lessons(1..6, thu) + shortLunch + lessons(7..7, thu) + listOf(
                event(8..9, "학생자치대토론회"),
                selfStudy(10..11),
            ) + evening(CustomItem.Event(nightStudy.start, nightStudy.end, "면학실 및 홈베이스 정리", label = "면학1"))
            d(1, 8) -> morning + lessons(1..6, fri) + shortLunch + lessons(7..7, fri) + listOf(
                event(8..9, "진학설명회 (학생 및 학부모 대상)"),
            )
            d(1, 11) -> morning + listOf(
                CustomItem.Event(hm(8, 20), hm(8, 50), "담임시간"),
                CustomItem.Event(hm(9, 0), hm(10, 10), "방학식 (아트센터)", label = "2–3교시"),
            )
            else -> null
        }
    }

    // ---------- 방학 (1/12 ~ 3/1) ----------
    //
    // 잔류 일과는 학교 배부 「2026학년도 겨울방과후학교 운영 계획」(2026-12-18 공지) 그대로:
    // 1기 1/17(일) 입소 · 1/18~1/29, 2기 1/31(일) 입소 · 2/1~2/16, 2/5(금) 설 연휴 귀가 · 2/9(화) 귀교, 간식 없음.

    private fun d27(m: Int, day: Int) = LocalDate.of(2027, m, day)

    /** 입소일(일요일 밤 21:00 입소식) — 1기 1/17, 2기 1/31. */
    val firstEntry: LocalDate = d27(1, 17)
    val secondEntry: LocalDate = d27(1, 31)

    /** 조식·중식만 하고 떠나는 날 — 1기 퇴소 1/29, 설 연휴 귀가 2/5, 2기 퇴소 2/16. */
    private val leaveDays = mapOf(d27(1, 29) to "퇴소", d27(2, 5) to "설 연휴 귀가", d27(2, 16) to "퇴소")

    /** 설 연휴 의무 귀가(2/6~2/8)와 귀교일 2/9(화, 대체공휴일) — 학교 일과 없음, 2/9 밤에 귀교. */
    private val lunarHome: ClosedRange<LocalDate> = d27(2, 6)..d27(2, 9)
    private val lunarReturn = d27(2, 9)

    /** 방과후 시간표(방학 중, 오전 50분·오후 70분) — 잔류 평일의 낮 칸. */
    private val afterSchool: Map<Int, Pair<Int, Int>> = mapOf(
        1 to (hm(8, 20) to hm(9, 10)), 2 to (hm(9, 20) to hm(10, 10)), 3 to (hm(10, 20) to hm(11, 10)),
        4 to (hm(11, 20) to hm(12, 10)), 5 to (hm(13, 30) to hm(14, 40)), 6 to (hm(14, 50) to hm(16, 0)),
        7 to (hm(16, 10) to hm(17, 20)),
    )

    /** 방학 일정 편집 화면의 '방과후 교시' 단추 — 몇 교시를 고르면 그 시각이 채워집니다. */
    fun afterSchoolTime(period: Int): Pair<LocalTime, LocalTime>? = afterSchool[period]?.let { (s, e) ->
        LocalTime.of(s / 60, s % 60) to LocalTime.of(e / 60, e % 60)
    }

    val afterSchoolPeriods: List<Int> get() = afterSchool.keys.sorted()

    private fun study(start: Int, end: Int, name: String) = CustomItem.Rest(start, end, name, Accent.STUDY)

    /** 저녁 뒤 — 방학 4타임(19:00~21:00), 휴식, 방학 5타임(21:30~23:10). 평일·주말 같음. */
    private val stayNight = listOf(
        study(hm(19, 0), hm(21, 0), "방학 4타임 자습"),
        CustomItem.Rest(hm(21, 0), hm(21, 30), "휴식 시간", Accent.BREAK_TIME),
        study(hm(21, 30), hm(23, 10), "방학 5타임 자습"),
    )

    /**
     * 잔류 평일 — 평일 일과표. 방과후 1~7교시 칸은 '자습'(면학실·도서관)이고, 내가 넣은 방과후 수업이 그 칸을 대신합니다.
     * 7교시 방과후는 17:20 에 끝나고 17:50 까지 면학실(방학 3타임 나머지).
     */
    private fun stayWeekday(): List<CustomItem> = listOf(
        CustomItem.Rest(hm(7, 0), hm(7, 55), "아침 식사", Accent.BREAKFAST),
        CustomItem.Event(hm(8, 0), hm(8, 5), "출석체크 및 조회", place = "지정석"),
    ) + afterSchool.toSortedMap().filterKeys { it <= 4 }.map { (p, t) -> study(t.first, t.second, "${p}교시 자습") } + listOf(
        CustomItem.Rest(hm(12, 10), hm(13, 20), "점심 식사", Accent.LUNCH),
        CustomItem.Event(hm(13, 20), hm(13, 25), "출석체크 및 공지사항", place = "지정석"),
    ) + afterSchool.toSortedMap().filterKeys { it >= 5 }.map { (p, t) -> study(t.first, t.second, "${p}교시 자습") } + listOf(
        study(hm(17, 20), hm(17, 50), "방학 3타임 자습"),
        CustomItem.Rest(hm(17, 50), hm(18, 50), "저녁 식사", Accent.DINNER),
    ) + stayNight

    /** 잔류 주말 — 주말 일과표. 오전은 자유 시간(방학 1타임). */
    private fun stayWeekend(): List<CustomItem> = listOf(
        CustomItem.Rest(hm(7, 30), hm(8, 20), "아침 식사", Accent.BREAKFAST),
        CustomItem.Rest(hm(8, 20), hm(12, 10), "자유 시간 (방학 1타임)", Accent.IDLE),
        CustomItem.Rest(hm(12, 10), hm(13, 30), "점심 식사", Accent.LUNCH),
        study(hm(13, 30), hm(16, 0), "방학 2타임 자습"),
        CustomItem.Rest(hm(16, 0), hm(16, 10), "휴식 시간", Accent.BREAK_TIME),
        study(hm(16, 10), hm(17, 50), "방학 3타임 자습"),
        CustomItem.Rest(hm(17, 50), hm(18, 50), "저녁 식사", Accent.DINNER),
    ) + stayNight

    private val entryCeremony = CustomItem.Event(hm(21, 0), hm(21, 30), "입소식", place = "시청각실")

    /** 귀교(일 19~21시, 석식 없음) 뒤 5타임 — 주말 귀가에서 돌아오는 일요일, 설 연휴 뒤 2/9. */
    private val comeBack = listOf(
        CustomItem.Event(hm(19, 0), hm(21, 0), "귀교", label = "귀교"),
        study(hm(21, 30), hm(23, 10), "방학 5타임 자습"),
    )

    private fun over(base: List<CustomItem>, mine: List<CustomItem>): List<CustomItem> =
        base.filter { item -> mine.none { it.start < item.end && item.start < it.end } } + mine

    private fun classItem(c: VacationClass) = CustomItem.Event(
        c.start.hour * 60 + c.start.minute, c.end.hour * 60 + c.end.minute, c.title, c.place, label = "방학 일정", map = c.map,
    )

    /** 잔류하는 날 학교 일과 — null 이면 학교에 없는 날(퇴소 뒤·설 연휴). [weekendHome] 이면 금 저녁에 귀가, 일 저녁 귀교. */
    private fun stayBase(stay: WinterStay?, date: LocalDate, weekendHome: Boolean, isRestDay: (LocalDate) -> Boolean): List<CustomItem>? {
        val term = when {
            date == firstEntry || date in stayFirst -> 1
            date == secondEntry || date in staySecond -> 2
            else -> return null
        }
        val mine = when (stay) {
            WinterStay.FIRST -> term == 1
            WinterStay.SECOND -> term == 2
            WinterStay.BOTH -> true
            WinterStay.NONE, null -> false
        }
        if (!mine) return null
        if (date == lunarReturn) return comeBack
        if (date in lunarHome) return null
        if (date == firstEntry || date == secondEntry) return listOf(entryCeremony)
        leaveDays[date]?.let { what ->
            // 조식·중식만(운영 계획 달력) — 저녁 전까지 수업하고 떠남(오후 방과후가 있는지는 안내에 없어 평일 일과대로, 추측).
            return stayWeekday().filter { it.end <= hm(17, 50) } + CustomItem.Event(hm(17, 50), hm(18, 0), what)
        }
        val weekend = date.dayOfWeek.value >= 6 || isRestDay(date)
        if (weekendHome) {
            when (date.dayOfWeek.value) {
                // 금요일 저녁 18~20시 석식 뒤 귀가.
                5 -> return stayWeekday().filter { it.end <= hm(18, 50) } + CustomItem.Event(hm(18, 50), hm(20, 0), "주말 귀가", label = "귀가")
                6 -> return null
                7 -> return comeBack
            }
        }
        return if (weekend) stayWeekend() else stayWeekday()
    }

    /**
     * 날짜별 일과 — [from]~[to] 안에서 단축 수업 날과 방학 날만. 학년은 그날의 학년도로 [cohort] 에서 계산합니다(단축 수업은 2026학년도:
     * 16기 2학년, 17기 1학년). [isRestDay] 는 주말·공휴일.
     */
    fun days(
        cohort: StudentCohort,
        stay: WinterStay?,
        classes: List<VacationClass>,
        from: LocalDate,
        to: LocalDate,
        weekendHome: Boolean = false,
        isRestDay: (LocalDate) -> Boolean,
    ): Map<LocalDate, CustomDay> {
        val out = linkedMapOf<LocalDate, CustomDay>()
        var date = maxOf(from, shortTermStart)
        val last = minOf(to, vacationEnd)
        while (!date.isAfter(last)) {
            val mine = classes.filter { it.occursOn(date) }.map(::classItem)
            if (date.isBefore(vacationStart)) {
                // 학교 일과(단축 수업) 위에 내 방학 일정 — 겹치는 칸은 뺍니다.
                shortTerm(date, Cohort.gradeOn(cohort.number, date))?.let { out[date] = CustomDay(over(it, mine)) }
            } else {
                val base = stayBase(stay, date, weekendHome, isRestDay)
                // 잔류 날은 학교 일과 위에 내 일정(수업을 넣은 방과후 교시는 '자습' 대신 그 수업), 집에 있는 날은 내 일정만(없으면 빈 하루).
                out[date] = if (base != null) CustomDay(over(base, mine)) else CustomDay(mine, gapName = "자유 시간")
            }
            date = date.plusDays(1)
        }
        return out
    }
}

/** 잔류 여부·방학 일정 보관 — 이 기기에만(SharedPreferences). [revision] 이 바뀌면 홈·타임라인이 다시 계산합니다. */
object WinterSchedule {
    private const val PREFS = "winter_v1"
    private const val STAY = "stay"
    private const val CLASS = "c_"
    private const val WEEKEND_HOME = "weekend_home"

    var revision by mutableIntStateOf(0)
        private set

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun stay(context: Context): WinterStay? = WinterStay.of(prefs(context).getString(STAY, null))

    suspend fun setStay(context: Context, stay: WinterStay) {
        prefs(context).edit().putString(STAY, stay.key).apply()
        changed(context)
    }

    /** 잔류 중 주말마다 귀가하는지 — 학교 사전 설문의 '주말 미잔류'(금 18~20시 귀가, 일 19~21시 귀교). */
    fun weekendHome(context: Context): Boolean = prefs(context).getBoolean(WEEKEND_HOME, false)

    suspend fun setWeekendHome(context: Context, home: Boolean) {
        prefs(context).edit().putBoolean(WEEKEND_HOME, home).apply()
        changed(context)
    }

    fun classes(context: Context): List<VacationClass> = prefs(context).all.mapNotNull { (key, value) ->
        if (!key.startsWith(CLASS)) return@mapNotNull null
        runCatching { VacationClass.fromJson(key.removePrefix(CLASS), JSONObject(value as String)) }.getOrNull()
    }.sortedWith(compareBy({ it.weekdays.minOrNull() ?: 8 }, { it.start }, { it.title }))

    suspend fun save(context: Context, item: VacationClass) {
        prefs(context).edit().putString(CLASS + item.id, item.toJson().toString()).apply()
        changed(context)
    }

    suspend fun delete(context: Context, id: String) {
        prefs(context).edit().remove(CLASS + id).apply()
        changed(context)
    }

    fun newId(): String = UUID.randomUUID().toString().take(12)

    @Volatile private var installedFor: Pair<LocalDate, StudentCohort>? = null

    /** 지금 기수·잔류·방학 일정으로 다시 계산해 [Timetable] 에 설치합니다(빠름 — 70여 일 표만 만듦). */
    suspend fun refresh(context: Context) {
        val app = context.applicationContext
        val cohort = PlanStore.cohort(app)
        val today = PlanStore.today()
        val days = WinterPlan.days(cohort, stay(app), classes(app), today.minusDays(1), WinterPlan.vacationEnd, weekendHome(app)) { Timetable.isRestDay(it) }
        Timetable.installCustomDays(days)
        installedFor = today to cohort
        revision++
    }

    /** 위젯·Now Bar 가 새 프로세스에서 떠도, 날이나 기수가 바뀌어도 맞게. */
    suspend fun ensureInstalled(context: Context) {
        if (!Timetable.customDaysInstalled() || installedFor != PlanStore.today() to PlanStore.cohort(context.applicationContext)) refresh(context)
    }

    /** 바꾼 즉시 다시 설치하고 위젯·Now Bar 도 새 일과로 — 홈·타임라인은 [revision] 으로 다시 계산합니다. */
    private suspend fun changed(context: Context) {
        val app = context.applicationContext
        refresh(app)
        runCatching { com.skh.hihanaevo.widget.HiHanaEvoWidget().updateAll(app) }
        runCatching { LiveActivity.update(app) }
    }
}
