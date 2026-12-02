package com.skh.hihanaevo

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import kotlinx.coroutines.launch
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiFullScreen
import com.skh.hihanaevo.ui.OneUiGroup
import com.skh.hihanaevo.ui.OneUiListItem
import com.skh.hihanaevo.ui.OneUiLoading
import com.skh.hihanaevo.ui.OneUiSectionTitle
import com.skh.hihanaevo.ui.isDark
import com.skh.hihanaevo.ui.OneUiFrostedPageBackdrop
import androidx.compose.ui.graphics.Color

/** 정보 화면에서 보여줄 업데이트 상태 — [MainActivity] 가 들고 있고 정보 화면은 그리기만 합니다. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class Error(val message: String) : UpdateState
}

/**
 * 'HiHana Evo 정보' — 삼성 갤러리의 정보 화면과 같은 구성입니다.
 * 위: 뒤로가기 / ⓘ(시스템 앱 정보). 가운데: 앱 이름, 버전, 상태 문구, 파란 '업데이트' 알약.
 * 아래: 회색 알약 세 개(변경 사항 / 오픈소스 라이선스 / 법적 고지).
 */
@Composable
internal fun AppInfoScreen(
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var showChangelog by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showLegal by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    // 이스터 에그 — 로고를 빠르게 다섯 번 누르면 오프닝이 다시 뜨고, 끝에 H 로고가 이 버전 로고 속으로 스며듭니다.
    var logoTaps by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var lastTapAt by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    var logoBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var easterEgg by remember { mutableStateOf<EvoHandoff?>(null) }
    val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // 불투명 서리 페이지 — 사진 위에서도 버전·상태 같은 회색 글자가 읽히게 (삼성 홈 위젯의 불투명 단계).
        // 글자색은 사진 밝기 색(LocalOnPageColor)이 아니라 테마색 — 라이트 테마에서 제목이 흰색으로 남아 안 보였습니다.
        androidx.compose.runtime.CompositionLocalProvider(
            com.skh.hihanaevo.ui.LocalMaterialHazeState provides null,
            com.skh.hihanaevo.ui.LocalOnPageColor provides null,
            androidx.compose.material3.LocalContentColor provides scheme.onSurface,
        ) {
        val view = LocalView.current
        val dark = scheme.isDark
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
            Box(Modifier.fillMaxSize()) {
            OneUiFrostedPageBackdrop()
            Box(Modifier.fillMaxSize().padding(top = statusTop, bottom = navBottom)) {
                // 상단: 뒤로가기 + 시스템 앱 정보
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { AppUpdater.openAppInfo(context) }) {
                        Icon(Icons.Default.Info, contentDescription = "앱 정보")
                    }
                }

                // 가운데: 이름 · 버전 · 상태 · 업데이트 버튼 (갤러리처럼 화면 위쪽 1/3 지점에 둡니다)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 70.dp, start = 32.dp, end = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 이번 큰 버전의 로고 — 누를 때마다 살짝 눌렸다 튀어 오르고, 다섯 번째에 오프닝이 뜹니다.
                    VersionLogo(
                        120.dp,
                        Modifier
                            .onGloballyPositioned { logoBounds = it.boundsInRoot() }
                            .graphicsLayer {
                                // 오프닝이 끝날 때 H 가 줄어들며 스며드는 동안 판이 살짝 커지며 다시 나타납니다(투어 첫 장과 같은 결).
                                val p = easterEgg?.progress() ?: 1f
                                alpha = easeIn(p, 0.45f)
                                val s = bounce.value * (0.9f + 0.1f * easeIn(p, 0.3f))
                                scaleX = s
                                scaleY = s
                            }
                            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                                val now = android.os.SystemClock.uptimeMillis()
                                logoTaps = if (now - lastTapAt < 600L) logoTaps + 1 else 1
                                lastTapAt = now
                                view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                scope.launch {
                                    bounce.snapTo(0.92f)
                                    bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 600f))
                                }
                                if (logoTaps >= 5 && easterEgg == null) {
                                    logoTaps = 0
                                    easterEgg = EvoHandoff(exact = false).also { it.target = logoBounds }
                                }
                            },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        context.getString(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(28.dp))
                    Text(
                        // 개발 빌드는 설치할 때마다 올리는 빌드 번호(gradle.properties 의 devBuild)도 함께.
                        "버전 ${BuildConfig.VERSION_NAME}" + if (BuildConfig.DEV_BUILD > 0) " · 빌드 ${BuildConfig.DEV_BUILD}" else "",
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    UpdateStatusLine(updateState)
                    Spacer(Modifier.height(20.dp))
                    UpdateActionButton(updateState, onCheckUpdate, onInstallUpdate)
                    // 만든 사람·의견 보내기 — 아래 회색 알약을 다섯 개로 늘리면 무거워, 업데이트 단추 아래 작은 두 줄로(2026-12-02).
                    // 이름은 본명 대신 GitHub 아이디(누르면 공개 저장소).
                    Spacer(Modifier.height(28.dp))
                    Text(
                        "만든 사람 Kyoohan",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Kyoohan/hihana-neo")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }.padding(4.dp),
                    )
                    Text(
                        "의견 보내기",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { showFeedback = true }.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                // 아래: 회색 알약 세 개
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BottomPillButton("변경 사항") { showChangelog = true }
                    BottomPillButton("개인정보 보호") { showPrivacy = true }
                    BottomPillButton("오픈소스 라이선스") { showLicenses = true }
                    BottomPillButton("법적 고지") { showLegal = true }
                }
            }
            }
        }
        }
    }

    easterEgg?.let { handoff ->
        Dialog(
            onDismissRequest = { easterEgg = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) { EvoOpeningAuto(onFinish = { easterEgg = null }, handoff = handoff) }
    }
    // 받는 동안 업데이트 창 — 뒤로 가기로 숨기면 이번 받기 동안은 다시 띄우지 않습니다.
    var updaterHidden by remember { mutableStateOf(false) }
    if (updateState !is UpdateState.Downloading) updaterHidden = false
    (updateState as? UpdateState.Downloading)?.let { if (!updaterHidden) UpdaterWindow(it) { updaterHidden = true } }
    if (showChangelog) {
        ChangelogScreen(
            pending = (updateState as? UpdateState.Available)?.info
                ?: (updateState as? UpdateState.Downloading)?.info,
            onDismiss = { showChangelog = false },
        )
    }
    if (showLicenses) {
        LicensesScreen(onDismiss = { showLicenses = false })
    }
    if (showLegal) {
        LegalNoticeScreen(onDismiss = { showLegal = false })
    }
    if (showPrivacy) {
        PrivacyScreen(onDismiss = { showPrivacy = false })
    }
    if (showFeedback) {
        FeedbackScreen(onDismiss = { showFeedback = false })
    }
}

@Composable
private fun UpdateStatusLine(state: UpdateState) {
    val scheme = MaterialTheme.colorScheme
    val (text, color) = when (state) {
        UpdateState.Idle -> "최신 버전을 확인하세요." to scheme.onSurfaceVariant
        UpdateState.Checking -> "업데이트를 확인하는 중…" to scheme.onSurfaceVariant
        UpdateState.UpToDate -> "최신 버전이 설치되어 있습니다." to scheme.onSurfaceVariant
        is UpdateState.Available -> "새 버전 ${state.info.versionName}을(를) 설치할 수 있습니다." to scheme.primary
        is UpdateState.Downloading -> (
            if (state.progress < 0f) "다운로드 중…"
            else "다운로드 중… ${(state.progress * 100).toInt()}%"
            ) to scheme.onSurfaceVariant
        is UpdateState.Error -> state.message to scheme.error
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, textAlign = TextAlign.Center)
}

/** 업데이트 창·버튼의 Evo 리본 세 빛깔(오프닝과 같은 색). */
private val EVO_RIBBON = listOf(Color(0xFF38EAA8), Color(0xFF5B8CFF), Color(0xFF8C6BFF), Color(0xFFFF5A97))

/** 파란 알약 — 새 버전이 있으면 '업데이트', 아니면 '업데이트 확인'. 확인/다운로드 중엔 스피너와 함께 비활성. */
@Composable
private fun UpdateActionButton(state: UpdateState, onCheck: () -> Unit, onInstall: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val busy = state is UpdateState.Checking || state is UpdateState.Downloading
    val available = state is UpdateState.Available
    val label = when {
        state is UpdateState.Downloading -> "다운로드 중"
        state is UpdateState.Checking -> "확인 중"
        available -> "업데이트"
        else -> "업데이트 확인"
    }
    Row(
        modifier = Modifier
            .widthIn(min = 200.dp)
            .alpha(if (busy) 0.6f else 1f)
            .clip(CircleShape)
            .background(scheme.primary)
            .clickable(enabled = !busy) { if (available) onInstall() else onCheck() }
            .padding(horizontal = 28.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            OneUiLoading(size = 16.dp, stroke = 2.dp, color = scheme.onPrimary)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onPrimary)
    }
}

/**
 * 업데이트 창 — 받는 동안 화면 위에 뜨는 유리 카드. 남색 그라데이션 바탕에 이번 버전 로고, 리본 빛깔의 진행 막대(크기를 모를 땐
 * 빛이 흘러가는 막대), 퍼센트. 뒤로 가기로 숨겨도 받기는 계속되고, 다 받으면 시스템 설치 화면이 열립니다.
 */
@Composable
internal fun UpdaterWindow(state: UpdateState.Downloading, onHide: () -> Unit) {
    Dialog(onDismissRequest = onHide, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        (androidx.compose.ui.platform.LocalView.current.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
        Box(
            Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xE6090A1C), Color(0xE611102B), Color(0xF20A0A18))))
                .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0x558C6BFF), Color.Transparent), radius = 900f)),
            contentAlignment = Alignment.Center,
        ) {
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
            Column(
                Modifier
                    .padding(horizontal = 28.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)))
                    .border(1.dp, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.06f))), shape)
                    .padding(horizontal = 26.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VersionLogo(76.dp)
                Spacer(Modifier.height(18.dp))
                Text("업데이트 받는 중", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text("HiHana Evo ${state.info.versionName}", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.height(24.dp))
                RibbonProgress(state.progress)
                Spacer(Modifier.height(10.dp))
                Text(
                    if (state.progress < 0f) "준비하는 중…" else "${(state.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    "다 받으면 설치 화면이 열려요. 뒤로 가기로 이 창을 닫아도 계속 받습니다.",
                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.55f), textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * 업데이트 창(새 안, 2026-11-29) — 유리 카드 없이 전체 화면. 위쪽에서 오프닝의 리본이 로고로 감싸졌다 풀렸다를 되풀이해 '받는 중'을
 * 대신하고([EvoRibbonLoop]), 아래에 진행률과 이번 버전의 새로운 점을 둬 기다리는 동안 읽게 합니다. 뒤로 가기로 숨겨도 받기는 계속.
 * 지금은 개발자 탭의 '업데이트 화면 보기'에서만 — 예전 창([UpdaterWindow])과 비교해 고르기 전까지.
 */
@Composable
internal fun UpdaterWindowEvo(state: UpdateState.Downloading, onHide: () -> Unit) {
    Dialog(onDismissRequest = onHide, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        (androidx.compose.ui.platform.LocalView.current.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
        val notes = remember(state.info) {
            state.info.notes.lines().map { it.trim() }.filter { it.startsWith("- ") }.map { it.removePrefix("- ").trim() }
                .ifEmpty { CHANGELOG.firstOrNull { it.version == state.info.versionName }?.items.orEmpty() }
                .take(8)
        }
        val shown by androidx.compose.animation.core.animateFloatAsState(
            state.progress.coerceIn(0f, 1f), androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 120f), label = "evoUpdateProgress",
        )
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF090A1C), Color(0xFF11102B), Color(0xFF0A0A18)))),
        ) {
            // 로고 자리: 화면 위쪽 1/4 — 리본은 날아다니며 이 칸 밖으로도 나갑니다(잘리지 않게 전체 화면에 그림).
            EvoRibbonLoop(Modifier.fillMaxSize(), centerY = 0.24f, heightRatio = 0.3f)
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
                    .padding(top = maxHeight * 0.44f, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("업데이트 받는 중", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(
                    "HiHana Evo ${state.info.versionName}" + if (state.progress >= 0f) " · ${(state.progress * 100).toInt()}%" else " · 준비하는 중",
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(14.dp))
                Box(Modifier.widthIn(max = 280.dp).fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                    if (state.progress >= 0f) Box(Modifier.fillMaxWidth(shown).fillMaxHeight().clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                }
                if (notes.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        Text("새로운 점", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.55f))
                        Spacer(Modifier.height(8.dp))
                        notes.forEach { line ->
                            Row(Modifier.padding(vertical = 3.dp)) {
                                Text("·", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.5f), modifier = Modifier.width(14.dp))
                                Text(line, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.88f))
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f, fill = notes.isEmpty()))
                Text(
                    "다 받으면 설치 화면이 열려요 · 뒤로 가기로 숨겨도 계속 받아요",
                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.45f), textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 리본 빛깔 진행 막대 — 유리 홈 안에서 차오르고, 진행을 모를 땐 빛 조각이 왼쪽에서 오른쪽으로 흐릅니다. */
@Composable
private fun RibbonProgress(progress: Float) {
    val shown by androidx.compose.animation.core.animateFloatAsState(
        progress.coerceIn(0f, 1f), androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 120f), label = "updateProgress",
    )
    val sweep = androidx.compose.animation.core.rememberInfiniteTransition(label = "updateSweep")
    val phase by sweep.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween<Float>(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing)),
        label = "updateSweepPhase",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(0.5.dp, Color.White.copy(alpha = 0.18f), CircleShape),
    ) {
        if (progress < 0f) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val w = maxWidth * 0.35f
                Box(
                    Modifier
                        .width(w)
                        .fillMaxHeight()
                        .graphicsLayer { translationX = (phase * 1.35f - 0.35f) * this@BoxWithConstraints.maxWidth.toPx() }
                        .clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(EVO_RIBBON)),
                )
            }
        } else {
            Box(
                Modifier
                    .fillMaxWidth(shown.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(EVO_RIBBON))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent))),
            )
        }
    }
}

/** 갤러리 정보 화면 아래의 넓은 알약 버튼 — 앱의 카드와 같은 재질의 평평한 알약(렌즈·테두리 없음). */
@Composable
private fun BottomPillButton(text: String, onClick: () -> Unit) {
    OneUiCard(
        modifier = Modifier.width(260.dp),
        shape = CircleShape,
        contentPadding = PaddingValues(vertical = 17.dp),
        onClick = onClick,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

/** 변경 사항 — 새 버전이 있으면 그 릴리스 노트를 맨 위에, 그 아래 설치된/이전 버전들의 내역. */
@Composable
private fun ChangelogScreen(pending: UpdateInfo?, onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    OneUiFullScreen(title = "변경 사항", onDismiss = onDismiss) { toolbar ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = OneUi.PagePadding,
                end = OneUi.PagePadding,
                top = toolbar.calculateTopPadding() + 4.dp,
                bottom = toolbar.calculateBottomPadding() + 32.dp,
            ),
        ) {
            if (pending != null) {
                item {
                    OneUiSectionTitle("새 버전 ${pending.versionName}")
                    OneUiCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            pending.notes.ifBlank { "릴리스 노트가 없습니다." },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            // 큰 버전별로 묶고, 묶음 머리에 그 버전의 로고를 둡니다 (12 → 12.0, 11 → 11.0 …, 6.x 이하는 각자 한 묶음).
            CHANGELOG.groupBy { it.version.substringBefore('.') }.forEach { (major, entries) ->
                item(key = "major-$major") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp, start = OneUi.RowPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VersionLogo(major.toIntOrNull() ?: 0, 64.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            // 14 부터 Evo, 그 전(5.x ~ 13.x 하이하나 Neo, 그보다 앞선 버전도 같은 앱)은 Neo.
                            val evo = (major.toIntOrNull() ?: 0) >= 14
                            Text(if (evo) "HiHana Evo" else "HiHana Neo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(major, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                entries.forEach { entry -> changelogEntryItem(entry) }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.changelogEntryItem(entry: ChangelogEntry) {
                item(key = entry.version) {
                    val current = entry.version == BuildConfig.VERSION_NAME
                    OneUiSectionTitle(if (current) "${entry.version} (설치됨)" else entry.version)
                    OneUiCard(modifier = Modifier.fillMaxWidth()) {
                        entry.items.forEachIndexed { index, line ->
                            Row(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text("·", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                Text(line, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (index != entry.items.lastIndex) Spacer(Modifier.height(2.dp))
                        }
                    }
                }
}

/** 오픈소스 라이선스 — 항목을 탭하면 프로젝트 페이지를 브라우저로 엽니다. */
@Composable
private fun LicensesScreen(onDismiss: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onDismiss)
    OneUiFullScreen(title = "오픈소스 라이선스", onDismiss = onDismiss) { toolbar ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = OneUi.PagePadding,
                end = OneUi.PagePadding,
                top = toolbar.calculateTopPadding() + 12.dp,
                bottom = toolbar.calculateBottomPadding() + 32.dp,
            ),
        ) {
            item {
                OneUiGroup(items = OSS_LIBRARIES) { lib ->
                    OneUiListItem(
                        title = lib.name,
                        subtitle = lib.license,
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lib.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                    )
                }
            }
        }
    }
}

/** 법적 고지의 한 조 — 조 제목과 항(①②…) 또는 호(1. 2. …) 문장들. */
private data class LegalSection(val title: String, val items: List<String>)

/**
 * 법적 고지 — 약관 형식(조·항·호)으로 씁니다. 제3조는 인공지능기본법 제31조의 사전 고지(생성형 AI 기반 서비스임)와
 * 결과물 표시(AI 생성물임)를 겸합니다. 앱이 실제로 하는 일(보내는 곳, 저장하는 것)이 바뀌면 이 문구도 함께 고쳐야 합니다.
 */
private val LEGAL_SECTIONS = listOf(
    LegalSection(
        "제1조(서비스의 성격)",
        listOf(
            "① HiHana Evo(이하 \"본 앱\"이라 합니다)는 하나고등학교 재학생의 편의를 위하여 개인이 제작·배포하는 비공식 애플리케이션으로서, 하나고등학교 및 하이하나 포털을 포함한 학교의 공식 정보시스템과 제휴하거나 그 승인을 받지 아니하였습니다.",
            "② \"하나고등학교\", \"하이하나\" 등의 명칭 및 이와 관련된 일체의 권리는 각 권리자에게 귀속됩니다.",
        ),
    ),
    LegalSection(
        "제2조(정보의 정확성)",
        listOf(
            "① 본 앱이 제공하는 시간표, 급식, 학사일정, 게시물, 신청·예약 결과 등의 정보는 학교 정보시스템으로부터 수집하여 가공한 것으로서 원본과 상이하거나 반영이 지연될 수 있습니다. 이용자는 중요한 일정 및 신청·예약 결과를 반드시 학교의 공식 정보시스템을 통하여 확인하여야 합니다.",
            "② 본 앱이 학사일정에 따라 자동으로 조정하여 표시하는 일정(귀가 기간의 일정 표시를 포함합니다)은 학사일정의 등록 내용에 따르며, 실제 일정과 다를 수 있습니다.",
        ),
    ),
    LegalSection(
        "제3조(생성형 인공지능의 이용)",
        listOf(
            "① 본 앱은 「인공지능 발전과 신뢰 기반 조성 등에 관한 기본법」 제31조에 따라 이 조의 사항을 고지합니다.",
            "② 본 앱의 게시물 요약 기능(게시판 목록의 한 줄 요약, 게시물 상세 화면의 요약, 새 게시물 알림의 요약 및 게시물에 적힌 일정을 뽑아 홈·일정 탭에 표시하는 기능을 포함하며, 이하 \"AI 요약\"이라 합니다)은 생성형 인공지능을 이용하여 제공되며, AI 요약은 생성형 인공지능에 의하여 생성된 결과물입니다.",
            "③ AI 요약은 참고 목적으로만 제공되며, 본 앱은 그 정확성 및 완전성을 보증하지 아니합니다. 이용자는 중요한 사항(특히 AI 요약이 뽑아낸 일정의 날짜·시각)에 관하여 반드시 게시물 원문을 확인하여야 합니다.",
            "④ AI 요약은 Cloudflare, Inc.가 제공하는 Workers AI를 통하여 생성되며, 이를 위하여 게시물의 제목, 본문 및 본문에 포함된 이미지가 요약 서버로 전송됩니다. 이용자의 계정 정보, 학번 등 개인을 식별할 수 있는 정보는 전송되지 아니합니다.",
            "⑤ 생성된 AI 요약은 동일한 게시물을 열람하는 다른 이용자에게 제공하기 위하여 요약 서버에 최대 180일간 보관됩니다.",
            "⑥ 이용자는 설정의 게시판 메뉴에서 AI 요약을 사용하지 아니하도록 설정할 수 있으며, 이 경우 게시물은 요약 서버로 전송되지 아니합니다.",
            "⑦ 본 앱은 AI 요약 외의 기능에 생성형 인공지능을 이용하지 아니합니다.",
        ),
    ),
    LegalSection(
        "제4조(계정 정보 및 개인정보의 처리)",
        listOf(
            "① 이용자가 입력한 하이하나 계정의 아이디 및 비밀번호는 이용자의 단말기 내에 AES-256 방식으로 암호화하여 저장되며, 로그인을 위하여 암호화된 통신(HTTPS)으로 하이하나 포털(hi.hana.hs.kr)에만 전송됩니다. 개발자는 이를 수집하거나 보관하지 아니합니다.",
            "② 제1항의 암호화에 사용되는 키는 안드로이드 키스토어를 통하여 단말기의 보안 영역(TEE)에 보관되며, 본 앱 및 개발자는 이를 단말기 외부로 반출할 수 없습니다.",
            "③ 심야면학 서비스의 로그인 정보는 해당 서비스에만 전송되며, 단말기에는 로그인 상태의 유지에 필요한 정보만 암호화하여 저장됩니다.",
            "④ 제1항 및 제3항의 정보는 단말기의 백업 대상에서 제외되며, 본 앱을 삭제하는 경우 함께 삭제됩니다.",
            "⑤ 본 앱은 광고 및 이용자의 행태를 추적·분석하는 도구를 포함하지 아니합니다.",
            "⑥ 본 앱의 전체 소스 코드는 GitHub(github.com/Kyoohan/hihana-neo)에 공개되어 있습니다.",
        ),
    ),
    LegalSection(
        "제4조의2(Google 클래스룸 연동)",
        listOf(
            "① 이용자가 설정에서 Google 계정을 연결하면, 본 앱은 Google 이 정한 인증 방식(OAuth 2.0)에 따라 이용자의 브라우저에서 Google 로그인과 동의를 거쳐 클래스룸 읽기 권한(수업 목록, 공지, 과제와 이용자 본인의 제출 상태, 수업 자료)과 계정 이메일 주소만을 부여받습니다. 본 앱은 Google 계정의 비밀번호를 입력받거나 저장하지 아니합니다.",
            "② 부여받은 접근 토큰은 제4조 제1항과 같은 방식으로 단말기 내에 암호화하여 저장되며, 클래스룸 정보는 단말기에서 Google 서버(classroom.googleapis.com)에 직접 요청하여 단말기에만 저장됩니다. 개발자의 서버를 거치지 아니하며, 개발자는 이용자의 클래스룸 정보를 수집하지 아니합니다.",
            "③ 본 앱은 클래스룸에 글을 쓰거나 과제를 제출하는 등 어떠한 변경도 하지 아니합니다.",
            "④ 이용자는 설정의 게시판 메뉴에서 언제든지 연결을 해제할 수 있으며, 이 경우 접근 토큰과 단말기에 저장된 클래스룸 정보가 삭제되고 Google 에 부여된 권한의 해제가 요청됩니다. Google 계정 설정(myaccount.google.com)에서도 직접 해제할 수 있습니다.",
        ),
    ),
    LegalSection(
        "제5조(정보의 출처)",
        listOf(
            "본 앱이 제공하는 정보의 출처는 다음 각 호와 같습니다.",
            "1. 시간표, 학사일정, 게시판, 신청 및 도서관: 하이하나 포털(hi.hana.hs.kr)",
            "1의2. 클래스룸 공지·과제·자료: Google 클래스룸(classroom.googleapis.com, 이용자가 연결한 경우에 한함)",
            "2. 급식 식단: 하나고등학교 홈페이지(www.hana.hs.kr)",
            "3. 급식의 열량, 영양성분 및 원산지: 나이스 교육정보 개방 포털(open.neis.go.kr)",
            "4. 심야면학 좌석 및 신청 현황: 심야면학 신청 사이트(midnight-study.vercel.app)",
            "5. 앱 업데이트 정보: GitHub",
            "6. 귀가 기간의 서울특별시 날씨: 기상청 단기예보(공공데이터포털)를 요약 서버를 거쳐 제공하고, 기상청 서비스 장애 시에는 Open-Meteo(open-meteo.com)의 예보로 대신하며, 이 과정에서 이용자의 위치 등 어떠한 정보도 전송되지 아니합니다",
        ),
    ),
    LegalSection(
        "제6조(책임의 제한)",
        listOf(
            "① 본 앱은 무상으로 제공되며, 개발자는 본 앱이 중단 없이 또는 오류 없이 작동함을 보증하지 아니합니다.",
            "② 개발자는 이용자가 본 앱에 표시된 정보에 의존함으로써 발생한 신청 누락, 일정 착오 그 밖의 손해에 대하여, 개발자의 고의 또는 중대한 과실이 없는 한 책임을 지지 아니합니다.",
        ),
    ),
)

/** 항·호 번호(①, 1.)를 떼어 내어 번호는 왼쪽 칸에, 본문은 그 옆에 들여 씁니다. 번호가 없으면 null. */
private fun splitLegalMarker(line: String): Pair<String, String>? {
    val first = line.firstOrNull() ?: return null
    if (first in '\u2460'..'\u2473') return first.toString() to line.drop(1).trim()
    Regex("^(\\d+\\.)\\s+(.*)$").find(line)?.let { return it.groupValues[1] to it.groupValues[2] }
    return null
}

@Composable
private fun LegalNoticeScreen(onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    OneUiFullScreen(title = "법적 고지", onDismiss = onDismiss) { toolbar ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = OneUi.PagePadding,
                end = OneUi.PagePadding,
                top = toolbar.calculateTopPadding() + 4.dp,
                bottom = toolbar.calculateBottomPadding() + 32.dp,
            ),
        ) {
            LEGAL_SECTIONS.forEach { section ->
                item(key = section.title) {
                    OneUiSectionTitle(section.title)
                    OneUiCard(modifier = Modifier.fillMaxWidth()) {
                        section.items.forEachIndexed { index, line ->
                            val marked = splitLegalMarker(line)
                            if (marked == null) {
                                Text(line, style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Row {
                                    Text(
                                        marked.first,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(22.dp),
                                    )
                                    Text(marked.second, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            if (index != section.items.lastIndex) Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(start = OneUi.RowPadding, top = 20.dp)) {
                    Text(
                        "부칙",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "이 고지는 2026년 9월 25일부터 적용합니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// MARK: - 실행 시 큰 버전 업데이트 안내

/** '나중에'를 누른 버전은 하루 동안 다시 묻지 않습니다. */
object UpdatePromptStore {
    private const val PREFS = "update_prompt"
    private const val SNOOZE_MS = 24 * 60 * 60 * 1000L

    fun dismissedRecently(context: android.content.Context, version: String): Boolean {
        val at = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getLong("dismissed_$version", 0L)
        return System.currentTimeMillis() - at < SNOOZE_MS
    }

    fun dismiss(context: android.content.Context, version: String) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putLong("dismissed_$version", System.currentTimeMillis()).apply()
    }
}

/**
 * 릴리스 노트(마크다운)에서 항목 줄만 뽑아 앞 [max]개 — 글머리 기호·강조 표시는 벗깁니다.
 * 릴리스 노트가 비면 앱 안의 변경 사항에서 그 버전 항목을 대신 씁니다.
 */
private fun updateHighlights(info: UpdateInfo, max: Int = 3): List<String> {
    val fromNotes = info.notes.lines()
        .map { it.trim() }
        .filter { it.startsWith("-") || it.startsWith("*") || it.startsWith("•") }
        .map { it.trimStart('-', '*', '•', ' ').replace("**", "").replace("`", "") }
        .filter { it.isNotBlank() && !it.startsWith("Full Changelog", ignoreCase = true) }
    val picked = if (fromNotes.isNotEmpty()) fromNotes else CHANGELOG.firstOrNull { it.version == info.versionName }?.items.orEmpty()
    return picked.take(max)
}

/**
 * 앱 실행 시 큰 버전(7.x → 8.0) 업데이트를 한 번 권하는 안내 — '중요' 배지, 권장 문구, 이번 버전 요약,
 * 스토어를 거치지 않는 설치 절차 3단계. 버튼은 One UI 다이얼로그 규칙대로 아래 반반: 나중에 / 업데이트.
 */
@Composable
internal fun MajorUpdateDialog(info: UpdateInfo, onLater: () -> Unit, onUpdate: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val highlights = updateHighlights(info)
    com.skh.hihanaevo.ui.OneUiDialog(
        onDismissRequest = onLater,
        title = "업데이트를 권장합니다",
        buttons = listOf(
            com.skh.hihanaevo.ui.OneUiDialogButton("나중에", onLater),
            com.skh.hihanaevo.ui.OneUiDialogButton("업데이트", onUpdate),
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.skh.hihanaevo.ui.OneUiBadge(
                "중요",
                container = Color(0xFFFFE3B8),
                content = Color(0xFF6B3A00),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "새 버전 ${info.versionName}",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "새 버전 ${info.versionName}에 중대한 버그 수정과 개선이 포함되어 있어 업데이트를 추천합니다. 설치해도 설정과 계정은 그대로 유지됩니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface.copy(alpha = 0.9f),
        )
        if (highlights.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(OneUi.CornerMedium))
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("이번 버전", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                highlights.forEach { line ->
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                        Text("✓", style = MaterialTheme.typography.bodySmall, color = scheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text(line, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        InstallStepsBox()
    }
}

/** 설치 절차 3단계 — 실행 시 안내와 '업데이트' 버튼 앞 확인 창이 같은 내용을 씁니다. */
@Composable
private fun InstallStepsBox() {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(OneUi.CornerMedium))
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text("설치 방법", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        InstallStep(1, "다운로드가 끝나면 설치 창이 열립니다 → 설치")
        InstallStep(2, "\"Play 프로텍트\" 경고가 뜨면 세부정보 더보기 → 검사 없이 설치")
        InstallStep(3, "설치가 끝나면 열기")
    }
}

/**
 * 정보 화면에서 '업데이트'를 눌렀을 때, 시스템 설치 창이 뜨기 전에 한 번 보여주는 설치 안내.
 * '확인'을 눌러야 다운로드·설치로 넘어갑니다.
 */
@Composable
internal fun InstallGuideDialog(info: UpdateInfo, onCancel: () -> Unit, onConfirm: () -> Unit) {
    com.skh.hihanaevo.ui.OneUiDialog(
        onDismissRequest = onCancel,
        title = "업데이트 설치",
        buttons = listOf(
            com.skh.hihanaevo.ui.OneUiDialogButton("취소", onCancel),
            com.skh.hihanaevo.ui.OneUiDialogButton("확인", onConfirm),
        ),
    ) {
        Text(
            "새 버전 ${info.versionName}을(를) 받아 설치합니다. 설정과 계정은 그대로 유지됩니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
        )
        Spacer(Modifier.height(12.dp))
        InstallStepsBox()
    }
}

@Composable
private fun InstallStep(number: Int, text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 1.dp)
                .width(20.dp)
                .height(20.dp)
                .clip(CircleShape)
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

/** [from]..1 구간에서 0 → 1 로 부드럽게 — 이스터 에그 오프닝이 끝날 때 버전 로고가 다시 나타나는 정도. */
private fun easeIn(p: Float, from: Float): Float {
    val x = ((p - from) / (1f - from)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}
