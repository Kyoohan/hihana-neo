package com.skh.hihanaevo

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 개발자 메뉴의 확인 도구 — 서버 연결과 개발 빌드 서버. 결과는 사람이 읽을 글로 돌려줍니다.
 * 2026-11-28 Cloudflare 하위 도메인이 바뀌어 모든 서버 주소가 끊겼을 때, 앱에서는 '요약을 만들지 못했습니다'만 보여 원인을
 * 찾는 데 오래 걸렸습니다 — 이제 폰에서 바로 어느 서버가 안 닿는지 봅니다.
 */
object DevChecks {
    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
    }

    private const val SUMMARY = "https://hihana-summary.kyoohan0711ultra.workers.dev"
    /**
     * 개발 빌드끼리 업데이트하는 서버 주소 — 그런 서버를 쓰는 빌드에서만 덧붙는 기능이 앱을 켤 때 채웁니다. 비어 있으면(기본)
     * 아래 확인들을 건너뜁니다.
     */
    @Volatile var devFeedUrl: String = ""
    private val DEV_URL get() = devFeedUrl

    /** 요약 서버(요약·브리핑·날씨·공지를 함께 맡음)와 업데이트 서버. HTTP 응답이 오면 닿은 것 — 상태 코드까지 적습니다. */
    suspend fun servers(): String = withContext(Dispatchers.IO) {
        listOf(
            "요약·브리핑·날씨 서버" to "$SUMMARY/notice",
            "개발 빌드 업데이트 서버" to DEV_URL,
            "공개 업데이트(GitHub)" to "https://api.github.com/repos/Kyoohan/hihana-neo/releases/latest",
        ).filter { it.second.isNotBlank() }.joinToString("\n") { (name, url) ->
            val started = System.currentTimeMillis()
            val result = runCatching {
                client.newCall(Request.Builder().url(url).header("User-Agent", "HiHanaEvo-dev").build()).execute().use { it.code }
            }
            val ms = System.currentTimeMillis() - started
            result.fold(
                onSuccess = { code -> "$name: ${if (code in 200..299 || code == 204) "정상" else "응답 $code"} (${ms}ms)" },
                onFailure = { e -> "$name: 연결 안 됨 — ${e.javaClass.simpleName}" },
            )
        }
    }

    /** 사용자 수(익명, 요약 서버 /stats) — 오늘·최근 7일·이번 달과 앱 종류·버전별. */
    suspend fun users(): String = withContext(Dispatchers.IO) {
        runCatching {
            val body = client.newCall(Request.Builder().url("$SUMMARY/stats").header("x-app", "hihana-neo").build()).execute().use { r ->
                if (!r.isSuccessful) error("응답 ${r.code}")
                r.body?.string().orEmpty()
            }
            val o = JSONObject(body)
            val days = o.optJSONArray("days")
            val week = (0 until (days?.length() ?: 0)).joinToString("  ") { i ->
                val d = days!!.getJSONObject(i)
                "${d.optString("date").takeLast(5).replace('-', '/')} ${d.optInt("n")}"
            }
            fun map(key: String) = o.optJSONObject(key)?.let { m -> m.keys().asSequence().map { it to m.optInt(it) }.sortedByDescending { it.second }.joinToString(" · ") { "${it.first} ${it.second}" } }.orEmpty()
            "오늘 ${o.optInt("today")}명 · 이번 달 ${o.optInt("month")}명\n\n최근 7일\n$week\n\n이번 달 앱 종류: ${map("platforms")}\n버전: ${map("versions")}\n\n2026-11-29 부터 세기 시작 — 그 전 사용자는 앱을 열어야 잡힙니다."
        }.getOrElse { "사용자 수를 읽지 못했어요: ${it.message}" }
    }

    /** 개발 빌드 서버에 올라간 빌드 번호와 변경 사항 — 설치된 빌드와 나란히. */
    suspend fun devBuild(): String = withContext(Dispatchers.IO) {
        runCatching {
            if (DEV_URL.isBlank()) error("개발 빌드가 아니에요")
            val body = client.newCall(Request.Builder().url(DEV_URL).build()).execute().use { r ->
                if (!r.isSuccessful) error("응답 ${r.code}")
                r.body?.string().orEmpty()
            }
            val json = JSONObject(body)
            val name = json.optString("name")
            val build = Regex("\\d+").find(name)?.value
            val notes = json.optString("body").trim().lines().take(8).joinToString("\n")
            "설치된 빌드 ${BuildConfig.DEV_BUILD} · 서버 빌드 ${build ?: "?"}" +
                (if (build?.toIntOrNull()?.let { it > BuildConfig.DEV_BUILD } == true) " — 업데이트할 수 있어요" else "") +
                "\n\n$name\n$notes"
        }.getOrElse { "개발 빌드 서버를 읽지 못했어요: ${it.message}" }
    }
}
