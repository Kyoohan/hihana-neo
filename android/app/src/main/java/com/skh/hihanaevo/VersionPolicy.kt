package com.skh.hihanaevo

import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skh.hihanaevo.ui.AppIcons
import com.skh.hihanaevo.ui.OneUi
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 사용 중지 버전 (2026-12-02) — 요약 서버 /policy 가 위험하다고 표시한 버전(예: 계정을 잠글 수 있던 버전)이면 하이하나 포털
 * (hi.hana.hs.kr · hh.hana.hs.kr)로 가는 요청을 전부 멈춥니다. 로그인·동기화·시간표·게시판·신청/취소·외출·벌점·웹뷰 자동 로그인이
 * 모두 포털을 거치므로, 받아 둔 시간표·급식·위젯은 그대로 쓰되 포털에는 한 번도 닿지 않게 하는 것이 목표입니다.
 * 사용자(학번·계정)를 막는 기능은 없습니다 — 서버도 버전만 받습니다(summary-worker/src/index.ts 의 policy 위 설명).
 *
 * 정책은 공지 확인(RemoteNoticeStore.pending · checkInBackground)과 같은 때, 같은 15분 제한 안에서 함께 받습니다 — 요청을
 * 따로 늘리지 않으려고. x-install 은 붙이지 않습니다(사용자 수는 공지 요청이 이미 셉니다).
 *
 * 판단 규칙(임의로 정한 값 포함):
 * - 한 번도 받은 적이 없으면 막지 않습니다 — 서버에 닿지 못한 새 설치가 이유 없이 막히지 않게.
 * - 마지막으로 성공한 확인이 7일([STALE_MS])보다 오래되면 막지 않습니다 — 관리자가 정책을 내렸는데 이 기기가 서버에 닿지 못해
 *   영영 막혀 있는 일이 없게. 7일은 '학교 와이파이가 일주일 넘게 요약 서버를 막을 일은 드물다'는 추측으로 정한 값입니다.
 * - 204 는 정책 없음 — 저장해 둔 정책을 지웁니다.
 */
object VersionPolicy {
    private const val TAG = "VersionPolicy"
    private const val ENDPOINT = "https://hihana-summary.kyoohan0711ultra.workers.dev/policy"
    private const val PREFS = "version_policy"
    /** 마지막으로 받은 정책 원문 — 204 면 지웁니다. */
    private const val KEY_RAW = "raw"
    /** 마지막으로 성공한(200·204) 확인 시각. */
    private const val KEY_FETCHED_AT = "fetched_at"
    private const val STALE_MS = 7 * 24 * 60 * 60_000L
    const val DEFAULT_MESSAGE = "이 버전은 사용이 중지되었습니다. 업데이트해 주세요"

    /** 막을 호스트 — 학교 홈페이지(www.hana.hs.kr, 급식 사진)는 포털이 아니라 막지 않습니다. */
    private val PORTAL_HOSTS = setOf("hi.hana.hs.kr", "hh.hana.hs.kr")

    private data class Policy(val blockBelow: String?, val versions: List<String>, val message: String?)

    @Volatile private var appContext: Context? = null
    @Volatile private var loaded = false
    @Volatile private var policy: Policy? = null
    @Volatile private var fetchedAt = 0L

    /** 화면(맨 위 띠)이 구독하는 값 — 막혔으면 보여 줄 문구, 아니면 null. */
    private val bannerState = mutableStateOf<String?>(null)
    val bannerMessage: String? get() = bannerState.value

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build()
    }

    /** 이 앱의 숫자 버전 — "15.5-dev" 처럼 꼬리가 붙어도 15.5 로 봅니다(서버 설명과 같게). */
    private val installedVersion: String get() = BuildConfig.VERSION_NAME.substringBefore('-').trim()

    /** 앱 시작(HiHanaEvoApplication) — 워커·위젯처럼 화면 없이 도는 요청도 컨텍스트 없이 판단할 수 있게 저장값을 미리 읽습니다. */
    fun init(context: Context) {
        ensureLoaded(context)
        refreshState()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun ensureLoaded(context: Context?) {
        if (loaded) return
        val ctx = context?.applicationContext ?: appContext ?: return
        synchronized(this) {
            if (loaded) return
            appContext = ctx
            val p = prefs(ctx)
            policy = p.getString(KEY_RAW, null)?.takeIf { it.isNotBlank() }?.let { parse(it) }
            fetchedAt = p.getLong(KEY_FETCHED_AT, 0L)
            loaded = true
        }
    }

    /** 막혔으면 보여 줄 문구, 아니면 null. 메모리 값만 읽어 요청마다 불러도 가볍습니다. */
    fun blockedMessage(context: Context? = null): String? {
        ensureLoaded(context)
        val p = policy ?: return null
        // 시계를 되돌린 기기(나이가 음수)는 최근 것으로 봅니다 — 15분마다 새로 받으면 시각도 다시 적힙니다.
        if (System.currentTimeMillis() - fetchedAt > STALE_MS) return null
        if (!matches(p, installedVersion)) return null
        return p.message ?: DEFAULT_MESSAGE
    }

    fun blocked(context: Context? = null): Boolean = blockedMessage(context) != null

    /** 포털로 가기 전에 부릅니다 — 막혔으면 [HanaPortalException.VersionBlocked] 를 던집니다(로그인 실패로 세지 않는 예외). */
    fun ensureAllowed(context: Context? = null) {
        blockedMessage(context)?.let { throw HanaPortalException.VersionBlocked(it) }
    }

    fun isPortalHost(host: String): Boolean = host.lowercase() in PORTAL_HOSTS

    /**
     * 포털 OkHttp 클라이언트에 거는 가로채기 — 한 곳에서 모든 포털 요청(로그인 포함)을 보내기 전에 멈춥니다. 인터셉터라 로그인 페이지
     * 요청부터 막혀 [HanaCredentialStore.blockLogin] 까지 가지 않습니다. 동기 호출(execute)만 쓰므로 Exception 이 그대로 호출부로 갑니다.
     */
    val portalInterceptor = Interceptor { chain ->
        val request = chain.request()
        if (isPortalHost(request.url.host)) ensureAllowed()
        chain.proceed(request)
    }

    /** 화면 띠를 지금 값으로 — 복귀할 때(7일이 지났는지 등) 다시 판단합니다. */
    fun refreshState() {
        bannerState.value = blockedMessage()
    }

    /**
     * 서버에서 정책을 받습니다(IO 스레드에서). 200 이면 저장, 204 면 지움, 다른 응답·실패면 저장값을 그대로 둡니다(시각도 그대로 —
     * 7일 기준은 '마지막으로 성공한 확인'부터 셉니다).
     */
    fun refresh(context: Context) {
        ensureLoaded(context)
        val request = Request.Builder().url(ENDPOINT)
            .header("x-app", "hihana-neo")
            .header("x-platform", "android")
            .header("x-version", BuildConfig.VERSION_NAME)
            .build()
        val result: Pair<Int, String?> = try {
            client.newCall(request).execute().use { res: Response ->
                res.code to (if (res.code == 200) res.body?.string() else null)
            }
        } catch (e: Exception) {
            Log.d(TAG, "policy fetch failed: ${e.message}")
            return
        }
        val (code, body) = result
        val now = System.currentTimeMillis()
        when (code) {
            204 -> synchronized(this) {
                policy = null
                fetchedAt = now
                prefs(context).edit().remove(KEY_RAW).putLong(KEY_FETCHED_AT, now).apply()
            }
            200 -> {
                // 읽지 못한 응답은 없던 일로 — 저장해 둔 정책을 망가진 값으로 덮지 않습니다.
                val parsed = body?.let { parse(it) } ?: return
                synchronized(this) {
                    policy = parsed
                    fetchedAt = now
                    prefs(context).edit().putString(KEY_RAW, body).putLong(KEY_FETCHED_AT, now).apply()
                }
            }
            else -> return
        }
        refreshState()
    }

    private fun parse(raw: String): Policy? = runCatching {
        val o = JSONObject(raw)
        val below = o.optString("blockBelow").trim().takeIf { it.isNotEmpty() }
        val versions = o.optJSONArray("versions")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf(String::isNotEmpty) }
        }.orEmpty()
        val message = o.optString("message").trim().takeIf { it.isNotEmpty() }
        if (below == null && versions.isEmpty()) null else Policy(below, versions, message)
    }.getOrNull()

    /** blockBelow 보다 낮거나 versions 에 있으면 해당 — 비교는 AppUpdater 와 같은 숫자 비교(15.5 == 15.5.0). */
    private fun matches(p: Policy, installed: String): Boolean {
        if (p.blockBelow != null && AppUpdater.isNewer(p.blockBelow, installed)) return true
        return p.versions.any { !AppUpdater.isNewer(it, installed) && !AppUpdater.isNewer(installed, it) }
    }
}

/**
 * (2026-12-02) 사용 중지 버전 띠 — 메인 화면 맨 위, 상태 바까지 채운 경고 색 띠 하나: [경고 아이콘 · 문구 · 업데이트].
 * One UI 의 '확인이 필요한' 안내(설정 맨 위의 '소프트웨어 업데이트' 경고 카드, 삼성 계정 확인 필요 띠)처럼 닫기 버튼 없이 늘 떠 있고,
 * 정책이 풀리거나 업데이트하면 사라집니다. 카드(서리 유리)가 아니라 가장자리까지 채운 띠로 둔 것은 사진 배경 위에서도 '앱 전체의 상태'로
 * 읽히게 하려는 것 — 카드로 두면 홈 카드 하나처럼 보여 지나치기 쉽습니다.
 * 문구는 서버가 300자까지 보낼 수 있어 세 줄로 줄이고, 문구를 누르면 전부 펼칩니다.
 * [onBodyHeight] 는 상태 바 아래 부분의 높이(px) — 부르는 쪽이 본문을 이만큼 내립니다.
 */
@Composable
internal fun VersionBlockedBanner(
    message: String,
    onUpdate: () -> Unit,
    onBodyHeight: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember(message) { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxWidth()
            .background(scheme.errorContainer)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { onBodyHeight(it.height) }
                .padding(start = OneUi.PagePadding + 4.dp, end = OneUi.PagePadding, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Warning, contentDescription = null, tint = scheme.error, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = scheme.onErrorContainer,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable { expanded = !expanded },
            )
            Spacer(Modifier.width(12.dp))
            // OneUiButton(compact) 과 같은 크기·굵기의 알약 — 경고 색이라 강조색(primary) 버튼 대신 error 로 직접 칠합니다.
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(scheme.error)
                    .clickable(onClick = onUpdate)
                    .defaultMinSize(minHeight = 36.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("업데이트", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = scheme.onError, maxLines = 1)
            }
        }
    }
}
