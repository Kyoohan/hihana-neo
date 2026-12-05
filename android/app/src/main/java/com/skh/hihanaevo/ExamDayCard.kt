package com.skh.hihanaevo

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiButton
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiDialog
import com.skh.hihanaevo.ui.OneUiDialogButton
import com.skh.hihanaevo.ui.OneUiTextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/*
 * 홈의 '오늘 시험' 카드 — 시험 날(그리고 시험 전날 18시부터)엔 데일리 브리핑 자리에 이 카드가 대신 옵니다.
 * 브리핑 카드와 같은 새벽빛 판·글꼴·색([briefPalette])을 써서 같은 자리의 다른 내용으로 읽히게 합니다. 새 점(배지)은 달지 않습니다.
 */

/** 카드와 본인확인 창·새로 고침을 묶은 홈용 — 상태는 [ExamSchedule] 에서. */
@Composable
internal fun ExamDayCardHost(card: ExamSchedule.Card, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var askingPin by remember { mutableStateOf(false) }
    val pinNeeded by ExamSchedule.pinNeeded
    val loading by ExamSchedule.loading
    ExamDayCard(
        card = card,
        pinNeeded = pinNeeded,
        loading = loading,
        onVerify = { askingPin = true },
        onRefresh = {
            scope.launch {
                try {
                    ExamSchedule.fetch(context)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // 네트워크 오류 — 받아 둔 것은 그대로 두고 카드도 그대로.
                }
            }
        },
        modifier = modifier,
    )
    if (askingPin) ExamPinDialog(onDismiss = { askingPin = false })
}

@Composable
internal fun ExamDayCard(
    card: ExamSchedule.Card,
    pinNeeded: Boolean,
    loading: Boolean,
    onVerify: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = briefPalette()
    val shape = RoundedCornerShape(22.dp)
    // 접으면 카드 날짜(오늘·내일) 시험만, 펼치면 뒤에 남은 시험 날까지 — 데일리 브리핑과 같은 카드 전체 누르기·화살표(2026-12-05 요청).
    // 날짜가 바뀌면 다시 접힌 채로(브리핑과 같음).
    val expandable = card.later.isNotEmpty()
    var expanded by rememberSaveable(card.date) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (expanded) 180f else 0f, spring(dampingRatio = 0.8f, stiffness = 500f), label = "examChevron")
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(palette.colors))
            .border(1.dp, palette.edge, shape)
            .clickable(enabled = expandable, interactionSource = null, indication = null) { expanded = !expanded }
            .animateContentSize(spring(dampingRatio = 0.9f, stiffness = 520f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // 머리 — 데일리 브리핑과 같은 작은 줄: 아이콘 · '오늘 시험'/'내일 시험'/'시험 끝' · 날짜 · (남은 시험이 있으면) 화살표.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_edit_note), contentDescription = null, tint = palette.text, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                when {
                    card.finished -> "시험 끝"
                    card.tomorrow -> "내일 시험"
                    else -> "오늘 시험"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.sub,
                modifier = Modifier.weight(1f),
            )
            Text(dayLabel(card.date), style = MaterialTheme.typography.labelSmall, color = palette.sub)
            if (expandable) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "남은 시험 접기" else "남은 시험 펼치기",
                    tint = palette.sub,
                    modifier = Modifier.size(18.dp).rotate(turn),
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        val done = card.doneText
        if (done != null) {
            Text(done, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = palette.text)
            if (expanded) LaterDays(card.later, palette)
        } else {
            card.rows.forEach { row -> ExamRow(row, card.known, palette) }
            if (expanded) LaterDays(card.later, palette)

            if (!card.known) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "개별 공지에 고사장이 올라오면 과목과 고사장이 표시됩니다",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.sub,
                )
            }
            if (pinNeeded && !card.known) {
                Spacer(Modifier.height(10.dp))
                OneUiButton(
                    text = "본인확인번호로 고사장 불러오기",
                    onClick = onVerify,
                    enabled = !loading,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                // 새로 고침은 언제나 — 받는 기간이 아니어도, 오늘 이미 받았어도.
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    OneUiTextButton(
                        text = if (loading) "불러오는 중" else "고사장 다시 불러오기",
                        onClick = onRefresh,
                        enabled = !loading,
                        color = palette.sub,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/** "12/16(수)". */
private fun dayLabel(date: LocalDate): String =
    "${date.monthValue}/${date.dayOfMonth}(${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN)})"

/**
 * 펼쳤을 때 — 뒤에 남은 시험 날마다 날짜 한 줄과 그날 교시. 그날 줄은 굵기·'입실' 표시 없이 같은 무게로(다음 할 일은 카드 날짜의 줄뿐).
 * 날짜 사이 간격은 삼성 캘린더 일정 목록처럼 날짜 머리로만 나눕니다(구분선 없음).
 */
@Composable
private fun LaterDays(days: List<ExamSchedule.UpcomingDay>, palette: BriefPalette) {
    days.forEach { day ->
        Spacer(Modifier.height(10.dp))
        Text(dayLabel(day.date), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.sub)
        day.rows.forEach { row -> ExamRow(row, day.known, palette, plain = true) }
    }
}

/**
 * 한 줄 — 교시 · 시각 · 과목 · 고사실. 지난 교시는 흐리게, 지금·다음 교시는 굵게와 작은 표시("시험 중"·"8:10 입실").
 * [plain] 이면(펼친 뒤의 날) 상태 표시 없이.
 */
@Composable
private fun ExamRow(row: ExamSchedule.CardRow, known: Boolean, palette: BriefPalette, plain: Boolean = false) {
    val faded = !plain && row.state == ExamSchedule.RowState.PAST
    val strong = !plain && (row.state == ExamSchedule.RowState.NOW || row.state == ExamSchedule.RowState.NEXT)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).alpha(if (faded) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${row.period}교시",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.text,
            modifier = Modifier.width(44.dp),
        )
        Text(
            "${ExamSchedule.clock(row.start)}–${ExamSchedule.clock(row.end)}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.sub,
            maxLines = 1,
            modifier = Modifier.width(84.dp),
        )
        Column(Modifier.weight(1f)) {
            if (known) {
                Text(
                    row.subject.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (strong) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                row.room?.let {
                    Text("$it 고사실", style = MaterialTheme.typography.labelSmall, color = palette.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text("${ExamSchedule.clock(row.entry)} 입실", style = MaterialTheme.typography.labelMedium, color = palette.sub, maxLines = 1)
            }
        }
        val tag = if (plain) null else when (row.state) {
            ExamSchedule.RowState.NOW -> "시험 중"
            ExamSchedule.RowState.NEXT -> if (known) "${ExamSchedule.clock(row.entry)} 입실" else "다음"
            else -> null
        }
        tag?.let {
            Spacer(Modifier.width(6.dp))
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                modifier = Modifier.clip(CircleShape).background(palette.chip).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/**
 * 본인확인번호 창 — 상벌점 화면과 같은 입력([PortalPinForm])을 One UI 다이얼로그에. 확인되면 개별 공지를 다시 받고 닫힙니다.
 * 번호는 확인 요청에만 쓰고 저장하지 않습니다(상벌점과 같음).
 */
@Composable
internal fun ExamPinDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    fun submit() {
        if (pin.length != 6 || verifying) return
        verifying = true
        error = null
        val entered = pin
        scope.launch {
            val message = ExamSchedule.verifyAndFetch(context, entered)
            verifying = false
            pin = ""
            if (message == null) onDismiss() else error = message
        }
    }
    OneUiDialog(
        onDismissRequest = { if (!verifying) onDismiss() },
        title = "본인확인번호",
        buttons = listOf(
            OneUiDialogButton("취소", onDismiss, enabled = !verifying),
            OneUiDialogButton("확인", { submit() }, enabled = pin.length == 6 && !verifying, busyText = if (verifying) "확인 중" else null),
        ),
    ) {
        PortalPinForm(
            description = "포털이 개별 공지를 열 때 본인확인번호 6자리를 묻습니다. 맞은 번호는 비밀번호처럼 이 기기에 암호화해 두고, 다음부터 자동으로 넣습니다.",
            pin = pin,
            onPinChange = { pin = it; error = null },
            error = error,
            verifying = verifying,
            onSubmit = { submit() },
            showTitle = false,
            showButton = false,
        )
    }
}

// MARK: - 신청 화면의 시험 기간 안내

/** 시험 기간 안내를 띄우는 신청 화면. */
internal enum class ApplyNoticeKind { LIBRARY, STUDY_ROOM, CLASSROOM }

/**
 * 신청 화면 맨 위 한 줄 — 연수 자료 규칙(시험 날 08~14시는 전날 1타임 좌석, 14:10~21시는 당일 1타임 좌석, 도서관 2타임 사용 불가,
 * 교과교실은 시험 주 전 목요일 0타임부터 시험 끝날까지 사용 금지). 띄우는 때는 [SemesterCalendar.noticePeriod](그 목요일 ~ 시험 끝날).
 * 기말고사도 중간고사와 같은 규칙이라고 **가정**합니다.
 */
internal fun examApplyNotice(kind: ApplyNoticeKind, today: LocalDate, grade: Int): String? {
    val period = SemesterCalendar.noticePeriod(today, grade) ?: return null
    fun md(d: LocalDate) = "${d.monthValue}/${d.dayOfMonth}"
    return when (kind) {
        ApplyNoticeKind.LIBRARY -> "시험 기간 · 시험 날 8~14시는 전날 1타임 좌석, 14:10~21시는 당일 1타임 좌석을 씁니다. 도서관 2타임은 쓸 수 없습니다."
        ApplyNoticeKind.STUDY_ROOM -> "시험 기간 · 시험 날 8~14시는 전날 1타임 좌석, 14:10~21시는 당일 1타임 좌석을 씁니다."
        ApplyNoticeKind.CLASSROOM -> "시험 기간 · 교과교실은 ${md(period.classroomBanStart)}(목) 0타임부터 ${md(period.end)} 시험 끝날까지 쓸 수 없습니다."
    }
}

/** 신청 화면 맨 위의 시험 기간 안내 카드 — 기간이 아니면 아무것도 그리지 않습니다. */
@Composable
internal fun ExamApplyNotice(kind: ApplyNoticeKind) {
    val context = LocalContext.current
    val grade by produceState<Int?>(null) { value = PlanStore.studentGrade(context) }
    val text = grade?.let { examApplyNotice(kind, PlanStore.today(), it) } ?: return
    OneUiCard(
        Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
    Spacer(Modifier.height(12.dp))
}
