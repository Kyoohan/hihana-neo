package com.skh.hihanaevo

import com.skh.hihanaevo.ui.onPageVariantColor
import android.content.Context
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.MaterialExtraIcons
import com.skh.hihanaevo.ui.AppIcons
import com.skh.hihanaevo.ui.isDark

/**
 * 큰 화면(가로 태블릿) 내비게이션 — 갤럭시 탭의 삼성 시계·캘린더·내 파일을 재서 맞춘 틀입니다.
 * - 화면 왼쪽 10dp 안쪽에 뜬 둥근 패널, 펼치면 폭 300dp(시계 side_panel 과 같은 값), 접으면 72dp 아이콘 레일
 * - 맨 위 64dp 줄에 메뉴(≡) 버튼 — 눌러 펼치기·접기, 상태는 기억합니다
 * - 항목은 아이콘 칸 48dp + 이름, 고른 항목은 둥근 바탕으로 표시 (시계의 navigation_item_layout)
 * - 아래쪽 묶음은 모든 탭 공통인 알리미·설정 (내 파일의 휴지통·저장공간 관리 자리)
 * 폰의 하단 바·오른쪽 위 버튼 섬은 이 모드에서 쓰지 않습니다.
 */
object SidePanel {
    val Inset = 10.dp
    val ExpandedWidth = 300.dp
    val CollapsedWidth = 72.dp
    private const val PREFS = "large_screen"
    private const val KEY_OPEN = "side_panel_open"

    fun isOpen(context: Context, default: Boolean): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_OPEN, default)

    fun setOpen(context: Context, open: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_OPEN, open).apply()
    }
}

/**
 * 패널이 차지하는 가로 공간(왼쪽 여백 포함)의 목표값 — 콘텐츠는 이만큼 오른쪽에서 시작합니다. 애니메이션 중간값이 아니라
 * 목표값이라, 펼치고 접는 동안 화면 전체가 프레임마다 다시 계산되지 않습니다(패널 폭 애니메이션은 패널 안에서만 읽음).
 */
fun sidePanelSpace(open: Boolean): Dp = SidePanel.Inset + if (open) SidePanel.ExpandedWidth else SidePanel.CollapsedWidth

/** 겹쳐 뜬 패널 바깥의 가림막 — 투명도는 그리기 단계에서만 읽고, 펼쳐져 있을 때만 눌러서 닫힙니다. */
@Composable
fun SidePanelScrim(open: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val alpha = androidx.compose.animation.core.animateFloatAsState(if (open) 0.35f else 0f, label = "panelScrim")
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value }
            .background(Color.Black)
            .then(if (open) Modifier.pointerInput(Unit) { detectTapGestures { onClose() } } else Modifier),
    )
}

@Composable
fun AppSidePanel(
    selected: Int,
    onSelect: (Int) -> Unit,
    open: Boolean,
    onToggle: () -> Unit,
    alimUnread: Int,
    onOpenAlim: () -> Unit,
    onOpenSettings: () -> Unit,
    /** 통합 검색 — 알리미·설정과 같은 아래 묶음 맨 위에. */
    onOpenSearch: () -> Unit,
    /** 타임라인 — 홈 바로 아래. 탭이 아니라 콘텐츠 위에 덮이는 화면이라 따로 고른 상태를 받습니다. */
    timelineSelected: Boolean,
    onOpenTimeline: () -> Unit,
    /** 폰 '전체'(⊞)에만 있던 열 곳 — 태블릿에서 열 길이 없던 것(2026-12-19 사용자 제보). */
    onOpenWeather: () -> Unit,
    onOpenPenalty: () -> Unit,
    onOpenHanaNews: () -> Unit,
    showDev: Boolean,
    modifier: Modifier = Modifier,
    opaque: Boolean = false,
    /**
     * 아래 묶음(알리미·설정)을 패널에 둘지 — 가로로 눕힌 폰(높이 ~410dp)에선 패널에 다 들어가지 않아 아래 묶음이 화면 밖으로
     * 밀려 설정을 열 수 없었습니다. 그땐 호출부가 헤더 오른쪽 버튼 줄에 둘을 놓고 여기선 빼며, 항목도 조금 낮춥니다.
     */
    compact: Boolean = false,
) {
    // 폭 애니메이션은 이 안에서만 — 측정(layout)·그리기(graphicsLayer) 단계에서 읽어, 펼치고 접는 동안 다시 구성하지 않습니다.
    val widthState = animateDpAsState(
        if (open) SidePanel.ExpandedWidth else SidePanel.CollapsedWidth,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
        label = "sidePanelWidth",
    )
    val labels = if (showDev) TabIndex.titles + "Dev" else TabIndex.titles
    // 이름은 패널이 거의 다 펼쳐졌을 때 나타납니다 — 반쯤 접힌 폭에서 잘린 글자가 보이지 않게.
    val labelAlpha = { ((widthState.value - SidePanel.CollapsedWidth) / (SidePanel.ExpandedWidth - SidePanel.CollapsedWidth) * 1.6f - 0.6f).coerceIn(0f, 1f) }
    OneUiCard(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = SidePanel.Inset, top = 8.dp, bottom = SidePanel.Inset)
            .layout { measurable, constraints ->
                val w = widthState.value.roundToPx()
                val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .fillMaxHeight(),
        shape = RoundedCornerShape(26.dp),
        // 재질 카드(배경이 비침) 대신 불투명한 한 단계 밝은 면 — 겹쳐 뜬 패널 뒤의 글자가 비치지 않게.
        color = if (opaque) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(if (compact) 48.dp else 56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Menu, contentDescription = if (open) "메뉴 접기" else "메뉴 펼치기")
            }
            Text(
                "HiHana Evo",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(start = 4.dp).graphicsLayer { alpha = labelAlpha() },
            )
        }
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        // 열 곳 목록 — 남은 높이를 다 쓰고, 넘칠 때만 스크롤(다 들어오면 움직이지 않음). 아래 묶음은 늘 맨 아래에 붙어 있습니다.
        // 다 들어가지 않으면 먼저 항목 높이를 52→48dp 로 줄이고(가로 태블릿 800dp 에서 열 곳 10개가 꼭 들어감), 그래도 넘칠 때만 스크롤.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f)) {
        val tight = compact || maxHeight < 52.dp * (labels.size + 4)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        labels.forEachIndexed { index, label ->
            val on = index == selected && !timelineSelected
            PanelItem(label = label, selected = on, labelAlpha = labelAlpha, compact = tight, onClick = { onSelect(index) }) {
                NavIcon(index, if (on) MaterialTheme.colorScheme.onSurface else onPageVariantColor(), selected = on)
            }
            if (index == 0) {
                PanelItem(label = "타임라인", selected = timelineSelected, labelAlpha = labelAlpha, compact = tight, onClick = onOpenTimeline) {
                    com.skh.hihanaevo.ui.TabIconFor(com.skh.hihanaevo.ui.EVO_NAV_SLOTS[1], com.skh.hihanaevo.ui.IconStyleStore.style,
                        if (timelineSelected) MaterialTheme.colorScheme.onSurface else onPageVariantColor(), timelineSelected)
                }
            }
        }
        // 폰 '전체'의 나머지 — 탭이 아니라 화면 위에 덮이는 곳이라 고른 표시는 없습니다(삼성 내 파일의 '휴지통'처럼).
        val tint = onPageVariantColor()
        PanelItem(label = "날씨", selected = false, labelAlpha = labelAlpha, compact = tight, onClick = onOpenWeather) {
            Icon(androidx.compose.ui.graphics.vector.rememberVectorPainter(AppIcons.block("weather") ?: MaterialExtraIcons.WbSunny), contentDescription = null, tint = tint)
        }
        PanelItem(label = "상벌점", selected = false, labelAlpha = labelAlpha, compact = tight, onClick = onOpenPenalty) {
            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_merit), contentDescription = null, tint = tint)
        }
        PanelItem(label = "하나뉴스", selected = false, labelAlpha = labelAlpha, compact = tight, onClick = onOpenHanaNews) {
            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_newspaper), contentDescription = null, tint = tint)
        }
        }
        }
        if (compact) return@OneUiCard
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            thickness = 0.8.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        PanelItem(label = "통합 검색", selected = false, labelAlpha = labelAlpha, onClick = onOpenSearch) {
            Icon(Icons.Default.Search, contentDescription = "통합 검색", tint = onPageVariantColor())
        }
        PanelItem(label = "알리미", selected = false, labelAlpha = labelAlpha, onClick = onOpenAlim) {
            BadgedBox(badge = {
                if (alimUnread > 0) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) { Text(if (alimUnread > 99) "99+" else "$alimUnread") }
                }
            }) { Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_inbox), contentDescription = "알리미", tint = onPageVariantColor()) }
        }
        PanelItem(label = "설정", selected = false, labelAlpha = labelAlpha, onClick = onOpenSettings) {
            Icon(Icons.Outlined.Settings, contentDescription = "설정", tint = onPageVariantColor())
        }
    }
}

@Composable
private fun ColumnScope.PanelItem(
    label: String,
    selected: Boolean,
    labelAlpha: () -> Float,
    onClick: () -> Unit,
    compact: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .padding(vertical = if (compact) 2.dp else 3.dp)
            .fillMaxWidth()
            .height(if (compact) 44.dp else 46.dp)
            .clip(shape)
            .background(if (selected) scheme.onSurface.copy(alpha = if (scheme.isDark) 0.12f else 0.07f) else Color.Transparent)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { icon() }
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.padding(start = 4.dp).graphicsLayer { alpha = labelAlpha() },
        )
    }
}

/**
 * 큰 화면 헤더 — 접히지 않는 한 줄(삼성 캘린더 툴바 74dp 와 비슷한 높이). 왼쪽은 제목·날짜, 오른쪽은 이 탭의 버튼들.
 * 폰처럼 큰 제목이 스크롤에 따라 접히는 구조는 넓은 화면에서 위쪽 여백만 크게 남겨 쓰지 않습니다.
 */
@Composable
fun LargeScreenHeader(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 8.dp)
            .height(72.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = onPageVariantColor(),
                    maxLines = 1,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), content = actions)
    }
}

/**
 * 폰은 전체 화면([OneUiFullScreen]), 큰 화면의 두 칸 오른쪽에서는 같은 내용을 칸 안에 바로 그립니다 — 칸 위에 제목 한 줄과
 * 버튼만 두고 뒤로 가기는 없습니다(왼쪽 목록에서 다른 항목을 고르면 바뀜). 내역·알리미 원문처럼 두 곳에서 쓰는 화면용.
 */
@Composable
fun PaneOrFullScreen(
    embedded: Boolean,
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.BoxScope.(PaddingValues) -> Unit,
) {
    if (!embedded) {
        com.skh.hihanaevo.ui.OneUiFullScreen(title = title, onDismiss = onDismiss, subtitle = subtitle, actions = actions, content = content)
        return
    }
    Column(Modifier.fillMaxSize()) {
        PaneTitle(title, subtitle, actions)
        Box(Modifier.weight(1f).fillMaxWidth()) { content(PaddingValues(bottom = 16.dp)) }
    }
}

/** 두 칸 오른쪽 칸의 제목 줄 — 굵은 제목(+ 부제)과 오른쪽 버튼. */
@Composable
fun PaneTitle(title: String, subtitle: String? = null, actions: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = onPageVariantColor(), maxLines = 1)
            }
        }
        if (actions != null) Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}
