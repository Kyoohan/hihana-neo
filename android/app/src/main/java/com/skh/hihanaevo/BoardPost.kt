package com.skh.hihanaevo

import com.skh.hihanaevo.ui.onPageVariantColor
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.text.Html
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiButton
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiDivider
import com.skh.hihanaevo.ui.OneUiFullScreen
import com.skh.hihanaevo.ui.OneUiGroupColumn
import com.skh.hihanaevo.ui.OneUiLoading
import com.skh.hihanaevo.ui.OneUiTextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Semaphore
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

// MARK: - 게시글 상세 (포털 JSON)

data class HanaPostFile(val name: String, val sizeLabel: String?, val url: String)

data class HanaPostDetail(
    val title: String,
    val writer: String?,
    val date: String?,
    val views: Int?,
    /** 포털 편집기가 만든 본문 HTML — 이미지·표가 들어 있어 웹뷰로 그립니다. */
    val html: String,
    /** 요약·알림용 순수 텍스트. */
    val text: String,
    /** 본문 이미지 주소 — 가정통신문처럼 본문이 이미지뿐인 글은 요약 서버가 이미지 속 글자를 읽습니다. */
    val images: List<String>,
    val files: List<HanaPostFile>,
)

/** 게시글 댓글 한 건 — [replies] 는 그 댓글에 달린 답글(한 단계). */
data class HanaComment(
    val id: Long,
    val writer: String,
    val date: String?,
    val content: String,
    val deleted: Boolean,
    val replies: List<HanaComment> = emptyList(),
    /** 선생님 답변(포털의 'A' 표시 목록) — 댓글과 따로 옵니다. */
    val answer: Boolean = false,
)

object HanaPostApi {
    private const val BASE = "https://hi.hana.hs.kr"

    /**
     * 댓글 목록 — 포털 글 화면이 열릴 때 스스로 부르는 조회(board_re_list.json, brtGubun=C)와 같은 요청입니다.
     * 읽기만 합니다: 댓글 쓰기·수정·삭제 요청은 앱에 없습니다. 답글(bd_rep_depth 1)은 bd_ord 가 가리키는 댓글 아래로 묶습니다.
     */
    suspend fun comments(context: Context, url: String): List<HanaComment> {
        val (bmt, bd) = postIds(url) ?: return emptyList()
        // 답변(R) 목록은 답변 기능이 있는 게시판에만 있어, 실패하면 조용히 비웁니다.
        val answers = runCatching { reList(context, url, bmt, bd, "R") }.getOrDefault(emptyList())
            .map { it.copy(answer = true, replies = emptyList()) }
        return answers + reList(context, url, bmt, bd, "C")
    }

    /** board_re_list.json — brtGubun C(댓글)·R(답변). 포털 글 화면이 열릴 때 부르는 조회와 같습니다. */
    private suspend fun reList(context: Context, url: String, bmt: Long, bd: Long, gubun: String): List<HanaComment> {
        val raw = HanaPortalClient.get().authenticatedText(
            context,
            "/main/board/$bmt/$bd/board_re_list.json",
            params = listOf("brtGubun" to gubun),
            method = "POST",
            referer = url,
        )
        val root = JSONObject(raw)
        if (root.optString("result") != "success") return emptyList()
        val list = root.optJSONObject("paging")?.optJSONArray("result") ?: return emptyList()
        data class Row(val c: HanaComment, val depth: Int, val parent: Long)
        val rows = (0 until list.length()).mapNotNull { i ->
            val o = list.optJSONObject(i) ?: return@mapNotNull null
            fun str(k: String) = o.optString(k).takeIf { !o.isNull(k) && it.isNotBlank() && it != "null" }
            Row(
                HanaComment(
                    id = o.optLong("brt_idx"),
                    writer = str("brt_writer").orEmpty(),
                    date = str("inputdate")?.take(16),
                    // 포털이 &lt; 같은 엔티티로 저장해 둡니다 — 글자로 되돌립니다(줄바꿈은 그대로).
                    content = str("brt_content")?.let { Html.fromHtml(it.replace("\n", "<br>"), Html.FROM_HTML_MODE_LEGACY).toString().trim() }.orEmpty(),
                    deleted = str("brt_del_yn") == "Y",
                ),
                depth = o.optInt("bd_rep_depth"),
                parent = o.optLong("bd_ord"),
            )
        }
        val replies = rows.filter { it.depth > 0 }.groupBy({ it.parent }, { it.c })
        return rows.filter { it.depth == 0 }.map { it.c.copy(replies = replies[it.c.id].orEmpty()) }
    }

    /** 글 주소에서 (게시판 번호, 글 번호) — /main/board/7/3814/board_view.do 또는 ?bmtIdx=7&bdIdx=3814. */
    fun postIds(url: String): Pair<Long, Long>? {
        Regex("""/board/(\d+)/(\d+)/""").find(url)?.let { return it.groupValues[1].toLong() to it.groupValues[2].toLong() }
        val bmt = Regex("""bmtIdx=(\d+)""").find(url)?.groupValues?.get(1)?.toLongOrNull()
        val bd = Regex("""bdIdx=(\d+)""").find(url)?.groupValues?.get(1)?.toLongOrNull()
        return if (bmt != null && bd != null) bmt to bd else null
    }

    /** board_view.do 는 인증된 요청에 JSON(boardVo)으로 답합니다 — 본문·첨부를 그대로 꺼냅니다. */
    /**
     * 글 본문. 가끔 열리지 않던 것(2026-11-25 사용자 제보) 대비로 한 번 더 시도합니다 — 원인을 폰에서 재현하지 못해, 생길 수 있는
     * 경우를 모두 덮습니다: 응답을 읽지 못하면(세션이 끊겼는데 로그인 페이지도 만료 JSON 도 아닌 응답, 다른 요청의 재로그인과 겹쳐
     * 세션이 바뀐 경우, 빈 응답) 새로 로그인한 뒤 다시, 연결 문제(시간 초과 등)면 잠깐 쉬고 그대로 다시.
     */
    suspend fun detail(context: Context, url: String): HanaPostDetail {
        return try {
            parse(HanaAcademicApi.fetchBoardDetail(context, url))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: HanaPortalException.MissingCredentials) {
            throw e
        } catch (e: HanaPortalException.LoginFailed) {
            // 비밀번호가 틀린 경우 — 다시 로그인하면 실패가 한 번 더 쌓여 하이하나의 5회 실패 잠금에 가까워집니다.
            throw e
        } catch (e: HanaPortalException.VersionBlocked) {
            // (2026-12-02) 사용 중지 버전 — 아래의 '다시 로그인하고 한 번 더'로 넘기지 않고 그대로 알립니다.
            throw e
        } catch (e: java.io.IOException) {
            Log.w("BoardPost", "detail: network, retry", e)
            kotlinx.coroutines.delay(600)
            parse(HanaAcademicApi.fetchBoardDetail(context, url))
        } catch (e: Exception) {
            Log.w("BoardPost", "detail: unreadable, relogin and retry", e)
            HanaPortalClient.get().relogin(context)
            parse(HanaAcademicApi.fetchBoardDetail(context, url))
        }
    }

    /** 응답에 글이 없을 때 — [reason] 은 화면에 보일 짧은 문구, [detail] 은 원인을 찾을 때 볼 기술 정보(HTTP 본문 앞부분 등). */
    class Unreadable(val reason: String, val detail: String) : Exception("$reason · $detail")

    fun parse(raw: String): HanaPostDetail {
        if (raw.isBlank()) throw Unreadable("학교 서버가 빈 응답을 보냈습니다", "빈 응답")
        val root = runCatching { JSONObject(raw) }.getOrNull()
            ?: throw Unreadable("게시글 응답을 읽지 못했습니다", "JSON 아님 ${raw.length}자 · " + raw.take(80).replace(Regex("\\s+"), " "))
        val vo = root.optJSONObject("boardVo") ?: throw Unreadable(
            root.optString("resMsg").takeIf { it.isNotBlank() && it != "null" } ?: "게시글 응답을 읽지 못했습니다",
            "boardVo 없음 · result=" + root.optString("result").ifBlank { "-" } + " · " + raw.take(80),
        )
        fun str(key: String) = vo.optString(key).takeIf { !vo.isNull(key) && it.isNotBlank() && it != "null" }
        val html = str("bd_content").orEmpty()
        val files = vo.optJSONArray("fileList")?.let { list ->
            (0 until list.length()).mapNotNull { i ->
                val f = list.optJSONObject(i) ?: return@mapNotNull null
                val src = f.optString("file_src").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                HanaPostFile(
                    name = f.optString("orignl_file_nm").ifBlank { src.substringAfterLast('/') },
                    sizeLabel = f.optString("file_size_nm").takeIf { it.isNotBlank() },
                    url = if (src.startsWith("http")) src else BASE + src,
                )
            }
        }.orEmpty()
        return HanaPostDetail(
            title = str("bd_title")?.let(::plainText).orEmpty(),
            writer = str("bd_writer") ?: str("in_mem_name"),
            date = str("inputdate")?.take(16),
            views = vo.optInt("bd_view", -1).takeIf { it >= 0 },
            html = html,
            text = plainText(html),
            images = Regex("<img[^>]+src\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).findAll(html)
                .map { Html.fromHtml(it.groupValues[1], Html.FROM_HTML_MODE_LEGACY).toString().trim() }
                .map { if (it.startsWith("http")) it else BASE + (if (it.startsWith("/")) it else "/$it") }
                .distinct()
                .toList(),
            files = files,
        )
    }

    /** 본문 HTML → 문단 줄바꿈만 살린 텍스트. 이미지 자리 표시 문자(￼)와 연속 빈 줄은 걷어 냅니다. */
    fun plainText(html: String): String =
        Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT).toString()
            .replace('￼', ' ')
            .replace(' ', ' ')
            .lines()
            .map { it.trim() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

    /** 알림 한 칸에 넣을 본문 앞부분 — 인사말 한 줄 정도는 건너뛸 만큼 넉넉히 자릅니다. */
    fun excerpt(text: String, max: Int = 220): String {
        val flat = text.replace(Regex("\\s+"), " ").trim()
        return if (flat.length <= max) flat else flat.take(max).trimEnd() + "…"
    }
}

// MARK: - AI 요약 (Cloudflare Workers AI)

/**
 * 목록에 붙는 한 줄([line])과 글 화면 위의 자세한 요약([points]). [ai] 가 false 면 예전 버전이 짧은 글에 본문 앞부분을
 * 넣어 둔 것 — 요약이 아니라서 다시 받습니다.
 */
data class PostSummary(
    val line: String,
    val points: List<String>,
    val ai: Boolean = true,
    /** 글에 적힌 날짜 있는 일정(마감·행사) — 홈·일정 탭의 통합 일정([BoardAgendaStore])에 올립니다. */
    val events: List<PostEvent> = emptyList(),
)

/**
 * 게시글 요약. 요약 서버(summary-worker)가 글 내용마다 한 번만 AI 로 만들고 보관해 모든 사용자가 나눠 씁니다.
 * 앱은 받은 요약을 글마다 기기에 저장해 두어, 목록·글 화면·알림 어디서든 다시 요청하지 않습니다.
 * 짧은 글도 목록 한 줄의 길이·말투를 맞추려고 AI 로 요약합니다.
 */
object PostSummarizer {
    private const val TAG = "PostSummary"
    private const val ENDPOINT = "https://hihana-summary.kyoohan0711ultra.workers.dev/summarize"
    /** v9 — 일정에 대상 학년이 붙어(요약 서버 v5) 예전 요약은 버리고 새로 받습니다. */
    private const val PREFS = "post_summaries_v11"
    private const val MAX_CACHED = 300
    /**
     * 이보다 짧은 글은 한 줄 요약만 쓰고 글 화면의 자세한 요약 카드는 숨깁니다(본문이 곧 요약).
     * 본문 이미지도 이보다 짧은 글에서만 보냅니다 — 글이 충분히 긴데 이미지까지 보내면 이미 만든 요약을 다시 만들게 됩니다.
     */
    private const val MIN_CARD_CHARS = 150
    private const val MAX_INPUT_CHARS = 6000

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        // 이미지 읽기가 들어가면 장당 10초 넘게 걸립니다.
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    /** 목록 행이 구독하는 한 줄 요약 — 받아 오는 대로 행이 채워집니다. */
    private val lines = mutableStateMapOf<String, String>()
    private var linesLoaded = false
    private val inFlight = mutableSetOf<String>()

    // MARK: 켜고 끄기 (설정 › 게시판 › AI 요약)

    private const val SETTINGS = "post_summary_settings"
    private var enabledState: androidx.compose.runtime.MutableState<Boolean>? = null

    private fun enabledState(context: Context): androidx.compose.runtime.MutableState<Boolean> =
        enabledState ?: mutableStateOf(
            context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).getBoolean("enabled", true),
        ).also { enabledState = it }

    /** 꺼 두면 목록·글 화면·알림 어디에도 요약이 보이지 않고, 게시글을 요약 서버로 보내지도 않습니다. 목록 행이 이 값을 구독합니다. */
    fun isEnabled(context: Context): Boolean = enabledState(context).value

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).edit().putBoolean("enabled", enabled).apply()
        enabledState(context).value = enabled
    }

    sealed interface State {
        data object Loading : State
        data class Done(val summary: PostSummary) : State
        data class Failed(val message: String) : State
        /** 짧은 글 — 자세한 요약 카드를 숨깁니다. */
        data object Hidden : State
    }

    fun key(url: String): String =
        Regex("/board/(\\d+)/(\\d+)/").find(url)?.let { "${it.groupValues[1]}_${it.groupValues[2]}" } ?: url.hashCode().toString()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 이 기기에 저장한 요약을 모두 비웁니다(개발자 메뉴) — 다음에 글을 열거나 목록을 채울 때 서버에서 새로 받습니다. */
    fun clearLocal(context: Context) = synchronized(this) {
        prefs(context).edit().clear().apply()
        lines.clear()
    }

    fun cached(context: Context, key: String): PostSummary? =
        prefs(context).getString("s_$key", null)?.let(::decode)?.takeIf { it.ai || it.points.isNotEmpty() }

    /** 목록 행에서 부르는 한 줄 요약. 아직 없으면 null. */
    fun line(context: Context, url: String): String? {
        if (!isEnabled(context)) return null
        if (!linesLoaded) {
            linesLoaded = true
            prefs(context).all.forEach { (k, v) ->
                if (k.startsWith("s_") && v is String) {
                    decode(v)?.takeIf { it.ai || it.points.isNotEmpty() }?.let { lines[k.removePrefix("s_")] = it.line }
                }
            }
        }
        return lines[key(url)]?.takeIf { it.isNotEmpty() }
    }

    private fun store(context: Context, key: String, summary: PostSummary, title: String, url: String?) = synchronized(this) {
        BoardAgendaStore.record(context, key, title, url, summary.events)
        val p = prefs(context)
        val order = p.getString("order", "").orEmpty().split(',').filter { it.isNotEmpty() && it != key } + key
        val keep = order.takeLast(MAX_CACHED)
        p.edit().apply {
            order.dropLast(keep.size).forEach { remove("s_$it") }
            putString("s_$key", encode(summary))
            putString("order", keep.joinToString(","))
        }.apply()
        lines[key] = summary.line
    }

    /** 저장된 요약이 있으면 그것을, 없으면 만들어(짧은 글은 본문 앞부분) 저장하고 돌려줍니다. 실패하면 예외. */
    /** [url]·[posted] 는 일정 추출용 — 글 주소는 일정에서 글을 열 때, 작성일은 연도 없는 날짜("10/24")를 어느 해로 읽을지에 씁니다. */
    suspend fun ensure(
        context: Context,
        key: String,
        title: String,
        text: String,
        images: List<String> = emptyList(),
        url: String? = null,
        posted: String? = null,
    ): PostSummary {
        cached(context, key)?.let { return it }
        val short = text.length < MIN_CARD_CHARS
        val sendImages = if (short) images else emptyList()
        val summary = when {
            // 본문도 이미지도 없는 글 — 빈 요약으로 저장해 목록을 열 때마다 다시 받지 않게 합니다.
            text.isBlank() && sendImages.isEmpty() -> PostSummary("", emptyList())
            short && sendImages.isEmpty() -> request(title, text, sendImages, posted).copy(points = emptyList())
            else -> request(title, text, sendImages, posted)
        }
        store(context, key, summary, title, url)
        return summary
    }

    private suspend fun request(title: String, text: String, images: List<String>, posted: String?): PostSummary = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("title", title)
            .put("text", text.take(MAX_INPUT_CHARS))
            .put("images", JSONArray(images))
            .put("posted", posted?.take(10) ?: JSONObject.NULL)
            .toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(ENDPOINT).header("x-app", "hihana-neo").post(body).build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("summary ${response.code}: ${raw.take(200)}")
            decode(raw)?.copy(ai = true) ?: throw IllegalStateException("summary unparsable")
        }
    }

    /** 글 화면용 — 상태를 차례로 알려 줍니다. */
    suspend fun summarize(
        context: Context,
        key: String,
        title: String,
        text: String,
        images: List<String>,
        url: String? = null,
        posted: String? = null,
        onState: (State) -> Unit,
    ) {
        if (!isEnabled(context)) { onState(State.Hidden); return }
        cached(context, key)?.let { onState(if (it.points.isEmpty()) State.Hidden else State.Done(it)); return }
        if (text.length < MIN_CARD_CHARS && images.isEmpty() || text.isBlank() && images.isEmpty()) {
            try {
                ensure(context, key, title, text, url = url, posted = posted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "short summary failed", e)
            }
            onState(State.Hidden)
            return
        }
        onState(State.Loading)
        try {
            val summary = ensure(context, key, title, text, images, url, posted)
            onState(if (summary.points.isEmpty()) State.Hidden else State.Done(summary))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "summarize failed", e)
            onState(State.Failed(if (e.message?.contains("429") == true) "요약 요청이 많아 잠시 뒤 다시 시도해 주세요" else "요약을 만들지 못했습니다"))
        }
    }

    /** 미리 채울 때 한 번에 받는 글 수 — 포털 본문 + 요약 서버를 글마다 차례로 기다리면 한 건에 3초씩 걸렸습니다. */
    private const val PREFETCH_PARALLEL = 4

    /**
     * 목록에 보이는 글들의 한 줄 요약을 미리 채웁니다. 이미 있는 글은 건너뛰고, 위에서부터 네 건씩 함께 받습니다.
     * 세션이 끊겨 있으면 한 번만 로그인하도록 먼저 확인합니다. 한 글이 실패해도 나머지는 계속합니다.
     */
    suspend fun prefetch(context: Context, posts: List<HanaBoardPost>) {
        if (!isEnabled(context)) return
        line(context, "")
        val todo = posts.filter { key(it.url) !in lines && synchronized(inFlight) { key(it.url) !in inFlight } }
        if (todo.isEmpty()) return
        runCatching { HanaPortalClient.get().ensureLoggedIn(context) }
        val gate = Semaphore(PREFETCH_PARALLEL)
        coroutineScope {
            todo.forEach { post ->
                launch {
                    gate.withPermit {
                        val key = key(post.url)
                        if (lines.containsKey(key) || !synchronized(inFlight) { inFlight.add(key) }) return@withPermit
                        try {
                            val detail = HanaPostApi.detail(context, post.url)
                            ensure(context, key, detail.title.ifEmpty { post.title }, detail.text, detail.images, post.url, detail.date ?: post.date)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "prefetch failed ${post.url}", e)
                        } finally {
                            synchronized(inFlight) { inFlight.remove(key) }
                        }
                    }
                }
            }
        }
    }

    private fun encode(s: PostSummary): String =
        JSONObject().put("line", s.line).put("points", JSONArray(s.points)).put("ai", s.ai).put("events", encodeEvents(s.events)).toString()

    private fun encodeEvents(events: List<PostEvent>): JSONArray = JSONArray(events.map { e ->
        JSONObject().put("title", e.title).put("date", e.date.toString()).put("end", e.end?.toString() ?: JSONObject.NULL)
            .put("time", e.time ?: JSONObject.NULL).put("deadline", e.deadline)
            .apply { if (e.grades.isNotEmpty()) put("grades", JSONArray(e.grades.sorted())) }
    })

    private fun decode(raw: String): PostSummary? = runCatching {
        val o = JSONObject(raw)
        val line = o.optString("line").trim()
        val arr = o.optJSONArray("points")
        val points = if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it).trim() }.filter { it.isNotEmpty() }
        // "ai" 가 없는 항목은 예전 버전이 저장한 것 — 짧은 글이면 본문 앞부분일 수 있습니다.
        PostSummary(line, points, ai = o.optBoolean("ai", false), events = decodeEvents(o.optJSONArray("events")))
    }.getOrNull()

    private fun decodeEvents(arr: JSONArray?): List<PostEvent> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val e = arr.optJSONObject(i) ?: return@mapNotNull null
            val date = runCatching { java.time.LocalDate.parse(e.optString("date")) }.getOrNull() ?: return@mapNotNull null
            val title = e.optString("title").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            PostEvent(
                title = title,
                date = date,
                end = e.optString("end").takeIf { it.isNotEmpty() && it != "null" }?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() },
                time = e.optString("time").takeIf { it.isNotEmpty() && it != "null" },
                deadline = e.optBoolean("deadline"),
                grades = e.optJSONArray("grades")?.let { g -> (0 until g.length()).map { g.optInt(it) }.filter { it in 1..3 }.toSet() }.orEmpty(),
            )
        }
    }
}

// MARK: - 화면

/**
 * 게시글 — 제목 → AI 요약(한 줄 + 자세히) → 본문 → 첨부. 본문 이미지를 누르면 확대 보기. 본문 HTML 만 웹뷰로 그리고 나머지는 네이티브라
 * 포털 머리글·메뉴 없이 글만 보입니다. 상세를 못 읽으면 [onFallbackWeb] 으로 예전 웹 화면을 엽니다.
 */
@Composable
fun BoardPostScreen(
    url: String,
    fallbackTitle: String?,
    onDismiss: () -> Unit,
    onOpenBrowser: () -> Unit,
    onFallbackWeb: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    OneUiFullScreen(
        title = "게시글",
        onDismiss = onDismiss,
        actions = {
            OneUiTextButton(text = "브라우저로 열기", onClick = onOpenBrowser, color = MaterialTheme.colorScheme.primary)
        },
    ) { toolbar ->
        BoardPostPane(url, fallbackTitle, onFallbackWeb, toolbar)
    }
}

/**
 * 글 본문 — 제목·AI 요약·본문·첨부. 폰은 [BoardPostScreen] 이 전체 화면에 담고, 큰 화면은 게시판 탭의 오른쪽 칸에
 * 바로 그립니다(Gmail·삼성 메시지처럼 목록 | 본문). [padding] 은 위·아래 여백(전체 화면의 툴바·내비게이션 바).
 */
@Composable
fun BoardPostPane(
    url: String,
    fallbackTitle: String?,
    onFallbackWeb: () -> Unit,
    padding: PaddingValues,
) {
    val context = LocalContext.current
    var detail by remember(url) { mutableStateOf<HanaPostDetail?>(null) }
    var error by remember(url) { mutableStateOf<String?>(null) }
    var summary by remember(url) { mutableStateOf<PostSummarizer.State?>(null) }
    var zoomImage by remember(url) { mutableStateOf<String?>(null) }
    var summaryRun by remember(url) { mutableIntStateOf(0) }
    val key = remember(url) { PostSummarizer.key(url) }

    var errorDetail by remember(url) { mutableStateOf<String?>(null) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    LaunchedEffect(url, attempt) {
        error = null
        errorDetail = null
        try {
            detail = HanaPostApi.detail(context, url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BoardPost", "detail failed", e)
            // 다음에 또 떴을 때 원인을 알 수 있게 — 사용자에게는 짧은 이유, 그 아래 흐린 글씨로 기술 정보.
            error = postFailureReason(e)
            errorDetail = (e as? HanaPostApi.Unreadable)?.detail ?: "${e.javaClass.simpleName}: ${e.message.orEmpty().take(120)}"
        }
    }
    LaunchedEffect(detail, summaryRun) {
        val d = detail ?: return@LaunchedEffect
        PostSummarizer.summarize(context, key, d.title, d.text, d.images, url, d.date) { summary = it }
    }
    // 댓글은 본문을 받은 뒤 따로 — 실패해도 글은 그대로 두고 댓글 칸만 숨깁니다.
    var comments by remember(url) { mutableStateOf<List<HanaComment>?>(null) }
    LaunchedEffect(detail != null) {
        if (detail == null) return@LaunchedEffect
        comments = try {
            HanaPostApi.comments(context, url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BoardPost", "comments failed", e)
            emptyList()
        }
    }

    val d = detail
    when {
        error != null -> Column(Modifier.padding(padding).padding(OneUi.PagePadding)) {
            OneUiCard(modifier = Modifier.fillMaxWidth()) {
                Text("게시글을 불러오지 못했습니다", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${error.orEmpty()}. 다시 시도하거나 포털 페이지로 열어 볼 수 있습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = onPageVariantColor(),
                )
                errorDetail?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = onPageVariantColor().copy(alpha = 0.6f), maxLines = 3)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OneUiButton(text = "다시 시도", onClick = { attempt++ }, modifier = Modifier.weight(1f))
                    OneUiButton(text = "웹으로 보기", onClick = onFallbackWeb, style = com.skh.hihanaevo.ui.OneUiButtonStyle.Neutral, modifier = Modifier.weight(1f))
                }
            }
        }
        d == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            if (fallbackTitle != null) PostHeader(fallbackTitle, null)
            OneUiLoading(Modifier.padding(top = 96.dp), size = 28.dp, stroke = 3.dp)
        }
        else -> Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 32.dp),
        ) {
            PostHeader(d.title, listOfNotNull(d.writer, prettyPortalDate(d.date), d.views?.let { "조회 $it" }).joinToString(" · "))
            SummaryCard(summary, onRetry = { summaryRun++ })
            PostBody(d.html, onImage = { zoomImage = it })
            if (d.files.isNotEmpty()) Attachments(d.files)
            comments?.takeIf { it.isNotEmpty() }?.let { CommentsSection(it, postWriter = d.writer) }
        }
    }

    zoomImage?.let { src -> ImageViewer(src, onDismiss = { zoomImage = null }) }
}

/** 글을 못 열었을 때 화면에 보일 짧은 이유(마침표 없이). */
private fun postFailureReason(e: Exception): String = when (e) {
    is java.net.UnknownHostException, is java.net.ConnectException -> "인터넷에 연결되어 있지 않습니다"
    is java.net.SocketTimeoutException, is HanaPortalException.Timeout -> "학교 서버가 응답하지 않습니다"
    is HanaPortalException.MissingCredentials -> "하이하나 계정이 연결되어 있지 않습니다"
    is HanaPortalException.LoginFailed, HanaPortalException.LoginPage -> "하이하나에 다시 로그인하지 못했습니다"
    // (2026-12-02) 사용 중지 버전 — 관리자가 적은 문구(없으면 기본 문구)를 그대로.
    is HanaPortalException.VersionBlocked -> e.message ?: VersionPolicy.DEFAULT_MESSAGE
    is HanaPostApi.Unreadable -> e.reason
    else -> "알 수 없는 오류가 났습니다"
}

@Composable
private fun PostHeader(title: String, meta: String?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = OneUi.PagePadding + 4.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (!meta.isNullOrEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(meta, style = MaterialTheme.typography.labelMedium, color = onPageVariantColor())
        }
    }
}

// MARK: - AI 표식 (그라데이션)

/** AI 요약에만 쓰는 파랑 → 보라 → 분홍 그라데이션. 앱 강조색과 섞이지 않게 따로 둡니다. */
private val AiBlue = Color(0xFF6EA8FF)
private val AiViolet = Color(0xFFA78BFA)
private val AiPink = Color(0xFFF29FC8)
private val AiGradient = Brush.linearGradient(listOf(AiBlue, AiViolet, AiPink))
private val AiTint = Brush.linearGradient(listOf(AiBlue.copy(alpha = 0.14f), AiViolet.copy(alpha = 0.11f), AiPink.copy(alpha = 0.10f)))

/** 큰 별 + 작은 별 반짝이 — 그라데이션으로 칠합니다. */
private val AiSparkle: ImageVector by lazy {
    ImageVector.Builder("AiSparkle", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            addPathNodes("M12 2.5c.5 4.6 2.9 7 7.5 7.5-4.6.5-7 2.9-7.5 7.5-.5-4.6-2.9-7-7.5-7.5 4.6-.5 7-2.9 7.5-7.5Z"),
            fill = AiGradient,
        )
        .addPath(
            addPathNodes("M19 15.5c.2 1.9 1.1 2.8 3 3-1.9.2-2.8 1.1-3 3-.2-1.9-1.1-2.8-3-3 1.9-.2 2.8-1.1 3-3Z"),
            fill = AiGradient,
            fillAlpha = 0.85f,
        )
        .build()
}

@Composable
private fun AiSparkleIcon(size: Dp) {
    Image(AiSparkle, contentDescription = null, modifier = Modifier.size(size))
}

/** 게시판 목록의 한 줄 요약 알약 — 그라데이션 테두리와 옅은 그라데이션 바탕, 최대 두 줄. */
@Composable
fun AiSummaryPill(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .clip(shape)
            .background(AiTint)
            .border(1.dp, AiGradient, shape)
            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Box(Modifier.padding(top = 2.dp)) { AiSparkleIcon(15.dp) }
        Spacer(Modifier.width(7.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 글 화면 위 AI 요약 카드 — 그라데이션 테두리, 모서리에서 은은하게 번지는 빛, 한 줄 요약 + 자세한 글머리표. */
@Composable
internal fun SummaryCard(
    state: PostSummarizer.State?,
    onRetry: () -> Unit,
    /** 카드 바깥 좌우 여백 — 글 화면은 페이지 여백, 투어의 작은 글 화면 그림은 그보다 좁게. */
    horizontalPadding: Dp = OneUi.PagePadding,
) {
    val visible = state != null && state !is PostSummarizer.State.Hidden
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + expandVertically(spring(stiffness = 500f, dampingRatio = 0.9f)),
    ) {
        val shape = RoundedCornerShape(OneUi.CornerLarge)
        // 다른 카드와 같은 서리 카드(OneUiCard) — 예전엔 직접 만든 판이라 사진 위 글자색(흰색)을 그대로 물려받아
        // 라이트 테마에서 요약 글자가 안 보였습니다. 그라데이션 테두리와 모서리 빛은 카드 위에 얹습니다.
        OneUiCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 8.dp)
                // 모서리 빛은 카드 모양 안에서만 — 자르지 않으면 둥근 모서리 바깥에 사각형 빛이 남았습니다.
                .clip(shape)
                .drawWithContent {
                    drawContent()
                    val r = size.maxDimension
                    drawRect(Brush.radialGradient(listOf(AiBlue.copy(alpha = 0.16f), Color.Transparent), Offset.Zero, r * 0.75f))
                    drawRect(Brush.radialGradient(listOf(AiViolet.copy(alpha = 0.12f), Color.Transparent), Offset(size.width, size.height * 0.1f), r * 0.65f))
                    drawRect(Brush.radialGradient(listOf(AiPink.copy(alpha = 0.10f), Color.Transparent), Offset(size.width * 0.8f, size.height * 1.1f), r * 0.7f))
                }
                .border(1.dp, AiGradient, shape)
                .animateContentSize(spring(stiffness = 400f, dampingRatio = 0.9f)),
            shape = shape,
        ) {
            // 'AI 요약' 은 그라데이션 알약 위 흰 글자 — 그라데이션 글자는 분홍 판·어두운 판 어디서든 묻혔습니다.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AiGradient)
                    .padding(start = 9.dp, end = 11.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Icon(AiSparkle, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("AI 요약", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(Modifier.height(12.dp))
            when (state) {
                is PostSummarizer.State.Done -> {
                    Text(state.summary.line, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (state.summary.points.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
                        Spacer(Modifier.height(12.dp))
                        SummaryLines(state.summary.points)
                    }
                    // 결과물 표시(인공지능기본법 제31조) — AI 가 만든 요약임과 원문 확인을 카드 안에 밝힙니다.
                    Spacer(Modifier.height(14.dp))
                    Row {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = onPageVariantColor(),
                            modifier = Modifier.padding(top = 2.dp).size(13.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "생성형 AI가 만든 요약으로, 부정확하거나 원문과 다를 수 있습니다. 중요한 내용은 원문을 확인하세요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = onPageVariantColor(),
                        )
                    }
                }
                PostSummarizer.State.Loading -> SummarySkeleton()
                is PostSummarizer.State.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onPageVariantColor(),
                        modifier = Modifier.weight(1f),
                    )
                    OneUiTextButton(text = "다시 시도", onClick = onRetry, color = MaterialTheme.colorScheme.primary)
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun SummaryLines(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lines.forEach { line ->
            Row {
                Box(Modifier.padding(top = 8.dp).size(5.dp).clip(CircleShape).background(AiGradient))
                Spacer(Modifier.width(9.dp))
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f))
            }
        }
    }
}

/** 요약이 흘러나오기 전 자리 — 세 줄 막대가 천천히 숨 쉬듯 깜빡입니다. */
@Composable
private fun SummarySkeleton() {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse",
    )
    Column(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.alpha(pulse)) {
        listOf(1f, 0.86f, 0.62f).forEach { w ->
            Box(
                Modifier
                    .fillMaxWidth(w)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
            )
        }
    }
}

/**
 * 본문 HTML 을 웹뷰로 — 높이는 페이지가 알려 주는 실제 높이로 맞춰 바깥 스크롤 하나로만 읽습니다.
 * 링크는 앱 밖 브라우저로 엽니다.
 */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun PostBody(html: String, onImage: (String) -> Unit) {
    if (html.isBlank()) return
    var heightDp by remember(html) { mutableIntStateOf(0) }
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val linkColor = MaterialTheme.colorScheme.primary.toArgb()
    // 다크 여부는 폰 시스템 설정이 아니라 앱 테마(카드 바탕색)로 판단합니다 — 둘이 다를 수 있습니다.
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val doc = remember(html, textColor, linkColor, dark) { wrapBody(html, textColor, linkColor, dark) }
    OneUiCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = OneUi.PagePadding, vertical = 8.dp),
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    isVerticalScrollBarEnabled = false
                    settings.javaScriptEnabled = true
                    settings.userAgentString = HanaPortalClient.UA
                    // (2026-12-02) 사용 중지 버전이면 본문 속 그림 등 포털 자원도 받지 않습니다(글자만) — 포털 요청을 모두 멈추는 규칙.
                    settings.blockNetworkLoads = VersionPolicy.blocked(ctx)
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                        // 웹뷰의 자동 어둡게 하기는 폰 시스템 다크 모드를 따라가 앱 테마와 어긋납니다(밝은 앱에서 글자가
                        // 흰색으로 뒤집힘). 끄고, 다크 테마일 때만 아래 스크립트가 본문 색을 직접 맞춥니다.
                        WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false)
                    }
                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun height(px: Float) {
                            post { heightDp = px.toInt() + 2 }
                        }

                        @JavascriptInterface
                        fun image(src: String) {
                            post { onImage(src) }
                        }
                    }, "PostBody")
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val target = request?.url ?: return true
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                            return true
                        }
                    }
                    tag = doc
                    loadDataWithBaseURL("https://hi.hana.hs.kr/", doc, "text/html", "utf-8", null)
                }
            },
            // 앱 테마를 바꾸면 새 색으로 다시 그립니다.
            update = { view ->
                if (view.tag != doc) {
                    view.tag = doc
                    view.loadDataWithBaseURL("https://hi.hana.hs.kr/", doc, "text/html", "utf-8", null)
                }
            },
            modifier = Modifier.fillMaxWidth().height(if (heightDp > 0) heightDp.dp else 120.dp),
        )
    }
}

private fun cssColor(argb: Int) =
    "rgb(${(argb shr 16) and 0xFF},${(argb shr 8) and 0xFF},${argb and 0xFF})"

private fun wrapBody(html: String, textColor: Int, linkColor: Int, dark: Boolean): String = """
<!doctype html><html><head>
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
  html { font-size: 10px; }
  body { margin: 0; padding: 0; background: transparent; color: ${cssColor(textColor)};
         font-family: sans-serif; font-size: 15px; line-height: 1.6; word-break: keep-all; overflow-wrap: anywhere; }
  body * { font-family: inherit !important; max-width: 100%; }
  p { margin: 0 0 2px; margin-left: 0 !important; margin-right: 0 !important; }
  /* 포털 편집기가 본문을 큰 여백(2.5rem 4rem 등)으로 감싸 둡니다 — 카드 안에서는 여백을 걷어 냅니다. */
  #c div, #c section, #c article { padding: 0 !important; margin-left: 0 !important; margin-right: 0 !important; margin-top: 0 !important; margin-bottom: 0 !important; }
  img { height: auto !important; border-radius: 8px; cursor: zoom-in; }
  table { display: block; overflow-x: auto; border-collapse: collapse; }
  td, th { border: 1px solid rgba(128,128,128,.35); padding: 4px 6px; }
  a { color: ${cssColor(linkColor)}; }
</style></head><body><div id="c">$html</div>
<script>
  (function () {
    var c = document.getElementById('c');
    function report() { PostBody.height(c.getBoundingClientRect().height); }
    // 빈 껍데기(첨부 자리의 빈 목록, 빈 div)와 글 앞뒤의 빈 문단을 걷어 내 카드에 빈 공간이 생기지 않게 합니다.
    function blank(el) { return !el.textContent.trim() && !el.querySelector('img,table,iframe,video,hr'); }
    c.querySelectorAll('ul,ol,div').forEach(function (el) { if (blank(el)) el.remove(); });
    var ps = Array.prototype.slice.call(c.querySelectorAll('p'));
    for (var i = 0; i < ps.length && blank(ps[i]); i++) ps[i].remove();
    for (var j = ps.length - 1; j >= i && blank(ps[j]); j--) ps[j].remove();

    // 편집기가 박아 넣은 좁은 줄 높이(예: 줄 1.5rem 에 20pt 제목)는 글자가 줄 위아래로 넘쳐, 본문 첫 줄이면 윗부분이 카드 위에서
    // 잘립니다(2026-12-06 '동계방학 중 시설공사 안내'). 줄 높이가 글자 크기의 1.2배보다 좁은 칸만 1.4배로 넓힙니다 — 넉넉하게
    // 잡힌 줄 간격은 글쓴이 뜻대로 둡니다. 'normal' 은 숫자가 아니라 건너뜁니다.
    c.querySelectorAll('*').forEach(function (el) {
      var cs = getComputedStyle(el);
      var fs = parseFloat(cs.fontSize), lh = parseFloat(cs.lineHeight);
      if (fs > 0 && !isNaN(lh) && lh < fs * 1.2) el.style.setProperty('line-height', '1.4', 'important');
    });

    // 한글 편집기에서 붙여 넣은 '가. …'·'- …' 같은 내어쓰기는 왼쪽 여백 + 음수 첫 줄 들여쓰기로 옵니다. 위 CSS 가 왼쪽 여백을
    // 걷어 내면 음수 들여쓰기만 남아 첫 줄 앞 글자가 카드 왼쪽 밖으로 밀려 잘립니다(2026-12-10 '학생 특강 강연자 및 진행자 모집').
    // 들여쓰기가 음수인 블록에 그만큼 왼쪽 안쪽 여백을 주어 내어쓰기 모양 그대로 카드 안에 들입니다. 들여쓰기는 자식에게
    // 물려지므로 부모와 값이 같은 블록은 이미 부모 여백 안이라 건너뜁니다. 음수 왼쪽 바깥 여백은 0 으로.
    function indentPx(el, cs) {
      var v = cs.textIndent;
      return /%$/.test(v) ? parseFloat(v) / 100 * el.clientWidth : parseFloat(v);
    }
    c.querySelectorAll('*').forEach(function (el) {
      var cs = getComputedStyle(el);
      if (parseFloat(cs.marginLeft) < 0) el.style.setProperty('margin-left', '0', 'important');
      if (cs.display === 'inline' || cs.display === 'contents') return;
      var ti = indentPx(el, cs);
      if (!(ti < 0)) return;
      var parent = el.parentElement;
      if (parent !== c && indentPx(parent, getComputedStyle(parent)) === ti) return;
      el.style.setProperty('padding-left', (parseFloat(cs.paddingLeft) - ti) + 'px', 'important');
    });

    // 다크 테마: 편집기가 박아 넣은 색(검은 글자, 흰·회색 칸 바탕, 검은 테두리)만 골라 어두운 바탕에 맞게 바꿉니다.
    // 빨강·파랑 같은 강조색 글자는 밝기가 충분하면 그대로 둡니다.
    if ($dark) {
      // 배경이 투명한 표·안내문 이미지(검은 글자)는 어두운 카드 위에서 안 보여 흰 바탕을 깔아 줍니다.
      c.querySelectorAll('img').forEach(function (img) { img.style.setProperty('background-color', '#fff', 'important'); });
      var TEXT = '${cssColor(textColor)}';
      function rgb(v) {
        var m = v && v.match(/rgba?\(([^)]+)\)/);
        if (!m) return null;
        var p = m[1].split(',').map(parseFloat);
        return { r: p[0], g: p[1], b: p[2], a: p.length > 3 ? p[3] : 1 };
      }
      function lum(c) { return (0.2126 * c.r + 0.7152 * c.g + 0.0722 * c.b) / 255; }
      c.querySelectorAll('*').forEach(function (el) {
        if (el.tagName === 'IMG') return;
        var cs = getComputedStyle(el);
        var fg = rgb(cs.color);
        var colorful = fg && Math.max(fg.r, fg.g, fg.b) - Math.min(fg.r, fg.g, fg.b) > 80;
        if (fg && !colorful && lum(fg) < 0.55) el.style.setProperty('color', TEXT, 'important');
        var bg = rgb(cs.backgroundColor);
        if (bg && bg.a > 0 && lum(bg) > 0.3) el.style.setProperty('background-color', 'rgba(255,255,255,' + (lum(bg) > 0.85 ? 0.04 : 0.1) + ')', 'important');
        ['Top', 'Right', 'Bottom', 'Left'].forEach(function (side) {
          var bc = rgb(cs['border' + side + 'Color']);
          if (bc && parseFloat(cs['border' + side + 'Width']) > 0 && lum(bc) < 0.5) el.style.setProperty('border-' + side.toLowerCase() + '-color', 'rgba(255,255,255,0.22)', 'important');
        });
      });
    }
    new ResizeObserver(report).observe(c);
    // 이미지를 누르면 앱의 확대 보기로 — 링크로 감싼 이미지도 확대를 우선합니다.
    document.addEventListener('click', function (e) {
      var img = e.target.closest && e.target.closest('img');
      if (!img) return;
      e.preventDefault();
      PostBody.image(img.currentSrc || img.src);
    }, true);
    window.addEventListener('load', report);
    report();
  })();
</script>
</body></html>
""".trimIndent()

@Composable
private fun Attachments(files: List<HanaPostFile>) {
    val context = LocalContext.current
    Text(
        "첨부파일 ${files.size}",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = onPageVariantColor(),
        modifier = Modifier.padding(start = OneUi.PagePadding + 4.dp, top = 16.dp, bottom = 8.dp),
    )
    OneUiGroupColumn(Modifier.padding(horizontal = OneUi.PagePadding)) {
        files.forEachIndexed { index, file ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { downloadAttachment(context, file) }
                    .padding(horizontal = OneUi.RowPadding, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ext = file.name.substringAfterLast('.', "").uppercase().take(4)
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        ext.ifEmpty { "FILE" },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (file.sizeLabel != null) {
                        Text(file.sizeLabel, style = MaterialTheme.typography.labelMedium, color = onPageVariantColor())
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text("받기", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (index != files.lastIndex) OneUiDivider()
        }
    }
}

/** 첨부는 시스템 다운로드로 원래 파일 이름 그대로 '다운로드' 폴더에 받습니다. 완료 알림을 누르면 바로 열립니다. */
private fun downloadAttachment(context: Context, file: HanaPostFile) {
    // (2026-12-02) 사용 중지 버전이면 포털 첨부도 받지 않습니다 — 시스템 다운로드가 앱의 포털 쿠키를 실어 포털에 요청하므로.
    VersionPolicy.blockedMessage(context)?.let {
        Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        return
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(file.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        return
    }
    runCatching {
        val safeName = file.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val request = DownloadManager.Request(Uri.parse(file.url))
            .setTitle(file.name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
            .addRequestHeader("User-Agent", HanaPortalClient.UA)
        CookieManager.getInstance().getCookie(file.url)?.let { request.addRequestHeader("Cookie", it) }
        context.getSystemService(DownloadManager::class.java).enqueue(request)
        Toast.makeText(context, "다운로드를 시작했습니다", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "다운로드하지 못했습니다", Toast.LENGTH_SHORT).show()
    }
}

/**
 * 이미지 확대 보기 — 두 손가락으로 확대·이동, 두 번 탭으로 확대. 웹뷰의 기본 확대를 그대로 써서
 * 큰 가정통신문 이미지도 흐려지지 않고 원본 해상도로 봅니다.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ImageViewer(src: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        setBackgroundColor(android.graphics.Color.BLACK)
                        // 투명 배경 이미지(표 캡처 등)는 흰 바탕 위에 원래 색 그대로 — 자동 어둡게 하기도 끕니다.
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false)
                        }
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.userAgentString = HanaPortalClient.UA
                        // (2026-12-02) 사용 중지 버전이면 포털의 그림을 받지 않습니다.
                        settings.blockNetworkLoads = VersionPolicy.blocked(ctx)
                        val escaped = src.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")
                        loadDataWithBaseURL(
                            "https://hi.hana.hs.kr/",
                            """
                            <!doctype html><html><head>
                            <meta name="viewport" content="width=device-width, initial-scale=1, minimum-scale=1, maximum-scale=8, user-scalable=yes">
                            <style>html,body{margin:0;height:100%;background:#000}
                            body{display:flex;align-items:center;justify-content:center}
                            img{max-width:100%;max-height:100%;object-fit:contain;background:#fff}</style>
                            </head><body><img src="$escaped"></body></html>
                            """.trimIndent(),
                            "text/html",
                            "utf-8",
                            null,
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Close, contentDescription = "닫기", tint = Color.White)
            }
        }
    }
}


/** 댓글 — 포털 글 화면처럼 댓글 아래에 답글을 들여 쓰고, 글쓴이가 단 댓글엔 [작성자] 표시. 읽기 전용입니다. */
@Composable
private fun CommentsSection(comments: List<HanaComment>, postWriter: String?) {
    val total = comments.sumOf { 1 + it.replies.size }
    Column(Modifier.fillMaxWidth().padding(horizontal = OneUi.PagePadding).padding(top = 20.dp)) {
        Text(
            if (comments.all { it.answer }) "답변 $total" else "댓글 $total",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        OneUiGroupColumn {
            comments.forEachIndexed { index, comment ->
                if (index > 0) OneUiDivider()
                CommentRow(comment, postWriter, indent = false)
                comment.replies.forEach { reply -> CommentRow(reply, postWriter, indent = true) }
            }
        }
    }
}

@Composable
private fun CommentRow(comment: HanaComment, postWriter: String?, indent: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = if (indent) 36.dp else 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)) {
        if (indent) {
            Text("ㄴ", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (comment.answer) Text("답변 ", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.primary)
                Text(comment.writer.ifBlank { "익명" }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (postWriter != null && comment.writer == postWriter) {
                    Text(" 작성자", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
                }
                comment.date?.let {
                    Text("  $it", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (comment.deleted) "삭제된 댓글입니다." else comment.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (comment.deleted) scheme.onSurfaceVariant else scheme.onSurface,
            )
        }
    }
}
