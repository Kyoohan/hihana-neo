package com.skh.hihanaevo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skh.hihanaevo.ui.GlassDatePickerDialog
import com.skh.hihanaevo.ui.GlassTimePickerDialog
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiButton
import com.skh.hihanaevo.ui.OneUiButtonStyle
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiChip
import com.skh.hihanaevo.ui.OneUiDialog
import com.skh.hihanaevo.ui.OneUiDialogButton
import com.skh.hihanaevo.ui.OneUiDivider
import com.skh.hihanaevo.ui.OneUiFormCard
import com.skh.hihanaevo.ui.OneUiFullScreen
import com.skh.hihanaevo.ui.OneUiListItem
import com.skh.hihanaevo.ui.OneUiSwitch
import com.skh.hihanaevo.ui.OneUiTextField
import com.skh.hihanaevo.ui.onPageVariantColor
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private fun LocalDate.md(): String = "$monthValue/$dayOfMonth"

private fun LocalTime.hm(): String = "%02d:%02d".format(hour, minute)

/** 잔류 기간 한 줄 — "1/18~1/29" 처럼. */
private fun ClosedRange<LocalDate>.text(): String = "${start.md()}~${endInclusive.md()}"

/**
 * 홈 맨 위 — 겨울방학 잔류를 아직 고르지 않았으면 묻습니다(2026-12-19). 고르면 사라지고 방학 시간표 화면이 열려, 잔류하지 않는
 * 날의 수업·학원을 바로 넣을 수 있습니다. 나중에 바꾸는 곳은 일정 탭 → 시간표의 '방학 시간표' 단추.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WinterStayCard(today: LocalDate, onChosen: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stay = remember(WinterSchedule.revision) { WinterSchedule.stay(context) }
    if (stay != null || !WinterPlan.asksStay(today)) return
    OneUiCard(modifier = modifier.fillMaxWidth()) {
        Text("겨울방학에 잔류하나요?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            "잔류하는 기간엔 잔류 일과를, 나머지 방학엔 직접 넣은 수업·학원을 타임라인과 위젯에 보여 드려요. " +
                "1기 ${WinterPlan.stayFirst.text()} · 2기 ${WinterPlan.staySecond.text()}" +
                // 학교 공지(2026-12-18): 잔류 신청은 하이하나 설문, 12/18~12/27. 앱에서 고른 것이 신청이 되는 줄 알지 않게.
                (if (!today.isAfter(WinterPlan.stayApplyEnd)) "\n학교 잔류 신청은 ${WinterPlan.stayApplyEnd.md()}까지 하이하나 설문으로 따로 해야 해요." else ""),
            style = MaterialTheme.typography.bodySmall,
            color = onPageVariantColor(),
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WinterStay.entries.forEach { option ->
                OneUiChip(selected = false, onClick = {
                    scope.launch {
                        WinterSchedule.setStay(context, option)
                        onChosen()
                    }
                }, label = option.label)
            }
        }
    }
}

/** 방학 시간표 — 잔류 여부와 직접 넣은 방학 일정(되풀이 수업·학원) 목록. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VacationScreen(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { PlanStore.today() }
    val stay = remember(WinterSchedule.revision) { WinterSchedule.stay(context) }
    val classes = remember(WinterSchedule.revision) { WinterSchedule.classes(context) }
    var editing by remember { mutableStateOf<VacationClass?>(null) }
    var adding by remember { mutableStateOf(false) }

    OneUiFullScreen(title = "방학 시간표", onDismiss = onDismiss) { toolbar ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = toolbar.calculateTopPadding() + 4.dp, bottom = toolbar.calculateBottomPadding() + 24.dp),
        ) {
            SectionLabel("겨울방학 잔류")
            OneUiFormCard {
                FlowRow(
                    Modifier.padding(horizontal = OneUi.PagePadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WinterStay.entries.forEach { option ->
                        OneUiChip(selected = stay == option, onClick = { scope.launch { WinterSchedule.setStay(context, option) } }, label = option.label)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when (stay) {
                        null -> "잔류하는지 골라 주세요. 1기 ${WinterPlan.stayFirst.text()}, 2기 ${WinterPlan.staySecond.text()}."
                        WinterStay.NONE -> "방학 내내 아래 방학 일정만 보여 드려요."
                        else -> "잔류하는 동안(" + listOfNotNull(
                            "${WinterPlan.firstEntry.md()} 입소~${WinterPlan.stayFirst.endInclusive.md()}".takeIf { stay != WinterStay.SECOND },
                            "${WinterPlan.secondEntry.md()} 입소~${WinterPlan.staySecond.endInclusive.md()}".takeIf { stay != WinterStay.FIRST },
                        ).joinToString(", ") + ")엔 운영 계획의 잔류 일과를, 그 밖의 방학엔 아래 방학 일정을 보여 드려요. " +
                            "듣는 방과후 수업도 아래에 넣어 주세요(잔류하면 1과목 이상 필수)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = onPageVariantColor(),
                    modifier = Modifier.padding(horizontal = OneUi.PagePadding),
                )
                if (stay != null && stay != WinterStay.NONE) {
                    // 학교 사전 설문의 '주말 미잔류' — 삼성 설정 앱의 스위치 줄처럼 제목·설명 왼쪽, 스위치 오른쪽, 줄 전체가 눌림.
                    val weekendHome = remember(WinterSchedule.revision) { WinterSchedule.weekendHome(context) }
                    Spacer(Modifier.height(8.dp))
                    OneUiDivider()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { scope.launch { WinterSchedule.setWeekendHome(context, !weekendHome) } }
                            .padding(horizontal = OneUi.PagePadding, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("주말마다 귀가", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "금요일 석식 뒤 18~20시 귀가, 일요일 19~21시 귀교(석식 없음)",
                                style = MaterialTheme.typography.bodySmall,
                                color = onPageVariantColor(),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        OneUiSwitch(checked = weekendHome, onCheckedChange = { on -> scope.launch { WinterSchedule.setWeekendHome(context, on) } })
                    }
                }
            }
            Spacer(Modifier.height(18.dp))

            SectionLabel("방학 일정")
            OneUiFormCard {
                if (classes.isEmpty()) {
                    Text(
                        "방학 중 듣는 수업·학원을 넣어 두세요. 예: 이정환 통합과학 정규 · 매주 월 · 08:20–10:10",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onPageVariantColor(),
                        modifier = Modifier.padding(horizontal = OneUi.PagePadding, vertical = 6.dp),
                    )
                }
                classes.forEachIndexed { i, c ->
                    if (i > 0) OneUiDivider()
                    OneUiListItem(
                        title = c.title,
                        subtitle = listOfNotNull(
                            "${c.repeatText} ${c.start.hm()}–${c.end.hm()}",
                            "${c.from.md()}~${c.to.md()}",
                            c.place,
                        ).joinToString(" · "),
                        trailing = c.place?.takeIf { c.map }?.let { place ->
                            {
                                OneUiButton(
                                    text = "길찾기",
                                    onClick = { NaverMap.open(context, place) },
                                    style = OneUiButtonStyle.Neutral,
                                )
                            }
                        },
                        onClick = { editing = c },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OneUiButton(
                text = "방학 일정 추가",
                onClick = { adding = true },
                modifier = Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "${WinterPlan.shortTermStart.md()}~${SemesterCalendar.winterBreakCeremony.md()} 단축 수업(30분 교시, 오후 행사)은 학교 일정 운영표대로 " +
                    "자동으로 들어갑니다(16기·17기). 방학 일정은 이 기기에만 저장됩니다.",
                style = MaterialTheme.typography.bodySmall,
                color = onPageVariantColor(),
                modifier = Modifier.padding(horizontal = OneUi.PagePadding + 6.dp),
            )
        }
    }

    if (adding || editing != null) {
        VacationClassScreen(edit = editing, today = today, onDismiss = { adding = false; editing = null })
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = onPageVariantColor(),
        modifier = Modifier.padding(start = OneUi.PagePadding + 6.dp, bottom = 6.dp),
    )
}

/**
 * 방학 일정 추가·수정 — 제목, 장소, 반복 요일(여러 개), 시각(방과후 교시 단추로 채우기), 기간. 삼성 캘린더의 '반복 → 매주, 요일 고르기,
 * 종료 날짜'를 한 화면에 펼친 모양입니다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VacationClassScreen(edit: VacationClass?, today: LocalDate, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firstDay = remember { maxOf(today, WinterPlan.shortTermStart) }
    var title by remember { mutableStateOf(edit?.title ?: "") }
    var place by remember { mutableStateOf(edit?.place ?: "") }
    // 새 일정은 켜 둡니다 — 방학 일정은 대개 학교 밖(학원)이고, 끄는 스위치가 장소 바로 아래 보입니다.
    var map by remember { mutableStateOf(edit?.map ?: true) }
    var weekdays by remember { mutableStateOf(edit?.weekdays ?: emptySet()) }
    var start by remember { mutableStateOf(edit?.start ?: LocalTime.of(8, 20)) }
    var end by remember { mutableStateOf(edit?.end ?: LocalTime.of(10, 10)) }
    var from by remember { mutableStateOf(edit?.from ?: maxOf(today, WinterPlan.vacationStart)) }
    var to by remember { mutableStateOf(edit?.to ?: WinterPlan.vacationEnd) }
    var picking by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    // 요일을 아직 안 고른 것은 빨간 글 없이 '추가' 단추만 꺼 둡니다(처음 열자마자 오류가 뜨지 않게).
    val error = when {
        !end.isAfter(start) -> "끝 시각은 시작 시각 뒤여야 합니다"
        to.isBefore(from) -> "끝나는 날은 시작하는 날과 같거나 뒤여야 합니다"
        else -> null
    }
    val ready = title.isNotBlank() && weekdays.isNotEmpty() && error == null

    // 지금 시각이 방과후 몇 교시부터 몇 교시인지 — 단추 표시용. 1교시를 누른 뒤 2교시를 누르면 1–2교시로 늘어납니다.
    val selectedPeriods = WinterPlan.afterSchoolPeriods.filter { p ->
        val (s, e) = WinterPlan.afterSchoolTime(p)!!
        !s.isBefore(start) && !e.isAfter(end)
    }.takeIf { ps -> ps.isNotEmpty() && WinterPlan.afterSchoolTime(ps.first())!!.first == start && WinterPlan.afterSchoolTime(ps.last())!!.second == end }
        .orEmpty()

    fun tapPeriod(p: Int) {
        val range = if (selectedPeriods.isNotEmpty() && p == selectedPeriods.last() + 1) selectedPeriods.first()..p else p..p
        start = WinterPlan.afterSchoolTime(range.first)!!.first
        end = WinterPlan.afterSchoolTime(range.last)!!.second
    }

    OneUiFullScreen(title = if (edit != null) "방학 일정 수정" else "방학 일정 추가", onDismiss = onDismiss) { toolbar ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = toolbar.calculateTopPadding() + 4.dp, bottom = toolbar.calculateBottomPadding() + 24.dp),
        ) {
            OneUiFormCard {
                OneUiTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    label = "제목 (예: 이정환 통합과학 정규)",
                    modifier = Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OneUiTextField(
                    value = place,
                    onValueChange = { place = it.take(40) },
                    label = "장소 (선택)",
                    modifier = Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
                )
                if (place.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    OneUiListItem(
                        title = "네이버 지도 길찾기",
                        subtitle = "학교 안 교실이면 끄세요",
                        trailing = { OneUiSwitch(checked = map, onCheckedChange = { map = it }) },
                        onClick = { map = !map },
                    )
                    if (map) {
                        OneUiDivider()
                        OneUiListItem(
                            title = "네이버 지도에서 확인",
                            subtitle = "지점 이름까지 적으면 정확하게 찾습니다",
                            onClick = { NaverMap.open(context, place) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            OneUiFormCard {
                FieldLabel("반복 요일")
                // 캘린더 앱의 요일 고르기처럼 한 줄 일곱 칸.
                Row(Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VacationClass.DAY_NAMES.forEachIndexed { i, name ->
                        val day = i + 1
                        OneUiChip(
                            selected = day in weekdays,
                            onClick = { weekdays = if (day in weekdays) weekdays - day else weekdays + day },
                            label = name,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                FieldLabel("방과후 교시로 채우기")
                FlowRow(
                    Modifier.padding(horizontal = OneUi.PagePadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WinterPlan.afterSchoolPeriods.forEach { p ->
                        OneUiChip(selected = p in selectedPeriods, onClick = { tapPeriod(p) }, label = "${p}교시")
                    }
                }
                Spacer(Modifier.height(6.dp))
                OneUiDivider()
                OneUiListItem(title = "시작 시각", subtitle = start.hm(), onClick = { picking = "start" })
                OneUiDivider()
                OneUiListItem(title = "끝 시각", subtitle = end.hm(), onClick = { picking = "end" })
            }
            Spacer(Modifier.height(14.dp))

            OneUiFormCard {
                OneUiListItem(title = "시작하는 날", subtitle = from.long(), onClick = { picking = "from" })
                OneUiDivider()
                OneUiListItem(title = "끝나는 날", subtitle = to.long(), onClick = { picking = "to" })
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = OneUi.PagePadding + 6.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            OneUiButton(
                text = if (edit != null) "저장" else "추가",
                enabled = ready,
                onClick = {
                    scope.launch {
                        WinterSchedule.save(
                            context,
                            VacationClass(
                                id = edit?.id ?: WinterSchedule.newId(),
                                title = title.trim(),
                                place = place.trim().ifEmpty { null },
                                start = start,
                                end = end,
                                weekdays = weekdays,
                                from = from,
                                to = to,
                                map = map && place.isNotBlank(),
                            ),
                        )
                        onDismiss()
                    }
                },
                modifier = Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
            )
            if (edit != null) {
                Spacer(Modifier.height(10.dp))
                OneUiButton(
                    text = "방학 일정 삭제",
                    onClick = { confirmDelete = true },
                    style = OneUiButtonStyle.Neutral,
                    modifier = Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
                )
            }
        }
    }

    when (picking) {
        "start" -> GlassTimePickerDialog("시작 시각", start, { t ->
            // 길이는 그대로 두고 함께 옮깁니다(캘린더 앱들처럼).
            val length = java.time.Duration.between(start, end).toMinutes().coerceAtLeast(10)
            start = t
            end = t.plusMinutes(length).let { if (it.isBefore(t)) LocalTime.of(23, 59) else it }
            picking = null
        }, { picking = null })
        "end" -> GlassTimePickerDialog("끝 시각", end, { end = it; picking = null }, { picking = null })
        "from" -> GlassDatePickerDialog("시작하는 날", from, firstDay, WinterPlan.vacationEnd, { d ->
            from = d
            if (to.isBefore(d)) to = d
            picking = null
        }, { picking = null })
        "to" -> GlassDatePickerDialog("끝나는 날", to, from, WinterPlan.vacationEnd, { to = it; picking = null }, { picking = null })
    }

    if (confirmDelete && edit != null) {
        OneUiDialog(
            onDismissRequest = { confirmDelete = false },
            title = "이 방학 일정을 지울까요?",
            buttons = listOf(
                OneUiDialogButton("취소", { confirmDelete = false }),
                OneUiDialogButton("삭제", {
                    scope.launch {
                        WinterSchedule.delete(context, edit.id)
                        confirmDelete = false
                        onDismiss()
                    }
                }, destructive = true),
            ),
        ) {
            Text(edit.title, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = onPageVariantColor(),
        modifier = Modifier.padding(horizontal = OneUi.PagePadding),
    )
    Spacer(Modifier.height(6.dp))
}

private fun LocalDate.long(): String {
    val day = VacationClass.DAY_NAMES[dayOfWeek.value - 1]
    return "${year}년 ${monthValue}월 ${dayOfMonth}일 ($day)"
}
