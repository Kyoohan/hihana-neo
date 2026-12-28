package com.skh.hihanaevo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// 파일이 깨지면(저장 중 전원 꺼짐 등) 읽기가 CorruptionException 을 던지고, MainActivity.onCreate 가 테마·강조색을
// runBlocking 으로 읽으므로 데이터를 지우기 전까지 켤 때마다 꺼졌습니다. 깨진 파일은 빈 설정으로 바꿔 기본값으로 켜지게 합니다
// — 면학 위치·위젯 설정은 잃지만 앱이 안 켜지는 것보다 낫습니다. (2026-12-02 점검)
private val Context.planDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "study_plan",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * 면학 위치 저장소 (자정 자동 초기화).
 *
 * iOS 판은 App Group UserDefaults 로 앱·위젯·워치가 값을 공유하지만, 안드로이드는
 * 위젯이 앱과 같은 프로세스에서 도는 게 보통이라 DataStore 하나만 있으면 됩니다.
 */
object PlanStore {

    val seoulZone: ZoneId = ZoneId.of("Asia/Seoul")
    private val dayFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private val payloadKey = stringPreferencesKey("studyPlanPayload")
    private val dayKeyName = stringPreferencesKey("studyPlanDay")
    /** 포털 동기화가 넣은 값({타임: 저장값})과 그 날짜 — 다음 동기화에 없는 것만 지우려고. */
    private val portalPayloadKey = stringPreferencesKey("studyPlanPortal")
    private val portalDayKey = stringPreferencesKey("studyPlanPortalDay")
    /**
     * 날짜별 1타임 면학 위치 기록({"2026-12-13":"library:2-34"}) — 면학 위치는 자정에 비워지지만, 시험 날 08~14시엔 **전날** 1타임
     * 자리에 앉아야 해서(연수 자료) 며칠치만 따로 남겨 둡니다.
     */
    private val dayOneHistoryKey = stringPreferencesKey("studyPlanDay1History")
    private val mealItemsKey = stringPreferencesKey("mealItems")
    private val mealPayloadKey = stringPreferencesKey("mealPayload")
    private val mealAllergensKey = stringPreferencesKey("mealAllergens")
    private val mealPhotosKey = stringPreferencesKey("mealPhotos")
    private val mealDayKeyName = stringPreferencesKey("mealDay")
    private val homeOpacityKey = intPreferencesKey("widgetOpacityHome")
    private val homeThemeKey = stringPreferencesKey("widgetThemeHome")
    private val homeAccentKey = stringPreferencesKey("widgetAccentHome")
    private val kindColorsKey = stringPreferencesKey("widgetKindColors")
    private val accentColorKey = intPreferencesKey("accentColor")
    private val appThemeKey = stringPreferencesKey("appTheme")
    private val studentGradeKey = intPreferencesKey("studentGrade")
    private val studentCohortKey = intPreferencesKey("studentCohort")
    private val allergyCodesKey = stringPreferencesKey("allergyCodes")

    /** 예전엔 투명도·테마를 다른 키로도 저장했습니다 — 마이그레이션용 */
    private val legacyOpacityKey = intPreferencesKey("widgetOpacityPercent")
    /** 위젯 불투명도를 한 번 기본값으로 되돌렸는지 — 값이 [OPACITY_RESET_VERSION] 보다 낮으면 다음에 읽을 때 되돌립니다. */
    private val opacityResetKey = intPreferencesKey("widgetOpacityReset")
    private val legacyThemeKey = stringPreferencesKey("widgetTheme")

    /** 위젯 테마 — 시스템 설정을 따르거나 라이트/다크로 고정합니다 */
    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    val themes: List<String> = listOf(THEME_SYSTEM, THEME_LIGHT, THEME_DARK)

    /** 설정 화면에 표시할 한글 라벨 */
    fun themeLabel(theme: String): String = when (theme) {
        THEME_LIGHT -> "라이트"
        THEME_DARK -> "다크"
        else -> "시스템"
    }

    /** 위젯 강조 글자(현재 블록 이름·카운트다운) 색 — 블록 종류별 고정 색 / 앱 강조 색 / 일반 글자색과 같게 */
    const val WIDGET_ACCENT_KIND = "kind"
    const val WIDGET_ACCENT_APP = "app"
    const val WIDGET_ACCENT_TEXT = "text"

    val widgetAccents: List<String> = listOf(WIDGET_ACCENT_KIND, WIDGET_ACCENT_APP, WIDGET_ACCENT_TEXT)

    fun widgetAccentLabel(mode: String): String = when (mode) {
        WIDGET_ACCENT_APP -> "앱 강조 색"
        WIDGET_ACCENT_TEXT -> "글자색과 같게"
        else -> "종류별 색"
    }

    suspend fun homeWidgetAccent(context: Context): String {
        val prefs = context.planDataStore.data.first()
        return prefs[homeAccentKey] ?: WIDGET_ACCENT_KIND
    }

    /** '종류별 색'에서 사용자가 바꾼 색 — Accent 이름 → ARGB. 없는 항목은 기본 색을 씁니다. */
    suspend fun widgetKindColors(context: Context): Map<String, Int> {
        val raw = context.planDataStore.data.first()[kindColorsKey] ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            json.keys().asSequence().associateWith { json.getInt(it) }
        }.getOrDefault(emptyMap())
    }

    /** [argb] 가 null 이면 그 종류를 기본 색으로 되돌립니다. */
    suspend fun setWidgetKindColor(context: Context, kind: String, argb: Int?) {
        val current = widgetKindColors(context).toMutableMap()
        if (argb == null) current.remove(kind) else current[kind] = argb
        context.planDataStore.edit { prefs ->
            if (current.isEmpty()) prefs.remove(kindColorsKey)
            else prefs[kindColorsKey] = JSONObject(current as Map<*, *>).toString()
        }
    }

    suspend fun resetWidgetKindColors(context: Context) {
        context.planDataStore.edit { prefs -> prefs.remove(kindColorsKey) }
    }

    suspend fun setHomeWidgetAccent(context: Context, mode: String) {
        context.planDataStore.edit { prefs ->
            prefs[homeAccentKey] = if (mode in widgetAccents) mode else WIDGET_ACCENT_KIND
        }
    }

    /**
     * 강조 색 저장값 센티넬 — 0 이면 배경화면 기반 Material You 동적 색을 따릅니다.
     * (ARGB 는 0xFF______ 라 0 과 겹치지 않아 저장 스키마 변경 없이 구분됩니다.)
     */
    const val AUTO_ACCENT_COLOR: Int = 0

    /** 앱·위젯이 함께 쓰는 강조 색 (ARGB). 값이 없으면 자동(배경화면)입니다. */
    suspend fun accentColor(context: Context): Int {
        val prefs = context.planDataStore.data.first()
        return prefs[accentColorKey] ?: AUTO_ACCENT_COLOR
    }

    suspend fun setAccentColor(context: Context, argb: Int) {
        context.planDataStore.edit { prefs -> prefs[accentColorKey] = argb }
    }

    private val lastSyncAtKey = longPreferencesKey("lastSyncAt")

    /** 포털에서 마지막으로 성공적으로 받아온 시각(ms) — 오프라인일 때 "마지막 동기화" 표시에 씁니다. 없으면 0. */
    suspend fun lastSyncAt(context: Context): Long = context.planDataStore.data.first()[lastSyncAtKey] ?: 0L

    suspend fun markSynced(context: Context, at: Long = System.currentTimeMillis()) {
        context.planDataStore.edit { prefs -> prefs[lastSyncAtKey] = at }
    }

    /** 아무것도 고르지 않았을 때의 학년 — 기수로는 그 해 2학년 기수. */
    const val DEFAULT_STUDENT_GRADE = 2

    /**
     * 내 기수([Cohort]). 예전엔 학년(1~3)을 저장했는데, 학년은 3월마다 바뀌어 과도기(겨울방학·새 학년 일정)에 어긋나서 기수로 바꿨습니다
     * (2026-12-19). 예전 학년 값만 있으면 지금 학년도의 기수로 한 번 옮겨 적습니다.
     */
    suspend fun studentCohort(context: Context): Int {
        val prefs = context.planDataStore.data.first()
        prefs[studentCohortKey]?.let { return it }
        val cohort = Cohort.of((prefs[studentGradeKey] ?: DEFAULT_STUDENT_GRADE).coerceIn(1, 3), today())
        if (prefs[studentGradeKey] != null) setStudentCohort(context, cohort)
        return cohort
    }

    suspend fun setStudentCohort(context: Context, cohort: Int) {
        context.planDataStore.edit { prefs -> prefs[studentCohortKey] = cohort }
    }

    suspend fun cohort(context: Context): StudentCohort = StudentCohort(studentCohort(context))

    /** 오늘의 내 학년(1~3) — 기수에서 계산. 3월 1일이 되면 저절로 하나 오릅니다. 날마다 다른 일정은 [Cohort.gradeOn] 으로 그날 학년을. */
    suspend fun studentGrade(context: Context): Int = Cohort.clampedGrade(studentCohort(context), today())

    /**
     * 추적할 급식 알레르기 코드(교육청 19종). 저장값이 없으면 [DEFAULT_ALLERGY_CODES](없음)로 동작합니다.
     * 저장값은 앱 데이터에 남으므로 앱 내 업데이트(같은 서명 키)로는 초기화되지 않습니다.
     */
    suspend fun allergyCodes(context: Context): Set<Int> {
        val prefs = context.planDataStore.data.first()
        val raw = prefs[allergyCodesKey] ?: return DEFAULT_ALLERGY_CODES
        return raw.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    suspend fun setAllergyCodes(context: Context, codes: Set<Int>) {
        context.planDataStore.edit { prefs ->
            prefs[allergyCodesKey] = codes.sorted().joinToString(",")
        }
    }

    fun today(): LocalDate = LocalDate.now(seoulZone)

    // MARK: 임의 JSON 캐시 (알리미·학사일정·게시판·일자별 급식)

    /** DataStore 에 저장된 캐시 한 건 — [at] 은 저장 시각(ms)이라 호출부가 TTL 을 판단합니다. */
    data class CachedJson(val value: String, val at: Long)

    private fun cacheValueKey(name: String) = stringPreferencesKey("cacheValue_$name")
    private fun cacheTimeKey(name: String) = longPreferencesKey("cacheTime_$name")

    suspend fun cachedJson(context: Context, name: String): CachedJson? {
        val prefs = context.planDataStore.data.first()
        return prefs[cacheValueKey(name)]?.let { CachedJson(it, prefs[cacheTimeKey(name)] ?: 0L) }
    }

    suspend fun writeCachedJson(context: Context, name: String, value: String, at: Long = System.currentTimeMillis()) {
        context.planDataStore.edit { prefs ->
            prefs[cacheValueKey(name)] = value
            prefs[cacheTimeKey(name)] = at
        }
    }

    suspend fun removeCachedJson(context: Context, name: String) {
        val value = cacheValueKey(name)
        val time = cacheTimeKey(name)
        if (context.planDataStore.data.first()[value] == null) return
        context.planDataStore.edit { prefs ->
            prefs.remove(value)
            prefs.remove(time)
        }
    }

    /**
     * 학사시스템 연결 해제·계정 바꾸기 때 이전 학생의 것만 지웁니다 (2026-12-02 점검).
     * 예전엔 아이디·비밀번호만 지워, 면학 위치(직접 고른 것 포함)·포털 기록·시간표·학사 캐시가 남아
     * 위젯·Now Bar·홈이 다음 동기화 전까지 이전 학생의 면학 위치와 외출을 계속 보여 줬습니다.
     * iOS AppModel.signOut 처럼 면학 위치 저장값(studyPlanPayload/Day)과 포털 기록(studyPlanPortal/Day),
     * 마지막 동기화 시각, 그리고 [cacheNames]·[cachePrefixes] 에 해당하는 JSON 캐시를 한 번의 edit 로 지웁니다.
     * 테마·색·학년·알레르기·위젯 설정과 급식·날씨 같은 학교 공통 캐시는 건드리지 않습니다(호출부가 이름으로 고름).
     */
    suspend fun clearStudentData(context: Context, cacheNames: Collection<String>, cachePrefixes: Collection<String>) {
        context.planDataStore.edit { prefs ->
            prefs.remove(payloadKey)
            prefs.remove(dayKeyName)
            prefs.remove(portalPayloadKey)
            prefs.remove(portalDayKey)
            prefs.remove(dayOneHistoryKey)
            prefs.remove(lastSyncAtKey)
            val cached = prefs.asMap().keys.map { it.name }
                .filter { it.startsWith("cacheValue_") }
                .map { it.removePrefix("cacheValue_") }
            val targets = cached.filter { name -> name in cacheNames || cachePrefixes.any { name.startsWith(it) } }
            for (name in targets) {
                prefs.remove(cacheValueKey(name))
                prefs.remove(cacheTimeKey(name))
            }
        }
    }

    /** 위젯 불투명도 기본값(%) — 삼성 홈의 아크릴 흐림 위에 얹을 때의 진하기. */
    const val DEFAULT_WIDGET_OPACITY = 45

    /**
     * 위젯 바탕이 삼성 홈의 진짜 흐림(아크릴)으로 바뀌며(14.0) 예전 불투명도는 뜻이 달라져, 업데이트 뒤 처음 읽을 때 한 번
     * 저장된 값을 기본값으로 덮어씁니다. 다시 한 번 모두 되돌려야 할 때 이 숫자를 올립니다.
     */
    private const val OPACITY_RESET_VERSION = 2

    /** 위젯 불투명도 조절 단위(%) — 설정·위젯 설정의 슬라이더가 이 간격으로 멈춥니다. */
    const val WIDGET_OPACITY_STEP = 5

    /** 위젯 불투명도(%) */
    suspend fun homeWidgetOpacity(context: Context): Int = readOpacity(context, homeOpacityKey)

    suspend fun setHomeWidgetOpacity(context: Context, percent: Int) = writeOpacity(context, homeOpacityKey, percent)

    private suspend fun readOpacity(context: Context, key: Preferences.Key<Int>): Int {
        var prefs = context.planDataStore.data.first()
        if ((prefs[opacityResetKey] ?: 0) < OPACITY_RESET_VERSION) {
            prefs = context.planDataStore.edit {
                it[homeOpacityKey] = DEFAULT_WIDGET_OPACITY
                it.remove(legacyOpacityKey)
                it[opacityResetKey] = OPACITY_RESET_VERSION
            }
        }
        return prefs[key] ?: prefs[legacyOpacityKey] ?: DEFAULT_WIDGET_OPACITY
    }

    private suspend fun writeOpacity(context: Context, key: Preferences.Key<Int>, percent: Int) {
        context.planDataStore.edit { prefs ->
            prefs[key] = percent.coerceIn(10, 100)
        }
    }

    /** 위젯 테마 */
    suspend fun homeWidgetTheme(context: Context): String = readTheme(context, homeThemeKey)

    suspend fun setHomeWidgetTheme(context: Context, theme: String) = writeTheme(context, homeThemeKey, theme)

    /**
     * 앱 자체의 테마 — 위젯 테마와 별도 키로 저장하며, 위젯 레거시 키로 폴백하지 않습니다.
     * 값이 없으면 시스템 설정을 따릅니다.
     */
    suspend fun appTheme(context: Context): String {
        val prefs = context.planDataStore.data.first()
        return prefs[appThemeKey] ?: THEME_SYSTEM
    }

    suspend fun setAppTheme(context: Context, theme: String) = writeTheme(context, appThemeKey, theme)

    private suspend fun readTheme(context: Context, key: Preferences.Key<String>): String {
        val prefs = context.planDataStore.data.first()
        return prefs[key] ?: prefs[legacyThemeKey] ?: THEME_SYSTEM
    }

    private suspend fun writeTheme(context: Context, key: Preferences.Key<String>, theme: String) {
        context.planDataStore.edit { prefs ->
            prefs[key] = if (theme in themes) theme else THEME_SYSTEM
        }
    }

    fun dayKey(date: LocalDate): String = date.format(dayFormatter)

    /** 저장된 날짜가 오늘이 아니면 빈 값을 돌려줍니다 → 자정 자동 초기화 */
    suspend fun payload(context: Context, date: LocalDate = today()): Map<String, String> {
        val prefs = context.planDataStore.data.first()
        if (prefs[dayKeyName] != dayKey(date)) return emptyMap()
        val raw = prefs[payloadKey] ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            json.keys().asSequence().associateWith { json.getString(it) }
        }.getOrDefault(emptyMap())
    }

    suspend fun place(context: Context, slot: PlanSlot, date: LocalDate = today()): StudyPlace? {
        val stored = payload(context, date)[slot.name]?.let { StudyPlace.fromStorageValue(it) }
        return stored ?: slot.defaultPlace
    }

    suspend fun set(context: Context, place: StudyPlace?, slot: PlanSlot, date: LocalDate = today()) {
        val current = payload(context, date).toMutableMap()
        if (place != null) current[slot.name] = place.storageValue else current.remove(slot.name)
        write(context, current, dayKey(date))
    }

    /**
     * 포털 동기화 결과를 한 번에 씁니다. 지난번 동기화가 넣었는데 이번엔 없는 타임(도서관 자리를 취소함, 교과교실 신청이
     * 반려됨 등)은, 지금 값이 그때 넣은 값 그대로일 때만 지웁니다 — 그 사이 직접 고른 위치는 그대로(2026-12-02 제보).
     * [removeMissing] 이 false 면(일부 조회 실패) 지우지 않고 덮어쓰기만 합니다.
     */
    suspend fun applyPortal(context: Context, fresh: Map<PlanSlot, StudyPlace>, date: LocalDate = today(), removeMissing: Boolean = true) {
        val day = dayKey(date)
        val prefs = context.planDataStore.data.first()
        val before = if (prefs[portalDayKey] == day) {
            runCatching { JSONObject(prefs[portalPayloadKey] ?: "{}").let { j -> j.keys().asSequence().associateWith { j.getString(it) } } }
                .getOrDefault(emptyMap())
        } else {
            emptyMap()
        }
        val current = payload(context, date).toMutableMap()
        val now = fresh.entries.associate { it.key.name to it.value.storageValue }.toMutableMap()
        for ((slot, value) in before) {
            if (slot in now) continue
            if (removeMissing) {
                if (current[slot] == value) current.remove(slot)
            } else {
                now[slot] = value // 이번엔 확인하지 못했으니 기록만 이어 둡니다.
            }
        }
        fresh.forEach { (slot, place) -> current[slot.name] = place.storageValue }
        write(context, current, day)
        val json = JSONObject()
        now.forEach { (k, v) -> json.put(k, v) }
        context.planDataStore.edit { it[portalPayloadKey] = json.toString(); it[portalDayKey] = day }
    }

    suspend fun write(context: Context, payload: Map<String, String>, dayKey: String) {
        val json = JSONObject()
        payload.forEach { (k, v) -> json.put(k, v) }
        context.planDataStore.edit { prefs ->
            prefs[payloadKey] = json.toString()
            prefs[dayKeyName] = dayKey
            prefs[dayOneHistoryKey] = updatedDayOneHistory(prefs[dayOneHistoryKey], dayKey, payload)
        }
    }

    /** 1타임 기록을 그날 값으로 고치고, [DAY_ONE_HISTORY_DAYS] 보다 오래된 날은 버립니다. 평일은 weekday1, 휴일은 weekend1. */
    private fun updatedDayOneHistory(raw: String?, dayKey: String, payload: Map<String, String>): String {
        val json = runCatching { JSONObject(raw ?: "{}") }.getOrDefault(JSONObject())
        val value = payload[PlanSlot.weekday1.name] ?: payload[PlanSlot.weekend1.name]
        if (value != null) json.put(dayKey, value) else json.remove(dayKey)
        val keepFrom = runCatching { LocalDate.parse(dayKey, dayFormatter).minusDays(DAY_ONE_HISTORY_DAYS) }.getOrNull()
        if (keepFrom != null) {
            json.keys().asSequence().toList().forEach { key ->
                val day = runCatching { LocalDate.parse(key, dayFormatter) }.getOrNull()
                if (day == null || day.isBefore(keepFrom)) json.remove(key)
            }
        }
        return json.toString()
    }

    private const val DAY_ONE_HISTORY_DAYS = 10L

    /** 그날 1타임 면학 위치(기록된 것만) — 시험 날 자습 자리(전날 1타임)를 찾을 때. 없으면 null. */
    suspend fun dayOnePlace(context: Context, date: LocalDate): StudyPlace? {
        val raw = context.planDataStore.data.first()[dayOneHistoryKey] ?: return null
        return runCatching { JSONObject(raw).optString(dayKey(date)) }.getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?.let { StudyPlace.fromStorageValue(it) }
    }

    /** 오늘 하루치 배정을 한 번에 읽어, Timetable.blocks() 에 동기 클로저로 넘기기 위한 헬퍼 */
    suspend fun placesForToday(context: Context, date: LocalDate = today()): Map<PlanSlot, StudyPlace?> {
        return PlanSlot.entries.associateWith { place(context, it, date) }
    }

    /**
     * 오늘의 급식 메뉴 항목 — 키는 [Meal.key], 값은 항목별 (이름, 알레르기 코드) 목록입니다.
     * 저장된 날짜가 오늘이 아니면 빈 값을 돌려줍니다(자정 자동 초기화).
     * 메뉴별 코드를 저장하기 전의 구버전 캐시면 빈 목록이라 호출부가 합친 문자열로 폴백합니다.
     */
    suspend fun mealItems(context: Context, date: LocalDate = today()): Map<String, List<MealItem>> {
        val prefs = context.planDataStore.data.first()
        if (prefs[mealDayKeyName] != dayKey(date)) return emptyMap()
        return decodeMealItems(prefs[mealItemsKey])
    }

    /**
     * 위젯·레거시 호출부를 위한 합친 메뉴 문자열 — 메뉴 항목에서 파생합니다.
     * 항목이 없으면(구버전 캐시) 예전에 저장한 문자열을 그대로 돌려줍니다.
     */
    suspend fun meals(context: Context, date: LocalDate = today()): Map<String, String> {
        val items = mealItems(context, date)
        if (items.isNotEmpty()) {
            return items.mapValues { (_, list) -> list.joinToString(", ") { it.name } }
        }
        return legacyMeals(context, date)
    }

    suspend fun writeMeals(
        context: Context,
        items: Map<String, List<MealItem>>,
        dayKey: String,
        photos: Map<String, String> = emptyMap(),
    ) {
        val json = JSONObject()
        items.forEach { (key, list) ->
            val array = JSONArray()
            list.forEach { item ->
                val obj = JSONObject()
                obj.put("n", item.name)
                obj.put("c", JSONArray(item.codes.sorted()))
                array.put(obj)
            }
            json.put(key, array)
        }
        context.planDataStore.edit { prefs ->
            prefs[mealItemsKey] = json.toString()
            prefs[mealDayKeyName] = dayKey
            if (photos.isEmpty()) {
                prefs.remove(mealPhotosKey)
            } else {
                val photoJson = JSONObject()
                photos.forEach { (key, value) -> photoJson.put(key, value) }
                prefs[mealPhotosKey] = photoJson.toString()
            }
        }
    }

    /** 끼니별 급식 사진 파일명 — 저장된 날짜가 오늘이 아니면 빈 값을 돌려줍니다. */
    suspend fun mealPhotos(context: Context, date: LocalDate = today()): Map<String, String> {
        val prefs = context.planDataStore.data.first()
        if (prefs[mealDayKeyName] != dayKey(date)) return emptyMap()
        val raw = prefs[mealPhotosKey] ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            json.keys().asSequence().associateWith { json.getString(it) }
        }.getOrDefault(emptyMap())
    }

    /**
     * 끼니별 알레르기 번호 합집합 — 메뉴 항목에서 파생하며, 위젯의 메뉴 단위 경고에 씁니다.
     * 항목이 없으면(구버전 캐시) 예전에 저장한 코드를 돌려줍니다.
     */
    suspend fun mealAllergens(context: Context, date: LocalDate = today()): Map<String, Set<Int>> {
        val items = mealItems(context, date)
        if (items.isNotEmpty()) {
            return items.mapValues { (_, list) -> list.flatMapTo(mutableSetOf()) { it.codes } }
        }
        return legacyMealAllergens(context, date)
    }

    /** 구버전 캐시(메뉴 합친 문자열) 폴백 — 자정 초기화 규칙은 동일합니다. */
    private suspend fun legacyMeals(context: Context, date: LocalDate): Map<String, String> {
        val prefs = context.planDataStore.data.first()
        if (prefs[mealDayKeyName] != dayKey(date)) return emptyMap()
        val raw = prefs[mealPayloadKey] ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            json.keys().asSequence().associateWith { json.getString(it) }
        }.getOrDefault(emptyMap())
    }

    /** 구버전 캐시(끼니별 코드 문자열) 폴백 */
    private suspend fun legacyMealAllergens(context: Context, date: LocalDate): Map<String, Set<Int>> {
        val prefs = context.planDataStore.data.first()
        if (prefs[mealDayKeyName] != dayKey(date)) return emptyMap()
        val raw = prefs[mealAllergensKey] ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            json.keys().asSequence().associateWith { key ->
                json.getString(key).split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
            }
        }.getOrDefault(emptyMap())
    }

    /** `{"lunch":[{"n":"배추겉절이","c":[9]}, ...]}` 형태를 [MealItem] 목록으로 풉니다. */
    private fun decodeMealItems(raw: String?): Map<String, List<MealItem>> {
        if (raw == null) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            json.keys().asSequence().associateWith { key ->
                val array = json.optJSONArray(key) ?: return@associateWith emptyList<MealItem>()
                (0 until array.length()).mapNotNull { index ->
                    val obj = array.optJSONObject(index) ?: return@mapNotNull null
                    val name = obj.optString("n")
                    if (name.isEmpty()) return@mapNotNull null
                    val codesArray = obj.optJSONArray("c")
                    val codes = if (codesArray == null) emptySet() else
                        (0 until codesArray.length()).mapNotNull { c ->
                            codesArray.optInt(c).takeIf { it > 0 }
                        }.toSet()
                    MealItem(name, codes)
                }
            }
        }.getOrDefault(emptyMap())
    }
}
