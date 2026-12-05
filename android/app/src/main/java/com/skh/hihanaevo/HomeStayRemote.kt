package com.skh.hihanaevo

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.skh.hihanaevo.widget.HiHanaEvoWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * 귀가·귀교 보정 (2026-12-05) — 운영 쪽에서 요약 서버(/homestay)에 올린 목록을 받아 귀가 계산에 합칩니다.
 * 앱에 하드코딩한 학사 달력([SemesterCalendar])과 포털 학사일정만으로는 학교가 귀가일을 새로 정하거나 취소한 것을 앱 업데이트 없이
 * 따라가지 못해서, 관리자가 바로 더하거나(추가) 뺄(그날 그 종류를 무시) 수 있게 했습니다.
 *
 * 받는 때: 실행·복귀 때 공지를 확인하면서(5분에 한 번까지), 백그라운드 확인(HanaSyncWorker 30분·BoardWatch 5분) 때.
 * 서버 1분 캐시까지 더해 서버 목록이 바뀌면 앱을 열어 둔 사람은 몇 분 안에 바뀝니다. 실패하면 마지막으로 받은 목록을 그대로 씁니다.
 */
object HomeStayRemote {
    private const val ENDPOINT = "https://hihana-summary.kyoohan0711ultra.workers.dev/homestay"
    private const val PREFS = "homestay_remote"
    private const val KEY_RAW = "raw"
    private const val KEY_CHECKED = "checked_at"
    private const val INTERVAL_MS = 5 * 60_000L
    private const val TAG = "HomeStayRemote"

    /** 보정 한 건 — [remove] 면 그날 그 종류(귀가·귀교)를 무시합니다. 학년이 비면 모든 학년. */
    internal data class Fix(val date: LocalDate, val leave: Boolean, val grades: Set<Int>, val remove: Boolean)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build()
    }
    private val lock = Mutex()

    @Volatile private var memo: Pair<String, List<Fix>>? = null

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 마지막으로 받은 보정 — 네트워크 없이(귀가 계산·위젯이 부름). */
    internal fun fixes(context: Context): List<Fix> {
        val raw = prefs(context).getString(KEY_RAW, null).orEmpty()
        memo?.let { if (it.first == raw) return it.second }
        val parsed = if (raw.isBlank()) emptyList() else runCatching { parse(JSONObject(raw)) }.getOrDefault(emptyList())
        memo = raw to parsed
        return parsed
    }

    /** 서버 응답 원문 → 보정 목록. 읽지 못하는 줄은 건너뜁니다. */
    internal fun parse(o: JSONObject): List<Fix> {
        val arr = o.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val x = arr.optJSONObject(i) ?: return@mapNotNull null
            val date = runCatching { LocalDate.parse(x.optString("date")) }.getOrNull() ?: return@mapNotNull null
            val kind = x.optString("kind")
            if (kind != "leave" && kind != "return") return@mapNotNull null
            val g = x.optJSONArray("grades")
            val grades = (0 until (g?.length() ?: 0)).map { g!!.optInt(it) }.filter { it in 1..3 }.toSet()
            Fix(date, kind == "leave", grades, x.optBoolean("remove"))
        }
    }

    /**
     * 서버에 묻고(5분에 한 번까지, [force] 면 늘) 바뀌었으면 귀가 기간을 다시 계산하고 위젯·Now Bar 를 고칩니다. 바뀌었으면 true.
     * 200 이면 저장, 204 면 비움, 다른 응답·실패면 그대로 둡니다.
     */
    suspend fun refresh(context: Context, force: Boolean = false): Boolean = lock.withLock {
        val app = context.applicationContext
        val p = prefs(app)
        val now = System.currentTimeMillis()
        if (!force && now - p.getLong(KEY_CHECKED, 0L) < INTERVAL_MS) return@withLock false
        val fetched: String? = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(ENDPOINT)
                    .header("x-app", "hihana-neo")
                    .header("x-platform", "android")
                    .header("x-version", BuildConfig.VERSION_NAME)
                    .build()
                client.newCall(request).execute().use { res ->
                    when (res.code) {
                        200 -> res.body?.string()?.takeIf { body -> runCatching { JSONObject(body) }.isSuccess }
                        204 -> ""
                        else -> null
                    }
                }
            }.onFailure { Log.d(TAG, "fetch failed: ${it.message}") }.getOrNull()
        } ?: return@withLock false
        val before = p.getString(KEY_RAW, null).orEmpty()
        p.edit().putString(KEY_RAW, fetched).putLong(KEY_CHECKED, now).apply()
        // 서버는 저장할 때마다 id(저장 시각)를 바꾸므로 원문이 같으면 목록도 같습니다.
        if (fetched == before) return@withLock false
        if (fixes(app) == parse(runCatching { JSONObject(before) }.getOrDefault(JSONObject()))) return@withLock false
        // 귀가 기간을 다시 — 홈은 HomeStaySchedule.revision 으로, 위젯·Now Bar 는 여기서 바로.
        if (runCatching { HomeStaySchedule.refresh(app) }.getOrDefault(false)) {
            runCatching { HiHanaEvoWidget().updateAll(app) }
            runCatching { LiveActivity.update(app) }
        }
        true
    }
    // 사용자 데이터 지우기(clearStudentData)에서는 지우지 않습니다 — 학생 정보가 아닌 학교 전체 값이라 계정을 바꿔도 그대로입니다.
}
