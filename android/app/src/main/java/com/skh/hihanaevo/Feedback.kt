package com.skh.hihanaevo

import android.content.Context
import android.os.Build
import android.os.Process
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiButton
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiCheckbox
import com.skh.hihanaevo.ui.OneUiFullScreen
import com.skh.hihanaevo.ui.OneUiSectionTitle
import com.skh.hihanaevo.ui.OneUiTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * 의견 보내기 (2026-12-02) — 'HiHana Evo 정보'에서 버그 제보·의견을 요약 서버(/feedback)로 보냅니다. 개발자는 '하이하나 관리자'
 * 앱에서 읽습니다. 학생들은 GitHub 계정이 거의 없어 앱 안에서 바로 보내게 했습니다(사용자 결정).
 *
 * '기기 정보와 앱 기록 함께 보내기'(기본 켬, 삼성 멤버스 오류 신고처럼)를 켜면 아래 두 가지를 붙입니다. 보내기 전에 그대로 볼 수 있습니다.
 *  - 기기 정보: 앱 버전·종류, 안드로이드 버전, 기종, 하이하나 연동 여부, 자동 로그인이 멈췄는지, 마지막 동기화 시각.
 *  - 앱 기록: 이 앱이 남긴 로그(logcat --pid, 최근 400줄) — 다른 앱 기록은 읽을 수 없고 읽지도 않습니다.
 * 둘 다 아이디·비밀번호·학번(다섯 자리 숫자)·이메일 꼴을 가린 뒤 보냅니다. 이름은 로그에 남기지 않으므로 따로 가리지 않습니다.
 */
object Feedback {
    private const val ENDPOINT = "https://hihana-summary.kyoohan0711ultra.workers.dev/feedback"
    private const val LOG_LINES = 400
    private const val MAX_MESSAGE = 2000

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** 앱 종류 — 정보 화면의 버전 옆 표시와 같게. */
    private val edition: String get() = when {
        BuildConfig.DEV -> "개발"
        else -> "정식"
    }

    val version: String get() = BuildConfig.VERSION_NAME

    suspend fun info(context: Context): String {
        val app = context.applicationContext
        val synced = PlanStore.lastSyncAt(app).takeIf { it > 0 }?.let {
            DateTimeFormatter.ofPattern("M/d HH:mm").format(Instant.ofEpochMilli(it).atZone(ZoneId.of("Asia/Seoul")))
        } ?: "없음"
        val metrics = app.resources.displayMetrics
        return listOf(
            "앱" to "HiHana Evo $version ($edition)" + if (BuildConfig.DEV_BUILD > 0) " · 빌드 ${BuildConfig.DEV_BUILD}" else "",
            "안드로이드" to "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
            "기종" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "화면" to "${(metrics.widthPixels / metrics.density).toInt()}×${(metrics.heightPixels / metrics.density).toInt()}dp",
            "하이하나 연동" to if (HanaCredentialStore.hasCredentials(app)) "됨" else "안 됨",
            "자동 로그인" to (HanaCredentialStore.loginBlocked(app)?.let { "멈춤 — $it" } ?: "정상"),
            "마지막 동기화" to synced,
        ).joinToString("\n") { (k, v) -> "$k: $v" }.let { scrub(app, it) }
    }

    /** 이 앱이 남긴 로그 — 자기 프로세스 것만(안드로이드가 다른 앱 로그는 주지 않음). */
    fun log(context: Context): String = runCatching {
        val proc = ProcessBuilder("logcat", "-d", "-v", "time", "-t", LOG_LINES.toString(), "--pid=${Process.myPid()}")
            .redirectErrorStream(true).start()
        val text = proc.inputStream.bufferedReader().use { it.readText() }
        proc.waitFor(3, TimeUnit.SECONDS)
        scrub(context.applicationContext, text.trim())
    }.getOrElse { "로그를 읽지 못했습니다: ${it.message}" }

    /** 아이디·비밀번호·학번·이메일 꼴을 가립니다. */
    fun scrub(context: Context, text: String): String {
        var out = text
        HanaCredentialStore.memPwd(context)?.takeIf { it.length >= 4 }?.let { out = out.replace(it, "<비밀번호>") }
        HanaCredentialStore.memId(context)?.takeIf { it.length >= 3 }?.let { out = out.replace(it, "<아이디>", ignoreCase = true) }
        out = out.replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "<이메일>")
        out = out.replace(Regex("(?<![\\d.:])\\d{5}(?![\\d.:])"), "<학번>")
        out = out.replace(Regex("(?i)(bearer|token|memPinNum|mem_pwd)([=: ]+)\\S+"), "$1$2<가림>")
        return out
    }

    /** 보내기 — 실패하면 사용자에게 보일 문구. */
    suspend fun send(context: Context, message: String, contact: String, withDetails: Boolean): String? = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("message", message.trim().take(MAX_MESSAGE))
            .put("contact", contact.trim())
            .put("platform", "android")
            .put("version", "$version ($edition)")
            .put("build", if (BuildConfig.DEV_BUILD > 0) BuildConfig.DEV_BUILD.toString() else "")
        if (withDetails) {
            body.put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
                .put("os", "Android ${Build.VERSION.RELEASE}")
                .put("info", info(context))
                .put("log", log(context))
        }
        val request = Request.Builder().url(ENDPOINT).header("x-app", "hihana-neo")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
        runCatching {
            client.newCall(request).execute().use { r ->
                when {
                    r.isSuccessful -> null
                    r.code == 429 -> "잠시 뒤에 다시 보내 주세요. 한 시간에 다섯 번까지 보낼 수 있습니다."
                    else -> "보내지 못했습니다 (${r.code})."
                }
            }
        }.getOrElse { "인터넷에 연결되어 있는지 확인해 주세요." }
    }
}

/** 의견 보내기 화면 — 글, 답장 받을 연락처(선택), 기기 정보·앱 기록 함께 보내기(기본 켬, 미리 보기). */
@Composable
internal fun FeedbackScreen(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var withDetails by remember { mutableStateOf(true) }
    var showDetails by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(showDetails) {
        if (showDetails && details == null) {
            details = withContext(Dispatchers.IO) { Feedback.info(context) + "\n\n── 앱 기록 ──\n" + Feedback.log(context) }
        }
    }

    OneUiFullScreen(title = "의견 보내기", onDismiss = onDismiss, frosted = true) { toolbar ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(
                    start = OneUi.PagePadding,
                    end = OneUi.PagePadding,
                    top = toolbar.calculateTopPadding() + 4.dp,
                    bottom = toolbar.calculateBottomPadding() + 32.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "고장 난 곳, 불편한 점, 있었으면 하는 기능을 적어 주세요. 만든 사람이 직접 읽습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = OneUi.RowPadding),
            )
            OneUiCard(modifier = Modifier.fillMaxWidth()) {
                OneUiTextField(
                    value = message,
                    onValueChange = { message = it.take(2000); error = null },
                    label = "내용",
                    singleLine = false,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                )
                Spacer(Modifier.height(8.dp))
                OneUiTextField(
                    value = contact,
                    onValueChange = { contact = it.take(100) },
                    label = "답장 받을 연락처 (선택)",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OneUiCard(modifier = Modifier.fillMaxWidth(), onClick = { withDetails = !withDetails }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("기기 정보와 앱 기록 함께 보내기", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "앱 버전·기종과 이 앱이 남긴 최근 기록입니다. 아이디·학번·이메일은 가려서 보냅니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    OneUiCheckbox(withDetails)
                }
            }
            if (withDetails) {
                Text(
                    if (showDetails) "보낼 내용 숨기기" else "보낼 내용 보기",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = OneUi.RowPadding).clickable { showDetails = !showDetails },
                )
                if (showDetails) {
                    OneUiSectionTitle("보낼 내용")
                    OneUiCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            details ?: "모으는 중…",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        )
                    }
                }
            }
            error?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = OneUi.RowPadding))
            }
            OneUiButton(
                text = if (sending) "보내는 중…" else "보내기",
                enabled = message.isNotBlank() && !sending,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    sending = true
                    error = null
                    scope.launch {
                        val failure = Feedback.send(context, message, contact, withDetails)
                        sending = false
                        if (failure == null) {
                            Toast.makeText(context, "보냈습니다. 고맙습니다.", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        } else {
                            error = failure
                        }
                    }
                },
            )
        }
    }
}
