@file:OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)
package com.skh.hihanaevo

import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.flow.collect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.asPaddingValues
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import androidx.compose.animation.core.Animatable
import com.skh.hihanaevo.ui.OneUiChipStrip
import com.skh.hihanaevo.ui.onPageVariantColor
import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithContent
import android.os.Build
import kotlinx.coroutines.runBlocking
import android.graphics.RenderEffect
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.DisposableEffect
import android.content.Context
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.glance.appwidget.updateAll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.CompositionLocalProvider
import com.skh.hihanaevo.ui.AccentColorPickerDialog
import com.skh.hihanaevo.ui.AccentPresets
import com.skh.hihanaevo.ui.CustomAccentSwatch
import com.skh.hihanaevo.ui.LocalHazeState
import com.skh.hihanaevo.ui.LocalDialogHazeState
import com.skh.hihanaevo.ui.LocalMaterialHazeState
import com.skh.hihanaevo.ui.OneUiActionButton
import com.skh.hihanaevo.ui.OneUiActionDivider
import com.skh.hihanaevo.ui.OneUiActionPill
import com.skh.hihanaevo.ui.isDark
import com.skh.hihanaevo.ui.oneUiGlassSurface
import com.skh.hihanaevo.ui.OneUiHeaderInlineExtra
import com.skh.hihanaevo.ui.OneUiHeaderStackedExtra
import com.skh.hihanaevo.ui.oneUiHeaderTitleFits
import com.skh.hihanaevo.ui.cappedFontScale
import com.skh.hihanaevo.ui.OneUiCompactBarHeight
import com.skh.hihanaevo.ui.AppIcons
import com.skh.hihanaevo.ui.EvoChrome
import com.skh.hihanaevo.ui.EvoSheet
import com.skh.hihanaevo.ui.IconStyle
import com.skh.hihanaevo.ui.IconStyleStore
import com.skh.hihanaevo.ui.IconStylePreview
import com.skh.hihanaevo.ui.ButtonIconPreview
import com.skh.hihanaevo.ui.TabIconFor
import com.skh.hihanaevo.ui.EVO_NAV_SLOTS
import com.skh.hihanaevo.ui.floatingPill
import androidx.compose.animation.core.animateFloat
import com.skh.hihanaevo.ui.PageBackgroundStore
import com.skh.hihanaevo.ui.LiquidLens
import com.skh.hihanaevo.ui.LocalLiquidLight
import com.skh.hihanaevo.ui.rememberLiquidLight
import com.skh.hihanaevo.ui.liquidFrostStyle
import com.skh.hihanaevo.ui.BackgroundCropDialog
import com.skh.hihanaevo.ui.LocalPageBackground
import com.skh.hihanaevo.ui.rememberPageBackground
import androidx.activity.result.PickVisualMediaRequest
import com.skh.hihanaevo.ui.systemAccentColor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.HazeStyle
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.LocalBlurredPageBackground
import com.skh.hihanaevo.ui.blurredBackdrop
import com.skh.hihanaevo.ui.LocalOnPageColor
import com.skh.hihanaevo.ui.onPageColorFor
import com.skh.hihanaevo.ui.PerformanceMode
import com.skh.hihanaevo.ui.NavBarLabels
import com.skh.hihanaevo.ui.FrostOpacity
import com.skh.hihanaevo.ui.NewSettingDots
import com.skh.hihanaevo.ui.WhatsNew
import com.skh.hihanaevo.ui.OneUiPageBackdrop
import com.skh.hihanaevo.ui.hazeSourceUnlessPerf
import com.skh.hihanaevo.ui.AutoPerformance
import com.skh.hihanaevo.ui.PageBackgroundAdjust
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.animateDpAsState
import com.skh.hihanaevo.ui.Adaptive
import com.skh.hihanaevo.ui.centeredSidePadding
import com.skh.hihanaevo.ui.isExpandedWindow
import androidx.compose.ui.platform.LocalConfiguration
import com.skh.hihanaevo.ui.sidePaddingIn
import com.skh.hihanaevo.ui.OneUiAlertDialog
import com.skh.hihanaevo.ui.OneUiButton
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiChip
import com.skh.hihanaevo.ui.OneUiCollapsingHeader
import com.skh.hihanaevo.ui.OneUiDialog
import com.skh.hihanaevo.ui.OneUiDialogButton
import com.skh.hihanaevo.ui.OneUiDivider
import com.skh.hihanaevo.ui.OneUiFullScreen
import com.skh.hihanaevo.ui.OneUiGroupColumn
import com.skh.hihanaevo.ui.OneUiListItem
import com.skh.hihanaevo.ui.OneUiLoading
import com.skh.hihanaevo.ui.OneUiMetricIcon
import com.skh.hihanaevo.ui.OneUiRadio
import com.skh.hihanaevo.ui.OneUiRadioRow
import com.skh.hihanaevo.ui.OneUiSectionTitle
import com.skh.hihanaevo.ui.OneUiSlider
import com.skh.hihanaevo.ui.OneUiSwitch
import com.skh.hihanaevo.ui.OneUiTextButton
import com.skh.hihanaevo.ui.OneUiTextField
import com.skh.hihanaevo.ui.HiHanaEvoTheme
import com.skh.hihanaevo.ui.rememberOneUiHeaderState
import com.skh.hihanaevo.widget.HiHanaEvoWidget
import com.skh.hihanaevo.widget.WidgetKindColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    /** 알림 탭으로 들어온 알리미 열기 요청 — 이미 떠 있는 앱에서도 반응하도록 상태로 전달합니다. */
    private val openAlimRequest = mutableStateOf(false)

    /** 위젯 탭으로 들어온 탭 열기 요청 — onCreate/onNewIntent 모두에서 채웁니다. */
    private val openTabRequest = mutableStateOf<String?>(null)

    /** 게시판 알림 탭으로 들어온 요청 — 게시판 카테고리(ordinal)와, 한 건이면 바로 열 글 주소. */
    private val openBoardRequest = mutableStateOf<Int?>(null)
    private val openPostRequest = mutableStateOf<String?>(null)

    /** 백그라운드/외부 브라우저에서 돌아올 때마다 증가 — 포털에서 장소를 바꾼 뒤 복귀 시 재동기화합니다. */
    private val resumeSyncRequest = mutableStateOf(0)

    /** 최초 onResume(앱 시작)은 재동기화 대상이 아니므로 한 번 건너뜁니다. */
    private var hasResumed = false

    override fun onResume() {
        super.onResume()
        if (hasResumed) resumeSyncRequest.value++ else hasResumed = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 폰은 세로로만, 태블릿·펼친 폴드(가장 짧은 변 600dp 이상)는 가로·세로 모두 — 접고 펴면 액티비티가 다시 만들어져 여기서 다시 정합니다.
        requestedOrientation = if (resources.configuration.smallestScreenWidthDp < 600) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        PerformanceMode.load(this)
        NavBarLabels.load(this)
        IconStyleStore.load(this)
        FrostOpacity.load(this)
        WhatsNew.load(this, BuildConfig.VERSION_NAME)
        NewSettingDots.load(this, BuildConfig.VERSION_NAME)
        PageBackgroundAdjust.load(this)
        // 느린 기기면 프레임 시간을 재서 성능 모드를 자동으로 켭니다(기기당 한 번).
        AutoPerformance.watch(this)
        enableEdgeToEdge()
        openAlimRequest.value = intent?.getBooleanExtra(AlimNotifier.EXTRA_OPEN_ALIM, false) ?: false
        openTabRequest.value = intent?.getStringExtra(EXTRA_OPEN_TAB)
        consumeBoardExtras(intent)
        // 한 번 소비한 뒤 제거해, 재구성 시 같은 탭 요청이 다시 적용되지 않게 합니다.
        intent?.removeExtra(EXTRA_OPEN_TAB)
        // 저장된 앱 테마·강조색은 첫 프레임 전에 — 예전엔 시스템 테마로 먼저 그린 뒤 저장값을 읽어, 시스템이 다크·앱이 라이트면
        // 켤 때 잠깐 검었다가 하얘졌습니다.
        val initialTheme = runBlocking { PlanStore.appTheme(this@MainActivity) }
        val initialAccent = runBlocking { PlanStore.accentColor(this@MainActivity) }
        applyAppNightMode(this, initialTheme)
        setContent {
            HiHanaEvoApp(
                initialTheme = initialTheme,
                initialAccent = initialAccent,
                openAlimRequest = openAlimRequest,
                openTabRequest = openTabRequest,
                openBoardRequest = openBoardRequest,
                openPostRequest = openPostRequest,
                resumeSyncRequest = resumeSyncRequest,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openAlimRequest.value = intent.getBooleanExtra(AlimNotifier.EXTRA_OPEN_ALIM, false)
        openTabRequest.value = intent.getStringExtra(EXTRA_OPEN_TAB)
        consumeBoardExtras(intent)
        intent.removeExtra(EXTRA_OPEN_TAB)
    }

    private fun consumeBoardExtras(intent: Intent?) {
        if (intent == null) return
        if (intent.hasExtra(BoardNotifier.EXTRA_OPEN_BOARD)) {
            openBoardRequest.value = intent.getIntExtra(BoardNotifier.EXTRA_OPEN_BOARD, 0)
            intent.removeExtra(BoardNotifier.EXTRA_OPEN_BOARD)
        }
        intent.getStringExtra(BoardNotifier.EXTRA_OPEN_POST_URL)?.let {
            openPostRequest.value = it
            intent.removeExtra(BoardNotifier.EXTRA_OPEN_POST_URL)
        }
    }

    companion object {
        /** 위젯 탭 → 앱에서 열 탭 지정용 extra 키와 값. 위젯(HiHanaEvoWidget)도 함께 씁니다. */
        const val EXTRA_OPEN_TAB = "open_tab"
        const val TAB_TODAY = "today"
        const val TAB_BOARD = "board"
        const val TAB_MEAL = "meal"
        const val TAB_ACADEMIC = "academic"
        const val TAB_CLASSROOM = "classroom"
        /** 외출·외박 승인 알림 — 외출 내역을 엽니다. */
        const val TAB_OUTING_HISTORY = "outing_history"
        /** (2026-12-02) 공지 알림(RemoteNoticeNotifier) — 탭은 그대로 두고 공지 팝업만 띄웁니다. */
        const val TAB_NOTICE = "notice"
    }
}

/**
 * 강조 색 상태를 여기서 들고 있어야 설정에서 색을 바꿀 때 테마가 즉시 다시 그려집니다.
 */
@Composable
fun HiHanaEvoApp(
    initialTheme: String = PlanStore.THEME_SYSTEM,
    initialAccent: Int = PlanStore.AUTO_ACCENT_COLOR,
    openAlimRequest: MutableState<Boolean> = mutableStateOf(false),
    openTabRequest: MutableState<String?> = mutableStateOf<String?>(null),
    openBoardRequest: MutableState<Int?> = mutableStateOf<Int?>(null),
    openPostRequest: MutableState<String?> = mutableStateOf<String?>(null),
    resumeSyncRequest: MutableState<Int> = mutableStateOf(0),
) {
    val context = LocalContext.current
    var accentArgb by remember { mutableStateOf(initialAccent) }
    var appTheme by remember { mutableStateOf(initialTheme) }
    LaunchedEffect(appTheme) { applyAppNightMode(context, appTheme) }

    val darkTheme = when (appTheme) {
        PlanStore.THEME_DARK -> true
        PlanStore.THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }

    // 앱 테마를 시스템과 다르게(라이트/다크 고정) 골랐을 때 상태바 아이콘 색도 따라가게 합니다 —
    // 안 그러면 시스템 다크 + 앱 라이트 조합에서 흰 아이콘이 밝은 배경에 묻힙니다.
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(darkTheme) {
            val window = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    // 배경 사진 — 파일이 바뀔 때마다 버전이 올라가고, 그 키로 비트맵을 다시 읽어 전체 화면에 제공합니다.
    var backgroundVersion by remember { mutableStateOf(PageBackgroundStore.version(context)) }
    val pageBackground = rememberPageBackground(backgroundVersion)

    HiHanaEvoTheme(accentArgb = accentArgb, darkTheme = darkTheme) {
        val blurredPage = remember(pageBackground) { pageBackground?.let(::blurredBackdrop) }
        val screenAspect = LocalConfiguration.current.let { it.screenHeightDp.toFloat() / it.screenWidthDp.coerceAtLeast(1) }
        CompositionLocalProvider(
            LocalPageBackground provides pageBackground,
            // 카드 서리 유리가 비출, 미리 흐린 배경 사진 — 사진이 바뀔 때만 다시 만듭니다.
            LocalBlurredPageBackground provides blurredPage,
            // 사진 위에 바로 놓이는 헤더 글자·버튼 색 — 사진 위쪽 밝기에 따라 흰색/검정.
            LocalOnPageColor provides remember(blurredPage, screenAspect, PageBackgroundAdjust.brightness) {
                blurredPage?.let { onPageColorFor(it, 1f, screenAspect, PageBackgroundAdjust.brightness) }
            },
        ) {
        HiHanaEvoAppContent(
            accentArgb = accentArgb,
            onAccentChange = { accentArgb = it },
            appTheme = appTheme,
            onAppThemeChange = { appTheme = it },
            hasBackgroundPhoto = pageBackground != null,
            onBackgroundChanged = { backgroundVersion = PageBackgroundStore.version(context) },
            openAlimRequest = openAlimRequest,
            openTabRequest = openTabRequest,
            openBoardRequest = openBoardRequest,
            openPostRequest = openPostRequest,
            resumeSyncRequest = resumeSyncRequest,
        )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HiHanaEvoAppContent(
    accentArgb: Int,
    onAccentChange: (Int) -> Unit,
    appTheme: String,
    onAppThemeChange: (String) -> Unit,
    hasBackgroundPhoto: Boolean,
    onBackgroundChanged: () -> Unit,
    openAlimRequest: MutableState<Boolean>,
    openTabRequest: MutableState<String?>,
    openBoardRequest: MutableState<Int?>,
    openPostRequest: MutableState<String?>,
    resumeSyncRequest: MutableState<Int>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var today by remember { mutableStateOf(PlanStore.today()) }
    var places by remember { mutableStateOf<Map<PlanSlot, StudyPlace?>>(emptyMap()) }
    var isSyncing by remember { mutableStateOf(false) }
    // 전체 새로고침(아이콘·당겨서) 진행 중 — 급식·알리미까지 포함하므로 isSyncing 보다 길게 켜져 있습니다.
    var isRefreshingAll by remember { mutableStateOf(false) }
    var syncError by remember { mutableStateOf<String?>(null) }
    var editingSlot by remember { mutableStateOf<PlanSlot?>(null) }
    var showingAccountSheet by remember { mutableStateOf(false) }
    // 첫 실행 투어 — 새로 설치하면 새로 설치 투어, 이전 버전에서 올라왔으면 이번 버전 업데이트 투어를 한 번 (Dev 탭에서도 열 수 있음).
    var tourKind by remember { mutableStateOf(pendingTour(context)) }
    // 설치·업데이트 직후 한 번, '알람 및 리마인더' 권한이 없으면 켜 달라고 안내합니다 — 없으면 위젯·실시간 일정의
    // 남은 시간이 절전 중 5~15분씩 늦게 갱신됩니다. 버전마다 한 번만 (allowBackup 과 무관한 일반 SharedPreferences).
    var showingExactAlarmPrompt by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("prompts", Context.MODE_PRIVATE)
        val asked = prefs.getInt("exactAlarmPromptVersion", -1)
        // 투어가 뜨면 투어의 권한 장이 같은 안내를 하므로 건너뜁니다.
        if (!ExactAlarmPermission.isGranted(context) && asked != BuildConfig.VERSION_CODE && tourKind == null) {
            prefs.edit().putInt("exactAlarmPromptVersion", BuildConfig.VERSION_CODE).apply()
            showingExactAlarmPrompt = true
        }
    }
    // 계정 유무는 화면 상태로 들고 있어야 연동 직후 '지금' 카드·게시판 등이 바로 바뀝니다.
    var hasCredentials by remember { mutableStateOf(HanaCredentialStore.hasCredentials(context)) }
    // 연결된 아이디 — 계정 창에서 다른 학생 아이디로 바꿔 저장했는지 알아보려고 들고 있습니다 (2026-12-02 점검).
    var accountId by remember { mutableStateOf(HanaCredentialStore.memId(context)?.takeIf { hasCredentials }) }
    // 계정을 연결·해제하면 게시판 새 글 5분 확인도 따라 걸고 거둡니다.
    LaunchedEffect(hasCredentials) { BoardWatch.schedule(context) }
    // 오프라인 표시 — 네트워크 오류로 동기화에 실패하면 다이얼로그 대신 헤더에 조용히 표시하고 캐시로 버팁니다.
    var offline by remember { mutableStateOf(false) }
    var lastSyncAt by remember { mutableStateOf(0L) }
    var showingSettings by remember { mutableStateOf(false) }
    // 설정을 열면 새 버전 알림(톱니의 N)은 본 것으로. 새 설정이 있는 분류의 점은 그 분류를 열 때까지 따로 남습니다(NewSettingDots).
    LaunchedEffect(showingSettings) {
        if (showingSettings && WhatsNew.pending) WhatsNew.markSeen(context, BuildConfig.VERSION_NAME)
    }
    // 헤더 탭 버튼들이 쓰는 상태 — 설정을 특정 페이지로 열기, 홈 카드 순서 편집, 날씨, 게시판 검색.
    var settingsStartPage by remember { mutableStateOf<SettingsPage?>(null) }
    var editingHomeOrder by remember { mutableStateOf(false) }
    var showingPortalSearch by remember { mutableStateOf(false) }
    var showingClassroomSearch by remember { mutableStateOf(false) }
    var showingUnifiedSearch by remember { mutableStateOf(false) }
    // 통합 검색에서 '하이하나 전체 글에서 찾기'로 넘긴 검색어 — 하이하나 검색 화면이 열리며 바로 찾습니다.
    var portalSearchQuery by remember { mutableStateOf<String?>(null) }
    var showingAppInfo by remember { mutableStateOf(false) }
    // 앱 내 업데이트 상태 — 실행 시 한 번(6시간 캐시) 조용히 확인하고, 정보 화면에서 수동 확인/설치합니다.
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    val updateAvailable = updateState is UpdateState.Available || updateState is UpdateState.Downloading
    var homeWidgetOpacity by remember { androidx.compose.runtime.mutableFloatStateOf(PlanStore.DEFAULT_WIDGET_OPACITY.toFloat()) }
    var homeWidgetTheme by remember { mutableStateOf(PlanStore.THEME_SYSTEM) }
    var homeWidgetAccent by remember { mutableStateOf(PlanStore.WIDGET_ACCENT_KIND) }
    var widgetKindColors by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var studentCohort by remember { mutableStateOf(StudentCohort.ofGrade(PlanStore.DEFAULT_STUDENT_GRADE, PlanStore.today())) }
    // 추적할 급식 알레르기 — 설정에서 바꾸면 앱 배지·대시보드·위젯에 함께 반영됩니다.
    var allergyCodes by remember { mutableStateOf(DEFAULT_ALLERGY_CODES) }
    // 1타임 면학감독 교사 — 캐시된 학사일정에서 읽어 "오늘 남은 일정"의 면학실 행에 붙입니다.
    var weekday1Supervisor by remember { mutableStateOf<String?>(null) }
    var isLoadingMeals by remember { mutableStateOf(false) }
    var mealDays by remember { mutableStateOf<Map<String, DayMeals>>(emptyMap()) }
    // NEIS 부가 정보(칼로리·영양·원산지) — 날짜 키 → 끼니 키 → 정보.
    var neisDays by remember { mutableStateOf<Map<String, Map<String, NeisMealInfo>>>(emptyMap()) }
    var mealWeekMode by rememberSaveable { mutableStateOf(false) }
    var selectedMealDay by rememberSaveable { mutableStateOf(PlanStore.dayKey(PlanStore.today())) }
    // 급식 일간·주간 전환(헤더 버튼) — 일간 보기로 돌아오면 주간에서 고른 날짜를 버리고 오늘로 돌아갑니다.
    // 타임라인의 급식 블록에서 열 때 스크롤할 끼니 — 바뀔 때마다(tick) 급식 화면이 그 끼니로 갑니다.
    var mealFocus by remember { mutableStateOf<Meal?>(null) }
    var mealFocusTick by remember { mutableStateOf(0) }

    /**
     * 타임라인의 급식 블록 → 그날 식단의 그 끼니(2026-11-29 사용자 제보: 아침 급식을 눌러도 아침으로 가지 않음). 급식 일간 보기는
     * 오늘만 보여 주므로 다른 날이면 주간 보기로 그날을 엽니다.
     */
    fun focusMealFrom(date: LocalDate, meal: Meal) {
        selectedMealDay = PlanStore.dayKey(date)
        if (date != PlanStore.today()) mealWeekMode = true
        mealFocus = meal
        mealFocusTick++
    }

    fun toggleMealWeek() {
        mealWeekMode = !mealWeekMode
        if (!mealWeekMode) selectedMealDay = PlanStore.dayKey(PlanStore.today())
    }
    var tab by rememberSaveable { mutableStateOf(0) }
    // 폰은 늘 세 칸 하단 바 [홈 · 타임라인 · ⊞] — 홈은 예전 홈 그대로, 다른 화면은 ⊞ 에서 시트로. 큰 화면은 왼쪽 패널.
    val axisMode = !isExpandedWindow()
    // 세 칸 바의 타임라인 칸이 골라져 있는지, ⊞ 모든 기능이 열려 있는지.
    var axisTimeline by rememberSaveable { mutableStateOf(false) }
    var axisPanelOpen by remember { mutableStateOf(false) }
    // 홈 ↔ 타임라인 사이 위치(0 = 홈, 1 = 타임라인) — 옆으로 밀면 손가락을 따라가고, 놓거나 바의 칸을 누르면 스프링으로 붙습니다.
    // 끌기는 값을 바로 쓰고 움직임은 한 번에 하나 — EvoSheet 와 같은 이유(끌기 갱신을 코루틴으로 띄우면 늦게 온 것이 붙는
    // 움직임을 끊음).
    var axisPos by remember { mutableFloatStateOf(if (axisTimeline) 1f else 0f) }
    var axisTarget by remember { mutableFloatStateOf(axisPos) }
    var axisMove by remember { mutableStateOf<Job?>(null) }
    // 끄는 동안 손가락이 간 자리(칸 단위) — 타임라인에서 시작해 더 밀면 1 을 넘어 ⊞ 쪽으로 가고(캡슐만 따라감), 조금 넘으면
    // 모든 기능이 열립니다.
    var axisDrag by remember { mutableStateOf<Float?>(null) }
    var axisDragStart by remember { mutableFloatStateOf(0f) }
    fun axisSettle(target: Float, velocity: Float = 0f) {
        axisTarget = target
        axisMove?.cancel()
        axisMove = scope.launch { animate(axisPos, target, velocity, AxisSwipeSpring) { v, _ -> axisPos = v } }
    }
    LaunchedEffect(axisTimeline) {
        val target = if (axisTimeline) 1f else 0f
        if (axisDrag == null && axisTarget != target) axisSettle(target)
    }
    // 타임라인은 한 번 만들면 버리지 않습니다 — 넘길 때마다 새로 만들어 첫 프레임이 100~170ms 걸렸습니다. 앱이 뜬 뒤 잠시
    // 쉬었다 미리 만들어 두고, 홈으로 돌아올 때마다 처음 모습으로 되돌립니다(resetTick).
    var timelineWarm by remember { mutableStateOf(axisTimeline) }
    var timelineReset by remember { mutableStateOf(0) }
    LaunchedEffect(axisMode) {
        if (!axisMode || timelineWarm) return@LaunchedEffect
        kotlinx.coroutines.delay(1500)
        timelineWarm = true
    }
    LaunchedEffect(axisTimeline) {
        if (axisTimeline) {
            timelineWarm = true
            return@LaunchedEffect
        }
        snapshotFlow { axisPos == 0f }.first { it }
        timelineReset++
    }
    androidx.compose.runtime.SideEffect { EvoChrome.enabled = axisMode }
    var axisWeather by remember { mutableStateOf(false) }


    // 포털 시간표를 새로 설치할 때마다 증가 — 설치된 표가 아니라 Compose 상태라, 주간 표와
    // 오늘 블록이 이 값으로 다시 그려집니다.
    var timetableRevision by remember { mutableStateOf(0) }

    // 설정을 상단 아이콘으로 옮겨 하단 탭은 홈/시간표/급식/학사 네 개입니다.
    // 디버그 빌드에는 새 기능을 바로 눌러 볼 수 있는 Dev 탭이 하나 더 있습니다.
    // Dev 는 하단 바 대신 설정 → 개발자로 (디버그 빌드).
    val tabTitles = TabIndex.titles
    // 이전 버전 저장 상태(설정=3, 학사=4)가 복원돼도 범위를 벗어나지 않게 보정합니다.
    if (tab !in tabTitles.indices) tab = 0

    // 학사 탭
    // 게시판(1)을 기본으로 — 학사 탭에 들어오면 게시판이 먼저 보입니다.
    // 일정 탭 안의 선택 — 0 시간표, 1 학사일정.
    var scheduleSubTab by rememberSaveable { mutableStateOf(0) }
    var scheduleEntries by remember { mutableStateOf<List<HanaScheduleEntry>>(emptyList()) }
    var scheduleLoading by remember { mutableStateOf(false) }
    var scheduleError by remember { mutableStateOf<String?>(null) }
    var boardCategoryIndex by rememberSaveable { mutableStateOf(0) }
    // 예전엔 게시판 세그먼트 마지막 칸이 클래스룸이었습니다 — 그 번호가 남아 있으면 학생공지로.
    if (boardCategoryIndex >= BoardCategory.entries.size) boardCategoryIndex = 0
    var boardPosts by remember { mutableStateOf<List<HanaBoardPost>>(emptyList()) }
    // 세그먼트 배지에 보일 게시판별 안 읽은 글 수 — 캐시된 목록을 BoardReadStore 와 대조해 셉니다.
    var boardUnreadCounts by remember { mutableStateOf<Map<BoardCategory, Int>>(emptyMap()) }
    var boardLoading by remember { mutableStateOf(false) }
    // 홈 게시판 카드는 게시판 탭에서 마지막으로 연 게시판과 상관없이 늘 학생공지 — 따로 받아 둡니다.
    var homeBoardPosts by remember { mutableStateOf<List<HanaBoardPost>>(emptyList()) }
    var homeBoardLoading by remember { mutableStateOf(false) }
    // 구글 클래스룸 탭. 연결 여부·스냅샷은 ClassroomBridge/ClassroomStore 가 들고 있고 여기선 구독만.
    val classroomConnected = ClassroomBridge.connected.value == true || ClassroomStore.sampleMode.value
    // 숨긴 수업(수업 편집)을 뺀 스냅샷 — 탭 목록·배지·홈 일정 모두. 수업 편집 창만 전체를 씁니다.
    val classroomHidden = ClassroomCourseStore.hidden.value
    LaunchedEffect(Unit) { ClassroomCourseStore.load(context) }
    val classroomSnapshot = remember(ClassroomStore.snapshot.value, classroomHidden) { ClassroomStore.snapshot.value?.visible(classroomHidden) }
    var editingClassroomCourses by remember { mutableStateOf(false) }
    var classroomLoading by remember { mutableStateOf(false) }
    var classroomError by remember { mutableStateOf<String?>(null) }
    var classroomCourseFilter by rememberSaveable { mutableStateOf<String?>(null) }
    // 폰은 전체 화면으로, 큰 화면은 오른쪽 칸에 여는 클래스룸 글.
    var classroomPost by remember { mutableStateOf<ClassroomPost?>(null) }
    var classroomPane by remember { mutableStateOf<ClassroomPost?>(null) }
    // 게시글에서 AI 가 뽑은 일정 + 안 낸 클래스룸 과제 마감 — 홈 '일정' 카드와 일정 탭이 학사일정과 섞어 보여 줍니다.
    var boardAgenda by remember { mutableStateOf<List<AgendaItem>>(emptyList()) }
    LaunchedEffect(BoardAgendaStore.revision.intValue) { boardAgenda = withContext(Dispatchers.IO) { BoardAgendaStore.items(context) } }
    // 내 일정(직접 추가한 일정) — 학년 거르기 없이 그대로 섞습니다.
    var userAgenda by remember { mutableStateOf<List<AgendaItem>>(emptyList()) }
    LaunchedEffect(UserAgendaStore.revision.intValue) { userAgenda = withContext(Dispatchers.IO) { UserAgendaStore.items(context) } }
    // 일정 추가·수정 화면 — (고칠 일정 또는 null, 새 일정의 날).
    var editingUserEvent by remember { mutableStateOf<Pair<UserEvent?, LocalDate>?>(null) }
    // 방학 시간표(잔류 여부·방학 일정) — 홈의 잔류 질문 카드, 시간표 화면의 단추에서.
    var showingVacation by remember { mutableStateOf(false) }
    val agendaExtras = remember(boardAgenda, userAgenda, classroomSnapshot, classroomHidden, studentCohort) {
        // 숨긴 수업의 공지에서 뽑은 일정(cr:<글 id>:n)도 뺍니다. 다른 학년 대상 일정(1학년 수행평가 등)도 뺍니다.
        val hiddenPosts = ClassroomStore.snapshot.value?.posts?.filter { it.courseId in classroomHidden }?.map { it.id }?.toSet().orEmpty()
        boardAgenda.filter { it.forCohort(studentCohort) }
            .filterNot { it.source == AgendaSource.CLASSROOM && it.id.removePrefix("cr:").substringBefore(':') in hiddenPosts } +
            (classroomSnapshot?.agenda() ?: emptyList()) +
            userAgenda
    }
    // 신청·내역 블록 순서 편집 — 헤더의 연필(편집 중엔 체크) 아이콘. 다른 탭으로 가면 끝냅니다.
    var editingApplyOrder by remember { mutableStateOf(false) }
    var boardError by remember { mutableStateOf<String?>(null) }
    // 앱 내 웹뷰로 띄울 페이지 (null 이면 닫힘) — 게시글·신청·내역 페이지 공용
    var webPage by remember { mutableStateOf<HanaWebPage?>(null) }
    // 게시글은 포털 웹 대신 앱 화면(제목·AI 요약·본문·첨부)으로 엽니다 — url 과, 불러오는 동안 먼저 보일 제목.
    var boardPost by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var seatService by remember { mutableStateOf<SeatService?>(null) }
    // 신청·내역 밖(타임라인 블록·알림 등)에서 바로 연 신청 화면(교과교실·외출외박)·외출 내역·심야면학 — 신청·내역 안에서 여는 것과 같은 화면.
    var quickApply by remember { mutableStateOf<ApplyService?>(null) }
    var quickHistory by remember { mutableStateOf<ApplyService?>(null) }
    var showingMidnight by remember { mutableStateOf(false) }
    var showingPenalty by remember { mutableStateOf(false) }
    var showingHanaNews by remember { mutableStateOf(false) }
    // 타임라인의 면학 블록에서 열 때 처음 고를 타임 번호(면학 N타임) — 좌석·교과교실·심야면학 화면.
    var seatSession by remember { mutableStateOf<Int?>(null) }
    var classroomApplySession by remember { mutableStateOf<Int?>(null) }
    var midnightSession by remember { mutableStateOf(1) }

    /**
     * 타임라인의 면학 블록을 누르면 그 장소·타임의 신청 화면으로(2026-11-29 사용자 요청: '면학 2타임 도서관'을 누르면 도서관 신청의
     * 2타임). 신청 화면은 오늘 타임만 다루므로 오늘 블록일 때만 그 타임을 미리 고르고, 다른 날이면 화면만 엽니다(심야면학은 그대로).
     * 생활관·방과후·1인2기·미설정처럼 신청 화면이 따로 없는 곳은 예전처럼 신청·내역 탭.
     */
    fun openStudy(date: LocalDate, session: StudySession, place: StudyPlace?, fallback: () -> Unit) {
        val number = sessionNumber(session.name)
        val pick = number.takeIf { date == PlanStore.today() }
        when (place) {
            is StudyPlace.Library -> { seatSession = pick; seatService = SeatService.LIBRARY }
            is StudyPlace.StudyRoom -> { seatSession = pick; seatService = SeatService.STUDY_ROOM }
            is StudyPlace.ClassroomPlace -> { classroomApplySession = pick; quickApply = ApplyService.CLASSROOM }
            is StudyPlace.Midnight -> { midnightSession = number ?: 1; showingMidnight = true }
            else -> fallback()
        }
    }

    // 알리미
    var alimList by remember { mutableStateOf<List<HanaAlim>>(emptyList()) }
    var alimUnread by remember { mutableStateOf(0) }
    var alimLoading by remember { mutableStateOf(false) }
    var alimError by remember { mutableStateOf<String?>(null) }
    var showingAlim by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    suspend fun reload() {
        today = PlanStore.today()
        places = PlanStore.placesForToday(context, today)
        // 학사일정 캐시는 학사 탭 진입 시 채워집니다 — 여기서는 읽기만 합니다.
        val grade = PlanStore.studentGrade(context)
        // 귀가 기간도 캐시된 학사일정과 지금 학년으로 다시 계산합니다(학년을 바꿨을 때 등).
        HomeStaySchedule.refresh(context)
        // 시험 날도 — 학사 달력의 시험 기간과 받아 둔 내 시험으로 그날 일과를 시험 일과로(전날 1타임 자리가 자습 자리).
        runCatching { ExamSchedule.refresh(context) }
        // 기말고사 뒤 단축 수업·방학 일과도 — 학년·잔류 여부·방학 일정으로(귀가 기간의 공휴일을 쓰므로 그 뒤에).
        runCatching { WinterSchedule.refresh(context) }
        // 외출·외박도 — 그동안의 일과 대신 외출 블록이 홈·위젯에.
        OutingSchedule.refresh(context)
        weekday1Supervisor = weekday1SupervisionTeachers(
            HanaAcademicRepository.cachedSchedule(context),
            today,
            grade,
        ).joinToString(" ").takeIf { it.isNotEmpty() }
    }

    /** 지정한 날의 급식을 캐시에서 먼저 보여주고, TTL이 지났으면 조용히 갱신합니다. */
    suspend fun loadMealDay(date: LocalDate, force: Boolean) {
        val key = PlanStore.dayKey(date)
        if (force || MealCache.load(context, date, MealCache.TTL_MS) == null) {
            isLoadingMeals = true
            runCatching { HanaMealSync.refresh(context, date) }
            isLoadingMeals = false
        }
        MealCache.load(context, date)?.let { mealDays = mealDays + (key to it) }
    }

    suspend fun loadSchedule(force: Boolean) {
        scheduleLoading = true
        scheduleError = null
        try {
            scheduleEntries = HanaAcademicRepository.schedule(context, force)
            // 새 학사일정에 귀가·귀교가 생기거나 바뀌었으면 Now Bar·위젯도 바로 맞춥니다.
            if (HomeStaySchedule.install(context, scheduleEntries, PlanStore.cohort(context))) {
                HiHanaEvoWidget().updateAll(context)
                runCatching { LiveActivity.update(context) }
            }
            // 방금 받은 일정으로 1타임 감독을 즉시 갱신합니다 (오늘 탭이 다음에 그릴 때 반영).
            weekday1Supervisor = weekday1SupervisionTeachers(
                scheduleEntries,
                today,
                PlanStore.studentGrade(context),
            ).joinToString(" ").takeIf { it.isNotEmpty() }
        } catch (e: HanaPortalException.MissingCredentials) {
            scheduleError = ACADEMIC_NEEDS_LOGIN
        } catch (e: HanaPortalException.LoginFailed) {
            scheduleError = e.message ?: ACADEMIC_NEEDS_LOGIN
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 화면을 떠났거나(다른 앱에 갔다 오기 등) 같은 작업이 새로 시작돼 취소된 것 — 오류가 아닙니다.
            throw e
        } catch (e: Exception) {
            scheduleError = e.message ?: "학사일정을 불러오지 못했습니다"
        } finally {
            scheduleLoading = false
        }
    }

    /** 게시판별 안 읽은 글 수 — [fetchAll] 이면 아직 안 받았거나 오래된 게시판 목록도 받아 옵니다(조회만). */
    suspend fun refreshBoardCounts(fetchAll: Boolean) {
        val counts = withContext(Dispatchers.IO) {
            if (fetchAll) BoardCategory.entries.forEach { c -> runCatching { HanaAcademicRepository.board(context, c) } }
            BoardCategory.entries.mapNotNull { c ->
                HanaAcademicRepository.cachedBoard(context, c)?.let { list ->
                    BoardReadStore.seedIfNeeded(context, c, list)
                    c to BoardReadStore.unreadCount(context, list)
                }
            }.toMap()
        }
        boardUnreadCounts = counts
    }

    /** '모두 읽음' — 받아 둔 모든 게시판의 글을 읽은 것으로. */
    fun markAllBoardsRead() {
        scope.launch {
            withContext(Dispatchers.IO) {
                BoardCategory.entries.forEach { c -> HanaAcademicRepository.cachedBoard(context, c)?.let { BoardReadStore.markRead(context, it) } }
            }
            refreshBoardCounts(false)
        }
    }

    /** 클래스룸 — 연결돼 있을 때만. 2분 안에 받은 스냅샷이 있으면 [force] 가 아니면 그대로 둡니다. 실패해도 마지막 스냅샷은 남습니다. */
    suspend fun loadClassroom(force: Boolean) {
        if (ClassroomStore.sampleMode.value) return
        // 연결됐거나, 브라우저에서 허용하러 갔다 돌아온 참(pending)이면 받아 봅니다.
        val on = withContext(Dispatchers.IO) { ClassroomBridge.isConnected(context) }
        if (!on && !ClassroomBridge.pending.value) return
        val cached = if (on) withContext(Dispatchers.IO) { ClassroomStore.load(context) } else null
        if (!force && cached != null && System.currentTimeMillis() - cached.fetchedAt < ClassroomStore.TTL_MS) return
        classroomLoading = true
        classroomError = null
        try {
            val snapshot = ClassroomApi.fetch(context)
            // 처음 연결할 땐 그때까지의 글을 모두 읽은 것으로 — 안 그러면 배지가 수십 개로 시작합니다.
            ClassroomReadStore.seedIfNeeded(context, snapshot.posts)
            ClassroomStore.save(context, snapshot)
            // 공지 글에 적힌 일정은 뒤에서 — 받은 목록은 바로 보여 줍니다.
            scope.launch { runCatching { ClassroomApi.extractEvents(context, snapshot.visible(ClassroomCourseStore.load(context))) } }
        } catch (e: ClassroomException) {
            classroomError = e.message
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            classroomError = e.message ?: "클래스룸을 불러오지 못했습니다"
        } finally {
            classroomLoading = false
        }
    }

    fun connectClassroom() {
        classroomError = null
        if (!ClassroomBridge.beginSignIn(context)) classroomError = "브라우저를 열 수 없습니다"
    }

    fun openClassroomPost(post: ClassroomPost, pane: Boolean) {
        ClassroomReadStore.markRead(context, listOf(post))
        if (pane) classroomPane = post else classroomPost = post
    }

    /** 통합 일정에서 게시글·클래스룸 일정을 탭했을 때 — 글은 앱 화면으로, 클래스룸 과제는 클래스룸 글 화면으로. */
    fun openAgenda(item: AgendaItem) {
        when (item.source) {
            AgendaSource.BOARD -> item.url?.let { boardPost = it to item.detail?.substringAfter(" · ", item.detail) }
            AgendaSource.CLASSROOM -> {
                // c: 과제 마감, cr: 공지에서 뽑은 일정.
                val post = classroomSnapshot?.posts?.find { "c:${it.courseId}:${it.id}" == item.id || item.id.startsWith("cr:${it.id}:") }
                if (post != null) openClassroomPost(post, pane = false) else item.url?.let { openExternal(context, it) }
            }
            AgendaSource.ACADEMIC -> Unit
            AgendaSource.MINE -> UserAgendaStore.find(context, item.id)?.let { editingUserEvent = it to it.date }
        }
    }

    suspend fun loadBoard(force: Boolean) {
        boardLoading = true
        boardError = null
        try {
            val category = BoardCategory.entries[boardCategoryIndex]
            boardPosts = HanaAcademicRepository.board(context, category, force)
            // 홈 칸은 다섯 게시판을 합친 것 — 방금 받은 게시판을 받아 둔 나머지와 다시 합칩니다(네트워크 없이).
            homeBoardPosts = withContext(Dispatchers.IO) {
                BoardCategory.merge(BoardCategory.entries.map { c -> if (c == category) boardPosts else HanaAcademicRepository.cachedBoard(context, c).orEmpty() })
            }
            // 앱에서 목록을 본 것과 새 글 알림은 별개입니다 — 여기서 "본 글"로 기록하지 않아, 앱을 먼저 열었더라도
            // 백그라운드 확인 때 알림이 옵니다.
        } catch (e: HanaPortalException.MissingCredentials) {
            boardError = ACADEMIC_NEEDS_LOGIN
        } catch (e: HanaPortalException.LoginFailed) {
            boardError = e.message ?: ACADEMIC_NEEDS_LOGIN
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 화면을 떠났거나(다른 앱에 갔다 오기 등) 같은 작업이 새로 시작돼 취소된 것 — 오류가 아닙니다.
            throw e
        } catch (e: Exception) {
            boardError = e.message ?: "게시글을 불러오지 못했습니다"
        } finally {
            boardLoading = false
        }
    }

    /**
     * 홈 칸·타임라인용 — 다섯 게시판(학생공지·교과공지·가정통신문·우정학사공지·학생게시판)을 한꺼번에 받아 최신순으로 합칩니다.
     * 게시판 탭과 같은 캐시를 쓰므로 대부분 네트워크를 타지 않습니다. 한 게시판이 실패하면 그 게시판은 받아 둔 목록으로, 실패는 조용히 넘깁니다.
     */
    suspend fun loadHomeBoard(force: Boolean) {
        homeBoardLoading = true
        try {
            val lists = kotlinx.coroutines.coroutineScope {
                BoardCategory.entries.map { c ->
                    async(Dispatchers.IO) {
                        val list = try {
                            HanaAcademicRepository.board(context, c, force)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            HanaAcademicRepository.cachedBoard(context, c).orEmpty()
                        }
                        // 처음 받는 게시판의 기존 글이 모두 '새 글'로 세지지 않게 — 게시판 탭 배지와 같은 처리.
                        BoardReadStore.seedIfNeeded(context, c, list)
                        list
                    }
                }.awaitAll()
            }
            if (lists.any { it.isNotEmpty() }) homeBoardPosts = BoardCategory.merge(lists)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
        } finally {
            homeBoardLoading = false
        }
    }

    // 게시판 목록이 바뀌면 각 글의 AI 한 줄 요약을 한 건씩 채웁니다(이미 받은 글은 건너뜀).
    // 게시판 탭에 처음 들어오면 다른 게시판 목록도 한 번 받아 배지 수를 채웁니다(캐시가 살아 있으면 네트워크 없음).
    LaunchedEffect(tab == TabIndex.BOARD) {
        if (tab == TabIndex.BOARD && hasCredentials) {
            refreshBoardCounts(true)
            // 다른 게시판도 위쪽 글의 요약을 미리 — 칸을 바꿨을 때 요약이 한 건씩 늦게 뜨지 않게(이미 받은 글은 건너뜀).
            scope.launch {
                BoardCategory.entries.forEach { c ->
                    HanaAcademicRepository.cachedBoard(context, c)?.let { runCatching { PostSummarizer.prefetch(context, it.take(10)) } }
                }
            }
        }
    }
    LaunchedEffect(boardPosts, BoardReadStore.revision) { refreshBoardCounts(false) }
    // 읽음 표시가 바뀔 때마다(글을 열 때) 다시 시작하지 않도록 요약 채우기는 목록에만 묶습니다.
    LaunchedEffect(boardPosts) {
        if (boardPosts.isNotEmpty()) PostSummarizer.prefetch(context, boardPosts)
    }
    LaunchedEffect(homeBoardPosts) {
        // 합친 목록은 다섯 게시판 치라 길어서 위쪽만 — 나머지는 게시판 탭에서 그 게시판을 열 때 채웁니다.
        if (homeBoardPosts.isNotEmpty()) PostSummarizer.prefetch(context, homeBoardPosts.take(15))
    }
    // 게시글 일정 보관함을 새 형식(대상 학년)으로 바꾼 뒤 한 번 — 받아 둔 게시판마다 위쪽 글의 요약을 새로 받아 일정을 다시
    // 채웁니다(안 그러면 홈에 보인 몇 글만 채워져, 업데이트 직후 오늘 일정이 갑자기 줄었습니다).
    LaunchedEffect(hasCredentials) {
        if (!hasCredentials || !BoardAgendaStore.needsRebuild(context)) return@LaunchedEffect
        BoardCategory.entries.forEach { c ->
            HanaAcademicRepository.cachedBoard(context, c)?.let { runCatching { PostSummarizer.prefetch(context, it.take(20)) } }
        }
        BoardAgendaStore.markRebuilt(context)
    }

    suspend fun loadAlim(force: Boolean) {
        alimLoading = true
        alimError = null
        try {
            val list = HanaAcademicRepository.alim(context, force)
            android.util.Log.i("AlimRead", "server list: ${list.size} items, unread on server ${list.count { !it.read }}")
            // 서버 readYn 이 안 내려와도 사용자가 앱에서 읽은 항목은 읽음으로 반영합니다.
            val readIds = AlimReadStore.read(context)
            // 앱에서는 읽었는데 하이하나에는 아직 안 읽음인 것 — 예전에 반영이 실패했던 것까지 다시 보내 맞춥니다.
            val pending = list.filter { !it.read && it.id in readIds }
            if (pending.isNotEmpty()) scope.launch { HanaAcademicApi.markAlimRead(context, pending.map { it.portalIdx }) }
            // 같은 선생님이 같은 내용을 잇달아 두 번 보내면(10/12 면학장소 안내처럼) 하나만 — 최신 것을 남깁니다.
            alimList = list.map { if (!it.read && it.id in readIds) it.copy(read = true) else it }
                .distinctBy { it.writer.orEmpty() + "\u0000" + it.content.trim() }
            alimUnread = alimList.count { !it.read }
            AlimNotifier.process(context, alimList)
        } catch (e: HanaPortalException.MissingCredentials) {
            alimError = ACADEMIC_NEEDS_LOGIN
        } catch (e: HanaPortalException.LoginFailed) {
            alimError = e.message ?: ACADEMIC_NEEDS_LOGIN
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 화면을 떠났거나(다른 앱에 갔다 오기 등) 같은 작업이 새로 시작돼 취소된 것 — 오류가 아닙니다.
            throw e
        } catch (e: Exception) {
            alimError = e.message ?: "알리미를 불러오지 못했습니다"
        } finally {
            alimLoading = false
        }
    }

    /** 알리미 화면 열기 — 계정이 있으면 최신으로 갱신하고, 없으면 연동 안내를 남깁니다. */
    fun openAlimScreen() {
        showingAlim = true
        if (HanaCredentialStore.hasCredentials(context)) {
            scope.launch { loadAlim(true) }
        } else {
            alimError = ACADEMIC_NEEDS_LOGIN
        }
    }

    /** 하이하나에 읽음 반영이 끝내 안 됐을 때 — 앱 안에서는 읽음으로 두되 알려 줍니다. */
    fun alimSyncFailed(reason: String) {
        android.widget.Toast.makeText(context, "하이하나에는 읽음으로 반영하지 못했습니다 ($reason)", android.widget.Toast.LENGTH_LONG).show()
    }

    /** 알리미 한 건 읽음 — 목록의 '읽음' 버튼·큰 화면 오른쪽 칸. 앱과 하이하나 모두. */
    fun markAlimRead(alim: HanaAlim) {
        AlimReadStore.markRead(context, listOf(alim.id))
        alimList = alimList.map { if (it.id == alim.id) it.copy(read = true) else it }
        alimUnread = alimList.count { !it.read }
        if (!alim.read) scope.launch { HanaAcademicApi.markAlimRead(context, listOf(alim.portalIdx))?.let(::alimSyncFailed) }
    }

    /**
     * 알리미 모두 읽음 — 포털의 '전체 읽음'을 보내고, 그게 안 되면 받아 둔 안 읽은 알리미를 하나씩(선택 읽음) 보냅니다.
     * 끝나면 하이하나의 실제 상태로 목록을 다시 받습니다.
     */
    fun markAllAlimRead() {
        val unread = alimList.filter { !it.read }
        AlimReadStore.markRead(context, alimList.map { it.id })
        alimList = alimList.map { it.copy(read = true) }
        alimUnread = 0
        scope.launch {
            val all = HanaAcademicApi.markAllAlimRead(context)
            val failed = if (all == null) null else HanaAcademicApi.markAlimRead(context, unread.map { it.portalIdx })?.let { "$all · $it" }
            failed?.let(::alimSyncFailed)
            loadAlim(true)
        }
    }

    fun openAlim(alim: HanaAlim) {
        AlimReadStore.markRead(context, listOf(alim.id))
        alimList = alimList.map { if (it.id == alim.id) it.copy(read = true) else it }
        alimUnread = alimList.count { !it.read }
        // 포털에도 읽음으로 — 예전엔 앱 안에서만 읽음이라 하이하나에선 계속 안 읽음이었습니다.
        if (!alim.read) scope.launch { HanaAcademicApi.markAlimRead(context, listOf(alim.portalIdx))?.let(::alimSyncFailed) }
        // 외부 브라우저는 하이하나에 로그인돼 있지 않아 로그인 화면이 떴습니다 — 세션을 쓰는 앱 안 웹뷰로.
        webPage = HanaWebPage(alimUrl(alim.portalIdx), "알리미")
    }

    /** 게시글 열기 — 화면은 즉시 뜨고, 세션 확인·로그인은 웹뷰가 페이지를 읽기 직전에 화면 안에서 합니다. */
    fun openBoardPost(post: HanaBoardPost) {
        BoardReadStore.markRead(context, listOf(post))
        boardPost = post.url to post.title
    }

    suspend fun syncEverywhere() {
        reload()
        HiHanaEvoWidget().updateAll(context)
        runCatching { LiveActivity.update(context) }
    }

    LaunchedEffect(Unit) {
        // 캐시된 시간표가 있으면(네트워크 없이, 즉시) 가장 먼저 설치합니다. 이게 늦게 설치되면
        // 그 사이 Timetable.installedWeek 가 비어 있어 "오늘" 히어로 카드가 실제로는 수업·면학
        // 중이어도 "오늘 일정이 모두 끝났습니다 · 편안한 밤 보내세요"로 잘못 보였습니다
        // (블랭크 상태와 로딩 중 상태를 구분 안 하는 화면 로직 + 이 단계가 늦게 끝나는 문제가 겹친 것).
        runCatching { HanaTimetableSync.ensureInstalled(context) }
        // 실시간 일정(Now Bar)이 켜져 있으면 앱을 열 때마다 현재 상태로 맞춥니다 (알람이 밀렸을 때의 보정).
        runCatching { LiveActivity.update(context) }
        timetableRevision++

        // "오늘" 탭에 바로 보이는 핵심 데이터(면학 위치 등)를 그다음으로, 독립적으로 채웁니다.
        // 예전엔 이 아래 단계들과 한 코루틴에 묶여 있어서, 뒤쪽의 시간표 동기화 중 하나가
        // 예외를 던지면 이 줄이 아예 실행되지 못하고 "오늘" 화면이 빈 채로 멈춰 있었습니다 —
        // 각 단계를 독립적으로 감싸 하나가 실패해도 나머지가 이어지게 합니다.
        runCatching { syncEverywhere() }

        homeWidgetOpacity = PlanStore.homeWidgetOpacity(context).toFloat()
        homeWidgetTheme = PlanStore.homeWidgetTheme(context)
        homeWidgetAccent = PlanStore.homeWidgetAccent(context)
        widgetKindColors = PlanStore.widgetKindColors(context)
        studentCohort = PlanStore.cohort(context)
        allergyCodes = PlanStore.allergyCodes(context)

        // 급식은 공개 엔드포인트라 로그인 없이도 갱신합니다 — 실패해도 앱 실행을 막지 않습니다.
        runCatching { loadMealDay(PlanStore.today(), force = false) }

        // TTL이 지났으면 렌더 DOM 으로 새로 받아옵니다 (실패 시 캐시 유지) — 느릴 수 있는
        // 네트워크 단계라, 이미 캐시로 화면이 채워진 뒤(위에서) 조용히 뒤따라오게 둡니다.
        runCatching { HanaTimetableSync.refresh(context, force = false) }
            .onSuccess { offline = false; PlanStore.markSynced(context); lastSyncAt = System.currentTimeMillis() }
            .onFailure { if (it is java.io.IOException) offline = true }
        timetableRevision++

        // 알리미는 로그인 계정이 있고 권한이 있을 때만 조용히 확인합니다.
        if (HanaCredentialStore.hasCredentials(context)) {
            runCatching { loadAlim(false) }
            // 시험 기간(시험 3주 전~끝날)엔 하루 한 번 개별 공지에서 내 고사장·과목을 받습니다(조회만).
            runCatching { ExamSchedule.refreshIfDue(context) }
        }
    }

    // 앱 실행 시 새 버전을 조용히 확인합니다 — 큰 버전이면(자동 확인은 큰 버전만 돌려줍니다) 실행 시 안내를 한 번 띄웁니다.
    var majorUpdatePrompt by remember { mutableStateOf<UpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        lastSyncAt = runCatching { PlanStore.lastSyncAt(context) }.getOrDefault(0L)
        val cached = runCatching { AppUpdater.cached(context) }.getOrNull()
        if (cached != null) updateState = UpdateState.Available(cached)
        val found = runCatching { AppUpdater.check(context) }.getOrNull() ?: cached
        if (found != null) {
            updateState = UpdateState.Available(found)
            // 개발 빌드는 새 빌드마다 '중대한 업데이트' 창을 띄우지 않고 정보 화면·알림 점으로만 알립니다.
            if (!BuildConfig.DEV && !UpdatePromptStore.dismissedRecently(context, found.versionName)) majorUpdatePrompt = found
        }
    }

    // 공지 팝업(RemoteNotice) — 실행할 때와 앱으로 돌아올 때(15분에 한 번까지) 서버에 걸린 공지를 읽어 처음 보는 것이면 띄웁니다.
    var remoteNotice by remember { mutableStateOf<RemoteNotice?>(null) }
    // (2026-12-02) network=false 는 알림을 누르고 들어왔을 때 — 서버에 다시 묻지 않고 백그라운드가 받아 둔 공지로 바로 판단합니다.
    // 실행 직후의 확인과 겹쳐도 먼저 찾은 쪽 하나만 띄웁니다(같은 공지를 두 번 그리지 않게).
    suspend fun checkRemoteNotice(network: Boolean = true) {
        if (remoteNotice != null) return
        runCatching { RemoteNoticeStore.pending(context, network) }
            .onFailure { Log.w("RemoteNotice", "check failed", it) }
            .getOrNull()?.let { if (remoteNotice == null) remoteNotice = it }
    }
    LaunchedEffect(Unit) { checkRemoteNotice() }


    // (2026-12-02) [onFound] — 새 버전을 찾으면 이어서 할 일(공지의 '업데이트' 버튼은 바로 받기·설치로). 정보 화면의 수동 확인은 null.
    fun checkUpdateNow(onFound: (() -> Unit)? = null) {
        if (!AppUpdater.isConfigured) {
            updateState = UpdateState.Error("이 빌드에는 업데이트 저장소가 설정되어 있지 않습니다.")
            return
        }
        scope.launch {
            updateState = UpdateState.Checking
            updateState = runCatching { AppUpdater.check(context, force = true) }
                .fold(
                    onSuccess = { info -> if (info != null) UpdateState.Available(info) else UpdateState.UpToDate },
                    onFailure = { e -> UpdateState.Error("확인하지 못했습니다: ${e.message ?: "네트워크 오류"}") },
                )
            if (updateState is UpdateState.Available) onFound?.invoke()
        }
    }

    // 정보 화면의 '업데이트'는 설치 안내를 먼저 띄우고 '확인' 뒤에 실제 설치로 갑니다.
    var installGuideFor by remember { mutableStateOf<UpdateInfo?>(null) }

    fun installUpdate() {
        val info = (updateState as? UpdateState.Available)?.info ?: return
        if (!AppUpdater.canInstall(context)) {
            // '알 수 없는 앱 설치' 허용이 먼저 — 설정에서 켜고 돌아오면 다시 '업데이트'를 누르면 됩니다.
            AppUpdater.openInstallPermission(context)
            return
        }
        scope.launch {
            updateState = UpdateState.Downloading(info, -1f)
            runCatching { AppUpdater.download(context, info) { p -> updateState = UpdateState.Downloading(info, p) } }
                .fold(
                    onSuccess = { file ->
                        updateState = UpdateState.Available(info)
                        AppUpdater.install(context, file)
                    },
                    onFailure = { e -> updateState = UpdateState.Error("다운로드하지 못했습니다: ${e.message ?: "네트워크 오류"}") },
                )
        }
    }

    /**
     * (2026-12-02) 공지(action "update")의 '업데이트' 버튼 — 큰 버전 안내(MajorUpdateDialog)의 '업데이트'와 같은 길: 정보 화면을 열고
     * 바로 받기·설치. 다만 공지는 캐시로 버튼을 띄웠을 수 있어, 먼저 이 빌드의 채널(빌드마다 업데이트를 받는 곳)로 강제 확인한 뒤
     * 새 버전이 있을 때만 받습니다. 없으면 정보 화면에 '최신 버전이 설치되어 있습니다', 실패하면 그 이유가 남습니다.
     * 이미 받는 중이면 다시 확인하지 않고 정보 화면만 엽니다(진행 창이 그대로 보이게).
     */
    fun updateFromNotice() {
        showingAppInfo = true
        if (updateState is UpdateState.Downloading) return
        checkUpdateNow { installUpdate() }
    }

    // API 33+ 알림 권한 — 앱 첫 진입 시 한 번 요청합니다. 투어가 뜨면 투어의 권한 장이 묻으므로 건너뜁니다
    // (안 그러면 새로 설치한 뒤 투어 첫 장 위에 시스템 권한 창이 먼저 떴습니다).
    LaunchedEffect(Unit) {
        if (tourKind == null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // 알림 탭으로 들어온 요청을 소비해 알리미 화면을 엽니다.
    LaunchedEffect(openAlimRequest.value) {
        if (openAlimRequest.value) {
            openAlimRequest.value = false
            showingAlim = true
            if (HanaCredentialStore.hasCredentials(context)) runCatching { loadAlim(true) }
        }
    }

    // 클래스룸 연결이 바뀌면 — 연결되면 바로 받고(브라우저에서 돌아온 직후), 끊기면 화면을 비웁니다.
    LaunchedEffect(classroomConnected) {
        // 방금 연결됐으면 스냅샷이 없어 바로 받고, 앱 시작 때(이미 받아 둔 게 있으면)는 10분 TTL 을 따릅니다.
        if (classroomConnected) runCatching { loadClassroom(false) }
        else { classroomPane = null; classroomPost = null; classroomCourseFilter = null }
    }

    // 클래스룸 연결 웹 앱(브라우저)에서 돌아오면 — 아직 첫 내용을 못 받았으면 바로 확인합니다.
    val classroomLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(classroomLifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && ClassroomBridge.pending.value) {
                scope.launch { runCatching { loadClassroom(true) } }
            }
        }
        classroomLifecycle.lifecycle.addObserver(observer)
        onDispose { classroomLifecycle.lifecycle.removeObserver(observer) }
    }

    // 위젯·알림으로 들어온 요청을 소비해 해당 탭을 엽니다.
    LaunchedEffect(openTabRequest.value) {
        when (openTabRequest.value) {
            MainActivity.TAB_MEAL -> tab = TabIndex.MEAL
            // 예전 "학사" 요청(설치돼 있던 알림 등)은 게시판으로.
            MainActivity.TAB_ACADEMIC, MainActivity.TAB_BOARD -> tab = TabIndex.BOARD
            MainActivity.TAB_TODAY -> tab = TabIndex.HOME
            MainActivity.TAB_OUTING_HISTORY -> quickHistory = ApplyService.OUTING
            // (2026-12-02) 공지 알림을 누르고 들어옴 — 지금 화면 그대로 두고 팝업만(아직 닫지 않은 공지라 그대로 뜹니다).
            MainActivity.TAB_NOTICE -> scope.launch { checkRemoteNotice(network = false) }
            // 투어의 클래스룸 연결 장에서 브라우저를 다녀온 것이면 투어를 이어 가도록 화면을 열지 않습니다.
            MainActivity.TAB_CLASSROOM -> {
                if (tourKind == null) tab = TabIndex.CLASSROOM
                // 브라우저에서 허용하고 돌아온 참 — 스크립트가 방금 올린 것을 2분 캐시를 건너뛰고 바로 받습니다(다시 허용한 과제 등).
                if (classroomConnected) scope.launch { runCatching { loadClassroom(true) } }
            }
        }
        openTabRequest.value = null
    }

    // 게시판 알림 탭 — 해당 게시판 목록으로 가고, 한 건이면 그 글을 바로 엽니다.
    LaunchedEffect(openBoardRequest.value, openPostRequest.value) {
        openBoardRequest.value?.let { ordinal ->
            boardCategoryIndex = ordinal.coerceIn(0, BoardCategory.entries.lastIndex)
            boardPosts = emptyList()
            tab = TabIndex.BOARD
            openBoardRequest.value = null
            runCatching { loadBoard(false) }
        }
        openPostRequest.value?.let { url ->
            openPostRequest.value = null
            boardPost = url to null
        }
    }

    // 급식 탭에 들어오거나 주간 보기를 켜면 최신 식단으로 갱신
    LaunchedEffect(tab, mealWeekMode, selectedMealDay) {
        if (tab != TabIndex.MEAL) return@LaunchedEffect
        if (mealWeekMode) {
            val base = PlanStore.today()
            for (offset in 0 until 7) {
                val date = base.plusDays(offset.toLong())
                if (MealCache.load(context, date, MealCache.TTL_MS) == null) {
                    runCatching { HanaMealSync.refresh(context, date) }
                }
                MealCache.load(context, date)?.let { mealDays = mealDays + (PlanStore.dayKey(date) to it) }
            }
        } else {
            loadMealDay(PlanStore.today(), force = false)
        }
        // 지금 보는 날의 칼로리·영양·원산지 (메뉴와 별개 — 실패해도 메뉴는 그대로).
        val shownDate = if (mealWeekMode) {
            runCatching { LocalDate.parse(selectedMealDay) }.getOrDefault(PlanStore.today())
        } else PlanStore.today()
        val info = NeisMeal.load(context, shownDate)
        if (info.isNotEmpty()) neisDays = neisDays + (PlanStore.dayKey(shownDate) to info)
    }

    // 데일리 브리핑 — 둔 것을 먼저 보이고, 재료(학사일정·게시글 일정·클래스룸 과제·시간표)가 바뀌면 잠시 기다렸다 다시 만듭니다.
    // 재료가 그대로면 MorningBrief 가 둔 것을 돌려주므로 여러 번 불려도 요약 서버에 가지 않습니다.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { MorningBrief.load(context) } }
    LaunchedEffect(today, scheduleEntries, agendaExtras, timetableRevision) {
        delay(1_500)
        MorningBrief.ensure(context)
    }

    // 게시판·학사일정 탭에 들어올 때 데이터 로드 (신청내역은 섹션 컴포저블이 자체적으로 조회합니다).
    LaunchedEffect(tab, scheduleSubTab) {
        when {
            tab == TabIndex.BOARD -> loadBoard(false)
            tab == TabIndex.CLASSROOM -> runCatching { loadClassroom(false) }
            tab == TabIndex.SCHEDULE && scheduleSubTab == 1 -> if (scheduleEntries.isEmpty()) loadSchedule(false)
        }
    }

    // 오늘 탭 카드(학사일정·게시판)는 학사 탭과 같은 캐시를 씁니다.
    // 비어 있을 때만 조용히 채우고, TTL 캐시라 대부분 네트워크를 타지 않습니다. 캐시가 "빈 목록"이면
    // (세션이 없을 때 받은 응답일 수 있음) 이번 실행에 한 번은 강제로 새로 받아 옵니다.
    var boardForcedOnce by remember { mutableStateOf(false) }
    LaunchedEffect(tab) {
        if (tab != TabIndex.APPLY) editingApplyOrder = false
        if (tab != TabIndex.HOME) editingHomeOrder = false
    }
    LaunchedEffect(tab) {
        if (tab != TabIndex.HOME) return@LaunchedEffect
        if (!HanaCredentialStore.hasCredentials(context)) return@LaunchedEffect
        if (scheduleEntries.isEmpty()) runCatching { loadSchedule(false) }
        if (homeBoardPosts.isEmpty()) runCatching { loadHomeBoard(false) }
        runCatching { loadClassroom(false) }
        if (homeBoardPosts.isEmpty() && !boardForcedOnce) {
            boardForcedOnce = true
            runCatching { loadHomeBoard(true) }
        }
    }

    /** 낡은 것만 조용히 다시 받기 — 앱 복귀·타임라인 열기·켜 둔 동안 10분마다. 전체 새로고침 중이면 건너뜁니다. */
    suspend fun refreshStale() {
        if (isRefreshingAll || !HanaCredentialStore.hasCredentials(context)) return
        runCatching { loadHomeBoard(false) }
        runCatching { loadSchedule(false) }
        runCatching { loadClassroom(false) }
        // 앱으로 돌아올 때도 — 오늘 이미 확인했으면 네트워크 없이 끝납니다.
        runCatching { ExamSchedule.refreshIfDue(context) }
    }

    suspend fun syncFromHana() {
        if (!HanaCredentialStore.hasCredentials(context)) {
            showingAccountSheet = true
            return
        }
        isSyncing = true
        try {
            // 자정을 넘겨 앱이 떠 있을 수 있으니, 항상 "지금" 날짜로 새로 받아옵니다 (캐시 아님).
            val date = PlanStore.today()
            today = date
            val sync = HanaPortalClient.get().fetchDailySync(context, date)
            HanaSyncApplier.apply(context, sync, date)
            // 시간표도 함께, 항상 새로(캐시 아님) 받아옵니다 — 실패해도 예외를 던지지 않습니다.
            HanaTimetableSync.refresh(context, date, force = true)
            timetableRevision++
            syncEverywhere()
            offline = false
            PlanStore.markSynced(context)
            lastSyncAt = System.currentTimeMillis()
        } catch (e: java.io.IOException) {
            // 네트워크가 없거나 서버에 못 닿는 경우 — 오류 창 대신 오프라인 표시로 두고 캐시된 내용을 그대로 씁니다.
            offline = true
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 화면을 떠났거나(다른 앱에 갔다 오기 등) 같은 작업이 새로 시작돼 취소된 것 — 오류가 아닙니다.
            throw e
        } catch (e: Exception) {
            syncError = e.message ?: "알 수 없는 오류가 발생했습니다"
        } finally {
            isSyncing = false
        }
    }

    /**
     * 심야면학 현황 — 학사시스템 동기화와 따로 돕니다 (한쪽이 실패해도 다른 쪽은 그대로). 로그인해 둔 경우에만.
     * 바뀌면 MidnightSchedule 이 revision 을 올리고 Now Bar·위젯을 다시 그립니다.
     */
    suspend fun syncMidnight() {
        if (!MidnightSessionStore.isLoggedIn(context)) return
        try {
            MidnightSchedule.refresh(context)
            android.util.Log.d("Midnight", "refresh ok")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.d("Midnight", "refresh failed: ${e.message}")
        }
    }

    /** 오른쪽 위 새로고침 아이콘과 아래로 당겨 새로고침이 같이 쓰는 전체 갱신 — 현재 탭의 학사 목록까지 새로 받습니다. */
    suspend fun refreshAll() {
        isRefreshingAll = true
        try {
            loadMealDay(today, force = true)
            // 계정이 없으면 학사시스템·알리미는 건너뜁니다 — 예전엔 아래로 당길 때마다 연동 창이 튀어나왔습니다
            // (연동은 헤더의 새로고침 버튼이나 홈 '지금' 카드에서 엽니다).
            val linked = HanaCredentialStore.hasCredentials(context)
            // 학사시스템과 심야면학은 서로 독립 — 학사시스템에서 오류가 나도 심야면학은 이어서 확인합니다.
            if (linked) {
                try {
                    syncFromHana()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
            syncMidnight()
            if (linked) loadAlim(true)
            when {
                tab == TabIndex.BOARD -> loadBoard(true)
                tab == TabIndex.CLASSROOM -> runCatching { loadClassroom(true) }
                tab == TabIndex.HOME -> {
                    loadHomeBoard(true)
                    runCatching { loadClassroom(true) }
                    // 홈을 당겨 새로 고치면 시험 기간엔 개별 공지도 다시(오늘 이미 받았어도).
                    if (linked) ExamSchedule.refreshManually(context)
                }
                tab == TabIndex.SCHEDULE && scheduleSubTab == 1 -> { loadSchedule(true); runCatching { loadClassroom(true) } }
            }
        } finally {
            isRefreshingAll = false
        }
    }

    // 계정 연동 창·투어를 닫으면 계정 상태를 다시 읽고, 방금 연동됐으면 바로 한 번 동기화합니다.
    LaunchedEffect(showingAccountSheet, tourKind) {
        if (showingAccountSheet || tourKind != null) return@LaunchedEffect
        // 투어 로그인 화면에서 학년을 골랐을 수 있습니다.
        studentCohort = PlanStore.cohort(context)
        val now = HanaCredentialStore.hasCredentials(context)
        val idNow = HanaCredentialStore.memId(context)?.takeIf { now }
        // 다른 학생 아이디로 바꿔 저장했으면 새로 연동한 것과 같이 다룹니다 (2026-12-02 점검).
        val switched = now && hasCredentials && accountId != null && idNow != accountId
        val linkedNow = now && (!hasCredentials || switched)
        // 연결 해제했거나 계정을 바꿨으면 — 저장소는 HanaAccountReset 이 이미 비웠고, 화면이 들고 있던 이전 학생의
        // 학사일정·게시판·알리미·면학 위치도 비웁니다. 예전엔 해제 뒤에도 다음 동기화 전까지 그대로 보였습니다 (2026-12-02 점검).
        if ((!now && hasCredentials) || switched) {
            scheduleEntries = emptyList()
            scheduleError = null
            boardPosts = emptyList()
            homeBoardPosts = emptyList()
            boardUnreadCounts = emptyMap()
            alimList = emptyList()
            alimUnread = 0
            weekday1Supervisor = null
            lastSyncAt = 0L
            timetableRevision++
            runCatching { syncEverywhere() }
        }
        hasCredentials = now
        accountId = idNow
        if (linkedNow) {
            runCatching { syncFromHana() }
            runCatching { loadSchedule(true) }
            runCatching { loadBoard(true) }
            runCatching { loadHomeBoard(true) }
            runCatching { loadAlim(true) }
        }
    }

    // 외부 브라우저/포털에서 신청 후 앱으로 돌아오면 새로 받아 오늘·주·위젯을 갱신합니다.
    LaunchedEffect(resumeSyncRequest.value) {
        if (resumeSyncRequest.value == 0) return@LaunchedEffect
        if (HanaCredentialStore.hasCredentials(context)) {
            loadMealDay(PlanStore.today(), force = true)
            runCatching { syncFromHana() }
        }
        // 학사시스템 계정 유무·동기화 결과와 상관없이 따로.
        syncMidnight()
    }

    val slots = PlanSlot.slots(today)
    // 대시보드의 "남은 시간"이 흐르도록 20초마다 현재 시각을 갱신합니다.
    // 개발자 탭 시험 데모의 시각을 고르면 홈('지금'·시험 카드)과 타임라인이 그 시각으로([ExamDemo.now], dev 빌드만 켤 수 있음).
    var now by remember { mutableStateOf(ExamDemo.now(LocalDateTime.now(PlanStore.seoulZone))) }
    LaunchedEffect(ExamDemo.scenario, ExamDemo.clock) {
        while (true) {
            now = ExamDemo.now(LocalDateTime.now(PlanStore.seoulZone))
            delay(20_000)
        }
    }
    // 앱을 다시 펼치면 — 20초 틱을 기다리지 않고 바로 지금 시각으로(홈 '지금'·급식 칸·남은 시간이 한동안 옛것으로 남던 것).
    // 날이 바뀌었으면 하루치(자리·급식)를 다시 읽고, 클래스룸은 2분 지난 사본이면 새로 받습니다.
    val resumeLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(resumeLifecycle) {
        var first = true
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event != androidx.lifecycle.Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            // (2026-12-02) 사용 중지 버전 띠를 다시 판단 — 마지막 확인이 7일을 넘겼으면 여기서 풀립니다. 서버에 새로 묻는 것은 아래
            // checkRemoteNotice(공지와 같은 15분 제한)가 맡습니다.
            VersionPolicy.refreshState()
            if (first) { first = false; return@LifecycleEventObserver }
            now = ExamDemo.now(LocalDateTime.now(PlanStore.seoulZone))
            scope.launch {
                if (PlanStore.today() != today) {
                    reload()
                    runCatching { loadMealDay(today, force = false) }
                    runCatching { loadMealDay(today.plusDays(1), force = false) }
                }
                runCatching { loadClassroom(false) }
                // 홈·타임라인의 게시판 글과 학사일정도 — 캐시 수명(게시판 10분·학사일정 하루)이 지났을 때만 서버에 묻습니다.
                refreshStale()
                checkRemoteNotice()
            }
        }
        resumeLifecycle.lifecycle.addObserver(observer)
        onDispose { resumeLifecycle.lifecycle.removeObserver(observer) }
    }
    // 켜 둔 채로 있어도 10분마다(게시판 캐시 수명과 같게) 낡은 게시판 글·학사일정을 조용히 다시 받습니다 — 타임라인·홈이 당기지 않아도 새것으로.
    // 처음 그릴 때는 건너뜁니다 — 시작할 때 홈이 이미 받고 있어 같은 요청이 겹치면(재로그인 경합) 안 되니까.
    val staleSlot = now.hour * 6 + now.minute / 10
    val firstStaleSlot = remember { staleSlot }
    LaunchedEffect(staleSlot) { if (staleSlot != firstStaleSlot) refreshStale() }
    // 타임라인으로 넘어올 때마다 한 번 — 캐시가 살아 있으면 네트워크 없이 끝납니다.
    LaunchedEffect(axisTimeline) { if (axisTimeline) refreshStale() }
    // 앱이 떠 있는 동안에도 3분마다 클래스룸 사본을 확인합니다(2분 TTL 이라 대부분 한 번 받고 끝).
    LaunchedEffect(now.minute / 3, classroomConnected) {
        if (classroomConnected) runCatching { loadClassroom(false) }
    }

    // 시간표가 아직 한 번도 설치되지 않은 "로딩 중" 상태와, 설치된 뒤 정말 일정이 없는(블랭크)
    // 상태를 구분하기 위한 값 — 이게 없으면 로딩 중에도 "오늘 일정이 모두 끝났습니다"라는
    // 잘못된 문구가 떠서, 앱이 멈춘 것처럼(화면이 빈 것처럼) 보이는 원인이 됐습니다.
    val hasTimetable = remember(timetableRevision) { Timetable.fetchedWeek() != null }
    val todayBlocks = remember(today, places, timetableRevision, MidnightSchedule.revision, HomeStaySchedule.revision, OutingSchedule.revision, ExamSchedule.revision, WinterSchedule.revision) {
        Timetable.blocks(today) { places[it] }
    }
    // 귀가 기간 안내 — 귀가일 17:50(휴일 13:30) 뒤, 그 사이 날, 귀교일 밤 9시 전에만 (revision 을 읽어 설치가 바뀌면 다시 계산).
    val homeStayNotice = remember(today, now, HomeStaySchedule.revision) { homeStayNotice(today, now) }
    // 귀가 기간이면 서울 날씨를 받아 두고(30분 캐시), 안내 아래 줄(날씨·귀교 후 첫 일정·시험)을 계산합니다.
    var weatherRevision by remember { mutableIntStateOf(0) }
    // '지금 서울' 칸이 낡지 않게 30분마다 다시 확인합니다(서버·기기 모두 30분 캐시라 대부분 네트워크 없이 끝남).
    LaunchedEffect(homeStayNotice != null, today, now.hour, now.minute / 30) {
        if (homeStayNotice != null && SeoulWeather.get(context, SeoulWeather.Place.SEOUL) != null) weatherRevision++
    }
    val homeStayExtras by produceState<HomeStayExtras?>(
        null, homeStayNotice, now.hour, weatherRevision, HomeStaySchedule.revision, scheduleEntries,
    ) { value = homeStayExtras(context, today, now) }
    // 지금 블록·다음 일정·남은 시간은 블록 목록이나 시각(20초 틱)이 바뀔 때만 계산합니다 — 재구성마다 다시 훑으면
    // 중급 기기에서 이 화면 한 번 구성에 7ms 가까이 들었습니다.
    val derived = remember(todayBlocks, now) {
        val currentBlock = todayBlocks.firstOrNull { !it.start.isAfter(now) && now.isBefore(it.end) } ?: todayBlocks.lastOrNull()
        // 쉬는 시간은 다음 일정이 아니므로 수업·면학만 셉니다 (위젯과 같은 규칙).
        val nextBlock = Timetable.nextEvent(todayBlocks, currentBlock, now)
        val upcomingGroups = coalesceUpcoming(todayBlocks.filter { it.start.isAfter(now) && !it.isBlank })
        val remainingMinutes = currentBlock
            ?.takeUnless { it.isBlank }
            ?.let { Duration.between(now, it.end).toMinutes().coerceAtLeast(0) }
        // '지금' 카드 아래 진행바 — 현재 블록 안에서 얼마나 지났는지 (20초 틱마다 갱신).
        val blockProgress = currentBlock?.takeUnless { it.isBlank }?.let { block ->
            val total = Duration.between(block.start, block.end).toMillis()
            if (total <= 0) null else (Duration.between(block.start, now).toMillis().toFloat() / total).coerceIn(0f, 1f)
        }
        NowDerived(currentBlock, nextBlock, upcomingGroups, remainingMinutes, blockProgress)
    }
    val currentBlock = derived.currentBlock
    val nextBlock = derived.nextBlock
    // 20초 틱마다 목록이 새로 만들어져도 내용이 같으면 예전 것을 — '오늘 남은 일정' 카드가 그대로 건너뛰게.
    val upcomingGroups = sameIfEqual(derived.upcomingGroups)
    val remainingMinutes = derived.remainingMinutes
    val blockProgress = derived.blockProgress

    // 좁은 폰(화면 크기를 키운 갤럭시, 폴드 커버 화면 ~320dp)에선 버튼 다섯 개 섬 옆에 '신청·내역'이 들어가지 않습니다 —
    // 그땐 큰 제목을 버튼 줄 아래 자기 줄로 내립니다. 가장 긴 탭 제목 기준이라 탭을 넘겨도 헤더 높이가 같습니다.
    val longestTabTitle = remember { TabIndex.titles.maxBy { it.length } }
    val headerStacked = run {
        val width = LocalConfiguration.current.screenWidthDp.dp
        val pillWidth = IslandPadding * 2 + IslandButton * 2
        !oneUiHeaderTitleFits(longestTabTitle, width - 6.dp - pillWidth - 32.dp)
    }
    // 폰은 날짜를 제목 옆에 두므로(OneUiCollapsingHeader subtitleInline) 제목 아래 날짜 줄만큼 낮습니다.
    val headerExtra = if (headerStacked) OneUiHeaderStackedExtra else OneUiHeaderInlineExtra
    // 그 좁은 화면에선 버튼 섬도 조금 촘촘히 — 접혔을 때 옆 제목 섬에 '신청·내역'이 들어갈 자리를 남깁니다.
    val islandButton = if (headerStacked) IslandButtonCompact else IslandButton
    // 스크롤 시 가운데 큰 제목이 접히는 One UI 확장 헤더 동작 — 탭을 바꾸면 펼친 상태에서 시작합니다.
    val headerState = rememberOneUiHeaderState(headerExtra)
    // 큰 화면(태블릿, 840dp~) — 왼쪽 패널 + 접히지 않는 헤더, 하단 바·버튼 섬 없음.
    // 가로처럼 아주 넓은 창(1200dp~)은 패널을 펼쳐 콘텐츠 옆에 두고 ≡ 로 바꾼 상태를 기억합니다. 세로 태블릿처럼 그보다 좁으면
    // 늘 아이콘 레일이고, ≡ 로 펼친 패널은 콘텐츠를 밀지 않고 위에 겹쳐 떴다가 항목을 고르거나 바깥을 누르면 접힙니다
    // (펼친 채 밀면 콘텐츠가 700dp 남짓으로 좁아졌습니다 — 삼성 기본 앱의 세로 화면과 같은 동작).
    val large = isExpandedWindow()
    // 큰 화면의 타임라인 — 왼쪽 패널 '타임라인'으로 콘텐츠 자리를 덮어 엽니다(폰은 하단 바의 칸).
    var largeTimeline by rememberSaveable { mutableStateOf(false) }
    // 가로로 눕힌 폰처럼 넓지만 낮은 창 — 왼쪽 패널에 알리미·설정까지 다 들어가지 않으므로 둘은 헤더 버튼 줄로 옮깁니다.
    val shortLarge = large && LocalConfiguration.current.screenHeightDp < 600
    val windowWidth = LocalConfiguration.current.screenWidthDp.dp
    val overlayPanel = large && windowWidth < 1200.dp
    var panelOpen by remember(overlayPanel) { mutableStateOf(!overlayPanel && SidePanel.isOpen(context, default = true)) }
    val panelSpace = if (!large) 0.dp else sidePanelSpace(panelOpen && !overlayPanel)
    // 큰 화면에서 콘텐츠가 쓰는 폭 — 패널 오른쪽부터 화면 끝까지.
    val contentArea = windowWidth - panelSpace
    // 큰 화면 게시판의 오른쪽 칸에 열린 글 (주소 → 제목). 폰은 전체 화면 글(boardPost)을 그대로 씁니다.
    var boardPane by remember { mutableStateOf<Pair<String, String?>?>(null) }
    // 목록 칸 폭 — Gmail(480dp)과 삼성 메시지(583dp) 사이, 콘텐츠 영역의 38%.
    val boardListWidth = (contentArea * 0.38f).coerceIn(420.dp, 560.dp)
    // 목록 | 본문 두 칸은 오른쪽 칸이 420dp 이상 남을 때만 — 그보다 좁으면 폰처럼 목록 하나에 글은 전체 화면.
    val twoPane = large && contentArea >= 900.dp
    // 큰 화면 신청·내역의 오른쪽 칸 — 처음엔 블록 순서상 첫 번째로 내역이 있는 서비스(교과교실은 카드 안에 내역이 있어 제외).
    var applyPane by remember {
        mutableStateOf(
            ApplyOrderStore.get(context).firstNotNullOfOrNull { key ->
                ApplyService.entries.firstOrNull { it.name == key && it != ApplyService.CLASSROOM }
            } ?: ApplyService.STUDY_ROOM,
        )
    }
    // 태블릿에서는 헤더 제목·오른쪽 아이콘도 가운데 놓인 콘텐츠의 가장자리에 맞춥니다 (폰은 0).
    val headerInset by animateDpAsState(
        if (large) 0.dp else (if (tab == TabIndex.HOME || (tab == TabIndex.SCHEDULE && scheduleSubTab == 0)) centeredSidePadding(Adaptive.GridWidth) else centeredSidePadding(Adaptive.ReadingWidth)) - OneUi.PagePadding,
        label = "headerInset",
    )
    // 탭을 바꾸면 그 탭은 항상 맨 위에서 다시 시작합니다 — 헤더를 펼치고, 페이지 내용의 스크롤도 초기화합니다
    // (탭마다 접힘을 기억하는 방식은 스와이프 중 옆 페이지가 먼저 그려지며 꼬여 제목과 목록이 겹쳐 보였습니다).
    // 페이지 스크롤 초기화는 방문 횟수를 key 로 써서 그 페이지의 저장 상태(LazyListState 등)를 새로 만드는 식입니다.
    val pageVisits = remember { mutableStateMapOf<Int, Int>() }
    LaunchedEffect(tab) {
        headerState.expand()
        pageVisits[tab] = (pageVisits[tab] ?: 0) + 1
    }

    val selectedMealDate = remember(selectedMealDay) {
        runCatching { LocalDate.parse(selectedMealDay) }.getOrDefault(PlanStore.today())
    }
    val mealWeekDates = remember(today) { (0 until 7).map { today.plusDays(it.toLong()) } }
    val availableMealDays = mealDays.keys

    // 하단 바는 콘텐츠 위에 떠 있는 알약이라 Scaffold 의 bottomBar 슬롯에 넣지 않고 오버레이로 얹습니다.
    // 대신 각 탭의 스크롤 끝에 바 높이만큼 여백을 줘서 마지막 카드가 바 위까지 올라올 수 있게 합니다.
    // 메인 화면 콘텐츠를 Haze 소스로 캡처해 하단 바·플로팅 아이콘 알약·다이얼로그가 뒤를 흐려 비춥니다.
    val hazeState = remember { HazeState() }
    // 카드 재질이 비출 배경만의 소스 (LocalMaterialHazeState) — 배경 한 겹을 따로 깔아 등록합니다.
    val materialHazeState = remember { HazeState() }

    // 탭 사이 스와이프 — 페이저가 자리를 잡으면 tab 을 따라가고, 하단 바 탭은 페이저를 그 페이지로 넘깁니다.
    val pagerState = rememberPagerState(initialPage = tab) { tabTitles.size }
    // 폰(세 칸 바)에서는 페이저가 늘 홈에 머물고, 다른 화면은 시트로 뜹니다 — tab 은 시트를 가리킵니다.
    LaunchedEffect(tab, axisMode) {
        val pageTab = if (axisMode) TabIndex.HOME else tab
        // 큰 화면은 패널로만 탭을 바꾸므로 미끄러지지 않고 바로 — 미끄러지면 사이 탭들까지 그려 프레임이 떨어졌습니다.
        if (pagerState.currentPage != pageTab && !pagerState.isScrollInProgress) pagerState.scrollToPage(pageTab)
    }

    // 아래로 당겨 새로고침 상태 — 인디케이터는 따로 그리지 않고, 오른쪽 위 새로고침 아이콘이 당긴 만큼
    // 가운데로 내려와 도는 애니메이션으로 대신합니다 (아이콘이 둘로 보이지 않게).
    val pullState = rememberPullToRefreshState()
    // 타임라인은 홈 위를 덮는 따로 된 화면이라 당김도 따로 받습니다 — 아이콘은 둘 중 당긴 쪽을 따라갑니다.
    val axisPullState = rememberPullToRefreshState()
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var refreshIconOrigin by remember { mutableStateOf(Offset.Zero) }
    // 오른쪽 버튼 섬의 실제 폭 — 접힌 제목 섬이 여기까지만 늘어나게 헤더에 넘깁니다 (탭마다 버튼 수가 달라 폭이 다릅니다).
    // 섬의 왼쪽 끝(루트 기준) — 접힌 제목 섬이 거기까지만 늘어나게 헤더에 넘깁니다 (탭마다 버튼 수가 달라 폭이 다릅니다).
    var pillLeftPx by remember { mutableFloatStateOf(Float.NaN) }
    val refreshTravel by animateFloatAsState(
        targetValue = if (isRefreshingAll) 1f else maxOf(pullState.distanceFraction, axisPullState.distanceFraction).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "refreshTravel",
    )
    // 당기는 동안 매 프레임 바뀌는 refreshTravel 을 화면 범위에서 직접 읽으면 화면 전체가 프레임마다 다시 구성됩니다 — 켜짐/꺼짐만.
    val refreshIconHidden by remember { derivedStateOf { isRefreshingAll || refreshTravel > 0.01f } }

    // 다이얼로그가 헤더·하단 바까지 포함한 화면 전체를 흐려 비추도록 루트를 따로 캡처합니다.
    val dialogHazeState = remember { HazeState() }
    // 하단 바·헤더 섬의 반사광 — 기울기 센서를 여기서 한 번만 켭니다.
    val liquidLight = rememberLiquidLight(enabled = remember { LiquidLens.create() != null })
    // 탭마다 다른 버튼 둘 — 폰은 오른쪽 위 버튼 섬, 큰 화면은 헤더 오른쪽에 같은 버튼을 둡니다.
    val tabActions: @Composable (Dp, Int) -> Unit = { buttonSize, target ->
        @Composable
        fun TabButton(desc: String, onClick: () -> Unit, dim: Boolean = false, icon: @Composable () -> Unit) {
            OneUiActionButton(onClick = onClick, modifier = Modifier.alpha(if (dim) 0.4f else 1f), size = buttonSize) { icon() }
        }
        val toast = { text: String -> android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show() }
        // 학사일정 목록 — 내 일정 추가.
        if (target == TabIndex.SCHEDULE && scheduleSubTab == 1) TabButton("일정 추가", { editingUserEvent = null to today }) {
            Icon(Icons.Filled.Add, contentDescription = "일정 추가")
        }
        when (target) {
            // 신청·내역은 '오늘 면학 · 신청 · 내역' 자리가 정해진 화면이라 순서 편집을 두지 않습니다(홈도 마찬가지).
            TabIndex.MEAL -> TabButton("일간·주간", { toggleMealWeek() }) {
                Icon(
                    AppIcons.Calendar,
                    contentDescription = if (mealWeekMode) "일간 보기로" else "주간 보기로",
                    tint = if (mealWeekMode) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
            // 하이하나 통합검색 — 모든 게시판·모든 기간 (예전엔 불러온 10건 안에서만 찾았습니다).
            TabIndex.BOARD -> TabButton("검색", { showingPortalSearch = true }) {
                Icon(AppIcons.Search, contentDescription = "하이하나 검색")
            }
            TabIndex.CLASSROOM -> if (classroomConnected) TabButton("수업 편집", { editingClassroomCourses = true }) {
                Icon(AppIcons.Edit, contentDescription = "보일 수업 고르기")
            }
            // 세 칸 하단 바에선 시간표와 학사일정이 ⊞ 모든 기능의 따로 된 칸이라 전환 단추가 없습니다.
            TabIndex.SCHEDULE -> if (!axisMode) TabButton("전환", { scheduleSubTab = if (scheduleSubTab == 0) 1 else 0 }) {
                if (scheduleSubTab == 0) Icon(AppIcons.List, contentDescription = "학사일정 보기")
                else Icon(AppIcons.Calendar, contentDescription = "시간표 보기")
            }
            else -> Unit
        }
        when (target) {
            TabIndex.MEAL -> TabButton("알레르기", { settingsStartPage = SettingsPage.MEAL; showingSettings = true }) {
                Icon(AppIcons.Warning, contentDescription = "알레르기 설정")
            }
            TabIndex.BOARD -> TabButton("새 글 알림", { settingsStartPage = SettingsPage.NOTIFY; showingSettings = true }) {
                Icon(AppIcons.bell(), contentDescription = "새 글 알림 설정")
            }
            TabIndex.CLASSROOM -> if (classroomConnected) {
                // 수동 새로고침 — 중계 서버의 가장 새 사본을 바로 받고, 스크립트가 언제 올린 것인지 알려 줍니다.
                TabButton("새로고침", {
                    if (!classroomLoading) scope.launch {
                        runCatching { loadClassroom(true) }
                        // '동기화' 시각은 학교 계정 스크립트가 마지막으로 바뀐 내용을 올린 때입니다 — 앱이 받은 때가 아니라.
                        val label = ClassroomStore.snapshot.value?.syncedLabel()?.removeSuffix(" 동기화")
                        toast(classroomError ?: label?.let { "새로 받음 · 학교 계정이 $it 올린 내용" } ?: "클래스룸을 새로 받았습니다")
                    }
                }, dim = classroomLoading) {
                    Icon(AppIcons.Refresh, contentDescription = "클래스룸 새로고침")
                }
                TabButton("검색", { showingClassroomSearch = true }) {
                    Icon(AppIcons.Search, contentDescription = "클래스룸 검색")
                }
            }
            // 시간표 화면 — 기말고사 뒤부터 방학 끝까지 '방학 시간표'(잔류·방학 일정) 단추.
            TabIndex.SCHEDULE -> if (scheduleSubTab == 0 && !today.isAfter(WinterPlan.vacationEnd)) TabButton("방학 시간표", { showingVacation = true }) {
                Icon(AppIcons.Edit, contentDescription = "방학 시간표")
            } else if (!axisMode || scheduleSubTab == 1) TabButton("캘린더로", {
                scope.launch {
                    if (scheduleEntries.isEmpty()) loadSchedule(false)
                    if (!ScheduleExport.share(context, scheduleEntries)) toast("내보낼 학사일정이 없습니다")
                }
            }) {
                Icon(AppIcons.Share, contentDescription = "학사일정을 캘린더로 내보내기")
            }
            else -> Unit
        }
    }
    // 세 칸 하단 바에서 시트에 담는 화면 내용 — 예전 탭 페이저와 따로(폰 전용, 헤더 접힘·두 칸·탭 재방문 신호 없이).
    val axisPage: @Composable (Int, PaddingValues) -> Unit = { target, pad ->
        when (target) {
            TabIndex.MEAL -> MealTab(
                dayMeals = mealDays[if (mealWeekMode) selectedMealDay else PlanStore.dayKey(today)],
                neisInfo = neisDays[if (mealWeekMode) selectedMealDay else PlanStore.dayKey(today)].orEmpty(),
                isLoading = isLoadingMeals,
                allergyCodes = allergyCodes,
                weekMode = mealWeekMode,
                onToggleWeek = { toggleMealWeek() },
                weekDates = mealWeekDates,
                selectedDate = selectedMealDate,
                availableDays = availableMealDays,
                onSelectDate = { selectedMealDay = PlanStore.dayKey(it) },
                contentPadding = pad,
                sideBySideMeals = false,
                resetTick = 0,
                modifier = Modifier.fillMaxSize(),
                focusMeal = mealFocus ?: if (mealWeekMode) null else currentMeal(today, mealDays[PlanStore.dayKey(today)], null, now)?.meal,
                focusTick = mealFocusTick,
                onFocused = { mealFocus = null },
            )
            TabIndex.APPLY, TabIndex.BOARD -> AcademicTab(
                subTab = if (target == TabIndex.APPLY) 2 else 1,
                applyEditing = editingApplyOrder,
                schedule = scheduleEntries,
                scheduleLoading = scheduleLoading,
                scheduleError = scheduleError,
                onRetrySchedule = { scope.launch { loadSchedule(true) } },
                studentCohort = studentCohort,
                boardCategoryIndex = boardCategoryIndex,
                onBoardCategoryChange = { index ->
                    boardCategoryIndex = index
                    boardPosts = emptyList()
                    scope.launch { loadBoard(false) }
                },
                boardPosts = boardPosts,
                boardLoading = boardLoading,
                boardError = boardError,
                onRetryBoard = { scope.launch { loadBoard(true) } },
                boardUnreadCounts = boardUnreadCounts,
                onMarkAllBoardsRead = { markAllBoardsRead() },
                onOpenPost = { openBoardPost(it) },
                onOpenWeb = { url, title -> webPage = HanaWebPage(url, title, resyncOnClose = true) },
                onOpenSeats = { seatService = it },
                onOpenAccount = { showingAccountSheet = true },
                contentPadding = pad,
                resetTick = 0,
                modifier = Modifier.fillMaxSize(),
            )
            TabIndex.CLASSROOM -> ClassroomTab(
                state = ClassroomUiState(
                    available = ClassroomBridge.available || ClassroomStore.sampleMode.value,
                    connected = classroomConnected,
                    pending = ClassroomBridge.pending.value,
                    snapshot = classroomSnapshot,
                    loading = classroomLoading,
                    error = classroomError,
                    courseFilter = classroomCourseFilter,
                ),
                onCourseFilter = { classroomCourseFilter = it },
                onOpen = { openClassroomPost(it, pane = false) },
                onConnect = { connectClassroom() },
                onRetry = { scope.launch { loadClassroom(true) } },
                contentPadding = pad,
                resetTick = 0,
                modifier = Modifier.fillMaxSize(),
            )
            TabIndex.SCHEDULE -> if (scheduleSubTab == 1) AcademicTab(
                subTab = 0,
                schedule = scheduleEntries,
                scheduleLoading = scheduleLoading,
                scheduleError = scheduleError,
                onRetrySchedule = { scope.launch { loadSchedule(true) } },
                studentCohort = studentCohort,
                boardCategoryIndex = boardCategoryIndex,
                onBoardCategoryChange = {},
                boardPosts = boardPosts,
                boardLoading = boardLoading,
                boardError = boardError,
                onRetryBoard = {},
                onOpenPost = { openBoardPost(it) },
                onOpenWeb = { url, title -> webPage = HanaWebPage(url, title, resyncOnClose = true) },
                onOpenSeats = { seatService = it },
                onOpenAccount = { showingAccountSheet = true },
                contentPadding = pad,
                resetTick = 0,
                agendaExtras = agendaExtras,
                onOpenAgenda = { openAgenda(it) },
                modifier = Modifier.fillMaxSize(),
            ) else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad)) {
                val installed = remember(timetableRevision) { Timetable.fetchedWeek() != null }
                OneUiCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(if (installed) 8.dp else 24.dp)) {
                    if (installed) WeekTimetable(today, timetableRevision, rowHeight = 64.dp, headerHeight = 48.dp)
                    else Text("시간표를 불러오지 못했습니다 — 학사시스템 연동이 필요합니다", style = MaterialTheme.typography.bodyMedium)
                }
            }
            else -> Unit
        }
    }
    CompositionLocalProvider(
        LocalHazeState provides hazeState,
        LocalDialogHazeState provides dialogHazeState,
        LocalLiquidLight provides liquidLight,
        // 사진 배경이면 카드 밖 글자·아이콘은 사진 밝기에 맞춘 색 — 카드 안에서 테마색으로 돌아갑니다.
        LocalContentColor provides (LocalOnPageColor.current ?: MaterialTheme.colorScheme.onSurface),
    ) {
    // 홈 ↔ 타임라인 ↔ ⊞ 모든 기능은 옆으로 밀어 오갑니다 — 가로로 스크롤되는 자식(칩 줄 등)·두 손가락 배율이 먼저 받으면
    // 넘기지 않습니다. 시트·모든 기능이 떠 있을 땐 끕니다.
    val axisDragState = rememberDraggableState { delta ->
        val from = axisDrag ?: return@rememberDraggableState
        val next = (from - delta / rootSize.width.toFloat().coerceAtLeast(1f))
            .coerceIn(0f, if (axisDragStart >= 1f) 1f + AxisPanelReach else 1f)
        axisDrag = next
        axisPos = next.coerceAtMost(1f)
        // 타임라인에서 더 밀어 문턱을 넘으면 손을 떼기 전에 바로 모든 기능이 올라옵니다.
        if (next > 1f + AxisPanelReach / 2) {
            axisDrag = null
            axisPanelOpen = true
            axisSettle(1f)
        }
    }
    // (2026-12-02) 사용 중지 버전 — VersionPolicy 의 상태를 구독합니다(정책을 받거나 복귀해 다시 판단하면 바로 바뀜).
    val versionBlockedMessage = VersionPolicy.bannerMessage
    // 띠 가운데(상태 바 아래) 높이 — 본문 상자를 이만큼 내립니다. 처음 한 프레임은 0 이라 잠깐 겹쳐 보일 수 있습니다.
    var versionBannerBodyPx by remember { mutableIntStateOf(0) }
    val versionBannerSpace = if (versionBlockedMessage != null) with(LocalDensity.current) { versionBannerBodyPx.toDp() } else 0.dp
    Box(
        Modifier
            .fillMaxSize()
            // (2026-12-02) 사용 중지 버전 띠가 있으면 그 높이만큼 아래에서 시작합니다 — 아래 띠는 상태 바 높이를 포함해 그리므로 본문의
            // 상태 바 여백(머리·버튼 섬이 스스로 띄우는 몫)이 띠 아래로 가려져, 머리가 띠 바로 밑에서 시작합니다.
            .padding(top = versionBannerSpace)
            .hazeSourceUnlessPerf(dialogHazeState)
            .onSizeChanged { rootSize = it }
            .draggable(
                state = axisDragState,
                orientation = Orientation.Horizontal,
                enabled = axisMode && tab == TabIndex.HOME && !axisPanelOpen,
                onDragStarted = {
                    timelineWarm = true
                    axisMove?.cancel()
                    axisDragStart = axisPos
                    axisDrag = axisPos
                },
                onDragStopped = { velocity ->
                    val d = axisDrag ?: return@draggable
                    axisDrag = null
                    // 빠르게 튕기면 그 방향으로(타임라인 너머로 튕기면 모든 기능), 아니면 반 넘게 넘겼는지로.
                    val v = -velocity / rootSize.width.toFloat().coerceAtLeast(1f)
                    if (d > 1f && v > 0.8f) {
                        axisPanelOpen = true
                        axisSettle(1f)
                        return@draggable
                    }
                    val target = when {
                        v > 0.8f -> 1f
                        v < -0.8f -> 0f
                        else -> if (d > 0.5f) 1f else 0f
                    }
                    axisTimeline = target == 1f
                    axisSettle(target, v)
                },
            ),
    ) {
    run {
    // 성능 모드는 배경을 여기서 한 번만(텍스처 재사용). 아니면 본문 상자 안의 배경(카드가 비출 흐림 소스)이 화면을 덮습니다.
    if (PerformanceMode.enabled) OneUiPageBackdrop()
    Scaffold(
        // 타임라인으로 넘기는 만큼 왼쪽으로 밀려 나가고, 다 넘어가면 그리지 않습니다.
        modifier = Modifier.graphicsLayer {
            if (axisMode) {
                val p = axisPos
                translationX = -p * size.width
                alpha = if (p >= 1f) 0f else 1f
            }
        },
        containerColor = Color.Transparent,
        topBar = {
            if (large) {
                // 제목은 카드 왼쪽 끝에, 버튼은 카드 오른쪽 끝에 맞춥니다.
                val side = if (twoPane && (tab == TabIndex.BOARD || tab == TabIndex.APPLY || tab == TabIndex.CLASSROOM)) LargeSideMin
                else sidePaddingIn(contentArea, if (tab == TabIndex.HOME || tab == TabIndex.SCHEDULE || tab == TabIndex.MEAL) LargeGridWidth else LargeReadingWidth, LargeSideMin)
                LargeScreenHeader(
                    title = tabTitles[tab],
                    subtitle = buildString {
                        append(dateText(today))
                        if (offline) {
                            append(" · 오프라인")
                            if (lastSyncAt > 0L) append(" · ").append(syncTimeText(lastSyncAt)).append(" 동기화")
                        }
                    },
                    modifier = Modifier.padding(start = panelSpace + side, end = side - 8.dp),
                ) {
                    tabActions(40.dp, tab)
                    OneUiActionButton(
                        onClick = { if (hasCredentials) scope.launch { refreshAll() } else showingAccountSheet = true },
                        enabled = !isSyncing && !isRefreshingAll,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            refreshIconOrigin = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                        },
                    ) {
                        when {
                            refreshIconHidden -> Spacer(Modifier.size(24.dp))
                            isSyncing -> OneUiLoading(size = 20.dp, stroke = 2.dp)
                            else -> Icon(AppIcons.Refresh, contentDescription = "동기화")
                        }
                    }
                    if (shortLarge) {
                        OneUiActionDivider(gap = 4.dp)
                        OneUiActionButton(onClick = { showingUnifiedSearch = true }) {
                            Icon(AppIcons.Search, contentDescription = "통합 검색")
                        }
                        OneUiActionButton(onClick = { openAlimScreen() }) {
                            BadgedBox(badge = {
                                if (alimUnread > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ) { Text(if (alimUnread > 99) "99+" else "$alimUnread") }
                                }
                            }) {
                                Icon(AppIcons.inbox(), contentDescription = "알리미")
                            }
                        }
                        OneUiActionButton(onClick = { settingsStartPage = null; showingSettings = true }) {
                            BadgedBox(badge = {
                                if (WhatsNew.pending) {
                                    Badge(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White) { Text("N") }
                                }
                            }) {
                                Icon(AppIcons.Settings, contentDescription = "설정")
                            }
                        }
                    }
                }
            } else OneUiCollapsingHeader(
                modifier = Modifier.padding(horizontal = headerInset),
                subtitleInline = !headerStacked,
                state = headerState,
                title = tabTitles[if (axisMode) TabIndex.HOME else tab],
                fitTitle = longestTabTitle,
                stacked = headerStacked,
                endReserve = with(LocalDensity.current) {
                    if (pillLeftPx.isNaN() || rootSize.width == 0) 200.dp
                    else (rootSize.width - pillLeftPx).toDp() - headerInset + if (headerStacked) 8.dp else 16.dp
                },
                subtitle = buildString {
                    append(dateText(today))
                    if (offline) {
                        append(" · 오프라인")
                        if (lastSyncAt > 0L) append(" · ").append(syncTimeText(lastSyncAt)).append(" 동기화")
                    }
                },
            )
        },
    ) { innerPadding ->
        // bottomBar 슬롯이 비어 있으므로 innerPadding 의 아래 값은 시스템 내비게이션 인셋입니다 — 그 위에 바 높이를 더합니다.
        // 폰은 innerPadding 을 아예 읽지 않습니다 — 접히는 헤더(topBar) 높이와 한 값으로 묶여 있어, 아래 값만 읽어도 헤더가 움직이는
        // 프레임마다 이 범위(페이저와 일곱 탭 전부)가 다시 구성됐습니다. 아래는 시스템 내비게이션 인셋을 직접.
        val navBarSpace = if (large) innerPadding.calculateBottomPadding() + 24.dp
        else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + AppNavBarHeight + AppNavBarMargin * 2 + 8.dp
        // 위쪽은 헤더 높이만큼 — 콘텐츠 상자 자체엔 위 여백을 주지 않아, 스크롤하면 목록이 글래스 툴바 아래로 지나갑니다.
        // 태블릿처럼 넓은 창에서는 목록·글 탭을 읽기 좋은 폭으로 가운데 두고, 홈·시간표는 더 넓게 씁니다 (폰은 그대로).
        // 큰 화면은 패널 오른쪽 영역 안에서 가운데 — 목록·글은 읽기 폭, 홈·시간표는 넓게. 헤더가 접히지 않으므로
        // 내용은 헤더 아래에서 잘려 시작합니다(페이저에 위 여백) — 글자가 헤더 뒤로 지나가며 겹치지 않게.
        val readingSide = if (large) sidePaddingIn(contentArea, LargeReadingWidth, LargeSideMin) else centeredSidePadding(Adaptive.ReadingWidth)
        val gridSide = if (large) sidePaddingIn(contentArea, LargeGridWidth, LargeSideMin) else centeredSidePadding(Adaptive.GridWidth)
        // 폰의 위 여백은 펼친 헤더 기준으로 고정 — 헤더가 접히는 만큼은 아래 페이저를 레이어째 위로 밀기만 합니다. 예전처럼
        // 접히는 헤더 높이(innerPadding 위 값)를 여백으로 쓰면 접히는 프레임마다 일곱 탭 페이지가 전부 다시 구성·배치돼(프레임당
        // 15~25ms) 스크롤이 끊겼습니다. 페이저가 그만큼 길어지므로 아래 여백에도 더해, 펼친 상태에서 끝이 하단 바에 가리지 않게.
        val headerRange = if (large) 0.dp else headerExtra
        val contentTop = if (large) 8.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + OneUiCompactBarHeight + headerRange + 8.dp
        val tabContentPadding = PaddingValues(
            start = readingSide,
            end = readingSide,
            top = contentTop,
            bottom = navBarSpace + headerRange,
        )
        val gridContentPadding = PaddingValues(
            start = gridSide,
            end = gridSide,
            top = contentTop,
            bottom = navBarSpace + headerRange,
        )
        // 홈 카드 열 수 — 폰 1, 큰 화면은 카드 폭이 340dp 아래로 내려가지 않는 만큼 (최대 3).
        val homeLanes = if (!large) 1 else (((contentArea - gridSide * 2) + 16.dp) / (340.dp + 16.dp)).toInt().coerceIn(2, 3)
        // 아래로 당겨 새로고침 — 헤더의 nestedScroll 보다 바깥에 둬서, 접힌 헤더가 먼저 다 펼쳐진 뒤에야
        // 남은 당김이 새로고침 인디케이터로 갑니다 (안 그러면 당길 때 헤더가 안 펼쳐지고 인디케이터만 내려옵니다).
        PullToRefreshBox(
            isRefreshing = isRefreshingAll,
            onRefresh = { scope.launch { refreshAll() } },
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {},
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (large) Modifier else Modifier.nestedScroll(headerState.connection)),
        ) {
            // 글래스 요소(하단 바·알약)는 소스 바깥에 둬야 자기 자신을 다시 흐리지 않습니다.
            // 배경(사진·그레인)도 이 소스 안에 그려야 하단 바·섬 유리가 배경 이미지를 비춥니다 — 루트에만 그리면
            // 유리 뒤가 비어 검은 바탕색으로 채워졌습니다.
            Box(Modifier.fillMaxSize().hazeSourceUnlessPerf(hazeState)) {
            // 카드 재질이 비출 배경 — 카드가 들어 있는 콘텐츠 소스(zIndex 0)보다 아래(-1)여야 Haze 가 그려 줍니다. 같은 0 이면
                // "자기를 품은 소스보다 아래 층만" 규칙에 걸려 배경이 빠지고 카드가 단색 판(배경 사진이 안 비침)으로 보였습니다.
                // 성능 모드는 배경을 루트에서 한 번만 그립니다(카드가 비출 흐림 소스가 필요 없음).
                if (!PerformanceMode.enabled) OneUiPageBackdrop(Modifier.hazeSource(materialHazeState, zIndex = -1f))
            CompositionLocalProvider(LocalMaterialHazeState provides materialHazeState) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (large) Modifier.padding(start = panelSpace, top = innerPadding.calculateTopPadding())
                        else Modifier.layout { measurable, constraints ->
                            // 헤더 접힘만큼 길게 재고, 접힌 만큼 위로 — 오프셋은 배치 단계에서만 읽어 재구성·재측정이 없습니다.
                            val range = headerState.rangePx.roundToInt()
                            val placeable = measurable.measure(constraints.copy(minHeight = constraints.minHeight + range, maxHeight = constraints.maxHeight + range))
                            layout(placeable.width, constraints.maxHeight) { placeable.placeRelativeWithLayer(0, headerState.offsetPx.roundToInt()) }
                        },
                    ),
                // 탭 페이지를 모두 살려 둡니다 — 탭을 바꿀 때마다 페이지를 새로 만들면 첫 프레임이 100ms 넘게 걸려(중급 기기) 끊겼습니다.
                // 쉴 때 그리는 프레임이 0 이라(움직이는 효과를 다 뺐으므로) 살려 두는 비용은 메모리뿐입니다.
                // 탭에 다시 들어갈 때 맨 위로 가는 건 재생성 대신 아래 resetTick 신호로 합니다.
                // 세 칸 바(폰)에선 페이저가 늘 홈이고 다른 화면은 시트가 따로 그리므로 홈만 둡니다 — 보이지도 않는 여섯 탭을
                // 살려 두면 자료가 바뀔 때마다 함께 다시 구성됐습니다.
                beyondViewportPageCount = if (axisMode) 0 else tabTitles.size - 1,
                // 큰 화면은 패널로만 탭을 바꿉니다 (삼성 기본 앱들도 옆으로 밀어 탭을 바꾸지 않습니다).
                userScrollEnabled = false,
            ) { page ->
            // 이 페이지가 실제로 보이는 탭일 때만 헤더를 건드립니다 — 옆 페이지가 미리 그려질 때 펼치면 안 됩니다.
            val isActivePage = page == tab && !pagerState.isScrollInProgress
            // 이 탭에 들른 횟수 — 바뀌면 각 탭이 스크롤을 맨 위로 되돌립니다(페이지를 새로 만들지 않고).
            val resetTick = pageVisits[page] ?: 0
            when (page) {
                TabIndex.MEAL -> MealTab(
                    dayMeals = mealDays[if (mealWeekMode) selectedMealDay else PlanStore.dayKey(today)],
                    neisInfo = neisDays[if (mealWeekMode) selectedMealDay else PlanStore.dayKey(today)].orEmpty(),
                    isLoading = isLoadingMeals,
                    allergyCodes = allergyCodes,
                    weekMode = mealWeekMode,
                    onToggleWeek = { toggleMealWeek() },
                    weekDates = mealWeekDates,
                    selectedDate = selectedMealDate,
                    availableDays = availableMealDays,
                    onSelectDate = { selectedMealDay = PlanStore.dayKey(it) },
                    // 큰 화면은 메뉴|영양·원산지를 나란히 두므로 홈처럼 넓게.
                    contentPadding = if (large) gridContentPadding else tabContentPadding,
                    sideBySideMeals = large && contentArea >= 780.dp,
                    resetTick = resetTick,
                    modifier = Modifier.fillMaxSize(),
                    focusMeal = mealFocus,
                    focusTick = mealFocusTick,
                    onFocused = { mealFocus = null },
                )

                TabIndex.DEV -> DevTab(
                    contentPadding = tabContentPadding,
                    onShowExactAlarmPrompt = { showingExactAlarmPrompt = true },
                    onRefreshLive = { scope.launch { runCatching { LiveActivity.update(context) } } },
                    onReloadSchedule = {
                        scope.launch {
                            val t0 = System.currentTimeMillis()
                            loadSchedule(true)
                            val msg = "학사일정 ${scheduleEntries.size}개 · ${System.currentTimeMillis() - t0}ms" + (scheduleError?.let { " · $it" } ?: "")
                            android.util.Log.i("ScheduleReload", msg)
                            toastText(context, msg)
                        }
                    },
                    onStartTour = { tourKind = it },
                )
                TabIndex.APPLY -> Row(Modifier.fillMaxSize()) {
                AcademicTab(
                    subTab = 2,
                    applyEditing = editingApplyOrder,
                    schedule = scheduleEntries,
                    scheduleLoading = scheduleLoading,
                    scheduleError = scheduleError,
                    onRetrySchedule = { scope.launch { loadSchedule(true) } },
                    studentCohort = studentCohort,
                    boardCategoryIndex = boardCategoryIndex,
                    onBoardCategoryChange = { index ->
                        boardCategoryIndex = index
                        boardPosts = emptyList()
                        scope.launch { loadBoard(false) }
                    },
                    boardPosts = boardPosts,
                    boardLoading = boardLoading,
                    boardError = boardError,
                    onRetryBoard = { scope.launch { loadBoard(true) } },
                    onOpenPost = { openBoardPost(it) },
                    onOpenWeb = { url, title -> webPage = HanaWebPage(url, title, resyncOnClose = true) },
                    onOpenSeats = { seatService = it },
                    onOpenAccount = { showingAccountSheet = true },
                    contentPadding = if (twoPane) PaddingValues(start = LargeSideMin, top = 8.dp, bottom = navBarSpace) else tabContentPadding,
                    // 큰 화면은 내역을 오른쪽 칸에 (서비스 카드 | 내역).
                    onShowHistory = if (twoPane) ({ applyPane = it }) else null,
                    historyShown = if (twoPane) applyPane else null,
                    resetTick = resetTick,
                    onFitsWithoutScroll = { if (isActivePage) headerState.expand() },
                    modifier = if (twoPane) Modifier.width(ApplyListWidth).fillMaxHeight() else Modifier.fillMaxSize(),
                )
                if (twoPane) {
                    Box(Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp, end = LargeSideMin - 16.dp, top = 8.dp)) {
                        val shown = applyPane
                        key(shown) {
                            val portal = { webPage = HanaWebPage("$PORTAL_BASE${shown.historyPath}", "${shown.label} 내역", resyncOnClose = true) }
                            when (shown) {
                                ApplyService.OUTING -> OutingHistoryScreen(onDismiss = {}, onOpenPortal = portal, embedded = true)
                                else -> SeatHistoryScreen(
                                    place = if (shown == ApplyService.LIBRARY) SeatHistoryPlace.LIBRARY else SeatHistoryPlace.STUDY_ROOM,
                                    onDismiss = {},
                                    onOpenPortal = portal,
                                    embedded = true,
                                )
                            }
                        }
                    }
                }
                }
                TabIndex.BOARD -> Row(Modifier.fillMaxSize()) {
                AcademicTab(
                    subTab = 1,
                    schedule = scheduleEntries,
                    scheduleLoading = scheduleLoading,
                    scheduleError = scheduleError,
                    onRetrySchedule = { scope.launch { loadSchedule(true) } },
                    studentCohort = studentCohort,
                    boardCategoryIndex = boardCategoryIndex,
                    onBoardCategoryChange = { index ->
                        boardCategoryIndex = index
                        boardPosts = emptyList()
                        scope.launch { loadBoard(false) }
                    },
                    boardPosts = boardPosts,
                    boardLoading = boardLoading,
                    boardError = boardError,
                    onRetryBoard = { scope.launch { loadBoard(true) } },
                    boardUnreadCounts = boardUnreadCounts,
                    onMarkAllBoardsRead = { markAllBoardsRead() },
                    // 큰 화면은 글을 오른쪽 칸에 (목록 | 본문), 폰은 전체 화면으로.
                    onOpenPost = { if (twoPane) { BoardReadStore.markRead(context, listOf(it)); boardPane = it.url to it.title } else openBoardPost(it) },
                    selectedPostUrl = if (twoPane) boardPane?.first else null,
                    onOpenWeb = { url, title -> webPage = HanaWebPage(url, title, resyncOnClose = true) },
                    onOpenSeats = { seatService = it },
                    onOpenAccount = { showingAccountSheet = true },
                    contentPadding = if (twoPane) PaddingValues(start = LargeSideMin, top = 8.dp, bottom = navBarSpace) else tabContentPadding,
                    resetTick = resetTick,
                    onFitsWithoutScroll = { if (isActivePage) headerState.expand() },
                    modifier = if (twoPane) Modifier.width(boardListWidth).fillMaxHeight() else Modifier.fillMaxSize(),
                )
                if (twoPane) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 16.dp, end = LargeSideMin, top = 8.dp, bottom = navBarSpace - 8.dp),
                    ) {
                        OneUiCard(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(0.dp)) {
                            val open = boardPane
                            if (open == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        "왼쪽에서 글을 고르세요",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = onPageVariantColor(),
                                    )
                                }
                            } else key(open.first) {
                                Box(Modifier.fillMaxSize()) {
                                    BoardPostPane(
                                        url = open.first,
                                        fallbackTitle = open.second,
                                        onFallbackWeb = { webPage = HanaWebPage(open.first, "게시글") },
                                        padding = PaddingValues(top = 16.dp, bottom = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                }
                // 클래스룸 — 큰 화면은 게시판처럼 목록 | 글.
                TabIndex.CLASSROOM -> Row(Modifier.fillMaxSize()) {
                    ClassroomTab(
                        state = ClassroomUiState(
                            available = ClassroomBridge.available || ClassroomStore.sampleMode.value,
                            connected = classroomConnected,
                            pending = ClassroomBridge.pending.value,
                            snapshot = classroomSnapshot,
                            loading = classroomLoading,
                            error = classroomError,
                            courseFilter = classroomCourseFilter,
                        ),
                        onCourseFilter = { classroomCourseFilter = it },
                        onOpen = { openClassroomPost(it, pane = twoPane) },
                        onConnect = { connectClassroom() },
                        onRetry = { scope.launch { loadClassroom(true) } },
                        contentPadding = if (twoPane) PaddingValues(start = LargeSideMin, top = 8.dp, bottom = navBarSpace) else tabContentPadding,
                        selectedId = if (twoPane) classroomPane?.id else null,
                        resetTick = resetTick,
                        modifier = if (twoPane) Modifier.width(boardListWidth).fillMaxHeight() else Modifier.fillMaxSize(),
                    )
                    if (twoPane) {
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(start = 16.dp, end = LargeSideMin, top = 8.dp, bottom = navBarSpace - 8.dp),
                        ) {
                            OneUiCard(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(0.dp)) {
                                val open = classroomPane
                                if (open != null) key(open.id) {
                                    ClassroomPostPane(open, classroomSnapshot?.course(open.courseId), PaddingValues(top = 16.dp, bottom = 8.dp))
                                } else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("왼쪽에서 글을 고르세요", style = MaterialTheme.typography.bodyLarge, color = onPageVariantColor())
                                }
                            }
                        }
                    }
                }
                // 주간 시간표는 표준 카드 안에 담습니다. 포털에서 받은 표가 없으면 빈 격자 대신 안내를 띄웁니다.
                TabIndex.SCHEDULE -> if (scheduleSubTab == 1) {
                    AcademicTab(
                        subTab = 0,
                        schedule = scheduleEntries,
                        scheduleLoading = scheduleLoading,
                        scheduleError = scheduleError,
                        onRetrySchedule = { scope.launch { loadSchedule(true) } },
                        studentCohort = studentCohort,
                        boardCategoryIndex = boardCategoryIndex,
                        onBoardCategoryChange = {},
                        boardPosts = boardPosts,
                        boardLoading = boardLoading,
                        boardError = boardError,
                        onRetryBoard = {},
                        onOpenPost = { openBoardPost(it) },
                        onOpenWeb = { url, title -> webPage = HanaWebPage(url, title, resyncOnClose = true) },
                        onOpenSeats = { seatService = it },
                        onOpenAccount = { showingAccountSheet = true },
                        contentPadding = tabContentPadding,
                        resetTick = resetTick,
                        agendaExtras = agendaExtras,
                        onOpenAgenda = { openAgenda(it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else BoxWithConstraints(Modifier.fillMaxSize()) {
                    val scheduleScroll = rememberScrollState()
                    LaunchedEffect(resetTick) { scheduleScroll.scrollTo(0) }
                    val timetableInstalled = remember(timetableRevision) { Timetable.fetchedWeek() != null }
                    // 표가 화면에 다 들어가면 스크롤(그리고 그에 딸린 헤더 접힘)을 아예 두지 않습니다 — 행 높이를
                    // 남는 높이에 맞춰 56~78dp 사이로 정하고, 그래도 넘칠 때만 스크롤을 붙입니다.
                    val periodRows = remember(timetableRevision) { Timetable.activePeriodTimes.size + 1 }
                    // 시간표/학사일정 전환은 헤더 버튼으로 옮겨 칩 줄이 없습니다.
                    val cardChrome = 16.dp
                    // 페이저 높이·여백이 헤더와 상관없이 고정이라(펼친 헤더 기준) 그대로 빼면 보이는 높이입니다.
                    val available = maxHeight - tabContentPadding.calculateTopPadding() - tabContentPadding.calculateBottomPadding() - cardChrome
                    // 줄 사이 구분선(0.8dp × 줄 수)도 높이를 차지합니다 — 빼지 않으면 마지막 교시 칸이 카드 끝에 잘렸습니다.
                    val gridLines = 1.dp * periodRows
                    // 큰 화면은 요일 머리줄을 56dp 로 두고 수업 줄이 남는 높이를 나눠 가집니다(세로 태블릿에서 아래가 비지 않게).
                    val headerRow = if (large) 56.dp else null
                    val rowHeight = (if (headerRow != null) (available - gridLines - headerRow) / (periodRows - 1) else (available - gridLines) / periodRows)
                        .coerceIn(56.dp, if (large) 160.dp else 78.dp)
                    val fits = !timetableInstalled || rowHeight * (periodRows - 1) + (headerRow ?: rowHeight) + gridLines <= available
                    // 스크롤할 게 없는데 헤더가 접혀 있으면(다른 탭에서 넘어온 경우) 펼쳐 둡니다.
                    LaunchedEffect(fits, isActivePage) { if (fits && isActivePage) headerState.expand() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (fits) Modifier else Modifier.verticalScroll(scheduleScroll))
                            .padding(gridContentPadding),
                    ) {
                        OneUiCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(if (timetableInstalled) 8.dp else 24.dp),
                        ) {
                            if (timetableInstalled) {
                                WeekTimetable(today, timetableRevision, rowHeight = rowHeight, headerHeight = headerRow ?: rowHeight)
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        "시간표를 불러오지 못했습니다",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "학사시스템 연동이 필요합니다",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = onPageVariantColor(),
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    OneUiButton(
                                        text = "다시 시도",
                                        onClick = {
                                            scope.launch {
                                                isSyncing = true
                                                runCatching { HanaTimetableSync.refresh(context, force = true) }
                                                timetableRevision++
                                                syncEverywhere()
                                                isSyncing = false
                                            }
                                        },
                                        enabled = !isSyncing,
                                        leading = if (isSyncing) {
                                            { OneUiLoading(size = 16.dp, stroke = 2.dp, color = LocalContentColor.current) }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                else -> TodayDashboard(
                    onOpenVacation = { showingVacation = true },
                    today = today,
                    hasTimetable = hasTimetable,
                    currentBlock = currentBlock,
                    remainingMinutes = remainingMinutes,
                    nextTitle = nextBlock?.title,
                    nextRoom = nextBlock?.room,
                    nextStart = nextBlock?.start,
                    blockProgress = blockProgress,
                    homeStayNotice = homeStayNotice,
                    homeStayExtras = homeStayExtras,
                    slots = slots,
                    places = places,
                    supervisor = weekday1Supervisor,
                    upcomingGroups = upcomingGroups,
                    kindColors = remember(widgetKindColors) { WidgetKindColors.resolve(widgetKindColors) },
                    meals = mealDays[PlanStore.dayKey(today)],
                    tomorrowMeals = mealDays[PlanStore.dayKey(today.plusDays(1))],
                    onOpenMealDay = { day ->
                        mealWeekMode = true
                        selectedMealDay = PlanStore.dayKey(day)
                        tab = TabIndex.MEAL
                    },
                    mealHistory = mealDays.values,
                    allergyCodes = allergyCodes,
                    isLoadingMeals = isLoadingMeals,
                    alims = alimList,
                    alimUnread = alimUnread,
                    isLoadingAlim = alimLoading,
                    schedule = scheduleEntries,
                    isLoadingSchedule = scheduleLoading,
                    agendaExtras = agendaExtras,
                    onOpenAgenda = { openAgenda(it) },
                    now = now,
                    boardPosts = homeBoardPosts,
                    isLoadingBoard = homeBoardLoading,
                    boardCategoryLabel = BoardCategory.STUDENT_NOTICE.label,
                    studentCohort = studentCohort,
                    needsAccount = !hasCredentials,
                    onConnectAccount = { showingAccountSheet = true },
                    onOpenAlim = { openAlim(it) },
                    onOpenAlimList = { openAlimScreen() },
                    onOpenPost = { openBoardPost(it) },
                    // 홈 칸은 다섯 게시판을 합친 것이라 한 게시판으로 고르지 않고, 게시판 탭은 마지막으로 보던 게시판 그대로 엽니다.
                    onOpenBoardList = {
                        tab = TabIndex.BOARD
                    },
                    onOpenSchedule = {
                        scheduleSubTab = 1
                        tab = TabIndex.SCHEDULE
                    },
                    onNavigateToTab = { tab = it },
                    editingOrder = editingHomeOrder,
                    lanes = homeLanes,
                    resetTick = resetTick,
                    contentPadding = gridContentPadding,
                    modifier = Modifier.fillMaxSize(),
                    classroom = classroomSnapshot.takeIf { classroomConnected },
                    onOpenClassroomPost = { openClassroomPost(it, pane = false) },
                    homeShown = { tab == TabIndex.HOME && EvoChrome.stack.isEmpty() && (!axisMode || (axisPos == 0f && !axisPanelOpen)) },
                )
            }
            }
            // 스크롤 가장자리 효과 — 하단 바 뒤로 지나가는 내용이 바 아래에서 배경색으로 잦아들어, 유리 밑의 글자가 바 테두리에
            // 걸려 끊겨 보이지 않습니다 (iOS 26 의 scroll edge effect). 탭 내용의 아래 여백(navBarSpace)과 같은 높이라
            // 끝까지 내린 마지막 카드는 가리지 않습니다.
            if (!large) Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navBarSpace)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                            1f to MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                        ),
                    ),
            )
            // 포털 시간표 페이지를 JS로 렌더링해 DOM을 읽어올 숨은 WebView — 모든 탭에서 동작하도록 앱 루트에 둡니다.
            HanaTimetableWebViewHost()
            }
            }
        }
        }
    }
    // 큰 화면 왼쪽 패널 — 헤더보다 위 층에 둬야 세로 화면에서 겹쳐 뜬 패널 위로 제목이 비치지 않습니다.
    if (large) {
        if (largeTimeline) {
            androidx.activity.compose.BackHandler { largeTimeline = false }
            Box(Modifier.fillMaxSize().padding(start = panelSpace)) {
                TimeAxisScreen(
                    resetTick = timelineReset,
                    onAddEvent = { day -> editingUserEvent = null to day },
                    onOpenVacation = if (!today.isAfter(WinterPlan.vacationEnd)) ({ showingVacation = true }) else null,
                    today = today,
                    now = now,
                    kindColors = remember(widgetKindColors) { WidgetKindColors.resolve(widgetKindColors) },
                    mealDays = mealDays,
                    schedule = scheduleEntries,
                    studentCohort = studentCohort,
                    agendaExtras = agendaExtras,
                    boardPosts = homeBoardPosts,
                    classroom = classroomSnapshot.takeIf { classroomConnected },
                    onOpenTab = { target ->
                        largeTimeline = false
                        if (target == AXIS_ACADEMIC) { scheduleSubTab = 1; tab = TabIndex.SCHEDULE } else tab = target
                    },
                    onOpenStudy = { date, session, place -> openStudy(date, session, place) { largeTimeline = false; tab = TabIndex.APPLY } },
                    onOpenMeal = { date, meal -> focusMealFrom(date, meal); largeTimeline = false; tab = TabIndex.MEAL },
                    onOpenOuting = { quickHistory = ApplyService.OUTING },
                    onOpenPost = { openBoardPost(it) },
                    onOpenClassroomPost = { openClassroomPost(it, pane = false) },
                    onOpenAgenda = { openAgenda(it) },
                    onOpenSchedule = {
                        largeTimeline = false
                        scheduleSubTab = 1
                        tab = TabIndex.SCHEDULE
                    },
                )
            }
        }
        // 겹쳐 뜬 패널 바깥 — 옅게 가리고, 누르면 접힙니다.
        if (overlayPanel) SidePanelScrim(open = panelOpen, onClose = { panelOpen = false })
        AppSidePanel(
            selected = tab,
            timelineSelected = largeTimeline,
            onOpenTimeline = {
                largeTimeline = true
                if (overlayPanel) panelOpen = false
            },
            onSelect = {
                largeTimeline = false
                tab = it
                // 새 탭을 먼저 한 번 그린 뒤에 접습니다 — 무거운 첫 프레임이 접히는 애니메이션 한가운데 끼면 끊겨 보였습니다.
                if (overlayPanel) scope.launch {
                    withFrameNanos { }
                    withFrameNanos { }
                    panelOpen = false
                }
            },
            open = panelOpen,
            onToggle = {
                panelOpen = !panelOpen
                if (!overlayPanel) SidePanel.setOpen(context, panelOpen)
            },
            alimUnread = alimUnread,
            onOpenAlim = { if (overlayPanel) panelOpen = false; openAlimScreen() },
            onOpenSettings = { if (overlayPanel) panelOpen = false; settingsStartPage = null; showingSettings = true },
            onOpenSearch = { if (overlayPanel) panelOpen = false; showingUnifiedSearch = true },
            onOpenWeather = { if (overlayPanel) panelOpen = false; axisWeather = true },
            onOpenPenalty = { if (overlayPanel) panelOpen = false; showingPenalty = true },
            onOpenHanaNews = { if (overlayPanel) panelOpen = false; showingHanaNews = true },
            showDev = false,
            // 콘텐츠 위에 겹쳐 뜰 땐 뒤 글자가 비치지 않게 불투명하게.
            opaque = overlayPanel,
            compact = shortLarge,
            modifier = Modifier.align(Alignment.TopStart),
        )
    }
    // 오른쪽 위 버튼 섬 하나 — [알리미 · 새로고침 · 설정], 새로고침이 가운데. 헤더가 펼쳐져 있을 땐 배경 없이,
    // 접히면 콘텐츠 위에 뜬 글래스 알약이 됩니다. 학사시스템 연동(계정)은 설정 → 계정·기수로 옮겼습니다.
    // 타임라인 칸은 자기 머리(날짜·배율)가 있어 홈의 섬을 숨깁니다.
    // 폰 홈의 버튼 섬 — [검색 · 알리미 · 설정] 만 오른쪽 끝에. 새로고침은 끌어내리기 하나로만 합니다(버튼이 없으니 날짜가 제목 옆에 들어감).
    if (!large) OneUiActionPill(
        pillAlpha = { ((headerState.fraction - 0.3f) / 0.7f).coerceIn(0f, 1f) },
        modifier = Modifier
            .align(Alignment.TopStart)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 4.dp)
            .layout { measurable, constraints ->
                val island = measurable.measure(constraints.copy(minWidth = 0))
                val x = (constraints.maxWidth - (6.dp + headerInset).toPx() - island.width).coerceAtLeast(0f)
                layout(constraints.maxWidth, island.height) { island.place(x.roundToInt(), 0) }
            }
            .onGloballyPositioned { pillLeftPx = it.positionInRoot().x }
            // 홈과 함께 화면 폭만큼 밀려 나갑니다(이 층은 섬 크기라 size 가 아니라 화면 폭) — 위치를 잰 뒤에 옮겨야 헤더 제목
            // 자리가 넘기는 동안 흔들리지 않습니다.
            .graphicsLayer {
                translationX = -axisPos * rootSize.width
                alpha = if (axisPos >= 1f) 0f else 1f
            },
    ) {
        // 통합 검색 — 알리미 왼쪽.
        OneUiActionButton(onClick = { showingUnifiedSearch = true }, size = islandButton) {
            Icon(AppIcons.Search, contentDescription = "통합 검색")
        }
        OneUiActionButton(onClick = { openAlimScreen() }, size = islandButton) {
            BadgedBox(badge = {
                if (alimUnread > 0) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) { Text(if (alimUnread > 99) "99+" else "$alimUnread") }
                }
            }) {
                Icon(AppIcons.inbox(), contentDescription = "알리미")
            }
        }
        // 설정은 늘 맨 오른쪽.
        OneUiActionButton(onClick = { settingsStartPage = null; showingSettings = true }, size = islandButton) {
            // 업데이트 뒤 설정에 처음 들어갈 때까지 'N' — 바뀐 점이 설정(화면)에 있다는 표시.
            BadgedBox(badge = {
                if (WhatsNew.pending) {
                    Badge(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White) { Text("N") }
                }
            }) {
                Icon(AppIcons.Settings, contentDescription = "설정")
            }
        }
    }
    // 새로고침 아이콘 — 당긴 만큼 새로고침 버튼 자리(큰 화면) 또는 화면 맨 위(폰)에서 화면 정중앙으로 내려오고,
    // 새로고침 중에는 거기서 돌다가 끝나면 다시 올라갑니다.
    val refreshIcon: @Composable () -> Unit = { RefreshTravelIcon(
        travel = { refreshTravel },
        // 폰엔 새로고침 버튼이 없어 화면 맨 위 가운데(상태 바 바로 아래)에서 내려옵니다.
        origin = if (large) refreshIconOrigin
        else Offset(rootSize.width / 2f, WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()),
        isRefreshing = isRefreshingAll,
        headerExtra = headerExtra,
    ) }
    // 세 칸 바 모드에선 타임라인 위에서도 보이게 타임라인 다음에 그립니다.
    if (!axisMode) refreshIcon()
    if (axisMode) {
        // 세 칸 바 [홈 · 타임라인 · ⊞] — 홈은 위의 예전 홈 그대로. 타임라인은 그 위를 덮는 시간 하나 화면, ⊞ 는 갈 곳 열,
        // 고른 화면은 아래에서 올라오는 시트입니다. 바·⊞·시트는 홈의 머리·섬보다 위 층.
        val openAxisTab: (Int) -> Unit = { target ->
            when (target) {
                AXIS_ACADEMIC -> { scheduleSubTab = 1; tab = TabIndex.SCHEDULE }
                TabIndex.SCHEDULE -> { scheduleSubTab = 0; tab = TabIndex.SCHEDULE }
                else -> tab = target
            }
        }
        androidx.activity.compose.BackHandler(enabled = axisTimeline) { axisTimeline = false }
        if (timelineWarm) {
            // 아래 바 유리가 이 화면을 비치게 흐림 소스로도 등록합니다(홈 페이저보다 위 층). 오른쪽에서 밀려 들어옵니다.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = (1f - axisPos) * size.width
                        alpha = if (axisPos <= 0f) 0f else 1f
                    }
                    .hazeSourceUnlessPerf(hazeState, zIndex = 1f),
            ) {
                // 아래로 당겨 새로고침 — 홈과 같은 전체 갱신. 목록 맨 위에서, 또는 위 머리(날짜·배율 줄)를 잡고 당기면.
                PullToRefreshBox(
                    isRefreshing = isRefreshingAll,
                    onRefresh = { scope.launch { refreshAll() } },
                    state = axisPullState,
                    modifier = Modifier.fillMaxSize(),
                    indicator = {},
                ) {
                TimeAxisScreen(
                    resetTick = timelineReset,
                    onAddEvent = { day -> editingUserEvent = null to day },
                    onOpenVacation = if (!today.isAfter(WinterPlan.vacationEnd)) ({ showingVacation = true }) else null,
                    today = today,
                    now = now,
                    kindColors = remember(widgetKindColors) { WidgetKindColors.resolve(widgetKindColors) },
                    mealDays = mealDays,
                    schedule = scheduleEntries,
                    studentCohort = studentCohort,
                    agendaExtras = agendaExtras,
                    boardPosts = homeBoardPosts,
                    classroom = classroomSnapshot.takeIf { classroomConnected },
                    onOpenTab = openAxisTab,
                    onOpenStudy = { date, session, place -> openStudy(date, session, place) { openAxisTab(TabIndex.APPLY) } },
                    onOpenMeal = { date, meal -> focusMealFrom(date, meal); openAxisTab(TabIndex.MEAL) },
                    onOpenOuting = { quickHistory = ApplyService.OUTING },
                    onOpenPost = { openBoardPost(it) },
                    onOpenClassroomPost = { openClassroomPost(it, pane = false) },
                    onOpenAgenda = { openAgenda(it) },
                    onOpenSchedule = {
                        scheduleSubTab = 1
                        tab = TabIndex.SCHEDULE
                    },
                )
                }
            }
        }
        refreshIcon()
        AppNavBar(
            // ⊞ 는 '모든 기능'을 여는 단추라 캡슐이 가지 않습니다 — 열고 닫는 내내 보던 칸(홈·타임라인)에 머뭅니다.
            selected = if (axisTimeline) 1 else 0,
            // 옆으로 넘기는 동안 캡슐이 손가락을 따라갑니다.
            follow = { axisDrag },
            onSelect = { i ->
                when (i) {
                    0 -> { axisTimeline = false; axisPanelOpen = false }
                    // 바에서 타임라인을 누르면 언제나 오늘 지금 시각으로(iOS 와 같게) — 예전엔 홈에서 넘어올 때 홈으로 떠날 때의
                    // 자리(그때의 '지금')에 머물러, 한참 뒤에 열면 지난 시각이 보였습니다.
                    1 -> { timelineReset++; axisTimeline = true; axisPanelOpen = false }
                    else -> axisPanelOpen = true
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = Adaptive.ControlWidth),
        )
        AxisPanel(
            open = axisPanelOpen,
            onClose = { axisPanelOpen = false },
            alimUnread = alimUnread,
            onOpenTab = openAxisTab,
            onOpenAlim = { openAlimScreen() },
            onOpenWeather = { axisWeather = true },
            onOpenSettings = { settingsStartPage = null; showingSettings = true },
            onOpenSearch = { showingUnifiedSearch = true },
            onOpenPenalty = { showingPenalty = true },
            onOpenHanaNews = { showingHanaNews = true },
        )
        // ⊞ 에서 고른 화면 — 아래에서 올라오는 시트. 예전 탭 화면의 틀은 그리지 않습니다.
        if (tab != TabIndex.HOME && tab != TabIndex.DEV) key(tab, scheduleSubTab) {
            EvoSheet(
                title = if (tab == TabIndex.SCHEDULE) (if (scheduleSubTab == 1) "학사일정" else "시간표") else tabTitles[tab],
                onClosed = { tab = TabIndex.HOME },
                actions = { tabActions(40.dp, tab) },
            ) { pad -> axisPage(tab, pad) }
        }
    }
    }
    }

    // (2026-12-02) 사용 중지 버전 띠 — 위 본문 상자를 띠 높이만큼 내려 두고 그 자리에 얹습니다(겹쳐 덮지 않게). 설정·알리미 같은 전체 화면과
    // 다이얼로그는 이 뒤에 그려져 띠를 덮습니다 — 그 화면들이 자기 머리(닫기 버튼)를 상태 바 바로 아래에 두기 때문입니다.
    if (versionBlockedMessage != null) {
        Box(Modifier.fillMaxSize()) {
            VersionBlockedBanner(
                message = versionBlockedMessage,
                onUpdate = { updateFromNotice() },
                onBodyHeight = { versionBannerBodyPx = it },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }

    editingSlot?.let { slot ->
        PlaceEditorDialog(
            slot = slot,
            initial = places[slot],
            onDismiss = { editingSlot = null },
            onSave = { place ->
                scope.launch {
                    PlanStore.set(context, place, slot, today)
                    syncEverywhere()
                    editingSlot = null
                }
            },
        )
    }

    if (showingAccountSheet) {
        HanaAccountDialog(onDismiss = { showingAccountSheet = false })
    }
    // 날씨 화면 — 귀가 기간이면 서울(귀교 시각까지), 아니면 하나고.

    tourKind?.let { kind ->
        OnboardingTour(
            kind = kind,
            onFinish = {
                markTourSeen(context)
                tourKind = null
            },
            // 투어 로그인에 성공하면 투어를 마치길 기다리지 않고 바로 연동 — 끝낼 즈음엔 시간표·일정이 채워져 있습니다.
            onAccountLinked = {
                hasCredentials = true
                accountId = HanaCredentialStore.memId(context)
                scope.launch {
                    studentCohort = PlanStore.cohort(context)
                    runCatching { syncFromHana() }
                    runCatching { loadSchedule(true) }
                    runCatching { loadBoard(true) }
                    runCatching { loadHomeBoard(true) }
                    runCatching { loadAlim(true) }
                }
            },
            // 설정 → 화면과 같은 값·저장 방식.
            appearance = TourAppearance(
                accentArgb = accentArgb,
                onAccentChange = { argb ->
                    onAccentChange(argb)
                    scope.launch { PlanStore.setAccentColor(context, argb) }
                },
                appTheme = appTheme,
                onAppThemeChange = { option ->
                    onAppThemeChange(option)
                    scope.launch { PlanStore.setAppTheme(context, option) }
                },
                hasBackgroundPhoto = hasBackgroundPhoto,
                onBackgroundChanged = onBackgroundChanged,
            ),
        )
    }

    majorUpdatePrompt?.let { info ->
        MajorUpdateDialog(
            info = info,
            onLater = {
                UpdatePromptStore.dismiss(context, info.versionName)
                majorUpdatePrompt = null
            },
            onUpdate = {
                majorUpdatePrompt = null
                showingAppInfo = true
                installUpdate()
            },
        )
    }

    // 업데이트 안내·투어가 떠 있으면 그 뒤에 — 팝업이 겹치지 않게.
    remoteNotice?.takeIf { majorUpdatePrompt == null && tourKind == null }?.let { notice ->
        RemoteNoticeDialog(
            notice,
            onDismiss = {
                // (2026-12-02) repeat 공지는 오늘만 닫고, 떠 있는 공지 알림도 함께 지웁니다(markClosed).
                RemoteNoticeStore.markClosed(context, notice)
                remoteNotice = null
            },
            onUpdate = { updateFromNotice() },
        )
    }

    if (axisWeather) SeoulWeatherScreen(until = null, onDismiss = { axisWeather = false })
    if (showingAlim) {
        AlimScreen(
            alims = alimList,
            isLoading = alimLoading,
            error = alimError,
            onRetry = { scope.launch { loadAlim(true) } },
            onOpenAlim = { alim ->
                // 탭 즉시 읽음 처리하고 배지를 갱신한 뒤, 기존처럼 포털 웹으로 엽니다.
                openAlim(alim)
            },
            onMarkAllRead = { markAllAlimRead() },
            onMarkRead = { markAlimRead(it) },
            onOpenAccount = {
                showingAlim = false
                showingAccountSheet = true
            },
            onDismiss = { showingAlim = false },
            // 큰 화면은 목록 | 원문 두 칸 — 원문은 앱 안 웹 화면을 오른쪽 칸에.
            detailUrl = if (isExpandedWindow()) ({ alimUrl(it.portalIdx) }) else null,
            onReadInPane = { markAlimRead(it) },
            // 외부 브라우저는 하이하나에 로그인돼 있지 않아 앱 안 웹 화면으로.
            onOpenBrowser = { webPage = HanaWebPage(it, "알리미") },
        )
    }

    if (showingExactAlarmPrompt) {
        OneUiDialog(
            onDismissRequest = { showingExactAlarmPrompt = false },
            title = "알람 및 리마인더 권한",
            buttons = listOf(
                OneUiDialogButton("나중에", { showingExactAlarmPrompt = false }),
                OneUiDialogButton("허용하기", {
                    showingExactAlarmPrompt = false
                    ExactAlarmPermission.openSettings(context)
                }),
            ),
        ) {
            Text(
                "위젯과 Now Bar 실시간 일정의 남은 시간을 제때 갱신하려면 이 권한이 필요합니다. 없으면 절전 중에 " +
                    "5~15분씩 늦게 바뀔 수 있습니다. 설정 화면에서 'HiHana Evo'를 허용해 주세요.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }

    when (quickApply) {
        ApplyService.CLASSROOM -> ClassroomApplyScreen(
            initialSession = classroomApplySession,
            onDismiss = { quickApply = null; classroomApplySession = null },
            onOpenPortal = {
                quickApply = null
                webPage = HanaWebPage("$PORTAL_BASE${ApplyService.CLASSROOM.applyPath}", ApplyService.CLASSROOM.label, resyncOnClose = true)
            },
        )
        ApplyService.OUTING -> OutingApplyScreen(
            onDismiss = { quickApply = null },
            onOpenPortal = {
                quickApply = null
                webPage = HanaWebPage("$PORTAL_BASE${ApplyService.OUTING.applyPath}", ApplyService.OUTING.label, resyncOnClose = true)
            },
            onOpenHistory = { quickApply = null; quickHistory = ApplyService.OUTING },
        )
        else -> Unit
    }
    quickHistory?.let { shown ->
        val openPortal = {
            quickHistory = null
            webPage = HanaWebPage("$PORTAL_BASE${shown.historyPath}", "${shown.label} 내역", resyncOnClose = true)
        }
        when (shown) {
            ApplyService.OUTING -> OutingHistoryScreen(onDismiss = { quickHistory = null }, onOpenPortal = openPortal)
            ApplyService.LIBRARY, ApplyService.STUDY_ROOM -> SeatHistoryScreen(
                place = if (shown == ApplyService.LIBRARY) SeatHistoryPlace.LIBRARY else SeatHistoryPlace.STUDY_ROOM,
                onDismiss = { quickHistory = null },
                onOpenPortal = openPortal,
            )
            else -> Unit
        }
    }
    if (showingPenalty) PenaltyScreen(
        onDismiss = { showingPenalty = false },
        onOpenPortal = { board ->
            showingPenalty = false
            webPage = HanaWebPage("$PORTAL_BASE${board.page}", "${board.label} 상벌점")
        },
    )
    if (showingHanaNews) HanaNewsScreen(onDismiss = { showingHanaNews = false })
    if (showingMidnight) MidnightStudyScreen(onDismiss = { showingMidnight = false; midnightSession = 1 }, initialSession = midnightSession)

    seatService?.let { service ->
        LibraryApplyScreen(
            service = service,
            initialSession = seatSession,
            onDismiss = { seatService = null; seatSession = null },
            // 자리를 잡거나 취소하면 오늘·주·위젯의 면학 위치를 바로 새로 받습니다.
            onChanged = { scope.launch { syncFromHana() } },
        )
    }

    // 통합 검색 — 하이하나 검색·글 화면보다 먼저 그려 결과에서 연 것이 이 위에 뜨게.
    if (showingUnifiedSearch) {
        UnifiedSearchScreen(
            schedule = scheduleEntries,
            studentCohort = studentCohort,
            agendaExtras = agendaExtras,
            classroom = classroomSnapshot,
            alims = alimList,
            onDismiss = { showingUnifiedSearch = false },
            onMarkAlimRead = { markAlimRead(it) },
            onPick = { pick ->
                when (pick) {
                    is SearchPick.Portal -> { portalSearchQuery = pick.query; showingPortalSearch = true }
                    is SearchPick.Board -> openBoardPost(pick.post)
                    is SearchPick.Alim -> openAlim(pick.alim)
                    is SearchPick.Classroom -> {
                        // 큰 화면은 글이 오른쪽 칸에 열리므로 검색을 닫습니다.
                        if (twoPane) showingUnifiedSearch = false
                        openClassroomPost(pick.post, pane = twoPane)
                    }
                    is SearchPick.Agenda -> if (pick.item.source == AgendaSource.ACADEMIC) {
                        // 학사일정은 시트라 검색 아래에 깔립니다 — 검색을 닫고 엽니다.
                        showingUnifiedSearch = false
                        scheduleSubTab = 1
                        tab = TabIndex.SCHEDULE
                    } else openAgenda(pick.item)
                }
            },
        )
    }

    if (showingPortalSearch) {
        PortalSearchScreen(
            initialQuery = portalSearchQuery,
            onDismiss = { showingPortalSearch = false; portalSearchQuery = null },
            // 검색 화면은 그대로 두고 그 위에 글을 엽니다 — 닫으면 결과 목록으로 돌아옵니다.
            onOpenPost = { url, title -> boardPost = url to title },
        )
    }

    // 검색은 글 화면보다 먼저 — 결과에서 연 글이 검색 위에 뜨게.
    if (showingClassroomSearch) {
        ClassroomSearchScreen(
            snapshot = classroomSnapshot,
            onDismiss = { showingClassroomSearch = false },
            onOpen = { post ->
                // 큰 화면은 글이 오른쪽 칸에 열리므로 검색을 닫습니다.
                if (twoPane) showingClassroomSearch = false
                openClassroomPost(post, pane = twoPane)
            },
        )
    }
    if (editingClassroomCourses) {
        ClassroomCourseDialog(
            courses = ClassroomStore.snapshot.value?.courses.orEmpty(),
            hidden = classroomHidden,
            onSave = { hidden ->
                ClassroomCourseStore.set(context, hidden)
                if (classroomCourseFilter in hidden) classroomCourseFilter = null
                editingClassroomCourses = false
                ClassroomStore.snapshot.value?.let { full -> scope.launch { runCatching { ClassroomApi.extractEvents(context, full.visible(hidden)) } } }
            },
            onDismiss = { editingClassroomCourses = false },
        )
    }
    classroomPost?.let { post ->
        ClassroomPostScreen(post, classroomSnapshot?.course(post.courseId), onDismiss = { classroomPost = null })
    }

    boardPost?.let { (url, title) ->
        BoardPostScreen(
            url = url,
            fallbackTitle = title,
            onDismiss = { boardPost = null },
            onOpenBrowser = { openUrl(context, url) },
            onFallbackWeb = {
                boardPost = null
                webPage = HanaWebPage(url, "게시글")
            },
        )
    }

    editingUserEvent?.let { (event, day) ->
        UserEventScreen(edit = event, initialDate = day, onDismiss = { editingUserEvent = null })
    }

    if (showingVacation) VacationScreen(onDismiss = { showingVacation = false })

    webPage?.let { page ->
        BoardDetailScreen(
            url = page.url,
            title = page.title,
            onDismiss = {
                webPage = null
                // 신청·내역 페이지를 닫으면 포털 배정을 새로 받아 오늘·주·위젯을 즉시 갱신합니다.
                if (page.resyncOnClose) scope.launch { syncFromHana() }
            },
            onOpenBrowser = {
                openUrl(context, page.url)
                webPage = null
            },
        )
    }

    // 위젯을 길게 눌러 여는 설정 화면(WidgetConfigActivity)이 같은 값을 바꿀 수 있으므로, 설정을 열 때마다 다시 읽습니다.
    LaunchedEffect(showingSettings) {
        if (!showingSettings) return@LaunchedEffect
        homeWidgetOpacity = PlanStore.homeWidgetOpacity(context).toFloat()
        homeWidgetTheme = PlanStore.homeWidgetTheme(context)
        homeWidgetAccent = PlanStore.homeWidgetAccent(context)
        widgetKindColors = PlanStore.widgetKindColors(context)
    }

    if (showingSettings) {
        SettingsScreen(
            accentArgb = accentArgb,
            onAccentChange = { argb ->
                onAccentChange(argb)
                scope.launch { PlanStore.setAccentColor(context, argb) }
            },
            appTheme = appTheme,
            onAppThemeChange = { option ->
                onAppThemeChange(option)
                scope.launch { PlanStore.setAppTheme(context, option) }
            },
            hasBackgroundPhoto = hasBackgroundPhoto,
            onBackgroundChanged = onBackgroundChanged,
            studentCohort = studentCohort,
            onStudentCohortChange = { cohort ->
                studentCohort = cohort
                scope.launch {
                    PlanStore.setStudentCohort(context, cohort.number)
                    // 기수가 바뀌면 오늘 탭 감독 줄·귀가·방학 일과와 위젯을 새 기수 기준으로 다시 계산합니다.
                    syncEverywhere()
                }
            },
            allergyCodes = allergyCodes,
            onAllergyCodesChange = { codes ->
                allergyCodes = codes
                scope.launch {
                    PlanStore.setAllergyCodes(context, codes)
                    syncEverywhere()
                }
            },
            widgetTheme = homeWidgetTheme,
            widgetAccent = homeWidgetAccent,
            widgetKindColors = widgetKindColors,
            onWidgetKindColorChange = { kind, argb ->
                widgetKindColors = if (argb == null) widgetKindColors - kind else widgetKindColors + (kind to argb)
                scope.launch {
                    PlanStore.setWidgetKindColor(context, kind, argb)
                    syncEverywhere()
                }
            },
            onWidgetKindColorsReset = {
                widgetKindColors = emptyMap()
                scope.launch {
                    PlanStore.resetWidgetKindColors(context)
                    syncEverywhere()
                }
            },
            widgetOpacity = homeWidgetOpacity,
            onWidgetAccentChange = { option ->
                homeWidgetAccent = option
                scope.launch {
                    PlanStore.setHomeWidgetAccent(context, option)
                    syncEverywhere()
                }
            },
            onWidgetThemeChange = { option ->
                homeWidgetTheme = option
                scope.launch {
                    PlanStore.setHomeWidgetTheme(context, option)
                    syncEverywhere()
                }
            },
            onWidgetOpacityChange = { value ->
                val percent = widgetOpacityStep(value)
                homeWidgetOpacity = percent.toFloat()
                scope.launch {
                    PlanStore.setHomeWidgetOpacity(context, percent)
                    syncEverywhere()
                }
            },
            onOpenAccount = {
                showingSettings = false
                showingAccountSheet = true
            },
            updateAvailable = updateAvailable,
            onOpenAppInfo = { showingAppInfo = true },
            devContent = if (BuildConfig.DEV) ({
                DevTab(
                    contentPadding = PaddingValues(0.dp),
                    embedded = true,
                    onShowExactAlarmPrompt = { showingExactAlarmPrompt = true },
                    onRefreshLive = { scope.launch { runCatching { LiveActivity.update(context) } } },
                    onReloadSchedule = {
                        scope.launch {
                            val t0 = System.currentTimeMillis()
                            loadSchedule(true)
                            val msg = "학사일정 ${scheduleEntries.size}개 · ${System.currentTimeMillis() - t0}ms" + (scheduleError?.let { " · $it" } ?: "")
                            android.util.Log.i("ScheduleReload", msg)
                            toastText(context, msg)
                        }
                    },
                    onStartTour = { tourKind = it },
                )
            }) else null,
            onDismiss = { showingSettings = false; settingsStartPage = null },
            initialPage = settingsStartPage,
        )
    }

    if (showingAppInfo) {
        AppInfoScreen(
            updateState = updateState,
            onCheckUpdate = { checkUpdateNow() },
            onInstallUpdate = { installGuideFor = (updateState as? UpdateState.Available)?.info },
            onDismiss = { showingAppInfo = false },
        )
    }

    installGuideFor?.let { info ->
        InstallGuideDialog(
            info = info,
            onCancel = { installGuideFor = null },
            onConfirm = {
                installGuideFor = null
                installUpdate()
            },
        )
    }

    syncError?.let { message ->
        OneUiAlertDialog(
            onDismissRequest = { syncError = null },
            title = "동기화 실패",
            message = message,
        )
    }
    } // CompositionLocalProvider(LocalHazeState) — 다이얼로그도 글래스 상태를 받도록 여기까지 감쌉니다.
}

/** "15:32" — 오프라인 표시에 붙는 마지막 동기화 시각. 오늘이 아니면 "9/17 15:32". */
private fun syncTimeText(atMillis: Long): String {
    val at = java.time.Instant.ofEpochMilli(atMillis).atZone(PlanStore.seoulZone).toLocalDateTime()
    val time = "%02d:%02d".format(at.hour, at.minute)
    return if (at.toLocalDate() == PlanStore.today()) time else "${at.monthValue}/${at.dayOfMonth} $time"
}

private fun dateText(date: LocalDate): String {
    val dow = date.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.KOREAN)
    return "${date.monthValue}월 ${date.dayOfMonth}일 $dow"
}

/** 포털 상세 페이지를 기본 브라우저(또는 Custom Tab 처리 앱)로 엽니다. */
private fun toastText(context: android.content.Context, text: String) {
    android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
}

private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * 설정 전체 화면 — 하단 탭 대신 상단 톱니 아이콘에서 열립니다.
 * One UI 설정처럼 강조색 소제목 아래 흰 그룹 컨테이너를 쌓고, 선택은 칩·라디오·슬라이더로 받습니다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    accentArgb: Int,
    onAccentChange: (Int) -> Unit,
    appTheme: String,
    onAppThemeChange: (String) -> Unit,
    hasBackgroundPhoto: Boolean,
    onBackgroundChanged: () -> Unit,
    studentCohort: StudentCohort,
    onStudentCohortChange: (StudentCohort) -> Unit,
    allergyCodes: Set<Int>,
    onAllergyCodesChange: (Set<Int>) -> Unit,
    widgetTheme: String,
    widgetAccent: String,
    widgetKindColors: Map<String, Int>,
    onWidgetKindColorChange: (String, Int?) -> Unit,
    onWidgetKindColorsReset: () -> Unit,
    widgetOpacity: Float,
    onWidgetThemeChange: (String) -> Unit,
    onWidgetAccentChange: (String) -> Unit,
    onWidgetOpacityChange: (Float) -> Unit,
    onOpenAccount: () -> Unit,
    updateAvailable: Boolean,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit,
    /** 헤더 버튼에서 바로 열 세부 페이지(급식 알레르기·알림 등) — null 이면 분류 목록부터. */
    initialPage: SettingsPage? = null,
    /** 디버그 빌드의 개발자 페이지 내용 — null 이면 분류에 안 보입니다. */
    devContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connected = remember { HanaCredentialStore.hasCredentials(context) }
    // 설정에서 돌아올 때 권한 상태가 바뀌었을 수 있어 매 그리기마다 다시 읽습니다 (가벼운 시스템 조회).
    val exactAlarmGranted = ExactAlarmPermission.isGranted(context)

    // 첫 화면은 분류만 보여 주고(삼성 설정처럼), 누르면 그 분류의 세부 화면이 위에 열립니다.
    var page by remember { mutableStateOf(initialPage) }
    val liveOnNow = LiveActivity.isEnabled(context)
    val boardNotifyCount = BoardNotifier.enabledCategories(context).size
    val aiSummaryOn = PostSummarizer.isEnabled(context)

    // 큰 화면은 왼쪽 분류 | 오른쪽 세부 (갤럭시 탭 설정 앱과 같은 두 칸) — 처음엔 계정 페이지를 펼쳐 둡니다.
    val wide = isExpandedWindow()
    val widePage = page ?: SettingsPage.ACCOUNT
    val rootList: @Composable (PaddingValues, Modifier) -> Unit = { toolbar, listModifier ->
        LazyColumn(
            modifier = listModifier,
            contentPadding = PaddingValues(
                start = OneUi.PagePadding,
                end = OneUi.PagePadding,
                top = toolbar.calculateTopPadding() + 12.dp,
                bottom = toolbar.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                OneUiGroupColumn {
                    SettingsCategoryRow(
                        page = SettingsPage.ACCOUNT,
                        summary = (if (connected) "하이하나 계정 연결됨 · " else "로그인이 필요합니다 · ") +
                            "${studentCohort.label} ${studentCohort.gradeOn(PlanStore.today())}학년",
                        onClick = { page = SettingsPage.ACCOUNT },
                    )
                }
            }
            item {
                OneUiGroupColumn {
                    SettingsCategoryRow(
                        page = SettingsPage.DISPLAY,
                        summary = "${PlanStore.themeLabel(appTheme)} · 배경 ${if (hasBackgroundPhoto) "사진" else "기본"}",
                        onClick = { page = SettingsPage.DISPLAY },
                    )
                    OneUiDivider(startIndent = SettingsCategoryIndent)
                    SettingsCategoryRow(
                        page = SettingsPage.PERSONALIZE,
                        summary = "하단 바 · 아이콘 ${IconStyleStore.style.label}",
                        onClick = { page = SettingsPage.PERSONALIZE },
                    )
                    OneUiDivider(startIndent = SettingsCategoryIndent)
                    SettingsCategoryRow(
                        page = SettingsPage.WIDGET,
                        summary = "테마, 색, 투명도" + if (!exactAlarmGranted) " · 권한 필요" else "",
                        badgeDot = !exactAlarmGranted,
                        onClick = { page = SettingsPage.WIDGET },
                    )
                }
            }
            item {
                OneUiGroupColumn {
                    SettingsCategoryRow(
                        page = SettingsPage.NOTIFY,
                        summary = listOf(
                            if (liveOnNow) "Now Bar 켬" else "Now Bar 끔",
                            if (boardNotifyCount > 0) "게시판 새 글 ${boardNotifyCount}곳" else "게시판 새 글 끔",
                        ).joinToString(" · "),
                        onClick = { page = SettingsPage.NOTIFY },
                    )
                    OneUiDivider(startIndent = SettingsCategoryIndent)
                    SettingsCategoryRow(
                        page = SettingsPage.BOARD,
                        summary = if (aiSummaryOn) "AI 요약 켬" else "AI 요약 끔",
                        onClick = { page = SettingsPage.BOARD },
                    )
                    OneUiDivider(startIndent = SettingsCategoryIndent)
                    SettingsCategoryRow(
                        page = SettingsPage.CLASSROOM,
                        summary = when {
                            ClassroomBridge.connected.value != true -> "연결 안 됨"
                            ClassroomStore.snapshot.value?.stale == true -> "동기화 멈춤 · 다시 연결 필요"
                            else -> listOfNotNull("학교 계정 연결됨", ClassroomStore.snapshot.value?.syncedLabel()).joinToString(" · ")
                        },
                        onClick = { page = SettingsPage.CLASSROOM },
                    )
                    OneUiDivider(startIndent = SettingsCategoryIndent)
                    SettingsCategoryRow(
                        page = SettingsPage.MEAL,
                        summary = allergySummary(allergyCodes),
                        onClick = { page = SettingsPage.MEAL },
                    )
                }
            }
            item {
                OneUiGroupColumn {
                    // 갤러리 설정의 "갤러리 정보•" — 버전만 적고, 상세(업데이트·변경 사항)는 정보 화면에서.
                    SettingsCategoryRow(
                        page = SettingsPage.ABOUT,
                        title = "${context.getString(R.string.app_name)} 정보",
                        summary = "버전 ${BuildConfig.VERSION_NAME}",
                        badgeDot = updateAvailable,
                        onClick = onOpenAppInfo,
                    )
                }
            }
            if (devContent != null) {
                item {
                    OneUiGroupColumn(Modifier.padding(top = 12.dp)) {
                        SettingsCategoryRow(page = SettingsPage.DEV, summary = "디버그 빌드 전용", onClick = { page = SettingsPage.DEV })
                    }
                }
            }
        }
    }
    val pageList: @Composable (SettingsPage, PaddingValues, Modifier, Boolean) -> Unit = { current, toolbar, listModifier, showTitle ->
        LazyColumn(
            modifier = listModifier,
            contentPadding = PaddingValues(
                start = OneUi.PagePadding,
                end = OneUi.PagePadding,
                top = toolbar.calculateTopPadding() + 4.dp,
                bottom = toolbar.calculateBottomPadding() + 32.dp,
            ),
        ) {
            // 두 칸 오른쪽에서는 툴바가 없으니 맨 위에 이 페이지 제목을.
            if (showTitle) item {
                Text(
                    current.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
                )
            }
            when (current) {
                SettingsPage.ACCOUNT -> item {
            OneUiSectionTitle("학사")
            OneUiGroupColumn {
                OneUiListItem(
                    title = "학사시스템 연동",
                    subtitle = if (connected) "하이하나 계정으로 로그인됨" else "로그인이 필요합니다",
                    leading = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
                    trailing = {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = onPageVariantColor(),
                        )
                    },
                    onClick = onOpenAccount,
                )
                OneUiDivider()
                Column(Modifier.padding(horizontal = OneUi.RowPadding, vertical = 14.dp)) {
                    Text("기수", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(10.dp))
                    // 기수는 바뀌지 않고 학년만 3월 1일에 오릅니다 — 칩에 지금 학년을 함께 적어 고르기 쉽게(16기 · 2학년).
                    // 좁은 화면·큰 글꼴에서 잘리지 않게 넘치면 다음 줄로.
                    val todayForCohort = PlanStore.today()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cohort.enrolled(todayForCohort).reversed().forEach { number ->
                            val cohort = StudentCohort(number)
                            OneUiChip(
                                selected = studentCohort == cohort,
                                onClick = { onStudentCohortChange(cohort) },
                                label = "${cohort.label} · ${cohort.gradeOn(todayForCohort)}학년",
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "학년은 3월 1일에 저절로 올라갑니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onPageVariantColor(),
                    )
                }
            }
                }
                SettingsPage.DISPLAY -> item {
            OneUiSectionTitle("테마·색")
            OneUiGroupColumn {
                AccentPickerRow(selectedArgb = accentArgb, onSelect = onAccentChange)
                OneUiDivider()
                PlanStore.themes.forEach { option ->
                    OneUiRadioRow(
                        selected = appTheme == option,
                        label = PlanStore.themeLabel(option),
                        onClick = { onAppThemeChange(option) },
                    )
                }
                OneUiDivider()
                BackgroundPhotoRows(hasBackgroundPhoto, onBackgroundChanged)
            }
            Spacer(Modifier.height(16.dp))
            OneUiSectionTitle("성능")
            OneUiGroupColumn {
                OneUiListItem(
                    title = "성능 모드",
                    subtitle = "카드·바의 흐림과 유리 효과를 끄고 단색으로 그립니다. 스크롤이 버벅이거나 배터리가 빨리 닳는 폰에 권장합니다.",
                    trailing = { OneUiSwitch(checked = PerformanceMode.enabled, onCheckedChange = { PerformanceMode.set(context, it) }) },
                    onClick = { PerformanceMode.set(context, !PerformanceMode.enabled) },
                )
                if (!PerformanceMode.enabled) {
                    OneUiDivider()
                    // 서리 유리 불투명도 — 카드·칩·버튼이 뒤 배경을 얼마나 비칠지.
                    Column(Modifier.padding(horizontal = OneUi.RowPadding, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("유리 불투명도", style = MaterialTheme.typography.bodyLarge)
                                Text("카드·칩·버튼이 뒤 배경을 비치는 정도", style = MaterialTheme.typography.bodySmall, color = onPageVariantColor())
                            }
                            Text("${(FrostOpacity.alpha * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(4.dp))
                        OneUiSlider(value = FrostOpacity.alpha, onValueChange = { FrostOpacity.set(context, it) }, valueRange = FrostOpacity.RANGE)
                        if (FrostOpacity.alpha != FrostOpacity.DEFAULT) {
                            OneUiTextButton(text = "기본값으로", onClick = { FrostOpacity.set(context, FrostOpacity.DEFAULT) }, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
                }
                // 개인화 — 하단 바·아이콘(결·두께·버튼 아이콘). 화면에는 테마·색·배경과 성능만 남깁니다.
                SettingsPage.PERSONALIZE -> item {
            OneUiSectionTitle("하단 바")
            OneUiGroupColumn {
                OneUiListItem(
                    title = "탭 이름 표시",
                    subtitle = "끄면 아이콘만 보이고 바가 조금 낮아집니다.",
                    trailing = { OneUiSwitch(checked = NavBarLabels.shown, onCheckedChange = { NavBarLabels.set(context, it) }) },
                    onClick = { NavBarLabels.set(context, !NavBarLabels.shown) },
                )
            }
            OneUiSectionTitle("아이콘 결")
            OneUiGroupColumn {
                IconStyle.entries.forEachIndexed { i, option ->
                    if (i > 0) OneUiDivider()
                    OneUiListItem(
                        title = if (option == IconStyle.MATERIAL) "${option.label} (기본)" else option.label,
                        leading = { OneUiRadio(IconStyleStore.style == option) },
                        trailing = { IconStylePreview(option, tint = onPageVariantColor(), selectedTint = MaterialTheme.colorScheme.onSurface) },
                        onClick = { IconStyleStore.set(context, option) },
                    )
                }
            }
            OneUiSectionTitle("아이콘 두께")
            OneUiGroupColumn {
                Column(Modifier.padding(horizontal = OneUi.RowPadding, vertical = 14.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconStyleStore.weights.forEach { (w, label) ->
                            OneUiChip(selected = IconStyleStore.weight == w, onClick = { IconStyleStore.setWeight(context, w) }, label = label)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconStylePreview(IconStyleStore.style, tint = onPageVariantColor(), selectedTint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(16.dp))
                        ButtonIconPreview(IconStyleStore.buttons, tint = onPageVariantColor())
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "선으로 그린 결과 바깥 아이콘 세트에 적용됩니다. 면으로 된 세트는 굵게만 바뀌고, 머티리얼·One UI 는 그대로입니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onPageVariantColor(),
                    )
                }
            }
            OneUiSectionTitle("버튼·전체 아이콘")
            OneUiGroupColumn {
                // 오른쪽 위 버튼 섬·툴바와 ⊞ 모든 기능 블록 — 하단 바와 다르게 고를 수 있습니다(직접 그린 결은 작은 아이콘이 없어 빠짐).
                val buttonOptions = listOf<IconStyle?>(null, IconStyle.MATERIAL, IconStyle.ONE_UI) + IconStyle.entries.filter { it.set != null }
                buttonOptions.forEachIndexed { i, option ->
                    if (i > 0) OneUiDivider()
                    OneUiListItem(
                        title = option?.label ?: "하단 바와 같게",
                        leading = { OneUiRadio(IconStyleStore.buttonStyle == option) },
                        trailing = { ButtonIconPreview(option ?: IconStyleStore.style, tint = onPageVariantColor()) },
                        onClick = { IconStyleStore.setButton(context, option) },
                    )
                }
            }
                }
                SettingsPage.WIDGET -> item {
            OneUiSectionTitle("위젯")
            OneUiGroupColumn {
                WidgetSettingsSection(
                    theme = widgetTheme,
                    accent = widgetAccent,
                    kindColors = widgetKindColors,
                    onKindColorChange = onWidgetKindColorChange,
                    onKindColorsReset = onWidgetKindColorsReset,
                    opacity = widgetOpacity,
                    onThemeChange = onWidgetThemeChange,
                    onAccentChange = onWidgetAccentChange,
                    onOpacityChange = onWidgetOpacityChange,
                )
                if (!exactAlarmGranted) {
                    OneUiDivider()
                    OneUiListItem(
                        title = "정확한 시각에 갱신",
                        subtitle = "수업·면학이 바뀌는 순간 위젯을 바로 갱신하려면 '알람 및 리마인더' 권한이 필요합니다. 탭해서 허용하세요.",
                        trailing = {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = onPageVariantColor(),
                            )
                        },
                        badgeDot = true,
                        onClick = { ExactAlarmPermission.openSettings(context) },
                    )
                }
            }
                }
                SettingsPage.NOTIFY -> {
                    item {
            OneUiSectionTitle("실시간 일정")
            // Now Bar(Android 16 실시간 업데이트) — 평일 아침시간~2타임, 주말 1~4타임 동안 지금 구간과 남은 시간.
            var liveOn by remember { mutableStateOf(LiveActivity.isEnabled(context)) }
            val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                LiveActivity.setEnabled(context, granted)
                liveOn = granted
                // 알림 권한을 전에 두 번 거절했으면 시스템이 창을 띄우지 않고 바로 거절을 돌려줍니다 — 스위치가 소리 없이
                // 되돌아가 "안 켜지는" 것처럼 보였습니다. 그럴 땐 앱 알림 설정을 열어 직접 허용하게 합니다.
                if (!granted) {
                    android.widget.Toast.makeText(context, "알림을 허용해야 Now Bar를 켤 수 있습니다", android.widget.Toast.LENGTH_LONG).show()
                    LiveActivity.openNotificationSettings(context)
                }
            }
            fun setLive(on: Boolean) {
                if (on && Build.VERSION.SDK_INT >= 33 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    return
                }
                LiveActivity.setEnabled(context, on)
                liveOn = on
            }
            // 켜져 있는데 시스템이 실시간 알림을 막고 있으면(알림 꺼짐 / Android 16 실시간 정보 거부) 안내 줄을 보여주고,
            // 누르면 이 앱의 알림 설정으로 보냅니다. 설정에서 돌아올 때(ON_RESUME) 다시 확인합니다.
            var liveBlocked by remember { mutableStateOf(LiveActivity.blockedReason(context)) }
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, liveOn) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) liveBlocked = LiveActivity.blockedReason(context)
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            OneUiGroupColumn {
                OneUiListItem(
                    title = "Now Bar에 지금 일정 표시",
                    subtitle = "평일은 8시부터 2타임(심면을 신청했으면 심면)까지, 주말은 12시부터 4타임까지 지금 일정과 남은 시간을 실시간으로",
                    trailing = { OneUiSwitch(checked = liveOn, onCheckedChange = { setLive(it) }) },
                    onClick = { setLive(!liveOn) },
                )
                // 막대 모양 — Android 16 의 진행 알림에서만 다릅니다(그 아래 버전은 시스템 기본 진행 막대 하나).
                if (liveOn && Build.VERSION.SDK_INT >= 36) {
                    var barStyle by remember { mutableStateOf(LiveActivity.barStyle(context)) }
                    OneUiDivider()
                    LiveBarStylePicker(selected = barStyle, onSelect = { barStyle = it; LiveActivity.setBarStyle(context, it) })
                }
                val reason = liveBlocked
                if (liveOn && reason != null) {
                    OneUiDivider()
                    OneUiListItem(
                        title = reason.title,
                        subtitle = reason.steps,
                        titleColor = MaterialTheme.colorScheme.error,
                        trailing = {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = onPageVariantColor(),
                            )
                        },
                        onClick = { reason.open(context) },
                    )
                }
            }
                    }
                    item {
            OneUiSectionTitle("데일리 브리핑")
            var briefNotify by remember { mutableStateOf(MorningBrief.notifyEnabled(context)) }
            OneUiGroupColumn {
                OneUiListItem(
                    title = "데일리 브리핑 알림",
                    subtitle = "평일 오전 7시, 주말 오전 8시 30분에 오늘 일정과 이번 주에 챙길 것(수행평가·시험·마감)을 알려 줍니다",
                    trailing = {
                        OneUiSwitch(checked = briefNotify, onCheckedChange = { on ->
                            MorningBrief.setNotifyEnabled(context, on)
                            briefNotify = on
                        })
                    },
                    onClick = {
                        MorningBrief.setNotifyEnabled(context, !briefNotify)
                        briefNotify = !briefNotify
                    },
                )
            }
                    }
                    item {
            OneUiSectionTitle("외출·외박")
            var outingNotify by remember { mutableStateOf(OutingNotifier.isEnabled(context)) }
            OneUiGroupColumn {
                OneUiListItem(
                    title = "승인·반려 알림",
                    subtitle = "신청한 외출·외박이 승인되거나 반려되면 알려 줍니다. 승인을 기다리는 신청이 있을 때만 5분마다 확인합니다",
                    trailing = {
                        OneUiSwitch(checked = outingNotify, onCheckedChange = { on ->
                            OutingNotifier.setEnabled(context, on)
                            outingNotify = on
                        })
                    },
                    onClick = {
                        OutingNotifier.setEnabled(context, !outingNotify)
                        outingNotify = !outingNotify
                    },
                )
            }
                    }
                    item {
            OneUiSectionTitle("게시판 새 글")
            // 게시판별 새 글 알림 — 켜진 게시판은 30분 주기 동기화 때 확인해 새 글만 알립니다.
            var boardNotify by remember { mutableStateOf(BoardNotifier.enabledCategories(context)) }
            OneUiGroupColumn {
                BoardCategory.entries.forEachIndexed { index, category ->
                    OneUiListItem(
                        title = category.label,
                        trailing = {
                            OneUiSwitch(
                                checked = category in boardNotify,
                                onCheckedChange = { on ->
                                    BoardNotifier.setEnabled(context, category, on)
                                    boardNotify = BoardNotifier.enabledCategories(context)
                                },
                            )
                        },
                        onClick = {
                            val on = category !in boardNotify
                            BoardNotifier.setEnabled(context, category, on)
                            boardNotify = BoardNotifier.enabledCategories(context)
                        },
                    )
                    if (index != BoardCategory.entries.lastIndex) OneUiDivider()
                }
            }
                    }
                }
                // 클래스룸 연결 — 예전엔 게시판 설정 안에 있었습니다.
                SettingsPage.CLASSROOM -> item {
                    OneUiSectionTitle("Google 클래스룸")
                    val classroomOn = ClassroomBridge.connected.value == true
                    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { ClassroomBridge.isConnected(context) } }
                    var disconnecting by remember { mutableStateOf(false) }
                    OneUiGroupColumn {
                        if (!ClassroomBridge.available) {
                            OneUiListItem(title = "이 빌드에서는 지원하지 않음", subtitle = "클래스룸 연결 웹 앱 주소가 들어 있는 빌드에서만 연결할 수 있습니다.")
                        } else if (classroomOn) {
                            val snap = ClassroomStore.snapshot.value
                            val stale = snap?.stale == true
                            OneUiListItem(
                                title = if (stale) "동기화가 멈췄습니다" else "연결됨",
                                subtitle = listOfNotNull(
                                    ClassroomBridge.email(context) ?: "학교 Google 계정",
                                    snap?.syncedLabel(),
                                    if (stale) "5분마다 받아야 하는데 ${ClassroomSnapshot.STALE_MS / 3_600_000}시간 넘게 새로 오지 않았습니다."
                                    else "5분마다 공지·과제를 받아 클래스룸 화면과 홈에, 과제 마감과 공지 속 일정을 학사일정에 보여 줍니다.",
                                ).joinToString(" · "),
                                titleColor = if (stale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            )
                            if (stale) {
                                OneUiDivider()
                                OneUiListItem(
                                    title = "다시 연결",
                                    subtitle = "다른 기기에서 연결하면서 이 기기가 목록에서 밀려났거나 15분 트리거가 사라진 경우입니다. 브라우저에서 '허용'을 다시 누르면 이어서 받습니다.",
                                    onClick = { if (!ClassroomBridge.beginSignIn(context)) toastText(context, "브라우저를 열 수 없습니다") },
                                )
                            }
                            OneUiDivider()
                            OneUiListItem(
                                title = if (disconnecting) "연결 해제 중" else "연결 해제",
                                subtitle = "이 기기의 클래스룸 내용과 중계 서버의 사본을 지웁니다. Google 쪽 권한은 Google 계정 › 보안 › 타사 앱에서 거둘 수 있습니다.",
                                titleColor = MaterialTheme.colorScheme.error,
                                onClick = {
                                    if (!disconnecting) scope.launch {
                                        disconnecting = true
                                        runCatching { ClassroomBridge.disconnect(context) }
                                        disconnecting = false
                                    }
                                },
                            )
                        } else {
                            OneUiListItem(
                                title = if (ClassroomBridge.pending.value) "연결 마저 하기" else "학교 계정으로 연결",
                                subtitle = "브라우저에서 학교 Google 계정으로 '허용'을 한 번 누르면 클래스룸 공지·과제를 읽어 옵니다(읽기만). 내용은 암호화되어 오고 이 기기에만 저장됩니다.",
                                onClick = { if (!ClassroomBridge.beginSignIn(context)) toastText(context, "브라우저를 열 수 없습니다") },
                            )
                        }
                    }
                }
                SettingsPage.BOARD -> item {
                    OneUiSectionTitle("AI 요약")
                    var aiOn by remember { mutableStateOf(PostSummarizer.isEnabled(context)) }
                    OneUiGroupColumn {
                        OneUiListItem(
                            title = "AI 요약 사용",
                            subtitle = "게시판 목록, 게시글, 새 글 알림에 생성형 AI가 만든 요약을 표시합니다. 끄면 게시글을 요약 서버로 보내지 않습니다.",
                            trailing = {
                                OneUiSwitch(
                                    checked = aiOn,
                                    onCheckedChange = { on ->
                                        PostSummarizer.setEnabled(context, on)
                                        aiOn = on
                                    },
                                )
                            },
                            onClick = {
                                PostSummarizer.setEnabled(context, !aiOn)
                                aiOn = !aiOn
                            },
                        )
                        OneUiDivider()
                        var briefAi by remember { mutableStateOf(MorningBrief.aiEnabled(context)) }
                        fun setBriefAi(on: Boolean) {
                            MorningBrief.setAiEnabled(context, on)
                            briefAi = on
                            scope.launch { MorningBrief.ensure(context) }
                        }
                        OneUiListItem(
                            title = "AI 데일리 브리핑",
                            subtitle = "오늘 수업 과목과 7일 안의 일정 제목·날짜를 요약 서버로 보내 브리핑을 만듭니다. 서버는 받은 일정을 저장하지 않습니다. 끄면 AI 없이 중요한 일정만 추립니다.",
                            trailing = { OneUiSwitch(checked = briefAi, onCheckedChange = { setBriefAi(it) }) },
                            onClick = { setBriefAi(!briefAi) },
                        )
                    }
                }
                SettingsPage.MEAL -> item {
            OneUiSectionTitle("급식")
            OneUiGroupColumn {
                Column(Modifier.padding(horizontal = OneUi.RowPadding, vertical = 14.dp)) {
                    Text("알레르기", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ALLERGY_LEGEND.forEach { (code, name) ->
                            OneUiChip(
                                selected = code in allergyCodes,
                                onClick = {
                                    onAllergyCodesChange(
                                        if (code in allergyCodes) allergyCodes - code
                                        else allergyCodes + code,
                                    )
                                },
                                label = name,
                            )
                        }
                    }
                }
            }
                }
                SettingsPage.DEV -> item { devContent?.invoke() }
                SettingsPage.ABOUT -> Unit
            }
        }
    }
    OneUiFullScreen(title = "설정", onDismiss = onDismiss, maxContentWidth = if (wide) 1400.dp else Adaptive.ReadingWidth) { toolbar ->
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalSettingsSelection provides widePage) {
                    rootList(toolbar, Modifier.width(420.dp).fillMaxHeight())
                }
                key(widePage) { pageList(widePage, toolbar, Modifier.weight(1f).fillMaxHeight(), true) }
            }
        } else {
            rootList(toolbar, Modifier.fillMaxSize())
        }
    }

    if (!wide) page?.let { current ->
        // 헤더 버튼으로 이 페이지를 바로 열었으면 닫을 때 설정 목록이 아니라 원래 탭으로 돌아갑니다.
        OneUiFullScreen(title = current.title, onDismiss = { if (current == initialPage) onDismiss() else page = null }) { toolbar ->
            pageList(current, toolbar, Modifier.fillMaxSize(), false)
        }
    }
}

/**
 * 배경 이미지 고르기·되돌리기 줄 — 설정의 화면 페이지와 첫 실행 투어가 함께 씁니다.
 */
@Composable
internal fun BackgroundPhotoRows(hasBackgroundPhoto: Boolean, onBackgroundChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 배경 사진 — 시스템 사진 선택기로 한 장 고르면 줄여서 앱 안에 저장합니다.
    // 고른 뒤에는 자르기 화면에서 위치·크기를 맞추고 저장합니다 (EXIF 회전도 여기서 바로잡음).
    var cropSource by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val pickBackground = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch { cropSource = PageBackgroundStore.load(context, uri) }
        }
    }
    cropSource?.let { source ->
        BackgroundCropDialog(
            bitmap = source,
            onDismiss = { cropSource = null },
            onApply = { cropped ->
                cropSource = null
                scope.launch {
                    if (PageBackgroundStore.saveBitmap(context, cropped)) onBackgroundChanged()
                }
            },
        )
    }
    OneUiListItem(
        title = "배경 이미지",
        subtitle = if (hasBackgroundPhoto) "사진" else "기본",
        trailing = {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = onPageVariantColor(),
            )
        },
        onClick = {
            pickBackground.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
    )
    if (hasBackgroundPhoto) {
        // 사진 밝기·채도 — 움직이는 대로 바로 화면에 반영되고 저장됩니다(사진 파일은 그대로).
        @Composable
        fun AdjustRow(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
            Column(Modifier.padding(horizontal = OneUi.RowPadding, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.weight(1f))
                    Text(valueText, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(4.dp))
                OneUiSlider(value = value, onValueChange = onChange, valueRange = range)
            }
        }
        fun signedPercent(v: Float): String = (v * 100).roundToInt().let { if (it > 0) "+$it%" else "$it%" }
        OneUiDivider()
        AdjustRow("밝기", signedPercent(PageBackgroundAdjust.brightness), PageBackgroundAdjust.brightness, -0.4f..0.4f) {
            PageBackgroundAdjust.set(context, brightness = (it * 50).roundToInt() / 50f)
        }
        // 채도도 밝기처럼 원래 색 대비 ±% 로 (100% → 0%, 90% → -10%).
        AdjustRow("채도", signedPercent(PageBackgroundAdjust.saturation - 1f), PageBackgroundAdjust.saturation, 0f..1.6f) {
            PageBackgroundAdjust.set(context, saturation = (it * 50).roundToInt() / 50f)
        }
        if (!PageBackgroundAdjust.isDefault) {
            OneUiDivider()
            OneUiListItem(title = "밝기·채도 기본값으로", onClick = { PageBackgroundAdjust.reset(context) })
        }
        OneUiDivider()
        OneUiListItem(
            title = "기본 배경으로 되돌리기",
            onClick = {
                PageBackgroundStore.clear(context)
                onBackgroundChanged()
            },
        )
    }
}

/**
 * 설정 첫 화면의 분류 — 세부 화면 제목, 아이콘, 아이콘 원 색.
 * 색은 One UI 9 설정 앱 아이콘에서 그대로 따왔습니다(계정 파랑, 디스플레이 연두, 테마 분홍, 알림 주황,
 * 보안·소리 보라, 유용한 기능 노랑, 폰 정보 회보라).
 */
/**
 * 설정 분류. [newIn] 은 그 분류에 새 설정이 들어간 버전 — 그보다 옛 버전에서 업데이트한 사람에게만 분류 줄에 점이 뜨고,
 * 한 번 열면 사라집니다. 새 설정을 넣을 때 그 분류의 [newIn] 을 그 버전으로 바꿉니다(처음 설치는 점 없음).
 */
private enum class SettingsPage(val title: String, val icon: Int?, val tint: Color, val newIn: String? = null) {
    ACCOUNT("계정·기수", R.drawable.ic_settings_person, Color(0xFF387AFF)),
    DISPLAY("화면", R.drawable.ic_settings_display, Color(0xFFA4D925)),
    PERSONALIZE("개인화", R.drawable.ic_settings_personalize, Color(0xFF14A8B8)),
    WIDGET("위젯", R.drawable.ic_widgets, Color(0xFFEC5881)),
    NOTIFY("알림", null, Color(0xFFE65B17), newIn = "15.0"),
    BOARD("게시판", R.drawable.ic_settings_book, Color(0xFF715AFF)),
    CLASSROOM("클래스룸", R.drawable.ic_school, Color(0xFF2FB67C)),
    MEAL("급식", R.drawable.ic_settings_meal, Color(0xFFFDBE4E)),
    ABOUT("정보", R.drawable.ic_settings_info, Color(0xFF6868A3)),
    /** 디버그 빌드 전용 — 예전 하단 바의 Dev 탭. */
    DEV("개발자", null, Color(0xFF5F6B7A)),
}

/** One UI 설정처럼 색 원 안에 지름의 절반보다 조금 큰 흰 아이콘. */
private val SettingsIconCircle = 29.dp
private val SettingsIconGlyph = 16.dp

/** 아이콘 원 + 여백만큼 구분선을 들여 글자와 맞춥니다. */
private val SettingsCategoryIndent = OneUi.RowPadding + SettingsIconCircle + 16.dp

/** 설정 첫 화면의 한 줄 — 색 원 안의 아이콘, 분류 이름, 지금 상태 한 줄, 오른쪽 화살표. */
@Composable
private fun SettingsCategoryRow(
    page: SettingsPage,
    summary: String,
    onClick: () -> Unit,
    title: String = page.title,
    badgeDot: Boolean = false,
) {
    // 큰 화면 두 칸에서 오른쪽에 열린 분류는 옅은 강조색 바탕.
    val selected = LocalSettingsSelection.current == page
    val context = LocalContext.current
    val newSetting = NewSettingDots.isNew(page.name, page.newIn)
    Box(Modifier.background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)) {
    OneUiListItem(
        title = title,
        subtitle = summary,
        badgeDot = badgeDot || newSetting,
        leadingSize = SettingsIconCircle,
        leading = {
            Box(
                Modifier
                    .size(SettingsIconCircle)
                    .clip(CircleShape)
                    .background(page.tint),
                contentAlignment = Alignment.Center,
            ) {
                val iconModifier = Modifier.size(SettingsIconGlyph)
                if (page.icon != null) {
                    Icon(painterResource(page.icon), contentDescription = null, tint = Color.White, modifier = iconModifier)
                } else if (page == SettingsPage.DEV) {
                    Icon(Icons.Outlined.Build, contentDescription = null, tint = Color.White, modifier = iconModifier)
                } else {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White, modifier = Modifier.size(SettingsIconGlyph + 2.dp))
                }
            }
        },
        trailing = {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = onPageVariantColor(),
            )
        },
        onClick = { if (newSetting) NewSettingDots.open(context, page.name, page.newIn); onClick() },
    )
    }
}

private val LocalSettingsSelection = androidx.compose.runtime.compositionLocalOf<SettingsPage?> { null }

/** "알레르기 새우 외 2개" / "알레르기 표시 안 함" */
private fun allergySummary(codes: Set<Int>): String {
    val names = ALLERGY_LEGEND.filterKeys { it in codes }.values.toList()
    return when (names.size) {
        0 -> "알레르기 표시 안 함"
        1 -> "알레르기 ${names[0]}"
        else -> "알레르기 ${names[0]} 외 ${names.size - 1}개"
    }
}

/**
 * 하단 내비게이션 — 화면 가장자리와 여백을 두고 뜬 알약 모양 바. 선택된 탭의 아이콘만
 * 바 위로 살짝 올라온 동그란 배지로 떠오르고, 나머지는 옅은 색 아이콘+라벨로 가라앉습니다.
 */
/** 큰 화면 콘텐츠 폭 — 목록·글은 읽기 폭(갤럭시 탭 설정 오른쪽 칸 정도), 홈·시간표는 넓게, 가장자리 여백은 최소 24dp. */
private val LargeReadingWidth = 760.dp
private val LargeGridWidth = 1320.dp
private val LargeSideMin = 24.dp
/** 큰 화면 신청·내역 왼쪽 칸(서비스 카드) 폭. */
private val ApplyListWidth = 440.dp

/** 헤더 버튼 섬의 버튼 크기와 섬 안쪽 여백(OneUiActionPill 의 Row 패딩) — 큰 제목이 섬 앞에 들어가는지 재는 데 씁니다. */
private val IslandButton = 38.dp
private val IslandButtonCompact = 34.dp
private val IslandPadding = 4.dp

/**
 * 섬의 새로고침 아이콘 — 당긴 만큼 섬 맨 왼쪽 자리에서 화면 정중앙으로 내려오고, 새로고침 중에는 거기서 돌다가 끝나면 섬으로
 * 올라갑니다. [travel] 은 람다: 당기는 동안 프레임마다 바뀌는 값을 이 작은 컴포저블과 그리기 람다 안에서만 읽습니다
 * (예전엔 메인 화면 최상위에서 읽어 당길 때마다 화면 전체가 다시 구성됐습니다).
 */
@Composable
private fun RefreshTravelIcon(travel: () -> Float, origin: Offset, isRefreshing: Boolean, headerExtra: Dp) {
    val visible by remember { derivedStateOf { travel() > 0.005f } }
    if (!visible) return
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.getTop(density)
    // 섬이 새로고침을 화면 가운데에 두므로 제자리에서 곧게 — 좁은 폰에서 섬이 물러났어도 비스듬히 내려오지 않게 같은 x.
    val targetY = statusTop + with(density) { (OneUiCompactBarHeight + headerExtra + 28.dp).toPx() }
    val spin by rememberInfiniteTransition(label = "refreshSpin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "refreshSpinAngle",
    )
    val halfPx = with(density) { 20.dp.toPx() }
    val pill = MaterialTheme.colorScheme.floatingPill
    val onSurface = MaterialTheme.colorScheme.onSurface
    // 유리판이 아직 없을 땐(막 당기기 시작) 사진 위에 바로 놓이므로 사진 밝기 색, 유리가 차오르면 테마색으로.
    val onPage = LocalOnPageColor.current ?: onSurface
    val glassAlpha by remember { derivedStateOf { travel() } }
    val iconTint by remember { derivedStateOf { lerp(onPage, onSurface, travel().coerceIn(0f, 1f)) } }
    Box(
        modifier = Modifier
            .graphicsLayer {
                val t = travel()
                translationX = origin.x - halfPx
                translationY = origin.y + (targetY - origin.y) * t - halfPx
            }
            .size(40.dp)
            .oneUiGlassSurface(CircleShape, alpha = glassAlpha, container = pill),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AppIcons.Refresh,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.graphicsLayer { rotationZ = if (isRefreshing) spin else travel() * 300f },
        )
    }
}

/** '지금' 카드가 쓰는 파생값 묶음 — [HiHanaEvoAppContent] 가 블록 목록·시각이 바뀔 때만 다시 계산합니다. */
/**
 * 내용이 같으면 이전 인스턴스를 그대로 돌려줍니다 — 리스트처럼 Compose 가 내용으로 비교하지 않는 값을 넘길 때, 새로 계산했지만
 * 같은 내용이면 받는 컴포저블이 다시 구성되지 않고 건너뛰게.
 */
@Composable
internal fun <T> sameIfEqual(value: T): T {
    val last = remember { arrayOfNulls<Any?>(1) }
    if (last[0] != value) last[0] = value
    @Suppress("UNCHECKED_CAST")
    return last[0] as T
}

private data class NowDerived(
    val currentBlock: Block?,
    val nextBlock: Block?,
    val upcomingGroups: List<UpcomingGroup>,
    val remainingMinutes: Long?,
    val blockProgress: Float?,
)

/** 하단 바 자체 높이와 화면 가장자리 여백 — 콘텐츠 하단 여백 계산에 씁니다. 시각 값은 바꾸지 않습니다. */
/** 하단 바 높이 — 탭 이름을 보이면 64dp, 아이콘만이면 56dp. */
private val AppNavBarHeight: Dp
    @Composable get() = if (NavBarLabels.shown) 64.dp else 56.dp
private val AppNavBarMargin = 10.dp
private val EVO_NAV_LABELS = listOf("홈", "타임라인", "전체")
private val EVO_NAV_ACTIONS = setOf(2)
/** 홈 ↔ 타임라인 넘김 — 튕김 없이 붙는 스프링. */
private val AxisSwipeSpring = spring<Float>(dampingRatio = 1f, stiffness = 500f)
/** 타임라인에서 ⊞ 쪽으로 더 밀 수 있는 거리(칸 단위) — 그 절반을 넘으면 모든 기능이 열립니다. */
private const val AxisPanelReach = 0.4f

@Composable
internal fun AppNavBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** 화면을 옆으로 넘기는 중이면 캡슐이 있을 자리(칸 단위) — 람다인 이유: 프레임마다 바뀌는 값을 구성에서 읽지 않으려고. */
    follow: () -> Float? = { null },
    /** 놓여 있을 때도 캡슐 렌즈 굴절을 켤지 — 앱에서는 끌 때만, 투어의 리퀴드 글래스 시연에서만 켭니다. */
    lensAtRest: Boolean = false,
    /** 아이콘 결 — 기본은 설정에서 고른 결. */
    iconStyle: IconStyle = IconStyleStore.style,
) {
    // 시스템 설정이 아니라 앱에 적용된 테마를 따라야, 앱을 라이트로 고정했을 때 바만 어둡게 남지 않습니다.
    val isDark = MaterialTheme.colorScheme.isDark
    val barColor = if (isDark) Color(0xFF1C1C1E).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.85f)
    val selectedCapsuleColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.07f)
    val activeTint = if (isDark) Color.White else Color(0xFF1A1A1C)
    val inactiveTint = if (isDark) Color(0xFFA3A3AD) else Color(0xFF8E8E93)

    // 세 칸 [홈 · 타임라인 · ⊞]. ⊞ 는 고르는 칸이 아니라 '모든 기능'을 여는 단추 — 캡슐이 가지 않고 보던 칸에 머뭅니다.
    val labels = EVO_NAV_LABELS
    val count = labels.size
    val actionItems = EVO_NAV_ACTIONS
    // 칸이 셋뿐이라 화면 폭을 채우지 않는 작은 알약으로(One UI 디자인 킷의 인앱 내비게이션처럼, 이름을 켜면 글자 폭만큼 넓게).
    val cell = if (NavBarLabels.shown) 84.dp else 68.dp

    // 선택 캡슐은 항목들 뒤에 따로 두고, 탭하거나 옆으로 끌면 그 자리로 미끄러집니다 (삼성 헬스와 같은 동작).
    // dragIndex 는 끄는 동안의 실수 위치(칸 단위) — 끌기 시작할 땐 지금 자리에서 출발해 손가락 이동량만큼만 따라오고,
    // 놓으면 가장 가까운 칸으로 스프링 스냅합니다.
    var dragIndex by remember { mutableStateOf<Float?>(null) }
    var pendingIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selected) {
        if (pendingIndex != null && pendingIndex == selected) {
            pendingIndex = null
            dragIndex = null
        }
    }
    val dragging = dragIndex != null && pendingIndex == null
    // pointerInput 람다는 처음 시작할 때의 값을 붙잡고 있어서, 최신 selected/onSelect 를 여기로 받아 씁니다.
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    // 캡슐 위치는 Animatable — 목표(끌기 위치·고른 탭)는 snapshotFlow 로 구성 밖에서 지켜봅니다.
    val capsule = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(Unit) {
        var job: Job? = null
        snapshotFlow {
            val drag = dragIndex
            val swipe = follow()
            val target = drag ?: swipe ?: currentSelected.toFloat()
            // 손가락이 값 자체인 동안(바 위에서 끌기·화면 넘기기)은 바로 그 자리로, 놓은 뒤(칸으로 스냅·탭)만 스프링.
            Triple(target, (drag != null && pendingIndex == null) || swipe != null, drag != null)
        }
            .collect { (target, direct, released) ->
                job?.cancel()
                if (direct) {
                    // 프레임마다 새 스프링을 시작하면 애니메이션의 첫 프레임은 시작 시각만 잡고 움직이지 않아, 손을 뗄 때까지
                    // 캡슐이 제자리였습니다(스프링이 매 프레임 다시 시작). 손가락을 따라갈 땐 애니메이션 없이 값만 옮깁니다.
                    capsule.snapTo(target)
                } else {
                    job = launch {
                        capsule.animateTo(target, if (released) spring(dampingRatio = 1f, stiffness = 1600f) else spring(dampingRatio = 0.78f, stiffness = 260f))
                    }
                }
            }
    }
    // 끄는 동안 액체 유리 방울처럼 살짝 늘어나고, 굴절·림 하이라이트가 세집니다. 시작/끝 모두 부드러운 스프링.
    val liquid by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 220f),
        label = "navLiquid",
    )
    val stretchX = 1f + 0.05f * liquid
    val squashY = 1f - 0.03f * liquid

    // 액체 유리 — 바는 뒤 화면을 크게 흐린 서리 유리, 선택 캡슐은 살짝만 흐린 뒤 화면을 AGSL 렌즈로 굴절·확대해 그립니다
    // (liquidGL 의 refraction/bevel/frost/specular). 뒤 화면은 Haze 가 가져오고, 그 위에 렌즈 셰이더를 얹습니다.
    val hazeState = LocalHazeState.current
    val lensShader = remember { LiquidLens.create() }
    // 성능 모드는 캡슐 렌즈·바 흐림을 끄고 반투명 단색 바로.
    val liquidEnabled = lensShader != null && hazeState != null && !PerformanceMode.enabled
    val light = LocalLiquidLight.current
    val density = LocalDensity.current
    val barShape = RoundedCornerShape(32.dp)
    val frostStyle = liquidFrostStyle(isDark)
    // 캡슐 속 뒤 화면 — 바와 같은 흐림에 살짝 더 밝은 틴트.
    val capsuleFrostStyle = HazeStyle(
        backgroundColor = if (isDark) Color(0xFF101214) else Color(0xFFF4F5F7),
        tints = listOf(HazeTint(Color.White.copy(alpha = if (isDark) 0.03f else 0.10f))),
        blurRadius = 26.dp,
        noiseFactor = 0.04f,
    )

    Surface(
        shape = barShape,
        color = Color.Transparent,
        shadowElevation = 10.dp,
        modifier = modifier
            // 칸 수만큼의 폭 = 칸 × 수 + 안쪽 여백(6 × 2) + 바깥 여백(20 × 2).
            .width(cell * count + 12.dp + 40.dp)
            // 3버튼 내비게이션에서는 시스템 바가 48dp 가까이 되므로, 그 위로 올려야 바가 잘리지 않습니다.
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = AppNavBarMargin)
            .height(AppNavBarHeight),
    ) {
        // 서리 유리 바탕은 아이콘 Row 의 형제로 둡니다 — Row(haze 소스)가 바 효과의 자식이면 Haze 가 재귀를 피하려
        // 블러를 끄고 반투명 틴트만 그려, 바 뒤 글자가 선명하게 비쳤습니다.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(barShape)
                .then(
                    if (hazeState != null && !PerformanceMode.enabled) Modifier.hazeEffect(hazeState, frostStyle) { inputScale = HazeInputScale.Auto }
                    else Modifier.background(barColor.copy(alpha = 0.96f)),
                )
                .drawWithContent {
                    drawContent()
                    // 위쪽이 밝은 얇은 유리 테두리.
                    val strokePx = with(density) { 1.dp.toPx() }
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.22f else 0.95f),
                                Color.White.copy(alpha = if (isDark) 0.04f else 0.3f),
                            ),
                        ),
                        cornerRadius = CornerRadius(with(density) { 32.dp.toPx() }),
                        style = Stroke(strokePx),
                        topLeft = Offset(strokePx / 2f, strokePx / 2f),
                        size = Size(size.width - strokePx, size.height - strokePx),
                    )
                },
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            val cellWidth = maxWidth / count
            val cellWidthPx = with(density) { cellWidth.toPx() }
            // 반지름이 칸 높이의 절반을 넘으면 모서리 호가 겹쳐 양끝에 첨점이 생깁니다 — 절반으로 묶습니다.
            val capsuleRadius = minOf(26.dp, maxHeight / 2)
            val capsuleRadiusPx = with(density) { capsuleRadius.toPx() }
            val capsuleShape = RoundedCornerShape(capsuleRadius)

            // 선택 캡슐 — 삼성 헬스처럼 바를 4등분한 칸 하나 폭. 셰이더가 있으면 렌즈, 없으면 반투명 틴트.
            // 렌즈는 가장자리에서 캡슐 바깥의 화면을 끌어와 보여주므로, 상자를 사방 margin 만큼 키워 뒤 화면을 더 넓게
            // 받고 실제 캡슐 모양은 셰이더 안에서 잘라냅니다 (안 그러면 가장자리가 검게 비었습니다).
            // margin 은 셰이더 최대 굴절 거리(짧은 반지름 × 0.75 × 1.25 × 1.18 ≈ 28dp)보다 커야 합니다.
            val lensMargin = if (liquidEnabled) 30.dp else 0.dp
            val lensMarginPx = with(density) { lensMargin.toPx() }
            // 탭 아이콘·글자 4칸 — 실제 Row(터치 받음)와 캡슐 속 복사본(터치 없음)이 같은 내용을 씁니다.
            val navItems: @Composable RowScope.(clickable: Boolean) -> Unit = { clickableItems ->
                labels.indices.forEach { index ->
                    val isSelected = index == selected
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(capsuleShape)
                            .then(
                                if (clickableItems) Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelect(index) },
                                ) else Modifier,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        // 기본은 아이콘만(캡슐이 어느 탭인지 알려 줌), 설정 → 개인화에서 이름을 켤 수 있습니다.
                        if (NavBarLabels.shown) {
                            TabIconFor(EVO_NAV_SLOTS[index], iconStyle, if (isSelected) activeTint else inactiveTint, isSelected)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                labels[index],
                                style = MaterialTheme.typography.labelSmall.cappedFontScale(),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) activeTint else inactiveTint,
                            )
                        } else {
                            Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                                TabIconFor(EVO_NAV_SLOTS[index], iconStyle, if (isSelected) activeTint else inactiveTint, isSelected)
                            }
                        }
                    }
                }
            }
            val itemsW = with(density) { maxWidth.roundToPx() }
            val itemsH = with(density) { maxHeight.roundToPx() }
            val capsule: @Composable () -> Unit = {
                // 1) 캡슐 서리 유리 — 바와 같은 결의 블러. 렌즈 셰이더 레이어와 분리해 따로 그립니다: 셰이더 레이어 안(자식이든
                //    같은 노드든)에 블러를 두면 삼성 기기에서 캡슐을 끌었다 놓은 뒤 블러가 사라져 뒤 본문이 선명하게 비쳤습니다.
                if (liquidEnabled && hazeState != null) {
                    Box(
                        Modifier
                            .offset { IntOffset((capsule.value * cellWidthPx).roundToInt(), 0) }
                            .width(cellWidth)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = stretchX
                                scaleY = squashY
                                clip = true
                                shape = capsuleShape
                            }
                            .hazeEffect(hazeState, capsuleFrostStyle) { inputScale = HazeInputScale.Auto },
                    )
                }
                // 2) 렌즈 — 탭 아이콘·글자 복사본만 굴절합니다 (나머지는 투명해 아래 서리가 비침).
                Box(
                    modifier = Modifier
                        // 세로는 requiredHeight 가 부모 높이를 넘어 자동으로 가운데 정렬되므로(위아래로 margin 씩 삐져나감) 옮기지 않습니다.
                        .offset { IntOffset((capsule.value * cellWidthPx - lensMarginPx).roundToInt(), 0) }
                        // 부모 제약보다 커야 하므로 required 크기로 (height 는 부모 최대 높이에 눌려 절반만 보였습니다).
                        .requiredWidth(cellWidth + lensMargin * 2)
                        .requiredHeight(maxHeight + lensMargin * 2)
                        .graphicsLayer {
                            scaleX = stretchX
                            scaleY = squashY
                            if (!liquidEnabled) {
                                clip = true
                                shape = capsuleShape
                            }
                            if (liquidEnabled && lensShader != null) {
                                lensShader.setFloatUniform(
                                    "rect",
                                    lensMarginPx, lensMarginPx, size.width - lensMarginPx, size.height - lensMarginPx,
                                )
                                lensShader.setFloatUniform("radius", capsuleRadiusPx)
                                // 놓여 있을 땐 0(굴절 없음), 끌 때만 1로 — 스프링으로 부드럽게.
                                lensShader.setFloatUniform("strength", if (lensAtRest) maxOf(liquid, 0.85f) else liquid)
                                lensShader.setFloatUniform("lightDir", light.x, light.y)
                                lensShader.setFloatUniform("time", light.time)
                                lensShader.setFloatUniform("tint", 1f, 1f, 1f)
                                lensShader.setFloatUniform("tintAlpha", if (isDark) 0.03f else 0.08f)
                                lensShader.setFloatUniform("dir", 1f)
                                lensShader.setFloatUniform("rainbow", 0f)
                                renderEffect = RenderEffect
                                    .createRuntimeShaderEffect(lensShader, "content")
                                    .asComposeRenderEffect()
                            }
                        }
                        .then(if (liquidEnabled) Modifier else Modifier.background(selectedCapsuleColor)),
                ) {
                    if (liquidEnabled && hazeState != null) {
                        // 그 위에 탭 아이콘·글자를 한 번 더 — 아래 Row 와 같은 자리에 겹치게 놓아 렌즈가 굴절합니다.
                        // (Row 를 haze 소스로 등록해 가져오는 방식은 첫 프레임에 비거나 뒤 화면이 새어 나와 버렸습니다.)
                        Box(
                            Modifier.layout { measurable, constraints ->
                                val placeable = measurable.measure(Constraints.fixed(itemsW, itemsH))
                                layout(constraints.maxWidth, constraints.maxHeight) {
                                    placeable.place(
                                        (lensMarginPx - capsule.value * cellWidthPx).roundToInt(),
                                        lensMarginPx.roundToInt(),
                                    )
                                }
                            },
                        ) {
                            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) { navItems(false) }
                        }
                    }
                }
            }
            // 렌즈일 때는 아이콘·글자 Row 를 캡슐 "아래"에 그리고, 캡슐 안의 복사본이 렌즈에 굴절되어 보입니다
            // (iOS 탭 바처럼 캡슐 가장자리에서 글자가 휘어짐). 셰이더가 없으면 예전처럼 캡슐 위에 Row 를 올립니다.
            // 터치는 어느 쪽이든 Row 가 받습니다.
            if (!liquidEnabled) capsule()
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(count) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragIndex = currentSelected.toFloat() },
                            onDragEnd = {
                                val target = dragIndex?.roundToInt()?.coerceIn(0, count - 1)
                                if (target == null || target == currentSelected) {
                                    dragIndex = null
                                } else if (target in actionItems) {
                                    // 동작 칸에 놓으면 동작만 하고, 캡슐은 보던 칸으로 돌아갑니다.
                                    dragIndex = null
                                    currentOnSelect(target)
                                } else {
                                    // selected 가 바뀔 때까지 캡슐을 놓은 칸에 붙잡아 둡니다 — 바로 null 로 두면 한 프레임
                                    // 동안 이전 selected 로 되돌아가는 목표가 잡혀 캡슐이 떨렸습니다.
                                    dragIndex = target.toFloat()
                                    pendingIndex = target
                                    currentOnSelect(target)
                                }
                            },
                            onDragCancel = { dragIndex = null },
                            onHorizontalDrag = { change, dx ->
                                change.consume()
                                dragIndex = ((dragIndex ?: currentSelected.toFloat()) + dx / cellWidthPx).coerceIn(0f, (count - 1).toFloat())
                            },
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navItems(true)
            }
            if (liquidEnabled) capsule()
        }
    }
}

/** 하단 바 탭 순서 — 홈 · 신청·내역 · 급식 · 게시판 · 일정 (디버그 빌드는 끝에 Dev). */
object TabIndex {
    const val HOME = 0
    const val APPLY = 1
    const val MEAL = 2
    const val BOARD = 3
    const val CLASSROOM = 4
    const val SCHEDULE = 5
    const val DEV = 6
    val titles = listOf("홈", "신청·내역", "급식", "게시판", "클래스룸", "일정")
}


/** 하단 섬 바·패널의 탭 아이콘 — 설정 → 개인화의 '아이콘 결'(기본 머티리얼)로. 고른 탭은 결마다 채움·색·판으로 구분합니다. */
@Composable
internal fun NavIcon(index: Int, tint: Color, selected: Boolean = false) {
    if (index > TabIndex.SCHEDULE) {
        Icon(Icons.Outlined.Build, contentDescription = "Dev", tint = tint)
        return
    }
    TabIconFor(index, IconStyleStore.style, tint, selected)
}

/** 급식 탭 — 끼니별 식단과 사진을 카드로, 주간 보기에서는 7일을 각각 조회합니다. */
@Composable
private fun MealTab(
    dayMeals: DayMeals?,
    neisInfo: Map<String, NeisMealInfo>,
    isLoading: Boolean,
    allergyCodes: Set<Int>,
    weekMode: Boolean,
    onToggleWeek: () -> Unit,
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    availableDays: Set<String>,
    onSelectDate: (LocalDate) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
    /** 큰 화면에서 카드가 충분히 넓으면 메뉴 | 영양·원산지를 나란히. */
    sideBySideMeals: Boolean = false,
    /** 바뀌면 맨 위로 — 탭에 다시 들어올 때. */
    resetTick: Int = 0,
    /** 열 때 이 끼니로 — 홈 급식 칸이 보여 주던 끼니(저녁 칸을 눌렀는데 아침부터 보이지 않게), 타임라인에서 누른 끼니. */
    focusMeal: Meal? = null,
    /** 바뀔 때마다 [focusMeal] 로 다시 — 타임라인에서 끼니를 누를 때마다 올라갑니다(0 은 처음 열 때 한 번만). */
    focusTick: Int = 0,
    /** 타임라인에서 고른 끼니로 옮긴 뒤 — 고른 끼니를 지워, 나중에 급식을 그냥 열 때 그 끼니로 다시 가지 않게. */
    onFocused: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    LaunchedEffect(resetTick) { listState.scrollToItem(0) }
    val items = dayMeals?.items.orEmpty()
    val photos = dayMeals?.photos.orEmpty()
    val present = Meal.entries.filter { items[it.key].orEmpty().isNotEmpty() }
    // 식단이 늦게 와도 한 번만 — 그 뒤엔 사용자가 스크롤한 자리를 지킵니다. 타임라인에서 끼니를 누를 때마다([focusTick]) 다시.
    // 예전엔 처음 한 번만, 그것도 첫 끼니(아침)면 움직이지 않아, 저녁에 스크롤해 둔 채로 아침을 눌러 오면 저녁에 머물렀습니다.
    var focusedTick by remember { mutableStateOf(-1) }
    LaunchedEffect(focusMeal, focusTick, present.isNotEmpty(), weekMode) {
        val at = present.indexOf(focusMeal)
        if (focusedTick == focusTick || at < 0) return@LaunchedEffect
        if (at > 0) listState.scrollToItem(1 + (if (weekMode) 1 else 0) + at)
        else if (focusTick > 0) listState.scrollToItem(0)
        focusedTick = focusTick
        if (focusTick > 0) onFocused()
    }

    LazyColumn(state = listState, modifier = modifier, contentPadding = contentPadding) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 일간·주간 전환은 헤더 버튼(달력)으로 옮겼습니다 — 여기엔 불러오는 중 표시만.
                Spacer(Modifier.weight(1f))
                if (isLoading) {
                    OneUiLoading(size = 18.dp, stroke = 2.dp)
                }
            }
        }

        if (weekMode) {
            item {
                OneUiChipStrip(Modifier.padding(vertical = 8.dp)) {
                    weekDates.forEach { date ->
                        val hasData = PlanStore.dayKey(date) in availableDays
                        // 식단이 없는 날은 점(" ·")을 붙이는 대신 칩을 옅게 — 점이 글자 뒤에 남은 것처럼 보였습니다.
                        OneUiChip(
                            selected = date == selectedDate,
                            onClick = { onSelectDate(date) },
                            label = shortMealDate(date),
                            modifier = Modifier.alpha(if (hasData) 1f else 0.5f),
                        )
                    }
                }
            }
        }

        when {
            present.isEmpty() && isLoading -> item {
                Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                    OneUiLoading(size = 28.dp, stroke = 3.dp)
                }
            }

            present.isEmpty() -> item {
                Text(
                    if (weekMode) "${shortMealDate(selectedDate)} 식단이 없습니다" else "등록된 식단이 없습니다",
                    style = MaterialTheme.typography.bodyLarge,
                    // 카드 밖, 배경 위에 바로 놓이는 글자 — 사진 배경이면 사진 밝기에 맞춘 색.
                    color = onPageVariantColor(),
                    modifier = Modifier.padding(vertical = 32.dp),
                )
            }

            else -> items(present) { meal ->
                MealCard(
                    meal = meal,
                    items = items[meal.key].orEmpty(),
                    photoFile = photos[meal.key],
                    allergyCodes = allergyCodes,
                    info = neisInfo[meal.key],
                    sideBySide = sideBySideMeals,
                )
            }
        }
    }
}

private fun shortMealDate(date: LocalDate): String {
    val dow = date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.KOREAN)
    return "${date.dayOfMonth} $dow"
}

/** 서버 썸네일을 OkHttp 로 받아 [BitmapFactory] 로 디코드합니다 (Coil 미사용). */
private object MealPhotoLoader {
    const val UA =
        "Mozilla/5.0 (Linux; Android 16; SM-S938N) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}

/** 여러 후보 URL 을 순서대로 받아 처음 성공한 비트맵을 돌려줍니다 — 원본 404 시 썸네일로 폴백합니다. */
private suspend fun loadRemoteBitmap(urls: List<String>): ImageBitmap? {
    for (url in urls) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url).header("User-Agent", MealPhotoLoader.UA).build()
                MealPhotoLoader.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrNull()
        }
        if (loaded != null) return loaded.asImageBitmap()
    }
    return null
}

@Composable
internal fun RemoteThumbnail(urls: List<String>, modifier: Modifier = Modifier) {
    var bitmap by remember(urls) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(urls) {
        bitmap = loadRemoteBitmap(urls)
    }
    bitmap?.let {
        Image(
            bitmap = it,
            contentDescription = "급식 사진",
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

/** 급식 사진 전체화면 뷰어 — 검은 배경, 바깥 탭/닫기 버튼으로 닫고 핀치 줌을 지원합니다. */
@Composable
private fun MealPhotoViewer(urls: List<String>, onDismiss: () -> Unit) {
    var bitmap by remember(urls) { mutableStateOf<ImageBitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(urls) { bitmap = loadRemoteBitmap(urls) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            val loaded = bitmap
            if (loaded == null) {
                CircularProgressIndicator(color = Color.White)
            } else {
                Image(
                    bitmap = loaded,
                    contentDescription = "급식 사진",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                        // 이미지 위 탭은 부모의 닫기를 막고, 핀치/드래그로 확대·이동합니다.
                        .pointerInput(Unit) { detectTapGestures { } }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                offset = if (scale > 1f) offset + pan else Offset.Zero
                            }
                        },
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
            ) {
                Icon(Icons.Default.Close, contentDescription = "닫기", tint = Color.White)
            }
        }
    }
}

/**
 * 메뉴 항목마다 그 항목에 붙은 코드(또는 이름 키워드)로 경고를 답니다.
 */
@Composable
internal fun MealCard(
    meal: Meal,
    items: List<MealItem>,
    photoFile: String?,
    allergyCodes: Set<Int>,
    info: NeisMealInfo? = null,
    /** 큰 화면 — 메뉴 왼쪽, 영양성분·원산지 오른쪽(처음부터 펼침). 폰은 메뉴 아래에 접어 둡니다. */
    sideBySide: Boolean = false,
) {
    val hasInfo = info != null && (info.nutrients.isNotEmpty() || info.origins.isNotEmpty())
    OneUiCard(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        // 끼니마다 색이 다른 원형 배지 — 아침 연두 / 점심 하늘 / 저녁 보라 (삼성 헬스 지표 아이콘 톤).
        val badge = when (meal) {
            Meal.entries.first() -> OneUi.Lime
            Meal.entries.last() -> OneUi.Violet
            else -> OneUi.Sky
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OneUiMetricIcon(painterResource(R.drawable.ic_meal), badge, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Text(meal.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            info?.kcal?.let { kcal ->
                Text(
                    "${kcal.toDoubleOrNull()?.let { "%,.0f".format(it) } ?: kcal} kcal",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = onPageVariantColor(),
                )
            }
        }
        val menuColumn: @Composable ColumnScope.() -> Unit = {
                val thumbUrl = HanaMealClient.mealPhotoThumbUrl(photoFile)
                if (thumbUrl != null) {
                    var showViewer by remember { mutableStateOf(false) }
                    Spacer(Modifier.height(12.dp))
                    RemoteThumbnail(
                        urls = listOf(thumbUrl),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(OneUi.CornerMedium))
                            .clickable { showViewer = true },
                    )
                    if (showViewer) {
                        // 원본이 비어 있으면 썸네일로 폴백합니다.
                        MealPhotoViewer(
                            urls = listOfNotNull(HanaMealClient.mealPhotoFullUrl(photoFile), thumbUrl),
                            onDismiss = { showViewer = false },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                items.forEach { item ->
                    // 이름에 원재료가 없어도 항목 코드로 잡습니다 (예: 배추겉절이(9) → 새우).
                    val labels = shortAllergyLabels(detectedAllergies(item.codes, item.name, allergyCodes))
                    val flagged = labels.isNotEmpty()
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "·",
                            style = MaterialTheme.typography.bodyLarge,
                            color = onPageVariantColor(),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            item.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (flagged) FontWeight.Bold else FontWeight.Normal,
                            color = if (flagged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                        if (flagged) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "⚠ ${labels.joinToString("·")}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
        }
        if (sideBySide && hasInfo) {
            // 가운데 세로선은 오른쪽 칸 왼쪽 테두리로 그립니다 (사진 칸이 있어 행 높이를 고유 크기로 재지 않습니다).
            val lineColor = MaterialTheme.colorScheme.outlineVariant
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f), content = menuColumn)
                Spacer(Modifier.width(20.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .drawBehind { drawLine(lineColor, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 0.8.dp.toPx()) }
                        .padding(start = 20.dp, top = 10.dp),
                ) {
                    MealInfoSection(info!!, initiallyExpanded = true, divider = false)
                }
            }
        } else {
            menuColumn()
            if (hasInfo) MealInfoSection(info!!)
        }
    }
}

/** 영양성분·원산지 — 접어 두고, 누르면 펼칩니다 (NEIS). */
@Composable
private fun MealInfoSection(info: NeisMealInfo, initiallyExpanded: Boolean = false, divider: Boolean = true) {
    var expanded by rememberSaveable(info) { mutableStateOf(initiallyExpanded) }
    val scheme = MaterialTheme.colorScheme
    if (divider) {
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.8.dp, color = scheme.outlineVariant)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            buildString {
                append("영양성분·원산지")
                info.servings?.let { append(" · ${"%,d".format(it)}명 급식") }
            },
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "접기" else "펼치기",
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
    AnimatedVisibility(visible = expanded) {
        Column(Modifier.padding(top = 8.dp)) {
            // 영양성분: 두 칸씩 — "탄수화물 111.3g".
            info.nutrients.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    pair.forEach { (name, value) ->
                        val unit = Regex("\\(([^)]+)\\)").find(name)?.groupValues?.get(1).orEmpty()
                        val label = name.replace(Regex("\\([^)]*\\)"), "")
                        Row(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            Text("$value$unit", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (info.origins.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                // 원산지: 같은 산지끼리 묶어 한 줄로 — "국내산 · 쇠고기(한우), 돼지고기, 쌀 …".
                info.origins.groupBy({ it.second }, { it.first }).forEach { (origin, foods) ->
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = scheme.onSurface)) { append(origin) }
                            append("  ")
                            append(foods.joinToString(", "))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/** 월~금 주간 시간표 — 오늘 요일 열에 옅은 배경을 깔아 한눈에 찾을 수 있게 합니다 */
@Composable
private fun WeekTimetable(today: LocalDate, revision: Int, modifier: Modifier = Modifier, rowHeight: Dp = 78.dp, headerHeight: Dp = rowHeight) {
    val todayDow = today.dayOfWeek.value
    val dayLabels = listOf("월", "화", "수", "목", "금")
    // revision 이 바뀌면 포털에서 받은 시간표로 다시 그립니다. 교시 목록과 칸 내용을
    // 같은 스냅샷에서 함께 뽑아야, 그 사이 백그라운드 동기화가 새 표를 설치해도
    // 머리글은 옛 교시인데 칸은 새 표를 보여주는 식으로 어긋나지 않습니다.
    val (periodTimes, lessons) = remember(revision) { Timetable.activePeriodTimes to Timetable.activeLessons }
    val periods = remember(periodTimes) { periodTimes.keys.sorted() }
    // 교시 열은 좁게, 행은 넉넉히(호출부가 화면에 맞춰 정함) — 과목명이 세 줄까지 들어가고 교실이 그 아래 붙습니다.
    val timeWidth = 40.dp
    val todayTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    val gridLine = MaterialTheme.colorScheme.outlineVariant

    fun timeLabel(minutes: Int): String = "%d:%02d".format(minutes / 60, minutes % 60)

    // 88dp 고정폭 대신 남는 폭을 5칸이 나눠 가져 금요일까지 스크롤 없이 보입니다.
    Column(modifier.fillMaxWidth()) {
        Row {
            Spacer(Modifier.width(timeWidth).height(headerHeight))
            dayLabels.forEachIndexed { index, label ->
                val isToday = index + 1 == todayDow
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(headerHeight)
                        .background(if (isToday) todayTint else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = gridLine)

        periods.forEach { period ->
            val time = periodTimes[period]
            Row {
                Column(
                    modifier = Modifier.width(timeWidth).height(rowHeight),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("$period", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    time?.let {
                        Text(
                            timeLabel(it.first),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = onPageVariantColor(),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                dayLabels.indices.forEach { index ->
                    val dow = index + 1
                    val lesson = lessons[dow]?.get(period)
                    val isToday = dow == todayDow
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(rowHeight)
                            .background(if (isToday) todayTint else Color.Transparent)
                            .padding(horizontal = 3.dp, vertical = 5.dp),
                    ) {
                        if (lesson != null) {
                            Column {
                                Text(
                                    lesson.title,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                                    fontWeight = FontWeight.SemiBold,
                                    // 선생님·교실 두 줄이 들어가도록 과목명은 선생님이 있으면 두 줄까지.
                                    maxLines = if (lesson.teacher != null) 2 else 3,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (lesson.isFree) onPageVariantColor() else MaterialTheme.colorScheme.onSurface,
                                )
                                // 장소 자리 — 다른 화면은 "교실 · 선생님" 한 줄이지만, 칸이 좁은 주간 표는 한 줄씩 나눠 씁니다.
                                listOfNotNull(lesson.room, lesson.teacher).forEach {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 0.8.dp, color = gridLine)
        }
    }
}

/**
 * 강조 색 프리셋을 원형 스와치로 고르는 그룹 행.
 * 맨 앞의 스와치는 "자동" — One UI 기본 파란색을 씁니다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccentPickerRow(selectedArgb: Int, onSelect: (Int) -> Unit) {
    var showingPicker by remember { mutableStateOf(false) }
    val isPreset = AccentPresets.any { it.toArgb() == selectedArgb }
    val isCustom = selectedArgb != PlanStore.AUTO_ACCENT_COLOR && !isPreset

    Column(Modifier.padding(horizontal = OneUi.RowPadding, vertical = 14.dp)) {
        Text("강조 색", style = MaterialTheme.typography.bodyLarge)
        Text(
            when {
                selectedArgb == PlanStore.AUTO_ACCENT_COLOR ->
                    if (systemAccentColor(LocalContext.current) != null) "자동 (시스템 테마 색)" else "자동 (One UI 파란색)"
                isCustom -> "직접 선택 · #%06X".format(0xFFFFFF and selectedArgb)
                else -> "프리셋"
            },
            style = MaterialTheme.typography.bodySmall,
            color = onPageVariantColor(),
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(12.dp))
        // 스크롤 없이 한눈에 — 한 줄에 5개씩 두 줄, 카드 폭에 고르게 펼쳐 왼쪽에 몰리지 않게 합니다.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            maxItemsInEachRow = 5,
        ) {
            AccentSwatch(
                selected = selectedArgb == PlanStore.AUTO_ACCENT_COLOR,
                onClick = { onSelect(PlanStore.AUTO_ACCENT_COLOR) },
                auto = true,
            )
            AccentPresets.forEach { color ->
                AccentSwatch(
                    selected = color.toArgb() == selectedArgb,
                    onClick = { onSelect(color.toArgb()) },
                    color = color,
                )
            }
            // 프리셋 밖의 색 — 무지개 스와치를 탭하면 컬러 피커가 열립니다.
            CustomAccentSwatch(
                selected = isCustom,
                customColor = if (isCustom) Color(selectedArgb) else null,
                onClick = { showingPicker = true },
            )
        }
    }

    if (showingPicker) {
        AccentColorPickerDialog(
            initialArgb = if (selectedArgb == PlanStore.AUTO_ACCENT_COLOR) OneUi.Blue.toArgb() else selectedArgb,
            onDismiss = { showingPicker = false },
            onApply = { argb ->
                showingPicker = false
                onSelect(argb)
            },
        )
    }
}

/** 원형 색 스와치 — auto 면 자동 색(시스템 테마 색 또는 One UI 파란색)→흰색 그라디언트로 프리셋과 구분합니다. */
@Composable
private fun AccentSwatch(
    selected: Boolean,
    onClick: () -> Unit,
    color: Color? = null,
    auto: Boolean = false,
) {
    val fill = when {
        color != null -> Modifier.background(color)
        auto -> {
            val base = systemAccentColor(LocalContext.current) ?: OneUi.Blue
            Modifier.background(Brush.linearGradient(listOf(base, lerp(base, Color.White, 0.55f))))
        }
        else -> Modifier
    }
    val checkTint = when {
        auto -> Color.White
        color != null && color.luminance() > 0.6f -> Color(0xFF1A1A1C)
        else -> Color.White
    }

    Box(
        modifier = Modifier.size(44.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .then(fill)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = checkTint, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** 홈 위젯의 테마(라디오 행)·강조 색(라디오 행)·배경 불투명도(슬라이더 행) — 그룹 컨테이너 안에 들어갑니다. */
@Composable
private fun WidgetSettingsSection(
    theme: String,
    accent: String,
    kindColors: Map<String, Int>,
    onKindColorChange: (String, Int?) -> Unit,
    onKindColorsReset: () -> Unit,
    opacity: Float,
    onThemeChange: (String) -> Unit,
    onAccentChange: (String) -> Unit,
    onOpacityChange: (Float) -> Unit,
) {
    Text(
        "테마",
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(start = OneUi.RowPadding, end = OneUi.RowPadding, top = 14.dp, bottom = 4.dp),
    )
    PlanStore.themes.forEach { option ->
        OneUiRadioRow(
            selected = theme == option,
            label = PlanStore.themeLabel(option),
            onClick = { onThemeChange(option) },
        )
    }
    OneUiDivider()
    Text(
        "강조 색",
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(start = OneUi.RowPadding, end = OneUi.RowPadding, top = 14.dp, bottom = 4.dp),
    )
    PlanStore.widgetAccents.forEach { option ->
        OneUiRadioRow(
            selected = accent == option,
            label = PlanStore.widgetAccentLabel(option),
            onClick = { onAccentChange(option) },
        )
        // '종류별 색'이 켜져 있으면 바로 아래에 종류마다 색을 고르는 칩을 펼칩니다.
        if (option == PlanStore.WIDGET_ACCENT_KIND && accent == option) {
            WidgetKindColorChips(kindColors, onKindColorChange, onKindColorsReset)
        }
    }
    OneUiDivider()
    Column(Modifier.padding(horizontal = OneUi.RowPadding, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("배경 불투명도", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Text("${widgetOpacityStep(opacity)}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(4.dp))
        OneUiSlider(
            value = opacity,
            onValueChange = onOpacityChange,
            valueRange = 10f..100f,
            steps = WIDGET_OPACITY_SLIDER_STEPS,
        )
    }
}

/** 종류별 색 칩 — 색 점 + 이름, 탭하면 컬러 피커. 바꾼 항목이 있으면 '기본값으로' 버튼이 보입니다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetKindColorChips(
    kindColors: Map<String, Int>,
    onKindColorChange: (String, Int?) -> Unit,
    onKindColorsReset: () -> Unit,
) {
    var picking by remember { mutableStateOf<Accent?>(null) }
    val resolved = WidgetKindColors.resolve(kindColors)

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = OneUi.RowPadding, end = OneUi.RowPadding, top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WidgetKindColors.ordered.forEach { accent ->
            val color = Color(resolved.getValue(accent))
            OneUiChip(
                selected = false,
                onClick = { picking = accent },
                label = WidgetKindColors.label(accent),
                leading = { Box(Modifier.size(12.dp).clip(CircleShape).background(color)) },
            )
        }
    }
    if (kindColors.isNotEmpty()) {
        OneUiTextButton(
            text = "기본 색으로 되돌리기",
            onClick = onKindColorsReset,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = OneUi.RowPadding - 14.dp, bottom = 6.dp),
        )
    }

    picking?.let { accent ->
        AccentColorPickerDialog(
            initialArgb = resolved.getValue(accent),
            onDismiss = { picking = null },
            onApply = { argb ->
                picking = null
                // 기본 색과 같으면 저장하지 않고 기본으로 둡니다.
                onKindColorChange(accent.name, argb.takeIf { it != WidgetKindColors.defaults[accent] })
            },
        )
    }
}

// MARK: - 위치 선택 다이얼로그

private enum class PlaceKind(val label: String) {
    NONE("미설정"), CLASSROOM("교과교실"), STUDY_ROOM("면학실"), LIBRARY("도서관"), DORM("생활관"),
}

private fun kindFor(place: StudyPlace?): PlaceKind = when (place) {
    null -> PlaceKind.NONE
    is StudyPlace.ClassroomPlace -> PlaceKind.CLASSROOM
    is StudyPlace.StudyRoom -> PlaceKind.STUDY_ROOM
    is StudyPlace.Library -> PlaceKind.LIBRARY
    StudyPlace.Dorm -> PlaceKind.DORM
    // 방과후/1인2기/기타(포털 원문 분류)는 동기화로만 채워지므로 수동 편집 화면에서는 미설정으로 취급합니다
    is StudyPlace.AfterSchool -> PlaceKind.NONE
    is StudyPlace.OneTwo -> PlaceKind.NONE
    is StudyPlace.Other -> PlaceKind.NONE
    is StudyPlace.Midnight -> PlaceKind.NONE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceEditorDialog(
    slot: PlanSlot,
    initial: StudyPlace?,
    onDismiss: () -> Unit,
    onSave: (StudyPlace?) -> Unit,
) {
    var kind by remember { mutableStateOf(kindFor(initial)) }
    var useCustomRoom by remember { mutableStateOf(initial is StudyPlace.ClassroomPlace && initial.classroom is Classroom.Other) }
    var selectedClassroom by remember {
        mutableStateOf(
            (initial as? StudyPlace.ClassroomPlace)?.classroom?.takeIf { it !is Classroom.Other } ?: Classroom.A201,
        )
    }
    var customRoom by remember {
        mutableStateOf(((initial as? StudyPlace.ClassroomPlace)?.classroom as? Classroom.Other)?.customName ?: "")
    }
    var seat by remember {
        mutableStateOf(
            when (initial) {
                is StudyPlace.StudyRoom -> initial.seat
                is StudyPlace.Library -> initial.seat.substringAfter("-", initial.seat)
                else -> ""
            },
        )
    }
    var libraryFloor by remember {
        mutableStateOf(
            (initial as? StudyPlace.Library)?.seat
                ?.let { if (it.contains("-")) it.substringBefore("-") else "" }
                ?: "",
        )
    }

    val kinds = remember(slot) { PlaceKind.entries.filter { it != PlaceKind.DORM || slot.allowsDorm } }

    val isValid = when (kind) {
        PlaceKind.NONE, PlaceKind.DORM -> true
        PlaceKind.CLASSROOM -> if (useCustomRoom) customRoom.trim().isNotEmpty() else true
        PlaceKind.STUDY_ROOM -> seat.trim().isNotEmpty()
        PlaceKind.LIBRARY -> seat.trim().isNotEmpty() && libraryFloor.trim().isNotEmpty()
    }

    fun buildPlace(): StudyPlace? = when (kind) {
        PlaceKind.NONE -> null
        PlaceKind.DORM -> StudyPlace.Dorm
        PlaceKind.CLASSROOM -> StudyPlace.ClassroomPlace(
            if (useCustomRoom) Classroom.Other(customRoom.trim()) else selectedClassroom,
        )
        PlaceKind.STUDY_ROOM -> StudyPlace.StudyRoom(seat.trim())
        PlaceKind.LIBRARY -> StudyPlace.Library("${libraryFloor.trim()}-${seat.trim()}")
    }

    // 다이얼로그 안 라디오 목록은 컨테이너 여백 없이 촘촘하게 — 세로 12dp 행 간격입니다.
    OneUiDialog(
        onDismissRequest = onDismiss,
        title = slot.title,
        buttons = listOf(
            OneUiDialogButton("취소", onDismiss),
            OneUiDialogButton("저장", { onSave(buildPlace()) }, enabled = isValid),
        ),
    ) {
        kinds.forEach { k ->
            DialogRadioRow(selected = kind == k, label = k.label, onClick = { kind = k })
        }

        if (kind == PlaceKind.CLASSROOM) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OneUiChip(selected = !useCustomRoom, onClick = { useCustomRoom = false }, label = "목록에서 선택")
                OneUiChip(selected = useCustomRoom, onClick = { useCustomRoom = true }, label = "직접 입력")
            }
            Spacer(Modifier.height(6.dp))
            if (useCustomRoom) {
                OneUiTextField(
                    value = customRoom,
                    onValueChange = { customRoom = it },
                    label = "교실 이름",
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Classroom.presets.forEach { room ->
                    DialogRadioRow(
                        selected = selectedClassroom == room,
                        label = room.name,
                        onClick = { selectedClassroom = room },
                    )
                }
            }
        }

        if (kind == PlaceKind.STUDY_ROOM) {
            Spacer(Modifier.height(6.dp))
            OneUiTextField(
                value = seat,
                onValueChange = { seat = it },
                label = "자리 번호 (예: 37번)",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (kind == PlaceKind.LIBRARY) {
            Spacer(Modifier.height(6.dp))
            OneUiTextField(
                value = libraryFloor,
                onValueChange = { libraryFloor = it },
                label = "층수 (예: 2)",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            OneUiTextField(
                value = seat,
                onValueChange = { seat = it },
                label = "좌석 번호 (예: 34)",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 다이얼로그 본문 안의 라디오 행 — 그룹 컨테이너용 [OneUiRadioRow] 보다 좌우 여백이 없습니다. */
@Composable
private fun DialogRadioRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OneUi.CornerSmall))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiRadio(selected)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

// MARK: - 하이하나 계정 다이얼로그

/** 로그인 확인 실패 원인을 다이얼로그에 보여줄 짧은 한국어 문구로 바꿉니다. */
internal fun loginFailureMessage(e: Throwable): String = when (e) {
    is HanaPortalException.LoginFailed -> e.message ?: "로그인에 실패했습니다"
    is HanaPortalException.MissingCredentials -> e.message ?: "아이디/비밀번호를 먼저 등록해 주세요"
    is HanaPortalException.TokenNotFound -> e.message ?: "로그인 페이지를 불러오지 못했습니다"
    is HanaPortalException.UnexpectedResponse -> "학사시스템 응답을 확인하지 못했습니다"
    // (2026-12-02) 사용 중지 버전 — 로그인 실패가 아니라 이 버전이 막힌 것이라 서버 문구를 그대로.
    is HanaPortalException.VersionBlocked -> e.message ?: VersionPolicy.DEFAULT_MESSAGE
    else -> "네트워크 오류로 로그인을 확인하지 못했습니다"
}

@Composable
private fun HanaAccountDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var memId by remember { mutableStateOf(HanaCredentialStore.memId(context) ?: "") }
    var memPwd by remember { mutableStateOf("") }
    var hasCredentials by remember { mutableStateOf(HanaCredentialStore.hasCredentials(context)) }
    // 저장 직후 로그인을 실제로 확인해 결과를 다이얼로그 안에서 바로 보여줍니다.
    var isChecking by remember { mutableStateOf(false) }
    var loginSucceeded by remember { mutableStateOf<Boolean?>(null) }
    var loginFailure by remember { mutableStateOf<String?>(null) }
    var isSigningOut by remember { mutableStateOf(false) }

    fun saveAndCheck() {
        val id = memId.trim()
        val pwd = memPwd.trim()
        // 다른 학생 아이디로 바꿔 저장하면 로그인 확인 전에 이전 학생의 면학 위치·외출·시간표·학사 캐시를 지웁니다 (2026-12-02 점검).
        // 같은 아이디(비밀번호만 바꿈)면 그대로 둡니다 — 같은 학생의 데이터라 지우면 다음 동기화까지 홈이 비기만 합니다.
        val switching = HanaCredentialStore.memId(context)?.let { it != id } == true
        HanaCredentialStore.setMemId(context, id)
        HanaCredentialStore.setMemPwd(context, pwd)
        hasCredentials = true
        loginSucceeded = null
        loginFailure = null
        isChecking = true
        scope.launch {
            // 정리 도중 창을 닫아도(창의 scope 취소) 반쯤 지운 채로 남지 않게 끝까지 합니다.
            if (switching) withContext(NonCancellable) { HanaAccountReset.clearStudentData(context) }
            // fetchDailySync 자체가 IO 로 전환하지만, 저장 직후 네트워크 대기 동안
            // 메인 스레드가 막히지 않도록 명시적으로 IO 에서 돌립니다.
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val portal = HanaPortalClient.get()
                    portal.relogin(context)
                    portal.fetchDailySync(context, PlanStore.today())
                }
            }
            isChecking = false
            result.fold(
                onSuccess = {
                    HanaSyncGate.clear(context)
                    loginSucceeded = true
                    Log.d("HanaLogin", "로그인 성공 (id=$id)")
                },
                onFailure = { e ->
                    loginSucceeded = false
                    loginFailure = loginFailureMessage(e)
                    Log.d("HanaLogin", "로그인 실패 (id=$id) ${e::class.simpleName}: ${e.message}")
                },
            )
        }
    }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = "학사시스템 연동",
        buttons = buildList {
            if (hasCredentials) {
                // 아이디·비밀번호만 지우던 것을 이전 학생 데이터까지 지우게 바꿨습니다 — 다 지운 뒤 닫아야 홈이 빈 상태로 다시 읽습니다
                // (닫으면 이 창의 scope 가 취소되므로 먼저 닫지 않고, 바깥을 눌러 닫혀도 끝까지 하도록 NonCancellable) (2026-12-02 점검).
                add(
                    OneUiDialogButton(
                        "연결 해제",
                        {
                            if (!isSigningOut) {
                                isSigningOut = true
                                scope.launch {
                                    runCatching { withContext(NonCancellable) { HanaAccountReset.signOut(context) } }
                                        .onFailure { Log.w("HanaLogin", "연결 해제 정리 실패", it) }
                                    onDismiss()
                                }
                            }
                        },
                        enabled = !isChecking,
                        destructive = true,
                        busyText = if (isSigningOut) "해제 중" else null,
                    ),
                )
            }
            add(OneUiDialogButton("닫기", onDismiss))
            add(
                OneUiDialogButton(
                    "저장",
                    ::saveAndCheck,
                    enabled = !isChecking && !isSigningOut && memId.trim().isNotEmpty() && memPwd.trim().isNotEmpty(),
                    busyText = if (isChecking) "확인 중" else null,
                ),
            )
        },
    ) {
        OneUiTextField(
            value = memId,
            onValueChange = { memId = it },
            label = "아이디",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        OneUiTextField(
            value = memPwd,
            onValueChange = { memPwd = it },
            label = "비밀번호",
            visualTransformation = PasswordVisualTransformation(),
            // 키보드에 비밀번호 칸임을 알립니다 — 안 그러면 삼성 키보드가 추천 단어 줄에 입력 중인 비밀번호를
            // 그대로 보여주고 학습까지 합니다.
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "입력한 계정으로 hi.hana.hs.kr(하이하나)에 로그인해 평일1·2타임 면학 위치를 자동으로 가져옵니다. " +
                "비밀번호는 이 기기에 암호화되어 저장됩니다.",
            style = MaterialTheme.typography.bodySmall,
            color = onPageVariantColor(),
        )
        loginSucceeded?.let { ok ->
            Spacer(Modifier.height(12.dp))
            Text(
                if (ok) "로그인 성공" else "로그인 실패",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            if (!ok) {
                loginFailure?.let { reason ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/**
 * 앱 테마를 시스템에도 알립니다(Android 12+) — 시작 화면·창 배경이 시스템이 아니라 앱 테마로 뜹니다. 바뀌면 화면을 다시 만들지
 * 않고(매니페스트 configChanges="uiMode") 구성만 새로 받습니다.
 */
internal fun applyAppNightMode(context: Context, theme: String) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val ui = context.getSystemService(android.app.UiModeManager::class.java) ?: return
    ui.setApplicationNightMode(
        when (theme) {
            PlanStore.THEME_DARK -> android.app.UiModeManager.MODE_NIGHT_YES
            PlanStore.THEME_LIGHT -> android.app.UiModeManager.MODE_NIGHT_NO
            else -> android.app.UiModeManager.MODE_NIGHT_AUTO
        },
    )
}
