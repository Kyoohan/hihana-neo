import Foundation

/// 학교 일과 — 안드로이드 shared/Timetable.kt 와 같은 시각·같은 규칙(심야면학·귀가 기간 포함).
enum Schedule {
    // 자정 기준 분.
    static let defaultPeriodTimes: [Int: (start: Int, end: Int)] = [
        1: (8 * 60 + 20, 9 * 60 + 10),
        2: (9 * 60 + 20, 10 * 60 + 10),
        3: (10 * 60 + 20, 11 * 60 + 10),
        4: (11 * 60 + 20, 12 * 60 + 10),
        5: (13 * 60 + 10, 14 * 60),
        6: (14 * 60 + 10, 15 * 60),
        7: (15 * 60 + 10, 16 * 60),
    ]
    static let breakfast = (start: 6 * 60 + 50, end: 8 * 60)
    static let lunch = (start: 12 * 60 + 10, end: 13 * 60 + 10)
    static let dinner = (start: 17 * 60 + 50, end: 19 * 60)
    static let snack = (start: 21 * 60, end: 21 * 60 + 30)
    /// 주말·휴일 아침·점심 — 평일보다 길고 늦습니다(2026-11-29 사용자 확인: 아침 06:50~08:30, 점심 12:00~13:30). 저녁·간식은 평일과 같음.
    static let weekendBreakfast = (start: 6 * 60 + 50, end: 8 * 60 + 30)
    static let weekendLunch = (start: 12 * 60, end: 13 * 60 + 30)
    /// 등교 및 조회 — 아침시간이 끝난 뒤 쉬는 시간 전까지.
    static let morningAssemblyEnd = 8 * 60 + 10
    /// 면학이 끝난 뒤 이 시각 전까지는 아무것도 보이지 않습니다.
    static let wakeTime = 6 * 60 + 50

    enum Sessions {
        static let weekday0 = StudySession(name: "면학 0타임", start: 16 * 60 + 20, end: 17 * 60 + 50)
        static let weekday1 = StudySession(name: "면학 1타임", start: 19 * 60, end: 21 * 60)
        static let weekday2 = StudySession(name: "면학 2타임", start: 21 * 60 + 30, end: 23 * 60 + 10)
        static let weekend1 = StudySession(name: "면학 1타임", start: 13 * 60 + 30, end: 15 * 60 + 30)
        static let weekend2 = StudySession(name: "면학 2타임", start: 16 * 60, end: 17 * 60 + 50)
        static let weekend3 = StudySession(name: "면학 3타임", start: 19 * 60, end: 21 * 60)
        static let weekend4 = StudySession(name: "면학 4타임", start: 21 * 60 + 30, end: 23 * 60 + 10)

        static func session(for slot: PlanSlot) -> StudySession {
            switch slot {
            case .weekday0: weekday0
            case .weekday1: weekday1
            case .weekday2: weekday2
            case .weekend1: weekend1
            case .weekend2: weekend2
            case .weekend3: weekend3
            case .weekend4: weekend4
            }
        }
    }

    /// 심야면학 신청 한 건 — 신청한 날 0시 기준 분(자정을 넘기면 1440 이상, 23:50–01:00 → 1430–1500).
    struct MidnightBooking: Codable, Equatable {
        let session: Int
        let start: Int
        let end: Int
        let seat: String?
    }

    /// 학사일정의 귀가·귀교로 정한 그 날의 상태.
    enum HomeStay: String, Codable {
        /// 귀가하는 날 — 1타임부터 일정이 없습니다.
        case leave
        /// 귀가와 귀교 사이 — 하루 종일 일정이 없습니다.
        case away
        /// 귀교하는 날 — 귀교 시각(밤 9시)부터 일정이 시작합니다.
        case `return`
    }

    /// 일과를 그리는 데 필요한 바깥 정보 — 포털에서 받은 값들.
    struct Context {
        var week: TimetableWeek?
        /// 학사일정의 빨간날(날짜 → 이름).
        var holidays: [LocalDate: String] = [:]
        /// 그 날 그 타임의 면학 위치.
        var placeFor: (LocalDate, PlanSlot) -> StudyPlace? = { _, _ in nil }
        /// 날짜별 심야면학 신청.
        var midnight: [LocalDate: [MidnightBooking]] = [:]
        /// 날짜별 귀가 상태.
        var homeStay: [LocalDate: HomeStay] = [:]
        /// 외출·외박 — 그동안의 일과는 빼고 외출 블록으로.
        var outings: [OutingSpan] = []
        /// 시험 기간(하드코딩)과 개별 공지의 내 시험 — 있으면 시험 날은 시간표 대신 시험 일과로. nil 이면 시험 날을 따지지 않습니다.
        var exams: ExamPlan? = nil
        /// 그날만의 일과(단축 수업·방학) — 있으면 시간표·평소 일과 대신. WinterPlan 이 기수·잔류 여부로 계산합니다(2026-12-19).
        var customDays: [LocalDate: CustomDay] = [:]

        /// 휴일 일과인지 — 토·일요일이거나 학사일정의 빨간날.
        func isRestDay(_ date: LocalDate) -> Bool { date.weekday >= 6 || holidays[date] != nil }

        /// [from] 이후(당일 포함) 가장 가까운 귀교일.
        func nextHomeReturn(from: LocalDate) -> LocalDate? {
            homeStay.filter { $0.value == .return && $0.key >= from }.keys.min()
        }

        /// 귀가일 일정이 끝나는 시각 — 평일은 1인2기(0타임)가 끝나는 17:50, 휴일은 1타임 시작 13:30.
        func homeLeaveAt(_ date: LocalDate) -> Int { isRestDay(date) ? Sessions.weekend1.start : Sessions.weekday0.end }
    }

    /// 귀교 시각 — 밤 9시. 그 전까지가 귀가 기간입니다.
    static let homeReturnAt = 21 * 60

    /// 하루를 빈틈 없는 블록으로 — 심야면학을 이어 붙이고 귀가 기간이면 비웁니다.
    static func blocks(for date: LocalDate, context: Context) -> [Block] {
        applyOutings(date, applyHomeStay(date, blocksWithMidnight(date, context: context), context: context), context.outings)
    }

    /// 외출·외박에 걸치는 블록을 빼고 그 날에 걸친 만큼의 외출 블록을 넣습니다.
    private static func applyOutings(_ date: LocalDate, _ blocks: [Block], _ outings: [OutingSpan]) -> [Block] {
        let dayStart = date.startOfDay, dayEnd = date.adding(days: 1).startOfDay
        let spans = outings.filter { $0.start < dayEnd && $0.end > dayStart }
        guard !spans.isEmpty else { return blocks }
        var out = blocks.filter { b in !spans.contains { $0.start < b.end && b.start < $0.end } }
        out += spans.map { Block(kind: .outing($0), start: max($0.start, dayStart), end: min($0.end, dayEnd)) }
        return out.sorted { $0.start < $1.start }
    }

    private static func blocksWithMidnight(_ date: LocalDate, context: Context) -> [Block] {
        let base = baseBlocks(for: date, context: context)
        let today = (context.midnight[date] ?? []).sorted { $0.start < $1.start }
        let carry = (context.midnight[date.adding(days: -1)] ?? []).filter { $0.end > 24 * 60 }
        if today.isEmpty && carry.isEmpty { return base }
        var result = base
        func at(_ m: Int) -> Date { date.at(minutes: m) }
        func session(_ b: MidnightBooking, _ offset: Int) -> StudySession { StudySession(name: "심야 \(b.session)타임", start: b.start - offset, end: b.end - offset) }
        func block(_ b: MidnightBooking, _ offset: Int) -> Block {
            Block(kind: .study(session(b, offset), .midnight(seat: b.seat)), start: at(b.start - offset), end: at(b.end - offset))
        }
        if !today.isEmpty {
            // 끝의 빈 블록(마지막 면학 ~ 자정)을 걷어 내고 그 자리에 휴식 → 심야 타임을 잇습니다.
            let tail = result.last?.isBlank == true ? result.removeLast() : nil
            var cursor = tail?.start ?? result.last?.end ?? at(24 * 60)
            for b in today {
                let start = at(b.start)
                if start < cursor { continue }
                if start > cursor {
                    let next = NextUp.study(session(b, 0), .midnight(seat: b.seat))
                    result.append(Block(kind: .gap(Gap(label: "휴식", fallbackTitle: "휴식", caption: "심야 \(b.session)타임까지", next: next, accent: .idle)), start: cursor, end: start))
                }
                result.append(block(b, 0))
                cursor = at(b.end)
            }
            if cursor < at(24 * 60) { result.append(Block(kind: .blank, start: cursor, end: at(24 * 60))) }
        }
        if !carry.isEmpty {
            // 전날 심야가 자정을 넘겨 이어지는 부분 — 블록은 전날 시작 시각 그대로 두어 진행률이 맞게 합니다.
            let carryEnd = at(carry.map(\.end).max()! - 24 * 60)
            if let head = result.first, head.isBlank {
                result.removeFirst()
                if carryEnd < head.end { result.insert(Block(kind: .blank, start: carryEnd, end: head.end), at: 0) }
            }
            result.insert(contentsOf: carry.map { block($0, 24 * 60) }, at: 0)
        }
        return result
    }

    /// 귀가 기간에는 일정을 비웁니다 — 귀가일은 1타임부터, 그 사이 날은 하루 종일, 귀교일은 밤 9시 전까지.
    private static func applyHomeStay(_ date: LocalDate, _ blocks: [Block], context: Context) -> [Block] {
        guard let stay = context.homeStay[date] else { return blocks }
        let startOfDay = date.at(minutes: 0)
        let endOfDay = date.at(minutes: 24 * 60)
        switch stay {
        case .away:
            // 방학 일정(직접 넣은 수업·잔류 일과)이 있는 날은 집에 있어도 그 일정을 보여 줍니다(2026-12-19).
            if context.customDays[date]?.items.isEmpty == false { return blocks }
            return [Block(kind: .blank, start: startOfDay, end: endOfDay)]
        case .return:
            let cutoff = date.at(minutes: homeReturnAt)
            let kept = blocks.filter { $0.end > cutoff }.map { b -> Block in var b = b; if b.start < cutoff { b.start = cutoff }; return b }
            return [Block(kind: .blank, start: startOfDay, end: cutoff)] + kept
        case .leave:
            let cutoff = date.at(minutes: context.homeLeaveAt(date))
            let kept = blocks.filter { $0.start < cutoff }.map { block -> Block in
                var b = block
                if b.end > cutoff { b.end = cutoff }
                // 1타임을 기다리던 구간(저녁시간 등)은 이제 귀가를 기다립니다.
                if case .gap(var g) = b.kind, !(b.end < cutoff) {
                    g.fallbackTitle = "귀가"; g.caption = "귀가까지"; g.next = nil
                    b.kind = .gap(g)
                }
                return b
            }
            return kept + [Block(kind: .blank, start: kept.last?.end ?? startOfDay, end: endOfDay)]
        }
    }

    private static func baseBlocks(for date: LocalDate, context: Context) -> [Block] {
        // 시험 날은 시간표·0타임·평소 면학 블록을 통째로 시험 일과로 바꿉니다 — 홈·타임라인·실시간 활동·위젯이 모두 여기를 거칩니다.
        // 심야면학 이어 붙이기·귀가·외출은 그 뒤 단계에서 평소대로.
        if let day = context.exams?.day(date, isRestDay: context.isRestDay(date)) { return examDayBlocks(date, day, context: context) }
        if let day = context.customDays[date] { return customBlocks(date, day, context: context) }
        func at(_ minutes: Int) -> Date { date.at(minutes: minutes) }
        func studyBlock(_ slot: PlanSlot) -> Block {
            let s = Sessions.session(for: slot)
            return Block(kind: .study(s, context.placeFor(date, slot)), start: at(s.start), end: at(s.end))
        }
        func nextStudy(_ slot: PlanSlot) -> NextUp { .study(Sessions.session(for: slot), context.placeFor(date, slot)) }
        func gap(_ g: Gap, _ from: Int, _ to: Int) -> Block { Block(kind: .gap(g), start: at(from), end: at(to)) }

        var result: [Block] = []
        let week = context.week
        let times: (Int) -> (start: Int, end: Int)? = { p in
            if let t = week?.periodTimes?[p], t.count == 2 { return (t[0], t[1]) }
            return defaultPeriodTimes[p]
        }

        if context.isRestDay(date) {
            // ===== 주말·휴일 =====
            let wake = min(wakeTime, Sessions.weekend1.start)
            if wake > 0 { result.append(Block(kind: .blank, start: at(0), end: at(wake))) }
            // 기상 → 아침시간(~08:30) → 수업 없음 → 점심시간(12:00~13:30) → 1타임. 예전엔 기상부터 1타임까지가 통째로
            // '수업 없음'이라 주말 타임라인에 아침·점심 급식이 없었습니다(학교는 주말에도 세 끼 — NEIS 급식으로 확인). 안드로이드 Timetable.kt 와 같음.
            let next1 = nextStudy(.weekend1)
            var cursor = wake
            if weekendBreakfast.end > cursor {
                result.append(gap(Gap(label: "아침시간", fallbackTitle: "아침시간", caption: "1타임까지", next: next1, accent: .breakfast), cursor, weekendBreakfast.end))
                cursor = weekendBreakfast.end
            }
            let lunchStart = max(cursor, weekendLunch.start)
            if lunchStart > cursor {
                let restLabel = context.holidays[date].map { "\($0) · 수업 없음" } ?? "주말 · 수업 없음"
                result.append(gap(Gap(label: restLabel, fallbackTitle: "수업 없음", caption: "1타임까지", next: next1, accent: .idle), cursor, lunchStart))
            }
            if Sessions.weekend1.start > lunchStart {
                result.append(gap(Gap(label: "점심시간", fallbackTitle: "점심시간", caption: "1타임까지", next: next1, accent: .lunch), lunchStart, Sessions.weekend1.start))
            }
            result.append(studyBlock(.weekend1))
            result.append(gap(Gap(label: "쉬는 시간", fallbackTitle: "쉬는 시간", caption: "2타임까지", next: nextStudy(.weekend2), accent: .breakTime), Sessions.weekend1.end, Sessions.weekend2.start))
            result.append(studyBlock(.weekend2))
            result.append(gap(Gap(label: "저녁시간", fallbackTitle: "저녁시간", caption: "3타임까지", next: nextStudy(.weekend3), accent: .dinner), dinner.start, dinner.end))
            result.append(studyBlock(.weekend3))
            result.append(gap(Gap(label: "간식시간", fallbackTitle: "간식시간", caption: "4타임까지", next: nextStudy(.weekend4), accent: .snack), snack.start, snack.end))
            result.append(studyBlock(.weekend4))
            result.append(Block(kind: .blank, start: at(Sessions.weekend4.end), end: at(24 * 60)))
        } else {
            // ===== 평일 ===== 포털에서 받은 그 요일 과목표만 씁니다 — 없으면 시간 기반 블록만.
            let today = week?.lessons[date.weekday] ?? [:]
            var cursor = 0

            for p in today.keys.sorted() {
                guard let t = times(p), let lesson = today[p] else { continue }
                if cursor < t.start {
                    let next = NextUp.lesson(period: p, lesson)
                    if cursor == 0 {
                        // 자정~기상은 빈 화면, 그 뒤 아침시간 → 등교 및 조회 → 쉬는 시간.
                        let wakeStart = min(wakeTime, t.start)
                        if wakeStart > 0 { result.append(Block(kind: .blank, start: at(0), end: at(wakeStart))) }
                        let breakfastEnd = min(breakfast.end, t.start)
                        if breakfastEnd > wakeStart {
                            result.append(gap(Gap(label: "아침시간", fallbackTitle: "아침시간", caption: "\(p)교시까지", next: next, accent: .breakfast), wakeStart, breakfastEnd))
                        }
                        let assemblyEnd = min(morningAssemblyEnd, t.start)
                        if assemblyEnd > breakfastEnd {
                            result.append(gap(Gap(label: "등교 및 조회", fallbackTitle: "등교 및 조회", caption: "\(p)교시까지", next: next, accent: .lesson), breakfastEnd, assemblyEnd))
                        }
                        if t.start > assemblyEnd {
                            result.append(gap(Gap(label: "쉬는 시간", fallbackTitle: "쉬는 시간", caption: "\(p)교시까지", next: next, accent: .breakTime), assemblyEnd, t.start))
                        }
                    } else if cursor == lunch.start && t.start == lunch.end {
                        result.append(gap(Gap(label: "점심시간", fallbackTitle: "점심시간", caption: "\(p)교시까지", next: next, accent: .lunch), cursor, t.start))
                    } else {
                        result.append(gap(Gap(label: "쉬는 시간", fallbackTitle: "쉬는 시간", caption: "\(p)교시까지", next: next, accent: .breakTime), cursor, t.start))
                    }
                }
                result.append(Block(kind: .lesson(period: p, lesson), start: at(t.start), end: at(t.end)))
                cursor = t.end
            }

            if today.isEmpty {
                let s0 = Sessions.weekday0.start
                let blankEnd = min(wakeTime, s0)
                if blankEnd > 0 { result.append(Block(kind: .blank, start: at(0), end: at(blankEnd))) }
                if blankEnd < s0 {
                    result.append(gap(Gap(label: "수업 없음", fallbackTitle: "오늘 수업 없음", caption: "0타임까지", next: nextStudy(.weekday0), accent: .idle), blankEnd, s0))
                }
            } else if cursor < Sessions.weekday0.start {
                result.append(gap(Gap(label: "일과 종료", fallbackTitle: "오늘 수업 끝", caption: "0타임까지", next: nextStudy(.weekday0), accent: .idle), cursor, Sessions.weekday0.start))
            }

            result.append(studyBlock(.weekday0))
            result.append(gap(Gap(label: "저녁시간", fallbackTitle: "저녁시간", caption: "1타임까지", next: nextStudy(.weekday1), accent: .dinner), dinner.start, dinner.end))
            result.append(studyBlock(.weekday1))
            result.append(gap(Gap(label: "간식시간", fallbackTitle: "간식시간", caption: "2타임까지", next: nextStudy(.weekday2), accent: .snack), snack.start, snack.end))
            result.append(studyBlock(.weekday2))
            result.append(Block(kind: .blank, start: at(Sessions.weekday2.end), end: at(24 * 60)))
        }
        return result
    }

    /// 시험 날 하루 — 출처: 2학기 중간고사 학생 연수 자료(기말고사도 같다고 가정).
    /// 08:20–13:50 네 교시(교시마다 10분 전 입실), 내 시험이 있는 교시는 과목·고사실, 없는 교시는 자습(전날 1타임 면학 자리 —
    /// 연수 자료: 08~14시는 전일 면학 1타임 신청 좌석). 오후는 면학 1타임 A·B·C(그날 1타임 위치)와 2타임(그날 2타임 위치).
    private static func examDayBlocks(_ date: LocalDate, _ day: ExamDayInfo, context: Context) -> [Block] {
        func at(_ m: Int) -> Date { date.at(minutes: m) }
        func gap(_ g: Gap, _ from: Int, _ to: Int) -> Block { Block(kind: .gap(g), start: at(from), end: at(to)) }
        let yesterday = date.adding(days: -1)
        let morningPlace = context.placeFor(yesterday, context.isRestDay(yesterday) ? .weekend1 : .weekday1)
        let place1 = context.placeFor(date, .weekday1)
        var place2 = context.placeFor(date, .weekday2)
        // 시험 기간엔 도서관 2타임을 쓸 수 없습니다 — 제목(도서관)은 그대로 두고 자리 옆에 안내를 붙입니다.
        if case .library(let seat)? = place2 { place2 = .library(seat: "\(seat) · 시험 기간 도서관 2타임 사용 불가") }

        let periods: [(ExamPeriod, start: Int, end: Int)] = ExamDayTimes.periods.keys.sorted().map { p in
            let t = ExamDayTimes.periods[p]!
            let kind: ExamPeriod.Kind
            if let seat = day.seats[p] { kind = .exam(subject: seat.subject, room: seat.room) }
            else if day.known { kind = .selfStudy(morningPlace) }
            else { kind = .unknown }
            return (ExamPeriod(period: p, kind: kind, checkIn: t.start - ExamDayTimes.checkInBefore), t.start, t.end)
        }
        func caption(_ e: ExamPeriod) -> String {
            e.isSelfStudy ? "\(e.period)교시까지" : "\(e.period)교시까지 · \(ExamDayTimes.clock(e.checkIn)) 입실"
        }

        var result: [Block] = []
        // 자정~기상은 빈 화면, 그 뒤 아침시간 → 등교 및 조회 → 쉬는 시간(평일과 같은 흐름).
        let first = periods[0]
        let next1 = NextUp.exam(first.0)
        if wakeTime > 0 { result.append(Block(kind: .blank, start: at(0), end: at(wakeTime))) }
        result.append(gap(Gap(label: "아침시간", fallbackTitle: "아침시간", caption: caption(first.0), next: next1, accent: .breakfast), wakeTime, breakfast.end))
        result.append(gap(Gap(label: "등교 및 조회", fallbackTitle: "등교 및 조회", caption: caption(first.0), next: next1, accent: .lesson), breakfast.end, morningAssemblyEnd))
        result.append(gap(Gap(label: "쉬는 시간", fallbackTitle: "쉬는 시간", caption: caption(first.0), next: next1, accent: .breakTime), morningAssemblyEnd, first.start))
        var cursor = first.start
        for (e, start, end) in periods {
            if start > cursor {
                let isLunch = cursor == ExamDayTimes.lunch.start && start == ExamDayTimes.lunch.end
                result.append(gap(Gap(label: isLunch ? "점심시간" : "쉬는 시간", fallbackTitle: isLunch ? "점심시간" : "쉬는 시간", caption: caption(e),
                                      next: .exam(e), accent: isLunch ? .lunch : .breakTime), cursor, start))
            }
            result.append(Block(kind: .exam(e), start: at(start), end: at(end)))
            cursor = end
        }

        func study(_ s: StudySession, _ place: StudyPlace?) -> Block { Block(kind: .study(s, place), start: at(s.start), end: at(s.end)) }
        let a = ExamDayTimes.study1A, b = ExamDayTimes.study1B, c = ExamDayTimes.study1C, two = ExamDayTimes.study2
        // 마지막 교시 뒤 점심 — 이름은 그대로("점심시간"), 위젯이 이 이름으로 급식 메뉴를 띄웁니다.
        let lunch = ExamDayTimes.lunch
        if cursor <= lunch.start && lunch.end < a.start {
            if cursor < lunch.start {
                result.append(gap(Gap(label: "쉬는 시간", fallbackTitle: "쉬는 시간", caption: "1타임까지", next: .study(a, place1), accent: .breakTime), cursor, lunch.start))
            }
            result.append(gap(Gap(label: "점심시간", fallbackTitle: "점심시간", caption: "1타임까지", next: .study(a, place1), accent: .lunch), lunch.start, lunch.end))
            cursor = lunch.end
        }
        if a.start > cursor {
            result.append(gap(Gap(label: "쉬는 시간", fallbackTitle: "쉬는 시간", caption: "1타임까지", next: .study(a, place1), accent: .breakTime), cursor, a.start))
        }
        result.append(study(a, place1))
        result.append(gap(Gap(label: "휴식", fallbackTitle: "휴식", caption: "1타임B까지", next: .study(b, place1), accent: .breakTime), a.end, b.start))
        result.append(study(b, place1))
        result.append(gap(Gap(label: "저녁시간", fallbackTitle: "저녁시간", caption: "1타임C까지", next: .study(c, place1), accent: .dinner), b.end, ExamDayTimes.dinner.end))
        if c.start > ExamDayTimes.dinner.end {
            result.append(gap(Gap(label: "쉬는 시간", fallbackTitle: "쉬는 시간", caption: "1타임C까지", next: .study(c, place1), accent: .breakTime), ExamDayTimes.dinner.end, c.start))
        }
        result.append(study(c, place1))
        result.append(gap(Gap(label: "간식시간", fallbackTitle: "간식시간", caption: "2타임까지", next: .study(two, place2), accent: .snack), c.end, two.start))
        result.append(study(two, place2))
        result.append(Block(kind: .blank, start: at(two.end), end: at(24 * 60)))
        return result
    }

    // MARK: 그날만의 일과 (단축 수업·방학)

    /// 시간표·평소 일과 대신 쓰는 하루 — 안드로이드 Timetable.CustomDay 와 같음. [items] 사이 빈 시간은 [gapName],
    /// 첫 칸 전과 마지막 칸 뒤는 빈 화면입니다. 외출·귀가·심야면학은 평소처럼 이 위에 얹힙니다.
    struct CustomDay: Equatable {
        var items: [CustomItem]
        /// 칸 사이 빈 시간의 이름 — 학교 일과는 '쉬는 시간', 집에서 보내는 방학 날은 '자유 시간'.
        var gapName = "쉬는 시간"
    }

    enum CustomItem: Equatable {
        /// 시간표 수업 — [weekday] 요일 [period] 교시 과목을 이 시각에(1/5 처럼 다른 요일 시간표도). 과목이 없으면 빠집니다.
        case period(start: Int, end: Int, period: Int, weekday: Int)
        /// 행사·방학 일정 — [label] 이 상태 줄(없으면 제목), [place] 는 장소.
        case event(start: Int, end: Int, title: String, place: String? = nil, label: String? = nil, map: Bool = false)
        /// 면학 타임 — 평소 그 칸의 면학 위치.
        case study(StudySession, PlanSlot)
        /// 조회·식사·자습처럼 '다음 것'을 기다리는 구간.
        case rest(start: Int, end: Int, name: String, accent: Accent)

        var start: Int {
            switch self {
            case .period(let s, _, _, _), .event(let s, _, _, _, _, _), .rest(let s, _, _, _): s
            case .study(let session, _): session.start
            }
        }
        var end: Int {
            switch self {
            case .period(_, let e, _, _), .event(_, let e, _, _, _, _), .rest(_, let e, _, _): e
            case .study(let session, _): session.end
            }
        }
        var isRest: Bool { if case .rest = self { true } else { false } }
    }

    /// 오늘 찾아갈 곳 — 아직 끝나지 않은 일정 중 길찾기를 켠 첫 일정(하는 중이면 그 일정).
    static func nextMapBlock(_ blocks: [Block], now: Date) -> Block? { blocks.first { $0.mapPlace != nil && $0.end > now } }

    private static func customBlocks(_ date: LocalDate, _ day: CustomDay, context: Context) -> [Block] {
        func at(_ m: Int) -> Date { date.at(minutes: m) }
        let lessons = context.week?.lessons
        func lesson(_ weekday: Int, _ period: Int) -> Lesson? { lessons?[weekday]?[period] }
        // 과목이 없는 시간표 칸은 빼고, 겹치면 먼저 시작한 것을 남깁니다.
        var items: [CustomItem] = []
        for item in day.items.filter({ $0.end > $0.start }).filter({ i in
            if case .period(_, _, let p, let w) = i { return lesson(w, p) != nil }
            return true
        }).sorted(by: { ($0.start, $0.end) < ($1.start, $1.end) }) where items.last.map({ item.start >= $0.end }) ?? true {
            items.append(item)
        }
        guard let first = items.first, let lastItem = items.last else { return [Block(kind: .blank, start: at(0), end: at(24 * 60))] }

        func next(_ item: CustomItem) -> NextUp? {
            switch item {
            case .period(_, _, let p, let w): .lesson(period: p, lesson(w, p)!)
            case .event(_, _, let title, let place, let label, let map): .lesson(period: 0, Lesson(subject: title, room: place, label: label ?? title, mapPlace: map ? place : nil))
            case .study(let s, let slot): .study(s, context.placeFor(date, slot))
            case .rest: nil
            }
        }
        func nextName(_ item: CustomItem) -> String {
            switch item {
            case .period(_, _, let p, _): "\(p)교시"
            case .event(_, _, let title, _, let label, _): label ?? title
            case .study(let s, _): s.name.replacingOccurrences(of: "면학 ", with: "")
            case .rest(_, _, let name, _): name
            }
        }

        var result: [Block] = []
        if first.start > 0 { result.append(Block(kind: .blank, start: at(0), end: at(first.start))) }
        for (i, item) in items.enumerated() {
            let following = i + 1 < items.count ? items[i + 1] : nil
            // 다음 칸이 '기다리는 구간'이면 그다음 실제 칸을 가리킵니다(점심 → 5교시).
            let target = items.dropFirst(i + 1).first { !$0.isRest }
            switch item {
            case .period(let s, let e, let p, let w):
                result.append(Block(kind: .lesson(period: p, lesson(w, p)!), start: at(s), end: at(e)))
            case .event(let s, let e, let title, let place, let label, let map):
                result.append(Block(kind: .lesson(period: 0, Lesson(subject: title, room: place, label: label ?? title, mapPlace: map ? place : nil)), start: at(s), end: at(e)))
            case .study(let session, let slot):
                result.append(Block(kind: .study(session, context.placeFor(date, slot)), start: at(session.start), end: at(session.end)))
            case .rest(let s, let e, let name, let accent):
                let g = Gap(label: name, fallbackTitle: name, caption: target.map { nextName($0) + "까지" } ?? "종료까지", next: target.flatMap(next), accent: accent)
                result.append(Block(kind: .gap(g), start: at(s), end: at(e)))
            }
            if let following, following.start > item.end {
                let nextUp = following.isRest ? target : following
                let g = Gap(label: day.gapName, fallbackTitle: day.gapName, caption: nextName(following) + "까지", next: nextUp.flatMap(next), accent: .breakTime)
                result.append(Block(kind: .gap(g), start: at(item.end), end: at(following.start)))
            }
        }
        if lastItem.end < 24 * 60 { result.append(Block(kind: .blank, start: at(lastItem.end), end: at(24 * 60))) }
        return result
    }

    /// 지금 시각의 블록 — 없으면 그 날 마지막 블록.
    static func block(at time: Date, in blocks: [Block]) -> Block? {
        blocks.first { $0.start <= time && time < $0.end } ?? blocks.last
    }

    /// '다음 일정' — 쉬는 시간·식사 같은 대기 구간은 일정으로 치지 않고 다음 수업·면학만 셉니다. 지금이 대기 구간이면 그
    /// 구간이 이미 바로 다음 것을 보여 주므로 그 다음(둘째)을. 같은 과목·같은 교실이 쉬는 시간만 두고 이어지면 한 수업으로 봅니다.
    static func nextEvent(blocks: [Block], current: Block?, time: Date) -> Block? {
        let upcoming = blocks.filter { $0.start > time && !$0.isBlank && !$0.isGap }
        let skipFirst = current?.isGap == true && upcoming.first?.start == current?.end
        var index = skipFirst ? 1 : 0
        var reference: Block? = skipFirst ? upcoming.first : current
        while true {
            guard index < upcoming.count else { return nil }
            let candidate = upcoming[index]
            if !sameLesson(reference, candidate) { return candidate }
            reference = candidate
            index += 1
        }
    }

    static func sameLesson(_ a: Block?, _ b: Block) -> Bool {
        guard case .lesson(_, let x)? = a?.kind, case .lesson(_, let y) = b.kind else { return false }
        return !x.isFree && x.label == nil && y.label == nil && x.subject == y.subject && x.room == y.room
    }
}
