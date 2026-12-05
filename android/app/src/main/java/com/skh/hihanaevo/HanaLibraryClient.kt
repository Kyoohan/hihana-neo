package com.skh.hihanaevo

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * 도서관 좌석 신청 API — hhlibres(파이썬 예약 스크립트)에서 확인한 포털 엔드포인트를 그대로 씁니다.
 *
 * - 좌석 목록: POST /main/library/study-room-req-list.json {stIdxFull, subListYn=N}
 *   → result, hYn/hMsg(휴관), studyRoomOpenVo{sro_x, sro_y}(격자 크기), list[좌석]
 *   좌석: srt_cont(번호 "2-19"), srt_x/srt_y(격자 좌표), srt_type("1"만 실제 좌석, 2·3은 표지·블록), srt_use_yn,
 *   clr_idx/srt_idx(신청 키), sre_idx(예약 번호, 있으면 누군가 잡음), myYn(내 자리), holidayYn
 * - 신청: POST /main/library/study-room-req.json {clrIdx, srtIdx, stIdxFull} → result, resMsg
 * - 취소: POST /main/studyroom/study-cancel.json {sreIdx}
 * - 기기 등록: POST /main/member/updateDiviceInfo.json {usegubun=L} — 신청 전 필수 ("마지막으로 등록한 기기"만 신청 가능)
 * - 모든 .json 은 Accept 헤더가 없으면 404 (HanaPortalClient 가 붙입니다).
 */
data class LibrarySlot(val id: String, val label: String)

data class LibrarySeat(
    val cont: String,
    val x: Int,
    val y: Int,
    /** 구역 이름 ("2F" 등) — 빈 칸·블록은 null. */
    val area: String?,
    val type: String,
    val color: String?,
    val usable: Boolean,
    val clrIdx: Int,
    val srtIdx: Int,
    val sreIdx: Int?,
    val mine: Boolean,
    val holiday: Boolean,
    /** 성별 (mem_sex M/F → 남/여) — 포털 페이지는 남의 자리에 이것만 보여줍니다. */
    val gender: String? = null,
    /** 지정석(sre_assign_yn=Y) — 취소할 수 없습니다. */
    val assigned: Boolean = false,
    /** 서버가 "이미 예약된 좌석"이라 했지만 좌석표로 아직 확인하지 않은 자리 — 다시 누를 수 있습니다. */
    val pending: Boolean = false,
    /** 칸에 덧붙일 이름표 — 빌드마다 덧붙는 기능([SeatTags])만 채우고, 기본 빌드에서는 늘 null 입니다. */
    val tag: SeatTag? = null,
) {
    val isSeat: Boolean get() = type == "1"
    val available: Boolean get() = isSeat && usable && sreIdx == null && !holiday
}

/**
 * 좌석 칸 이름표 — [text] 는 칸 둘째 줄에 성별 대신 쓰는 글자(내 자리는 없으면 "나"), [corner] 는 칸 오른쪽 위 구석의
 * 작은 글자. 덧붙는 기능이 자기 정보를 더 실어 보낼 수 있게 인터페이스로 둡니다.
 */
interface SeatTag {
    val text: String?
    val corner: String?
}

/** 좌석 칸 이름표를 붙이는 쪽 — 빌드마다 덧붙는 기능이 구현합니다. */
interface SeatTagSource {
    /** 좌석표 응답의 칸 JSON([rows], [seats] 와 같은 순서)을 보고 이름표를 붙인 칸들을 돌려줍니다. IO 스레드에서 부릅니다. */
    fun attach(context: Context, rows: List<JSONObject>, seats: List<LibrarySeat>): List<LibrarySeat>
}

/**
 * 좌석 칸 이름표의 연결 지점 — 이 빌드에 덧붙는 구현이 들어 있으면 이름으로 찾아 쓰고, 없으면(기본 빌드) 아무것도 하지
 * 않습니다. 기본 빌드의 칸에는 포털 페이지와 같게 성별만 보입니다.
 */
object SeatTags {
    /** 구현은 Kotlin object 라 정적 필드 INSTANCE 로 꺼냅니다. */
    private const val SOURCE_CLASS = "com.skh.hihanaevo.SeatTagSourceImpl"

    val source: SeatTagSource? by lazy {
        runCatching { Class.forName(SOURCE_CLASS).getField("INSTANCE").get(null) as SeatTagSource }.getOrNull()
    }
}

/** 구역 하나의 배치도 — 격자 한 장(gridX × gridY)에 놓인 칸들. */
data class LibraryArea(val label: String, val gridX: Int, val gridY: Int, val seats: List<LibrarySeat>)

data class LibrarySeatMap(
    val areas: List<LibraryArea>,
    /** 휴관이면 안내 문구, 아니면 null. */
    val closedMessage: String?,
) {
    val seats: List<LibrarySeat> get() = areas.flatMap { it.seats }

    /**
     * 서버가 "이미 예약된 좌석"이라고 한 자리를 새 좌석표를 받기 전까지 '확인 중'으로 표시합니다. 사용 중으로 칠하지는
     * 않습니다 — 오픈 직후엔 같은 자리를 동시에 누른 다른 신청이 처리되는 동안만 잠겼다가 풀리는 일이 있어, 그대로 다시
     * 누르면 잡히는 자리입니다.
     */
    fun markPending(cont: String): LibrarySeatMap = copy(
        areas = areas.map { area ->
            area.copy(seats = area.seats.map { if (it.cont == cont && it.sreIdx == null) it.copy(pending = true) else it })
        },
    )
}

/** 좌석 신청 화면이 다루는 서비스 — 도서관(확인됨)과 면학실(같은 구조로 추정, 엔드포인트 후보를 차례로 시도). */
enum class SeatService(
    val label: String,
    val applyPage: String,
    val listPaths: List<String>,
    val reservePaths: List<String>,
    /** 기기 등록(updateDiviceInfo.json)의 usegubun — 포털 페이지 JS 에서 확인: 도서관 L, 면학실 C. */
    val deviceGubun: String,
) {
    LIBRARY(
        "도서관",
        "/main/library/library-apply.do",
        listOf("/main/library/study-room-req-list.json"),
        listOf("/main/library/study-room-req.json"),
        "L",
    ),
    STUDY_ROOM(
        "면학실",
        "/main/studyroom/study-apply.do",
        listOf("/main/studyroom/study-room-req-list.json", "/main/studyroom/study-req-list.json", "/main/studyroom/studyroom-req-list.json"),
        listOf("/main/studyroom/study-room-req.json", "/main/studyroom/study-req.json", "/main/studyroom/studyroom-req.json"),
        "C",
    ),
}

object HanaLibraryApi {
    /** 신청·취소 응답을 기다리는 최대 시간 — 브라우저가 기다리는 만큼 (예약 오픈 직후 서버 대기열 대비). */
    private const val APPLY_WAIT_MS = 90_000L

    private const val TAG = "HanaLibrary"
    private const val BASE = "https://hi.hana.hs.kr"

    /** 신청 페이지 응답이 안 읽힐 때의 기본값 — 포털 timeList 에서 확인된 값 (4 = 휴일A 그룹, 1 = 평일 그룹). */
    private val fallbackSlots = listOf(
        LibrarySlot("1_9", "평일1타임"),
        LibrarySlot("1_10", "평일2타임"),
        LibrarySlot("4_12", "휴일1타임"),
        LibrarySlot("4_13", "휴일2타임"),
    )

    /**
     * 타임 목록 — 신청 페이지(library-apply.do)는 Accept: json 으로 부르면 HTML 대신
     * `{"deviceChk":…, "timeList":[{stg_idx, stg_nm, st_idx, st_nm, st_time, …}]}` 를 줍니다.
     * 좌석 API 의 stIdxFull 은 `stg_idx_st_idx` ("4_12") 입니다.
     */
    suspend fun slots(context: Context, service: SeatService = SeatService.LIBRARY): List<LibrarySlot> = withContext(Dispatchers.IO) {
        val body = runCatching { HanaPortalClient.get().authenticatedText(context, service.applyPage) }
            .getOrNull() ?: return@withContext fallbackSlots
        val json = runCatching { JSONObject(body) }.getOrNull()
        val list = json?.optJSONArray("timeList")
        if (list == null) {
            Log.d(TAG, "timeList not found; sample=${body.take(300).replace('\n', ' ')}")
            return@withContext fallbackSlots
        }
        // 포털이 타임 목록을 보냈는데 비어 있으면(시험 기간에 타임을 닫는 등) 그대로 빈 목록 — 예전엔 이때도 기본 타임(평일1·2타임)을
        // 지어내 보여 줘 포털이 열지 않은 타임으로 신청할 수 있었습니다. 기본값은 응답을 아예 못 읽었을 때만(2026-12-05).
        if (list.length() == 0) {
            Log.d(TAG, "timeList empty")
            return@withContext emptyList()
        }
        (0 until list.length()).mapNotNull { i ->
            val row = list.optJSONObject(i) ?: return@mapNotNull null
            val group = row.optInt("stg_idx", -1)
            val idx = row.optInt("st_idx", -1)
            if (group < 0 || idx < 0) return@mapNotNull null
            val name = row.optString("st_nm").ifBlank { "타임 $idx" }
            val time = row.optString("st_time").takeIf { it.isNotBlank() && it != "null" }
            LibrarySlot("${group}_$idx", if (time != null) "$name $time" else name)
        }.distinctBy { it.id }.ifEmpty { fallbackSlots }
    }

    /** 후보 경로를 차례로 POST 해 처음으로 JSON 을 주는 응답을 돌려줍니다 (404 HTML 은 건너뜀). */
    private suspend fun firstJson(
        context: Context,
        paths: List<String>,
        params: List<Pair<String, String>>,
        referer: String,
        readTimeoutMs: Long? = null,
        /** 신청·취소·기기 등록처럼 본문에 다른 학생 정보가 없는 응답만 true — 좌석표는 길이만 남깁니다. */
        logBody: Boolean = false,
        /**
         * 신청·취소처럼 서버 상태를 바꾸는 요청이면 true (2026-12-02 점검). 이때는 '이 경로가 없다'가 분명한 응답(404·405)일
         * 때만 다음 후보로 넘어갑니다. 보낸 뒤 연결이 끊기거나 JSON 이 아닌 오류 페이지가 온 경우엔 서버가 이미 처리했을 수
         * 있어, 다른 후보 경로로 같은 신청을 또 보내면 두 번 반영될 수 있습니다 — 그대로 알리고 호출부가 좌석표로 확인합니다.
         */
        write: Boolean = false,
    ): JSONObject {
        var last: Exception? = null
        for (path in paths) {
            // 예약 오픈 직후 과부하 때 포털이 빈 본문(HTTP 200)을 자주 돌려줍니다 — 같은 경로를 짧게 몇 번 더 두드립니다.
            var attempt = 0
            var transientHere = false
            // DNS·연결 실패는 요청이 서버에 닿기 전이라 다시 보내도 안전합니다 — 짧게 두 번까지.
            var networkRetries = 0
            while (attempt < 5) {
                try {
                    val raw = HanaPortalClient.get().authenticatedRaw(
                        context, path, params, method = "POST", referer = referer, readTimeoutMs = readTimeoutMs,
                    )
                    val json = runCatching { JSONObject(raw.body) }.getOrNull()
                    if (json != null) return json
                    if (raw.body.isBlank()) {
                        Log.d(TAG, "$path HTTP ${raw.code} 빈 응답 (${attempt + 1}/5)")
                        last = HanaPortalException.Transient("[$path] HTTP ${raw.code} 빈 응답")
                        transientHere = true
                        attempt++
                        kotlinx.coroutines.delay(200L + 150L * attempt)
                        continue
                    }
                    Log.d(TAG, "$path HTTP ${raw.code} JSON 아님: ${raw.body.take(120).replace('\n', ' ')}")
                    // (2026-12-02 점검) 신청·취소는 404·405(라우팅 안 됨 = 처리 전)만 '없는 경로'로 보고 다음 후보로 — 500 오류
                    // 페이지 등은 처리 뒤일 수 있어 다른 경로로 다시 보내지 않습니다 (아래 catch 에서 그대로 던집니다).
                    if (write && raw.code != 404 && raw.code != 405) {
                        throw HanaPortalException.UnexpectedResponse("[$path] HTTP ${raw.code} · JSON 응답이 아닙니다")
                    }
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    // 화면을 닫았거나 타임을 바꿔 취소된 것 — 다음 후보로 넘어가면 안 됩니다.
                    throw e
                } catch (e: java.net.SocketTimeoutException) {
                    // 기다리는 동안 답이 없었음 — 서버가 아직 처리 중일 수 있으니 다시 보내지 않고 호출부가 좌석표로 확인합니다.
                    Log.d(TAG, "$path 응답 대기 시간 초과")
                    throw HanaPortalException.Timeout("[$path] ${e.message}")
                } catch (e: java.io.IOException) {
                    // (2026-12-02 점검) suppressed 가 있으면 OkHttp 가 이미 한 번 보냈다가 끊겨 스스로 다시 연결하다 실패한 것 —
                    // 첫 전송은 서버에 닿았을 수 있으므로 '닿기 전 실패'로 보지 않습니다.
                    val beforeServer = (e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.NoRouteToHostException) &&
                        e.suppressed.isEmpty()
                    if (beforeServer && networkRetries < 2) {
                        networkRetries++
                        kotlinx.coroutines.delay(300L * networkRetries)
                        continue
                    }
                    last = e
                    Log.d(TAG, "$path 실패: ${e.message}")
                    // (2026-12-02 점검) 신청·취소는 보낸 뒤 끊겼을 수 있으므로 다른 후보 경로로 넘기지 않고 그대로 알립니다.
                    if (write) throw e
                    break
                } catch (e: Exception) {
                    last = e
                    Log.d(TAG, "$path 실패: ${e.message}")
                    // (2026-12-02 점검) 신청·취소는 처리 여부가 불분명한 실패에서 다른 후보 경로로 넘어가지 않습니다.
                    if (write) throw e
                    break
                }
            }
            // 빈 응답만 계속 받은 경로는 존재하는 경로이므로 다른 후보를 더 시도하지 않습니다.
            if (transientHere) break
        }
        throw last ?: HanaPortalException.UnexpectedResponse("[${paths.first()}] 사용할 수 있는 엔드포인트가 없습니다")
    }

    suspend fun seatMap(context: Context, slotId: String, service: SeatService = SeatService.LIBRARY): LibrarySeatMap = withContext(Dispatchers.IO) {
        val json = firstJson(
            context, service.listPaths, listOf("stIdxFull" to slotId, "subListYn" to "N"), referer = BASE + service.applyPage,
        )
        if (json.optString("result") != "success") {
            throw HanaPortalException.Rejected(cleanMessage(json.optString("resMsg")) ?: "좌석을 불러오지 못했습니다")
        }
        if (json.optString("hYn") == "Y") {
            return@withContext LibrarySeatMap(emptyList(), json.optString("hMsg").ifBlank { "휴관일" })
        }
        val open = json.optJSONObject("studyRoomOpenVo")
        val list = json.optJSONArray("list")
        val cells = (0 until (list?.length() ?: 0)).mapNotNull { i -> list?.optJSONObject(i) }
        val seatsRaw = cells.map { row ->
            LibrarySeat(
                cont = row.optString("srt_cont"),
                // 포털 좌표는 1부터 시작합니다.
                x = row.optInt("srt_x", 0) - 1,
                y = row.optInt("srt_y", 0) - 1,
                area = row.optString("clr_area_nm").takeIf { it.isNotBlank() && it != "null" },
                type = row.optString("srt_type"),
                color = row.optString("srt_color").takeIf { it.isNotBlank() && it != "null" },
                usable = row.optString("srt_use_yn") == "Y",
                clrIdx = row.optInt("clr_idx"),
                srtIdx = row.optInt("srt_idx"),
                sreIdx = row.optInt("sre_idx", 0).takeIf { it > 0 },
                mine = row.optString("myYn") == "Y",
                holiday = row.optString("holidayYn") == "Y",
                gender = when (row.optString("mem_sex")) { "M" -> "남"; "F" -> "여"; else -> null },
                assigned = row.optString("sre_assign_yn").uppercase() == "Y",
            )
        }
        // 칸 이름표는 이 빌드에 덧붙는 기능이 있을 때만 — 기본 빌드는 연결 지점이 비어 있어 포털이 기본으로 주는 성별만
        // 보여 줍니다. 이름표를 붙이다 실패해도 좌석표는 그대로 씁니다.
        val seats = SeatTags.source
            ?.let { source -> runCatching { source.attach(context, cells, seatsRaw) }.getOrNull()?.takeIf { it.size == seatsRaw.size } }
            ?: seatsRaw
        // 배치도는 세로로 긴 한 장입니다 (10 × 66 정도, 사이에 없는 행도 있음). 층은 통로 칸의 바닥색으로 갈립니다
        // (2F #efefef, 1F #d9d9d9). 행마다 바닥색을 구해 같은 색끼리 한 구역으로 묶고, 없는 행이 이어지는 큰 틈은
        // 한 줄 빈 행으로 줄입니다. 구역 이름은 표지 글자("2F입구")에서 층을 읽습니다.
        val gridX = open?.optInt("sro_x", 0)?.takeIf { it > 0 } ?: ((seats.maxOfOrNull { it.x } ?: 0) + 1)
        val gridY = open?.optInt("sro_y", 0)?.takeIf { it > 0 } ?: ((seats.maxOfOrNull { it.y } ?: 0) + 1)
        val rows = seats.filter { it.x >= 0 && it.y >= 0 }.groupBy { it.y }.toSortedMap()
        fun floorColor(row: List<LibrarySeat>): String =
            row.firstOrNull { it.type == "3" && it.color != null }?.color ?: row.firstNotNullOfOrNull { it.color } ?: ""
        // 구역 나누기: 바닥색이 바뀌면 새 구역. 도서관은 같은 층 안에서도 없는 행이 이어지는 큰 틈(2-68 과 2-69 사이)
        // 에서 한 번 더 나눠 "2층 1구역 / 2층 2구역"이 됩니다. 면학실은 색으로만 나눕니다 (E~H).
        val splitOnGap = service == SeatService.LIBRARY
        val groups = mutableListOf<Pair<String, MutableList<Pair<Int, List<LibrarySeat>>>>>()
        rows.forEach { (y, row) ->
            val color = floorColor(row)
            val last = groups.lastOrNull()
            val gap = last?.second?.lastOrNull()?.first?.let { y - it > 1 } ?: false
            if (last != null && last.first == color && !(splitOnGap && gap)) last.second += y to row
            else groups += color to mutableListOf(y to row)
        }
        // 층 이름은 그 바닥색의 어느 구역이든 표지 글자("2F입구")에서 읽습니다.
        fun floorOf(color: String): String? = groups.filter { it.first == color }
            .flatMap { it.second }.flatMap { it.second }
            // "2F입구"는 srt_type 3 으로 오기도 해서 종류를 가리지 않고 글자만 봅니다.
            .firstNotNullOfOrNull { cell -> if (!cell.isSeat) Regex("(\\d+)F").find(cell.cont)?.groupValues?.get(1) else null }
            ?.let { "${it}층" }
        val perColor = groups.groupingBy { it.first }.eachCount()
        val colorSeen = mutableMapOf<String, Int>()
        val areas = groups.mapIndexed { index, (color, rowList) ->
            // y 를 다시 매김: 연속이면 +1, 사이가 비면 빈 행 하나만.
            var next = 0
            var prevY: Int? = null
            val remapped = rowList.flatMap { (y, row) ->
                if (prevY != null) next += if (y - prevY!! > 1) 2 else 1
                prevY = y
                val yy = next
                row.map { it.copy(y = yy) }
            }
            val nth = (colorSeen[color] ?: 0) + 1
            colorSeen[color] = nth
            val floor = floorOf(color)
            val label = when {
                service == SeatService.STUDY_ROOM && index < 4 -> "구역 ${'E' + index}"
                floor != null && (perColor[color] ?: 1) > 1 -> "$floor ${nth}구역"
                floor != null -> floor
                else -> "구역 ${index + 1}"
            }
            LibraryArea(label, gridX, next + 1, remapped)
        }
        if (seats.isNotEmpty()) {
            Log.d(TAG, "seatMap $slotId grid=${gridX}x$gridY items=${seats.size} areas=${areas.map { it.label + ":" + it.seats.count { s -> s.isSeat } }}")
            // 남이 잡은 자리 하나의 원문 — 이름·학번 필드 이름 확인용 (도서관은 면학실과 필드가 다를 수 있음).
            val occupied = (0 until (list?.length() ?: 0)).map { list!!.optJSONObject(it) }
                .firstOrNull { it != null && it.optInt("sre_idx", 0) > 0 && it.optString("myYn") != "Y" }
            // 원문에 이름이 들어 있어 dev 빌드에서만 남깁니다.
            if (occupied != null && BuildConfig.DEV) Log.d(TAG, "occupied sample (${service.label}): ${occupied.toString().take(900)}")
        }
        LibrarySeatMap(areas, null)
    }

    /** 신청 페이지 JSON 의 deviceChk — 이 기기(세션)가 "마지막 등록 기기"인지. 못 읽으면 null. */
    suspend fun isDeviceRegistered(context: Context, service: SeatService): Boolean? = withContext(Dispatchers.IO) {
        val body = runCatching { HanaPortalClient.get().authenticatedText(context, service.applyPage) }.getOrNull()
            ?: return@withContext null
        runCatching { JSONObject(body) }.getOrNull()?.takeIf { it.has("deviceChk") }?.optBoolean("deviceChk")
    }

    /** 이 기기를 "마지막 등록 기기"로 만듭니다 — 신청이 기기 때문에 거절될 때, 또는 사용자가 버튼으로. */
    suspend fun registerDevice(context: Context, service: SeatService) {
        val json = HanaPortalClient.get().authenticatedJson(
            context, "/main/member/updateDiviceInfo.json", listOf("usegubun" to service.deviceGubun), referer = BASE + service.applyPage,
        )
        Log.d(TAG, "registerDevice(${service.deviceGubun}): $json")
        if (json.optString("result") != "success") {
            throw HanaPortalException.Rejected(cleanMessage(json.optString("resMsg")) ?: "기기를 등록하지 못했습니다")
        }
    }

    /** 서버 문구의 HTML(`<br/>` 등)을 줄바꿈·공백으로 정리합니다. 비어 있으면 null. */
    private fun cleanMessage(raw: String?): String? = raw
        ?.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        ?.replace(Regex("<[^>]+>"), "")
        ?.replace("&nbsp;", " ")
        ?.lines()?.joinToString("\n") { it.trim() }   // <br/> 뒤에 붙어 있던 공백으로 줄이 한 칸 밀려 시작하지 않게
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    /** 좌석 신청 — 성공하면 서버 문구(없으면 "신청되었습니다"), 실패하면 예외 메시지에 서버 문구. */
    /**
     * 좌석 신청 — 포털은 "마지막으로 등록한 기기"에서만 신청을 받습니다. 매번 등록하면 다른 기기(브라우저·예약 봇)의
     * 등록을 계속 빼앗으므로, 먼저 그냥 신청해 보고 기기 때문에 거절될 때만 이 기기를 등록하고 한 번 더 시도합니다.
     */
    suspend fun reserve(context: Context, seat: LibrarySeat, slotId: String, service: SeatService = SeatService.LIBRARY): String = withContext(Dispatchers.IO) {
        val params = listOf("clrIdx" to seat.clrIdx.toString(), "srtIdx" to seat.srtIdx.toString(), "stIdxFull" to slotId)
        // 브라우저처럼 한 번만 보내고 길게 기다립니다 — 예약 오픈 직후엔 서버가 요청을 수십 초 붙들고 있다가 답합니다.
        // 기본 10초에서 끊어 버리면 실제로는 신청됐는데 앱은 실패로 보여주고, 사용자가 다시 눌러 서버를 더 밀어 넣습니다.
        var json = firstJson(context, service.reservePaths, params, referer = BASE + service.applyPage, readTimeoutMs = APPLY_WAIT_MS, logBody = true, write = true)
        if (json.optString("result") != "success" && json.optString("resMsg").contains("기기")) {
            Log.d(TAG, "device not registered here — registering and retrying")
            registerDevice(context, service)
            json = firstJson(context, service.reservePaths, params, referer = BASE + service.applyPage, readTimeoutMs = APPLY_WAIT_MS, logBody = true, write = true)
        }
        val message = cleanMessage(json.optString("resMsg"))
        if (json.optString("result") != "success") {
            throw HanaPortalException.Rejected(message ?: "신청하지 못했습니다")
        }
        message ?: "신청되었습니다"
    }

    suspend fun cancel(context: Context, sreIdx: Int, service: SeatService = SeatService.LIBRARY): String = withContext(Dispatchers.IO) {
        val json = firstJson(
            context, listOf("/main/studyroom/study-cancel.json"), listOf("sreIdx" to sreIdx.toString()),
            referer = BASE + service.applyPage, readTimeoutMs = APPLY_WAIT_MS, logBody = true, write = true,
        )
        val message = cleanMessage(json.optString("resMsg"))
        if (json.optString("result") != "success") {
            throw HanaPortalException.Rejected(message ?: "취소하지 못했습니다")
        }
        message ?: "취소되었습니다"
    }
}
