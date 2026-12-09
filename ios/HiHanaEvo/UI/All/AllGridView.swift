import SwiftUI

/*
 * 아이폰 '전체' 탭의 첫 화면 — 안드로이드 ⊞ 모든 기능(TimeAxis.kt AxisPanel)과 같은 모양의 격자.
 * 갈 곳 열을 카드 한 장에 두 칸씩, 스크롤 없이 화면을 꽉 채워 — 칸 사이는 가는 선(바로 가기는 2026-12-05 에 없앰). 고르면 이 탭의 스택에 그 화면을
 * 밀어 넣어, '<'로 돌아오면 다시 이 격자입니다.
 * (15.2 에서는 탭 대신 아래에서 올라오는 시트였는데 iOS 26 에서 화면이 깨져 탭으로 되돌렸습니다 — RootView.phoneTabs 설명.)
 * 아이패드는 사이드바에 갈 곳이 모두 있어 쓰지 않습니다 — 여기에 칸을 더하면 Navigator.sidebar 에도 더해야 합니다(2026-12-06 상벌점·하나뉴스가 빠졌던 일).
 */
struct AllGridView: View {
    @SharedModel private var model
    @Environment(\.palette) private var palette

    var body: some View {
        // 스크롤 없이 탭 막대 위까지 꽉 — 줄 높이는 남는 높이를 다섯 줄이 똑같이 나눠 가집니다(안드로이드 AxisPanel 과 같음).
        grid(destinations, columns: 2) { d in destinationCell(d) }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 12)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .navigationTitle("전체")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    HStack(spacing: 0) {
                        BarButton(title: "통합 검색", symbol: "magnifyingglass") { go(.search) }
                        BarButton(title: "설정", symbol: "gearshape") { go(.settings(nil)) }
                    }
                }
            }
    }

    /// 이 탭의 스택에 그 화면을 밀어 넣습니다.
    private func go(_ route: Route) { Navigator.shared.open(route) }

    // MARK: 칸

    /// 카드 한 장에 [columns] 칸씩 — 칸마다 따로 띄우면 구멍이 숭숭해 보여 한 장으로 묶고 가는 선으로 나눕니다(안드로이드와 같음).
    /// 줄 높이는 정하지 않고 카드 높이를 줄마다 똑같이 나눕니다.
    private func grid<T: Identifiable, Cell: View>(_ items: [T], columns: Int, @ViewBuilder cell: @escaping (T) -> Cell) -> some View {
        let line = palette.onSurface.opacity(0.10)
        let rows = stride(from: 0, to: items.count, by: columns).map { Array(items[$0..<min($0 + columns, items.count)]) }
        return OneUiCard(cornerRadius: 26, padding: EdgeInsets()) {
            VStack(spacing: 0) {
                ForEach(Array(rows.enumerated()), id: \.offset) { r, row in
                    if r > 0 { line.frame(height: 0.7).padding(.horizontal, 16) }
                    HStack(spacing: 0) {
                        ForEach(0..<columns, id: \.self) { c in
                            if c > 0 { (c < row.count ? line : .clear).frame(width: 0.7).padding(.vertical, 16) }
                            if c < row.count { cell(row[c]).frame(maxWidth: .infinity, maxHeight: .infinity) } else { Color.clear.frame(maxWidth: .infinity) }
                        }
                    }
                    .frame(maxHeight: .infinity)
                }
            }
            .frame(maxHeight: .infinity)
        }
    }

    /// 위에 색 원 아이콘과 이름(오른쪽 끝에 안 읽은 수), 아래에 한 줄 설명.
    private func destinationCell(_ d: AllDestination) -> some View {
        Button { go(d.route) } label: {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 10) {
                    SolidCircleIcon(symbol: d.symbol, color: d.color, size: 32)
                    Text(d.label).font(.headline).foregroundStyle(palette.onSurface).lineLimit(1)
                    Spacer(minLength: 4)
                    if d.badge > 0 { NewBadge(text: d.badge > 99 ? "99+" : "\(d.badge)") }
                }
                Spacer(minLength: 6)
                Text(d.hint).font(.footnote).foregroundStyle(palette.onSurface.opacity(0.62)).lineLimit(2).multilineTextAlignment(.leading)
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
        .buttonStyle(RowPressStyle())
    }

    private var destinations: [AllDestination] {
        [
            AllDestination(label: "시간표", symbol: "tablecells.fill", color: Color(argb: 0xFF4C8DF6), hint: "이번 주 수업", route: .timetable),
            AllDestination(label: "학사일정", symbol: "calendar", color: Color(argb: 0xFF14A8B8), hint: "시험·행사·방학", route: .academic),
            AllDestination(label: "급식", symbol: "fork.knife", color: Color(argb: 0xFFF08A3C), hint: "이번 주 식단과 알레르기", route: .meal(nil)),
            AllDestination(label: "게시판", symbol: "newspaper.fill", color: Color(argb: 0xFFE3A82E), hint: "공지·가정통신문", route: .board),
            AllDestination(label: "신청·내역", symbol: "list.clipboard.fill", color: Color(argb: 0xFF8E7CFF), hint: "좌석·외출·신청 내역", route: .apply),
            AllDestination(label: "클래스룸", symbol: "graduationcap.fill", color: Color(argb: 0xFF2FB67C), hint: "공지·과제·자료", route: .classroom),
            AllDestination(label: "알리미", symbol: "tray.fill", color: Color(argb: 0xFFFF6B6B),
                           hint: model.alimUnread > 0 ? "안 읽은 알리미 \(model.alimUnread)건" : "학교에서 온 알림", badge: model.alimUnread, route: .alim),
            AllDestination(label: "날씨", symbol: "cloud.sun.fill", color: Color(argb: 0xFF3B9BF5), hint: "시간별·주간 예보", route: .weather(until: nil)),
            AllDestination(label: "상벌점", symbol: "rosette", color: Color(argb: 0xFFE0883A), hint: "상점·벌점 기록", route: .penalty),
            AllDestination(label: "하나뉴스", symbol: "text.below.photo.fill", color: Color(argb: 0xFFD8629A), hint: "학교 홈페이지 소식", route: .hanaNews),
        ]
    }
}

/// 갈 곳 하나 — 이름·색·설명은 안드로이드 axisDestinations 와 같습니다.
private struct AllDestination: Identifiable {
    let label: String
    let symbol: String
    let color: Color
    let hint: String
    var badge = 0
    let route: Route
    var id: String { label }
}

/// 꽉 찬 색 원에 흰 기호 — 안드로이드 모든 기능 칸의 아이콘과 같은 모양(신청·내역에서도 씀).
struct SolidCircleIcon: View {
    let symbol: String
    let color: Color
    let size: CGFloat
    var body: some View {
        Image(systemName: symbol).font(.system(size: size * 0.5, weight: .semibold)).foregroundStyle(.white)
            .frame(width: size, height: size).background(color, in: Circle())
    }
}
