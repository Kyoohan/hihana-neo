package com.skh.hihanaevo

import com.skh.hihanaevo.ui.onPageVariantColor
import android.content.Context
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.glance.appwidget.updateAll
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiChip
import com.skh.hihanaevo.ui.OneUiChipStrip
import com.skh.hihanaevo.ui.OneUiDialog
import com.skh.hihanaevo.ui.OneUiDialogButton
import com.skh.hihanaevo.ui.OneUiDivider
import com.skh.hihanaevo.ui.OneUiGroupColumn
import com.skh.hihanaevo.ui.OneUiListItem
import com.skh.hihanaevo.ui.OneUiSectionTitle
import com.skh.hihanaevo.ui.OneUiTextField

/**
 * Dev 탭 (디버그 빌드 전용) — 새로 넣은 기능을 조건 없이 바로 열어 볼 수 있는 버튼 모음.
 * 설치·업데이트 직후에만 뜨는 안내, 특정 시간에만 뜨는 알림 같은 것을 기다리지 않고 확인하는 용도입니다.
 */
@Composable
fun DevTab(
    contentPadding: PaddingValues,
    onShowExactAlarmPrompt: () -> Unit,
    onRefreshLive: () -> Unit,
    onStartTour: (TourKind) -> Unit,
    /** 학사일정을 캐시 무시하고 새로 받기 — 걸린 시간을 토스트로. 시트엔 끌어내려 새로고침이 없어 확인용으로. */
    onReloadSchedule: () -> Unit = {},
    /** 설정 화면의 목록 항목 안에 들어갈 때 — 자기 스크롤 없이 내용 높이만큼. */
    embedded: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showingOpening by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // 업데이트 화면 미리 보기 — 1 = 지금 모양, 2 = 리본 로고 안.
    var updaterPreview by remember { mutableStateOf<Int?>(null) }
    // 결과 안내 — (제목, 내용).
    var devNotice by remember { mutableStateOf<Pair<String, String>?>(null) }
    Column(
        if (embedded) Modifier.fillMaxWidth()
        else Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            // contentPadding 에 이미 좌우 페이지 여백이 들어 있어 더하지 않습니다 — 두 번 받아 다른 탭보다 좁았습니다.
            .padding(contentPadding),
    ) {
        Text(
            "디버그 빌드 ${BuildConfig.VERSION_NAME} (${BuildConfig.DEV_BUILD})",
            style = MaterialTheme.typography.bodySmall,
            color = onPageVariantColor(),
        )
        Spacer(Modifier.height(8.dp))

        OneUiSectionTitle("첫 실행 투어")
        OneUiGroupColumn {
            OneUiListItem(
                title = "새로 설치 투어",
                subtitle = "오프닝 → 환영 화면(유리 방울) → 개요(앱 전체 그림) → 새 조작법 → 위젯 … 개인정보 보호 → 권한 → 로그인 → 완료 (이미 허용한 권한이면 그 장은 빠짐 · dev 빌드만 건너뛰기 가능)",
                onClick = { onStartTour(TourKind.WELCOME) },
            )
            OneUiDivider()
            OneUiListItem(
                title = "새 기능 투어 (14.x·15.0·15.1 → 15.2)",
                subtitle = "오프닝 없이 — (14.3 투어를 못 봤으면 클래스룸 과제·내 일정·날씨·그 밖에) · 하루 전체 Now Bar (+ 막대 모양 고르기) · 외출·외박 승인 알림 · 그 밖에 (+ 권한) (+ 클래스룸 미연결이면 연결)",
                onClick = { onStartTour(TourKind.WHATS_NEW) },
            )
            OneUiDivider()
            OneUiListItem(
                title = "오프닝 애니메이션만",
                subtitle = "HiHana Evo — 리본 세 갈래가 날아와 로고로 펼쳐지는 투어 첫 장면 (누르면 닫힘)",
                onClick = { showingOpening = true },
            )
            OneUiDivider()
            OneUiListItem(
                title = "업데이트 화면 보기 — 지금 모양",
                subtitle = "유리 카드 · 버전 로고 · 리본 빛깔 막대. 받지 않고 진행만 흉내 내요(약 7초, 뒤로 가기로 닫기)",
                onClick = { updaterPreview = 1 },
            )
            OneUiDivider()
            OneUiListItem(
                title = "업데이트 화면 보기 — 리본 로고 안",
                subtitle = "리본이 로고로 감싸졌다 풀렸다 하며 받는 중을 대신하고, 아래에 새로운 점",
                onClick = { updaterPreview = 2 },
            )
        }
        updaterPreview?.let { kind ->
            // 진짜로 받지 않고 진행만 흉내 — 처음 0.8초는 크기를 모르는 '준비하는 중', 그다음 6초에 걸쳐 0→100%, 다 차면 닫힘.
            val info = remember {
                val entry = CHANGELOG.firstOrNull()
                UpdateInfo(
                    versionName = entry?.version ?: BuildConfig.VERSION_NAME.removeSuffix("-dev"),
                    apkUrl = "",
                    notes = entry?.items.orEmpty().joinToString("\n") { "- $it" },
                    publishedAt = null,
                )
            }
            var progress by remember(kind) { mutableStateOf(-1f) }
            androidx.compose.runtime.LaunchedEffect(kind) {
                kotlinx.coroutines.delay(800)
                val start = android.os.SystemClock.uptimeMillis()
                while (true) {
                    val p = (android.os.SystemClock.uptimeMillis() - start) / 6000f
                    progress = p.coerceAtMost(1f)
                    if (p >= 1f) break
                    kotlinx.coroutines.delay(50)
                }
                kotlinx.coroutines.delay(600)
                updaterPreview = null
            }
            val state = UpdateState.Downloading(info, progress)
            if (kind == 1) UpdaterWindow(state) { updaterPreview = null } else UpdaterWindowEvo(state) { updaterPreview = null }
        }
        if (showingOpening) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showingOpening = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
            ) { EvoOpeningAuto(onFinish = { showingOpening = false }) }
        }
        Spacer(Modifier.height(16.dp))

        OneUiSectionTitle("안내")
        OneUiGroupColumn {
            OneUiListItem(title = "알람 및 리마인더 권한 안내", subtitle = "설치·업데이트 직후 한 번 뜨는 그 다이얼로그", onClick = onShowExactAlarmPrompt)
            OneUiDivider()
            OneUiListItem(
                title = "안내 기록 초기화",
                subtitle = "권한 안내가 다음 실행에 다시 뜨도록",
                onClick = { context.getSharedPreferences("prompts", Context.MODE_PRIVATE).edit().clear().apply() },
            )
        }
        Spacer(Modifier.height(16.dp))

        OneUiSectionTitle("통합 일정 · 클래스룸")
        OneUiGroupColumn {
            OneUiListItem(
                title = "샘플 데이터 넣기",
                subtitle = "클래스룸을 연결한 것처럼(과목 2개, 과제·공지·자료) + 게시글 일정 2건 — 게시판 탭 클래스룸 칸, 홈·일정 탭 확인용. 앱을 다시 켜면 클래스룸 샘플은 풀림",
                onClick = { ClassroomStore.installSample(context) },
            )
            OneUiDivider()
            OneUiListItem(title = "게시글 일정 지우기", subtitle = "AI 가 뽑아 둔 일정 보관함 비우기(요약 캐시는 그대로)", onClick = { BoardAgendaStore.clear(context) })
            OneUiDivider()
            OneUiListItem(title = "학사일정 새로 받기", subtitle = "캐시를 무시하고 4주치를 다시 받아 걸린 시간과 개수를 토스트로", onClick = onReloadSchedule)
        }
        Spacer(Modifier.height(16.dp))

        // 귀가 기간 '지금' 카드의 날씨·귀교 후 첫 일정·시험 줄 — 실제 귀가 날을 기다리지 않고 오늘 예보로 미리 봅니다.
        OneUiSectionTitle("귀가 기간 미리보기")
    var devWeatherUntil by remember { mutableStateOf<java.time.LocalDateTime?>(null) }
    devWeatherUntil?.let { SeoulWeatherScreen(it, onDismiss = { devWeatherUntil = null }) }
        var homeStayPreview by remember { mutableStateOf<Pair<String, HomeStayExtras?>?>(null) }
        OneUiGroupColumn {
            listOf(
                Triple("귀가일 (오늘 17:50 이후로)", Timetable.HomeStay.LEAVE, java.time.LocalTime.of(18, 0)),
                Triple("귀가 중 (내일 귀교로)", Timetable.HomeStay.AWAY, null),
                Triple("귀교일 (오늘 귀교로)", Timetable.HomeStay.RETURN, null),
            ).forEachIndexed { index, (title, stay, at) ->
                if (index > 0) OneUiDivider()
                OneUiListItem(
                    title = title,
                    onClick = {
                        scope.launch {
                            val current = java.time.LocalDateTime.now(PlanStore.seoulZone)
                            val now = at?.let { t -> current.with(t).takeIf { it.isAfter(current) } } ?: current
                            homeStayPreview = title to previewHomeStayExtras(context, stay, now)
                        }
                    },
                )
            }
            homeStayPreview?.let { (title, extras) ->
                OneUiDivider()
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, color = onPageVariantColor())
                    if (extras == null) Text("보여 줄 줄이 없습니다", style = MaterialTheme.typography.bodySmall)
                    else HomeStayExtraRows(extras, onOpenWeather = { devWeatherUntil = extras.backAt })
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // 시험 데모 — 실제 시험 기간을 기다리지 않고 홈 시험 카드·시험 날 일과를 오늘 기준 지어낸 시험으로(앱을 끄면 저절로 꺼짐).
        OneUiSectionTitle("시험 데모")
        fun applyExamDemo(scenario: ExamDemo.Scenario?, clock: java.time.LocalTime?) {
            ExamDemo.set(scenario, clock)
            scope.launch {
                runCatching { ExamSchedule.refresh(context) }
                ExamSchedule.redraw()
                runCatching { com.skh.hihanaevo.widget.HiHanaEvoWidget().updateAll(context) }
                runCatching { LiveActivity.update(context) }
            }
        }
        OneUiGroupColumn {
            val current = ExamDemo.scenario
            OneUiListItem(
                title = "끄기 (실제 시험)",
                subtitle = "받아 둔 고사장·학사 달력 그대로",
                trailing = { if (current == null) Icon(Icons.Default.Check, contentDescription = "선택됨") },
                onClick = { applyExamDemo(null, null) },
            )
            ExamDemo.Scenario.entries.forEach { scenario ->
                OneUiDivider()
                OneUiListItem(
                    title = scenario.title,
                    subtitle = scenario.subtitle,
                    trailing = { if (current == scenario) Icon(Icons.Default.Check, contentDescription = "선택됨") },
                    onClick = { applyExamDemo(scenario, ExamDemo.clock) },
                )
            }
            if (current != null) {
                OneUiDivider()
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text("데모 시각", style = MaterialTheme.typography.labelLarge, color = onPageVariantColor())
                    Spacer(Modifier.height(8.dp))
                    // 시험 날 하루의 모양이 바뀌는 때 — 입실 전, 2교시 중, 시험이 다 끝난 뒤, 전날 저녁(18시 이후 '내일 시험').
                    OneUiChipStrip {
                        listOf<Pair<String, java.time.LocalTime?>>(
                            "실제 시각" to null,
                            "7:40" to java.time.LocalTime.of(7, 40),
                            "9:50" to java.time.LocalTime.of(9, 50),
                            "14:00" to java.time.LocalTime.of(14, 0),
                            "19:00" to java.time.LocalTime.of(19, 0),
                        ).forEach { (label, time) ->
                            OneUiChip(selected = ExamDemo.clock == time, onClick = { applyExamDemo(current, time) }, label = label)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "고른 시각은 홈(시험 카드·'지금')과 타임라인에 함께 적용됩니다. 위젯·Now Bar 는 실제 시각. 신청 화면의 시험 기간 시간도 바뀌니 확인 뒤 꺼 주세요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onPageVariantColor(),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        OneUiSectionTitle("실시간 일정")
        var liveTempUntil by remember { mutableStateOf(LiveActivity.tempUntil(context)) }
        OneUiGroupColumn {
            OneUiListItem(
                title = "Now Bar 30분만 켜기",
                subtitle = if (liveTempUntil > System.currentTimeMillis()) {
                    "${java.text.SimpleDateFormat("H:mm", java.util.Locale.KOREA).format(java.util.Date(liveTempUntil))} 에 저절로 꺼짐"
                } else "설정 스위치를 건드리지 않고 바로 띄우고, 30분 뒤 알람으로 끕니다",
                onClick = {
                    LiveActivity.enableTemporarily(context, 30)
                    liveTempUntil = LiveActivity.tempUntil(context)
                },
            )
            OneUiDivider()
            OneUiListItem(
                title = "알림 지금 다시 그리기",
                subtitle = "LiveActivity.update() — 켜져 있고 표시 창 안이면 Now Bar 갱신",
                onClick = onRefreshLive,
            )
            OneUiDivider()
            OneUiListItem(
                title = "심야면학 테스트 신청 넣기",
                subtitle = "오늘 심야 1타임 23:50–01:30 · 3층 5번 (다음 동기화 때 실제 신청으로 덮임)",
                onClick = { MidnightSchedule.injectTest(context); onRefreshLive() },
            )
            OneUiDivider()
            OneUiListItem(
                title = "심야면학 일정 지우기",
                onClick = { MidnightSchedule.clear(context); onRefreshLive() },
            )
        }
        Spacer(Modifier.height(16.dp))

        // 2026-11-28 처럼 서버 주소가 끊겼을 때 폰에서 바로 알아보려고 — 요약·브리핑·날씨·공지 서버와 앱 업데이트 서버에 한 번씩 접속.
        OneUiSectionTitle("서버 · 업데이트")
        OneUiGroupColumn {
            OneUiListItem(
                title = "서버 연결 확인",
                subtitle = "요약 서버와 업데이트 서버에 접속해 응답을 봅니다 — 주소가 끊기면 '연결 안 됨'",
                onClick = { scope.launch { devNotice = "서버 연결" to DevChecks.servers() } },
            )
            OneUiDivider()
            OneUiListItem(
                title = "사용자 통계",
                subtitle = "오늘·최근 7일·이번 달에 앱을 연 사람 수(익명 앱 번호 기준)와 안드로이드·iOS, 버전별",
                onClick = { scope.launch { devNotice = "사용자 통계" to DevChecks.users() } },
            )
            OneUiDivider()
            OneUiListItem(
                title = "개발 빌드 서버 확인",
                subtitle = "설치된 빌드 ${BuildConfig.DEV_BUILD} 과 개발 빌드 서버에 올라간 빌드 번호·변경 사항",
                onClick = { scope.launch { devNotice = "개발 빌드" to DevChecks.devBuild() } },
            )
            OneUiDivider()
            OneUiListItem(
                title = "이 기기 AI 요약 지우기",
                subtitle = "폰에 저장한 게시글 요약을 비워, 다음에 열 때 서버에서 새로(링크 빼기 등 새 규칙으로) 받습니다",
                onClick = {
                    PostSummarizer.clearLocal(context)
                    devNotice = "AI 요약" to "이 기기에 저장된 요약을 지웠어요."
                },
            )
        }
        Spacer(Modifier.height(40.dp))
    }

    devNotice?.let { (title, message) ->
        OneUiDialog(
            onDismissRequest = { devNotice = null },
            title = title,
            buttons = listOf(OneUiDialogButton("확인", { devNotice = null })),
        ) { Text(message, style = MaterialTheme.typography.bodyMedium) }
    }

}
