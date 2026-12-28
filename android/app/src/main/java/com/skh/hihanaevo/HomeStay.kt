package com.skh.hihanaevo

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * 귀가 기간 — 학사일정의 "귀가(1,2,3)" · "귀교(1,2,3)" 로 날짜별 상태를 정해 [Timetable.installHomeStay] 로 넘깁니다.
 * 귀가일은 0타임(1인2기)이 끝난 17:50부터, 귀교일은 마지막 타임(21:30) 전까지, 그 사이 날은 하루 종일 일정이 없어 Now Bar·위젯이 꺼지고
 * 홈에는 귀가 안내가 뜹니다. 이름 앞이나 괄호 안 학년에 내 학년이 없으면 그 귀가·귀교는 무시합니다.
 * 같은 학사일정의 공휴일(빨간날)도 함께 [Timetable.installHolidays] 로 넘겨, 평일 공휴일에 휴일 일과가 뜨게 합니다.
 */
object HomeStaySchedule {

    /** 바뀔 때마다 올라가는 번호 — 홈 화면이 이 값으로 오늘 블록을 다시 계산합니다. */
    var revision by mutableIntStateOf(0)
        private set

    /**
     * 귀가·귀교 일정 이름 — 학년은 앞("1,2학년 귀가")이나 괄호("귀교(1,2,3)")에, 앞에 다른 말이 붙어도 되지만("수능 귀가")
     * 이름이 귀가·귀교로 끝나야 합니다("코람데오 귀가 예배" 같은 행사는 빠짐).
     * 1: 앞의 학년, 2: 귀가|귀교, 3: 괄호 안.
     */
    private val pattern = Regex("""^(?:([1-3](?:\s*[,·]\s*[1-3])*)\s*학년\s*)?.*?(귀가|귀교)\s*(?:\(([^)]*)\))?$""")

    /** 괄호 안의 학년 목록 — "1,2" · "1, 2학년" · "3학년 제외". 이 꼴이 아니면(전학년, 13시 이후 등) 학년 표기로 보지 않습니다. */
    private val gradeNote = Regex("""^([1-3](?:\s*[,·]\s*[1-3])*)\s*(?:학년)?\s*(제외)?$""")

    /**
     * 귀가·귀교가 들어 있는 학사일정 분류 — 학사(SG01…)와 학교 행사(SG02010000)만. 장소 예약(SG02020000)·감독 배정(SG03…)
     * 은 이름이 귀가로 끝나도 귀가 기간이 아닙니다.
     */
    private fun isAcademicCode(code: String) = code.startsWith("SG01") || code == "SG02010000"

    /** 지나간 귀가·귀교를 기억하는 기간 — 이보다 오래된 건 버립니다. */
    private const val HISTORY_DAYS = 45L
    private const val HISTORY_CACHE = "homestay_history"

    /** 위젯·Now Bar 가 새 프로세스에서 떠도 귀가 기간이 반영되게, 아직 없으면 캐시에서 설치합니다. */
    suspend fun ensureInstalled(context: Context) {
        if (!Timetable.homeStayInstalled()) refresh(context)
    }

    /** 캐시된 학사일정과 지금 학년으로 다시 계산합니다. 바뀌었으면 true. */
    suspend fun refresh(context: Context): Boolean = install(
        context,
        HanaAcademicRepository.cachedSchedule(context),
        PlanStore.cohort(context),
    )

    @Volatile private var installed: Map<LocalDate, Timetable.HomeStay>? = null

    @Volatile private var installedHolidays: Map<LocalDate, String>? = null

    suspend fun install(context: Context, entries: List<HanaScheduleEntry>, cohort: StudentCohort): Boolean {
        // 포털 학사일정의 귀가·귀교에 학교 배부 학사 달력([SemesterCalendar])의 귀가·귀교를 더합니다 — 포털에서 귀가일이 빠져도 잡히게.
        // 그리고 운영 쪽에서 서버에 올린 보정([HomeStayRemote]) — 더하기는 합집합에, 빼기는 계산 직전에 그날 그 종류를 지웁니다.
        val fixes = HomeStayRemote.fixes(context)
        val marks = withFixes(withCalendar(rememberMarks(context, entries)), fixes)
        val map = compute(marks, cohort, fixes.filter { it.remove })
        // 공휴일(학사일정 빨간날)도 같은 학사일정에서 — 평일이라도 휴일 일과(1~4타임)로 바뀝니다.
        val holidays = entries.filter { it.code == HOLIDAY_CODE }.associate { it.date to it.name.trim() }
        if (map == installed && holidays == installedHolidays && Timetable.homeStayInstalled()) return false
        installed = map
        installedHolidays = holidays
        Timetable.installHomeStay(map)
        Timetable.installHolidays(holidays)
        revision++
        return true
    }

    /** 학사일정의 공휴일 분류 코드 — 학사 탭이 빨간색으로 칠하는 일정. */
    private const val HOLIDAY_CODE = "SG01020000"

    /** 귀가·귀교 한 건 — 날짜, 종류, 해당 학년(빈 목록이면 모든 학년). */
    internal data class Mark(val date: LocalDate, val leave: Boolean, val grades: Set<Int>, val name: String)

    /**
     * 학사 달력에 하드코딩한 귀가·귀교를 더한 목록(합집합). 같은 날 같은 종류가 겹쳐도 [compute] 가 날짜로 모으므로 한 번만 셉니다.
     * (2026-12-05 제보: 아이폰·아이패드에서 12/4~12/6 귀가가 안 잡힘 — 원인은 확정 못 했고, 이 보강으로 포털과 상관없이 잡힙니다.)
     */
    internal fun withCalendar(marks: List<Mark>): List<Mark> = marks + SemesterCalendar.homeStayMarks

    /** 서버 보정의 '더하기'를 귀가·귀교 한 줄로 덧붙입니다(빼기는 [compute] 가 처리). */
    internal fun withFixes(marks: List<Mark>, fixes: List<HomeStayRemote.Fix>): List<Mark> =
        marks + fixes.filter { !it.remove }.map { Mark(it.date, it.leave, it.grades, if (it.leave) "귀가(보정)" else "귀교(보정)") }

    /** 학사일정 한 줄이 귀가·귀교면 그 뜻을, 아니면 null. */
    internal fun parse(entry: HanaScheduleEntry): Mark? {
        if (!isAcademicCode(entry.code)) return null
        // 전각 괄호·쉼표 같은 글자도 보통 글자로 맞춘 뒤 읽습니다.
        val name = java.text.Normalizer.normalize(entry.name, java.text.Normalizer.Form.NFKC).trim()
        val match = pattern.matchEntire(name) ?: return null
        val prefix = match.groupValues[1].filter { it.isDigit() }.map { it.digitToInt() }.toSet()
        val note = gradeNote.matchEntire(match.groupValues[3].trim())
        val noteGrades = note?.groupValues?.get(1)?.filter { it.isDigit() }?.map { it.digitToInt() }?.toSet().orEmpty()
        val grades = when {
            noteGrades.isNotEmpty() && note?.groupValues?.get(2)?.isNotEmpty() == true -> (1..3).toSet() - noteGrades
            noteGrades.isNotEmpty() -> noteGrades
            else -> prefix
        }
        return Mark(entry.date, match.groupValues[2] == "귀가", grades, name)
    }

    /**
     * 받아 둔 학사일정의 귀가·귀교에, 전에 받았던 지나간 귀가·귀교를 더합니다. 학사일정은 어제부터만 받아서 귀가 기간
     * 한가운데에 받으면 귀가일이 빠지는데, 그때도 기억해 둔 귀가일로 짝을 맞춥니다(예전엔 귀교 열흘 전부터 추정해 비웠다가
     * 평일을 귀가로 띄웠습니다). 기억은 이번에 받은 범위보다 앞선 날짜만 쓰고, 범위 안은 새로 받은 일정만 믿습니다 —
     * 학교가 지운 귀가가 남지 않게.
     */
    private suspend fun rememberMarks(context: Context, entries: List<HanaScheduleEntry>): List<Mark> {
        val stored = runCatching { PlanStore.cachedJson(context, HISTORY_CACHE)?.value?.let(::decodeHistory) }.getOrNull().orEmpty()
        val merged = mergeHistory(stored, entries, PlanStore.today())
        if (merged != stored) runCatching { PlanStore.writeCachedJson(context, HISTORY_CACHE, encodeHistory(merged)) }
        return merged.mapNotNull(::parse)
    }

    /** [rememberMarks] 의 계산 부분 — 기억할 귀가·귀교 학사일정 줄. */
    internal fun mergeHistory(stored: List<HanaScheduleEntry>, entries: List<HanaScheduleEntry>, today: LocalDate): List<HanaScheduleEntry> {
        val fresh = entries.filter { parse(it) != null }
        val rangeStart = entries.minOfOrNull { it.date }
        val keepFrom = today.minusDays(HISTORY_DAYS)
        val older = stored.filter { rangeStart == null || it.date.isBefore(rangeStart) }
        return (older + fresh)
            .filter { !it.date.isBefore(keepFrom) }
            .distinctBy { it.date to it.name }
            .sortedWith(compareBy({ it.date }, { it.name }))
    }

    private fun encodeHistory(rows: List<HanaScheduleEntry>): String = org.json.JSONArray().apply {
        rows.forEach { put(org.json.JSONObject().put("date", it.date.toString()).put("name", it.name).put("code", it.code)) }
    }.toString()

    private fun decodeHistory(json: String): List<HanaScheduleEntry> {
        val array = org.json.JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            HanaScheduleEntry(
                code = o.getString("code"),
                name = o.getString("name"),
                place = null,
                startTime = null,
                endTime = null,
                allDay = true,
                date = LocalDate.parse(o.getString("date")),
            )
        }
    }

    /**
     * 날짜별 귀가 상태. 귀교마다 그 앞(직전 귀교 뒤)의 가장 가까운 귀가와 짝을 지어 귀가일·사이 날·귀교일을 표시합니다.
     * 짝이 없으면 아는 날만 — 귀가만 있으면 귀가일만, 귀교만 있으면 귀교일만 — 표시하고 그 앞뒤를 추정해 비우지 않습니다.
     * [removals] — 관리자 보정의 '빼기': 그날 그 종류(귀가·귀교)를 내 학년에서 무시합니다(포털·학사 달력·보정 더하기 모두).
     */
    internal fun compute(marks: List<Mark>, grade: Int, removals: List<HomeStayRemote.Fix> = emptyList()): Map<LocalDate, Timetable.HomeStay> =
        compute(marks, { grade }, removals)

    /** 기수로 — 귀가·귀교마다 그날의 내 학년으로 견줍니다(2월 귀가의 '2학년'과 3월 귀가의 '3학년'이 같은 16기). */
    internal fun compute(marks: List<Mark>, cohort: StudentCohort, removals: List<HomeStayRemote.Fix> = emptyList()): Map<LocalDate, Timetable.HomeStay> =
        compute(marks, cohort::gradeOn, removals)

    private fun compute(marks: List<Mark>, gradeOn: (LocalDate) -> Int, removals: List<HomeStayRemote.Fix>): Map<LocalDate, Timetable.HomeStay> {
        val dropped = removals.filter { it.grades.isEmpty() || gradeOn(it.date) in it.grades }.map { it.date to it.leave }.toSet()
        val mine = marks.filter { (it.grades.isEmpty() || gradeOn(it.date) in it.grades) && (it.date to it.leave) !in dropped }
        val leaves = java.util.TreeSet(mine.filter { it.leave }.map { it.date })
        val returns = java.util.TreeSet(mine.filter { !it.leave }.map { it.date })
        val map = mutableMapOf<LocalDate, Timetable.HomeStay>()
        for (leave in leaves) map[leave] = Timetable.HomeStay.LEAVE
        for (back in returns) {
            val previousReturn = returns.lower(back)
            val leave = leaves.lower(back)?.takeIf { previousReturn == null || it.isAfter(previousReturn) }
            if (leave != null) {
                var day = leave.plusDays(1)
                while (day.isBefore(back)) {
                    map[day] = Timetable.HomeStay.AWAY
                    day = day.plusDays(1)
                }
            }
            map[back] = Timetable.HomeStay.RETURN
        }
        return map
    }
}

/** 홈 '지금' 카드·위젯에 띄우는 귀가 안내 — [shortDetail] 은 위젯 한 줄용. */
data class HomeStayNotice(val title: String, val detail: String, val shortDetail: String)

/** 지금 일정이 비어 있는 귀가 기간이면 안내를, 아니면 null — 귀가일은 17:50(휴일 13:30)부터, 귀교일은 귀교 시각(밤 9시) 전까지만. */
fun homeStayNotice(today: LocalDate, now: LocalDateTime): HomeStayNotice? {
    val stay = Timetable.homeStay(today) ?: return null
    val minutes = if (now.toLocalDate() == today) now.hour * 60 + now.minute else 0
    // 귀교는 날짜만 알립니다 — 돌아오는 시각은 학생마다 달라 시간은 적지 않습니다.
    return when (stay) {
        Timetable.HomeStay.RETURN -> {
            if (minutes >= Timetable.homeReturnAt(today)) null
            else HomeStayNotice("조심히 돌아오세요", "오늘 귀교", "오늘 귀교")
        }
        Timetable.HomeStay.LEAVE, Timetable.HomeStay.AWAY -> {
            if (stay == Timetable.HomeStay.LEAVE && minutes < Timetable.homeLeaveAt(today)) return null
            // 시험 날이면 '지금'은 시험 일과로 — 타임라인([Timetable] 귀가 중 처리)과 같게(2026-12-05).
            if (stay == Timetable.HomeStay.AWAY && Timetable.examDay(today) != null) return null
            // 방학 일정이 있는 날은 첫 일정부터 마지막 일정이 끝날 때까지 '지금'에 그 일정을 — 그 밖의 시간만 귀가 안내(2026-12-19).
            Timetable.customDay(today)?.items?.takeIf { it.isNotEmpty() }?.let { items ->
                if (minutes >= items.minOf { it.start } && minutes < items.maxOf { it.end }) return null
            }
            val back = Timetable.nextHomeReturn(today.plusDays(1))
            if (back == null) {
                HomeStayNotice("편안한 귀가 보내세요", "귀교하면 일정이 다시 표시됩니다", "귀가 기간")
            } else {
                val day = back.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN)
                HomeStayNotice(
                    "편안한 귀가 보내세요",
                    "${back.monthValue}월 ${back.dayOfMonth}일($day) 귀교",
                    "${back.monthValue}/${back.dayOfMonth}($day) 귀교",
                )
            }
        }
    }
}

/**
 * 귀가 기간 '지금' 카드·위젯에 안내 문구 아래로 붙이는 정보 — 크게 보이는 서울 날씨 두 칸(지금 · 귀교 밤 9시)과,
 * 그 아래 귀교 후 첫 일정·귀교 뒤 2주 안의 시험. 귀가·귀교일에는 석식이 없어 급식은 넣지 않습니다. 없는 칸은 null.
 */
data class HomeStayExtras(
    /** 지금 서울 날씨. */
    val weatherNow: WeatherTile?,
    /** 귀교일 밤 9시(귀교 시각) 서울 날씨 — 예보 범위 밖이면 null. */
    val weatherBack: WeatherTile?,
    /** 귀교 후 첫 일정 — "면학 4타임 · 6층 몰입형G G16" 과 시작 시각 "21:30". */
    val firstPlan: Pair<String, String>?,
    /** 다가오는 시험 이름과 오늘 기준 남은 날. */
    val exam: Pair<String, Long>?,
    /** 귀교 시각(귀교일 밤 9시) — 날씨 칸을 누르면 여는 시간별 날씨가 여기까지. 모르면 null. */
    val backAt: LocalDateTime? = null,
) {
    val isEmpty: Boolean get() = weatherNow == null && weatherBack == null && firstPlan == null && exam == null
}

/** 날씨 한 칸 — [label] "지금 서울", [temp] "17°", [desc] "맑음 · 25° / 13°", [tip] "15시부터 비" · "우산 챙기세요". */
data class WeatherTile(
    val label: String,
    val icon: Int,
    val temp: String?,
    val desc: String,
    val tip: String?,
)

/** [homeStayNotice] 가 뜨는 때에만 값을 줍니다(귀교일은 밤 9시까지). 날씨·학사일정은 캐시만 읽어 바로 그립니다. */
suspend fun homeStayExtras(context: Context, today: LocalDate, now: LocalDateTime): HomeStayExtras? {
    homeStayNotice(today, now) ?: return null
    val stay = Timetable.homeStay(today) ?: return null
    val back = if (stay == Timetable.HomeStay.RETURN) today else Timetable.nextHomeReturn(today.plusDays(1))
    return buildHomeStayExtras(context, today, back, now)
}

/**
 * Dev 탭 미리보기 — 지금 받은 날씨로 귀가일·귀가 중·귀교일 화면을 미리 봅니다.
 * 귀교일은 귀가일이면 이틀 뒤, 귀가 중이면 내일, 귀교일이면 오늘로 둡니다.
 */
suspend fun previewHomeStayExtras(context: Context, stay: Timetable.HomeStay, now: LocalDateTime): HomeStayExtras? {
    SeoulWeather.get(context, SeoulWeather.Place.SEOUL)
    val today = now.toLocalDate()
    val back = when (stay) {
        Timetable.HomeStay.LEAVE -> today.plusDays(2)
        Timetable.HomeStay.AWAY -> today.plusDays(1)
        Timetable.HomeStay.RETURN -> today
    }
    return buildHomeStayExtras(context, today, back, now)
}

private suspend fun buildHomeStayExtras(
    context: Context,
    today: LocalDate,
    back: LocalDate?,
    now: LocalDateTime,
): HomeStayExtras? {
    val forecast = SeoulWeather.cached(context, SeoulWeather.Place.SEOUL)
    val weatherNow = forecast?.let { nowTile(it, today, now) }
    val weatherBack = forecast?.let { f -> back?.let { backTile(f, it) } }

    val firstPlan = back?.let { date ->
        val places = runCatching { PlanStore.placesForToday(context, date) }.getOrDefault(emptyMap())
        val cutoff = date.atStartOfDay().plusMinutes(Timetable.homeReturnAt(date).toLong())
        Timetable.blocks(date) { places[it] }
            .firstOrNull { !it.isBlank && it.kind !is BlockKind.GapKind && !it.start.isBefore(cutoff) }
            ?.let { block ->
                val place = listOfNotNull(block.title.takeIf { t -> t.isNotBlank() }, block.room?.takeIf { r -> r.isNotBlank() }).joinToString(" ")
                listOf(block.statusLabel, place).filter { it.isNotBlank() }.joinToString(" · ") to
                    "%02d:%02d".format(block.start.hour, block.start.minute)
            }
    }

    val exam = back?.let { date ->
        examDday(HanaAcademicRepository.cachedSchedule(context), today, PlanStore.cohort(context))
            ?.takeIf { !it.date.isBefore(date) && !it.date.isAfter(date.plusDays(14)) }
            ?.let { it.name to it.days }
    }
    val backAt = back?.let { it.atStartOfDay().plusMinutes(Timetable.homeReturnAt(it).toLong()) }
    return HomeStayExtras(weatherNow, weatherBack, firstPlan, exam, backAt).takeIf { !it.isEmpty }
}

private fun deg(value: Double?) = value?.let { "${Math.round(it)}°" }

private fun umbrella(code: Int?) = if (SeoulWeather.kind(code) == SeoulWeather.Kind.SNOW) "눈 소식 · 우산 챙기세요" else "우산 챙기세요"

private fun precipWord(code: Int?) = if (SeoulWeather.kind(code) == SeoulWeather.Kind.SNOW) "눈" else "비"

/** 지금 서울 — 지금 날씨와 오늘 최고·최저, 오늘 남은 시간에 비·눈이 오면 몇 시부터인지. */
private fun nowTile(f: SeoulWeather.Forecast, today: LocalDate, now: LocalDateTime): WeatherTile? {
    // 지금이 속한 시간 칸의 시작 — withMinute(0) 은 초·나노초가 남아 지금 칸이 빠졌습니다.
    val hourStart = now.truncatedTo(java.time.temporal.ChronoUnit.HOURS)
    val rest = f.hours.filter { it.time.toLocalDate() == today && !it.time.isBefore(hourStart) }
    // 오늘 남은 시간 칸이 없으면(자정 직전 등) 가장 가까운 예보 칸으로.
    val nearest = rest.firstOrNull() ?: f.hours.firstOrNull { !it.time.isBefore(hourStart) }
    val code = f.currentCode ?: nearest?.code ?: return null
    val day = f.days.firstOrNull { it.date == today }
    val raining = SeoulWeather.wet(code, null)
    val firstWet = rest.drop(1).firstOrNull { SeoulWeather.wet(it.code, it.pop) }
    val tip = when {
        raining -> umbrella(code)
        firstWet != null -> "${firstWet.time.hour}시부터 ${precipWord(firstWet.code)}"
        else -> null
    }
    val range = if (day?.max != null && day.min != null) "${deg(day.max)} / ${deg(day.min)}" else null
    return WeatherTile(
        label = "지금 서울",
        icon = SeoulWeather.icon(code),
        temp = deg(f.currentTemp ?: nearest?.temp),
        desc = listOfNotNull(SeoulWeather.label(code), range).joinToString(" · "),
        tip = tip,
    )
}

/**
 * 귀교 밤 9시 — 그날 21시 예보(시간별 예보 범위 안이면). 범위 밖이면 그날 하루 예보(최고·최저). 둘 다 없으면 null.
 * 우산 안내는 돌아오는 길(15~21시) 중 한 번이라도 비·눈이거나 강수확률이 높으면.
 */
private fun backTile(f: SeoulWeather.Forecast, back: LocalDate): WeatherTile? {
    val atReturn = back.atTime(21, 0)
    val hour = f.hours.firstOrNull { it.time == atReturn }
    val day = f.days.firstOrNull { it.date == back }
    if (hour == null && day == null) return null
    val travel = f.hours.filter { it.time.toLocalDate() == back && it.time.hour in 15..21 }
    val code = hour?.code ?: day?.code
    val pop = travel.mapNotNull { it.pop }.maxOrNull() ?: day?.pop
    val wetCode = SeoulWeather.worst(travel.map { it.code }.filter { SeoulWeather.wet(it, null) })
    val wet = wetCode != null || SeoulWeather.wet(code, pop)
    val desc = if (hour != null) {
        listOfNotNull(SeoulWeather.label(code), pop?.takeIf { it > 0 }?.let { "강수 $it%" }).joinToString(" · ")
    } else {
        listOfNotNull(SeoulWeather.label(code), if (day?.max != null && day.min != null) "${deg(day.max)} / ${deg(day.min)}" else null).joinToString(" · ")
    }
    return WeatherTile(
        label = if (hour != null) "귀교 밤 9시" else "귀교일",
        icon = SeoulWeather.icon(wetCode ?: code),
        temp = deg(hour?.temp ?: day?.max),
        desc = desc,
        tip = if (wet) umbrella(wetCode ?: code) else null,
    )
}
