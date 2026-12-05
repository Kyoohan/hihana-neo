package com.skh.hihanaevo

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiButton
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiChip
import com.skh.hihanaevo.ui.OneUiDivider
import com.skh.hihanaevo.ui.OneUiFormCard
import com.skh.hihanaevo.ui.OneUiTextField
import com.skh.hihanaevo.ui.onPageVariantColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

/*
 * 상벌점 — 포털 마이페이지의 학교 상벌점·생활관 상벌점을 읽기만 합니다.
 *
 * 포털 (2026-11-30 확인):
 * - 목록: POST /main/mypage_penalty/{school|living}/selectPointMemList.json {cp, pageSize}
 *   학생 번호를 비워 보내면 로그인한 본인 것만 줍니다 — 앱은 다른 학생 번호를 보내지 않습니다.
 *   → {result, pst_view_gubun(A 전 학년 / C 이번 학년도만), studentInfo, paging.result[...]}
 *   행: pm_year·pm_grade, pst_dt(발생일), pht_mp(A 상점 / M 벌점 / G 지도 차감), pht_point, ph_cd_name(항목),
 *   pht_cont(내용), p_ph_cd_name(분류), t_mem_name(지도교사), pht_fw_gubun(Y = 전년도 이월), inputdate.
 * - 본인확인: 학생은 상벌점을 보기 전에 본인확인번호 6자리를 한 번 더 넣어야 합니다.
 *   상태 GET /main/login/step-up/status.json?purpose=PENALTY_VIEW → {valid}
 *   확인 POST /main/login/auth/verifyPin {memPinNum, newEnv=false, authPurpose=PENALTY_VIEW} → {result:true} | {retMsg}
 *   확인 없이 목록을 부르면 401 (X-Step-Up-Required). 확인은 로그인 세션에 붙어, 다시 로그인하면 또 묻습니다.
 *   맞은 번호는 (2026-12-05 사용자 요청으로) 비밀번호와 같은 암호화 저장소에 두고 한 번 대신 넣습니다 — [PortalPin].
 * 누계는 포털 화면과 같은 방식: 학년별로 묶어 발생일 순으로 더하고(상점·지도 차감 +, 벌점 −), 맨 위 학년의 최종값이 지금 누계.
 */

enum class PenaltyBoard(val label: String, val dir: String) {
    SCHOOL("학교", "/main/mypage_penalty/school/"),
    LIVING("생활관", "/main/mypage_penalty/living/");

    val page: String get() = dir + "penalty-mem-private.do"
}

enum class PenaltyKind(val label: String) { MERIT("상점"), DEMERIT("벌점"), GUIDANCE("지도 차감") }

data class PenaltyEntry(
    val id: String,
    val year: String?,
    val grade: Int?,
    val date: LocalDate?,
    val registered: String,
    val kind: PenaltyKind,
    val item: String,
    val detail: String?,
    val category: String?,
    val teacher: String?,
    val points: Int,
    val carry: Boolean,
) {
    val signed: Int get() = if (kind == PenaltyKind.DEMERIT) -points else points
}

/** 학년 하나 — 행마다 그때까지의 누계를 붙여 최근 것부터. */
data class PenaltySection(val title: String, val rows: List<Pair<PenaltyEntry, Int>>, val net: Int) {
    private fun sum(kind: PenaltyKind) = rows.filter { !it.first.carry && it.first.kind == kind }.sumOf { it.first.points }
    val merit: Int get() = sum(PenaltyKind.MERIT)
    val demerit: Int get() = sum(PenaltyKind.DEMERIT)
    val guidance: Int get() = sum(PenaltyKind.GUIDANCE)
    val carry: Int get() = rows.filter { it.first.carry }.sumOf { it.first.signed }
}

data class PenaltyRecord(val sections: List<PenaltySection>) {
    val current: PenaltySection? get() = sections.firstOrNull()
}

/** "상 3" · "벌 2" · "0" — 포털과 같은 표기. */
fun penaltyNetLabel(net: Int): String = when {
    net > 0 -> "상 $net"
    net < 0 -> "벌 ${-net}"
    else -> "0"
}

object PenaltyApi {
    private const val BASE = "https://hi.hana.hs.kr"
    private const val PURPOSE = "PENALTY_VIEW"

    class PinRequired : Exception("본인확인번호가 필요합니다")

    /** 이 세션에서 본인확인을 이미 했는지 — 모르면(응답이 이상하면) false 로 두고 목록 요청이 가립니다. */
    suspend fun pinVerified(context: Context): Boolean = withContext(Dispatchers.IO) {
        val raw = HanaPortalClient.get().authenticatedRaw(context, "/main/login/step-up/status.json", listOf("purpose" to PURPOSE))
        runCatching { JSONObject(raw.body).optBoolean("valid", false) }.getOrDefault(false) ||
            runCatching { JSONObject(raw.body).optString("valid") == "true" }.getOrDefault(false)
    }

    /** 본인확인번호 확인 — 맞으면 null, 틀리면 포털 문구. */
    suspend fun verifyPin(context: Context, pin: String): String? =
        verifyPortalPin(context, pin, purpose = PURPOSE, referer = "$BASE/main/login/step-up.do")

    /** 기억한 본인확인번호로 한 번 — [PortalPin.autoVerify]. */
    suspend fun autoVerify(context: Context): Boolean = PortalPin.autoVerify(context, PURPOSE, "$BASE/main/login/step-up.do")

    suspend fun fetch(context: Context, board: PenaltyBoard): PenaltyRecord = withContext(Dispatchers.IO) {
        val client = HanaPortalClient.get()
        suspend fun once() = client.authenticatedRaw(
            context, board.dir + "selectPointMemList.json", listOf("cp" to "1", "pageSize" to "1000"),
            method = "POST", referer = BASE + board.page,
        )
        var raw = once()
        if (raw.code == 401) throw PinRequired()
        var json = runCatching { JSONObject(raw.body) }.getOrNull() ?: throw IllegalStateException("상벌점을 읽지 못했습니다")
        // 세션이 끝났으면 {"result":"expired"} — 다시 로그인하면 본인확인도 풀리므로 그다음은 번호를 묻게 됩니다.
        if (json.optString("result") == "expired") {
            client.relogin(context)
            raw = once()
            if (raw.code == 401) throw PinRequired()
            json = runCatching { JSONObject(raw.body) }.getOrNull() ?: throw IllegalStateException("상벌점을 읽지 못했습니다")
        }
        if (json.optString("result") != "success") {
            throw IllegalStateException(json.optString("resMsg").takeIf { it.isNotBlank() && it != "null" } ?: "상벌점을 읽지 못했습니다")
        }
        parse(json)
    }

    internal fun parse(json: JSONObject): PenaltyRecord {
        val array = json.optJSONObject("paging")?.optJSONArray("result")
        var rows = (0 until (array?.length() ?: 0)).mapNotNull { i -> array?.optJSONObject(i)?.let { entry(it, i) } }
        // 'C' 는 이번 학년도만 — 포털은 nowYear 가 없으면 목록의 가장 큰 학년도로 봅니다.
        if (json.optString("pst_view_gubun") == "C") {
            val now = json.str("nowYear") ?: rows.mapNotNull { it.year }.maxOrNull()
            if (now != null) rows = rows.filter { it.year == now }
        }
        val sections = rows.groupBy { it.grade }
            .toList()
            .sortedByDescending { it.first ?: -1 }
            .map { (grade, list) ->
                val ordered = list.withIndex().sortedWith(
                    compareBy<IndexedValue<PenaltyEntry>>({ it.value.date ?: LocalDate.MIN }, { it.value.registered }, { it.index }),
                ).map { it.value }
                var net = 0
                val withNet = ordered.map { e -> net += e.signed; e to net }
                val years = list.mapNotNull { it.year }.distinct().sortedDescending()
                val title = listOfNotNull(grade?.let { "${it}학년" }, years.takeIf { it.isNotEmpty() }?.joinToString(", ") { "${it}학년도" })
                    .joinToString(" · ").ifEmpty { "기타" }
                PenaltySection(title, withNet.reversed(), net)
            }
        return PenaltyRecord(sections)
    }

    private fun entry(o: JSONObject, index: Int): PenaltyEntry {
        val code = (o.str("t_ph_cd") ?: o.str("ph_cd") ?: "").uppercase()
        val mp = o.str("pht_mp")?.uppercase()
        val kind = when {
            code.startsWith("PT01") || code.startsWith("SPT01") -> PenaltyKind.MERIT
            code.startsWith("PT02") || code.startsWith("SPT02") -> PenaltyKind.DEMERIT
            code.startsWith("PT03") || code.startsWith("SPT03") -> PenaltyKind.GUIDANCE
            mp == "M" -> PenaltyKind.DEMERIT
            mp == "G" -> PenaltyKind.GUIDANCE
            else -> PenaltyKind.MERIT
        }
        val date = (o.str("pst_dt") ?: o.str("inputdate"))?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val item = o.str("ph_cd_name") ?: o.str("pht_cont") ?: "-"
        return PenaltyEntry(
            id = o.str("pht_idx") ?: "row$index",
            year = o.str("pm_year") ?: date?.year?.toString(),
            grade = o.str("pm_grade")?.toIntOrNull(),
            date = date,
            registered = o.str("inputdate").orEmpty(),
            kind = kind,
            item = item,
            detail = o.str("pht_cont")?.takeIf { it != item },
            category = o.str("p_ph_cd_name"),
            teacher = o.str("t_mem_name"),
            points = kotlin.math.abs(o.optDouble("pht_point", 0.0).toInt()),
            carry = o.str("pht_fw_gubun")?.uppercase() == "Y",
        )
    }

    private fun JSONObject.str(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }
}

/**
 * 포털 본인확인번호(6자리) 확인 — POST /main/login/auth/verifyPin {memPinNum, newEnv=false[, authPurpose]}.
 * 상벌점은 authPurpose=PENALTY_VIEW, 개별 공지(시험 고사장)는 포털 화면처럼 authPurpose 없이 보냅니다.
 * 맞으면 null, 틀리면 포털 문구. 맞은 번호는 [PortalPin] 이 기억해 다음부터 자동으로 넣습니다.
 */
internal suspend fun verifyPortalPin(context: Context, pin: String, purpose: String?, referer: String): String? {
    val result = checkPortalPin(context, pin, purpose, referer)
    if (result == null) PortalPin.remember(context, pin)
    return result?.second
}

/** 확인 결과 — 맞으면 null, 아니면 (포털이 번호를 틀렸다고 했는지, 문구). 응답이 이상하면 틀린 것으로 치지 않습니다. */
private suspend fun checkPortalPin(context: Context, pin: String, purpose: String?, referer: String): Pair<Boolean, String>? = withContext(Dispatchers.IO) {
    val params = buildList {
        add("memPinNum" to pin)
        add("newEnv" to "false")
        if (purpose != null) add("authPurpose" to purpose)
    }
    val raw = HanaPortalClient.get().authenticatedRaw(context, "/main/login/auth/verifyPin", params, method = "POST", referer = referer)
    val json = runCatching { JSONObject(raw.body) }.getOrNull() ?: return@withContext false to "본인확인 중 오류가 발생했습니다"
    if (!json.has("result")) return@withContext false to "본인확인 중 오류가 발생했습니다"
    val ok = json.optBoolean("result", false) || json.optString("result") == "true"
    if (ok) null else true to (json.optString("retMsg").takeIf { it.isNotBlank() && it != "null" }
        ?: json.optString("message").takeIf { it.isNotBlank() && it != "null" }
        ?: "본인확인번호가 일치하지 않습니다")
}

/**
 * 본인확인번호 자동 입력 (2026-12-05) — 손으로 넣어 맞은 번호를 하이하나 아이디·비밀번호와 같은 암호화 저장소([HanaCredentialStore])에
 * 두고, 포털이 다시 물을 때 한 번만 대신 넣습니다.
 * - 틀렸다는 답이 오면 그 자리에서 번호를 지웁니다 — 같은 틀린 번호로 다시 보내지 않습니다(틀린 번호가 쌓이면 포털이 막을 수 있음).
 * - 같은 용도로는 10분에 한 번만 시도합니다 — 네트워크 오류 등으로 실패해도 곧바로 되풀이하지 않고, 그때는 번호 입력 칸을 보여 줍니다.
 */
internal object PortalPin {
    private const val GAP_MS = 10 * 60 * 1000L
    private val lastTry = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun remember(context: Context, pin: String) = HanaCredentialStore.setMemPin(context, pin)

    /** 기억한 번호로 한 번 확인 — 됐으면 true. 번호가 없거나, 10분 안에 이미 해 봤거나, 실패하면 false. */
    suspend fun autoVerify(context: Context, purpose: String?, referer: String): Boolean {
        val pin = HanaCredentialStore.memPin(context) ?: return false
        val key = purpose ?: "notice"
        val now = System.currentTimeMillis()
        val prev = lastTry[key]
        if (prev != null && now - prev < GAP_MS) return false
        lastTry[key] = now
        val result = try {
            checkPortalPin(context, pin, purpose, referer)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
        if (result == null) return true
        if (result.first) HanaCredentialStore.setMemPin(context, null)
        return false
    }
}

// MARK: - 화면

private val DemeritRed = Color(0xFFE5484D)

/**
 * 본인확인번호 6자리 입력 — 상벌점 화면과 시험 고사장 불러오기([ExamPinDialog])가 함께 씁니다. [onSubmit] 버튼은 [showButton] 일 때만
 * (다이얼로그는 아래 버튼 줄을 씁니다). 숫자 말고는 받지 않고 6자리에서 멈춥니다.
 */
@Composable
internal fun PortalPinForm(
    description: String,
    pin: String,
    onPinChange: (String) -> Unit,
    error: String?,
    verifying: Boolean,
    onSubmit: () -> Unit,
    showTitle: Boolean = true,
    showButton: Boolean = true,
) {
    if (showTitle) {
        Text("본인확인번호", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
    }
    Text(description, style = MaterialTheme.typography.bodySmall, color = onPageVariantColor())
    Spacer(Modifier.height(12.dp))
    OneUiTextField(
        value = pin,
        onValueChange = { v -> onPinChange(v.filter { it.isDigit() }.take(6)) },
        label = "숫자 6자리",
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
    error?.let {
        Spacer(Modifier.height(6.dp))
        Text(it, style = MaterialTheme.typography.bodySmall, color = DemeritRed)
    }
    if (showButton) {
        Spacer(Modifier.height(12.dp))
        OneUiButton(
            text = if (verifying) "확인 중" else "확인",
            onClick = onSubmit,
            enabled = pin.length == 6 && !verifying,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun PenaltyScreen(onDismiss: () -> Unit, onOpenPortal: (PenaltyBoard) -> Unit, embedded: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var board by remember { mutableStateOf(PenaltyBoard.SCHOOL) }
    val records = remember { mutableStateMapOf<PenaltyBoard, PenaltyRecord>() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var needPin by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }

    suspend fun load(target: PenaltyBoard) {
        loading = true
        error = null
        try {
            // 본인확인이 풀려 있으면 기억한 번호로 한 번만 대신 넣어 봅니다(안 되면 입력 칸).
            if (!PenaltyApi.pinVerified(context) && !PenaltyApi.autoVerify(context)) {
                needPin = true
                return
            }
            records[target] = PenaltyApi.fetch(context, target)
            needPin = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: PenaltyApi.PinRequired) {
            needPin = true
        } catch (e: HanaPortalException.MissingCredentials) {
            error = "하이하나 계정을 먼저 등록해 주세요"
        } catch (e: Exception) {
            error = e.message ?: "불러오지 못했습니다"
        } finally {
            loading = false
        }
    }
    LaunchedEffect(board, attempt) { if (records[board] == null || attempt > 0) load(board) }

    fun submitPin() {
        if (pin.length != 6 || verifying) return
        verifying = true
        pinError = null
        scope.launch {
            val message = runCatching { PenaltyApi.verifyPin(context, pin) }.getOrElse { it.message ?: "본인확인 중 오류가 발생했습니다" }
            verifying = false
            pin = ""
            if (message == null) {
                needPin = false
                records.clear()
                attempt++
            } else {
                pinError = message
            }
        }
    }

    PaneOrFullScreen(
        embedded = embedded,
        title = "상벌점",
        onDismiss = onDismiss,
        actions = { OpenInPortalButton { onOpenPortal(board) } },
    ) { toolbar ->
        val record = records[board]
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = toolbar.calculateTopPadding() + 4.dp, bottom = toolbar.calculateBottomPadding() + 24.dp),
        ) {
            item(key = "chips") {
                Column {
                    OneUiFormCard {
                        HistoryChipRow {
                            PenaltyBoard.entries.forEach { b -> OneUiChip(selected = b == board, onClick = { board = b }, label = "${b.label} 상벌점") }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            if (needPin) {
                item(key = "pin") {
                    OneUiCard(Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth()) {
                        PortalPinForm(
                            description = "포털이 상벌점을 보여 주기 전에 본인확인번호 6자리를 한 번 더 묻습니다. 맞은 번호는 비밀번호처럼 이 기기에 암호화해 두고, 다음부터 자동으로 넣습니다.",
                            pin = pin,
                            onPinChange = { pin = it; pinError = null },
                            error = pinError,
                            verifying = verifying,
                            onSubmit = { submitPin() },
                        )
                    }
                }
            } else if (record == null) {
                item(key = "status") { HistoryStatus(loading, error, true, "상벌점 기록이 없습니다") }
            } else if (record.sections.all { it.rows.isEmpty() }) {
                item(key = "empty") { HistoryStatus(false, null, true, "${board.label} 상벌점 기록이 없습니다") }
            } else {
                record.current?.let { now -> item(key = "summary") { PenaltySummaryCard(board, now) } }
                record.sections.forEach { section ->
                    item(key = "h-${section.title}") {
                        Text(
                            section.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = onPageVariantColor(),
                            modifier = Modifier.padding(start = OneUi.PagePadding + 4.dp, end = OneUi.PagePadding, top = 14.dp, bottom = 6.dp),
                        )
                    }
                    item(key = "s-${section.title}") {
                        OneUiCard(Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth()) {
                            section.rows.forEachIndexed { i, (entry, net) ->
                                if (i > 0) OneUiDivider(startIndent = 0.dp)
                                PenaltyRow(entry, net)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PenaltySummaryCard(board: PenaltyBoard, now: PenaltySection) {
    val color = when {
        now.net > 0 -> MaterialTheme.colorScheme.primary
        now.net < 0 -> DemeritRed
        else -> MaterialTheme.colorScheme.onSurface
    }
    OneUiCard(Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth()) {
        Text("${board.label} 상벌점 누계", style = MaterialTheme.typography.bodySmall, color = onPageVariantColor())
        Text(penaltyNetLabel(now.net), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.height(6.dp))
        val parts = buildList {
            add("상점 ${now.merit}")
            add("벌점 ${now.demerit}")
            if (now.guidance > 0) add("지도 차감 ${now.guidance}")
            if (now.carry != 0) add("이월 ${penaltyNetLabel(now.carry)}")
        }
        Text(
            "${now.title} · " + parts.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = onPageVariantColor(),
        )
    }
}

@Composable
private fun PenaltyRow(entry: PenaltyEntry, net: Int) {
    val color = when (entry.kind) {
        PenaltyKind.DEMERIT -> DemeritRed
        else -> MaterialTheme.colorScheme.primary
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (entry.carry) "전년도 이월" else entry.item,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            val sub = listOfNotNull(
                entry.date?.let { "${it.monthValue}/${it.dayOfMonth}" },
                entry.detail?.takeIf { !entry.carry },
                entry.teacher,
            ).joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = onPageVariantColor())
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Center) {
            Text(
                if (entry.carry) penaltyNetLabel(entry.signed) else "${entry.kind.label} ${entry.points}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Text("누계 ${penaltyNetLabel(net)}", style = MaterialTheme.typography.labelSmall, color = onPageVariantColor())
        }
    }
}
