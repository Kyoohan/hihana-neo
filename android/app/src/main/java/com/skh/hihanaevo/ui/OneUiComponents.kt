@file:OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)
package com.skh.hihanaevo.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.core.view.WindowCompat
import dev.chrisbanes.haze.HazeDialog
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.layout.BoxScope

/*
 * One UI 9 스타일 공통 컴포넌트 모음.
 *
 * 화면 코드는 M3 의 Card/FilterChip/Button/AlertDialog 대신 여기 있는 것들만 쓰는 게 목표입니다 —
 * 그래야 "카드는 26dp 둥근 흰 컨테이너, 버튼은 알약, 다이얼로그 버튼은 아래 한 줄로 반반" 같은
 * One UI 규칙이 한 곳에서 관리됩니다. 시각 기준은 One UI Design Kit 의 Containers / Card /
 * Buttons / Dialog / Switches / Sliders / Top App Bar / Headers 프레임입니다.
 */

// MARK: - 글래스(블러)

/**
 * 메인 화면 콘텐츠를 캡처하는 Haze 상태. 하단 바·플로팅 아이콘 알약·다이얼로그가 이걸 받아
 * 뒤 콘텐츠를 실제로 흐려서(backdrop blur) 비춥니다. Android 12 미만에서는 반투명 스크림으로 폴백됩니다.
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * 화면 **전체**(헤더·하단 바까지)를 캡처하는 Haze 상태 — 다이얼로그가 뒤 화면 전체를 흐릴 때 씁니다.
 * [LocalHazeState] 의 소스는 콘텐츠 영역만이라 그걸 쓰면 헤더·하단 바 자리가 비어 보입니다.
 */
val LocalDialogHazeState = compositionLocalOf<HazeState?> { null }

/**
 * 내용 카드가 비추는 **배경만**의 Haze 상태 — 페이지 배경(사진·그레인)만 소스라, 카드는 뒤 배경을 흐려 비추는 재질이 되지만
 * 다른 카드·글자는 비추지 않습니다 (iOS 의 regular material: 벽지만 흐려 보임). 없으면 반투명 색으로 대신합니다.
 */
val LocalMaterialHazeState = compositionLocalOf<HazeState?> { null }

/**
 * One UI 글래스 재질 — 흰색/짙은 회색 반투명 바탕 위에 블러. [strong] 이면 다이얼로그처럼 더 불투명하게.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
@ReadOnlyComposable
fun oneUiGlass(
    strong: Boolean = false,
    container: Color = if (MaterialTheme.colorScheme.isDark) Color(0xFF1C1C1E) else Color.White,
): dev.chrisbanes.haze.HazeStyle = if (strong) HazeMaterials.regular(container) else HazeMaterials.thin(container)

/**
 * 콘텐츠 위에 떠 있는 글래스 판 — [shape] 로 자르고, [LocalHazeState] 가 있으면 뒤를 흐려 비추고
 * 없으면(다이얼로그 밖 등) 불투명 [fallback] 색으로 채웁니다. [alpha] 로 글래스를 서서히 켤 수 있습니다.
 */
@Composable
fun Modifier.oneUiGlassSurface(
    shape: Shape,
    alpha: Float = 1f,
    strong: Boolean = false,
    fallback: Color = MaterialTheme.colorScheme.floatingPill,
    state: HazeState? = LocalHazeState.current,
    container: Color = if (MaterialTheme.colorScheme.isDark) Color(0xFF1C1C1E) else Color.White,
): Modifier {
    val style = oneUiGlass(strong, container)
    return this
        .clip(shape)
        .then(
            if (state != null && alpha > 0f && !PerformanceMode.enabled) {
                // 흐림은 낮은 해상도로 계산합니다(Auto) — 뭉개지는 효과라 차이가 거의 없고 GPU 비용은 크게 줄어듭니다.
                Modifier.hazeEffect(state, style) { this.alpha = alpha; inputScale = HazeInputScale.Auto }
            } else {
                Modifier.background(fallback.copy(alpha = fallback.alpha * alpha))
            },
        )
}

// MARK: - 컨테이너

/**
 * One UI 컨테이너 — 흰색(다크: #17171A) 28dp 둥근 카드, 그림자·테두리 없음.
 * 컨테이너 자체가 탭 가능하면 [onClick] 을 주면 됩니다.
 */
@Composable
fun OneUiCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(OneUi.CornerLarge),
    contentPadding: PaddingValues = PaddingValues(OneUi.CardPadding),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // 내용 카드는 유리가 아니라 '재질'입니다 — 리퀴드 글래스는 조작부(하단 바·헤더 섬·다이얼로그)에만 두고 내용은 표준 재질로
    // 두되, 둘이 따로 놀지 않도록 바탕을 살짝 비치게(배경의 결이 은은히 보임) 하고 위쪽에 가는 빛 테두리를 둡니다
    // (Apple HIG 의 "glass for controls, materials for content"). 색을 따로 준 카드(강조색 시험 카드 등)는 그대로입니다.
    val material = color == scheme.surface
    val backdrop = LocalMaterialHazeState.current
    val edge = Color.White.copy(alpha = if (scheme.isDark) 0.12f else 0.9f)
    // 서리 유리 — 뒤 배경(사진·색)이 흐리게 비치도록 옅은 틴트. 예전엔 실시간 흐림(Haze)이 배경을 잡지 못해 단색 판으로 보였고
    // (사진 배경이면 검은/흰 판이 다 가림), 카드마다 프레임당 흐림 계산이 스크롤을 무겁게 했습니다.
    // 배경이 반쯤 비치게 — 삼성 캘린더 위젯(홈 화면)과 같은 정도. 예전 값(스크림 + 0.52~0.58)은 사진이 30% 남짓만 보였습니다.
    val frostTint = color.copy(alpha = FrostOpacity.alpha)
    // 서리 카드가 어두운지(사진이 비쳐서) — 안의 글자색을 판의 실제 밝기에 맞춥니다. null 이면 테마색 그대로.
    val frostOnDark = remember { mutableStateOf<Boolean?>(null) }
    Column(
        modifier = modifier
            .clip(shape)
            .then(
                when {
                    // 성능 모드는 흐림 없이 거의 불투명한 면 — 배경 사진 위에서도 글자가 읽히게.
                    material && PerformanceMode.enabled -> Modifier.background(color.copy(alpha = 0.94f))
                    // 서리 배경은 스크롤 위치를 따라 프레임마다 다시 그려집니다 — 바로 뒤에 레이어를 두어 안의 글자·행은 다시 기록하지
                    // 않게(예전엔 카드 안 글자까지 매 프레임 다시 기록해 스크롤 프레임의 그리기가 2~8ms 들었습니다).
                    material && backdrop != null -> Modifier.oneUiFrostedBackdrop(frostTint, frostOnDark).graphicsLayer()
                    // 불투명 서리 페이지(정보·변경 사항 등) 위의 카드 — 판보다 한 단계 떠 보이게 글자색 쪽으로 살짝.
                    material && LocalBlurredPageBackground.current != null ->
                        Modifier.background(lerp(color, scheme.onSurface, 0.07f).copy(alpha = 0.92f))
                    material -> Modifier.background(color.copy(alpha = if (scheme.isDark) 0.74f else 0.78f))
                    else -> Modifier.background(color)
                },
            )
            .then(if (material) Modifier.materialEdge(shape, edge) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            // 카드 하나를 접근성·콘텐츠 캡처 노드 하나로 — 글자마다 노드를 두면 시스템이 화면이 바뀔 때마다 수백 노드를 훑어
            // (중급 기기에서 한 번에 8ms) 끊겼습니다. 안의 버튼·행처럼 스스로 눌리는 요소는 그대로 따로 남습니다.
            .semantics(mergeDescendants = true) {}
            .padding(contentPadding),
    ) {
        // 카드 안 글자색은 판의 실제 밝기를 따릅니다 — 테마와 같은 쪽이면 테마색 그대로, 불투명도가 낮아 사진이 많이 비쳐
        // 판이 반대쪽(라이트 테마인데 어두운 사진 위 등)이면 onSurface 계열을 통째로 바꿔, 안에서 테마색을 직접 쓴 글자도
        // 같이 따라오게 합니다. 바깥(사진 위)의 LocalOnPageColor 는 여기서 끊습니다.
        FrostContent(onDark = if (material) frostOnDark.value else null) { content() }
    }
}

/** 서리 판 안의 색 규칙 — [onDark] 가 테마와 반대면 onSurface 계열·구분선을 판 밝기에 맞춘 색으로 덮어씁니다. */
@Composable
fun FrostContent(onDark: Boolean?, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val inverted = onDark != null && onDark != scheme.isDark
    if (!inverted) {
        if (onDark == null) {
            CompositionLocalProvider(LocalContentColor provides scheme.onSurface, LocalOnPageColor provides null, content = content)
            return
        }
        // 사진이 비치는 서리 판 — 테마의 회색 보조 글자(#7A7A80·#A0A0A6)는 사진 색과 섞여 묻혔습니다. 본문 색을 옅게 써서 대비를 지킵니다.
        MaterialTheme(colorScheme = scheme.copy(onSurfaceVariant = scheme.onSurface.copy(alpha = 0.74f))) {
            CompositionLocalProvider(LocalContentColor provides scheme.onSurface, LocalOnPageColor provides null, content = content)
        }
        return
    }
    val onCard = if (onDark == true) Color(0xFFF4F4F7) else Color(0xFF111114)
    val adapted = scheme.copy(
        onSurface = onCard,
        onBackground = onCard,
        onSurfaceVariant = onCard.copy(alpha = 0.76f),
        outlineVariant = onCard.copy(alpha = 0.12f),
        outline = onCard.copy(alpha = 0.3f),
    )
    MaterialTheme(colorScheme = adapted) {
        CompositionLocalProvider(LocalContentColor provides onCard, LocalOnPageColor provides null, content = content)
    }
}

/**
 * 카드 서리 유리 — 페이지 배경(사진이면 미리 흐린 사본)을 카드의 창 위치만큼 옮겨 그리고 옅은 틴트를 얹습니다. 배경은 움직이지
 * 않으니 실시간 흐림 대신 그림을 다시 쓰는 것으로 충분하고, 스크롤 중엔 위치만 바뀌어 비용이 거의 없습니다.
 */
@Composable
fun Modifier.oneUiFrostedBackdrop(
    tint: Color,
    /**
     * 판이 어두운지(→ 글자는 밝게)를 돌려받을 상태 — 판 아래 사진 밝기와 틴트로 판단해, 불투명도가 낮아 사진이 많이 비쳐도
     * 글자가 묻히지 않게 합니다. 값이 바뀔 때만 씁니다(스크롤 프레임마다 재구성되지 않도록).
     */
    onDark: MutableState<Boolean?>? = null,
): Modifier {
    val dark = MaterialTheme.colorScheme.isDark
    val blurred = LocalBlurredPageBackground.current
    val filter = PageBackgroundAdjust.colorFilter()
    val brightness = PageBackgroundAdjust.brightness
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    // 위치는 그리기 단계에서만 읽습니다 — 스크롤해도 다시 구성하지 않고 다시 그리기만.
    val origin = remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned {
            val pos = it.positionInWindow()
            origin.value = pos
            if (onDark != null) {
                val next = if (blurred == null) null
                else frostOnDark(
                    blurredLuminanceUnder(blurred, window.width.toFloat(), window.height.toFloat(), pos.x, pos.y, it.size.width.toFloat(), it.size.height.toFloat(), brightness),
                    tint, onDark.value,
                )
                if (onDark.value != next) onDark.value = next
            }
        }
        .drawBehind {
            val o = origin.value
            translate(-o.x, -o.y) { drawPageBackground(window.width.toFloat(), window.height.toFloat(), dark, blurred, null, filter) }
            drawRect(tint)
        }
}

/** 재질 카드의 유리 테두리 — 위는 [top] 색으로 밝고, 아래는 옅게 남습니다. 카드가 [shape] 로 잘려 있어 선의 안쪽 절반만 보입니다. */
private fun Modifier.materialEdge(shape: Shape, top: Color): Modifier = drawWithContent {
    drawContent()
    val outline = shape.createOutline(size, layoutDirection, this)
    // 아래쪽은 살짝 어두운 윤곽 — 비치는 판이 배경과 구분되게 (유리 섬의 테두리와 같은 결).
    drawOutline(
        outline,
        brush = Brush.verticalGradient(0f to top, 0.45f to top.copy(alpha = top.alpha * 0.3f), 1f to Color.Black.copy(alpha = 0.07f)),
        style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()),
    )
}

/**
 * 여러 행을 한 컨테이너에 담고 행 사이에만 얇은 구분선을 넣는 One UI "grouped card".
 * 행 컴포저블은 자기 여백을 갖지 않습니다 — [OneUiListItem] 처럼 좌우 [OneUi.RowPadding] 을 스스로 둡니다.
 */
@Composable
fun <T> OneUiGroup(
    items: List<T>,
    modifier: Modifier = Modifier,
    row: @Composable (T) -> Unit,
) {
    OneUiCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
        items.forEachIndexed { index, item ->
            row(item)
            if (index != items.lastIndex) OneUiDivider()
        }
    }
}

/** 행 구성이 제각각일 때 쓰는 그룹 컨테이너 — 호출부가 [OneUiDivider] 를 직접 끼워 넣습니다. */
@Composable
fun OneUiGroupColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    OneUiCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp), content = content)
}

/** 그룹 컨테이너 안 행 사이 구분선 — 왼쪽 여백을 행 텍스트와 맞춥니다. */
@Composable
fun OneUiDivider(startIndent: Dp = OneUi.RowPadding) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent, end = OneUi.RowPadding),
        thickness = 0.8.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/**
 * One UI 메뉴 항목 — 왼쪽 아이콘(선택), 제목 + 보조 텍스트, 오른쪽 트레일링(스위치·화살표·값).
 * 키트의 "Example menu item with icon & body" 프레임을 그대로 옮긴 것입니다.
 */
@Composable
fun OneUiListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    /** 제목 오른쪽에 붙는 주황 점 — 갤러리 설정의 "갤러리 정보•" 처럼 새 소식(업데이트 등)을 알립니다. */
    badgeDot: Boolean = false,
    /** 왼쪽 아이콘 칸 크기 — 설정 첫 화면의 색 원 아이콘처럼 더 큰 아이콘을 넣을 때만 바꿉니다. */
    leadingSize: Dp = 24.dp,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = OneUi.RowPadding, vertical = if (subtitle == null) 18.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Box(Modifier.size(leadingSize), contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    leading()
                }
            }
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
                if (badgeDot) {
                    Spacer(Modifier.width(3.dp))
                    Box(
                        Modifier
                            .padding(top = 3.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(OneUi.NotifyDot),
                    )
                }
            }
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = onPageVariantColor(),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/**
 * 그룹 위에 붙는 소제목 — One UI 설정(갤러리 설정의 "앨범", "개인정보")처럼 회색 작은 글씨로,
 * 컨테이너 왼쪽 텍스트 라인에 맞춥니다.
 */
@Composable
fun OneUiSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = onPageVariantColor(),
        modifier = modifier.padding(start = OneUi.RowPadding, top = 18.dp, bottom = 8.dp),
    )
}

// MARK: - 버튼

enum class OneUiButtonStyle {
    /** 강조색 배경 + 흰 글자 — 화면의 주 동작 */
    Filled,
    /** 회색 배경 + 본문색 글자 — 보조 동작 (키트 "Buttons" 의 어두운/흰 버튼) */
    Neutral,
    /** 강조색 1.5dp 테두리 — 키트 "Outlined Button" */
    Outlined,
}

/**
 * 알약 버튼. One UI 는 모서리를 완전히 둥글리고 글자를 굵게 씁니다.
 * [compact] 는 카드 헤더 옆에 들어가는 작은 버전(높이 36dp)입니다.
 */
@Composable
fun OneUiButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: OneUiButtonStyle = OneUiButtonStyle.Filled,
    enabled: Boolean = true,
    compact: Boolean = false,
    leading: (@Composable RowScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val onPage = LocalOnPageColor.current
    val neutralBase = onPage ?: scheme.onSurface
    // 사진 위(카드 밖)의 보조 버튼은 칩과 같은 서리 알약 — 옅은 반투명 판은 사진에 묻혔습니다. 카드 안은 옅은 면 그대로.
    val frostedNeutral = style == OneUiButtonStyle.Neutral && onPage != null && LocalMaterialHazeState.current != null && !PerformanceMode.enabled
    val frostOnDark = remember { mutableStateOf<Boolean?>(null) }
    val container = when (style) {
        OneUiButtonStyle.Filled -> scheme.primary
        OneUiButtonStyle.Neutral -> if (onPage != null && PerformanceMode.enabled) scheme.surface.copy(alpha = 0.94f)
            else neutralBase.copy(alpha = if (neutralBase.luminance() > 0.5f) 0.14f else 0.07f)
        OneUiButtonStyle.Outlined -> Color.Transparent
    }
    val content = when (style) {
        OneUiButtonStyle.Filled -> scheme.onPrimary
        OneUiButtonStyle.Neutral -> when {
            frostedNeutral -> when (frostOnDark.value) { true -> Color(0xFFF4F4F7); false -> Color(0xFF111114); null -> scheme.onSurface }
            onPage != null && PerformanceMode.enabled -> scheme.onSurface
            else -> neutralBase
        }
        OneUiButtonStyle.Outlined -> scheme.primary
    }
    val height = if (compact) 36.dp else 46.dp
    val horizontal = if (compact) 16.dp else 24.dp

    val label: @Composable RowScope.() -> Unit = {
        CompositionLocalProvider(LocalContentColor provides content) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(8.dp))
            }
            val labelStyle = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge
            Text(
                text,
                style = labelStyle,
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 1,
                // 좁은 폰·큰 글꼴에서 나란한 버튼이 좁아지면 '10월 24일 (토)'가 '10월 24일', '13:00'이 '13:'으로 잘렸습니다 —
                // 넘칠 때만 글자를 줄여 다 보이게 합니다 (들어가면 원래 크기 그대로).
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = labelStyle.fontSize, stepSize = 0.5.sp),
            )
        }
    }
    val base = modifier
        .alpha(if (enabled) 1f else 0.4f)
        .clip(CircleShape)
        .clickable(enabled = enabled, onClick = onClick)
        .defaultMinSize(minHeight = height)
    Row(
        modifier = base
            .then(if (frostedNeutral) Modifier.oneUiFrostedBackdrop(scheme.surface.copy(alpha = FrostOpacity.alpha), frostOnDark) else Modifier.background(container))
            .then(
                when (style) {
                    OneUiButtonStyle.Outlined -> Modifier.border(1.5.dp, scheme.primary, CircleShape)
                    else -> Modifier
                },
            )
            .padding(horizontal = horizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = label,
    )
}

/**
 * 배경 없는 텍스트 버튼 — One UI 는 다이얼로그·카드 안의 보조 동작을 굵은 본문색 글자로만 둡니다 (파란색 아님).
 */
@Composable
fun OneUiTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = LocalContentColor.current,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
) {
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
}

/**
 * 상단 오른쪽 아이콘 버튼 묶음 — 삼성 헬스처럼 펼친 상태에선 배경 없이 아이콘만, 스크롤로 접히면
 * 진한 반투명 알약 안에 떠 있는 형태가 됩니다. [pillAlpha] 로 두 상태 사이를 잇습니다.
 */
@Composable
fun OneUiActionPill(
    modifier: Modifier = Modifier,
    /** 헤더 접힘 정도 — 람다로 받아 이 섬 안에서만 읽습니다(부르는 화면 전체가 헤더 프레임마다 다시 구성되지 않게). */
    pillAlpha: () -> Float = { 1f },
    state: HazeState? = LocalHazeState.current,
    content: @Composable RowScope.() -> Unit,
) {
    // 접히면 액체 유리 섬(서리 유리 + 무지개 림)으로 떠오릅니다.
    // 섬 유리가 안 보일 땐(헤더 펼침) 아이콘이 사진 위에 바로 놓이므로 사진 밝기에 맞춘 색으로.
    // 20단계로 끊어 — 헤더가 움직이는 프레임마다 아이콘까지 다시 구성하지 않게.
    val source by rememberUpdatedState(pillAlpha)
    val pillAlpha by remember { derivedStateOf { (source() * 20f).roundToInt() / 20f } }
    val onPage = LocalOnPageColor.current
    val iconColor = onPage?.let { lerp(it, MaterialTheme.colorScheme.onSurface, pillAlpha) } ?: LocalContentColor.current
    OneUiLiquidGlassBox(modifier = modifier, cornerRadius = 22.dp, alpha = pillAlpha) {
        CompositionLocalProvider(LocalContentColor provides iconColor) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * 액션 섬([OneUiActionPill]) 안의 아이콘 버튼 — 기본 IconButton(48dp·아이콘 24dp)보다 작게(40dp·아이콘 22dp) 둡니다.
 * 탭마다 편집 같은 버튼이 더 붙어도 섬이 왼쪽 제목 쪽으로 밀려 붙지 않게 하려는 것입니다.
 */
@Composable
fun OneUiActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    content: @Composable () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(size)) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { content() }
    }
}

/**
 * 액션 섬 안의 묶음 구분선 — [새로고침 | 탭 버튼 둘 | 알리미 · 설정]. 섬 바탕이 없는 펼친 헤더에서도 묶음이 보이도록
 * 가는 세로선으로 나눕니다 (홈 날씨 블록·다이얼로그 버튼 사이의 세로선과 같은 결).
 */
@Composable
fun OneUiActionDivider(height: Dp = 18.dp, gap: Dp = 4.dp) {
    Box(
        Modifier
            .padding(horizontal = gap)
            .size(width = 1.dp, height = height)
            .clip(CircleShape)
            .background(LocalContentColor.current.copy(alpha = if (MaterialTheme.colorScheme.isDark) 0.28f else 0.22f)),
    )
}

// MARK: - 선택 컨트롤

/**
 * 선택 칩 — 알약 모양. 선택되면 강조색 배경에 흰 굵은 글자, 아니면 회색 배경에 본문색 글자.
 */
@Composable
fun OneUiChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    // 평평한 반투명 알약 — 선택되면 강조색, 아니면 글자색의 옅은 판. 사진 위에선 사진 밝기에 맞춘 색(흰/검정)을 바탕으로.
    // (예전엔 칩마다 액체 유리 렌즈 셰이더 레이어를 두어 칩이 많은 화면이 무거웠습니다.)
    val onPage = LocalOnPageColor.current
    val base = onPage ?: scheme.onSurface
    val dark = base.luminance() > 0.5f
    // 사진 위(카드 밖)의 칩은 카드와 같은 서리 알약 — 예전엔 칩 줄을 통째로 서리 카드에 넣어 카드 속 칩의 이중 구조였고,
    // 칩만 두면 사진에 묻혔습니다. 카드 안의 칩은 글자색의 옅은 판 그대로.
    val frosted = !selected && onPage != null && LocalMaterialHazeState.current != null && !PerformanceMode.enabled
    val frostOnDark = remember { mutableStateOf<Boolean?>(null) }
    // 색 전환 애니메이션은 두지 않습니다 — 칩마다 애니메이션 상태 둘을 두면 칩이 10개인 화면에서 구성 비용만 늘었습니다.
    val container = when {
        selected -> scheme.primary.copy(alpha = 0.92f)
        onPage != null && PerformanceMode.enabled -> scheme.surface.copy(alpha = 0.94f)
        else -> base.copy(alpha = if (dark) 0.14f else 0.08f)
    }
    val content = when {
        selected -> scheme.onPrimary
        // 서리 알약은 판의 실제 밝기대로 — 사진이 많이 비칠 때 테마색이 묻지 않게.
        frosted -> when (frostOnDark.value) { true -> Color(0xFFF4F4F7); false -> Color(0xFF111114); null -> scheme.onSurface }
        onPage != null && PerformanceMode.enabled -> scheme.onSurface
        else -> base
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .then(
                if (frosted) Modifier.oneUiFrostedBackdrop(scheme.surface.copy(alpha = FrostOpacity.alpha), frostOnDark)
                else Modifier.background(container),
            )
            .clickable(onClick = onClick)
            .height(36.dp),
        // 칸을 나눠 넓힌 칩(요일 일곱 칸 등)도 글자는 가운데.
        contentAlignment = Alignment.Center,
    ) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp).height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            CompositionLocalProvider(LocalContentColor provides content) { leading() }
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = content,
            maxLines = 1,
        )
    }
    }
}

/** One UI 스위치 — 파란 트랙에 흰 썸, 꺼지면 회색 트랙. 아이콘·테두리 없음. */
@Composable
fun OneUiSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = scheme.primary,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = OneUi.SwitchOff,
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

/** 라디오 — 선택은 강조색 링 + 점, 비선택은 회색 링. */
@Composable
fun OneUiRadio(selected: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val ring by animateColorAsState(if (selected) scheme.primary else OneUi.SwitchOff, label = "radioRing")
    Box(
        modifier = modifier
            .size(22.dp)
            .border(2.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(11.dp).clip(CircleShape).background(scheme.primary))
        }
    }
}

/**
 * One UI 체크 — 선택 모드의 동그란 체크(내 파일·갤러리처럼): 비선택은 회색 링, 선택하면 강조색으로 채워지고 흰 체크가
 * 그어집니다. 머티리얼 네모 체크박스 대신.
 */
@Composable
fun OneUiCheckbox(checked: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (checked) scheme.primary else Color.Transparent, label = "checkFill")
    val ring by animateColorAsState(if (checked) scheme.primary else OneUi.SwitchOff, label = "checkRing")
    val mark by androidx.compose.animation.core.animateFloatAsState(
        if (checked) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 700f),
        label = "checkMark",
    )
    androidx.compose.foundation.Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        drawCircle(fill, radius = w / 2f)
        drawCircle(ring, radius = w / 2f - stroke / 2f, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        if (mark > 0f) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.29f, h * 0.52f)
                lineTo(w * 0.44f, h * 0.67f)
                lineTo(w * 0.72f, h * 0.37f)
            }
            // 체크는 왼쪽 아래에서 오른쪽 위로 그어지듯 — 선택하는 순간만.
            val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
            val drawn = androidx.compose.ui.graphics.Path()
            measure.getSegment(0f, measure.length * mark.coerceIn(0f, 1f), drawn, true)
            drawPath(
                drawn,
                Color.White,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = stroke,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            )
        }
    }
}

/** 라디오 행 — 그룹 컨테이너 안에서 쓰는 "Light / Dark" 같은 선택 항목. */
@Composable
fun OneUiRadioRow(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = OneUi.RowPadding, vertical = if (subtitle == null) 15.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiRadio(selected)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = onPageVariantColor())
            }
        }
    }
}

/**
 * One UI 슬라이더 — 키트 "Sliders" 프레임 그대로: 두꺼운 둥근 트랙(강조색 채움 / 회색), 그 위에 트랙과
 * 거의 같은 지름의 동그란 손잡이(배경색 채움 + 강조색 테두리)가 채움 끝에 얹힙니다. 눈금은 그리지 않습니다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneUiSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val trackHeight = 22.dp
    val thumbSize = 26.dp
    val thumbFill = if (scheme.isDark) Color.Black else Color.White
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().height(thumbSize + 8.dp),
        valueRange = valueRange,
        steps = steps,
        interactionSource = interaction,
        colors = SliderDefaults.colors(
            thumbColor = scheme.primary,
            activeTrackColor = scheme.primary,
            inactiveTrackColor = OneUi.SliderInactive.copy(alpha = 0.55f),
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent,
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(thumbFill)
                    .border(3.dp, scheme.primary, CircleShape),
            )
        },
        track = { state ->
            val span = state.valueRange.endInclusive - state.valueRange.start
            val fraction = if (span <= 0f) 0f else ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(OneUi.SliderInactive.copy(alpha = 0.45f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .clip(CircleShape)
                        .background(scheme.primary),
                )
            }
        },
    )
}

/**
 * One UI 입력란 — 박스 테두리 대신 아래 밑줄 하나만 있는 형태. 포커스되면 밑줄이 강조색으로 두꺼워집니다.
 */
@Composable
fun OneUiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val scheme = MaterialTheme.colorScheme
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        modifier = modifier,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(topStart = OneUi.CornerSmall, topEnd = OneUi.CornerSmall),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = scheme.primary,
            unfocusedIndicatorColor = scheme.outline,
            focusedLabelColor = scheme.primary,
            unfocusedLabelColor = scheme.onSurfaceVariant,
            cursorColor = scheme.primary,
            focusedTextColor = scheme.onSurface,
            unfocusedTextColor = scheme.onSurface,
        ),
    )
}

/** 작은 알약 배지 — D-day, "시험", "자동" 같은 짧은 라벨. */
@Composable
fun OneUiBadge(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = content,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** 로딩 스피너 — 강조색, 얇은 선. */
@Composable
fun OneUiLoading(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    stroke: Dp = 2.5.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        strokeWidth = stroke,
        color = color,
        trackColor = Color.Transparent,
    )
}

// MARK: - 다이얼로그

/** [OneUiDialog] 하단에 나란히 놓이는 텍스트 버튼 한 개. */
data class OneUiDialogButton(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    /** 버튼 자리에 스피너와 함께 보여줄 진행 문구 — null 이면 [text] 를 그대로 씁니다. */
    val busyText: String? = null,
)

/**
 * One UI 다이얼로그 — 26dp 둥근 컨테이너, 왼쪽 정렬 굵은 제목, 본문, 그리고 맨 아래에
 * 버튼들이 폭을 똑같이 나눠 갖고 그 사이에 얇은 세로 구분선이 있는 한 줄 (키트 "Dialog").
 */
@Composable
fun OneUiDialog(
    onDismissRequest: () -> Unit,
    title: String,
    buttons: List<OneUiDialogButton>,
    modifier: Modifier = Modifier,
    // 플랫폼 기본 폭 대신 창을 화면 전체로 잡고 안에서 직접 가운데 정렬합니다 — 일부 기기에서 왼쪽으로 쏠리던 문제.
    // 시스템 바 뒤까지 그려야 흐린 배경이 상태바·내비게이션 바 자리까지 이어집니다.
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    // (2026-12-02) 제목 색 — 급한 공지(RemoteNotice urgent)만 경고 색으로. 기본(Unspecified)은 예전처럼 본문 색을 따릅니다.
    titleColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val hazeState = LocalDialogHazeState.current ?: LocalHazeState.current
    val shape = RoundedCornerShape(OneUi.CornerLarge)
    // 키트의 Dialog 프레임처럼 뒤 화면을 흐려 비추는 글래스 컨테이너 — 메인 화면의 Haze 상태를 다른
    // 창(Dialog)에서 이어받기 위해 HazeDialog 를 씁니다.
    val body: @Composable () -> Unit = {
        // 일부 기기(One UI)는 다이얼로그 창의 기본 레이아웃/정렬을 자체 테마로 바꿔서, usePlatformDefaultWidth=false 만으로는
        // 창이 화면 전체를 못 채우고 왼쪽에 붙었습니다. 창 자체를 화면 크기·가운데 정렬로 강제합니다.
        val view = LocalView.current
        val dark = scheme.isDark
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                window.setGravity(Gravity.CENTER)
                window.decorView.setPadding(0, 0, 0, 0)
                // MATCH_PARENT 로 잡으면 창이 시스템 바를 피해 배치돼 상태바 자리가 검게 남습니다 — 인셋을 피하지 않게 합니다.
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    window.attributes = window.attributes.also { it.fitInsetsTypes = 0 }
                }
                // 시스템의 어두운 스크림 대신 아래에서 화면 전체를 흐린 배경(프로스트)을 직접 그립니다.
                if (hazeState != null) window.setDimAmount(0f)
                @Suppress("DEPRECATION")
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        // 키트 Dialog 프레임처럼 뒤 화면 전체를 크게 흐리고 옅은 스크림만 얹습니다 — 다이얼로그가 화면 위에
        // "떠 있는" 느낌이 나고, 카드 자체는 그 위에 반투명 글래스로 놓입니다.
        val container = if (scheme.isDark) Color(0xFF232326) else Color.White
        // 뒤 화면은 흐리지 않고 살짝만 어둡게(One UI 시트의 딤) — 블러는 시트 자체에만 걸립니다.
        val dimColor = Color.Black.copy(alpha = if (scheme.isDark) 0.4f else 0.25f)
        val cardStyle = HazeStyle(
            backgroundColor = container,
            tints = listOf(HazeTint(container.copy(alpha = if (scheme.isDark) 0.66f else 0.7f))),
            blurRadius = 48.dp,
            noiseFactor = 0.02f,
        )
        // One UI 시트처럼 화면 아래쪽에 — 좌우·아래 여백을 두고 떠 있으며(갤러리의 아래 메뉴), 폭은 400dp 까지.
        // 창이 화면 전체라 바깥 탭 닫기를 직접 처리합니다 — 카드 자체는 탭을 삼켜 닫히지 않게 합니다.
        Box(
            Modifier
                .fillMaxSize()
                .background(dimColor)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismissRequest)
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            // 폰은 One UI 시트처럼 아래쪽, 태블릿은 One UI 태블릿처럼 화면 가운데에 띄웁니다.
            contentAlignment = if (isWideWindow()) Alignment.Center else Alignment.BottomCenter,
        ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .clip(shape)
                .then(
                    if (hazeState != null && !PerformanceMode.enabled) Modifier.hazeEffect(hazeState, cardStyle) { inputScale = HazeInputScale.Auto }
                    else Modifier.background(if (scheme.isDark) scheme.surfaceContainerHigh else scheme.surface),
                ),
        ) {
            Column {
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = titleColor)
                    Spacer(Modifier.height(14.dp))
                    content()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    buttons.forEachIndexed { index, button ->
                        if (index > 0) {
                            VerticalDivider(
                                modifier = Modifier.height(20.dp),
                                thickness = 1.dp,
                                color = scheme.outlineVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                // 진행 중(busyText) 버튼은 비활성이어도 흐리게 하지 않아 스피너가 또렷하게 보입니다.
                                .alpha(if (button.enabled || button.busyText != null) 1f else 0.4f)
                                .clip(RoundedCornerShape(OneUi.CornerSmall))
                                .clickable(enabled = button.enabled, onClick = button.onClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            val busy = button.busyText
                            if (busy != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OneUiLoading(size = 16.dp, stroke = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(busy, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(
                                    button.text,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (button.destructive) scheme.error else scheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
    // 다이얼로그는 다른 창이라 안쪽 카드가 메인 화면의 배경 Haze 를 비출 수 없습니다 — 반투명 색으로.
    val content: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalMaterialHazeState provides null,
            LocalOnPageColor provides null,
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            content = body,
        )
    }
    if (hazeState != null) {
        HazeDialog(hazeState = hazeState, onDismissRequest = onDismissRequest, properties = properties, content = content)
    } else {
        Dialog(onDismissRequest = onDismissRequest, properties = properties, content = content)
    }
}

/** 제목 + 문장 + 확인 버튼 하나짜리 알림 다이얼로그. */
@Composable
fun OneUiAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String,
    confirmText: String = "확인",
) {
    OneUiDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        buttons = listOf(OneUiDialogButton(confirmText, onDismissRequest)),
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = onPageVariantColor())
    }
}

// MARK: - 전체 화면

/** 전체 화면 툴바 높이 — [OneUiFullScreen] 의 content 에 넘겨주는 상단 패딩과 같습니다. */
val OneUiToolbarHeight = 64.dp

/**
 * 전체 화면 다이얼로그(설정·알리미·게시글·시험 정보)의 공통 뼈대 — 삼성 앱의 설정 화면과 같은 툴바 동작:
 * 스크롤 전에는 배경 없이 "‹ 제목" 이 놓여 있고, 목록을 조금이라도 스크롤하면 제목은 사라지고 뒤로가기만
 * 글래스 원 안에 남아 콘텐츠 위에 떠 있습니다. [content] 는 받은 패딩을 스크롤 contentPadding 에 넣어
 * 첫 항목이 툴바 아래에서 시작하게 합니다.
 */
@Composable
fun OneUiFullScreen(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    /** 콘텐츠 위에 뜨는 것(팝업 등) — 콘텐츠의 haze 소스 밖에 놓여 액체 유리로 콘텐츠를 흐려 비출 수 있습니다. */
    overlay: (@Composable BoxScope.(PaddingValues) -> Unit)? = null,
    /** 태블릿에서 콘텐츠 최대 폭 — 글·목록은 읽기 폭, 좌석 배치도처럼 넓게 펼칠 화면은 더 크게 줍니다. */
    maxContentWidth: Dp = Adaptive.ReadingWidth,
    /**
     * 불투명 서리 페이지 — 사진 배경을 흐리고 면 색을 짙게 덮어, 카드 밖 글자도 보통 테마색(회색 보조 글자 포함)으로 읽히게.
     * 정보·개인정보 보호·변경 사항처럼 글이 긴 화면용. 카드는 서리 대신 보통 면으로 그립니다.
     */
    frosted: Boolean = false,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    // 새 화면 틀(세 칸 하단 바) — 같은 내용을 아래에서 올라오는 시트에 담습니다(그라데이션 바탕·손잡이·제목·닫기).
    if (EvoChrome.enabled) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            val view = LocalView.current
            val dark = MaterialTheme.colorScheme.isDark
            SideEffect {
                (view.parent as? DialogWindowProvider)?.window?.let { window ->
                    window.setDimAmount(0f)
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
            }
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            // 키보드가 올라오면 내용 영역을 그 높이만큼 줄입니다 — 영역이 줄어야 스크롤이 입력 중인 칸을 키보드 위로 따라
            // 올립니다(아래 여백만 늘리면 칸이 키보드 뒤에 남았습니다). 키보드 높이에 내비게이션 바가 들어 있어 그땐 그 몫을 뺍니다.
            val keyboardUp = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 0.dp
            val bottom = if (keyboardUp) 24.dp else navBottom + 24.dp
            // 사진 바탕이 기본 — 글이 카드 안에 있어 글 부분에만 바탕이 깔립니다. 긴 설명을 카드 밖에 둔 화면([frosted])만
            // 흐린 사진에 면 색을 덮은 판으로.
            EvoSheet(title = title, onClosed = onDismiss, actions = { actions?.invoke(this) }, photo = !frosted) { _ ->
                CompositionLocalProvider(LocalHazeState provides null, LocalDialogHazeState provides null) {
                    Box(Modifier.fillMaxSize().imePadding()) {
                        content(PaddingValues(top = 4.dp, bottom = bottom))
                        overlay?.invoke(this, PaddingValues(top = 4.dp, bottom = bottom))
                    }
                }
            }
        }
        return
    }
    val scheme = MaterialTheme.colorScheme
    val hazeState = remember { HazeState() }
    // 콘텐츠가 위로 얼마나 스크롤됐는지(px) — 목록이 소비한 스크롤을 누적해서 셉니다.
    var scrolledPx by remember { mutableFloatStateOf(0f) }
    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                scrolledPx = (scrolledPx - consumed.y).coerceAtLeast(0f)
                return Offset.Zero
            }
        }
    }
    val thresholdPx = with(LocalDensity.current) { 10.dp.toPx() }
    val glass by animateFloatAsState(if (scrolledPx > thresholdPx) 1f else 0f, label = "toolbarGlass")

    // 시스템 바 뒤까지 그려서(edge-to-edge) 상태바 영역이 어두운 딤으로 남지 않게 하고, 툴바가 그 여백을 품습니다.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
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
        // 이 화면 안에서 여는 다이얼로그(컬러 피커 등)가 메인 화면이 아니라 이 화면을 흐려 비추도록,
        // 콘텐츠용·다이얼로그용 Haze 상태를 둘 다 여기 것으로 바꿔 줍니다.
        val dialogHazeState = remember { HazeState() }
        // 카드 재질이 비출 배경만의 소스 — 배경을 따로 한 겹 깔고 그 위에 내용을 올립니다.
        val materialHazeState = remember { HazeState() }
        CompositionLocalProvider(
            LocalHazeState provides hazeState,
            LocalDialogHazeState provides dialogHazeState,
            // 서리 페이지에선 카드가 사진을 비추지 않습니다(불투명 판 위의 보통 면).
            LocalMaterialHazeState provides if (frosted) null else materialHazeState,
            LocalOnPageColor provides if (frosted) null else LocalOnPageColor.current,
        ) {
        // 사진 배경이면 카드 밖 글자·아이콘은 사진 밝기에 맞춘 색 — 카드(OneUiCard) 안에서 다시 테마색으로 돌아갑니다.
        val onPage = LocalOnPageColor.current ?: scheme.onSurface
        Surface(modifier = modifier.fillMaxSize(), color = Color.Transparent, contentColor = onPage) {
            Box(Modifier.fillMaxSize().hazeSourceUnlessPerf(dialogHazeState)) {
                // 카드 재질이 비출 배경 — 카드가 들어 있는 콘텐츠 소스(zIndex 0)보다 아래(-1)여야 Haze 가 그려 줍니다. 같은 0 이면
                // "자기를 품은 소스보다 아래 층만" 규칙에 걸려 배경이 빠지고 카드가 단색 판(배경 사진이 안 비침)으로 보였습니다.
                if (frosted) OneUiFrostedPageBackdrop()
                else OneUiPageBackdrop(if (PerformanceMode.enabled) Modifier else Modifier.hazeSource(materialHazeState, zIndex = -1f))
                Box(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollConnection)
                        .hazeSourceUnlessPerf(hazeState),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // 태블릿에서는 글·목록이 화면 끝까지 늘어나지 않게 읽기 좋은 폭으로 가운데에 (폰은 그대로 전체 폭).
                    // 키보드가 올라오면 그 높이만큼 줄여 입력 중인 칸이 키보드 위로 따라 올라오게 (위 시트 틀과 같은 이유).
                    val keyboardUp = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 0.dp
                    Box(Modifier.fillMaxHeight().widthIn(max = maxContentWidth + OneUi.PagePadding * 2).imePadding()) {
                        content(PaddingValues(top = statusTop + OneUiToolbarHeight, bottom = if (keyboardUp) 0.dp else navBottom))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(statusTop + OneUiToolbarHeight)
                        // 스크롤하면 본문이 상태 바 뒤로 지나가며 시계·배터리와 겹쳤습니다(작은 화면·큰 글꼴에서 설정도 스크롤됨) —
                        // 메인 헤더와 같은 옅은 그라디언트 스크림을 깝니다.
                        .drawBehind {
                            if (glass > 0f) {
                                drawRect(
                                    Brush.verticalGradient(
                                        0f to scheme.background.copy(alpha = 0.9f * glass),
                                        1f to scheme.background.copy(alpha = 0f),
                                    ),
                                )
                            }
                        }
                        .padding(start = 10.dp, end = 12.dp, top = statusTop),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 뒤로가기 — 스크롤하면 오른쪽 액션 알약과 같은 액체 유리 원(렌즈·림·반사광)이 켜집니다.
                    OneUiLiquidGlassBox(
                        modifier = Modifier.size(44.dp),
                        cornerRadius = 22.dp,
                        alpha = glass,
                    ) {
                        // 유리 원이 켜지면 그 위의 화살표는 테마 글자색으로.
                        CompositionLocalProvider(LocalContentColor provides lerp(onPage, scheme.onSurface, glass)) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    // 제목 — 스크롤하면 사라지고 뒤로가기 원만 남습니다 (삼성 설정과 같은 동작).
                    // 제목이 남은 폭을 다 쓰도록 weight 를 줍니다 — 예전엔 오른쪽 Spacer 와 폭을 반씩 나눠
                    // "오픈소스 라이선스" 같은 긴 제목이 잘렸습니다.
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(1f - glass)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle != null) {
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = onPageVariantColor(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (actions != null) {
                        Spacer(Modifier.width(8.dp))
                        OneUiActionPill(pillAlpha = { glass }, state = hazeState, content = actions)
                    }
                }
                overlay?.invoke(this, PaddingValues(top = statusTop + OneUiToolbarHeight, bottom = navBottom))
            }
        }
        }
    }
}

// MARK: - 접히는 확장 헤더

/**
 * 메인 화면 상단 헤더의 접힘 상태. 콘텐츠를 위로 스크롤하면 큰 제목 영역이 먼저 줄어들고,
 * 맨 위에서 아래로 당기면 다시 펼쳐집니다 (One UI "Enlarged header" 동작).
 * [offsetPx] 는 0(펼침) ~ -[rangePx](접힘) 사이 값입니다.
 */
@Stable
class OneUiHeaderState(val rangePx: Float, initialOffset: Float = 0f) {
    var offsetPx by mutableFloatStateOf(initialOffset.coerceIn(-rangePx, 0f))
        private set

    /** 0 = 완전히 펼침, 1 = 완전히 접힘 */
    val fraction: Float get() = if (rangePx <= 0f) 1f else (-offsetPx / rangePx).coerceIn(0f, 1f)

    /** 저장해 둔 오프셋으로 되돌립니다 — 탭마다 접힘 상태를 따로 기억할 때 씁니다. */
    fun restore(offset: Float) {
        offsetPx = offset.coerceIn(-rangePx, 0f)
    }

    /** 헤더를 펼친 상태로 되돌립니다 — 스크롤할 게 없는 탭으로 옮겼을 때 접힌 채 갇히지 않게. */
    fun expand() {
        offsetPx = 0f
    }

    private fun consume(dy: Float): Float {
        val next = (offsetPx + dy).coerceIn(-rangePx, 0f)
        val consumed = next - offsetPx
        offsetPx = next
        return consumed
    }

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        // 위로 스크롤(dy<0)은 콘텐츠보다 헤더가 먼저 접힙니다.
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y >= 0f) return Offset.Zero
            return Offset(0f, consume(available.y))
        }

        // 아래로 당김(dy>0)은 콘텐츠가 맨 위라 못 쓰고 남긴 만큼만 헤더가 펼쳐집니다.
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (available.y <= 0f) return Offset.Zero
            return Offset(0f, consume(available.y))
        }
    }

    companion object {
        fun saver(rangePx: Float): Saver<OneUiHeaderState, Float> = Saver(
            save = { it.offsetPx },
            restore = { OneUiHeaderState(rangePx, it) },
        )
    }
}

/** 펼친 상태 헤더의 큰 제목 영역 높이 — 접히면 0 이 되고 [OneUiCompactBarHeight] 의 툴바만 남습니다. */
val OneUiHeaderExpandedExtra = 40.dp

/** 좁은 화면에서 큰 제목을 버튼 줄 아래로 내릴 때([OneUiCollapsingHeader] 의 stacked)의 펼친 영역 높이 — 제목 한 줄(36dp)만큼 더. */
val OneUiHeaderStackedExtra = 84.dp
/** 날짜를 제목 옆 한 줄에 둘 때(폰 홈) — 제목 아래 날짜 줄이 없어 그만큼 낮습니다. */
val OneUiHeaderInlineExtra = 16.dp

/** 펼친 큰 제목(28sp)을 버튼 옆에 맞추려고 줄일 수 있는 한계 — 24sp. 이보다 좁으면 제목을 버튼 아래로 내립니다. */
const val HeaderTitleMinScale = 24f / 28f

/** 큰 제목이 버튼 섬 옆 [room] 안에 들어가는지 — 못 들어가면 헤더를 stacked 로 씁니다. */
@Composable
fun oneUiHeaderTitleFits(title: String, room: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
    val density = LocalDensity.current
    val width = remember(title, style, density) { measurer.measure(title, style, maxLines = 1, softWrap = false).size.width }
    return with(density) { width * HeaderTitleMinScale <= room.toPx() }
}

/** 접힌 뒤 남는 툴바(작은 제목·부제목) 높이 — 키트 "Top App Bar". */
val OneUiCompactBarHeight = 52.dp

@Composable
fun rememberOneUiHeaderState(expandedExtra: Dp = OneUiHeaderExpandedExtra): OneUiHeaderState {
    val rangePx = with(LocalDensity.current) { expandedExtra.toPx() }
    return rememberSaveable(rangePx, saver = OneUiHeaderState.saver(rangePx)) { OneUiHeaderState(rangePx) }
}

/**
 * 메인 화면 상단 헤더 — 펼치면 왼쪽에 큰 제목(+회색 부제목)이 있고, 스크롤로 접히면 그 제목이 그대로 줄어들며
 * 키트 "Top App Bar" 처럼 작은 제목·부제목이 든 글래스 섬 안으로 미끄러져 들어갑니다. 콘텐츠는 이 섬 아래로 지나가며
 * 흐려 비칩니다. 오른쪽 액션 아이콘은 여기 없고, 호출부가 [OneUiActionPill] 을 오버레이로 얹습니다.
 *
 * 제목은 한 벌만 그립니다 — 섬 안에는 투명한 자리표시 글자를 두고, 큰 제목이 접힘 비율만큼 그 자리로
 * 이동·축소되므로 두 글자가 끊겨 바뀌지 않고 이어집니다.
 */
@Composable
fun OneUiCollapsingHeader(
    state: OneUiHeaderState,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    /** 오른쪽 버튼 섬이 차지하는 폭 — 접힌 제목 섬은 여기까지만 늘어납니다 (호출부가 섬을 재서 넘김). 버튼이 다섯이면 200dp 로는 겹쳤습니다. */
    endReserve: Dp = 200.dp,
    /** 글자 크기를 정할 기준 제목 — 탭마다 제목 크기가 달라지지 않도록 가장 긴 탭 제목을 넘깁니다. */
    fitTitle: String = title,
    /** 버튼 줄 옆에 제목이 들어갈 자리가 없는 좁은 화면 — 큰 제목을 버튼 줄 아래 자기 줄에 둡니다 (헤더 범위도 그만큼 큼). */
    stacked: Boolean = false,
    /**
     * 펼쳤을 때 부제목(날짜)을 제목 아래가 아니라 오른쪽 옆에, 부제목 굵기로 — 헤더가 그만큼 낮아집니다([OneUiHeaderInlineExtra]).
     * 접히면 섬 안에서는 그대로 제목 아래 작은 줄.
     */
    subtitleInline: Boolean = false,
) {
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val fraction = state.fraction
    val extra = with(density) { (state.rangePx + state.offsetPx).toDp() }
    // 섬 유리는 글자가 도착하기 조금 전부터 떠오릅니다.
    val barAlpha = ((fraction - 0.25f) / 0.6f).coerceIn(0f, 1f)
    val progress = FastOutSlowInEasing.transform(fraction)
    // 배경 사진 위(펼친 헤더)에선 사진 밝기에 맞춘 색, 섬 안으로 접히면 테마 색 — 흰 글자엔 옅은 그림자를 둡니다.
    val onPage = LocalOnPageColor.current
    val onPageShadow = if (onPage == Color.White && barAlpha < 0.5f) Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 8f) else null

    // 펼친 제목은 오른쪽 버튼 섬 바로 앞까지만 씁니다. 좁은 화면(320dp, 큰 화면 크기 설정)에서 버튼이 다섯이면
    // 28sp 제목이 버튼과 겹쳤습니다 — 넘치면 글자를 조금 줄이고(최소 [HeaderTitleMinScale]), 그보다 좁으면 호출부가
    // [stacked] 로 제목을 버튼 아래 줄로 내립니다. 크기는 [fitTitle] 기준이라 탭을 넘겨도 제목 크기가 같습니다.
    val textMeasurer = rememberTextMeasurer()
    var headerWidthPx by remember { mutableIntStateOf(0) }
    val baseTitleStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
    val titleEnd = if (stacked) 24.dp else (endReserve - 8.dp).coerceAtLeast(24.dp)
    // 헤더가 접히는 프레임마다 다시 재지 않도록 폭·제목이 바뀔 때만.
    val bigTitleStyle = remember(headerWidthPx, fitTitle, titleEnd, baseTitleStyle, density) {
        with(density) {
            val room = headerWidthPx - (24.dp + titleEnd).toPx()
            val natural = textMeasurer.measure(fitTitle, baseTitleStyle, maxLines = 1, softWrap = false).size.width
            val scale = if (room > 0f && natural > room) (room / natural).coerceIn(HeaderTitleMinScale, 1f) else 1f
            baseTitleStyle.copy(fontSize = baseTitleStyle.fontSize * scale, lineHeight = 36.sp * scale)
        }
    }
    val titleRoom = with(density) { headerWidthPx.toDp() } - 24.dp - titleEnd
    // 버튼 줄 가운데(30dp)에 맞추거나, 쌓을 땐 버튼 줄(4~46dp) 바로 아래 줄에 둡니다.
    val bigTitleTop = (if (stacked) 48.dp + 18.dp else 30.dp) - with(density) { bigTitleStyle.lineHeight.toDp() } / 2
    val smallTitleStyle = MaterialTheme.typography.titleMedium
    val bigSubtitleStyle = if (subtitleInline) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    else MaterialTheme.typography.bodyMedium
    val smallSubtitleStyle = MaterialTheme.typography.labelSmall

    // 큰 자리와 섬 안 자리 — 배치된 뒤 루트 기준 위치를 재서 그 차이만큼 옮깁니다.
    var titleFrom by remember { mutableStateOf<Rect?>(null) }
    var titleTo by remember { mutableStateOf<Rect?>(null) }
    var subtitleFrom by remember { mutableStateOf<Rect?>(null) }
    var subtitleTo by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { headerWidthPx = it.width }
            // 접히면 상태 바 뒤로 지나가는 본문이 시계·배터리를 가리지 않도록 위쪽에 옅은 그라디언트 스크림.
            .drawBehind {
                if (barAlpha > 0f) {
                    drawRect(
                        Brush.verticalGradient(
                            0f to scheme.background.copy(alpha = 0.9f * barAlpha),
                            1f to scheme.background.copy(alpha = 0f),
                        ),
                    )
                }
            }
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(OneUiCompactBarHeight + extra),
    ) {
        // 접힌 제목·날짜 섬 — 오른쪽 액션 알약 자리는 비워 둡니다. 안의 글자는 자리만 잡는 투명 표시자입니다.
        OneUiLiquidGlassBox(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 4.dp, end = endReserve)
                .height(OneUiCompactBarHeight)
                .alpha(barAlpha),
            cornerRadius = 24.dp,
            alpha = barAlpha,
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = if (stacked) 14.dp else 18.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    title,
                    style = smallTitleStyle,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alpha(0f).trackBounds { titleTo = it },
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = smallSubtitleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(0f).trackBounds { subtitleTo = it },
                    )
                }
            }
        }
        // 실제로 보이는 제목 — 펼친 자리(제목 한 줄의 세로 중심을 오른쪽 액션 버튼 줄의 중심 30dp 에 맞춤: 줄 높이 36dp 라
        // 위 여백 12dp)에 놓고, 접힘 비율만큼 섬 안 자리로 이동·축소합니다. 헤더가 낮아져도 글자 높이가 눌리지 않도록
        // 높이 제한 없이 잽니다 — 안 그러면 접혔을 때 부제목이 0 높이로 잘려 사라집니다.
        val bigTitle: @Composable (Modifier) -> Unit = { m ->
            Text(
                title,
                style = bigTitleStyle.copy(shadow = onPageShadow),
                fontWeight = FontWeight.Bold,
                color = onPage?.let { lerp(it, scheme.onSurface, barAlpha) } ?: Color.Unspecified,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = m
                    .fitIntoSlot(progress, titleTo, smallTitleStyle.fontSize.value / bigTitleStyle.fontSize.value)
                    .trackBounds { titleFrom = it }
                    .morphTo(progress, titleFrom, titleTo, smallTitleStyle.fontSize.value / bigTitleStyle.fontSize.value),
            )
        }
        val bigSubtitle: @Composable (Modifier) -> Unit = { m ->
            if (subtitle != null) {
                // 옆에 둘 땐 부제목답게 진하게 — 회색 가는 글씨는 사진 위에서 묻혔습니다.
                val base = if (subtitleInline) scheme.onSurface.copy(alpha = 0.72f) else scheme.onSurfaceVariant
                Text(
                    subtitle,
                    style = bigSubtitleStyle.copy(shadow = onPageShadow),
                    color = onPage?.let { lerp(it.copy(alpha = if (subtitleInline) 0.9f else 0.85f), base, barAlpha) } ?: base,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = m
                        .fitIntoSlot(progress, subtitleTo, smallSubtitleStyle.fontSize.value / bigSubtitleStyle.fontSize.value)
                        .trackBounds { subtitleFrom = it }
                        .morphTo(progress, subtitleFrom, subtitleTo, smallSubtitleStyle.fontSize.value / bigSubtitleStyle.fontSize.value),
                )
            }
        }
        if (subtitleInline) {
            // 제목과 날짜를 한 줄에 — 아래 끝을 맞추고(큰 글자와 작은 글자의 글자 바닥이 거의 맞음), 줄 전체가 버튼 섬 앞에서 멈춥니다.
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 24.dp, top = bigTitleTop, end = 24.dp)
                    .then(if (titleRoom > 0.dp) Modifier.widthIn(max = titleRoom) else Modifier)
                    .wrapContentHeight(align = Alignment.Top, unbounded = true),
                verticalAlignment = Alignment.Bottom,
            ) {
                bigTitle(Modifier)
                Spacer(Modifier.width(16.dp))
                bigSubtitle(Modifier.weight(1f, fill = false).padding(bottom = 4.dp))
            }
        } else Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = bigTitleTop, end = 24.dp)
                .wrapContentHeight(align = Alignment.Top, unbounded = true),
        ) {
            // 제목 줄만 버튼 섬 앞에서 멈춥니다 — 날짜 줄은 버튼 아래라 끝까지 씁니다.
            bigTitle(if (titleRoom > 0.dp) Modifier.widthIn(max = titleRoom) else Modifier)
            bigSubtitle(Modifier)
        }
    }
}

/**
 * 접히는 동안 글자 폭을 섬 안 자리([to], 이미 말줄임된 폭)에 맞춰 줄여 갑니다 — 줄어든 글자가 섬보다 길면
 * (긴 부제목 "· 오프라인 · 동기화", 좁은 화면) 섬 밖으로 튀어나와 버튼 섬 밑에 깔렸습니다. 들어가면 아무것도 안 합니다.
 */
private fun Modifier.fitIntoSlot(progress: Float, to: Rect?, targetScale: Float): Modifier = layout { measurable, constraints ->
    val natural = measurable.maxIntrinsicWidth(androidx.compose.ui.unit.Constraints.Infinity)
    // 큰 글자와 작은 글자의 폭 비가 글자 크기 비와 꼭 같진 않아서(굵기·자간) 여유를 둡니다 — 안 그러면 들어가는 '급식'도 '급…'.
    val slot = if (to == null || progress <= 0f) Float.POSITIVE_INFINITY else to.width / targetScale * 1.12f
    val maxW = if (slot >= natural) constraints.maxWidth
    else (natural + (slot - natural) * progress).roundToInt().coerceIn(constraints.minWidth, constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(maxWidth = maxW))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/**
 * 높이가 고정된 바(하단 바·게시판 선택 바) 안의 라벨 스타일 — 시스템 글꼴 크기를 [maxScale] 배까지만 따릅니다.
 * 글꼴 200% 에서 라벨만 커지면 64dp 바 안에서 아이콘이 눌려 잘렸습니다 (삼성 하단 탭도 라벨 확대에 상한을 둡니다).
 */
@Composable
fun TextStyle.cappedFontScale(maxScale: Float = 1.3f): TextStyle {
    val density = LocalDensity.current
    if (density.fontScale <= maxScale) return this
    // 비선형 글꼴 확대(안드로이드 14+)에서도 정확하도록 원하는 픽셀 크기를 dp 로 정한 뒤 sp 로 되돌립니다.
    return with(density) {
        copy(
            fontSize = (fontSize.value * maxScale).dp.toSp(),
            lineHeight = if (lineHeight.isSp) (lineHeight.value * maxScale).dp.toSp() else lineHeight,
        )
    }
}

/** 배치될 때마다 루트 기준 사각형을 알립니다. 안쪽 graphicsLayer 변환은 여기 좌표에 포함되지 않습니다. */
private fun Modifier.trackBounds(onBounds: (Rect) -> Unit): Modifier = onGloballyPositioned { coords ->
    onBounds(Rect(coords.positionInRoot(), coords.size.toSize()))
}

/**
 * [from] 자리에 놓인 글자를 [progress] 만큼 [to] 자리로 옮기며 [targetScale] 까지 줄입니다.
 * 왼쪽 가운데를 기준으로 줄여, 왼쪽 정렬된 글자의 시작점이 그대로 목표 자리의 시작점으로 갑니다.
 */
private fun Modifier.morphTo(progress: Float, from: Rect?, to: Rect?, targetScale: Float): Modifier = graphicsLayer {
    if (from == null || to == null || progress <= 0f) return@graphicsLayer
    val scale = 1f + (targetScale - 1f) * progress
    transformOrigin = TransformOrigin(0f, 0.5f)
    scaleX = scale
    scaleY = scale
    translationX = (to.left - from.left) * progress
    translationY = (to.center.y - from.center.y) * progress
}

// MARK: - 아이콘 배지

/**
 * 지표 아이콘 배지 — 채도 높은 원 안에 흰 글리프 (삼성 헬스 "일일 활동"의 걸음·시간·칼로리 아이콘).
 */
@Composable
fun OneUiMetricIcon(
    painter: Painter,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painter, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

/**
 * 입력·선택 묶음을 담는 서리 카드 — 날짜 선택 알약, 칩 줄, 입력란처럼 카드 없이 배경 사진 위에 바로 놓이던 조작부용.
 * 사진 위에선 흰/검정 어느 쪽으로 맞춰도 글자가 묻혀서, 삼성 캘린더·리마인더처럼 반드시 판 위에 둡니다.
 * 안쪽 요소들이 좌우 [OneUi.PagePadding] 을 스스로 두므로 카드 안쪽 여백은 위아래만 줍니다.
 */
@Composable
fun OneUiFormCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    OneUiCard(
        modifier = modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 12.dp),
        content = content,
    )
}

/**
 * 목록 위의 칩 줄 — 게시판 분류·급식 요일처럼 목록을 거르는 칩들. 삼성 갤러리·노트의 필터 칩처럼 판 없이 놓이고(사진 위에선
 * 칩 하나하나가 작은 서리 알약, [OneUiChip]), 다 안 들어가면 가로로 조금 밀리는 대신 다음 줄로 넘어갑니다.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun OneUiChipStrip(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}
