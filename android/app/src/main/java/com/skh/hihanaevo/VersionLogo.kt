package com.skh.hihanaevo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

/**
 * 버전 로고 — 14부터 실크 무늬 판과 흰 경로 숫자, 이전 버전은 예전 글꼴 로고를 씁니다.
 * 업데이트 투어 첫 장, HiHana Evo 정보 화면, 변경 사항의 버전 묶음 머리에 씁니다.
 */
private enum class Emblem { SUN, SPARKLE, MOON, SEATS, PILL, GLASS, APP_ICON, NONE }

private class VersionStyle(val colors: List<Color>, val emblem: Emblem, val emblemColor: Color)

/** 13 이하의 색과 표식 — 예전 글꼴 로고를 그대로 유지합니다. */
private fun styleFor(major: Int): VersionStyle = when (major) {
    // 13 · 신청·내역을 앱 안에서, 귀가 기간 서울 날씨 — 맑은 하늘 파랑·청록에서 햇빛 노랑, 해
    13 -> VersionStyle(listOf(Color(0xFF4F9DFF), Color(0xFF35C2E0), Color(0xFFFFD27A)), Emblem.SUN, Color(0xFFFFC83D))
    // 12 · 앱 안 게시글과 AI 요약 — AI 요약 카드의 파랑·보라·분홍, 반짝이
    12 -> VersionStyle(listOf(Color(0xFF6EA8FF), Color(0xFFA78BFA), Color(0xFFF29FC8)), Emblem.SPARKLE, Color.White)
    // 11 · 심야면학 — 밤하늘 남색·보라, 달
    11 -> VersionStyle(listOf(Color(0xFF5B6CFF), Color(0xFF8E6BFF), Color(0xFFC6B6FF)), Emblem.MOON, Color(0xFFFFE08A))
    // 10 · 좌석 배치도 신청 — 파랑·청록, 좌석 격자
    10 -> VersionStyle(listOf(Color(0xFF3B82F6), Color(0xFF22B8CF), Color(0xFF5EEAD4)), Emblem.SEATS, Color(0xFF5EEAD4))
    // 9 · 실시간 일정(Now Bar) — 주황·분홍, 알약
    9 -> VersionStyle(listOf(Color(0xFFFF8A3D), Color(0xFFF7568A), Color(0xFFFFB86B)), Emblem.PILL, Color(0xFFFFB86B))
    // 8 · 새 앱 아이콘·테마 아이콘 — 초록, H 가 든 작은 앱 아이콘
    8 -> VersionStyle(listOf(Color(0xFF34C77B), Color(0xFF7BE0A8), Color(0xFFB5F2CE)), Emblem.APP_ICON, Color(0xFF34C77B))
    // 7 · 리퀴드 글래스 하단 바 — 하늘·흰 유리, 빛이 맺힌 유리 방울
    7 -> VersionStyle(listOf(Color(0xFF7CC4FF), Color(0xFFB8E0FF), Color(0xFFFFFFFF)), Emblem.GLASS, Color(0xFFB8E0FF))
    // 6 이하 · One UI 리디자인 시기 — 차분한 회청색
    else -> VersionStyle(listOf(Color(0xFF8A94A6), Color(0xFFB7C0CF), Color(0xFFDDE3EC)), Emblem.NONE, Color.White)
}

/** 설치된 버전의 로고 — 업데이트 투어·정보 화면. */
@Composable
fun VersionLogo(size: Dp, modifier: Modifier = Modifier) {
    VersionLogo(BuildConfig.VERSION_NAME.substringBefore('.').filter(Char::isDigit).toIntOrNull() ?: 12, size, modifier)
}

@Composable
fun VersionLogo(major: Int, size: Dp, modifier: Modifier = Modifier) {
    if (major >= 14) {
        SilkVersionLogo(major, size, modifier.semantics { contentDescription = "버전 $major" })
        return
    }
    val style = styleFor(major)
    val number = major.toString()
    val fontSize = (size.value * if (number.length > 1) 0.6f else 0.72f).sp
    val gradient = Brush.linearGradient(style.colors)
    Box(modifier.size(size).semantics { contentDescription = "버전 $major" }, contentAlignment = Alignment.Center) {
        // 뒤에 번지는 빛
        Canvas(Modifier.size(size)) {
            drawCircle(
                Brush.radialGradient(
                    0f to style.colors[0].copy(alpha = 0.45f),
                    0.55f to style.colors[1].copy(alpha = 0.18f),
                    1f to Color.Transparent,
                    center = Offset(this.size.width * 0.42f, this.size.height * 0.42f),
                    radius = this.size.minDimension * 0.5f,
                ),
            )
        }
        val text = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Black, letterSpacing = (-fontSize.value * 0.05f).sp)
        Text(number, style = text.copy(brush = gradient))
        // 유리 테두리 — 위가 밝고 아래로 옅어지는 흰 윤곽선.
        Text(
            number,
            style = text.copy(
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.08f))),
                drawStyle = Stroke(width = size.value * 0.012f),
            ),
        )
        Canvas(Modifier.size(size)) {
            val w = this.size.width
            // 윗면 반사광
            val arc = Path().apply {
                moveTo(w * 0.22f, w * 0.40f)
                quadraticTo(w * 0.5f, w * 0.29f, w * 0.78f, w * 0.40f)
            }
            drawPath(arc, Color.White.copy(alpha = 0.32f), style = Stroke(width = w * 0.016f, cap = StrokeCap.Round))
            drawEmblem(style.emblem, Offset(w * 0.8f, w * 0.22f), w, style.emblemColor, style.colors.last())
        }
    }
}

private fun DrawScope.drawEmblem(emblem: Emblem, c: Offset, w: Float, color: Color, accent: Color) {
    when (emblem) {
        Emblem.SUN -> {
            // 해 — 가운데 원과 여덟 줄기 빛.
            val r = w * 0.042f
            drawCircle(color, r, c)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val dx = kotlin.math.cos(a).toFloat()
                val dy = kotlin.math.sin(a).toFloat()
                drawLine(color, Offset(c.x + dx * r * 1.55f, c.y + dy * r * 1.55f), Offset(c.x + dx * r * 2.25f, c.y + dy * r * 2.25f), w * 0.014f, StrokeCap.Round)
            }
        }
        Emblem.SPARKLE -> {
            drawSparkle(c, w * 0.085f, color)
            drawSparkle(Offset(w * 0.9f, w * 0.34f), w * 0.035f, Color(0xFFF29FC8))
        }
        Emblem.MOON -> {
            val r = w * 0.075f
            // 초승달 — 큰 원에서 비껴 놓은 원을 빼서 (배경색과 무관하게) 오려 냅니다.
            val moon = Path().apply {
                op(
                    Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) },
                    Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(c.x + r * 0.45f, c.y - r * 0.3f), r * 0.85f)) },
                    androidx.compose.ui.graphics.PathOperation.Difference,
                )
            }
            drawPath(moon, color)
            drawSparkle(Offset(w * 0.9f, w * 0.34f), w * 0.028f, color)
        }
        Emblem.SEATS -> {
            val cell = w * 0.045f
            val gap = w * 0.018f
            for (row in 0 until 2) for (col in 0 until 3) {
                val filled = (row + col) % 2 == 0
                drawRoundRect(
                    if (filled) color else color.copy(alpha = 0.35f),
                    Offset(c.x - cell * 1.5f - gap + col * (cell + gap), c.y - cell - gap / 2 + row * (cell + gap)),
                    Size(cell, cell),
                    CornerRadius(cell * 0.3f),
                )
            }
        }
        Emblem.PILL -> {
            val h = w * 0.07f
            drawRoundRect(color, Offset(c.x - h * 1.4f, c.y - h / 2), Size(h * 2.8f, h), CornerRadius(h / 2))
            drawCircle(Color.White, h * 0.3f, Offset(c.x - h * 0.9f, c.y))
        }
        Emblem.GLASS -> {
            // 유리 방울 — 옅은 유리 안쪽, 흰 테두리, 왼쪽 위 반사 호, 오른쪽 아래 작은 반짝임.
            val r = w * 0.08f
            drawCircle(color.copy(alpha = 0.22f), r, c)
            drawCircle(Color.White.copy(alpha = 0.85f), r, c, style = Stroke(w * 0.008f))
            drawArc(
                Color.White,
                startAngle = 195f,
                sweepAngle = 75f,
                useCenter = false,
                topLeft = Offset(c.x - r * 0.65f, c.y - r * 0.65f),
                size = Size(r * 1.3f, r * 1.3f),
                style = Stroke(r * 0.2f, cap = StrokeCap.Round),
            )
            drawCircle(Color.White.copy(alpha = 0.8f), r * 0.13f, Offset(c.x + r * 0.38f, c.y + r * 0.4f))
        }
        Emblem.APP_ICON -> {
            // 앱 아이콘 — 둥근 사각형 안에 H 모노그램.
            val r = w * 0.075f
            drawRoundRect(color, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), CornerRadius(r * 0.45f))
            drawRoundRect(Color.White.copy(alpha = 0.6f), Offset(c.x - r, c.y - r), Size(r * 2, r * 2), CornerRadius(r * 0.45f), style = Stroke(w * 0.007f))
            val sw = r * 0.22f
            drawLine(Color.White, Offset(c.x - r * 0.4f, c.y - r * 0.45f), Offset(c.x - r * 0.4f, c.y + r * 0.45f), sw, StrokeCap.Round)
            drawLine(Color.White, Offset(c.x + r * 0.4f, c.y - r * 0.45f), Offset(c.x + r * 0.4f, c.y + r * 0.45f), sw, StrokeCap.Round)
            drawLine(Color.White, Offset(c.x - r * 0.4f, c.y), Offset(c.x + r * 0.4f, c.y), sw, StrokeCap.Round)
        }
        Emblem.NONE -> drawCircle(accent.copy(alpha = 0.8f), w * 0.03f, c)
    }
}

private fun DrawScope.drawSparkle(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x + r * 0.12f, center.y - r * 0.12f, center.x + r, center.y)
        quadraticTo(center.x + r * 0.12f, center.y + r * 0.12f, center.x, center.y + r)
        quadraticTo(center.x - r * 0.12f, center.y + r * 0.12f, center.x - r, center.y)
        quadraticTo(center.x - r * 0.12f, center.y - r * 0.12f, center.x, center.y - r)
        close()
    }
    drawPath(p, color)
}

private class VersionDigit(val width: Float, val outline: Path)

/**
 * 16 부터의 숫자 — Outfit(OFL, 굵기 800)의 0~9 윤곽을 64 높이로 옮긴 것(2026-12-02, 사용자가 시안 10종 중 고름).
 * 글꼴 파일은 넣지 않고 숫자 윤곽만 — 아이폰 VersionLogo 와 같은 경로. '1' 은 두 막대가 겹친 모양이라 NonZero 로 채웁니다
 * (EvenOdd 면 겹친 곳이 뚫림). 원 글꼴: github.com/google/fonts ofl/outfit, SIL Open Font License 1.1.
 */
private val outfitDigits by lazy {
    listOf(
        53.95f to "M27.07 64 Q19.32 64 13.2 59.91 Q7.08 55.83 3.54 48.58 Q0 41.33 0 31.92 Q0 22.51 3.49 15.31 Q6.99 8.11 13.06 4.07 Q19.14 0.02 26.9 0.02 Q34.74 0.02 40.85 4.06 Q46.96 8.11 50.45 15.31 Q53.95 22.52 53.95 32.02 Q53.95 41.49 50.45 48.71 Q46.96 55.92 40.9 59.96 Q34.83 64 27.07 64 Z M26.97 50.5 Q30.53 50.5 33.06 48.38 Q35.59 46.26 36.95 42.12 Q38.3 37.98 38.3 31.99 Q38.3 26.02 36.95 21.92 Q35.59 17.81 33.05 15.67 Q30.5 13.53 26.89 13.53 Q23.42 13.53 20.88 15.63 Q18.33 17.74 16.99 21.84 Q15.64 25.94 15.64 31.91 Q15.64 37.91 16.99 42.05 Q18.33 46.19 20.88 48.34 Q23.42 50.5 26.97 50.5 Z",
        27.23f to "M11.78 62.99 L11.78 1.03 L27.23 1.03 L27.23 62.99 Z M0 14.03 L0 1.03 L26.35 1.03 L26.35 14.03 Z",
        46.21f to "M0.37 54.5 L24.63 29.76 Q26.44 27.9 27.56 26.36 Q28.69 24.82 29.18 23.45 Q29.67 22.07 29.67 20.6 Q29.67 17.28 27.53 15.36 Q25.39 13.44 21.87 13.44 Q18.55 13.44 15.82 15.33 Q13.09 17.22 10.27 21.59 L0 12.48 Q3.78 6.34 9.65 3.18 Q15.51 0.02 23.07 0.02 Q29.8 0.02 34.71 2.46 Q39.61 4.89 42.27 9.38 Q44.92 13.88 44.92 19.99 Q44.92 23.64 43.97 26.76 Q43.02 29.87 40.9 32.88 Q38.78 35.9 35.33 39.27 L19.27 54.89 Z M0.37 62.99 L0.37 54.5 L13.42 49.99 L46.21 49.99 L46.21 62.99 Z",
        46.32f to "M21.37 64 Q14.86 64 9.33 61.77 Q3.8 59.54 0 55.39 L9.9 45.62 Q11.47 47.9 14.6 49.33 Q17.72 50.76 21.13 50.76 Q24.04 50.76 26.25 49.75 Q28.47 48.75 29.74 46.87 Q31.01 44.99 31.01 42.39 Q31.01 39.75 29.71 37.89 Q28.41 36.03 25.99 35.04 Q23.58 34.04 20.21 34.04 Q18.51 34.04 16.62 34.26 Q14.73 34.48 13.61 34.92 L20.43 26.4 Q23.18 25.7 25.5 25.22 Q27.82 24.73 29.67 24.73 Q34.39 24.73 38.16 26.94 Q41.93 29.15 44.13 33.21 Q46.32 37.28 46.32 42.85 Q46.32 49.12 43.23 53.89 Q40.14 58.67 34.53 61.33 Q28.93 64 21.37 64 Z M13.61 34.92 L13.61 26.42 L27.99 9.53 L44.97 9.53 L30.09 26.42 Z M4.24 14.03 L4.24 1.03 L44.97 1.03 L44.97 9.53 L33.17 14.03 Z",
        50.41f to "M0 41.8 L19.47 1.03 L36.21 1.03 L16.28 41.8 Z M0 50.34 L0 41.8 L4.61 37.34 L50.41 37.34 L50.41 50.34 Z M29.15 62.99 L29.15 25.72 L44.4 25.72 L44.4 62.99 Z",
        46.65f to "M21.78 64 Q15.4 64 9.6 61.77 Q3.8 59.54 0 55.39 L9.96 45.62 Q11.54 47.9 14.64 49.33 Q17.74 50.76 21.22 50.76 Q24.28 50.76 26.5 49.69 Q28.73 48.62 30 46.62 Q31.27 44.62 31.27 41.95 Q31.27 39.24 29.98 37.21 Q28.69 35.18 26.32 34.04 Q23.95 32.91 20.69 32.91 Q17.72 32.91 15.2 33.76 Q12.67 34.61 10.71 36.1 L12.21 26.13 Q14.53 24.69 16.37 23.74 Q18.2 22.79 20.26 22.34 Q22.31 21.89 25.11 21.89 Q32.16 21.89 36.94 24.73 Q41.71 27.58 44.18 32.27 Q46.65 36.97 46.65 42.54 Q46.65 48.81 43.59 53.68 Q40.53 58.54 34.98 61.27 Q29.43 64 21.78 64 Z M10.71 36.1 L4.54 30.53 L7.65 1.03 L21.61 1.03 L18.4 29.56 Z M9.53 14.03 L7.65 1.03 L43.24 1.03 L43.24 14.03 Z",
        47.0f to "M23.49 64 Q16.85 64 11.53 61.13 Q6.21 58.25 3.1 53.35 Q0 48.44 0 42.32 Q0 34.72 5.27 27.01 L23.01 1.03 L40.47 1.03 L20.34 28.93 L14.51 28.43 Q15.84 26.29 17.2 24.75 Q18.55 23.21 20.58 22.35 Q22.62 21.5 25.87 21.5 Q31.79 21.5 36.54 24.25 Q41.3 27.01 44.15 31.68 Q47 36.36 47 42.24 Q47 48.38 43.89 53.3 Q40.77 58.23 35.47 61.12 Q30.18 64 23.49 64 Z M23.49 50.76 Q25.96 50.76 27.89 49.61 Q29.83 48.46 30.93 46.43 Q32.03 44.4 32.03 41.84 Q32.03 39.29 30.93 37.27 Q29.83 35.24 27.89 34.11 Q25.96 32.97 23.49 32.97 Q21.02 32.97 19.09 34.12 Q17.15 35.27 16.06 37.28 Q14.97 39.29 14.97 41.84 Q14.97 44.4 16.06 46.43 Q17.15 48.46 19.09 49.61 Q21.02 50.76 23.49 50.76 Z",
        43.42f to "M8.02 62.99 L28.27 9.57 L43.42 9.57 L24.01 62.99 Z M0 14.03 L0 1.03 L43.42 1.03 L43.42 9.57 L38.68 14.03 Z",
        45.36f to "M22.68 64 Q15.8 64 10.71 61.63 Q5.62 59.26 2.81 55.13 Q0 51 0 45.71 Q0 41.21 1.72 37.66 Q3.43 34.11 6.53 31.79 Q9.64 29.48 13.66 28.69 L13.39 31.55 Q9.9 30.85 7.43 28.7 Q4.96 26.55 3.64 23.45 Q2.32 20.34 2.32 17.04 Q2.32 12.08 4.89 8.24 Q7.47 4.39 12.07 2.2 Q16.67 0 22.68 0 Q28.71 0 33.27 2.2 Q37.82 4.39 40.4 8.24 Q42.98 12.08 42.98 17.04 Q42.98 20.34 41.69 23.45 Q40.4 26.55 37.94 28.7 Q35.49 30.85 31.97 31.55 L31.64 28.69 Q35.75 29.48 38.84 31.79 Q41.93 34.11 43.65 37.66 Q45.36 41.21 45.36 45.71 Q45.36 51 42.56 55.13 Q39.77 59.26 34.67 61.63 Q29.56 64 22.68 64 Z M22.68 50.98 Q25 50.98 26.77 49.99 Q28.54 49.01 29.55 47.3 Q30.57 45.58 30.57 43.42 Q30.57 41.23 29.55 39.56 Q28.54 37.89 26.77 36.91 Q25 35.92 22.68 35.92 Q20.36 35.92 18.59 36.91 Q16.82 37.89 15.81 39.56 Q14.79 41.23 14.79 43.42 Q14.79 45.58 15.81 47.3 Q16.82 49.01 18.59 49.99 Q20.36 50.98 22.68 50.98 Z M22.68 24.84 Q25.35 24.84 27.04 23.15 Q28.73 21.46 28.73 18.86 Q28.73 16.19 27.04 14.44 Q25.35 12.7 22.68 12.7 Q20.04 12.7 18.3 14.38 Q16.56 16.06 16.56 18.73 Q16.56 21.33 18.3 23.09 Q20.04 24.84 22.68 24.84 Z",
        47.0f to "M6.53 62.99 L26.68 35.09 L32.49 35.59 Q31.16 37.71 29.8 39.27 Q28.45 40.82 26.46 41.67 Q24.47 42.52 21.13 42.52 Q15.3 42.52 10.5 39.77 Q5.7 37.01 2.85 32.33 Q0 27.64 0 21.78 Q0 15.64 3.12 10.72 Q6.25 5.79 11.57 2.91 Q16.89 0.02 23.51 0.02 Q30.22 0.02 35.51 2.9 Q40.79 5.77 43.9 10.66 Q47 15.56 47 21.7 Q47 29.3 41.73 37.01 L23.99 62.99 Z M23.51 31.05 Q25.98 31.05 27.91 29.9 Q29.85 28.76 30.94 26.73 Q32.03 24.71 32.03 22.18 Q32.03 19.6 30.94 17.58 Q29.85 15.56 27.91 14.41 Q25.98 13.26 23.51 13.26 Q21.04 13.26 19.11 14.41 Q17.17 15.56 16.07 17.58 Q14.97 19.6 14.97 22.18 Q14.97 24.73 16.07 26.74 Q17.17 28.76 19.12 29.9 Q21.06 31.05 23.51 31.05 Z",
    ).map { (width, outline) ->
        VersionDigit(width, PathParser().parsePathString(outline).toPath().apply { fillType = PathFillType.NonZero })
    }
}

/** 숫자 원형 — 64 높이의 굵은 띠, 속공간도 배경이 비치는 경로로 남깁니다. */
private val versionDigits by lazy {
    val outlines = listOf(
        "M21 0 C7 0 0 10 0 26 V38 C0 54 7 64 21 64 C35 64 42 54 42 38 V26 C42 10 35 0 21 0 Z " +
            "M21 13 C27 13 28 18 28 27 V37 C28 46 27 51 21 51 C15 51 14 46 14 37 V27 C14 18 15 13 21 13 Z",
        "M0 13 L14 2 Q17 0 20 0 H25 Q28 0 28 3 V61 Q28 64 25 64 H14 V18 L0 28 Z",
        "M1 7 Q10 0 22 0 C35 0 42 7 42 19 C42 30 34 36 26 42 L15 51 H42 V64 H0 V53 " +
            "C0 43 10 36 18 30 L24 25 Q28 22 28 18 Q28 12 21 12 Q11 12 3 20 Z",
        "M1 6 Q10 0 21 0 C34 0 41 7 41 17 Q41 27 32 31 C39 33 42 39 42 47 C42 58 35 64 21 64 " +
            "Q9 64 0 58 L3 45 Q11 52 20 52 Q29 52 29 45 Q29 38 18 38 H11 V26 H18 Q27 26 27 19 Q27 12 20 12 Q11 12 4 18 Z",
        "M23 0 H38 V37 H42 V50 H38 V64 H24 V50 H3 Q0 50 0 47 V36 Z M24 17 L12 37 H24 Z",
        "M3 0 H41 V13 H15 L14 24 Q18 23 23 23 C35 23 42 30 42 43 C42 57 33 64 20 64 " +
            "Q8 64 0 58 L3 45 Q11 52 19 52 Q28 52 28 44 Q28 36 18 36 Q10 36 1 40 Z",
        "M37 0 L40 12 C25 11 16 18 14 28 Q20 23 27 23 C37 23 42 31 42 42 C42 56 34 64 21 64 " +
            "C7 64 0 53 0 36 C0 14 14 0 37 0 Z M21 35 C16 35 14 39 14 43 C14 49 16 52 21 52 C26 52 28 49 28 43 C28 38 26 35 21 35 Z",
        "M3 0 H39 Q42 0 42 3 V11 L22 64 H7 L27 13 H0 V3 Q0 0 3 0 Z",
        "M21 0 C34 0 41 7 41 17 Q41 26 34 30 Q42 35 42 45 C42 57 34 64 21 64 C8 64 0 57 0 45 " +
            "Q0 35 8 30 Q1 25 1 17 C1 7 8 0 21 0 Z M21 11 C16 11 14 14 14 18 C14 23 17 25 21 25 " +
            "C25 25 28 23 28 18 C28 14 26 11 21 11 Z M21 36 C16 36 13 39 13 45 C13 50 16 53 21 53 C26 53 29 50 29 45 C29 39 26 36 21 36 Z",
        "M5 64 L2 51 C18 52 27 46 28 36 Q23 41 16 41 C5 41 0 33 0 22 C0 8 8 0 21 0 " +
            "C35 0 42 11 42 28 C42 50 28 64 5 64 Z M21 12 C16 12 14 15 14 21 C14 26 16 29 21 29 C26 29 28 25 28 21 C28 15 26 12 21 12 Z",
    )
    outlines.mapIndexed { digit, outline ->
        VersionDigit(
            if (digit == 1) 28f else 42f,
            PathParser().parsePathString(outline).toPath().apply { fillType = PathFillType.EvenOdd },
        )
    }
}

private class SilkPalette(
    val mint: Color,
    val cyan: Color,
    val blue: Color,
    val indigo: Color,
    val purple: Color,
    val gold: Color,
    val coral: Color,
    val pink: Color,
)

private val evoSilkPalette = SilkPalette(
    mint = Color(0xFF38EAA8),
    cyan = Color(0xFF25ACEA),
    blue = Color(0xFF0873F9),
    indigo = Color(0xFF2616D7),
    purple = Color(0xFF4925FB),
    gold = Color(0xFFFFE095),
    coral = Color(0xFFFF8B83),
    pink = Color(0xFFF24C9E),
)

// 15 · iOS 출시와 외출·외박 승인 알림 — 새벽 하늘(하늘색·남색)에서 복숭앗빛 아침으로.
private val dawnSilkPalette = SilkPalette(
    mint = Color(0xFF8FE3FF),
    cyan = Color(0xFF4FB3FF),
    blue = Color(0xFF3D7BFF),
    indigo = Color(0xFF1E2A8C),
    purple = Color(0xFF3A2E9E),
    gold = Color(0xFFFFD9A8),
    coral = Color(0xFFFF9E8A),
    pink = Color(0xFFE86AA6),
)

/**
 * 16 · 겹친 띠 (2026-12-02) — 14·15 는 같은 대각선 흐름에 색만 달랐습니다. 16 은 무늬 구조를 바꿉니다("색만 바꾸지는 마"):
 * 짙은 숲빛 바탕 위로 청록 띠가 숫자 뒤를 비스듬히 지나고, 호박색 띠가 아래에서 엇갈려 올라가 접힌 천처럼 겹칩니다.
 * 호박 띠는 숫자 아래로만 지나가게 했습니다 — 흰 숫자 뒤에 호박색이 오면 잘 안 읽힙니다. 오른쪽 위에는 민트빛 가는 띠.
 */
private object RibbonColors {
    val base0 = Color(0xFF0A3B34)
    val base1 = Color(0xFF0C5247)
    val base2 = Color(0xFF0B2F3F)
    val tealLight = Color(0xFF8BEAD3)
    val teal = Color(0xFF19B7A0)
    val tealDeep = Color(0xFF0B6B60)
    val goldLight = Color(0xFFFFE2A0)
    val amber = Color(0xFFF6A93B)
    val amberDeep = Color(0xFFC96A12)
    val mintLight = Color(0xFFC6F7E9)
    val mint = Color(0xFF5ED6BD)
}

/** 감긴 천의 한 단 — [rim] 은 접힌 가장자리의 빛, [body] 는 천, [core] 는 안쪽 단 밑으로 들어가는 그늘. */
private class CoilLayer(val center: Offset, val radius: Float, val rim: Color, val body: Color, val core: Color)

/**
 * 17 · 감긴 천 (2026-12-22) — 오른쪽 위로 말려 올라가는 비단이 네 단으로 겹칩니다. 겨울방학 버전이라 남보라 밤에서 얼음빛,
 * 눈빛으로 밝아집니다. 가장 밝은 단은 숫자에 닿지 않는 모서리에만 둡니다 — 흰 숫자 뒤가 밝으면 잘 안 읽힙니다.
 * 아이폰 VersionLogo 와 같은 값.
 */
private object CoilSilk {
    val base0 = Color(0xFF1B1147)
    val base1 = Color(0xFF2A1B78)
    val shadow = Color(0xFF0C0630)

    /** 바깥(아래)부터 안쪽(위) 순서. */
    val layers = listOf(
        CoilLayer(Offset(70f, 16f), 96f, rim = Color(0xFF5A3FC4), body = Color(0xFF35218C), core = Color(0xFF22145F)),
        CoilLayer(Offset(80f, 12f), 72f, rim = Color(0xFF8E72EE), body = Color(0xFF5A3DC2), core = Color(0xFF38258F)),
        CoilLayer(Offset(90f, 6f), 50f, rim = Color(0xFF93DDF5), body = Color(0xFF5277DB), core = Color(0xFF3F45B4)),
        CoilLayer(Offset(98f, -2f), 26.5f, rim = Color(0xFFFFFFFF), body = Color(0xFFDCE6FF), core = Color(0xFFA9BBF5)),
    )
}

/** 무늬 구조가 '감긴 천'인 버전 — 새 로고를 그리기 전의 다음 버전도 가장 최근 구조를 씁니다. */
private fun isCoil(major: Int) = major >= 17

/** 무늬 구조가 '겹친 띠'인 버전. */
private fun isRibbon(major: Int) = major == 16

/** 버전별 실크 색 — 새 버전은 한 줄을 더하고, 미정인 버전은 Evo 색을 씁니다. */
private val silkPalettes = mapOf(
    14 to evoSilkPalette,
    15 to dawnSilkPalette,
)

@Composable
private fun SilkVersionLogo(major: Int, size: Dp, modifier: Modifier) {
    val palette = silkPalettes[major] ?: evoSilkPalette
    // 16 부터는 Outfit 숫자, 14·15 는 예전 숫자 그대로.
    val outfit = major >= 16
    val digits = remember(major) { major.toString().map { (if (outfit) outfitDigits else versionDigits)[it.digitToInt()] } }
    Canvas(
        modifier.size(size).drawWithCache {
            // 100 기준 좌표 — 경로·브러시·윤곽선은 크기·밀도·색이 바뀔 때 캐시를 갱신합니다.
            val unit = this.size.minDimension / 100f
            val origin = Offset((this.size.width - unit * 100f) / 2f, (this.size.height - unit * 100f) / 2f)
            // 스쿼클 — 네 곡선이 같은 접선과 곡률로 이어지고 판은 전체 폭의 88%를 씁니다.
            val plate = Path().apply {
                moveTo(50f, 6f)
                cubicTo(90f, 6f, 94f, 10f, 94f, 50f)
                cubicTo(94f, 90f, 90f, 94f, 50f, 94f)
                cubicTo(10f, 94f, 6f, 90f, 6f, 50f)
                cubicTo(6f, 10f, 10f, 6f, 50f, 6f)
                close()
            }
            // 넓은 세 면 — 가운데 인디고 위로 차가운 천과 따뜻한 천을 부드럽게 겹칩니다.
            val coolSilk = Path().apply {
                moveTo(-10f, -12f)
                lineTo(82f, -12f)
                cubicTo(76f, 6f, 55f, 11f, 42f, 23f)
                cubicTo(24f, 39f, 25f, 57f, 40f, 69f)
                cubicTo(58f, 84f, 53f, 105f, 34f, 114f)
                lineTo(-10f, 114f)
                close()
            }
            val warmSilk = Path().apply {
                moveTo(94f, -12f)
                cubicTo(98f, 10f, 83f, 20f, 68f, 33f)
                cubicTo(49f, 50f, 52f, 70f, 70f, 82f)
                cubicTo(84f, 92f, 90f, 103f, 87f, 112f)
                lineTo(112f, 112f)
                lineTo(112f, -12f)
                close()
            }
            val coolEdge = Path().apply {
                moveTo(82f, -12f)
                cubicTo(76f, 6f, 55f, 11f, 42f, 23f)
                cubicTo(24f, 39f, 25f, 57f, 40f, 69f)
                cubicTo(58f, 84f, 53f, 105f, 34f, 114f)
            }
            val warmEdge = Path().apply {
                moveTo(94f, -12f)
                cubicTo(98f, 10f, 83f, 20f, 68f, 33f)
                cubicTo(49f, 50f, 52f, 70f, 70f, 82f)
                cubicTo(84f, 92f, 90f, 103f, 87f, 112f)
            }
            val silkEdges = listOf(coolEdge, warmEdge)
            val centerBrush = Brush.linearGradient(
                0f to palette.purple, 0.48f to palette.indigo, 0.82f to palette.purple, 1f to palette.blue,
                start = Offset(32f, 5f), end = Offset(65f, 104f),
            )
            val coolBrush = Brush.linearGradient(
                0f to palette.mint, 0.36f to palette.cyan, 0.72f to palette.blue, 1f to palette.indigo,
                start = Offset(12f, 8f), end = Offset(42f, 100f),
            )
            val warmBrush = Brush.linearGradient(
                0f to palette.gold, 0.42f to palette.coral, 1f to palette.pink,
                start = Offset(92f, 9f), end = Offset(68f, 100f),
            )
            // 비스듬한 넓은 반사 — 블러 없이 투명한 그라데이션으로 천의 굴곡만 살립니다.
            val reflection = Brush.linearGradient(
                0f to Color.Transparent, 0.32f to Color.Transparent,
                0.52f to Color.White.copy(alpha = 0.12f), 0.72f to Color.Transparent, 1f to Color.Transparent,
                start = Offset(8f, 25f), end = Offset(88f, 80f),
            )
            val sheen = Brush.linearGradient(
                0f to Color.Transparent, 0.3f to Color.White, 0.65f to Color.White.copy(alpha = 0.35f), 1f to Color.Transparent,
                start = Offset(50f, 4f), end = Offset(50f, 100f),
            )
            // 64dp에서는 광택을 줄입니다 — 띠는 크기와 무관하게 넓은 세 면만 남깁니다.
            val sheenStrength = 0.55f + 0.45f * ((this.size.minDimension / density - 64f) / 48f).coerceIn(0f, 1f)
            val softSheen = Stroke(1.8f)
            val middleSheen = Stroke(0.9f)
            val fineSheen = Stroke(0.32f)
            val border = Stroke(0.6f)
            val shadowEdge = Stroke(1.3f)
            val ink = Color(0xFF14233D)
            val rim = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.02f)),
                Offset(15f, 6f), Offset(85f, 94f),
            )
            // 16 · 겹친 띠 — 무늬 구조가 다른 버전만 씁니다.
            val ribbon = isRibbon(major)
            val ribbonBase = Brush.linearGradient(
                0f to RibbonColors.base0, 0.55f to RibbonColors.base1, 1f to RibbonColors.base2,
                start = Offset(20f, 6f), end = Offset(80f, 94f),
            )
            val tealBand = Path().apply {
                moveTo(-12f, 14f)
                cubicTo(25f, 10f, 70f, 38f, 112f, 50f)
                lineTo(112f, 86f)
                cubicTo(70f, 74f, 25f, 46f, -12f, 50f)
                close()
            }
            val tealEdge = Path().apply {
                moveTo(-12f, 14f)
                cubicTo(25f, 10f, 70f, 38f, 112f, 50f)
            }
            val tealBrush = Brush.linearGradient(
                0f to RibbonColors.tealLight, 0.3f to RibbonColors.teal, 1f to RibbonColors.tealDeep,
                start = Offset(40f, 21f), end = Offset(30f, 66f),
            )
            val amberBand = Path().apply {
                moveTo(-12f, 108f)
                cubicTo(25f, 94f, 70f, 72f, 112f, 48f)
                lineTo(112f, 86f)
                cubicTo(70f, 106f, 25f, 118f, -12f, 132f)
                close()
            }
            val amberEdge = Path().apply {
                moveTo(-12f, 108f)
                cubicTo(25f, 94f, 70f, 72f, 112f, 48f)
            }
            val amberBrush = Brush.linearGradient(
                0f to RibbonColors.goldLight, 0.35f to RibbonColors.amber, 1f to RibbonColors.amberDeep,
                start = Offset(60f, 70f), end = Offset(72f, 100f),
            )
            val mintBand = Path().apply {
                moveTo(34f, -12f)
                cubicTo(56f, 8f, 84f, 20f, 112f, 26f)
                lineTo(112f, -12f)
                close()
            }
            val mintBrush = Brush.linearGradient(
                0f to RibbonColors.mintLight.copy(alpha = 0.55f), 0.5f to RibbonColors.mint.copy(alpha = 0.35f), 1f to Color.Transparent,
                start = Offset(96f, 2f), end = Offset(70f, 26f),
            )
            val ribbonEdges = listOf(tealEdge, amberEdge)
            // 17 · 감긴 천 — 원마다 가장자리가 밝고 안쪽이 어두운 방사형 그라데이션.
            val coil = isCoil(major)
            val coilBase = Brush.linearGradient(
                listOf(CoilSilk.base0, CoilSilk.base1),
                start = Offset(10f, 90f), end = Offset(90f, 10f),
            )
            val coilBrushes = if (coil) CoilSilk.layers.map {
                Brush.radialGradient(
                    0f to it.core, 0.55f to it.core, 0.86f to it.body, 1f to it.rim,
                    center = it.center, radius = it.radius,
                )
            } else emptyList()
            val numberWidth = digits.sumOf { it.width.toDouble() }.toFloat() + (digits.size - 1) * 5f
            val numberScale = minOf(48f / 64f, 72f / numberWidth)
            val numberOrigin = Offset((100f - numberWidth * numberScale) / 2f, (100f - 64f * numberScale) / 2f)
            val number = Path().apply {
                fillType = if (outfit) PathFillType.NonZero else PathFillType.EvenOdd
                var x = 0f
                digits.forEach { digit ->
                    addPath(digit.outline, Offset(x, 0f))
                    x += digit.width + 5f
                }
            }
            val numberBrush = Brush.verticalGradient(
                0f to Color.White, 0.75f to Color.White, 1f to Color(0xFFF2F5FC),
                startY = 0f, endY = 64f,
            )
            onDrawBehind {
                withTransform({
                    translate(origin.x, origin.y)
                    scale(unit, unit, pivot = Offset.Zero)
                }) {
                    // 미세한 뒷단 — 밝은 바탕과 사진 위에서도 판의 경계만 가볍게 잡습니다.
                    withTransform({ translate(0f, 0.55f) }) {
                        drawPath(plate, ink.copy(alpha = 0.07f))
                        drawPath(plate, ink.copy(alpha = 0.035f), style = shadowEdge)
                    }
                    clipPath(plate) {
                        if (coil) {
                            drawPath(plate, coilBase)
                            CoilSilk.layers.forEachIndexed { i, layer ->
                                // 단마다 왼쪽 아래로 옅은 그림자 — 안쪽 단이 바깥 단 위에 얹힌 깊이.
                                drawCircle(CoilSilk.shadow, layer.radius, layer.center + Offset(-1.6f, 2f), alpha = 0.28f)
                                drawCircle(coilBrushes[i], layer.radius, layer.center)
                                drawCircle(Color.White, layer.radius, layer.center, alpha = 0.28f, style = fineSheen)
                            }
                        } else if (ribbon) {
                            drawPath(plate, ribbonBase)
                            drawPath(mintBand, mintBrush)
                            // 띠마다 아래로 옅은 그림자 — 천이 바탕 위에 한 겹씩 얹힌 깊이.
                            withTransform({ translate(0f, 1.6f) }) { drawPath(tealBand, Color.Black.copy(alpha = 0.2f)) }
                            drawPath(tealBand, tealBrush)
                            withTransform({ translate(0f, 1.8f) }) { drawPath(amberBand, Color.Black.copy(alpha = 0.24f)) }
                            drawPath(amberBand, amberBrush)
                        } else {
                            drawPath(plate, centerBrush)
                            drawPath(coolSilk, coolBrush)
                            drawPath(warmSilk, warmBrush)
                        }
                        // 감긴 천은 단마다 빛이 있어 넓은 반사와 띠 광택을 겹치지 않습니다.
                        if (!coil) drawPath(plate, reflection)
                        // 세 겹의 옅은 선 — 날카로운 테두리 대신 가장자리에서 짧게 사라지는 광택입니다.
                        for (edge in if (coil) emptyList() else if (ribbon) ribbonEdges else silkEdges) {
                            drawPath(edge, sheen, alpha = 0.04f * sheenStrength, style = softSheen)
                            drawPath(edge, sheen, alpha = 0.07f * sheenStrength, style = middleSheen)
                            drawPath(edge, sheen, alpha = 0.24f * sheenStrength, style = fineSheen)
                        }
                        drawPath(plate, rim, style = border)
                    }
                    drawPath(plate, ink.copy(alpha = 0.12f), style = border)
                    // 흰 경로 숫자 — 판 높이의 약 55%, 긴 버전 번호는 폭에 맞춰 함께 줄입니다.
                    withTransform({
                        translate(numberOrigin.x, numberOrigin.y)
                        scale(numberScale, numberScale, pivot = Offset.Zero)
                    }) {
                        withTransform({ translate(0f, 0.35f) }) {
                            drawPath(number, ink.copy(alpha = 0.14f))
                        }
                        drawPath(number, numberBrush)
                    }
                }
            }
        },
    ) {}
}
