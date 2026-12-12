package com.skh.hihanaevo

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import com.skh.hihanaevo.widget.HiHanaEvoWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/*
 * 시험 기간 — 시험 날 일과(시간표 대신 1~4교시 시험·자습, 오후 면학 1타임 A·B·C), 홈의 '오늘 시험' 카드, 아침 알림.
 *
 * 시험 날 = 학사 달력([SemesterCalendar])의 내 학년 시험 기간에 든 평일, 또는 개별 공지에서 받은 내 시험이 있는 날.
 * 내 시험(날짜·교시·고사실·과목)은 포털 '개별 공지'의 고사장 글에서 읽기만 합니다(조회 전용, 조회수도 올리지 않음):
 *   목록 POST /main/privacy/privacy-sch-list.json   pageSize=20, cp=1 → paging.result[] {prv_idx, prv_title, inputdate}
 *   상세 POST /main/privacy/privacy-sch-detail.json prvIdx, viewYn=N → data.targetVoList[].contVoList[] {pct_title, pct_cont}
 *   targetVoList 에는 그 글의 다른 학생들도 들어올 수 있습니다 — 2026-12-12 앱이 [0] 을 그대로 써 다른 학생의 고사장(1교시
 *   지구시스템과학 B401)을 띄운 사용자 제보. 로그인 아이디가 든 대상만 내 것으로 씁니다([ExamNoticeParser.mine]).
 *   pct_cont 예: "10/12(월) /3교시 /A302고사실 /과목이름" (빈 칸은 "0")
 * 포털 화면은 글을 열 때 본인확인번호를 묻습니다(authPurpose 없는 verifyPin). 서버가 상세 조회에 그 확인을 강제하는지는 확인하지
 * 못해서, 먼저 그냥 부르고 실패하면 '본인확인 필요'로 두었다가 카드의 단추로 번호를 받아 확인한 뒤 다시 부릅니다. 맞은 번호는 PortalPin 이 기억해 다음부터 한 번 대신 넣습니다.
 */

/** 개별 공지에서 받은 내 시험 한 칸 — 날짜, 교시, 고사실("A302", 없으면 null), 과목. */
data class ExamSeat(val date: LocalDate, val period: Int, val room: String?, val subject: String)

/** 개별 공지 목록의 글 한 건 — 번호, 제목, 올린 날. */
internal data class PrivacyPost(val idx: String, val title: String, val posted: LocalDate)

/** 개별 공지 응답 읽기 — 네트워크 없이 시험해 볼 수 있게 따로 둡니다. */
internal object ExamNoticeParser {

    /** "10/12(월) /3교시 /A302고사실 /과목" — 1 월, 2 일, 3 교시, 4 고사실, 5 과목. */
    private val LINE = Regex("""^\s*(\d{1,2})/(\d{1,2})\s*\([^)]*\)\s*/\s*(\d)\s*교시\s*/\s*(.+?)\s*/\s*(.+?)\s*$""")
    private val EXAM_KIND = Regex("(중간|기말)고사")
    private val SPACES = Regex("""\s+""")

    /** 고사장 글인지 — 제목에 '중간고사'·'기말고사' 와 '고사장' 이 함께 있으면("…중간고사 학생 고사장 조회", "…재시험 고사장 조회"). */
    fun isExamRoomTitle(title: String): Boolean {
        val compact = title.replace(SPACES, "")
        return EXAM_KIND.containsMatchIn(compact) && compact.contains("고사장")
    }

    /** "2026-10-08 12:59:27.0" → 2026-10-08. */
    fun postedDate(raw: String?): LocalDate? =
        raw?.trim()?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }

    /** 목록 응답의 글들. */
    fun posts(json: JSONObject): List<PrivacyPost> {
        val rows = json.optJSONObject("paging")?.optJSONArray("result") ?: return emptyList()
        return (0 until rows.length()).mapNotNull { i ->
            val o = rows.optJSONObject(i) ?: return@mapNotNull null
            val idx = o.optString("prv_idx").trim().takeIf { it.isNotEmpty() && it != "null" } ?: return@mapNotNull null
            val posted = postedDate(o.optString("inputdate")) ?: return@mapNotNull null
            PrivacyPost(idx, o.optString("prv_title").trim(), posted)
        }
    }

    /**
     * 읽을 고사장 글 — 고사장 제목이고 오늘로부터 120일 안에 올라온 것, 최근 것부터. [kind]("중간"/"기말")가 있으면 그 시험 글만
     * (12월에 10월 중간고사 글까지 열지 않게).
     */
    fun pick(posts: List<PrivacyPost>, today: LocalDate, kind: String?): List<PrivacyPost> =
        posts.filter { isExamRoomTitle(it.title) && !it.posted.isBefore(today.minusDays(120)) }
            .filter { kind == null || it.title.replace(SPACES, "").contains("${kind}고사") }
            .sortedWith(compareByDescending<PrivacyPost> { it.posted }.thenByDescending { it.idx.toLongOrNull() ?: 0L })

    /**
     * pct_cont 한 줄 → 내 시험. 빈 칸("0")이나 모양이 다른 줄은 null. 연도는 글을 올린 해 — 단 그 달이 올린 달보다 6달 넘게
     * 앞서면(12월에 올린 글의 1월 시험) 다음 해.
     */
    fun parseLine(content: String, posted: LocalDate): ExamSeat? {
        val text = content.trim()
        if (text.isEmpty() || text == "0") return null
        val m = LINE.matchEntire(text) ?: return null
        val month = m.groupValues[1].toInt()
        val day = m.groupValues[2].toInt()
        val period = m.groupValues[3].toInt()
        val subject = m.groupValues[5].trim()
        if (subject.isEmpty() || subject == "0" || period <= 0) return null
        val room = m.groupValues[4].trim().removeSuffix("고사실").trim().takeIf { it.isNotEmpty() && it != "0" }
        val year = posted.year + if (month - posted.monthValue < -6) 1 else 0
        val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
        return ExamSeat(date, period, room, subject)
    }

    /** 상세 응답 읽기 — 상세 모양이 아님(본인확인 필요로 봄), 내 줄이 없음, 내 시험. */
    sealed class Detail {
        data object NotDetail : Detail()
        data object NotMine : Detail()
        data class Seats(val seats: List<ExamSeat>) : Detail()
    }

    /**
     * 상세 응답 → 내 시험들. 상세 모양이 아니면(result 가 success 가 아니거나 targetVoList 가 없거나 비었으면) [Detail.NotDetail] —
     * 부르는 쪽이 '본인확인 필요'로 봅니다. 로그인 아이디가 든 대상이 없으면 [Detail.NotMine](다른 학생 것은 절대 쓰지 않음).
     * 내 대상의 내용이 비어 있으면(재시험 글) 빈 목록.
     */
    fun parseDetail(json: JSONObject, posted: LocalDate, memId: String?): Detail {
        if (json.has("result") && json.optString("result") != "success") return Detail.NotDetail
        val targets = json.optJSONObject("data")?.optJSONArray("targetVoList") ?: return Detail.NotDetail
        if (targets.length() == 0) return Detail.NotDetail
        val target = mine(targets, memId) ?: return Detail.NotMine
        val cells = target.optJSONArray("contVoList") ?: return Detail.Seats(emptyList())
        return (0 until cells.length()).flatMap { i ->
            val cell = cells.optJSONObject(i) ?: return@flatMap emptyList()
            val raw = cell.optString("pct_cont").takeIf { it != "null" }.orEmpty()
            // 한 칸에 여러 줄이 올 수도 있어 줄마다 읽습니다(지금 본 것은 한 칸에 한 줄).
            raw.split(Regex("""<br\s*/?>|\n""", RegexOption.IGNORE_CASE)).mapNotNull { parseLine(it, posted) }
        }.let { Detail.Seats(it) }
    }

    /**
     * 대상 목록에서 내 것 — 글자·숫자 칸(안쪽 객체 포함, contVoList 같은 배열은 빼고) 중 하나가 로그인 아이디와 같은 대상.
     * 대상이 하나뿐이어도 아이디가 맞아야 씁니다(서버가 걸러 준다고 믿지 않음). 아이디가 없거나 맞는 대상이 없으면 null.
     */
    fun mine(targets: JSONArray, memId: String?): JSONObject? {
        val id = memId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return (0 until targets.length()).mapNotNull { targets.optJSONObject(it) }.firstOrNull { holds(it, id) }
    }

    private fun holds(o: JSONObject, id: String): Boolean = o.keys().asSequence().any { k ->
        when (val v = o.opt(k)) {
            is String -> v.trim().equals(id, ignoreCase = true)
            is Number -> v.toString() == id
            is JSONObject -> holds(v, id)
            else -> false
        }
    }

    /** 로그에 남길 응답 모양 — 대상 수와 첫 대상의 칸 이름만(값은 남기지 않음, 다른 학생 정보라서). */
    fun shape(json: JSONObject): String {
        val targets = json.optJSONObject("data")?.optJSONArray("targetVoList") ?: return "targetVoList 없음"
        val keys = targets.optJSONObject(0)?.keys()?.asSequence()?.toList().orEmpty()
        return "대상 ${targets.length()}명, 칸 $keys"
    }
}

/** 개별 공지 요청 — 모두 조회입니다(목록·상세, 본인확인). 글쓰기·신청 같은 요청은 없습니다. */
internal object ExamNoticeApi {
    private const val LIST = "/main/privacy/privacy-sch-list.json"
    private const val DETAIL = "/main/privacy/privacy-sch-detail.json"
    /** 한 번에 열어 보는 고사장 글 수 — 본 시험 + 재시험 정도면 충분합니다. */
    private const val MAX_POSTS = 3

    suspend fun fetch(context: Context, today: LocalDate, kind: String?): ExamSchedule.Outcome = withContext(Dispatchers.IO) {
        val client = HanaPortalClient.get()
        val list = client.authenticatedJson(
            context, LIST, listOf("pageSize" to "20", "cp" to "1"),
            isValid = { it.optJSONObject("paging")?.has("result") == true },
        )
        val posts = ExamNoticeParser.pick(ExamNoticeParser.posts(list), today, kind).take(MAX_POSTS)
        if (posts.isEmpty()) return@withContext ExamSchedule.Outcome.NoPost
        val memId = HanaCredentialStore.memId(context)
        var foundMine = false
        // 같은 날·교시는 최근 글(재시험 공지 등)을 따릅니다.
        val merged = LinkedHashMap<Pair<LocalDate, Int>, ExamSeat>()
        for ((i, post) in posts.withIndex()) {
            val raw = client.authenticatedRaw(context, DETAIL, listOf("prvIdx" to post.idx, "viewYn" to "N"), method = "POST")
            if (raw.code != 401 && raw.body.isBlank()) throw HanaPortalException.Transient("[$DETAIL] HTTP ${raw.code} 빈 응답")
            val json = if (raw.code == 401) null else runCatching { JSONObject(raw.body) }.getOrNull()
            val detail = json?.let { ExamNoticeParser.parseDetail(it, post.posted, memId) } ?: ExamNoticeParser.Detail.NotDetail
            json?.let { Log.d("ExamSchedule", "고사장 글 ${post.idx}: ${ExamNoticeParser.shape(it)} → ${detail::class.simpleName}") }
            when (detail) {
                // 가장 최근 글부터 못 읽으면 본인확인이 필요한 것으로 봅니다. 뒤의 글만 못 읽으면 그 글만 건너뜁니다.
                ExamNoticeParser.Detail.NotDetail -> if (i == 0) return@withContext ExamSchedule.Outcome.PinRequired
                // 내 줄이 없는 글은 건너뜁니다 — 다른 학생 것을 채워 넣지 않게.
                ExamNoticeParser.Detail.NotMine -> Unit
                is ExamNoticeParser.Detail.Seats -> {
                    foundMine = true
                    detail.seats.forEach { merged.putIfAbsent(it.date to it.period, it) }
                }
            }
        }
        // 어느 글에서도 내 줄을 못 찾았으면 '고사장 공지 전'처럼(교시 시각만) — '내 시험 없음'으로 보이지 않게.
        if (!foundMine) return@withContext ExamSchedule.Outcome.NoPost
        ExamSchedule.Outcome.Loaded(merged.values.sortedWith(compareBy({ it.date }, { it.period })))
    }
}

object ExamSchedule {
    private const val TAG = "ExamSchedule"

    /**
     * 받은 내 시험 캐시 — 학생마다 달라 연결 해제·계정 바꾸기 때 함께 지웁니다([HanaAccountReset]). v2: 예전 "exam_seats" 에는
     * 다른 학생의 고사장이 들어 있을 수 있어(2026-12-12) 이름을 바꾸고 [load] 가 예전 것을 지웁니다.
     */
    const val CACHE = "exam_seats_v2"
    const val LEGACY_CACHE = "exam_seats"

    /** 개별 공지를 저절로 받는 기간 — 학사 달력 시험 첫날 며칠 전부터 마지막 날까지(그 밖엔 부르지 않음). */
    private const val FETCH_LEAD_DAYS = 21L

    /** 홈 카드가 다시 그릴 때 보는 번호 — 시험 날 설치가 바뀔 때마다 올라갑니다. */
    var revision by mutableIntStateOf(0)
        private set

    /** 개별 공지 상세를 못 읽어 본인확인이 필요한 상태 — 카드에 단추를 띄웁니다. */
    val pinNeeded = mutableStateOf(false)

    /** 개별 공지를 받는 중. */
    val loading = mutableStateOf(false)

    sealed class Outcome {
        data class Loaded(val seats: List<ExamSeat>) : Outcome()
        data object PinRequired : Outcome()
        data object NoPost : Outcome()
    }

    /** 캐시 내용 — 마지막으로 확인한 날(하루 1번), 본인확인 필요 여부, 받은 내 시험. */
    internal data class Stored(val checked: LocalDate?, val pinNeeded: Boolean, val seats: List<ExamSeat>)

    private val empty = Stored(null, false, emptyList())

    internal fun encode(s: Stored): String = JSONObject()
        .put("checked", s.checked?.toString() ?: JSONObject.NULL)
        .put("pin", s.pinNeeded)
        .put("seats", JSONArray(s.seats.map {
            JSONObject().put("date", it.date.toString()).put("period", it.period).put("room", it.room ?: JSONObject.NULL).put("subject", it.subject)
        }))
        .toString()

    internal fun decode(raw: String): Stored {
        val o = JSONObject(raw)
        val array = o.optJSONArray("seats")
        val seats = (0 until (array?.length() ?: 0)).mapNotNull { i ->
            val s = array?.optJSONObject(i) ?: return@mapNotNull null
            val date = runCatching { LocalDate.parse(s.optString("date")) }.getOrNull() ?: return@mapNotNull null
            val subject = s.optString("subject").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ExamSeat(date, s.optInt("period"), s.optString("room").takeIf { it.isNotBlank() && it != "null" }, subject)
        }
        val checked = o.optString("checked").takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return Stored(checked, o.optBoolean("pin", false), seats)
    }

    private suspend fun load(context: Context): Stored {
        runCatching { PlanStore.removeCachedJson(context, LEGACY_CACHE) }
        return runCatching { PlanStore.cachedJson(context, CACHE)?.value?.let(::decode) }.getOrNull() ?: empty
    }

    private suspend fun save(context: Context, stored: Stored) {
        runCatching { PlanStore.writeCachedJson(context, CACHE, encode(stored)) }.onFailure { Log.w(TAG, "캐시 저장 실패", it) }
    }

    // MARK: 시험 날 설치

    @Volatile private var installedDays: Map<LocalDate, Timetable.ExamDay>? = null
    @Volatile private var installedFor: LocalDate? = null

    /**
     * 시험 날 계산(네트워크 없음) — 학사 달력의 내 학년 시험 기간 평일 + 내 시험이 있는 날. [Timetable.ExamDay.known] 은 그날(또는
     * 같은 시험 기간의 다른 날)의 내 시험을 받았는지 — 받았으면 시험 없는 교시는 '자습', 못 받았으면 '1교시 시험'.
     * 자습 자리([Timetable.ExamDay.selfStudy])는 여기서 비워 두고 [refresh] 가 채웁니다.
     */
    internal fun plan(
        periods: List<SemesterCalendar.ExamPeriod>,
        seats: List<ExamSeat>,
        isRestDay: (LocalDate) -> Boolean,
    ): Map<LocalDate, Timetable.ExamDay> {
        val byDate = seats.groupBy { it.date }
        val dates = sortedSetOf<LocalDate>()
        for (p in periods) {
            var d = p.start
            while (!d.isAfter(p.end)) {
                if (!isRestDay(d)) dates += d
                d = d.plusDays(1)
            }
        }
        dates += byDate.keys
        return dates.associateWith { date ->
            val mine = byDate[date].orEmpty()
            val period = periods.firstOrNull { date in it }
            val known = mine.isNotEmpty() || (period != null && seats.any { it.date in period })
            Timetable.ExamDay(mine.associate { it.period to Timetable.ExamSitting(it.subject, it.room) }, known, null)
        }
    }

    /**
     * 캐시된 내 시험·지금 학년으로 시험 날을 다시 계산해 [Timetable] 에 설치합니다. 시험 없는 교시의 자습 자리는 **전날** 1타임
     * 면학 위치(연수 자료: 08~14시는 전일 면학 1타임 신청 좌석) — 기록이 없으면 비웁니다. 바뀌었으면 true.
     */
    suspend fun refresh(context: Context): Boolean {
        val app = context.applicationContext
        val stored = load(app)
        pinNeeded.value = stored.pinNeeded
        val grade = PlanStore.studentGrade(app)
        // 개발자 탭 시험 데모가 켜져 있으면 받은 시험 대신 지어낸 날을([ExamDemo]).
        val days = ExamDemo.days(PlanStore.today()) ?: plan(SemesterCalendar.examsFor(grade), stored.seats) { Timetable.isRestDay(it) }
            .mapValues { (date, day) ->
                day.copy(selfStudy = runCatching { PlanStore.dayOnePlace(app, date.minusDays(1)) }.getOrNull())
            }
        installedFor = PlanStore.today()
        if (days == installedDays && Timetable.examDaysInstalled()) return false
        installedDays = days
        Timetable.installExamDays(days)
        revision++
        return true
    }

    /** 위젯·Now Bar 가 새 프로세스에서 떠도, 날이 바뀌어도(전날 자리가 정해진 뒤) 시험 날이 맞게 — 필요할 때만 다시 계산합니다. */
    suspend fun ensureInstalled(context: Context) {
        if (!Timetable.examDaysInstalled() || installedFor != PlanStore.today()) refresh(context)
    }

    // MARK: 개별 공지 받기

    /** 오늘이 개별 공지를 저절로 받는 기간인지 — 내 학년 시험 첫날 [FETCH_LEAD_DAYS] 일 전부터 마지막 날까지. */
    internal fun inFetchWindow(today: LocalDate, periods: List<SemesterCalendar.ExamPeriod>): Boolean =
        periods.any { !today.isBefore(it.start.minusDays(FETCH_LEAD_DAYS)) && !today.isAfter(it.end) }

    /** 앱을 열 때(복귀 포함) — 받는 기간이고 오늘 아직 확인하지 않았을 때만 받습니다. 실패해도 조용히. */
    suspend fun refreshIfDue(context: Context) {
        val app = context.applicationContext
        if (!HanaCredentialStore.hasCredentials(app)) return
        val today = PlanStore.today()
        if (!inFetchWindow(today, SemesterCalendar.examsFor(PlanStore.studentGrade(app)))) return
        if (load(app).checked == today) return
        try {
            fetch(app)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "개별 공지 받기 실패", e)
        }
    }

    /** 홈 새로 고침 — 받는 기간이면 오늘 이미 확인했어도 다시 받습니다. */
    suspend fun refreshManually(context: Context) {
        val app = context.applicationContext
        if (!HanaCredentialStore.hasCredentials(app)) return
        if (!inFetchWindow(PlanStore.today(), SemesterCalendar.examsFor(PlanStore.studentGrade(app)))) return
        runCatching { fetch(app) }.onFailure { if (it is CancellationException) throw it }
    }

    /** 지금 다가오는(또는 치르는) 내 학년 시험의 종류 — 고사장 글을 고를 때. 학사 달력 밖이면 null(모든 고사장 글). */
    private fun kindFor(today: LocalDate, grade: Int): String? {
        val period = SemesterCalendar.examOn(today, grade)
            ?: SemesterCalendar.examsFor(grade).filter { !it.end.isBefore(today) }.minByOrNull { it.start }
            ?: return null
        return when {
            period.name.contains("기말") -> "기말"
            period.name.contains("중간") -> "중간"
            else -> null
        }
    }

    private val fetchLock = Mutex()

    /**
     * 개별 공지에서 내 시험을 받아 저장하고 다시 설치합니다(카드의 단추·새로 고침은 기간과 상관없이 이걸 부릅니다).
     * 비어 있는 결과(재시험 글뿐 등)는 전에 받은 것을 지우지 않습니다. 네트워크 오류는 그대로 던집니다.
     */
    suspend fun fetch(context: Context): Outcome = fetchLock.withLock {
        val app = context.applicationContext
        loading.value = true
        try {
            val today = PlanStore.today()
            val kind = kindFor(today, PlanStore.studentGrade(app))
            var outcome = ExamNoticeApi.fetch(app, today, kind)
            // 본인확인을 물으면 기억한 번호로 한 번만 대신 넣고 한 번만 다시 받습니다(안 되면 카드의 단추로).
            if (outcome == Outcome.PinRequired && PortalPin.autoVerify(app, null, "https://hi.hana.hs.kr/")) {
                outcome = ExamNoticeApi.fetch(app, today, kind)
            }
            val before = load(app)
            val after = when (outcome) {
                is Outcome.Loaded ->
                    if (outcome.seats.isEmpty()) before.copy(checked = today, pinNeeded = false) else Stored(today, false, outcome.seats)
                Outcome.PinRequired -> before.copy(checked = today, pinNeeded = true)
                Outcome.NoPost -> before.copy(checked = today, pinNeeded = false)
            }
            save(app, after)
            if (refresh(app)) {
                runCatching { HiHanaEvoWidget().updateAll(app) }
                runCatching { LiveActivity.update(app) }
            }
            pinNeeded.value = after.pinNeeded
            outcome
        } finally {
            loading.value = false
        }
    }

    /** 본인확인번호 확인 뒤 다시 받기 — 끝나면 null, 아니면 화면에 보일 문구. 맞은 번호는 [PortalPin] 이 기억합니다. */
    suspend fun verifyAndFetch(context: Context, pin: String): String? {
        val app = context.applicationContext
        val message = try {
            verifyPortalPin(app, pin, purpose = null, referer = "https://hi.hana.hs.kr/")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message ?: "본인확인 중 오류가 발생했습니다"
        }
        if (message != null) return message
        return try {
            when (val outcome = fetch(app)) {
                is Outcome.Loaded -> if (outcome.seats.isEmpty()) "개별 공지에 아직 내 시험이 없습니다" else null
                Outcome.NoPost -> "개별 공지에 고사장 글이 아직 없습니다"
                Outcome.PinRequired -> "본인확인은 됐지만 고사장을 불러오지 못했습니다. 잠시 뒤 다시 해 주세요"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message ?: "고사장을 불러오지 못했습니다"
        }
    }

    // MARK: 홈 카드·아침 알림

    /** 카드 한 줄의 때 — 지난 교시는 흐리게, 지금·다음 교시는 강조. */
    enum class RowState { PAST, NOW, NEXT, LATER }

    /** 카드 한 줄 — 교시·시각·과목·고사실(개별 공지 전이면 과목·고사실 없음). */
    data class CardRow(val period: Int, val start: LocalTime, val end: LocalTime, val subject: String?, val room: String?, val state: RowState) {
        /** 입실 시각(예비령) — 시작 10분 전. */
        val entry: LocalTime get() = start.minusMinutes(Timetable.EXAM_ENTRY_MINUTES.toLong())
    }

    /** 펼쳤을 때 보이는 뒤의 시험 날 하나 — 날짜와 그날 줄. */
    data class UpcomingDay(val date: LocalDate, val known: Boolean, val rows: List<CardRow>)

    /**
     * 홈 카드 — [tomorrow] 면 '내일 시험'. [known] 이 false 면 개별 공지 전(교시 시각만). [doneText] 가 있으면 줄 대신 그 한 줄
     * ("오늘 시험 끝"). [later] 는 카드 날짜 뒤에 남은 내 시험 날들 — 접으면 카드 날짜만, 펼치면 이것까지(2026-12-05 요청).
     * [finished] 면 이번 시험 기간에 남은 내 시험이 없음 — 마지막 날 밤까지 "수고하셨습니다"([doneText] 에 시험 이름과 함께).
     */
    data class Card(
        val date: LocalDate,
        val tomorrow: Boolean,
        val known: Boolean,
        val rows: List<CardRow>,
        val doneText: String?,
        val later: List<UpcomingDay> = emptyList(),
        val finished: Boolean = false,
    )

    /** 지금 홈에 띄울 시험 카드 — 없으면 null(데일리 브리핑이 그대로). */
    fun card(now: LocalDateTime): Card? = card(ExamDemo.now(now)) { Timetable.examDay(it) }

    /** 홈 카드를 다시 그리게 — 개발자 탭에서 데모 시각만 바꿨을 때(설치는 그대로). */
    internal fun redraw() { revision++ }

    /** 펼친 목록을 찾는 범위 — 시험 기간(5일)과 사이 주말을 넉넉히 덮습니다. */
    private const val LOOKAHEAD_DAYS = 14L

    /** 그날 내가 치를 시험이 있는지 — 개별 공지를 받았는데 그날 내 시험이 없으면 없는 날. 받기 전에는 시험 기간 평일이면 있는 날. */
    private fun hasMine(day: Timetable.ExamDay?): Boolean = day != null && (!day.known || day.sittings.isNotEmpty())

    /**
     * 시험 날: 마지막 시험이 끝나기 전까지 '오늘 시험', 끝나면 내일도 시험이면 '내일 시험', 아니면 "오늘 시험 끝" 한 줄.
     * 시험 전날은 18시부터 '내일 시험'. (삼성 리마인더·캘린더 위젯처럼 다음 할 일이 맨 위에 — 지난 것은 흐리게 남겨 순서를 보이게.)
     * 이번 시험 기간에 남은 내 시험이 없으면(마지막 시험이 끝남) 그 기간 마지막 날 밤까지 "○○가 종료되었습니다. 수고하셨습니다.".
     */
    internal fun card(now: LocalDateTime, dayOf: (LocalDate) -> Timetable.ExamDay?): Card? {
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)
        val todayExam = dayOf(today)
        fun laterThan(date: LocalDate): List<UpcomingDay> = (1..LOOKAHEAD_DAYS).mapNotNull { n ->
            val d = date.plusDays(n)
            dayOf(d)?.takeIf { hasMine(it) }?.let { UpcomingDay(d, it.known, rows(d, it, now)) }
        }
        fun upcomingCard(date: LocalDate, day: Timetable.ExamDay) =
            Card(date, date != today, day.known, rows(date, day, now), null, laterThan(date))
        if (todayExam != null) {
            val rows = rows(today, todayExam, now)
            if (hasMine(todayExam) && rows.any { it.state != RowState.PAST }) return Card(today, false, todayExam.known, rows, null, laterThan(today))
            dayOf(tomorrow)?.takeIf { hasMine(it) }?.let { return upcomingCard(tomorrow, it) }
            val later = laterThan(today)
            if (later.isEmpty()) {
                // 이번 시험 기간의 내 시험이 모두 끝남 — 이 기간 마지막 날(시험 날이 이어지는 동안) 밤까지 인사. 2026-12-05 요청.
                val name = SemesterCalendar.exams.firstOrNull { today in it }?.name?.removePrefix("2학기 ")?.removePrefix("1학기 ")
                    ?: ExamDemo.TERM_NAME.takeIf { ExamDemo.scenario != null } ?: "시험"
                return Card(today, false, todayExam.known, emptyList(), finishedText(name), finished = true)
            }
            val done = if (!hasMine(todayExam)) "오늘은 내 시험이 없어요" else "오늘 시험 끝"
            return Card(today, false, todayExam.known, emptyList(), done, later)
        }
        if (now.hour >= 18) dayOf(tomorrow)?.takeIf { hasMine(it) }?.let { return upcomingCard(tomorrow, it) }
        return null
    }

    /** "기말고사가 종료되었습니다. 수고하셨습니다." — 이름 끝 받침으로 이/가(시험 → 시험이). 2026-12-05 요청 문구. */
    internal fun finishedText(name: String): String {
        val last = name.lastOrNull()
        val batchim = last != null && last in '가'..'힣' && (last - '가') % 28 != 0
        return "$name${if (batchim) "이" else "가"} 종료되었습니다. 수고하셨습니다."
    }

    /** 그날의 줄 — 내 시험을 알면 내 시험 교시만, 모르면 1~4교시 시각만. */
    internal fun rows(date: LocalDate, day: Timetable.ExamDay, now: LocalDateTime): List<CardRow> {
        val periods = if (day.known) day.sittings.keys.sorted() else Timetable.examPeriodTimes.keys.sorted()
        var nextMarked = false
        return periods.mapNotNull { p ->
            val t = Timetable.examPeriodTimes[p] ?: return@mapNotNull null
            val start = date.atTime(t.first / 60, t.first % 60)
            val end = date.atTime(t.second / 60, t.second % 60)
            val state = when {
                !end.isAfter(now) -> RowState.PAST
                !start.isAfter(now) -> RowState.NOW
                !nextMarked -> RowState.NEXT
                else -> RowState.LATER
            }
            if (state == RowState.NOW || state == RowState.NEXT) nextMarked = true
            val sitting = day.sittings[p]
            CardRow(p, start.toLocalTime(), end.toLocalTime(), sitting?.subject, sitting?.room, state)
        }
    }

    /** "8:20" — 앞자리 0 없이. */
    internal fun clock(t: LocalTime): String = "${t.hour}:%02d".format(t.minute)

    /**
     * 아침 알림 내용 — 제목과 한 줄 요약, 펼친 본문. 서버(AI)는 부르지 않습니다.
     * 예: "오늘 시험: 1교시 과목(A302) · 3교시 과목(B105)". 개별 공지 전이면 교시 시각만.
     */
    internal fun morningText(day: Timetable.ExamDay): Triple<String, String, String> {
        if (day.known && day.sittings.isEmpty()) {
            return Triple("오늘 시험 기간", "오늘은 내 시험이 없어요", "오늘은 내 시험이 없어요. 14:10부터 면학 1타임입니다.")
        }
        // 줄 상태(지남·다음)는 알림에 쓰지 않으므로 아무 날 자정 기준으로 만듭니다.
        val anyDay = LocalDate.of(2000, 1, 1)
        val rows = rows(anyDay, day, anyDay.atStartOfDay())
        if (!day.known) {
            val line = rows.joinToString(" · ") { "${it.period}교시 ${clock(it.start)}" }
            return Triple("오늘 시험", "오늘 시험: $line", "오늘 시험: $line\n개별 공지에 고사장이 올라오면 과목과 고사장이 표시됩니다.")
        }
        val line = rows.joinToString(" · ") { r -> "${r.period}교시 ${r.subject}" + (r.room?.let { "($it)" } ?: "") }
        val long = rows.joinToString("\n") { r ->
            "${r.period}교시 ${clock(r.start)}–${clock(r.end)} ${r.subject}" + (r.room?.let { " · $it" } ?: "") + " (${clock(r.entry)} 입실)"
        }
        return Triple("오늘 시험", "오늘 시험: $line", long)
    }
}
