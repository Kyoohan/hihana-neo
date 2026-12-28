import Foundation
import Observation
import SwiftUI

/// 화면 하나 — 시트로 여는 곳들.
enum Route: Hashable {
    case allPanel
    case meal(LocalDate?)
    /// 그날 식단의 그 끼니로 — 타임라인의 급식 블록(아침 급식을 누르면 아침으로).
    case mealAt(LocalDate, Meal)
    case board
    case classroom
    case academic
    case timetable
    case apply
    case alim
    case weather(until: Date?)
    case settings(SettingsPage?)
    case boardPost(url: String, title: String?)
    case classroomPost(id: String)
    case web(url: String, title: String, resync: Bool)
    /// 좌석 신청 — [session] 은 처음 고를 타임 번호(타임라인의 '면학 N타임' 블록에서 왔을 때).
    case seats(SeatService, session: Int? = nil)
    /// 교과교실 신청을 그 타임으로(타임라인의 교과교실 면학 블록).
    case classroomApply(session: Int?)
    /// 심야면학을 그 타임으로(타임라인의 심야 블록).
    case midnightSession(Int)
    case quickApply(ApplyService)
    case history(ApplyService)
    case classroomStatus
    case midnight
    /// 상벌점 — 학교·생활관.
    case penalty
    /// 하나뉴스 — 학교 홈페이지 소식 목록과 그 글.
    case hanaNews
    case hanaNewsPost(id: Int)
    case portalSearch
    /// 통합 검색 — 게시판·클래스룸·일정·알리미를 한 번에.
    case search
    case classroomSearch
    case about
    case changelog
    case privacy
    case licenses
    case legal
    /// 방학 시간표 — 겨울방학 잔류와 방학 일정(2026-12-19).
    case vacation
}

/// 설정의 각 페이지.
enum SettingsPage: String, Hashable, CaseIterable {
    case account, display, widget, notify, board, classroom, meal, info
}

/// 앱 전체 상태 — 안드로이드 HiHanaEvoAppContent 의 상태와 불러오기 규칙을 그대로 옮겼습니다.
/// 화면이 쓰는 앱 모델 — 환경에 실려 온 것, 없으면 앱에 하나뿐인 모델([AppModel.current]).
/// 예전엔 `@Environment(AppModel.self)` 였는데, iOS 26.5 실기기에서 위 막대(툴바) 쪽 화면이 환경을 받기 전에 그려지면
/// 'AppModel 없음' 단언으로 앱이 죽었습니다(2026-11-27 크래시 기록 5건, 알리미·게시판을 열 때). 모델은 하나뿐이고
/// @Observable 이라 어디서 얻든 읽은 값의 변화는 그대로 따라갑니다.
@propertyWrapper
@MainActor
struct SharedModel: DynamicProperty {
    @Environment(AppModel.self) private var env: AppModel?
    init() {}
    var wrappedValue: AppModel { env ?? AppModel.current! }
}

@Observable
@MainActor
final class AppModel {
    let isDemo: Bool
    private let prefs = Prefs.shared

    // MARK: 계정
    var hasCredentials: Bool

    // MARK: 오늘
    /// 앱에 하나뿐인 모델 — 백그라운드 새로 고침이 실시간 활동을 맞출 때 씁니다.
    static weak var current: AppModel?
    var today = LocalDate.today()
    var now = Clock.now
    /// 날짜별 타임 → 장소.
    var places: [String: [PlanSlot: StudyPlace]] = [:]
    var week: TimetableWeek?
    var midnight: [LocalDate: [Schedule.MidnightBooking]] = [:]
    var isSyncing = false
    /// 전체 새로고침 — 급식·알리미까지 포함하므로 isSyncing 보다 길게 켜져 있습니다.
    var isRefreshingAll = false
    var offline = false
    var lastSyncAt: Date?

    // MARK: 급식
    var mealDays: [String: DayMeals] = [:]
    var neisDays: [String: [Meal: NeisMealInfo]] = [:]
    var isLoadingMeals = false

    // MARK: 시험
    /// 개별 공지에서 받은 내 시험(날짜·교시·고사실·과목) — nil 이면 아직 한 번도 못 받음.
    var examSeats: [ExamSeat]?
    /// 고사장 글을 보려면 본인확인번호가 필요한 상태 — 홈 시험 카드에 단추가 뜹니다.
    var examNeedsPin = false
    var examSeatsLoading = false

    // MARK: 학사일정
    var schedule: [HanaScheduleEntry] = []
    /// 관리자 귀가·귀교 보정(HomeStayRemote)이 바뀔 때 올라가는 번호 — context() 가 읽어 홈·타임라인이 다시 계산됩니다(2026-12-05).
    var homeStayFixRevision = 0
    var scheduleLoading = false
    var scheduleError: String?

    // MARK: 게시판
    var boardCategory: BoardCategory = .studentNotice
    var boardPosts: [HanaBoardPost] = []
    var boardLoading = false
    var boardError: String?
    var boardUnreadCounts: [BoardCategory: Int] = [:]
    /// 홈 카드는 늘 학생공지.
    var homeBoardPosts: [HanaBoardPost] = []
    var homeBoardLoading = false
    @ObservationIgnored private var boardForcedOnce = false

    // MARK: 알리미
    var alims: [HanaAlim] = []
    /// 최근 외출·외박 신청(반려·취소 포함 원본) — 타임라인과 홈 '지금'에 씁니다.
    var outings: [OutingRow] = []
    var alimUnread = 0
    var alimLoading = false
    var alimError: String?

    // MARK: 클래스룸
    var classroomLoading = false
    var classroomError: String?
    var classroomCourseFilter: String?

    let classroomStore = ClassroomStore.shared
    let bridge = ClassroomBridge.shared
    let boardAgenda = BoardAgendaStore.shared
    let boardRead = BoardReadStore.shared
    let summarizer = PostSummarizer.shared
    let brief = MorningBrief.shared
    let nav = Navigator.shared

    @ObservationIgnored private var tickTask: Task<Void, Never>?

    init(demo: Bool = CommandLine.arguments.contains("-demo")) {
        isDemo = demo
        hasCredentials = demo || Credentials.hasAny
        lastSyncAt = Prefs.shared.lastSyncAt
        if demo {
            week = Sample.week
            mealDays[today.iso] = Sample.meals
            mealDays[today.adding(days: 1).iso] = Sample.meals
            schedule = Sample.schedule(today)
            homeBoardPosts = Sample.board(today)
            boardPosts = homeBoardPosts
            alims = Sample.alims
            // `-noOuting`: 외출 없는 날의 화면을 보려고(외출은 드물어서 신청·내역 등에서 외출 카드가 빠진 모습을 확인).
            outings = CommandLine.arguments.contains("-noOuting") ? [] : Sample.outings(today)
            // `-demoExam`: 오늘·내일이 시험 날인 모습(지어낸 과목·고사실) — 홈 시험 카드·시험 날 일과 확인용.
            if CommandLine.arguments.contains("-demoExam") { examSeats = Sample.examSeats(today) }
            alimUnread = alims.filter { !$0.read }.count
            ClassroomStore.shared.installSample()
        } else {
            week = JSONCache.read(TimetableWeek.self, "timetable_latest")?.value
            schedule = AcademicRepository.cachedSchedule()
            HomeStaySchedule.remember(schedule)
            homeBoardPosts = BoardCategory.merge(BoardCategory.allCases.map { AcademicRepository.cachedBoard($0) ?? [] })
            alims = markLocalRead(AcademicRepository.cachedAlim())
            alimUnread = alims.filter { !$0.read }.count
            for d in -1...13 { let day = today.adding(days: d); if let m = MealCache.load(day) { mealDays[day.iso] = m } }
            midnight = MidnightSchedule.load()
            JSONCache.remove(ExamPlan.legacyCacheName)
            SharedContainer.defaults.removeObject(forKey: "exam_seats.auto_day")
            examSeats = JSONCache.read([ExamSeat].self, ExamPlan.cacheName)?.value
        }
        reloadPlaces()
    }

    // MARK: 계산

    var holidays: [LocalDate: String] { HomeStaySchedule.holidays(schedule) }

    func context() -> Schedule.Context {
        _ = homeStayFixRevision
        let places = self.places
        var ctx = Schedule.Context(week: week, holidays: holidays, placeFor: { date, slot in
            places[date.iso]?[slot] ?? slot.defaultPlace
        }, midnight: midnight, homeStay: HomeStaySchedule.compute(schedule, cohort: prefs.cohort), outings: outingSpans(), exams: examPlan)
        ctx.customDays = winterDays(ctx)
        return ctx
    }

    /// 단축 수업·방학 일과(WinterPlan) — 잔류 여부·방학 일정을 바꾸면(WinterStore.revision) 다시 계산됩니다. 화면이 보는
    /// 어제~2주 뒤만(타임라인은 -1~+6일) — context() 는 자주 불려 방학 전체를 매번 만들지 않습니다.
    func winterDays(_ ctx: Schedule.Context) -> [LocalDate: Schedule.CustomDay] {
        WinterStore.shared.days(cohort: prefs.cohort, from: today.adding(days: -1), to: today.adding(days: 14), isRestDay: ctx.isRestDay)
    }

    /// 시험 날 판정 재료 — 하드코딩 시험 기간(내 학년)과 받아 둔 내 시험.
    var examPlan: ExamPlan { ExamPlan(grade: prefs.studentGrade, seats: examSeats) }

    /// 그 날이 시험 날이면 그날 시험(교시 → 과목·고사실). 휴일 판정은 학사일정의 빨간날까지.
    func examDay(_ date: LocalDate) -> ExamDayInfo? {
        examPlan.day(date, isRestDay: Schedule.Context(week: nil, holidays: holidays).isRestDay(date))
    }

    /// 홈 시험 카드 — 데일리 브리핑 자리에.
    struct ExamCard: Equatable {
        let day: ExamDayInfo
        /// 내일 시험을 미리 보여 주는지.
        let tomorrow: Bool
        /// 있으면 줄 대신 이 한 줄 — "오늘 시험 끝"·"오늘은 내 시험이 없습니다"·"기말고사가 종료되었습니다. 수고하셨습니다.".
        var doneText: String? = nil
        /// 카드 날짜 뒤에 남은 내 시험 날 — 접으면 카드 날짜만, 펼치면 이것까지(2026-12-05 요청).
        var later: [ExamDayInfo] = []
        /// 이번 시험 기간에 남은 내 시험이 없음 — 기간 마지막 날 밤까지 수고 인사.
        var finished = false

        /// "기말고사가 종료되었습니다. 수고하셨습니다." — 이름 끝 받침으로 이/가(시험 → 시험이). 2026-12-05 요청 문구.
        static func finishedText(_ name: String) -> String {
            let batchim = name.unicodeScalars.last.map { (0xAC00...0xD7A3).contains($0.value) && ($0.value - 0xAC00) % 28 != 0 } ?? false
            return "\(name)\(batchim ? "이" : "가") 종료되었습니다. 수고하셨습니다."
        }

        /// 펼친 목록을 찾는 범위 — 시험 기간(5일)과 사이 주말을 넉넉히.
        static let lookaheadDays = 14

        /// 안드로이드 ExamSchedule.card 와 같은 규칙. 시험 날: 마지막 시험이 끝나기 전까지 '오늘 시험', 끝나면 내일도 내 시험이면
        /// '내일 시험', 뒤에 남은 시험이 있으면 "오늘 시험 끝", 없으면 그 기간 마지막 날 밤까지 "○○가 종료되었습니다. 수고하셨습니다.".
        /// 시험 전날은 18시부터 '내일 시험'. 그 밖엔 nil(브리핑).
        static func make(today: LocalDate, minutes: Int, dayOf: (LocalDate) -> ExamDayInfo?) -> ExamCard? {
            // 그날 내가 치를 시험이 있는지 — 개별 공지를 받았는데 그날 내 시험이 없으면 없는 날.
            func mine(_ d: ExamDayInfo?) -> ExamDayInfo? {
                guard let d, !d.known || !d.seats.isEmpty else { return nil }
                return d
            }
            func later(than date: LocalDate) -> [ExamDayInfo] {
                (1...lookaheadDays).compactMap { mine(dayOf(date.adding(days: $0))) }
            }
            let tomorrow = today.adding(days: 1)
            if let d = dayOf(today) {
                if let end = d.lastExamEnd, minutes < end { return ExamCard(day: d, tomorrow: false, later: later(than: today)) }
                if let next = mine(dayOf(tomorrow)) { return ExamCard(day: next, tomorrow: true, later: later(than: tomorrow)) }
                let rest = later(than: today)
                if rest.isEmpty {
                    let name = SemesterCalendar.exams.first { $0.contains(today) }?.name ?? "시험"
                    return ExamCard(day: d, tomorrow: false, doneText: finishedText(name), finished: true)
                }
                let done = d.known && d.seats.isEmpty ? "오늘은 내 시험이 없습니다" : "오늘 시험 끝"
                return ExamCard(day: d, tomorrow: false, doneText: done, later: rest)
            }
            if minutes >= 18 * 60, let next = mine(dayOf(tomorrow)) {
                return ExamCard(day: next, tomorrow: true, later: later(than: tomorrow))
            }
            return nil
        }
    }

    func examCard(now: Date) -> ExamCard? {
        ExamCard.make(today: today, minutes: now.minutesOfDay) { examDay($0) }
    }

    /// 시험 날 아침 알림 — AI 브리핑 대신 기기에서 "1교시 과목(고사실) · 3교시 …"(서버를 부르지 않음). 시험 날이 아니면 nil.
    func examMorningText(_ day: LocalDate) -> (title: String, body: String)? {
        guard let d = examDay(day) else { return nil }
        if d.known {
            let items = d.seats.keys.sorted().compactMap { p in d.seats[p].map { s in "\(p)교시 \(s.subject)" + (s.room.map { "(\($0))" } ?? "") } }
            if items.isEmpty { return ("오늘 시험", "오늘은 내 시험이 없습니다 · 14시까지 전날 1타임 자리에서 자습") }
            return ("오늘 시험", items.joined(separator: " · "))
        }
        let items = ExamDayTimes.periods.keys.sorted().compactMap { p in ExamDayTimes.periods[p].map { "\(p)교시 \(ExamDayTimes.clock($0.start))" } }
        return ("오늘 시험", items.joined(separator: " · ") + " · 고사장은 개별 공지에서 확인하세요")
    }

    func blocks(for date: LocalDate) -> [Block] { Schedule.blocks(for: date, context: context()) }

    var hasTimetable: Bool { week != nil }

    /// 게시글에서 AI 가 뽑은 일정 + 안 낸 클래스룸 과제 마감 — 숨긴 수업·다른 학년 일정은 뺍니다.
    var agendaExtras: [AgendaItem] {
        let hidden = classroomStore.hidden
        let hiddenPosts = Set((classroomStore.snapshot?.posts ?? []).filter { hidden.contains($0.courseId) }.map(\.id))
        let cohort = prefs.cohort
        let fromBoard = boardAgenda.items().filter { $0.forCohort(cohort) }.filter { item in
            guard item.source == .classroom, item.id.hasPrefix("cr:") else { return true }
            let postID = item.id.dropFirst(3).split(separator: ":").first.map(String.init) ?? ""
            return !hiddenPosts.contains(postID)
        }
        return fromBoard + (classroomConnected ? (classroomStore.visible?.agenda() ?? []) : []) + UserAgendaStore.shared.items()
    }

    var classroomConnected: Bool { bridge.connected || classroomStore.sampleMode }

    var classroomSnapshot: ClassroomSnapshot? { classroomConnected ? classroomStore.visible : nil }

    func mealPick(now: Date) -> MealPick? {
        MealRules.current(today: today, todayMeals: mealDays[today.iso], tomorrowMeals: mealDays[today.adding(days: 1).iso], now: now, holidays: holidays)
    }

    /// 1타임 면학감독 교사.
    var weekday1Supervisor: String? {
        let t = Supervision.weekday1Teachers(schedule, date: today, grade: prefs.studentGrade)
        return t.isEmpty ? nil : t.joined(separator: " ")
    }

    // MARK: 시작

    func start() async {
        startTicking()
        if isDemo { return }
        async let fixes: Void = refreshHomeStayFixes()
        // 급식은 공개 엔드포인트 — 로그인 없이.
        await loadMealDay(today, force: false)
        await loadMealDay(today.adding(days: 1), force: false)
        if hasCredentials {
            await refreshTimetable(force: false)
            await syncPlaces()
            async let s: Void = loadSchedule(force: false)
            async let b: Void = loadHomeBoard(force: false)
            async let a: Void = loadAlim(force: false)
            async let c: Void = loadClassroom(force: false)
            async let o: Void = loadOutings()
            async let x: Void = loadExamSeats(force: false)
            _ = await (s, b, a, c, o, x)
            if homeBoardPosts.isEmpty && !boardForcedOnce { boardForcedOnce = true; await loadHomeBoard(force: true) }
            if boardAgenda.needsRebuild { await rebuildBoardAgenda() }
        } else {
            await loadClassroom(force: false)
        }
        await fixes
        await ensureBrief()
        publishSurfaces()
    }

    /// 위젯·실시간 활동을 지금 값에 맞춥니다 — 바뀐 게 없으면 아무것도 하지 않습니다.
    func publishSurfaces() {
        guard !isDemo else { return }
        WidgetBridge.publish(self)
        LiveActivityController.update(model: self)
    }

    private func startTicking() {
        tickTask?.cancel()
        tickTask = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(20))
                guard let self else { return }
                self.now = Clock.now
                let day = LocalDate.today(now: self.now)
                if day != self.today {
                    self.today = day
                    self.reloadPlaces()
                    // 자정을 넘기면 새 '내일' 급식도 — 앱을 켜 둔 채 하루가 지나면 밤 간식 뒤 홈·위젯의 다음 급식 칸이 비었습니다.
                    if !self.isDemo { Task { await self.loadMealDay(day, force: false); await self.loadMealDay(day.adding(days: 1), force: false) } }
                }
                self.publishSurfaces()
                if Date().timeIntervalSince(self.lastStaleCheck) >= 10 * 60 { Task { await self.refreshStale() } }
            }
        }
    }

    /// 관리자 귀가·귀교 보정을 받아(5분에 한 번까지) 바뀌었으면 화면·위젯을 다시 — 로그인과 상관없는 학교 전체 값이라 계정 없이도.
    func refreshHomeStayFixes() async {
        guard !isDemo else { return }
        if await HomeStayRemote.refresh() {
            homeStayFixRevision += 1
            publishSurfaces()
        }
    }

    /// 앱으로 돌아올 때 — 포털에서 장소를 바꾼 뒤 돌아오면 새로 받습니다.
    func resumed() async {
        now = Clock.now
        today = LocalDate.today(now: now)
        await refreshHomeStayFixes()
        guard !isDemo, hasCredentials else { return }
        await loadMealDay(today, force: true)
        await loadMealDay(today.adding(days: 1), force: false)
        await syncFromHana()
        // 앱을 다시 펼치면 클래스룸도 바로 — 스크립트가 5분마다 올리니 2분 넘은 사본이면 새로 받습니다(안드로이드 14.3).
        await loadClassroom(force: bridge.pending)
        // 홈·타임라인의 게시판 글과 학사일정도 — 캐시 수명(게시판 10분·학사일정 하루)이 지났을 때만 서버에 묻습니다.
        await loadHomeBoard(force: false)
        await loadSchedule(force: false)
        await loadExamSeats(force: false)
        // 다시 펼칠 때도 오늘 브리핑을 맞춥니다(2026-12-02 점검) — 예전엔 처음 켤 때·당겨서 새로 고칠 때·설정을 바꿀 때만 만들어, 앱을 띄워 둔 채
        // 날이 바뀌면 아침 알림이 그날 브리핑 없이 걸렸습니다. AI 는 ensure 규칙대로(재료가 같으면 안 부르고, 바뀌어도 20분에 한 번).
        await ensureBrief()
    }

    /// 마지막 자동 확인 — 켜 둔 채 10분마다 한 번(게시판 캐시 수명과 같게).
    @ObservationIgnored private var lastStaleCheck = Date()

    /// 낡은 것만 조용히 다시 받기 — 타임라인을 열 때, 켜 둔 동안 10분마다. 캐시가 살아 있으면 네트워크를 타지 않습니다.
    func refreshStale() async {
        guard !isDemo, hasCredentials, !isRefreshingAll else { return }
        lastStaleCheck = Date()
        await refreshHomeStayFixes()
        await loadHomeBoard(force: false)
        await loadSchedule(force: false)
        await loadClassroom(force: false)
    }

    func reloadPlaces() {
        for d in -1...13 { let day = today.adding(days: d); places[day.iso] = PlaceStore.places(for: day) }
        if isDemo { places[today.iso] = Sample.places }
    }

    // MARK: 급식

    func loadMealDay(_ date: LocalDate, force: Bool) async {
        if force || MealCache.load(date, maxAge: MealCache.ttl) == nil {
            isLoadingMeals = true
            try? await MealCache.refresh(date)
            isLoadingMeals = false
        }
        if let m = MealCache.load(date) { mealDays[date.iso] = m }
    }

    func loadNeis(_ date: LocalDate) async {
        let info = await NeisMeal.load(date)
        if !info.isEmpty { neisDays[date.iso] = info }
    }

    // MARK: 시간표·면학 위치

    func refreshTimetable(force: Bool) async {
        if !force, let stored = JSONCache.read(TimetableWeek.self, "timetable_latest"), JSONCache.isFresh(stored.at, ttl: 6 * 3600) {
            week = stored.value
            return
        }
        if let w = await TimetableSync.fetch() {
            week = w
            JSONCache.write(w, "timetable_latest")
            offline = false
        }
    }

    /// 오늘의 면학 위치 — 면학 배정 + 교과교실 신청 + 1인2기·방과후.
    func syncPlaces() async {
        do {
            let rest = context().isRestDay(today)
            let sync = try await DailySync.fetch(today)
            DailySync.apply(sync, date: today, isRestDay: rest)
            reloadPlaces()
            offline = false
            prefs.lastSyncAt = Date()
            lastSyncAt = prefs.lastSyncAt
        } catch let e as URLError where [.notConnectedToInternet, .timedOut, .cannotConnectToHost, .networkConnectionLost].contains(e.code) {
            offline = true
        } catch let e as PortalError where e.needsAccount {
            hasCredentials = Credentials.hasAny
        } catch {}
    }

    /// 학사시스템 전체 — 면학 위치와 시간표를 새로(캐시 아님).
    func syncFromHana() async {
        guard hasCredentials else { nav.open(.settings(.account)); return }
        isSyncing = true
        defer { isSyncing = false }
        await syncPlaces()
        await refreshTimetable(force: true)
        await MidnightSchedule.refresh(model: self)
    }

    /// 신청·취소 뒤 — 면학 위치를 뒤에서 다시 받습니다.
    func syncPlacesSoon() { Task { await syncPlaces() } }

    /// 끌어내려 새로고침 — 급식, 학사시스템, 알리미, 홈 목록까지.
    func refreshAll() async {
        guard !isRefreshingAll else { return }
        isRefreshingAll = true
        defer { isRefreshingAll = false }
        if isDemo { try? await Task.sleep(for: .milliseconds(600)); return }
        await loadMealDay(today, force: true)
        if hasCredentials {
            await syncFromHana()
            await loadAlim(force: true)
            await loadHomeBoard(force: true)
            // 당겨서 새로 고칠 땐 하루 한 번 제한 없이 — 시험 카드가 뜨는 기간(시험 21일 전 ~ 끝)이거나 오늘·내일이 시험 날일 때만.
            if SemesterCalendar.inSeatFetchWindow(today, grade: prefs.studentGrade) || examCard(now: now) != nil { await loadExamSeats(force: true) }
        }
        await loadClassroom(force: true)
        await loadOutings()
        await ensureBrief()
    }

    // MARK: 외출·외박

    /// 최근 신청 20건 — 지나간 것·반려·취소는 쓸 때 거릅니다. 실패하면 이전 것을 그대로 둡니다.
    func loadOutings() async {
        if isDemo { return }
        guard hasCredentials else { return }
        guard let r = try? await OutingAPI.list(.all, page: 1, pageSize: 20) else { return }
        await OutingNotify.process(r.rows)
        if r.rows != outings { outings = r.rows; publishSurfaces() }
    }

    /// 실제로 나가 있는(또는 나갈) 구간 — 신청·승인·복귀만(반려 8·취소 32 제외), 실제 시각이 있으면 그것을.
    func outingSpans() -> [OutingSpan] {
        outings.compactMap { o in
            guard o.state != 8 && o.state != 32, let s = o.actualOut ?? o.plannedOut, let e = o.actualBack ?? o.plannedBack, e > s else { return nil }
            return OutingSpan(start: s, end: e, reason: o.reason, pending: o.state == 2)
        }
    }

    // MARK: 시험 — 개별 공지의 내 고사장

    /// 내 고사장·과목 — 앱을 열 때(복귀 포함) 하루 한 번, 시험 시작 21일 전부터 끝날 때까지만 저절로. [force] 면(당겨서 새로 고침·
    /// 본인확인 뒤) 언제나. 본인확인이 필요하면 examNeedsPin 만 켜고 번호는 묻지 않습니다(카드의 단추로).
    func loadExamSeats(force: Bool) async {
        guard !isDemo, hasCredentials, !examSeatsLoading else { return }
        let dayKey = ExamPlan.autoDayKey
        if !force {
            guard SemesterCalendar.inSeatFetchWindow(today, grade: prefs.studentGrade) else { return }
            if SharedContainer.defaults.string(forKey: dayKey) == today.iso { return }
        }
        examSeatsLoading = true
        defer { examSeatsLoading = false }
        do {
            let fresh = try await ExamSeatsAPI.fetch(today: today)
            examNeedsPin = false
            SharedContainer.defaults.set(today.iso, forKey: dayKey)
            // 빈 목록이 앞으로의 시험이 든 목록을 덮지 않게 — 세션 문제로 잠깐 비어 와도 고사장이 사라지지 않게.
            if fresh.isEmpty, let old = examSeats, old.contains(where: { $0.date >= today }) { return }
            if fresh != examSeats {
                examSeats = fresh
                JSONCache.write(fresh, ExamPlan.cacheName)
                publishSurfaces()
            }
        } catch is ExamSeatsAPI.PinRequired {
            examNeedsPin = true
            // 저절로 받는 건 하루 한 번 — 번호가 필요하다는 걸 알았으면 앱을 열 때마다 다시 묻지 않습니다.
            SharedContainer.defaults.set(today.iso, forKey: dayKey)
        } catch {}
    }

    // MARK: 학사일정

    func loadSchedule(force: Bool) async {
        if isDemo { return }
        scheduleLoading = true
        scheduleError = nil
        defer { scheduleLoading = false }
        do {
            schedule = try await AcademicRepository.schedule(force: force)
            HomeStaySchedule.remember(schedule)
        } catch let e as PortalError where e.needsAccount {
            scheduleError = e == .missingCredentials ? academicNeedsLogin : (e.errorDescription ?? academicNeedsLogin)
        } catch is CancellationError {
        } catch {
            scheduleError = error.localizedDescription
        }
    }

    // MARK: 게시판

    func loadBoard(force: Bool) async {
        if isDemo { boardPosts = Sample.board(today); return }
        boardLoading = true
        boardError = nil
        defer { boardLoading = false }
        do {
            let category = boardCategory
            let posts = try await AcademicRepository.board(category, force: force)
            guard category == boardCategory else { return }
            boardPosts = posts
            // 홈 칸은 다섯 게시판을 합친 것 — 방금 받은 게시판을 받아 둔 나머지와 다시 합칩니다(네트워크 없이).
            homeBoardPosts = BoardCategory.merge(BoardCategory.allCases.map { $0 == category ? posts : (AcademicRepository.cachedBoard($0) ?? []) })
            refreshBoardCounts(fetchAll: false)
            Task { await summarizer.prefetch(posts) }
        } catch let e as PortalError where e.needsAccount {
            boardError = e == .missingCredentials ? academicNeedsLogin : (e.errorDescription ?? academicNeedsLogin)
        } catch is CancellationError {
        } catch {
            boardError = error.localizedDescription
        }
    }

    func selectBoard(_ c: BoardCategory) {
        boardCategory = c
        boardPosts = AcademicRepository.cachedBoard(c) ?? []
        Task { await loadBoard(force: false) }
    }

    /// 홈 칸·타임라인용 — 다섯 게시판(학생공지·교과공지·가정통신문·우정학사공지·학생게시판)을 함께 받아 최신순으로 합칩니다.
    /// 게시판 탭과 같은 캐시라 대부분 네트워크를 타지 않습니다. 한 게시판이 실패하면 그 게시판은 받아 둔 목록으로.
    func loadHomeBoard(force: Bool) async {
        if isDemo { return }
        homeBoardLoading = true
        defer { homeBoardLoading = false }
        func fetch(_ c: BoardCategory) async -> [HanaBoardPost] {
            (try? await AcademicRepository.board(c, force: force)) ?? AcademicRepository.cachedBoard(c) ?? []
        }
        async let a = fetch(.studentNotice)
        async let b = fetch(.subjectNotice)
        async let c = fetch(.homeLetter)
        async let d = fetch(.woojeong)
        async let e = fetch(.studentBoard)
        let lists = await [a, b, c, d, e]
        guard lists.contains(where: { !$0.isEmpty }) else { return }
        // 처음 받는 게시판의 기존 글이 모두 '새 글'로 세지지 않게 — 게시판 탭 배지와 같은 처리.
        for (cat, list) in zip(BoardCategory.allCases, lists) { boardRead.seedIfNeeded(cat, list) }
        let merged = BoardCategory.merge(lists)
        homeBoardPosts = merged
        // 합친 목록은 길어서 위쪽만 요약을 미리 — 나머지는 게시판 탭에서 그 게시판을 열 때 채웁니다.
        Task { await summarizer.prefetch(Array(merged.prefix(15))) }
    }

    /// 게시판별 안 읽은 글 수 — [fetchAll] 이면 아직 안 받은 게시판 목록도 받아 옵니다(조회만).
    func refreshBoardCounts(fetchAll: Bool) {
        Task {
            if fetchAll && !isDemo { for c in BoardCategory.allCases { _ = try? await AcademicRepository.board(c) } }
            var counts: [BoardCategory: Int] = [:]
            for c in BoardCategory.allCases {
                guard let list = AcademicRepository.cachedBoard(c) else { continue }
                boardRead.seedIfNeeded(c, list)
                counts[c] = boardRead.unreadCount(list)
            }
            boardUnreadCounts = counts
        }
    }

    /// '모두 읽음' — 받아 둔 모든 게시판의 글을 읽은 것으로(앱 안에서만).
    func markAllBoardsRead() {
        for c in BoardCategory.allCases { if let list = AcademicRepository.cachedBoard(c) { boardRead.markRead(list) } }
        refreshBoardCounts(fetchAll: false)
    }

    /// [select] 는 아이패드 두 칸의 왼쪽 목록에서 고른 것 — 오른쪽 칸을 바꿉니다.
    func openBoardPost(_ post: HanaBoardPost, select: Bool = false) {
        boardRead.markRead([post])
        refreshBoardCounts(fetchAll: false)
        go(.boardPost(url: post.url, title: post.title), select: select)
    }

    private func go(_ route: Route, select: Bool) { if select { nav.select(route) } else { nav.open(route) } }

    /// 게시글 일정 보관함 규칙이 바뀐 뒤 한 번 — 받아 둔 게시판마다 위쪽 글의 요약을 새로 받아 일정을 다시 채웁니다.
    private func rebuildBoardAgenda() async {
        for c in BoardCategory.allCases { if let list = AcademicRepository.cachedBoard(c) { await summarizer.prefetch(Array(list.prefix(20))) } }
        boardAgenda.markRebuilt()
    }

    // MARK: 알리미

    private func markLocalRead(_ list: [HanaAlim]) -> [HanaAlim] {
        let readIDs = AlimReadStore.read()
        var seen = Set<String>()
        // 같은 선생님이 같은 내용을 잇달아 두 번 보내면 하나만.
        return list.map { a in var a = a; if !a.read && readIDs.contains(a.id) { a.read = true }; return a }
            .filter { seen.insert(($0.writer ?? "") + "\u{0}" + $0.content.trimmingCharacters(in: .whitespaces)).inserted }
    }

    func loadAlim(force: Bool) async {
        if isDemo { return }
        alimLoading = true
        alimError = nil
        defer { alimLoading = false }
        do {
            let list = try await AcademicRepository.alim(force: force)
            // 앱에서는 읽었는데 하이하나에는 아직 안 읽음인 것 — 다시 보내 맞춥니다.
            let readIDs = AlimReadStore.read()
            let pending = list.filter { !$0.read && readIDs.contains($0.id) }
            if !pending.isEmpty { Task { _ = await AcademicAPI.markAlimRead(pending.map(\.portalIdx)) } }
            alims = markLocalRead(list)
            alimUnread = alims.filter { !$0.read }.count
            Notifier.processAlims(alims)
        } catch let e as PortalError where e.needsAccount {
            alimError = academicNeedsLogin
        } catch is CancellationError {
        } catch {
            alimError = error.localizedDescription
        }
    }

    func openAlimScreen() {
        nav.open(.alim)
    }

    /// 알리미 한 건 읽음 — 앱과 하이하나 모두.
    func markAlimRead(_ alim: HanaAlim) {
        AlimReadStore.markRead([alim.id])
        alims = alims.map { var a = $0; if a.id == alim.id { a.read = true }; return a }
        alimUnread = alims.filter { !$0.read }.count
        if !alim.read && !isDemo { Task { if let reason = await AcademicAPI.markAlimRead([alim.portalIdx]) { alimSyncFailed(reason) } } }
    }

    /// 모두 읽음 — 포털의 '전체 읽음'을 보내고, 안 되면 하나씩. 끝나면 실제 상태로 다시 받습니다.
    func markAllAlimRead() {
        let unread = alims.filter { !$0.read }
        AlimReadStore.markRead(alims.map(\.id))
        alims = alims.map { var a = $0; a.read = true; return a }
        alimUnread = 0
        guard !isDemo else { return }
        Task {
            let all = await AcademicAPI.markAllAlimRead()
            if let all, let one = await AcademicAPI.markAlimRead(unread.map(\.portalIdx)) { alimSyncFailed("\(all) · \(one)") }
            await loadAlim(force: true)
        }
    }

    /// 알리미 열기 — 읽음 처리하고 하이하나 알리미 화면을 앱 안 웹으로.
    func openAlim(_ alim: HanaAlim, select: Bool = false) {
        markAlimRead(alim)
        go(.web(url: alimURL(alim.portalIdx), title: "알리미", resync: false), select: select)
    }

    private func alimSyncFailed(_ reason: String) {
        Toast.show("하이하나에는 읽음으로 반영하지 못했습니다 (\(reason))")
    }

    // MARK: 클래스룸

    /// 연결돼 있을 때만 — 10분 안에 받은 스냅샷이 있으면 [force] 가 아니면 그대로.
    func loadClassroom(force: Bool) async {
        if classroomStore.sampleMode { return }
        bridge.refreshFlags()
        guard bridge.connected || bridge.pending else { return }
        if !force, bridge.connected, let s = classroomStore.snapshot, Date().timeIntervalSince(s.fetchedAt) < ClassroomStore.ttl { return }
        classroomLoading = true
        classroomError = nil
        defer { classroomLoading = false }
        do {
            let snapshot = try await bridge.fetch()
            classroomStore.seedReadIfNeeded(snapshot.posts)
            classroomStore.save(snapshot)
            Task { await ClassroomAPI.extractEvents(snapshot.visible(classroomStore.hidden)) }
        } catch {
            classroomError = error.localizedDescription
        }
    }

    func openClassroomPost(_ post: ClassroomPost, select: Bool = false) {
        classroomStore.markRead([post])
        go(.classroomPost(id: post.id), select: select)
    }

    /// 통합 일정에서 게시글·클래스룸 일정을 눌렀을 때.
    /// 이 일정을 누르면 열리는 화면 — 학사일정 목록에서 고른 줄을 표시할 때.
    func agendaRoute(_ item: AgendaItem) -> Route? {
        switch item.source {
        case .board: item.url.map { .boardPost(url: $0, title: item.detail.map { $0.components(separatedBy: " · ").last ?? $0 }) }
        case .classroom: classroomStore.snapshot?.posts.first { "c:\($0.courseId):\($0.id)" == item.id || item.id.hasPrefix("cr:\($0.id):") }.map { .classroomPost(id: $0.id) }
        case .academic, .mine: nil
        }
    }

    func openAgenda(_ item: AgendaItem, select: Bool = false) {
        switch item.source {
        case .board:
            if let url = item.url { go(.boardPost(url: url, title: item.detail.map { $0.components(separatedBy: " · ").last ?? $0 }), select: select) }
        case .classroom:
            let post = classroomStore.snapshot?.posts.first { "c:\($0.courseId):\($0.id)" == item.id || item.id.hasPrefix("cr:\($0.id):") }
            if let post { openClassroomPost(post, select: select) } else if let url = item.url.flatMap(URL.init(string:)) { UIApplication.shared.open(url) }
        case .academic:
            break
        case .mine:
            // 내 일정은 눌러서 고칩니다.
            if let e = UserAgendaStore.shared.find(item.id) { nav.present(UserEventEditor(edit: e)) }
        }
    }

    // MARK: 데일리 브리핑

    func ensureBrief() async {
        // 샘플 화면에선 요약 서버를 부르지 않습니다(무료 사용량).
        if isDemo { brief.aiEnabled = false }
        // 시험 날엔 홈의 브리핑 자리를 시험 카드가 쓰므로 AI 브리핑을 만들지 않습니다(무료 사용량).
        if examDay(today) != nil { return }
        // 새로 설치한 뒤엔 시간표·학사일정을 다 받기 전에 만들면 '이번 주 일정 없음'으로 굳어 버립니다 —
        // 계정을 연결하고 시간표와 학사일정을 받은 뒤에야 오늘 브리핑을 만듭니다(연동이 끝나면 afterLink 가 다시 부릅니다).
        guard let input = briefInput(for: today) else { return }
        await brief.ensure(today: today, input: input)
    }

    /// [day] 브리핑의 재료 — 시간표·학사일정을 아직 못 받았으면 nil(내용을 모름). 아침 알림을 걸 때도 같은 재료로 미리 추립니다
    /// (2026-12-02 점검 — 알림이 ensureBrief 와 다른 재료를 쓰지 않게 한곳으로 뺌). 여러 날을 볼 때는 [extras] 를 한 번만 계산해 넘깁니다.
    func briefInput(for day: LocalDate, extras: [AgendaItem]? = nil) -> MorningBrief.Input? {
        if !isDemo && (!hasCredentials || week == nil || schedule.isEmpty) { return nil }
        var briefCtx = Schedule.Context(week: week, holidays: holidays)
        briefCtx.customDays = winterDays(briefCtx)
        return MorningBrief.input(today: day, blocks: Schedule.blocks(for: day, context: briefCtx),
                                  schedule: schedule, cohort: prefs.cohort, extras: extras ?? agendaExtras)
    }

    /// 그날 수업이 있는지 — 귀가 기간·외박·빨간날까지 반영한 하루(blocks(for:))로 봅니다. 안드로이드 아침 알림의 '수업 없는 날' 판단과 같은 자리.
    func hasLessons(on day: LocalDate) -> Bool {
        blocks(for: day).contains { b in
            if case .lesson = b.kind { return true }
            return false
        }
    }

    // MARK: 계정

    /// 아이디·비밀번호로 로그인해 보고, 되면 저장합니다. 실패하면 새로 넣은 계정은 남기지 않습니다(계정 잠금 방지).
    func signIn(id: String, password: String) async throws {
        // 사용 중지 버전이면 계정을 바꾸기 전에 멈춥니다(2026-12-02) — 아래 resetSession 이 세션 쿠키를 지운 뒤 login 이 막히면
        // 로그인도 못 하고 원래 세션만 잃습니다. 문구는 PortalError.versionBlocked 그대로(설정·투어의 실패 문구 자리에 뜸).
        try PortalClient.checkVersion()
        // 실패하면 원래 계정으로 되돌립니다(2026-12-02 점검) — 예전엔 무조건 지워서, 잘 되던 계정에 비밀번호를 한 글자 틀리게
        // 다시 넣거나 네트워크가 끊기기만 해도 계정이 사라졌고, hasCredentials 는 true 로 남아 화면이 '연결됨'인 채 동작하지 않았습니다.
        let previous: (id: String, password: String)? = Credentials.memId.flatMap { i in Credentials.memPwd.map { (id: i, password: $0) } }
        let previousBlocked = PortalClient.loginBlocked
        Credentials.save(id: id, password: password)
        await PortalClient.shared.resetSession()
        do {
            try await PortalClient.shared.login()
            hasCredentials = true
            Task { await afterLink() }
        } catch {
            if let previous {
                // save 가 새 계정 실패로 걸린 멈춤을 풉니다. 다만 원래 계정이 이미 멈춰 있었으면(웹에서 비밀번호를 바꿈 등)
                // 그대로 다시 멈춥니다 — 틀린 줄 아는 옛 비밀번호로 자동 로그인을 다시 보내 계정이 잠기지 않게.
                Credentials.save(id: previous.id, password: previous.password)
                if previousBlocked { SharedContainer.defaults.set(true, forKey: PortalClient.blockedKey) }
            } else {
                Credentials.clear()
            }
            hasCredentials = isDemo || Credentials.hasAny
            throw error
        }
    }

    /// 연동 직후 — 시간표·일정·게시판·알리미를 바로.
    func afterLink() async {
        await refreshTimetable(force: true)
        await syncPlaces()
        await loadSchedule(force: true)
        await loadHomeBoard(force: true)
        await loadAlim(force: true)
        await loadOutings()
        await ensureBrief()
    }

    func signOut() {
        Credentials.clear()
        hasCredentials = false
        week = nil
        schedule = []
        homeBoardPosts = []
        boardPosts = []
        alims = []
        alimUnread = 0
        // 외출·외박도 — 남아 있으면 로그아웃(다른 계정으로 바꾸기) 뒤에도 이전 계정의 외출이 타임라인·위젯·실시간 활동에 떴습니다.
        outings = []
        // 개별 공지에서 받은 내 고사장도 — 다른 계정으로 바꾸면 이전 학생의 시험이 일과·위젯에 남지 않게.
        examSeats = nil
        examNeedsPin = false
        SharedContainer.defaults.removeObject(forKey: ExamPlan.autoDayKey)
        for name in ["timetable_latest", "places", "academic_schedule_4w", "academic_exams", "academic_alim", ExamPlan.cacheName, ExamPlan.legacyCacheName] { JSONCache.remove(name) }
        for c in BoardCategory.allCases { JSONCache.remove("academic_board_\(c.bmtIdx)") }
        reloadPlaces()
        publishSurfaces()
        Task { await PortalClient.shared.resetSession() }
    }
}
