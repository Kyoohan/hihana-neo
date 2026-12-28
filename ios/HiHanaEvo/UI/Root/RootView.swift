import SwiftUI

/// 앱 틀 — 아이폰은 아래 탭 홈 · 타임라인 · 전체, 아이패드는 왼쪽 사이드바에 갈 곳 모두.
/// 곳마다 NavigationStack, 목록이 있는 곳은 목록 | 본문, 시트는 그 위.
struct RootView: View {
    @SharedModel private var model
    @Environment(\.colorScheme) private var systemScheme
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.horizontalSizeClass) private var sizeClass
    private var prefs = Prefs.shared
    private var background = PageBackground.shared
    @Bindable private var nav = Navigator.shared
    private var toast = ToastCenter.shared

    @State private var onPageColor: Color?
    @State private var started = false
    /// 아이패드 사이드바 검색을 시작하기 전에 보던 칸 — 검색어를 지우면 돌아갑니다.
    @State private var beforeSearch: AppTab?
    /// 세 칸 화면에서 보일 칸 — 시스템 기본(automatic)이 보여 주던 모습을 그대로 적되, 좁은 세로만 바꿉니다:
    /// 가로는 사이드바·목록·본문 셋, 넓은 세로(800pt 이상, Pro 11·13)는 목록·본문 둘, 좁은 세로(iPad mini 744pt)는 기본이 오른쪽 칸 하나만
    /// 보여 목록 없이 '…을 고르세요'만 떴던 것 — 메일 앱 세로처럼 고른 게 없으면 목록을 띄우고, 고르면 목록이 비켜 본문을 다 보이게.
    /// (automatic 으로 되돌리는 방식은 좁은 세로 → 가로로 돌렸을 때 사이드바가 다시 펼쳐지지 않았습니다.)
    @State private var splitColumns: NavigationSplitViewVisibility = .automatic
    @State private var padSize: CGSize = .zero
    /// 백그라운드에 다녀왔는지 — 돌아와 active 가 될 때 한 번 새로 고칩니다.
    @State private var wasBackground = false
    /// 앱을 열 때 띄우는 창 하나 — 서버 공지(15분에 한 번까지 물어 처음 보는 것만) 또는 새 버전.
    @State private var prompt: AppPrompt?
    /// 사용 중지 버전이면 그 문구 — 맨 위 띠(VersionBlockedBanner)를 띄웁니다(2026-12-02). 데모(스크린샷용)에서는 띄우지 않습니다.
    @State private var versionBlocked: String? = CommandLine.arguments.contains("-demo") ? nil : VersionPolicy.blockedMessage()
    @Environment(\.openURL) private var openURL
    /// 처음 설치했으면 오프닝과 투어 — 첫 화면부터 덮어 홈이 먼저 비치지 않게. 데모(시뮬레이터 확인용)는 `-tour` 를 줄 때만.
    @State private var showTour = CommandLine.arguments.contains("-demo") ? (CommandLine.arguments.contains("-tour") || CommandLine.arguments.contains("-tour17")) : TourStore.pending

    var body: some View {
        let dark = prefs.appTheme == .dark || (prefs.appTheme == .system && systemScheme == .dark)
        let palette = Palette.make(dark: dark, accentARGB: prefs.accentARGB)
        Group {
            if isPad { padRoot.onGeometryChange(for: CGSize.self) { CGSize(width: $0.size.width.rounded(), height: $0.size.height.rounded()) } action: { padSize = $0 } } else { phoneTabs }
        }
        // 예전 시험 빌드가 받아 둔 오프닝 영상을 지웁니다(지금은 스트리밍만).
        .task { OpeningVideo.removeOldDownloads() }
        // 사용 중지 버전 띠(2026-12-02) — 위에 덮지 않고 안전 영역으로 밀어 넣어, 아래 화면의 제목 막대·목록이 띠 밑에서 시작하게.
        // 탭을 옮기거나 시트를 열어도 남도록 탭 바·사이드바를 감싼 맨 바깥에 둡니다(시트는 그 위에 뜨므로 시트 안에선 안 보임).
        .safeAreaInset(edge: .top, spacing: 0) {
            if let versionBlocked {
                VersionBlockedBanner(message: versionBlocked).transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        // 화면 전체 뒤에도 같은 배경 — 두 칸 화면에서 위 막대 뒤나 열 사이가 비면 검게 보이던 것.
        .background { PageBackdrop() }
        .sheet(item: $nav.sheet) { item in
            item.view
                .environment(\.dismissDialog, { nav.dismissSheet() })
                .environment(\.palette, palette)
                .environment(model)
                .tint(palette.primary)
        }
        .overlay {
            if showTour {
                OnboardingView { withAnimation(.easeInOut(duration: 0.35)) { showTour = false } }
                    .transition(.opacity)
            }
        }
        .overlay { if let t = toast.text { ToastView(text: t) } }
        .environment(\.palette, palette)
        .environment(\.onPage, onPageColor)
        .preferredColorScheme(prefs.appTheme == .system ? nil : (dark ? .dark : .light))
        .tint(palette.primary)
        .task {
            guard !started else { return }
            started = true
            updateOnPage()
            #if DEBUG
            // 시뮬레이터 확인용 — `-axis 1` 은 타임라인, `-route meal` 처럼 화면을 바로 엽니다.
            let args = CommandLine.arguments
            if let i = args.firstIndex(of: "-axis"), i + 1 < args.count, args[i + 1] == "1" { nav.tab = .timeline }
            if let i = args.firstIndex(of: "-route"), i + 1 < args.count { DebugRoutes.open(args[i + 1]) }
            // `-bg solid` 처럼 배경 방식을 바로 바꿔 봅니다.
            if let i = args.firstIndex(of: "-bg"), i + 1 < args.count, let style = Prefs.BackgroundStyle(rawValue: args[i + 1]) { prefs.backgroundStyle = style }
            #endif
            // 정책을 먼저 받고 시작합니다(2026-12-02) — model.start 가 바로 포털을 동기화하므로, 관리자가 막은 뒤 처음 켤 때도
            // 그 동기화부터 멈추게. 15분 안에 받았으면 서버에 묻지 않고, 실패해도(6초 제한) 예전 응답으로 판단하고 넘어갑니다.
            await refreshVersionPolicy()
            await model.start()
            await checkPrompts()
        }
        .alert(prompt?.title ?? "", isPresented: Binding(get: { prompt != nil }, set: { if !$0 { dismissPrompt() } }), presenting: prompt) { p in
            switch p {
            case .notice(let n, let update):
                // 업데이트 공지(2026-12-02) — 새 버전이 있으면 앱의 '새 버전' 창과 같은 '버튼 | 나중에'. 이미 최신이면 버튼 없이 '확인'만.
                // 확인에 실패해 모를 때는 버튼을 두되, 누르면 한 번 더 확인하고 설치합니다(retryNoticeUpdate).
                // 시스템 알림 창은 버튼을 눌러야만 닫혀(바깥을 눌러도 안 닫힘) urgent 공지도 따로 막을 것이 없습니다.
                switch update {
                case .ready(let u):
                    Button(n.button ?? "업데이트") { AppUpdater.install(u); dismissPrompt() }
                    Button("나중에", role: .cancel) { dismissPrompt() }
                case .unknown:
                    Button(n.button ?? "업데이트") { retryNoticeUpdate(); dismissPrompt() }
                    Button("나중에", role: .cancel) { dismissPrompt() }
                case .off, .upToDate:
                    if let link = n.link, let button = n.button {
                        Button(button) { openURL(link); dismissPrompt() }
                        Button("닫기", role: .cancel) { dismissPrompt() }
                    } else {
                        Button("확인", role: .cancel) { dismissPrompt() }
                    }
                }
            case .update(let u):
                Button("업데이트") { AppUpdater.install(u); dismissPrompt() }
                Button("나중에", role: .cancel) { dismissPrompt() }
            }
        } message: { p in
            Text(p.message)
        }
        .onChange(of: background.version) { _, _ in updateOnPage() }
        .onChange(of: prefs.backgroundStyle) { _, _ in updateOnPage() }
        .onChange(of: sizeClass, initial: true) { _, c in if isPad { nav.setNarrow(c == .compact) } }
        .onChange(of: scenePhase) { _, new in
            // 돌아올 땐 background → inactive → active 로 두 번 바뀌어 'old == .background && new == .active' 는 맞지 않을 수 있습니다
            // — 백그라운드에 다녀왔는지를 따로 기억해 두고 active 가 될 때 새로 고칩니다.
            if new == .background { wasBackground = true }
            if new == .active && wasBackground {
                wasBackground = false
                // SideStore 에서 새로 고치고 돌아왔으면 만료가 밀렸으니 알림도 새 시각으로(2026-12-03).
                SignExpiry.schedule()
                Task { await refreshVersionPolicy(); await model.resumed(); await checkPrompts() }
            }
            // 다녀오지 않은 복귀(제어 센터를 내림 등)에도 받아 둔 값으로 다시 봅니다 — 백그라운드 새로 고침이 새 정책을 받았거나 7일이 지났을 수 있어서(2026-12-02).
            else if new == .active { applyVersionPolicy() }
            // 백그라운드로 갈 때마다 다음 새로 고침을 예약해 둡니다(iOS 가 정한 때에 깨웁니다).
            if new == .background { BackgroundWork.scheduleRefresh(); BackgroundWork.scheduleMorningBrief() }
        }
    }

    /// 사용 중지 버전 정책을 (15분 간격으로) 받아 띠를 맞춥니다 — 앱 공지와 같은 시점(켤 때·복귀할 때), 익명 앱 번호는 보내지 않습니다(2026-12-02).
    /// 공지 확인(checkPrompts) 안에 두지 않은 까닭: 그쪽은 투어 중·다른 창이 떠 있을 때 건너뛰고 model.start 뒤에야 돌아,
    /// 처음 설치한 사람이 투어에서 로그인하거나 켜자마자 하는 동기화가 정책을 받기 전에 나가 버립니다.
    private func refreshVersionPolicy() async {
        guard !CommandLine.arguments.contains("-demo") else { return }
        await VersionPolicy.refresh()
        applyVersionPolicy()
    }

    private func applyVersionPolicy() {
        guard !CommandLine.arguments.contains("-demo") else { return }
        let m = VersionPolicy.blockedMessage()
        if m != versionBlocked { withAnimation(.spring(duration: 0.35)) { versionBlocked = m } }
    }

    /// 투어 중에는 띄우지 않습니다 — 투어를 마치고 다음에 펼칠 때. 공지가 먼저, 없으면 새 버전.
    private func checkPrompts() async {
        guard !showTour, prompt == nil, !CommandLine.arguments.contains("-demo") else { return }
        // iOS 가 백그라운드로 깨운 채 화면이 먼저 만들어졌으면(사용자가 열지 않음) 묻지 않습니다 — 공지 확인이 익명 번호(x-install)를 보내
        // '오늘 연 사람'으로 세지므로(2026-12-02). 대신 돌아온 것으로 적어 두어, 실제로 앞에 올 때(active) 새로 고침과 함께 묻습니다.
        guard UIApplication.shared.applicationState != .background else { wasBackground = true; return }
        if let n = await RemoteNoticeStore.pending() {
            var update = NoticeUpdate.off
            if n.update { update = await noticeUpdate() }
            RemoteNoticeStore.notePresented(n)
            prompt = .notice(n, update)
            return
        }
        await AppUpdater.shared.check()
        if let u = AppUpdater.shared.prompt { prompt = .update(u) }
    }

    /// 업데이트 공지를 띄우기 직전에 새 버전이 있는지 — 이 빌드의 업데이트 경로 그대로 바로 확인합니다(2026-12-02).
    /// 6시간 간격은 무시(force):
    /// 공지가 '업데이트하라'고 하는데 몇 시간 전 결과로 '최신'이라고 하면 안 되어서. 공지가 뜰 때만이라 묻는 횟수는 하루 몇 번 안팎입니다.
    private func noticeUpdate() async -> NoticeUpdate {
        let updater = AppUpdater.shared
        await updater.check(force: true)
        if let u = updater.available { return .ready(u) }
        return updater.upToDate ? .upToDate : .unknown
    }

    /// 확인에 실패했던 업데이트 공지의 버튼 — 한 번 더 확인해 새 버전이 있으면 SideStore 로, 없으면 짧은 안내(2026-12-02).
    private func retryNoticeUpdate() {
        Task { @MainActor in
            let updater = AppUpdater.shared
            await updater.check(force: true)
            if let u = updater.available { AppUpdater.install(u) }
            else { Toast.show(updater.upToDate ? "최신 버전이 설치되어 있습니다" : "업데이트를 확인하지 못했습니다") }
        }
    }

    private func dismissPrompt() {
        switch prompt {
        case .notice(let n, let update):
            // 이미 최신이라 버튼 없이 보인 업데이트 공지는 repeat 이어도 다시 띄우지 않습니다 — 업데이트할 것이 없는데 날마다 조르지 않게(2026-12-02).
            RemoteNoticeStore.markSeen(n, forever: update == .upToDate)
            // 공지로 이 버전을 이미 알렸으니, 바로 뒤에 같은 버전의 '새 버전' 창이 또 뜨지 않게 — '나중에'를 누른 것과 같게 적습니다.
            // repeat 업데이트 공지는 다음 날 공지가 다시 알립니다.
            if case .ready(let u) = update { AppUpdater.shared.dismiss(u) }
        case .update(let u): AppUpdater.shared.dismiss(u)
        case nil: break
        }
        prompt = nil
    }

    private func stack<Root: View>(_ tab: AppTab, @ViewBuilder root: () -> Root) -> some View {
        NavigationStack(path: nav.path(tab)) {
            root()
                .pageBackground()
                .navigationDestination(for: Route.self) { RouteView(route: $0).pageBackground() }
        }
    }

    /// 아이폰 — 아래 탭 홈 · 타임라인 · 전체. '전체'도 제 스택을 가진 진짜 탭입니다(AllGridView 가 첫 화면).
    /// 15.2 에서는 '전체' 탭 누름을 가로채 탭은 그대로 두고 시트만 올렸는데, iOS 26 에서는 그렇게 한 번 가로챈 뒤부터 밀어 넣는
    /// 화면마다 안전 영역(위·아래 여백)과 환경(AppModel)을 받지 못해 제목·탭 바와 겹치고 죽었습니다(실기기 26.5.2 진단 기록과
    /// 26.5 시뮬레이터로 확인, 2026-11-27. iOS 27 에서는 멀쩡). 탭 선택은 시스템이 고른 그대로 따라야 합니다.
    private var phoneTabs: some View {
        TabView(selection: Binding(get: { nav.tab }, set: { t in
            // 보던 탭을 다시 누름 — 안쪽 화면이 열려 있으면 첫 화면으로, 타임라인 첫 화면이면 지금 시각으로(캘린더 앱의 '오늘' 탭처럼).
            if t == nav.tab {
                if !(nav.paths[t] ?? []).isEmpty { nav.paths[t] = [] }
                else if t == .timeline { nav.timelineNowTick += 1 }
            }
            nav.tab = t
        })) {
            Tab(AppTab.home.label, systemImage: AppTab.home.symbol, value: AppTab.home) {
                stack(.home) { HomeView(shown: nav.tab == .home && nav.isEmpty) }
            }
            Tab(AppTab.timeline.label, systemImage: AppTab.timeline.symbol, value: AppTab.timeline) {
                stack(.timeline) { TimeAxisView() }
            }
            Tab(AppTab.all.label, systemImage: AppTab.all.symbol, value: AppTab.all) { stack(.all) { AllGridView() } }
                .badge(model.alimUnread)
        }
    }

    /// 아이패드 — 설정 앱과 같은 시스템 사이드바. 목록이 있는 곳(게시판·알리미…)은 메일처럼 사이드바 | 목록 | 본문 세 칸,
    /// 나머지는 사이드바 | 화면 두 칸. 칸마다 제 막대를 가져 제목·단추가 섞이지 않습니다.
    @ViewBuilder private var padRoot: some View {
        let tab = nav.tab
        // 틀(세 칸 | 두 칸)은 검색 중에도 검색 전에 보던 칸을 따릅니다 — 검색어 첫 글자에서 틀이 바뀌면 사이드바가 새로 만들어져
        // 검색창 포커스·키보드가 닫히고 한글 조합(ㅁ+ㅏ)이 끊겼습니다. 세 칸이면 가운데 칸에 검색 결과, 연 결과는 오른쪽에.
        let layout = tab == .search ? (beforeSearch ?? .search) : tab
        // 좁은 창(compact)에선 세 칸이 접혀 오른쪽 칸이 뜨지 않으므로 — 목록을 한 칸 스택으로 그리고 글은 그 위에 밀어 넣습니다.
        if layout.isSplit, !nav.sectionNarrow, let root = layout.root {
            NavigationSplitView(columnVisibility: $splitColumns) {
                sidebar
            } content: {
                NavigationStack {
                    Group {
                        if tab == .search { UnifiedSearchView() } else { RouteView(route: root) }
                    }
                    .environment(\.listPane, true)
                    .pageBackground()
                }
                .navigationSplitViewColumnWidth(min: 320, ideal: 380, max: 460)
            } detail: {
                NavigationStack(path: nav.path(tab)) {
                    Group {
                        if let sel = nav.selection[tab] { RouteView(route: sel).id(sel) }
                        else { ContentUnavailableView(tab.emptyDetail, systemImage: tab.symbol) }
                    }
                    .pageBackground()
                    .navigationDestination(for: Route.self) { RouteView(route: $0).pageBackground() }
                }
            }
            .id("split-\(layout.rawValue)")
            .onAppear { fitColumns(layout) }
            .onChange(of: nav.selection[layout]) { _, _ in fitColumns(layout) }
            .onChange(of: padSize) { _, _ in fitColumns(layout) }
        } else {
            NavigationSplitView {
                sidebar
            } detail: {
                Group {
                    switch tab {
                    case .home: stack(.home) { HomeView(shown: nav.isEmpty) }
                    case .timeline: stack(.timeline) { TimeAxisView() }
                    case .search: stack(.search) { UnifiedSearchView() }
                    default: stack(tab) { if let root = tab.root { RouteView(route: root) } }
                    }
                }
                .id(tab)
                .background { PageBackdrop() }
            }
        }
    }

    /// 세 칸 화면의 보일 칸 — splitColumns 설명 참고.
    private func fitColumns(_ layout: AppTab) {
        guard padSize.width > 0 else { return }   // 크기를 알기 전엔 시스템에 맡김
        let want: NavigationSplitViewVisibility =
            padSize.width > padSize.height ? .all
            : padSize.width >= 800 ? .doubleColumn
            : (nav.selection[layout] == nil ? .doubleColumn : .detailOnly)
        if splitColumns != want { splitColumns = want }
    }

    private var sidebar: some View {
        List(selection: Binding<AppTab?>(get: { nav.tab }, set: { if let t = $0 { nav.tab = t } })) {
            ForEach(Navigator.sidebar, id: \.self) { t in
                Label(t.label, systemImage: t.symbol)
                    .badge(t == .alim ? model.alimUnread : 0)
                    .tag(t)
            }
        }
        .listStyle(.sidebar)
        // 한 화면에 다 들어오면 튕기며 스크롤되지 않게(넘칠 때만 스크롤).
        .scrollBounceBehavior(.basedOnSize)
        // 맨 위는 앱 이름 대신 통합 검색 — 설정 앱처럼 사이드바의 시스템 검색창. 입력하면 오른쪽에 결과.
        .searchable(text: $nav.searchQuery, placement: .sidebar, prompt: "통합 검색")
        // 검색어를 지우거나 취소하면 검색 전에 보던 칸으로(설정 앱처럼).
        .onChange(of: nav.searchQuery) { _, q in
            // 시작할 때와 지울 때 검색 칸에 쌓인 화면을 비웁니다 — 지난 검색에서 연 글이 새 결과 대신 먼저 보이지 않게.
            if !q.isEmpty && nav.tab != .search { beforeSearch = nav.tab; nav.paths[.search] = []; nav.tab = .search }
            else if q.isEmpty && nav.tab == .search, let back = beforeSearch { nav.tab = back; beforeSearch = nil; nav.paths[.search] = [] }
        }
        .toolbar(removing: .title)
        .navigationSplitViewColumnWidth(min: 220, ideal: 250, max: 300)
    }

    private func updateOnPage() {
        guard let blurred = background.blurred else { onPageColor = nil; return }
        onPageColor = PageBackground.onPageColor(window: UIScreen.main.bounds.size, image: blurred)
    }
}

/// 사용 중지 버전 띠(2026-12-02) — 메일·사진 앱의 '오프라인'·'동기화 일시 정지' 막대처럼 맨 위에 얇게 붙어, 앱은 계속 쓰되 무엇이 멈췄는지 알립니다.
/// 경고(주황) 삼각형 + 서버 문구 + 받아 둔 자료는 그대로라는 안내 + 업데이트 버튼. 닫기 버튼은 두지 않습니다 — 막힌 동안 늘 이유가 보여야
/// 조회가 왜 안 되는지 헷갈리지 않아서.
private struct VersionBlockedBanner: View {
    let message: String
    /// 확인 중 표시용 — @Observable 이라 checking 이 바뀌면 다시 그립니다. 저장 속성이 아닌 계산 속성이라 memberwise init 에 끼지 않습니다.
    private var updater: AppUpdater { AppUpdater.shared }

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "exclamationmark.triangle.fill")
                .font(.title3)
                .foregroundStyle(.orange)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(message).font(.subheadline.weight(.semibold)).fixedSize(horizontal: false, vertical: true)
                Text("학사시스템 연결을 멈췄습니다. 받아 둔 정보는 그대로 볼 수 있습니다.")
                    .font(.footnote).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
            }
            .accessibilityElement(children: .combine)
            Spacer(minLength: 0)
            Button(action: update) {
                if updater.checking { ProgressView().controlSize(.small) } else { Text("업데이트") }
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .controlSize(.small)
            .tint(.orange)
            .disabled(updater.checking)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
        // 시스템 막대와 같은 재질에 주황을 옅게 — 사진 배경 위에서도 글자가 읽히게. 상태 표시줄 뒤까지 이어 칠합니다.
        .background {
            ZStack {
                Rectangle().fill(.bar)
                Color.orange.opacity(0.14)
            }
            .ignoresSafeArea(edges: .top)
        }
        .overlay(alignment: .bottom) { Divider() }
    }

    /// 업데이트 공지 버튼(retryNoticeUpdate)과 같은 길 — 6시간 간격을 무시하고 바로 확인해 새 버전이 있으면 SideStore 로(없으면 릴리스 페이지).
    /// 새 버전이 아직 없으면(관리자가 최신 버전을 막고 고친 판을 준비 중) 짧은 안내만 — 막힌 상태는 그대로 둡니다.
    private func update() {
        Task { @MainActor in
            let updater = AppUpdater.shared
            await updater.check(force: true)
            if let u = updater.available { AppUpdater.install(u) }
            else { Toast.show(updater.upToDate ? "아직 새 버전이 없습니다. 잠시 후 다시 확인해 주세요" : "업데이트를 확인하지 못했습니다") }
        }
    }
}

private struct ToastView: View {
    let text: String
    @Environment(\.palette) private var palette
    var body: some View {
        VStack {
            Spacer()
            Text(text).font(.ui(.bodyMedium)).foregroundStyle(palette.dark ? Color.black : Color.white)
                .padding(.horizontal, 18).padding(.vertical, 12)
                .background(Capsule().fill(palette.dark ? Color.white.opacity(0.92) : Color.black.opacity(0.82)))
                .padding(.horizontal, 24).padding(.bottom, 110)
        }
        .transition(.opacity)
        .allowsHitTesting(false)
    }
}

/// 업데이트 뒤 설정에 처음 들어갈 때까지 톱니에 'N'.
@Observable
final class WhatsNew {
    static let shared = WhatsNew()
    private(set) var pending = false
    private static var current: String { (Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String) ?? "" }

    private init() {
        let seen = SharedContainer.defaults.string(forKey: "whats_new.seen")
        pending = seen != nil && seen != Self.current
        if seen == nil { markSeen() }
    }

    func markSeen() {
        pending = false
        SharedContainer.defaults.set(Self.current, forKey: "whats_new.seen")
    }
}



/// 앱을 열 때 뜨는 알림 창의 내용.
enum AppPrompt: Equatable {
    case notice(RemoteNotice, NoticeUpdate)
    case update(AppUpdate)

    var title: String {
        switch self {
        case .notice(let n, _): n.displayTitle
        case .update(let u): "새 버전 \(u.version)"
        }
    }

    var message: String {
        switch self {
        case .notice(let n, _): return n.body
        case .update(let u):
            // 릴리스 노트 첫 문장만 — 나머지는 설정 › HiHana Evo 정보 › 변경 사항에.
            let first = u.notes.split(separator: "\n").first.map(String.init) ?? ""
            return [first, AppUpdater.hasSideStore ? "SideStore에서 설치합니다. 앱 데이터는 그대로 남습니다." : "릴리스 페이지에서 파일을 받아 설치해 주세요."]
                .filter { !$0.isEmpty }.joined(separator: "\n\n")
        }
    }
}

/// 업데이트 공지(action "update")의 버튼 상태 — 띄우기 직전에 확인한 결과(2026-12-02).
enum NoticeUpdate: Equatable {
    /// 업데이트 공지가 아님.
    case off
    /// 새 버전이 있음 — 버튼이 그 파일을 SideStore 로 넘깁니다.
    case ready(AppUpdate)
    /// 이미 최신 — 버튼 없이 '확인'만, 닫으면 repeat 이어도 다시 띄우지 않음.
    case upToDate
    /// 확인 실패(네트워크 등) — 버튼은 두고, 누를 때 다시 확인.
    case unknown
}
