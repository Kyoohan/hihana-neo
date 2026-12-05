package com.skh.hihanaevo

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.skh.hihanaevo.ui.AppIcons
import com.skh.hihanaevo.ui.OneUiBadge
import com.skh.hihanaevo.ui.OneUiDialog
import com.skh.hihanaevo.ui.OneUiDialogButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * 원할 때 띄우는 공지 팝업 — 요약 서버 /notice 의 한 건(summary-worker/notice.mjs·관리 도구로 올리고 내림). 업데이트가 아니어도
 * 사용자에게 알릴 것이 있을 때(클래스룸 다시 허용 등) 씁니다. 칸의 뜻은 summary-worker/src/index.ts 의 noticeAdmin 위 설명.
 */
data class RemoteNotice(
    val id: String,
    val title: String,
    val body: String,
    val link: String?,
    val button: String?,
    val postedAt: LocalDate?,
    /** (2026-12-02) action "update" — 버튼이 링크 대신 앱 안 업데이트(정보 화면과 같은 받기·설치)를 엽니다. */
    val update: Boolean = false,
    /** (2026-12-02) 경고 색 제목, 바깥·뒤로 가기로 닫히지 않음(버튼으로만). */
    val urgent: Boolean = false,
    /** (2026-12-02) 닫아도 다음 날(서울 날짜) 다시 — 조건(until·below·os·to)이 맞는 동안, 하루 한 번까지. */
    val repeat: Boolean = false,
    /** (2026-12-02) 앱을 열지 않아도 백그라운드 확인 때 시스템 알림으로 한 번. */
    val push: Boolean = false,
    /** 대상 버전 — 업데이트 확인 결과가 이 버전을 아직 모르는(낡은) 것인지 가릴 때 씁니다. */
    val below: String? = null,
    /**
     * (2026-12-02) [update] 공지일 때 띄우는 순간의 판단 — true 더 새 버전이 있음, false 이미 최신(업데이트 버튼 없이 '확인'만,
     * 다시 띄우지 않음), null 모름(확인한 적이 없거나 실패 — 버튼을 두고, 누르면 정보 화면에서 새로 확인).
     */
    val updateReady: Boolean? = null,
)

object RemoteNoticeStore {
    private const val ENDPOINT = "https://hihana-summary.kyoohan0711ultra.workers.dev/notice"
    private const val PREFS = "remote_notice"
    private const val KEY_SEEN = "seen"
    private const val KEY_CHECKED = "checked_at"
    private const val KEY_INSTALL = "install_id"
    /** 안드로이드 에뮬레이터인지 — 공식 에뮬레이터 이미지(ranchu·goldfish, sdk_gphone)만 봅니다. */
    private val isEmulator: Boolean by lazy {
        android.os.Build.HARDWARE in setOf("ranchu", "goldfish") ||
            android.os.Build.PRODUCT.startsWith("sdk_gphone") || android.os.Build.FINGERPRINT.startsWith("generic")
    }
    /** (2026-12-02) 마지막으로 받은 공지 원문(204 면 빈 문자열) — 15분 안의 복귀·알림 탭에서도 네트워크 없이 다시 판단합니다. */
    private const val KEY_LAST = "last_raw"
    /** (2026-12-02) 백그라운드 확인 시각 — 앱 안 확인(KEY_CHECKED)과 따로 셉니다. */
    private const val KEY_BG_CHECKED = "bg_checked_at"
    /** (2026-12-02) repeat 공지를 닫은 날 — "id|YYYY-MM-DD" 줄들. */
    private const val KEY_CLOSED_DAY = "closed_day"
    /** (2026-12-02) 알림으로 보낸 공지 id — 같은 공지를 두 번 알리지 않게. */
    private const val KEY_PUSHED = "pushed"
    /** 복귀할 때마다 묻지 않게 — 공지는 몇 분 늦어도 됩니다. */
    private const val INTERVAL_MS = 15 * 60_000L
    /** (2026-12-02) 백그라운드 확인 간격 — 5분 알람(BoardWatch)이 깨워도 서버엔 15분에 한 번까지만. */
    private const val BG_INTERVAL_MS = 15 * 60_000L
    private const val KEEP_SEEN = 20
    private val KST: ZoneId = ZoneId.of("Asia/Seoul")

    /** (2026-12-02) 30분 동기화(HanaSyncWorker)와 5분 확인(BoardWatch)이 겹쳐 같은 공지를 두 번 알리지 않게. */
    private val backgroundLock = Mutex()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * 띄울 공지 — 없거나 이미 닫았거나, 기한이 지났거나, 이 빌드가 대상이 아니면 null. 15분 안에 물어봤으면 서버에 묻지 않고
     * 마지막으로 받은 공지로 다시 판단합니다(2026-12-02 — 백그라운드에서 받아 알림으로 보낸 공지를 알림을 눌러 연 앱이 바로
     * 띄우도록. 예전엔 15분 안이면 그냥 null 이었습니다). [network] false 면 서버에 묻지 않습니다(알림 탭).
     */
    suspend fun pending(context: Context, network: Boolean = true): RemoteNotice? = withContext(Dispatchers.IO) {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        // (2026-12-05) 귀가·귀교 보정 — 공지보다 짧게 5분에 한 번까지(관리자가 바꾼 귀가일이 빨리 닿게). 실패는 무시.
        if (network) runCatching { HomeStayRemote.refresh(context) }
        if (network && now - p.getLong(KEY_CHECKED, 0L) >= INTERVAL_MS) {
            // 사용자 수(익명) — 공지를 묻는 김에 무작위 앱 번호·앱 종류·버전을 함께 보냅니다(서버가 하루 한 번만 셈, 개인정보 보호 화면에 안내).
            // 실패하면 마지막으로 받은 공지로 판단합니다 — 다음 복귀 때 다시 묻도록 확인 시각은 성공했을 때만 적습니다.
            if (runCatching { fetch(context, countAsOpen = true) }.getOrNull() != null) p.edit().putLong(KEY_CHECKED, now).apply()
            // (2026-12-02) 사용 중지 버전 정책도 같은 15분 제한 안에서 함께 — 요청을 따로 늘리지 않습니다(x-install 없음). 실패는 무시.
            runCatching { VersionPolicy.refresh(context) }
        }
        val notice = lastNotice(context) ?: return@withContext null
        if (isClosed(context, notice)) return@withContext null
        if (notice.update) notice.copy(updateReady = resolveUpdate(context, notice, network)) else notice
    }

    /**
     * (2026-12-02) 백그라운드 확인 — push 공지를 시스템 알림으로 한 번 보냅니다. HanaSyncWorker(30분)와 BoardWatch(5분 알람)가
     * 부릅니다. x-install 을 붙이지 않습니다 — 서버는 그 번호로 '오늘 앱을 연 사람'을 세므로, 백그라운드에서 붙이면 앱을 열지 않은
     * 사람까지 세어집니다. 앱 안 확인이든 백그라운드 확인이든 15분 안에 물었으면 서버에 묻지 않습니다.
     */
    suspend fun checkInBackground(context: Context) {
        backgroundLock.withLock {
            withContext(Dispatchers.IO) { runCatching { backgroundOnce(context) } }
        }
    }

    private suspend fun backgroundOnce(context: Context) {
        // (2026-12-05) 귀가·귀교 보정도 — 앱을 열지 않아도 위젯·Now Bar 의 귀가 기간이 바뀌게(5분에 한 번까지, 공지 간격과 따로).
        runCatching { HomeStayRemote.refresh(context) }
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val lastAsked = maxOf(p.getLong(KEY_CHECKED, 0L), p.getLong(KEY_BG_CHECKED, 0L))
        if (now - lastAsked < BG_INTERVAL_MS) return
        // (2026-12-02) 사용 중지 버전 정책 — 앱을 열지 않아도 워커가 받아 둬야, 막힌 버전의 백그라운드 동기화가 포털에 닿기 전에 멈추고
        // 관리자가 정책을 내리면 풀립니다. 공지 요청이 실패해도 따로 시도합니다.
        runCatching { VersionPolicy.refresh(context) }
        fetch(context, countAsOpen = false) ?: return
        p.edit().putLong(KEY_BG_CHECKED, now).apply()
        val notice = lastNotice(context) ?: return
        if (!notice.push || notice.id in pushed(context)) return
        // 팝업으로 한 번이라도 본(닫은) 공지는 알리지 않습니다 — repeat 라도 알림은 처음 한 번만, 이미 본 사람에겐 보내지 않습니다.
        if (notice.id in seen(context) || closedDay(context, notice.id) != null) return
        // 업데이트 공지인데 이미 최신이면 알리지 않습니다. 백그라운드에서는 GitHub 를 따로 부르지 않고 마지막 확인 결과만 봅니다
        // (모르면 알림 — 대상 버전은 서버의 below 가 이미 걸렀습니다).
        if (notice.update && resolveUpdate(context, notice, network = false) == false) return
        if (RemoteNoticeNotifier.post(context, notice)) markPushed(context, notice.id)
    }

    /** 서버에 묻고 받은 원문을 KEY_LAST 에 둡니다. 204 면 "" (공지 내림), 다른 응답이면 null(마지막 것을 그대로 둠). */
    private fun fetch(context: Context, countAsOpen: Boolean): String? {
        val request = Request.Builder().url(ENDPOINT)
            .header("x-app", "hihana-neo")
            // 에뮬레이터는 세지 않습니다(2026-12-02) — 시험하며 지웠다 깔 때마다 새 번호가 생겨 사용자 수가 부풀었습니다.
            .apply { if (countAsOpen && !isEmulator) header("x-install", installId(context)) }
            .header("x-platform", "android")
            .header("x-version", BuildConfig.VERSION_NAME)
            .build()
        val raw = client.newCall(request).execute().use { res ->
            when (res.code) {
                200 -> res.body?.string()
                204 -> ""
                else -> null
            }
        } ?: return null
        prefs(context).edit().putString(KEY_LAST, raw).apply()
        return raw
    }

    /** 마지막으로 받은 공지 가운데 이 기기에 해당하는 것 — 날짜가 지났거나(until) 대상이 아니면 null. */
    private fun lastNotice(context: Context): RemoteNotice? {
        val raw = prefs(context).getString(KEY_LAST, null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { parse(JSONObject(raw)) }.getOrNull()
    }

    /**
     * (2026-12-02) 업데이트 공지의 버튼을 둘지 — 마지막 업데이트 확인 결과(AppUpdater 캐시, 정보 화면과 같은 '수동 확인' 기준)로
     * 정합니다. 캐시가 없거나, 공지의 below 보다 낮은 버전까지만 알고 있으면(공지가 말하는 새 버전이 나온 뒤 아직 확인하지 않음)
     * [network] 일 때만 한 번 새로 확인합니다 — 공지가 뜰 때만이라 하루에 많아야 한 번이고, 학교 와이파이처럼 한 IP 를 나눠 쓰는
     * 곳에서 GitHub 비로그인 한도(시간당 60회)를 아끼려 늘 확인하지는 않습니다.
     */
    private suspend fun resolveUpdate(context: Context, notice: RemoteNotice, network: Boolean): Boolean? {
        // 업데이트 저장소가 없는 빌드(직접 설치한 개인 빌드 등)는 버튼을 눌러도 할 수 있는 게 없어 '확인'만.
        if (!AppUpdater.isConfigured) return false
        fun behind(latest: UpdateInfo?) = latest != null && notice.below != null && AppUpdater.isNewer(notice.below, latest.versionName)
        var latest = runCatching { AppUpdater.lastRelease(context) }.getOrNull()
        if (network && (latest == null || (!AppUpdater.isWorthManualInstall(latest) && behind(latest)))) {
            runCatching { AppUpdater.check(context, force = true) }
            latest = runCatching { AppUpdater.lastRelease(context) }.getOrNull()
        }
        return when {
            latest == null -> null
            AppUpdater.isWorthManualInstall(latest) -> true
            // 캐시가 공지의 대상 버전을 아직 모르면 '최신'이라 단정하지 않습니다.
            behind(latest) -> null
            else -> false
        }
    }

    /**
     * 익명 앱 번호 — 처음 부를 때 무작위 UUID 를 만들어 이 기기에만 저장합니다. 이름·학번·계정과 이어지지 않고, 앱을 지우면 사라져
     * 다시 깔면 새 번호입니다. 서버는 이걸 한 번 더 뒤섞어 '오늘·이번 달에 쓴 사람 수'만 셉니다.
     */
    private fun installId(context: Context): String {
        val p = prefs(context)
        p.getString(KEY_INSTALL, null)?.let { return it }
        return java.util.UUID.randomUUID().toString().also { p.edit().putString(KEY_INSTALL, it).apply() }
    }

    /**
     * 팝업을 닫았을 때(버튼이든 바깥이든). 보통 공지는 같은 id 를 다시 띄우지 않고, repeat 공지는 오늘(서울 날짜)만 다시 띄우지
     * 않습니다(2026-12-02). 단, 업데이트 공지인데 이미 최신이었으면 repeat 라도 다시 띄우지 않습니다 — 매일 '업데이트하세요'에
     * 할 수 있는 게 없는 사람을 조르지 않게. 떠 있는 공지 알림도 함께 지웁니다(앱 안에서 읽은 메시지 알림이 사라지는 것과 같게).
     */
    fun markClosed(context: Context, notice: RemoteNotice) {
        if (notice.repeat && !(notice.update && notice.updateReady == false)) {
            val today = LocalDate.now(KST).toString()
            val rows = closedDays(context).filterKeys { it != notice.id } + (notice.id to today)
            prefs(context).edit()
                .putString(KEY_CLOSED_DAY, rows.entries.toList().takeLast(KEEP_SEEN).joinToString("\n") { "${it.key}|${it.value}" })
                .apply()
        } else {
            markSeen(context, notice.id)
        }
        RemoteNoticeNotifier.cancel(context)
    }

    /** 닫은 공지 — 같은 id 는 다시 띄우지 않습니다. 최근 것만 남깁니다. */
    fun markSeen(context: Context, id: String) {
        val list = (seen(context) - id) + id
        prefs(context).edit().putString(KEY_SEEN, list.takeLast(KEEP_SEEN).joinToString("\n")).apply()
    }

    private fun isClosed(context: Context, notice: RemoteNotice): Boolean {
        if (notice.id in seen(context)) return true
        // repeat 가 아닌데 닫은 날만 남아 있는 경우는 없지만(닫으면 seen 으로 감), repeat 는 오늘 닫았으면 닫힌 것.
        return notice.repeat && closedDay(context, notice.id) == LocalDate.now(KST).toString()
    }

    private fun seen(context: Context): List<String> = lines(context, KEY_SEEN)

    private fun pushed(context: Context): List<String> = lines(context, KEY_PUSHED)

    private fun markPushed(context: Context, id: String) {
        val list = (pushed(context) - id) + id
        prefs(context).edit().putString(KEY_PUSHED, list.takeLast(KEEP_SEEN).joinToString("\n")).apply()
    }

    private fun closedDays(context: Context): Map<String, String> =
        lines(context, KEY_CLOSED_DAY).mapNotNull { row ->
            val i = row.lastIndexOf('|')
            if (i <= 0) null else row.substring(0, i) to row.substring(i + 1)
        }.toMap()

    private fun closedDay(context: Context, id: String): String? = closedDays(context)[id]

    private fun lines(context: Context, key: String): List<String> =
        prefs(context).getString(key, null)?.split("\n")?.filter { it.isNotBlank() }.orEmpty()

    internal fun parse(o: JSONObject): RemoteNotice? {
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
        val title = o.optString("title").trim().takeIf { it.isNotEmpty() } ?: return null
        // (2026-12-02) 플랫폼 — "android" 나 빈 칸만. 모르는 값("ios" 등)은 이 앱 대상이 아닌 것으로 봅니다.
        val os = o.optString("os").trim()
        if (os.isNotEmpty() && os != "android") return null
        // 대상 — dev 는 개발 빌드만(먼저 내 폰에서 확인), public 은 일반 빌드, 없으면 모두. 모르는 대상은 띄우지 않습니다.
        val forThisBuild = when (o.optString("to")) {
            "" -> true
            "dev" -> BuildConfig.DEV
            "public" -> !BuildConfig.DEV
            else -> false
        }
        if (!forThisBuild) return null
        val until = o.optString("until").takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (until != null && LocalDate.now(KST).isAfter(until)) return null
        // 버전 대상 — "below": "14.5" 면 14.5 보다 낮은 앱에만(이미 그 버전 이상이면 '업데이트하세요' 안내가 맞지 않음).
        val below = o.optString("below").takeIf { it.isNotBlank() }
        if (below != null && !AppUpdater.isNewer(below, BuildConfig.VERSION_NAME)) return null
        // (2026-12-02) action "update" 면 링크는 쓰지 않습니다(서버도 action 이 있으면 link 를 받지 않음).
        val update = o.optString("action") == "update"
        val link = if (update) null else o.optString("link").takeIf { it.startsWith("https://") }
        val button = o.optString("button").trim()
        return RemoteNotice(
            id = id,
            title = title,
            body = o.optString("body").trim(),
            link = link,
            button = when {
                update -> button.ifEmpty { "업데이트" }
                link != null -> button.ifEmpty { "열기" }
                else -> null
            },
            postedAt = runCatching { Instant.parse(id).atZone(KST).toLocalDate() }.getOrNull(),
            update = update,
            // 서버(noticeAdmin)는 true 일 때만 이 칸을 적습니다 — 칸이 없으면 꺼짐.
            urgent = o.optBoolean("urgent", false),
            repeat = o.optBoolean("repeat", false),
            push = o.optBoolean("push", false),
            below = below,
        )
    }
}

/**
 * (2026-12-02) 공지 알림(push 공지) — 다른 알림(알리미·게시판·외출)처럼 알림 권한·앱 알림 허용을 먼저 봅니다.
 *
 * 채널은 둘로 나눕니다: 보통 공지 "공지"(기본 중요도)와 급한 공지 "중요 공지"(높은 중요도 — 화면 위에 잠깐 뜨는 알림).
 * Android 8 이상은 알림마다 priority 를 줘도 채널 중요도가 이기므로, 같은 채널에서 urgent 만 높게 띄울 방법이 없습니다. 채널을
 * 나누면 One UI 설정의 '알림 카테고리'에서 사용자가 둘을 따로 끄고 켤 수도 있습니다(삼성 메시지의 일반·긴급 메시지 채널과 같은 방식).
 */
object RemoteNoticeNotifier {
    private const val CHANNEL = "notice"
    private const val CHANNEL_URGENT = "notice_urgent"
    /** 서버의 공지는 한 번에 하나라 알림도 한 칸을 다시 씁니다 — 새 공지가 오면 이전 공지 알림을 바꿉니다. */
    private const val NOTIFICATION_ID = 7401

    private fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "공지", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "HiHana Evo 공지를 알립니다"
                },
            )
        }
        if (manager.getNotificationChannel(CHANNEL_URGENT) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_URGENT, "중요 공지", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "바로 확인해야 하는 HiHana Evo 공지를 화면 위에 띄워 알립니다"
                },
            )
        }
    }

    /** 알림을 보냈으면 true — 권한이 없거나 앱 알림이 꺼져 있으면 false(보낸 것으로 치지 않아, 나중에 켜면 그때 알립니다). */
    fun post(context: Context, notice: RemoteNotice): Boolean {
        if (!AlimNotifier.canNotify(context)) return false
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        // 누르면 앱이 열리고 팝업이 뜹니다 — 아직 닫지 않은 공지라 팝업 조건 그대로. 이미 떠 있는 앱이면 onNewIntent 로 바로.
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_NOTICE)
        }
        val pending = PendingIntent.getActivity(
            context, NOTIFICATION_ID, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = notice.body.ifEmpty { if (notice.update) "눌러서 새 버전을 확인하세요." else "눌러서 공지를 확인하세요." }
        val builder = NotificationCompat.Builder(context, if (notice.urgent) CHANNEL_URGENT else CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_hihana)
            .setContentTitle(notice.title)
            .setContentText(text)
            .setSubText(if (notice.urgent) "중요 공지" else "공지")
            .setStyle(NotificationCompat.BigTextStyle().setBigContentTitle(notice.title).bigText(text))
            .setPriority(if (notice.urgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
        manager.notify(NOTIFICATION_ID, builder.build())
        return true
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }
}

/**
 * 공지 팝업 — 업데이트 안내와 같은 One UI 다이얼로그. 링크·업데이트 버튼이 있으면 '닫기 | 버튼', 없으면 '확인' 하나.
 * (2026-12-02) urgent 면 제목을 경고 색으로, '중요' 배지와 경고 아이콘을 달고, 바깥 탭·뒤로 가기로는 닫히지 않습니다(버튼으로만) —
 * One UI 의 '확인이 필요한' 시스템 경고 창(예: 배터리 과열 안내)이 버튼으로만 닫히는 것과 같게.
 */
@Composable
internal fun RemoteNoticeDialog(notice: RemoteNotice, onDismiss: () -> Unit, onUpdate: () -> Unit = {}) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    // 업데이트 공지인데 이미 최신이면(updateReady == false) 버튼을 두지 않습니다 — 눌러도 '최신 버전입니다'뿐이라.
    val showUpdate = notice.update && notice.updateReady != false
    OneUiDialog(
        // OneUiDialog 는 바깥 탭과 뒤로 가기를 모두 onDismissRequest 로 넘기므로, 급한 공지는 여기서 무시하면 버튼으로만 닫힙니다.
        onDismissRequest = if (notice.urgent) ({}) else onDismiss,
        title = notice.title,
        titleColor = if (notice.urgent) scheme.error else Color.Unspecified,
        buttons = when {
            showUpdate -> listOf(
                OneUiDialogButton("닫기", onDismiss),
                OneUiDialogButton(notice.button ?: "업데이트", {
                    onUpdate()
                    onDismiss()
                }),
            )
            notice.link != null -> listOf(
                OneUiDialogButton("닫기", onDismiss),
                OneUiDialogButton(notice.button ?: "열기", {
                    openExternal(context, notice.link)
                    onDismiss()
                }),
            )
            else -> listOf(OneUiDialogButton("확인", onDismiss))
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (notice.urgent) {
                Icon(AppIcons.Warning, contentDescription = null, tint = scheme.error, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                OneUiBadge("중요", container = scheme.errorContainer, content = scheme.onErrorContainer)
            } else {
                OneUiBadge("공지")
            }
            notice.postedAt?.let {
                Spacer(Modifier.width(8.dp))
                Text("${it.monthValue}월 ${it.dayOfMonth}일", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
        }
        if (notice.body.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            // 긴 공지도 버튼이 화면 밖으로 밀리지 않게 본문만 스크롤.
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(notice.body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface.copy(alpha = 0.9f))
            }
        }
    }
}
