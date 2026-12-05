package com.skh.hihanaevo

import androidx.compose.foundation.layout.PaddingValues
import com.skh.hihanaevo.ui.OneUiFormCard
import com.skh.hihanaevo.ui.onPageVariantColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.unit.Dp
import com.skh.hihanaevo.ui.Adaptive
import com.skh.hihanaevo.ui.isExpandedWindow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skh.hihanaevo.ui.OneUi
import com.skh.hihanaevo.ui.OneUiButton
import com.skh.hihanaevo.ui.OneUiButtonStyle
import com.skh.hihanaevo.ui.OneUiCard
import com.skh.hihanaevo.ui.OneUiChip
import com.skh.hihanaevo.ui.OneUiFullScreen
import com.skh.hihanaevo.ui.OneUiLoading
import com.skh.hihanaevo.ui.OneUiLiquidGlassBox
import com.skh.hihanaevo.ui.isDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor

/**
 * 도서관 좌석 신청 — 포털 신청 페이지 대신 앱 안에서 그립니다. 위에서 타임을 고르면 그 타임의 좌석 배치도가
 * 포털이 주는 격자 좌표(srt_x/srt_y) 그대로 나오고, 빈 자리를 누르면 확인 뒤 신청, 내 자리를 누르면 취소합니다.
 * 신청 규칙(같은 저녁에 면학실을 잡았으면 도서관 불가 등)은 서버 문구를 그대로 보여줍니다.
 */
@Composable
fun LibraryApplyScreen(
    service: SeatService,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    /** 처음 고를 타임 번호(면학 N타임) — 타임라인에서 그 블록을 눌러 왔을 때. 없거나 맞는 타임이 없으면 첫 타임. */
    initialSession: Int? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var slots by remember { mutableStateOf<List<LibrarySlot>>(emptyList()) }
    var slotId by remember { mutableStateOf<String?>(null) }
    var map by remember { mutableStateOf<LibrarySeatMap?>(null) }
    var mapSlotId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // 신청·취소 요청을 기다리는 동안 팝업에 띄우는 문구 (null 이면 기다리는 중이 아님).
    var pendingText by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    // 팝업이 사라지는 애니메이션 동안에도 글자가 남아 있도록 마지막 문구를 따로 둡니다.
    var noticeShown by remember { mutableStateOf("") }
    LaunchedEffect(notice) {
        val current = notice ?: return@LaunchedEffect
        noticeShown = current
        delay(2600)
        if (notice == current) notice = null
    }
    var favoriteArea by remember { mutableStateOf(SeatFavoriteStore.get(context, service)) }
    // 빠른 예약 — 미리 골라 둔 자리(최대 4개)를 맨 위 버튼으로. '+' 를 누른 뒤 좌석을 탭하면 저장, 버튼을 길게 누르면 제거.
    var quickSeats by remember { mutableStateOf(QuickSeatStore.get(context, service)) }
    var pickingQuick by remember { mutableStateOf(false) }
    // 신청 기기 — 포털은 마지막으로 등록한 기기에서만 신청을 받습니다. 상태를 보여주고 버튼으로 이 기기를 등록합니다.
    var deviceRegistered by remember { mutableStateOf<Boolean?>(null) }
    var registering by remember { mutableStateOf(false) }
    suspend fun refreshDevice() {
        deviceRegistered = HanaLibraryApi.isDeviceRegistered(context, service)
    }

    /**
     * 좌석표를 새로 받습니다. [quiet] 는 신청·취소 뒤의 재확인 — 이미 좌석표가 떠 있으니 불러오는 중 상태로 바꾸지 않아
     * 그동안에도 자리를 누를 수 있습니다 (예약 오픈 직후엔 좌석표가 4~8초씩 걸립니다).
     */
    suspend fun loadMap(quiet: Boolean = false) {
        val id = slotId ?: return
        if (!quiet) loading = true
        error = null
        val loaded = try {
            HanaLibraryApi.seatMap(context, id, service)
        } catch (e: CancellationException) {
            // 타임을 바꿔 LaunchedEffect 가 다시 시작되면 이전 불러오기가 취소됩니다 — 오류가 아니므로 카드에
            // "The coroutine scope left the composition" 을 띄우지 말고 그대로 전파합니다.
            throw e
        } catch (e: Exception) {
            // 조용한 재확인이 실패하면 떠 있는 좌석표를 오류 카드로 바꾸지 않고 그대로 둡니다.
            if (!quiet) error = e.message ?: "좌석을 불러오지 못했습니다"
            null
        }
        if (slotId == id) {
            if (loaded != null) {
                map = loaded
                mapSlotId = id
            }
            loading = false
        }
    }

    /** 좌석을 누르면 확인 없이 바로 — 빈 자리는 신청, 내 자리는 취소. 결과 문구는 아래 팝업으로. */
    fun act(seat: LibrarySeat, retriesLeft: Int = 3) {
        val id = slotId ?: return
        if (mapSlotId != id) return
        val cancelling = seat.mine && seat.sreIdx != null
        busy = true
        // 기다리는 동안엔 팝업에 진행 상황을 — 예약 오픈 직후엔 서버가 1분 넘게 붙들기도 해서 멈춘 게 아님을 보여줍니다.
        pendingText = if (cancelling) "${seat.cont} 취소 중…" else "${seat.cont} 신청 중…"
        val slowHint = scope.launch {
            delay(8_000)
            pendingText = (if (cancelling) "${seat.cont} 취소 중" else "${seat.cont} 신청 중") + " · 서버가 붐벼 오래 걸릴 수 있어요"
        }
        scope.launch {
            var success: String? = null
            var failure: String? = null
            var timedOut = false
            try {
                success = if (cancelling) HanaLibraryApi.cancel(context, seat.sreIdx!!, service)
                else HanaLibraryApi.reserve(context, seat, id, service)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HanaPortalException.Timeout) {
                timedOut = true
            } catch (e: Exception) {
                failure = e.message ?: "실패했습니다"
            }
            slowHint.cancel()
            // 서버가 분명히 거절했으면(다른 사람이 먼저 잡음 등) 좌석표를 새로 받을 때까지 기다리게 하지 않습니다 — 예약 오픈
            // 직후엔 좌석표가 8초 넘게 걸려 그동안 다음 자리를 못 눌렀습니다. 그 자리는 '확인 중'으로만 표시하고 바로 풀어
            // 줍니다. 회색(사용 중)으로 칠하지 않는 이유: 거절이 잠깐의 잠김인 경우가 있어 그 자리를 그대로 다시 누르면 잡힙니다.
            // 좌석표는 뒤에서 조용히 받아 사실 내 자리로 잡힌 경우(빈 응답 뒤 재전송이 거절된 경우)나 비어 있는 경우를 가립니다.
            if (!cancelling && !timedOut && success == null && failure != null) {
                map = map?.markPending(seat.cont)
                busy = false
                pendingText = null
                notice = "$failure — 확인하는 중이니 그대로 두거나 다른 자리를 눌러도 됩니다"
                val before = map
                loadMap(quiet = true)
                // 그사이 다른 타임 칸을 눌렀으면 이 자리는 다시 신청하지 않습니다 — 새 타임 좌석표의 같은 번호로 누르지도 않은 타임에
                // 신청이 들어갈 수 있었습니다(2026-12-02 점검). 판정도 원래 타임 좌석표로만.
                val after = map?.takeIf { it !== before && slotId == id }?.seats?.firstOrNull { it.cont == seat.cont }
                if (slotId != id) notice = "$failure — 다른 타임으로 옮겨 ${seat.cont} 은 다시 신청하지 않았습니다"
                when {
                    after?.mine == true -> notice = "${seat.cont} 신청이 실제로는 반영됐습니다"
                    // 서버는 "이미 예약된 좌석"이라 했는데 새 좌석표에선 비어 있는 경우 — 오픈 직후 같은 자리를 거의 동시에 누른
                    // 다른 사람의 신청이 처리되는 동안 그 자리가 잠겨 있다가, 그 신청이 끝내 실패하면(이미 다른 자리가 있음 등)
                    // 다시 풀립니다. 잠김은 10초 넘게 가기도 해서(10/9 2타임: 거절 2번 뒤 세 번째에 성공) 그사이 다른 자리를
                    // 누르지 않았으면 그대로 세 번까지 다시 신청합니다.
                    after?.available == true && !busy && retriesLeft > 0 -> {
                        notice = "${seat.cont} 은 비어 있어 다시 신청합니다"
                        act(after, retriesLeft - 1)
                        return@launch
                    }
                    after?.available == true && !busy ->
                        notice = "${seat.cont} 은 비어 있지만 서버가 계속 거절했습니다 — 다시 눌러 보세요"
                }
                runCatching { refreshDevice() }
                onChanged()
                return@launch
            }
            // 결과는 서버 문구가 아니라 새로 받은 좌석표로 판정합니다. 예약 오픈 직후엔 (1) 응답이 안 와 기다리다 끝나거나
            // (2) 첫 요청은 처리됐는데 응답 본문이 비어 다시 보낸 요청에 "이미 선택된 좌석입니다"가 오는 일이 있어서,
            // 서버 문구만 믿으면 실제로는 잡힌 자리를 실패로 보여줍니다.
            val before = map
            loadMap(quiet = true)
            busy = false
            pendingText = null
            // 다른 타임으로 옮겼으면 새 타임 좌석표로 판정하지 않고 서버 문구대로(아래 after == null).
            val after = map?.takeIf { it !== before && slotId == id }?.seats?.firstOrNull { it.cont == seat.cont }
            val nowMine = after?.mine == true
            notice = when {
                // 좌석표를 새로 못 받았으면 서버 문구대로.
                after == null -> success ?: failure ?: "응답이 없었습니다 — 좌석표를 새로고침해 확인해 주세요"
                cancelling && !nowMine -> success ?: "${seat.cont} 취소가 반영됐습니다"
                cancelling -> failure ?: "${seat.cont} 은 아직 내 자리입니다 — 다시 눌러 주세요"
                nowMine -> success ?: "${seat.cont} 신청이 반영됐습니다" + (failure?.let { " (서버 응답: $it)" } ?: if (timedOut) " (응답은 늦었지만 좌석표에 반영)" else "")
                !after.available -> (failure?.let { "$it — " } ?: "") + "${seat.cont} 은 다른 사람이 잡았습니다"
                else -> failure ?: "${seat.cont} 은 신청되지 않았습니다 — 다시 눌러 주세요"
            }
            runCatching { refreshDevice() }
            onChanged()
        }
    }

    LaunchedEffect(Unit) {
        val all = runCatching { HanaLibraryApi.slots(context, service) }.getOrDefault(emptyList())
        // 포털 timeList 가 가끔 주중·휴일 타임을 다 줍니다 — 오늘이 주말·공휴일이면 휴일 타임만, 아니면 주중 타임만
        // (한쪽만 남는 게 없으면 받은 그대로).
        val weekend = Timetable.isRestDay(PlanStore.today())
        val fit = all.filter { (it.label.contains("휴일") || it.label.contains("주말")) == weekend }
        slots = fit.ifEmpty { all }
        runCatching { refreshDevice() }
        slotId = (slots.firstOrNull { sessionNumber(it.label) == initialSession } ?: slots.firstOrNull())?.id
        if (slotId == null) {
            // 포털이 타임 목록을 비워 보냈으면(시험 기간 등) 앱이 타임을 지어내지 않고 그대로 알립니다.
            error = "지금 신청할 수 있는 타임이 없습니다"
            loading = false
        }
    }
    // 타임이 정해지거나 바뀔 때마다 그 타임의 좌석을 받습니다 (처음 고른 타임도 여기서).
    LaunchedEffect(slotId) {
        if (slotId != null) {
            map = null
            mapSlotId = null
            loadMap()
        }
    }

    // 큰 화면(가로 태블릿)은 구역을 여러 개 나란히 — 좌석 칸은 폰과 비슷한 크기로 고정하고 화면을 넓게 씁니다.
    val wideSeats = com.skh.hihanaevo.ui.isLargeWindow()
    OneUiFullScreen(
        maxContentWidth = if (wideSeats) 1400.dp else Adaptive.ReadingWidth,
        title = "${service.label} 신청",
        subtitle = slots.firstOrNull { it.id == slotId }?.label,
        onDismiss = onDismiss,
        actions = {
            IconButton(onClick = { scope.launch { loadMap() } }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "새로고침")
            }
        },
        // 팝업은 콘텐츠의 haze 소스 안에 두면 유리가 아무것도 못 비춰(자기 소스 안의 효과는 제외됨) 글자만 떴습니다.
        overlay = { toolbar ->
        // 결과는 아래쪽 알약 팝업으로 잠깐 보여줍니다 (다이얼로그 없이).
        AnimatedVisibility(
            visible = notice != null || pendingText != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = toolbar.calculateBottomPadding() + 24.dp)
                .padding(horizontal = OneUi.PagePadding),
        ) {
            // 헤더 섬과 같은 액체 유리(서리 + 무지개 림 + 반사광) 알약.
            OneUiLiquidGlassBox(cornerRadius = 22.dp, strength = 0.8f) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
                ) {
                    if (pendingText != null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            // 유리 알약은 사진이 비치므로 테마색이 아니라 사진 밝기에 맞춘 색(LocalContentColor).
                            color = LocalContentColor.current,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        pendingText ?: noticeShown,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = LocalContentColor.current,
                    )
                }
            }
        }
        },
    ) { toolbar ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = toolbar.calculateTopPadding() + 4.dp, bottom = toolbar.calculateBottomPadding() + 24.dp),
        ) {
            // 시험 기간(교과교실 금지 목요일 ~ 시험 끝날)엔 맨 위에 그 기간의 좌석 규칙 한 줄.
            ExamApplyNotice(if (service == SeatService.LIBRARY) ApplyNoticeKind.LIBRARY else ApplyNoticeKind.STUDY_ROOM)
            // 빠른 예약·타임·기기 같은 조작부는 사진 위에 바로 두지 않고 서리 카드 안에.
            OneUiFormCard {
            // 빠른 예약 — 저장해 둔 자리를 누르면 지금 고른 타임에 바로 신청(내 자리면 취소).
            QuickReserveSection(
                seats = quickSeats,
                map = map,
                picking = pickingQuick,
                slotLabel = slots.firstOrNull { it.id == slotId }?.label,
                onTap = { cont ->
                    val current = map
                    val seat = current?.seats?.firstOrNull { it.cont == cont }
                    when {
                        busy -> Unit
                        current == null || mapSlotId != slotId -> notice = "좌석표를 불러온 뒤 다시 눌러 주세요"
                        seat == null -> notice = "$cont 자리를 이 타임 좌석표에서 찾지 못했습니다"
                        seat.mine || seat.available -> act(seat)
                        else -> notice = "$cont 은 이미 다른 사람이 신청했습니다"
                    }
                },
                onRemove = { cont ->
                    quickSeats = quickSeats - cont
                    QuickSeatStore.set(context, service, quickSeats)
                    notice = "$cont 을 빠른 예약에서 뺐습니다"
                },
                onAdd = {
                    pickingQuick = !pickingQuick
                    notice = if (pickingQuick) "저장할 좌석을 아래에서 탭하세요" else null
                },
            )
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = OneUi.PagePadding),
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Spacer(Modifier.height(12.dp))
            // 타임 선택.
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = OneUi.PagePadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                slots.forEach { slot ->
                    OneUiChip(selected = slot.id == slotId, onClick = { slotId = slot.id }, label = slot.label)
                }
            }
            Spacer(Modifier.height(10.dp))
            // 신청 기기 상태 줄.
            Row(
                Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when (deviceRegistered) {
                        true -> "신청 기기: 이 기기로 등록됨"
                        false -> "신청 기기: 다른 기기로 등록되어 있음"
                        null -> "신청 기기: 확인 중"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (deviceRegistered == false) MaterialTheme.colorScheme.error else onPageVariantColor(),
                    modifier = Modifier.weight(1f),
                )
                if (deviceRegistered != true) {
                    OneUiButton(
                        text = if (registering) "등록 중" else "이 기기로 등록",
                        onClick = {
                            if (registering) return@OneUiButton
                            registering = true
                            scope.launch {
                                notice = try {
                                    HanaLibraryApi.registerDevice(context, service)
                                    "이 기기를 신청 기기로 등록했습니다"
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    // 화면을 떠났거나(다른 앱에 갔다 오기 등) 같은 작업이 새로 시작돼 취소된 것 — 오류가 아닙니다.
                                    throw e
                                } catch (e: Exception) {
                                    e.message ?: "등록하지 못했습니다"
                                }
                                runCatching { refreshDevice() }
                                registering = false
                            }
                        },
                        style = OneUiButtonStyle.Neutral,
                        compact = true,
                        enabled = !registering,
                    )
                }
            }
            }
            Spacer(Modifier.height(12.dp))
            val current = map
            when {
                loading && current == null -> Row(Modifier.padding(OneUi.PagePadding), verticalAlignment = Alignment.CenterVertically) {
                    OneUiLoading(size = 18.dp, stroke = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("좌석을 불러오는 중", style = MaterialTheme.typography.bodyMedium)
                }
                error != null -> OneUiCard(Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth()) {
                    Text("불러오지 못했습니다", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = onPageVariantColor())
                }
                current?.closedMessage != null -> OneUiCard(Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth()) {
                    Text("휴관", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(current.closedMessage, style = MaterialTheme.typography.bodySmall, color = onPageVariantColor())
                }
                current != null -> {
                    val mine = current.seats.firstOrNull { it.mine }
                    val free = current.seats.count { it.available }
                    OneUiFormCard {
                    Text(
                        buildString {
                            append("빈 자리 $free")
                            if (mine != null) append(" · 내 자리 ${mine.cont}").also { if (mine.assigned) append(" (지정석)") }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = onPageVariantColor(),
                        modifier = Modifier.padding(horizontal = OneUi.PagePadding),
                    )
                    Spacer(Modifier.height(8.dp))
                    SeatLegend(Modifier.padding(horizontal = OneUi.PagePadding))
                    }
                    Spacer(Modifier.height(12.dp))
                    // 즐겨찾기한 구역이 맨 위로 — 별을 누르면 그 구역이 즐겨찾기가 되고(하나만), 다시 누르면 해제.
                    val ordered = current.areas.sortedByDescending { it.label == favoriteArea }
                    val areaBlock: @Composable (LibraryArea) -> Unit = { area ->
                        // 구역 이름·배치도도 카드 안에 — 좌석 칸 색은 테마 면 위에서 맞춘 색이라 사진 위에선 구분이 안 됐습니다.
                        OneUiCard(
                            modifier = if (wideSeats) Modifier else Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(area.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val starred = area.label == favoriteArea
                            // 별은 이름 바로 옆, 즐겨찾기면 강조색과 상관없이 노란색.
                            IconButton(
                                onClick = {
                                    favoriteArea = if (starred) null else area.label
                                    SeatFavoriteStore.set(context, service, favoriteArea)
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = if (starred) "즐겨찾기 해제" else "즐겨찾기",
                                    tint = if (starred) Color(0xFFFACC15)
                                    else onPageVariantColor().copy(alpha = 0.35f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        SeatGrid(
                            area = area,
                            onSeatTap = { seat ->
                                when {
                                    pickingQuick -> {
                                        pickingQuick = false
                                        if (seat.cont in quickSeats) {
                                            notice = "${seat.cont} 은 이미 빠른 예약에 있습니다"
                                        } else {
                                            quickSeats = (quickSeats + seat.cont).take(QuickSeatStore.MAX)
                                            QuickSeatStore.set(context, service, quickSeats)
                                            notice = "${seat.cont} 을 빠른 예약에 추가했습니다"
                                        }
                                    }
                                    !busy && mapSlotId == slotId -> act(seat)
                                    else -> Unit
                                }
                            },
                            fixedCell = if (wideSeats) 46.dp else null,
                        )
                        }
                    }
                    if (wideSeats) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = OneUi.PagePadding),
                            horizontalArrangement = Arrangement.spacedBy(40.dp),
                            verticalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            ordered.forEach { area -> Column { areaBlock(area) } }
                        }
                    } else {
                        ordered.forEachIndexed { index, area ->
                            if (index > 0) Spacer(Modifier.height(18.dp))
                            areaBlock(area)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "빈 자리를 누르면 바로 신청되고, 내 자리를 누르면 취소됩니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = onPageVariantColor(),
                        modifier = Modifier.padding(horizontal = OneUi.PagePadding),
                    )
                }
            }
        }
    }
}

/**
 * 빠른 예약 줄 — 저장한 자리를 네모 버튼으로, 마지막에 '+'. 버튼 색은 지금 타임 좌석표 기준: 내 자리면 강조색,
 * 남이 잡았으면 흐리게, 비었으면 보통. 길게 누르면 제거.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickReserveSection(
    seats: List<String>,
    map: LibrarySeatMap?,
    picking: Boolean,
    slotLabel: String?,
    onTap: (String) -> Unit,
    onRemove: (String) -> Unit,
    onAdd: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = OneUi.PagePadding).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("빠른 예약", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(
            when {
                picking -> "저장할 좌석을 탭하세요"
                seats.isEmpty() -> "+ 를 누르고 자리를 골라 두세요"
                slotLabel != null -> "누르면 $slotLabel 에 바로 신청"
                else -> ""
            },
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = OneUi.PagePadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        seats.forEach { cont ->
            val seat = map?.seats?.firstOrNull { it.cont == cont }
            val mine = seat?.mine == true
            val blocked = seat != null && !mine && !seat.available
            val fill = when {
                mine -> scheme.primary.copy(alpha = 0.9f)
                else -> scheme.onSurface.copy(alpha = if (scheme.isDark) 0.10f else 0.07f)
            }
            OneUiLiquidGlassBox(
                modifier = Modifier
                    .size(64.dp)
                    .alpha(if (blocked) 0.45f else 1f)
                    .combinedClickable(onClick = { onTap(cont) }, onLongClick = { onRemove(cont) }),
                cornerRadius = 16.dp,
                strength = 0.6f,
                fill = fill,
            ) {
                Text(
                    cont,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (mine) scheme.onPrimary else LocalContentColor.current,
                    maxLines = 1,
                )
            }
        }
        if (seats.size < QuickSeatStore.MAX) {
            OneUiLiquidGlassBox(
                modifier = Modifier
                    .size(64.dp)
                    .combinedClickable(onClick = onAdd),
                cornerRadius = 16.dp,
                strength = 0.6f,
                fill = if (picking) scheme.primary.copy(alpha = 0.9f) else scheme.onSurface.copy(alpha = if (scheme.isDark) 0.10f else 0.07f),
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "빠른 예약 자리 추가",
                    tint = if (picking) scheme.onPrimary else LocalContentColor.current,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

/** 빠른 예약 자리(좌석 번호, 최대 [MAX]) — 면학실·도서관 따로. */
object QuickSeatStore {
    const val MAX = 4
    private const val PREFS = "quick_seats"
    private fun prefs(context: android.content.Context) =
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    fun get(context: android.content.Context, service: SeatService): List<String> =
        prefs(context).getString(service.name, null)?.split(',')?.filter { it.isNotBlank() }?.take(MAX) ?: emptyList()

    fun set(context: android.content.Context, service: SeatService, seats: List<String>) {
        prefs(context).edit().putString(service.name, seats.take(MAX).joinToString(",")).apply()
    }
}

/** "#efefef" 같은 CSS 16진수 색 → Compose Color (못 읽으면 null). */
private data class SeatPalette(val free: Color, val taken: Color, val mine: Color, val blocked: Color, val pending: Color, val label: Color, val labelOnDark: Color)

@Composable
private fun seatPalette(): SeatPalette {
    val dark = MaterialTheme.colorScheme.isDark
    return SeatPalette(
        free = if (dark) Color(0xFF2A3B2E) else Color(0xFFDCF5E3),
        taken = if (dark) Color(0xFF3A3A3D) else Color(0xFFE5E7EB),
        mine = MaterialTheme.colorScheme.primary,
        blocked = if (dark) Color(0xFF2A2A2D) else Color(0xFFF3F4F6),
        // 확인 중 — 서버가 거절했지만 좌석표로 아직 확인하지 않은 자리. 빈 자리와 구분되게 노란 기운.
        pending = if (dark) Color(0xFF4A3F1F) else Color(0xFFFDEFC2),
        label = if (dark) Color(0xFFE5E7EB) else Color(0xFF1F2937),
        labelOnDark = Color.White,
    )
}

@Composable
private fun SeatLegend(modifier: Modifier = Modifier) {
    val palette = seatPalette()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("빈 자리" to palette.free, "신청됨" to palette.taken, "내 자리" to palette.mine).forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
                Spacer(Modifier.width(5.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = onPageVariantColor())
            }
        }
    }
}

/**
 * 좌석 배치도 — 포털 격자(sro_x × sro_y) 좌표에 그대로 놓습니다. 칸이 너무 작아지지 않도록 최소 34dp 로 잡고,
 * 그보다 넓어지면 가로로 스크롤합니다. 표지·블록(srt_type 2·3)은 연한 칸에 이름만 적습니다.
 */
@Composable
private fun SeatGrid(area: LibraryArea, onSeatTap: (LibrarySeat) -> Unit, modifier: Modifier = Modifier, fixedCell: Dp? = null) {
    // 격자 구조(통로·간격)는 포털 그대로 두고, 바깥쪽의 빈 행·열만 잘라냅니다 — 제목·안내 글과 좌석 사이가
    // 비어 보이던 원인. 안쪽 빈 칸은 실제 도서관 배치(통로)라 그대로 둡니다.
    val map = remember(area) {
        val real = area.seats.filter { it.isSeat && it.x >= 0 && it.y >= 0 }
        val minX = real.minOfOrNull { it.x } ?: 0
        val minY = real.minOfOrNull { it.y } ?: 0
        val maxX = real.maxOfOrNull { it.x } ?: 0
        val maxY = real.maxOfOrNull { it.y } ?: 0
        LibraryArea(
            label = area.label,
            gridX = (maxX - minX + 1).coerceAtLeast(1),
            gridY = (maxY - minY + 1).coerceAtLeast(1),
            // 좌석 범위 안에 있는 벽·기둥 칸(색이 있는 블록)도 함께 — 2-34 와 2-35 사이의 칸막이 같은 구조가 보이게.
            seats = area.seats
                .filter { it.x in minX..maxX && it.y in minY..maxY }
                .map { it.copy(x = it.x - minX, y = it.y - minY) },
        )
    }
    val palette = seatPalette()
    val density = LocalDensity.current
    BoxWithConstraints(if (fixedCell != null) modifier else modifier.fillMaxWidth()) {
        // 칸 크기는 원래 격자 폭(10칸)을 화면에 맞춘 것보다 살짝(10%) 크게 — 잘라낸 뒤 남은 칸 수로 맞추면 너무 커집니다.
        val minCell = 34.dp
        val fit = maxWidth / area.gridX.coerceAtLeast(1) * 1.1f
        val cell = fixedCell ?: if (fit < minCell) minCell else fit
        val cellPx = with(density) { cell.toPx() }
        // 칸 높이는 두 줄(번호 + 이름)이 들어가도록 폭의 1.3배.
        val rowPx = cellPx * 1.3f
        val gap = with(density) { 2.dp.toPx() }
        val labelPx = with(density) { 10.sp.toPx() }
        val byCell = remember(map) { map.seats.associateBy { it.x to it.y } }
        val textPaint = remember(labelPx) {
            android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = labelPx
                textAlign = android.graphics.Paint.Align.CENTER
            }
        }
        Box(if (fixedCell != null) Modifier else Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier
                    .width(cell * map.gridX)
                    .height(cell * 1.3f * map.gridY)
                    .pointerInput(map) {
                        detectTapGestures { p ->
                            val x = floor(p.x / cellPx).toInt()
                            val y = floor(p.y / rowPx).toInt()
                            val seat = byCell[x to y] ?: return@detectTapGestures
                            if (seat.isSeat && (seat.available || (seat.mine && !seat.assigned))) onSeatTap(seat)
                        }
                    },
            ) {
                map.seats.forEach { seat ->
                    if (seat.x < 0 || seat.y < 0) return@forEach
                    val left = seat.x * cellPx + gap
                    val top = seat.y * rowPx + gap
                    val size = Size(cellPx - gap * 2, rowPx - gap * 2)
                    if (!seat.isSeat) {
                        // 통로 칸(숫자만 적힌 칸)은 비워 두고, 표지("입구", "토의실 A", "2F입구")는 글자만 씁니다 —
                        // 표지가 srt_type 2 로도 3 으로도 와서 종류 대신 글자로 가립니다.
                        if (seat.cont.isNotBlank() && !seat.cont.all { it.isDigit() }) {
                            textPaint.color = android.graphics.Color.argb(160, (palette.label.red * 255).toInt(), (palette.label.green * 255).toInt(), (palette.label.blue * 255).toInt())
                            textPaint.alpha = 160
                            drawContext.canvas.nativeCanvas.drawText(seat.cont, left + size.width / 2f, top + size.height / 2f + labelPx * 0.35f, textPaint)
                        }
                        return@forEach
                    }
                    val fill = when {
                        seat.mine -> palette.mine
                        seat.pending -> palette.pending
                        seat.available -> palette.free
                        else -> palette.taken
                    }
                    drawRoundRect(fill, Offset(left, top), size, CornerRadius(with(density) { 6.dp.toPx() }))
                    if (seat.available) {
                        drawRoundRect(
                            palette.mine.copy(alpha = 0.35f), Offset(left, top), size,
                            CornerRadius(with(density) { 6.dp.toPx() }), style = Stroke(with(density) { 1.dp.toPx() }),
                        )
                    }
                    val label = seat.cont.takeIf { it.isNotBlank() } ?: return@forEach
                    textPaint.color = (if (seat.mine) palette.labelOnDark else palette.label).let { c ->
                        android.graphics.Color.argb((c.alpha * 255).toInt(), (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
                    }
                    textPaint.alpha = if (!seat.available && !seat.mine) 170 else 255
                    // 두 번째 줄: 신청한 자리 — 칸 이름표([SeatTag])가 있으면 그 글자, 없으면 포털 페이지처럼 성별(내 자리는 "나").
                    // 거절 뒤 아직 좌석표로 확인하지 않은 자리는 '확인 중'.
                    val who = when {
                        seat.mine -> seat.tag?.text ?: "나"
                        seat.pending -> "확인 중"
                        seat.sreIdx != null -> seat.tag?.text ?: seat.gender
                        else -> null
                    }
                    val cx = left + size.width / 2f
                    val cy = top + size.height / 2f
                    if (who == null) {
                        drawContext.canvas.nativeCanvas.drawText(label, cx, cy + labelPx * 0.35f, textPaint)
                    } else {
                        // 번호 + 이름 두 줄을 한 덩어리로 보고 칸 세로 가운데에 놓습니다 (줄 간격 = 글자 크기 × 1.15).
                        val lineGap = labelPx * 1.15f
                        drawContext.canvas.nativeCanvas.drawText(label, cx, cy - lineGap / 2f + labelPx * 0.35f, textPaint)
                        val prevSize = textPaint.textSize
                        val prevColor = textPaint.color
                        val prevAlpha = textPaint.alpha
                        // 이름은 성별 색으로 — 남 파랑, 여 분홍 (내 자리는 흰 바탕 대비를 위해 그대로).
                        if (!seat.mine) {
                            when (seat.gender) {
                                "남" -> textPaint.color = android.graphics.Color.rgb(96, 165, 250)
                                "여" -> textPaint.color = android.graphics.Color.rgb(244, 114, 182)
                            }
                            textPaint.alpha = 255
                        }
                        textPaint.textSize = labelPx * 0.9f
                        drawContext.canvas.nativeCanvas.drawText(who.take(5), cx, cy + lineGap / 2f + labelPx * 0.35f, textPaint)
                        // 구석 글자 — 칸 오른쪽 위에 작게 (이름표에 있을 때만).
                        seat.tag?.corner?.let { corner ->
                            textPaint.textSize = labelPx * 0.72f
                            textPaint.textAlign = android.graphics.Paint.Align.RIGHT
                            textPaint.alpha = 190
                            drawContext.canvas.nativeCanvas.drawText(corner, left + size.width - labelPx * 0.35f, top + labelPx * 0.95f, textPaint)
                            textPaint.textAlign = android.graphics.Paint.Align.CENTER
                        }
                        textPaint.textSize = prevSize
                        textPaint.color = prevColor
                        textPaint.alpha = prevAlpha
                    }
                }
            }
        }
    }
}

/** 서비스별 즐겨찾기 구역(하나) — 구역 이름으로 저장합니다. */
object SeatFavoriteStore {
    private const val PREFS = "seat_favorites"
    private fun prefs(context: android.content.Context) =
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    fun get(context: android.content.Context, service: SeatService): String? = prefs(context).getString(service.name, null)

    fun set(context: android.content.Context, service: SeatService, area: String?) {
        prefs(context).edit().apply { if (area == null) remove(service.name) else putString(service.name, area) }.apply()
    }
}

/** 타임 이름의 번호 — "평일2타임 21:30~23:10"·"면학 2타임"·"심야 1타임" → 2·2·1. 없으면 null. 타임라인 블록과 신청 화면의 타임을 맞출 때. */
internal fun sessionNumber(label: String): Int? = Regex("(\\d+)\\s*타임").find(label)?.groupValues?.get(1)?.toIntOrNull()
