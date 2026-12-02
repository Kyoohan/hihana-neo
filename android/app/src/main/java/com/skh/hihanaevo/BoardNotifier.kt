package com.skh.hihanaevo

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * 게시판 새 글 알림 — 게시판마다 켜고 끌 수 있고, 켜진 게시판만 주기 동기화([worker.HanaSyncWorker])에서
 * 새로 받아 마지막으로 본 글 이후의 글만 알립니다.
 *
 * "본 글"의 기준은 두 가지입니다: (1) 알림을 이미 보낸 글, (2) 앱 안에서 그 게시판 목록을 실제로 연 시점의 글.
 * 게시판을 처음 켤 때는 지금 있는 글을 전부 본 것으로 처리해, 켜자마자 옛 글 수십 건이 쏟아지지 않게 합니다.
 */
object BoardNotifier {

    const val CHANNEL_ID = "board"
    const val EXTRA_OPEN_POST_URL = "com.skh.hihanaevo.OPEN_POST_URL"
    const val EXTRA_OPEN_BOARD = "com.skh.hihanaevo.OPEN_BOARD"

    private const val PREFS_NAME = "board_notify"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SEEN_PREFIX = "seen_"
    private const val MAX_KEEP = 300
    private const val KEY_PENDING_PREFIX = "pending_"
    private const val MAX_PENDING = 20

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // MARK: 설정

    fun enabledCategories(context: Context): Set<BoardCategory> {
        val raw = prefs(context).getStringSet(KEY_ENABLED, emptySet()).orEmpty()
        return BoardCategory.entries.filter { it.bmtIdx.toString() in raw }.toSet()
    }

    fun isEnabled(context: Context, category: BoardCategory): Boolean = category in enabledCategories(context)

    fun setEnabled(context: Context, category: BoardCategory, enabled: Boolean) {
        val current = prefs(context).getStringSet(KEY_ENABLED, emptySet()).orEmpty().toMutableSet()
        if (enabled) current += category.bmtIdx.toString() else current -= category.bmtIdx.toString()
        prefs(context).edit().putStringSet(KEY_ENABLED, current).commit()
        // 처음 켜면 5분 확인을 걸고, 다 끄면 거둡니다.
        BoardWatch.schedule(context)
    }

    // MARK: 본 글

    private fun seenKey(category: BoardCategory) = KEY_SEEN_PREFIX + category.bmtIdx

    private fun hasBaseline(context: Context, category: BoardCategory): Boolean =
        prefs(context).contains(seenKey(category))

    private fun seen(context: Context, category: BoardCategory): Set<String> =
        OrderedKeyList.read(prefs(context), seenKey(category)).toSet()

    /**
     * 알림을 보낸(또는 기준선으로 잡은) 글을 기록합니다 — 앱에서 글을 봤는지와는 무관합니다.
     * (2026-12-02 점검) 순서 없는 StringSet 대신 순서 있는 목록([OrderedKeyList])으로 저장합니다 — 예전엔 300개로 자를 때
     * 아무 키나 빠져, 첫 쪽에 아직 있는 글(특히 오래 걸려 있는 공지)이 다시 새 글로 알림이 갈 수 있었습니다.
     * 넘긴 [posts] 는 맨 뒤(최근)로 옮겨져 잘릴 때 남습니다. 기존 집합 값은 첫 저장 때 버리는 키 없이 옮겨집니다.
     */
    fun markSeen(context: Context, category: BoardCategory, posts: List<HanaBoardPost>) {
        if (posts.isEmpty() && hasBaseline(context, category)) return
        OrderedKeyList.touch(prefs(context), seenKey(category), posts.map { it.key }, MAX_KEEP)
    }

    private val HanaBoardPost.key: String get() = "$bmtIdx:$bdIdx"

    // MARK: 아직 알림창에 남은 글

    /**
     * (2026-12-02 점검) 게시판마다 알림 한 칸(같은 id)을 다시 쓰므로, 10:00 에 A 글 알림이 떠 있는 채로 10:05 에 B 글이 오면
     * A 가 알림창에서 조용히 사라졌습니다. 그래서 알림에 담은 글(제목·주소)을 따로 적어 두고, 다음 알림을 만들 때 그
     * 알림이 아직 알림창에 떠 있으면 그 글들을 새 글과 합쳐 "새 글 n건"으로 다시 띄웁니다(Gmail 의 계정별 묶음 알림과 같은 방식).
     * 사용자가 알림을 누르거나 밀어 지운 뒤라면 목록은 버립니다 — 그래서 '열었을 때 비우기' 같은 별도 연결이 필요 없습니다.
     */
    private class PendingPost(val key: String, val title: String, val url: String)

    private fun pendingKey(category: BoardCategory) = KEY_PENDING_PREFIX + category.bmtIdx

    private fun notificationId(category: BoardCategory) = CHANNEL_ID.hashCode() + category.bmtIdx

    /** 지금 알림창에 떠 있는 이 게시판 알림에 담긴 글 — 그사이 앱에서 읽은 글은 뺍니다. 알림이 없으면 빈 목록. */
    private fun stillShown(
        context: Context,
        manager: NotificationManager,
        category: BoardCategory,
        posts: List<HanaBoardPost>,
    ): List<PendingPost> {
        val showing = runCatching { manager.activeNotifications.any { it.id == notificationId(category) } }.getOrDefault(false)
        if (!showing) return emptyList()
        val array = prefs(context).getString(pendingKey(category), null)
            ?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return emptyList()
        val current = posts.associateBy { it.key }
        return (0 until array.length()).mapNotNull { index ->
            val row = array.optJSONObject(index) ?: return@mapNotNull null
            val key = row.optString("k").ifEmpty { return@mapNotNull null }
            if (current[key]?.let { BoardReadStore.isRead(context, it) } == true) return@mapNotNull null
            PendingPost(key, row.optString("t"), row.optString("u"))
        }
    }

    private fun savePending(context: Context, category: BoardCategory, items: List<PendingPost>) {
        val array = JSONArray()
        items.forEach { array.put(JSONObject().put("k", it.key).put("t", it.title).put("u", it.url)) }
        prefs(context).edit().putString(pendingKey(category), array.toString()).apply()
    }

    // MARK: 알림

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "게시판 새 글", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "선택한 게시판에 새 글이 올라오면 알립니다"
                },
            )
        }
    }

    /**
     * 새로 받은 [posts] 중 본 적 없는 글을 알립니다. 게시판을 켠 뒤 첫 확인이면 알리지 않고 기준선만 잡습니다.
     * 새 글이 하나면 제목을, 여럿이면 "n건" 요약 + 제목 목록을 한 알림으로 보냅니다.
     */
    suspend fun process(context: Context, category: BoardCategory, posts: List<HanaBoardPost>) {
        if (posts.isEmpty()) return
        if (!hasBaseline(context, category)) {
            markSeen(context, category, posts)
            return
        }
        val seenKeys = seen(context, category)  // 글마다 저장소를 다시 읽지 않게 한 번만
        val fresh = posts.filter { it.key !in seenKeys }
        if (fresh.isEmpty()) return
        // (2026-12-02 점검) 새 글만이 아니라 지금 받은 첫 쪽 전부를 '최근'으로 옮깁니다 — 이미 본 글이라 의미는 같고,
        // 첫 쪽에 걸린 글의 키가 300개 한도에서 잘려 다시 알림이 가는 일을 막습니다.
        markSeen(context, category, posts)

        if (!AlimNotifier.canNotify(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return

        // (2026-12-02 점검) 아직 알림창에 남은 이전 글과 합칩니다 — 최근 글이 위로, 같은 글은 한 번만.
        val shown = (fresh.map { PendingPost(it.key, it.title, it.url) } + stillShown(context, manager, category, posts))
            .distinctBy { it.key }
            .take(MAX_PENDING)
        savePending(context, category, shown)

        val first = fresh.first()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_BOARD)
            putExtra(EXTRA_OPEN_BOARD, category.ordinal)
            // 한 건이면 그 글을 바로 열고, 여럿이면(이전 알림과 합친 경우 포함) 게시판 목록으로 갑니다.
            if (shown.size == 1) putExtra(EXTRA_OPEN_POST_URL, first.url)
        }
        val pending = PendingIntent.getActivity(
            context,
            category.bmtIdx * 100_000 + (first.bdIdx and 0xFFFF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_hihana)
            .setContentIntent(pending)
            .setAutoCancel(true)
        if (shown.size == 1) {
            // 한 건이면 제목을 크게, 그 아래 AI 한 줄 요약을 — 펼치면 자세한 요약까지 보입니다.
            // 요약 서버가 늦거나 실패하면 본문 앞부분으로 대신하고, 그것도 안 되면 게시판 이름만 둡니다.
            val postTitle = first.title.ifEmpty { "(제목 없음)" }
            val detail = runCatching { HanaPostApi.detail(context, first.url) }.getOrNull()
            val summary = detail?.takeIf { PostSummarizer.isEnabled(context) }?.let { d ->
                // 이미지뿐인 가정통신문은 이미지를 읽느라 오래 걸릴 수 있어 넉넉히 기다립니다(백그라운드라 화면을 막지 않음).
                withTimeoutOrNull(90_000) {
                    runCatching { PostSummarizer.ensure(context, PostSummarizer.key(first.url), d.title.ifEmpty { first.title }, d.text, d.images, first.url, d.date ?: first.date) }.getOrNull()
                }
            }
            val short = summary?.line ?: detail?.let { HanaPostApi.excerpt(it.text) }?.takeIf { it.isNotBlank() } ?: "${category.label} 새 글"
            val long = if (summary != null && summary.points.isNotEmpty()) {
                summary.line + "\n" + summary.points.joinToString("\n") { "• $it" }
            } else {
                short
            }
            builder.setContentTitle(postTitle)
                .setSubText(category.label)
                .setContentText(short)
                .setStyle(NotificationCompat.BigTextStyle().setBigContentTitle(postTitle).bigText(long))
        } else {
            builder.setContentTitle("${category.label} 새 글 ${shown.size}건")
                .setContentText(first.title.ifEmpty { "(제목 없음)" })
            // 여러 건이면 알림은 제목 목록으로 두고, 목록에서 바로 보이도록 한 줄 요약만 미리 받아 둡니다.
            // 요약은 이번에 새로 온 글만 — 이전 알림의 글은 그때 이미 받아 두었습니다.
            withTimeoutOrNull(180_000) { PostSummarizer.prefetch(context, fresh.take(6)) }
            val inbox = NotificationCompat.InboxStyle()
            shown.take(6).forEach { inbox.addLine(it.title.ifEmpty { "(제목 없음)" }) }
            if (shown.size > 6) inbox.setSummaryText("외 ${shown.size - 6}건")
            builder.setStyle(inbox)
        }
        manager.notify(notificationId(category), builder.build())
    }
}
