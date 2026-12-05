package com.skh.hihanaevo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiButton
import com.skh.hihanaevo.ui.OneUiButtonStyle
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiFullScreen
import com.skh.hihanaevo.ui.OneUiGroup
import com.skh.hihanaevo.ui.OneUiLoading
import com.skh.hihanaevo.ui.onPageVariantColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/*
 * 하나뉴스 — 학교 홈페이지(hana.hs.kr, 로그인 없는 공개 게시판)의 '하나뉴스'를 앱 안에서 읽기만 합니다.
 *
 * 홈페이지 (2026-12-03 표본 확인):
 * - 목록: GET /board/hananewsList.do?pageIndex=N — 한 쪽 9개, 최신순. div.galleryBoxList 안에 div.box 가 글 하나.
 *   box 의 onclick="moveDetail(번호)", 사진 img(없으면 /assets/images/noImg.jpg), span.boxTitle, 요약 p(… 로 잘림, 비기도 함), span.date(YYYY.MM.DD).
 *   pagingArea 의 '마지막페이지' 링크가 movePage(마지막 쪽).
 * - 본문: GET /board/hananewsDetail.do?bbs_idx=번호 — span.title(머리의 빈 span.title 말고 detailPage 안의 것), span.date, span.look("조회 706"),
 *   div.detailTxtArea 에 <p> 문단과 <img> 가 섞여 있고 <p><br></p> 가 빈 줄.
 * 포털(hi.hana.hs.kr)이 아니라 홈페이지라 포털 로그인·쿠키·사용 중지 버전 차단(VersionPolicy)과 섞지 않습니다 — 쿠키 없는 따로 된 OkHttp 클라이언트.
 * 화면에 HTML 을 그대로 띄우지 않고 [문단 | 사진] 블록으로 바꿔 앱 글자·여백으로 그립니다.
 */

data class HanaNewsItem(
    val id: Long,
    val title: String,
    /** 목록의 요약 한 줄 — 홈페이지가 잘라 둔 그대로(끝에 ...). 비어 있으면 null. */
    val excerpt: String?,
    val date: LocalDate?,
    /** 대표 사진 주소 — 홈페이지의 '사진 없음' 그림이면 null. */
    val image: String?,
)

data class HanaNewsPage(val page: Int, val items: List<HanaNewsItem>, val lastPage: Int?, val isLast: Boolean)

/** 본문 한 덩이 — 문단, 사진, 빈 줄(연속된 빈 문단은 하나로 합쳐 둡니다). */
sealed interface HanaNewsBlock {
    data class Paragraph(val text: String) : HanaNewsBlock
    data class Photo(val url: String) : HanaNewsBlock
    object Gap : HanaNewsBlock
}

data class HanaNewsPost(val id: Long, val title: String, val date: LocalDate?, val views: Int?, val blocks: List<HanaNewsBlock>)

/** 홈페이지 HTML 읽기 — 안드로이드 API 없이 정규식만 써서 JVM 단위 테스트로 확인합니다(HanaNewsParseTest). */
object HanaNewsParser {
    const val PAGE_SIZE = 9
    private const val IMAGE_BASE = "https://www.hana.hs.kr"

    private val WS = Regex("[\\s\\u00A0]+")
    private val TAG = Regex("<[^>]*>")
    private val SCRIPT_STYLE = Regex("""<(script|style)\b[\s\S]*?</\1\s*>""", RegexOption.IGNORE_CASE)
    private val COMMENT = Regex("""<!--[\s\S]*?-->""")
    private val TOKEN = Regex("""<[^>]+>|[^<]+""")
    private val TAG_NAME = Regex("""^</?\s*([a-zA-Z][a-zA-Z0-9]*)""")
    private val DIV_TAG = Regex("""<div\b[^>]*>|</div\s*>""", RegexOption.IGNORE_CASE)
    private val ENTITY = Regex("&(#[xX][0-9a-fA-F]+|#\\d+|[a-zA-Z][a-zA-Z0-9]*);")
    private val DATE = Regex("""(\d{4})\s*[.\-/]\s*(\d{1,2})\s*[.\-/]\s*(\d{1,2})""")

    private val BOX = Regex("""<div\b[^>]*moveDetail\(\s*'?(\d+)'?\s*\)""", RegexOption.IGNORE_CASE)
    private val IMG = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val PARAGRAPH = Regex("""<p\b[^>]*>([\s\S]*?)</p\s*>""", RegexOption.IGNORE_CASE)
    private val LAST_PAGE = Regex("""class\s*=\s*"(?:[^"]*\s)?last(?:\s[^"]*)?"[^>]*movePage\(\s*(\d+)\s*\)""", RegexOption.IGNORE_CASE)
    private val MOVE_PAGE = Regex("""movePage\(\s*(\d+)\s*\)""")

    /** 블록을 끊는 태그 — 열고 닫을 때마다 그때까지의 글을 문단 하나로 냅니다. 표 칸(td·th)은 띄어쓰기만. */
    private val BLOCK_TAGS = setOf(
        "p", "div", "li", "ul", "ol", "tr", "table", "tbody", "thead", "tfoot", "h1", "h2", "h3", "h4", "h5", "h6",
        "blockquote", "section", "article", "figure", "figcaption", "pre", "dl", "dt", "dd", "hr", "center",
    )

    private val NAMED_ENTITIES = mapOf(
        "nbsp" to " ", "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "middot" to "·",
        "hellip" to "…", "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”", "ndash" to "–", "mdash" to "—",
        "bull" to "•", "times" to "×", "laquo" to "«", "raquo" to "»", "copy" to "©", "reg" to "®", "trade" to "™",
        "ensp" to " ", "emsp" to " ", "thinsp" to " ", "zwj" to "", "zwnj" to "",
    )

    /** 클래스 목록에 [token] 이 낱말로 든 태그(boxTitle 의 title 같은 부분 일치는 빼고). */
    private fun classed(tag: String, token: String) =
        Regex("""<$tag\b[^>]*\bclass\s*=\s*"(?:[^"]*\s)?$token(?:\s[^"]*)?"[^>]*>([\s\S]*?)</$tag\s*>""", RegexOption.IGNORE_CASE)

    private val BOX_TITLE = classed("span", "boxTitle")
    private val SPAN_DATE = classed("span", "date")
    private val SPAN_TITLE = classed("span", "title")
    private val SPAN_LOOK = classed("span", "look")
    private val DETAIL_OPEN = Regex("""<div\b[^>]*\bclass\s*=\s*"(?:[^"]*\s)?detailTxtArea(?:\s[^"]*)?"[^>]*>""", RegexOption.IGNORE_CASE)

    fun decodeEntities(input: String): String {
        if ('&' !in input) return input
        return ENTITY.replace(input) { m ->
            val e = m.groupValues[1]
            val code = when {
                e.startsWith("#x") || e.startsWith("#X") -> e.substring(2).toIntOrNull(16)
                e.startsWith("#") -> e.substring(1).toIntOrNull()
                else -> null
            }
            when {
                code == 160 -> " "
                code != null && Character.isValidCodePoint(code) -> String(Character.toChars(code))
                code != null -> m.value
                else -> NAMED_ENTITIES[e] ?: m.value
            }
        }
    }

    /** 태그를 걷고 엔티티를 풀고 공백(줄바꿈·nbsp 포함)을 한 칸으로. */
    fun cleanText(html: String): String = decodeEntities(html.replace(TAG, " ")).replace(WS, " ").trim()

    fun parseDate(text: String?): LocalDate? {
        val m = DATE.find(text ?: return null) ?: return null
        val (y, mo, d) = m.destructured
        return runCatching { LocalDate.of(y.toInt(), mo.toInt(), d.toInt()) }.getOrNull()
    }

    /** 사진 주소 규칙(목록·본문 공통) — 상대 경로는 홈페이지 주소를 붙이고, '사진 없음' 그림·data: 주소는 null. */
    fun imageUrl(raw: String?): String? {
        val src = raw?.let { decodeEntities(it).trim() }?.takeIf { it.isNotEmpty() } ?: return null
        if (src.startsWith("data:", ignoreCase = true)) return null
        if (src.substringBefore('?').substringAfterLast('/').equals("noImg.jpg", ignoreCase = true)) return null
        val absolute = when {
            src.startsWith("//") -> "https:$src"
            src.startsWith("https://", ignoreCase = true) || src.startsWith("http://", ignoreCase = true) -> src
            src.startsWith("/") -> IMAGE_BASE + src
            else -> runCatching { java.net.URI("$IMAGE_BASE/board/").resolve(src).toString() }.getOrNull() ?: return null
        }
        // 학교 홈페이지 사진이 http 로 적혀 있으면 https 로 — 안드로이드는 평문 http 를 막습니다.
        return if (absolute.startsWith("http://", ignoreCase = true) && absolute.contains("hana.hs.kr", ignoreCase = true)) {
            "https://" + absolute.substring(7)
        } else {
            absolute
        }
    }

    private fun attr(tag: String, name: String): String? {
        val m = Regex("""\b$name\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE).find(tag) ?: return null
        return m.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
    }

    fun parseList(html: String, page: Int): HanaNewsPage {
        val start = html.indexOf("galleryBoxList").takeIf { it >= 0 } ?: 0
        val end = html.indexOf("pagingArea", start).takeIf { it >= 0 } ?: html.length
        val region = html.substring(start, end)
        val boxes = BOX.findAll(region).toList()
        val items = boxes.mapIndexedNotNull { i, m ->
            val chunk = region.substring(m.range.first, boxes.getOrNull(i + 1)?.range?.first ?: region.length)
            val id = m.groupValues[1].toLongOrNull() ?: return@mapIndexedNotNull null
            val title = BOX_TITLE.find(chunk)?.let { cleanText(it.groupValues[1]) }.orEmpty()
            // 요약 문단은 제목 아래 boxTxt 안에 있습니다 — 사진 칸에 p 가 생겨도 잡히지 않게 제목 뒤부터 찾습니다.
            val afterTitle = BOX_TITLE.find(chunk)?.range?.last?.plus(1) ?: 0
            val excerpt = PARAGRAPH.find(chunk, afterTitle)?.let { cleanText(it.groupValues[1]) }?.takeIf { it.isNotEmpty() }
            val date = SPAN_DATE.find(chunk)?.let { parseDate(cleanText(it.groupValues[1])) }
            val image = IMG.find(chunk)?.let { imageUrl(attr(it.value, "src")) }
            HanaNewsItem(id, title.ifEmpty { "제목 없음" }, excerpt, date, image)
        }
        val paging = html.substring(end)
        val lastPage = LAST_PAGE.find(paging)?.groupValues?.get(1)?.toIntOrNull()
            ?: MOVE_PAGE.findAll(paging.take(4000)).mapNotNull { it.groupValues[1].toIntOrNull() }.maxOrNull()
        val isLast = items.size < PAGE_SIZE || (lastPage != null && page >= lastPage)
        return HanaNewsPage(page, items, lastPage, isLast)
    }

    fun parseDetail(html: String, id: Long): HanaNewsPost {
        // 머리(사이트 공통)에 빈 span.title 이 먼저 있어, 글 영역(detailPage)부터 찾습니다.
        val from = html.indexOf("detailPage").takeIf { it >= 0 } ?: 0
        val head = html.substring(from)
        val title = SPAN_TITLE.findAll(head).map { cleanText(it.groupValues[1]) }.firstOrNull { it.isNotEmpty() }
            ?: SPAN_TITLE.findAll(html).map { cleanText(it.groupValues[1]) }.firstOrNull { it.isNotEmpty() }
            ?: ""
        val date = SPAN_DATE.find(head)?.let { parseDate(cleanText(it.groupValues[1])) }
        val views = SPAN_LOOK.find(head)?.let { look ->
            Regex("""(\d[\d,]*)""").find(cleanText(look.groupValues[1]))?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()
        }
        return HanaNewsPost(id, title, date, views, blocks(detailBody(html).orEmpty()))
    }

    /** div.detailTxtArea 의 안쪽 HTML — 안에 div 가 겹쳐 있어도 짝이 맞는 닫는 태그까지. */
    private fun detailBody(html: String): String? {
        val open = DETAIL_OPEN.find(html) ?: return null
        val from = open.range.last + 1
        var depth = 1
        for (m in DIV_TAG.findAll(html, from)) {
            if (m.value.startsWith("</")) depth-- else depth++
            if (depth == 0) return html.substring(from, m.range.first)
        }
        return html.substring(from)
    }

    /** 본문 HTML → [문단 | 사진 | 빈 줄]. 표나 다른 태그는 글자만 뽑아 문단으로. 빈 줄은 연속이면 하나로, 맨 끝 빈 줄은 뺍니다. */
    fun blocks(html: String): List<HanaNewsBlock> {
        val source = html.replace(SCRIPT_STYLE, "").replace(COMMENT, "")
        val out = mutableListOf<HanaNewsBlock>()
        val buffer = StringBuilder()
        // 지금 문단에 글이나 사진이 하나라도 들어갔는지 — 비어 있는 <p> 만 빈 줄로 칩니다(사진만 든 <p> 는 빈 줄 아님).
        var filled = false

        fun flush(): Boolean {
            val lines = buffer.toString().split('\n').map { it.replace(WS, " ").trim() }
            buffer.setLength(0)
            val kept = mutableListOf<String>()
            for (line in lines) {
                if (line.isEmpty() && (kept.isEmpty() || kept.last().isEmpty())) continue
                kept += line
            }
            while (kept.lastOrNull()?.isEmpty() == true) kept.removeAt(kept.lastIndex)
            if (kept.isEmpty()) return false
            out += HanaNewsBlock.Paragraph(kept.joinToString("\n"))
            filled = true
            return true
        }

        for (m in TOKEN.findAll(source)) {
            val token = m.value
            if (!token.startsWith("<")) {
                buffer.append(decodeEntities(token).replace(WS, " "))
                continue
            }
            val name = TAG_NAME.find(token)?.groupValues?.get(1)?.lowercase() ?: continue
            val closing = token.startsWith("</")
            when {
                name == "br" -> buffer.append('\n')
                name == "img" -> {
                    flush()
                    imageUrl(attr(token, "src"))?.let {
                        out += HanaNewsBlock.Photo(it)
                        filled = true
                    }
                }
                name in BLOCK_TAGS -> {
                    val wrote = flush()
                    if (closing && name == "p" && !wrote && !filled) out += HanaNewsBlock.Gap
                    filled = false
                }
                closing && (name == "td" || name == "th") -> buffer.append(' ')
            }
        }
        flush()

        val merged = mutableListOf<HanaNewsBlock>()
        for (block in out) {
            if (block is HanaNewsBlock.Gap && (merged.isEmpty() || merged.last() is HanaNewsBlock.Gap)) continue
            merged += block
        }
        while (merged.lastOrNull() is HanaNewsBlock.Gap) merged.removeAt(merged.lastIndex)
        return merged
    }

    // MARK: 1쪽 캐시(JSON)

    fun encodePage(page: HanaNewsPage): String = JSONObject().apply {
        put("page", page.page)
        put("lastPage", page.lastPage ?: JSONObject.NULL)
        put("isLast", page.isLast)
        put(
            "items",
            JSONArray().apply {
                page.items.forEach { item ->
                    put(
                        JSONObject().apply {
                            put("id", item.id)
                            put("title", item.title)
                            put("excerpt", item.excerpt ?: JSONObject.NULL)
                            put("date", item.date?.toString() ?: JSONObject.NULL)
                            put("image", item.image ?: JSONObject.NULL)
                        },
                    )
                }
            },
        )
    }.toString()

    fun decodePage(raw: String): HanaNewsPage? = runCatching {
        val o = JSONObject(raw)
        val array = o.getJSONArray("items")
        val items = (0 until array.length()).map { i ->
            val j = array.getJSONObject(i)
            HanaNewsItem(
                id = j.getLong("id"),
                title = j.getString("title"),
                excerpt = j.str("excerpt"),
                date = j.str("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                image = j.str("image"),
            )
        }
        HanaNewsPage(
            page = o.optInt("page", 1),
            items = items,
            lastPage = if (o.isNull("lastPage")) null else o.optInt("lastPage"),
            isLast = o.optBoolean("isLast", false),
        )
    }.getOrNull()

    private fun JSONObject.str(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() && it != "null" }
}

/** 홈페이지 받기 — 쿠키·로그인 없는 따로 된 클라이언트. 1쪽만 30분 캐시(PlanStore JSON 캐시). */
object HanaNewsApi {
    private const val TAG = "HanaNews"
    private const val BASE = "https://hana.hs.kr"
    private const val CACHE = "hananews_page1"
    const val CACHE_TTL_MS = 30 * 60 * 1000L

    /** 평범한 모바일 크롬 — 급식 사진(MealPhotoLoader)과 같은 문자열. */
    private const val UA =
        "Mozilla/5.0 (Linux; Android 16; SM-S938N) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    internal val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun listUrl(page: Int) = "$BASE/board/hananewsList.do?pageIndex=$page"
    fun detailUrl(id: Long) = "$BASE/board/hananewsDetail.do?bbs_idx=$id"

    internal fun request(url: String): Request =
        Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "ko-KR,ko;q=0.9").build()

    private fun fetchHtml(url: String): String =
        client.newCall(request(url)).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body?.string() ?: throw IOException("빈 응답")
        }

    class Cached(val page: HanaNewsPage, val at: Long) {
        val fresh: Boolean get() = System.currentTimeMillis() - at in 0L..CACHE_TTL_MS
    }

    suspend fun cachedFirstPage(context: Context): Cached? {
        val stored = PlanStore.cachedJson(context, CACHE) ?: return null
        return HanaNewsParser.decodePage(stored.value)?.let { Cached(it, stored.at) }
    }

    /** [page] 쪽 — 1쪽이면 받은 것을 캐시에 씁니다. 1쪽이 비어 있으면 화면이 바뀐 것으로 보고 실패로(빈 목록을 캐시하지 않게). */
    suspend fun page(context: Context, page: Int): HanaNewsPage {
        val parsed = withContext(Dispatchers.IO) { HanaNewsParser.parseList(fetchHtml(listUrl(page)), page) }
        if (page == 1) {
            if (parsed.items.isEmpty()) throw IOException("하나뉴스 목록을 읽지 못했습니다")
            runCatching { PlanStore.writeCachedJson(context, CACHE, HanaNewsParser.encodePage(parsed)) }
                .onFailure { if (it is CancellationException) throw it }
        }
        return parsed
    }

    suspend fun post(id: Long): HanaNewsPost = withContext(Dispatchers.IO) {
        val post = HanaNewsParser.parseDetail(fetchHtml(detailUrl(id)), id)
        if (post.title.isEmpty() && post.blocks.isEmpty()) throw IOException("하나뉴스 글을 읽지 못했습니다")
        post
    }

    internal fun log(message: String, e: Throwable) {
        Log.w(TAG, message, e)
    }
}

/**
 * 사진 받기 — 급식 사진(MainActivity 의 loadRemoteBitmap)과 같은 OkHttp + BitmapFactory 방식에, 원본(수 MB JPG)을 그릴 폭만큼
 * 줄여 디코드하고(inSampleSize) 메모리 캐시를 둡니다. 본문에 사진이 30장 넘게 있어 한 번에 4장까지만 받습니다.
 */
internal object HanaNewsImages {
    private val memory = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(48L * 1024 * 1024).toInt(),
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    /** 한 번 본 사진의 가로:세로 — 다시 그릴 때 받는 동안의 자리를 같은 높이로 잡아 스크롤이 튀지 않게. */
    private val ratios = ConcurrentHashMap<String, Float>()
    private val gate = Semaphore(4)

    private fun key(url: String, width: Int) = "$width|$url"

    fun peek(url: String, width: Int): ImageBitmap? = memory.get(key(url, width))?.asImageBitmap()

    fun ratio(url: String): Float? = ratios[url]

    suspend fun load(url: String, width: Int): ImageBitmap? {
        peek(url, width)?.let { return it }
        return withContext(Dispatchers.IO) {
            gate.withPermit {
                memory.get(key(url, width))?.let { return@withPermit it.asImageBitmap() }
                val bitmap = try {
                    HanaNewsApi.client.newCall(HanaNewsApi.request(url)).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val bytes = response.body?.bytes() ?: return@use null
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                        ratios[url] = bounds.outWidth.toFloat() / bounds.outHeight
                        var sample = 1
                        while (bounds.outWidth / (sample * 2) >= width.coerceAtLeast(1)) sample *= 2
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    HanaNewsApi.log("image failed: $url", e)
                    null
                }
                bitmap?.also { memory.put(key(url, width), it) }?.asImageBitmap()
            }
        }
    }
}

private fun openNewsInBrowser(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun newsDate(date: LocalDate?): String? = date?.let { prettyPortalDate(it.toString()) }

// MARK: - 목록 화면

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HanaNewsScreen(onDismiss: () -> Unit, embedded: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<HanaNewsItem>>(emptyList()) }
    var nextPage by remember { mutableIntStateOf(2) }
    var ended by remember { mutableStateOf(false) }
    var firstLoading by remember { mutableStateOf(true) }
    var firstFailed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var moreFailed by remember { mutableStateOf(false) }
    // 1쪽을 새로 받을 때마다 올라갑니다 — 그 전에 시작한 다음 쪽 받기의 결과는 버립니다(새 목록 뒤에 옛 2쪽이 붙지 않게).
    var generation by remember { mutableIntStateOf(0) }
    var opened by remember { mutableStateOf<HanaNewsItem?>(null) }

    fun show(page: HanaNewsPage) {
        generation++
        items = page.items
        nextPage = page.page + 1
        ended = page.isLast
        moreFailed = false
    }

    // 1쪽 받기 — 실패하면 보던 목록(캐시)은 그대로 두고, 보여 줄 게 없을 때만 '불러오지 못했습니다'.
    suspend fun loadFirst() {
        try {
            show(HanaNewsApi.page(context, 1))
            firstFailed = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HanaNewsApi.log("list failed", e)
            if (items.isEmpty()) firstFailed = true
        }
    }

    fun loadMore() {
        if (loadingMore || ended || items.isEmpty()) return
        val gen = generation
        val target = nextPage
        loadingMore = true
        moreFailed = false
        scope.launch {
            try {
                val page = HanaNewsApi.page(context, target)
                if (gen == generation) {
                    // 그사이 새 글이 올라오면 쪽 경계가 한 칸씩 밀려 같은 글이 두 번 올 수 있어 번호로 거릅니다.
                    val seen = items.mapTo(HashSet()) { it.id }
                    items = items + page.items.filter { it.id !in seen }
                    nextPage = target + 1
                    ended = page.isLast
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HanaNewsApi.log("page $target failed", e)
                if (gen == generation) moreFailed = true
            } finally {
                loadingMore = false
            }
        }
    }

    LaunchedEffect(Unit) {
        // 캐시를 먼저 보여 주고, 30분이 지났거나 없으면 뒤에서 새로 받습니다.
        val cached = try {
            HanaNewsApi.cachedFirstPage(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (cached != null && cached.page.items.isNotEmpty()) {
            show(cached.page)
            firstLoading = false
        }
        if (cached == null || !cached.fresh || cached.page.items.isEmpty()) loadFirst()
        firstLoading = false
    }

    PaneOrFullScreen(
        embedded = embedded,
        title = "하나뉴스",
        subtitle = "학교 홈페이지 소식",
        onDismiss = onDismiss,
    ) { toolbar ->
        val listState = rememberLazyListState()
        val nearEnd by remember {
            derivedStateOf {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                info.totalItemsCount > 0 && last >= info.totalItemsCount - 2
            }
        }
        LaunchedEffect(nearEnd, items.size, ended, loadingMore, moreFailed) {
            if (nearEnd && !moreFailed) loadMore()
        }
        val pullState = rememberPullToRefreshState()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val widthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else 1080
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    scope.launch {
                        refreshing = true
                        loadFirst()
                        refreshing = false
                    }
                },
                state = pullState,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullState,
                        isRefreshing = refreshing,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = toolbar.calculateTopPadding()),
                    )
                },
            ) {
                NewsList(
                    items = items,
                    listState = listState,
                    contentPadding = PaddingValues(
                        start = OneUi.PagePadding,
                        end = OneUi.PagePadding,
                        top = toolbar.calculateTopPadding() + 4.dp,
                        bottom = toolbar.calculateBottomPadding() + 24.dp,
                    ),
                    widthPx = widthPx,
                    firstLoading = firstLoading,
                    firstFailed = firstFailed,
                    loadingMore = loadingMore,
                    moreFailed = moreFailed,
                    onRetryFirst = {
                        firstFailed = false
                        firstLoading = true
                        scope.launch {
                            loadFirst()
                            firstLoading = false
                        }
                    },
                    onRetryMore = { loadMore() },
                    onOpen = { opened = it },
                )
            }
        }
    }

    opened?.let { item -> HanaNewsPostScreen(item, onDismiss = { opened = null }) }
}

@Composable
private fun NewsList(
    items: List<HanaNewsItem>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    contentPadding: PaddingValues,
    widthPx: Int,
    firstLoading: Boolean,
    firstFailed: Boolean,
    loadingMore: Boolean,
    moreFailed: Boolean,
    onRetryFirst: () -> Unit,
    onRetryMore: () -> Unit,
    onOpen: (HanaNewsItem) -> Unit,
) {
    val thumbPx = with(androidx.compose.ui.platform.LocalDensity.current) { NewsThumbSize.roundToPx() }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            items.isEmpty() && firstFailed -> item(key = "error") { NewsError(onRetryFirst) }
            items.isEmpty() && firstLoading -> item(key = "loading") { NewsLoadingRow("하나뉴스를 불러오는 중") }
            items.isEmpty() -> item(key = "empty") {
                Text(
                    "하나뉴스 글이 없습니다",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
            else -> {
                // 맨 위 글은 사진이 있으면 큰 사진 카드 — 사진이 없으면 큰 빈 자리 대신 다른 글처럼 행으로 둡니다.
                val featured = items.first().takeIf { it.image != null }
                if (featured != null) {
                    item(key = "featured-${featured.id}") {
                        FeaturedNewsCard(featured, widthPx, Modifier.animateItem()) { onOpen(featured) }
                    }
                }
                val rest = if (featured != null) items.drop(1) else items
                // 행은 카드 한 장에 9개씩 묶습니다 — 끝없이 이어 받는 목록을 한 장(한 항목)에 담으면 화면 밖 행까지 한꺼번에 그려집니다.
                rest.chunked(HanaNewsParser.PAGE_SIZE).forEach { chunk ->
                    item(key = "group-${chunk.first().id}") {
                        OneUiGroup(items = chunk, modifier = Modifier.animateItem()) { news ->
                            NewsRow(news, thumbPx) { onOpen(news) }
                        }
                    }
                }
                when {
                    moreFailed -> item(key = "more-error") {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            OneUiButton(
                                text = "더 불러오지 못했습니다 · 다시 시도",
                                onClick = onRetryMore,
                                style = OneUiButtonStyle.Neutral,
                            )
                        }
                    }
                    loadingMore -> item(key = "more-loading") { NewsLoadingRow("이전 글을 불러오는 중") }
                }
            }
        }
    }
}

private val NewsThumbSize = 78.dp

@Composable
private fun NewsLoadingRow(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiLoading(size = 18.dp, stroke = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun NewsError(onRetry: () -> Unit) {
    OneUiCard(Modifier.fillMaxWidth()) {
        Text("불러오지 못했습니다", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        OneUiButton(text = "다시 시도", onClick = onRetry, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun FeaturedNewsCard(item: HanaNewsItem, widthPx: Int, modifier: Modifier, onOpen: () -> Unit) {
    OneUiCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp), onClick = onOpen) {
        NewsPicture(item.image, widthPx, Modifier.fillMaxWidth().aspectRatio(16f / 9f), iconSize = 40.dp)
        Column(Modifier.fillMaxWidth().padding(horizontal = OneUi.CardPadding, vertical = 16.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            newsDate(item.date)?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.labelMedium, color = onPageVariantColor())
            }
        }
    }
}

@Composable
private fun NewsRow(item: HanaNewsItem, thumbPx: Int, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = OneUi.RowPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NewsPicture(
            item.image,
            thumbPx,
            Modifier.size(NewsThumbSize).clip(RoundedCornerShape(OneUi.CornerSmall)),
            iconSize = 26.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            item.excerpt?.let {
                Spacer(Modifier.height(2.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = onPageVariantColor(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            newsDate(item.date)?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.labelMedium, color = onPageVariantColor())
            }
        }
    }
}

/** 받은 사진(없으면 null)과 받기를 포기했는지. 메모리에 있으면 첫 그림부터 바로. */
@Composable
private fun rememberNewsBitmap(url: String, widthPx: Int): Pair<ImageBitmap?, Boolean> {
    var bitmap by remember(url, widthPx) { mutableStateOf(HanaNewsImages.peek(url, widthPx)) }
    var failed by remember(url, widthPx) { mutableStateOf(false) }
    LaunchedEffect(url, widthPx) {
        if (bitmap == null) {
            val loaded = HanaNewsImages.load(url, widthPx)
            if (loaded == null) failed = true else bitmap = loaded
        }
    }
    return bitmap to failed
}

/** 목록의 사진 칸 — 받는 동안은 옅은 자리, 사진 없는 글·못 받은 사진은 옅은 자리 + 신문 아이콘. */
@Composable
private fun NewsPicture(url: String?, widthPx: Int, modifier: Modifier, iconSize: Dp) {
    val faint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    Box(modifier.background(faint), contentAlignment = Alignment.Center) {
        val (bitmap, failed) = if (url != null) rememberNewsBitmap(url, widthPx) else null to true
        val shown by animateFloatAsState(
            if (bitmap != null) 1f else 0f,
            spring(stiffness = Spring.StiffnessMediumLow),
            label = "newsPicture",
        )
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = shown },
            )
        } else if (failed) {
            Icon(
                painterResource(R.drawable.ic_newspaper),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

// MARK: - 본문 화면

/** 글 하나 — 글이 긴 화면이라 불투명 서리 페이지(개인정보 보호·의견 보내기와 같은 판)에 카드 없이 문단과 사진을 그대로. */
@Composable
fun HanaNewsPostScreen(item: HanaNewsItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var post by remember(item.id) { mutableStateOf<HanaNewsPost?>(null) }
    var failed by remember(item.id) { mutableStateOf(false) }
    var attempt by remember(item.id) { mutableIntStateOf(0) }
    LaunchedEffect(item.id, attempt) {
        failed = false
        try {
            post = HanaNewsApi.post(item.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HanaNewsApi.log("detail ${item.id} failed", e)
            failed = true
        }
    }
    val openWeb = { openNewsInBrowser(context, HanaNewsApi.detailUrl(item.id)) }
    // 누른 본문 사진 — 전체 화면에서 두 손가락으로 확대(아이폰 HanaNewsPostView 의 PhotoViewer 와 같음).
    var zoomUrl by remember(item.id) { mutableStateOf<String?>(null) }

    OneUiFullScreen(title = "하나뉴스", onDismiss = onDismiss, frosted = true) { toolbar ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val side = OneUi.PagePadding + 4.dp
            val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) {
                if (constraints.hasBoundedWidth) constraints.maxWidth - (side * 2).roundToPx() else 1080
            }.coerceAtLeast(1)
            val p = post
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = side,
                    end = side,
                    top = toolbar.calculateTopPadding() + 8.dp,
                    bottom = toolbar.calculateBottomPadding() + 32.dp,
                ),
            ) {
                item(key = "head") {
                    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                        Text(
                            p?.title?.takeIf { it.isNotEmpty() } ?: item.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        val meta = listOfNotNull(newsDate(p?.date ?: item.date), p?.views?.let { "조회 $it" }).joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(meta, style = MaterialTheme.typography.labelMedium, color = onPageVariantColor())
                        }
                    }
                }
                when {
                    failed -> item(key = "error") {
                        OneUiCard(Modifier.fillMaxWidth()) {
                            Text("불러오지 못했습니다", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OneUiButton(text = "다시 시도", onClick = { attempt++ }, modifier = Modifier.weight(1f))
                                OneUiButton(
                                    text = "홈페이지에서 보기",
                                    onClick = openWeb,
                                    style = OneUiButtonStyle.Neutral,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    p == null -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
                            OneUiLoading(size = 28.dp, stroke = 3.dp)
                        }
                    }
                    else -> {
                        itemsIndexed(p.blocks, key = { i, _ -> "b$i" }) { _, block ->
                            when (block) {
                                is HanaNewsBlock.Paragraph -> Text(
                                    block.text,
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                )
                                is HanaNewsBlock.Photo -> NewsPhoto(block.url, widthPx, Modifier.padding(vertical = 6.dp)) { zoomUrl = block.url }
                                HanaNewsBlock.Gap -> Spacer(Modifier.height(14.dp))
                            }
                        }
                        item(key = "web") {
                            OneUiButton(
                                text = "홈페이지에서 보기",
                                onClick = openWeb,
                                style = OneUiButtonStyle.Neutral,
                                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    zoomUrl?.let { NewsPhotoViewer(it, onDismiss = { zoomUrl = null }) }
}

/** 본문 사진 — 폭에 맞추고 비율 유지, 둥근 모서리. 받는 동안은 (한 번 본 사진이면 그 비율의) 옅은 자리. 다 받은 사진은 누르면 [onOpen](확대). */
@Composable
private fun NewsPhoto(url: String, widthPx: Int, modifier: Modifier = Modifier, onOpen: () -> Unit = {}) {
    val (bitmap, failed) = rememberNewsBitmap(url, widthPx)
    val ratio = (bitmap?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: HanaNewsImages.ratio(url) ?: (4f / 3f))
        .coerceIn(0.4f, 3f)
    val shown by animateFloatAsState(
        if (bitmap != null) 1f else 0f,
        spring(stiffness = Spring.StiffnessMediumLow),
        label = "newsPhoto",
    )
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(OneUi.CornerSmall))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
            .then(if (bitmap != null) Modifier.clickable(onClick = onOpen) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = shown },
            )
        } else if (failed) {
            Text("사진을 불러오지 못했습니다", style = MaterialTheme.typography.labelMedium, color = onPageVariantColor())
        }
    }
}

/**
 * 본문 사진 크게 보기 — 검은 바탕에 화면 폭의 두 배 해상도로 다시 받아 맞춰 보이고(받는 동안은 본문에서 쓰던 사진), 두 손가락으로
 * 1~5배 확대·이동, 두 번 누르면 2.5배 ↔ 원래 크기. 바깥을 누르거나 닫기·뒤로 가기로 닫습니다(급식 사진 보기와 같은 조작).
 */
@Composable
private fun NewsPhotoViewer(url: String, onDismiss: () -> Unit) {
    val screenPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp.roundToPx()
    }
    val (sharp, failed) = rememberNewsBitmap(url, (screenPx * 2).coerceAtMost(2400))
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.96f)).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            when {
                sharp != null -> Image(
                    bitmap = sharp,
                    contentDescription = "하나뉴스 사진",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                        .pointerInput(url) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1f) { scale = 1f; offset = androidx.compose.ui.geometry.Offset.Zero } else scale = 2.5f
                                },
                            )
                        }
                        .pointerInput(url) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                offset = if (scale > 1f) offset + pan else androidx.compose.ui.geometry.Offset.Zero
                            }
                        },
                )
                failed -> Text("사진을 불러오지 못했습니다", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                else -> OneUiLoading(size = 28.dp, stroke = 3.dp)
            }
            androidx.compose.material3.IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Close, contentDescription = "닫기", tint = Color.White)
            }
        }
    }
}
