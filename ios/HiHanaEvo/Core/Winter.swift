import Foundation
import Observation

/// 방학 일정 한 건 — "이정환 통합과학 정규 · 매주 월 · 08:20–10:10 · 1/18~1/29" 처럼 요일마다 되풀이되는 수업·학원(2026-12-19).
/// iOS 캘린더의 '반복(매주, 요일 여러 개, 종료일)'과 같은 모양으로, 방학 기간 안에서만 타임라인·지금·위젯에 들어갑니다.
/// 안드로이드 WinterSchedule.kt 의 VacationClass 와 같음.
struct VacationClass: Codable, Equatable, Identifiable {
    var id: String
    var title: String
    var place: String?
    /// 자정 기준 분.
    var start: Int
    var end: Int
    /// 1 = 월 … 7 = 일.
    var weekdays: Set<Int>
    var from: LocalDate
    var to: LocalDate
    /// 장소를 네이버 지도로 찾아가는지 — 학교 안 교실이면 끕니다. 이 값이 없던 예전 일정(nil)은 꺼짐.
    var map: Bool? = nil

    static let dayNames = ["월", "화", "수", "목", "금", "토", "일"]

    func occurs(on date: LocalDate) -> Bool { date >= from && date <= to && weekdays.contains(date.weekday) }

    /// "매주 월·수" · "매일" · "평일 매일" · "주말" — 목록 한 줄.
    var repeatText: String {
        switch weekdays {
        case Set(1...7): "매일"
        case Set(1...5): "평일 매일"
        case [6, 7]: "주말"
        default: "매주 " + weekdays.sorted().map { Self.dayNames[$0 - 1] }.joined(separator: "·")
        }
    }
}

/// 겨울방학 잔류 — 겨울방과후학교 1기(1/18~1/29)·2기(2/1~2/16) 중 어디에 남는지. 1기만·2기만도 신청할 수 있습니다(포털 공지 4236).
enum WinterStay: String, CaseIterable, Codable {
    case none, first, second, both

    var label: String {
        switch self {
        case .none: "잔류 안 함"
        case .first: "1기만"
        case .second: "2기만"
        case .both: "1·2기 모두"
        }
    }
}

/// 기말고사 뒤부터 개학까지의 날짜별 일과 — 안드로이드 WinterPlan 과 같은 표(2026-12-19).
///
/// - 단축 수업(12/28~1/11, 1·2학년): 학교 배부 「2026년 12월 말~2027년 1월 초 일정 운영(2026.12.01. 기준)」 표 그대로. 교시는 30분
///   (1교시 08:20~08:50 … 7교시 13:10~13:40), 수업 칸은 그 요일 시간표의 같은 교시 과목(1/5 는 '금요일 시간표 적용'이라 금요일 과목).
///   오후는 봉사활동·학술제·특강 같은 행사, 10·11교시 자습은 평소 0타임 자리, 면학1 은 평소 1타임 자리. 표에 없는 면학 2타임(21:30)과
///   아침시간은 평소 일과대로 넣었습니다(추측). 귀가(12/31·1/8)·방학식(1/11) 뒤는 비웁니다.
/// - 방학(1/12~3/1): 잔류하는 기간은 「2026학년도 겨울방과후학교 운영 계획」의 평일·주말 일과표 — 방과후 1~7교시 칸마다 '자습'을
///   두고 직접 넣은 방과후 수업·방학 일정이 겹치는 칸을 대신합니다. 잔류하지 않는 날은 직접 넣은 방학 일정만(없으면 하루가 빔).
enum WinterPlan {
    typealias Item = Schedule.CustomItem

    static let shortTermStart = LocalDate(year: 2026, month: 12, day: 28)
    static let vacationStart = SemesterCalendar.winterBreakCeremony.adding(days: 1)
    static let vacationEnd = SemesterCalendar.nextTermStart.adding(days: -1)
    static let stayFirst = LocalDate(year: 2027, month: 1, day: 18)...LocalDate(year: 2027, month: 1, day: 29)
    static let staySecond = LocalDate(year: 2027, month: 2, day: 1)...LocalDate(year: 2027, month: 2, day: 16)
    /// 학교 잔류 신청(하이하나 설문) 마감 — 2026-12-18 공지: 12/18~12/27, 정정 없음.
    static let stayApplyEnd = LocalDate(year: 2026, month: 12, day: 27)
    /// 입소일(일요일 밤 21:00 입소식).
    static let firstEntry = LocalDate(year: 2027, month: 1, day: 17)
    static let secondEntry = LocalDate(year: 2027, month: 1, day: 31)

    /// 잔류를 묻는 기간 — 2기가 끝날 때까지.
    static func asksStay(_ today: LocalDate) -> Bool { today <= staySecond.upperBound }

    private static func hm(_ h: Int, _ m: Int) -> Int { h * 60 + m }
    private static func d(_ m: Int, _ day: Int) -> LocalDate { LocalDate(year: m == 12 ? 2026 : 2027, month: m, day: day) }

    // MARK: 단축 수업 (12/28 ~ 1/11)

    private static let shortPeriods: [Int: (Int, Int)] = [
        1: (hm(8, 20), hm(8, 50)), 2: (hm(9, 0), hm(9, 30)), 3: (hm(9, 40), hm(10, 10)),
        4: (hm(10, 20), hm(10, 50)), 5: (hm(11, 0), hm(11, 30)), 6: (hm(11, 40), hm(12, 10)),
        7: (hm(13, 10), hm(13, 40)), 8: (hm(14, 0), hm(14, 50)), 9: (hm(15, 0), hm(15, 50)),
        10: (hm(16, 0), hm(16, 50)), 11: (hm(17, 0), hm(17, 50)),
    ]

    private static func span(_ p: ClosedRange<Int>) -> (Int, Int) { (shortPeriods[p.lowerBound]!.0, shortPeriods[p.upperBound]!.1) }
    private static func periodsLabel(_ p: ClosedRange<Int>) -> String { p.lowerBound == p.upperBound ? "\(p.lowerBound)교시" : "\(p.lowerBound)–\(p.upperBound)교시" }

    /// 행사 — 상태 줄은 "8–9교시", 제목은 행사 이름.
    private static func event(_ p: ClosedRange<Int>, _ title: String) -> Item {
        let (s, e) = span(p); return .event(start: s, end: e, title: title, label: periodsLabel(p))
    }
    /// 수업 칸 — [weekday] 요일 시간표의 같은 교시 과목.
    private static func lessons(_ p: ClosedRange<Int>, _ weekday: Int) -> [Item] {
        p.map { n in .period(start: shortPeriods[n]!.0, end: shortPeriods[n]!.1, period: n, weekday: weekday) }
    }
    /// 10·11교시 자습 — 평소 0타임 자리(신청한 면학 장소)로.
    private static func selfStudy(_ p: ClosedRange<Int>) -> Item {
        let (s, e) = span(p); return .study(StudySession(name: "면학 0타임", start: s, end: e), .weekday0)
    }

    private static let morning: [Item] = [
        .rest(start: hm(6, 50), end: hm(8, 0), name: "아침시간", accent: .breakfast),
        .rest(start: hm(8, 0), end: hm(8, 20), name: "등교 및 조회", accent: .lesson),
    ]
    private static let shortLunch: Item = .rest(start: hm(12, 10), end: hm(13, 10), name: "점심시간", accent: .lunch)
    private static let night = Schedule.Sessions.weekday1

    /// 저녁 뒤 — 면학1(19:00~21:00)과 평소의 간식·2타임. [instead] 가 있으면 1타임 자리에 그 행사.
    private static func evening(_ instead: Item? = nil) -> [Item] {
        [.rest(start: hm(17, 50), end: hm(19, 0), name: "저녁시간", accent: .dinner),
         instead ?? .study(Schedule.Sessions.weekday1, .weekday1),
         .rest(start: hm(21, 0), end: hm(21, 30), name: "간식시간", accent: .snack),
         .study(Schedule.Sessions.weekday2, .weekday2)]
    }

    /// 1학년과 2학년의 날짜별 일과 — 일정 운영표 그대로. 3학년은 표에 없어 넣지 않습니다.
    private static func shortTerm(_ date: LocalDate, grade: Int) -> [Item]? {
        guard (1...2).contains(grade) else { return nil }
        let one = grade == 1
        let (mon, tue, wed, thu, fri) = (1, 2, 3, 4, 5)
        switch date {
        case d(12, 28):
            return morning + [.event(start: hm(8, 20), end: hm(12, 10), title: "전일제 봉사활동", label: "1–6교시"), shortLunch,
                              event(7...9, "전일제 봉사활동"), one ? selfStudy(10...11) : event(10...11, "지역연계 발표회")] + evening()
        case d(12, 29):
            return morning + lessons(1...6, tue) + [shortLunch] + lessons(7...7, tue)
                + [event(8...9, "학급특색활동 (자율자치연계)"), .event(start: hm(16, 0), end: hm(17, 50), title: "주한외국공관 특강", label: "자습")] + evening()
        case d(12, 30):
            return morning + [.event(start: hm(8, 20), end: hm(12, 10), title: "학술제", label: "1–6교시"), shortLunch, event(7...9, "학술제"), selfStudy(10...11)] + evening()
        case d(12, 31):
            return morning + lessons(1...6, thu) + [shortLunch] + lessons(7...7, thu)
                + [.event(start: hm(14, 0), end: hm(15, 50), title: "기말고사 성적확인 및 이의신청", label: "8–9교시"), .event(start: hm(15, 50), end: hm(16, 0), title: "담임시간")]
        case d(1, 4):
            return morning + lessons(1...6, mon) + [shortLunch] + lessons(7...7, mon)
                + (one ? [event(8...9, "학년특색활동 (진로연계)"), event(10...10, "학교폭력 예방교육"), selfStudy(11...11)]
                       : [event(8...9, "학년특색활동 (지역연계)"), selfStudy(10...10), event(11...11, "학교폭력 예방교육")])
                + evening(.event(start: night.start, end: night.end, title: "경제·법 경시대회", label: "자습"))
        case d(1, 5):
            // 1/5(화)는 수업요일 균형을 위해 금요일 시간표(포털 공지 4177).
            return morning + lessons(1...6, fri) + [shortLunch] + lessons(7...7, fri) + [event(8...9, "진로특강 (학생특강)"), selfStudy(10...11)] + evening()
        case d(1, 6):
            return morning + lessons(1...6, wed) + [shortLunch, event(7...7, "학급특색활동"),
                                                    .event(start: hm(14, 0), end: hm(17, 50), title: "진로특강 (명사특강) 및 기타 활동", label: "8–11교시")]
                + evening(.event(start: night.start, end: night.end, title: "정기연주회", label: "자습"))
        case d(1, 7):
            return morning + lessons(1...6, thu) + [shortLunch] + lessons(7...7, thu) + [event(8...9, "학생자치대토론회"), selfStudy(10...11)]
                + evening(.event(start: night.start, end: night.end, title: "면학실 및 홈베이스 정리", label: "면학1"))
        case d(1, 8):
            return morning + lessons(1...6, fri) + [shortLunch] + lessons(7...7, fri) + [event(8...9, "진학설명회 (학생 및 학부모 대상)")]
        case d(1, 11):
            return morning + [.event(start: hm(8, 20), end: hm(8, 50), title: "담임시간"), .event(start: hm(9, 0), end: hm(10, 10), title: "방학식 (아트센터)", label: "2–3교시")]
        default:
            return nil
        }
    }

    // MARK: 방학 (1/12 ~ 3/1)
    //
    // 잔류 일과는 「2026학년도 겨울방과후학교 운영 계획」(2026-12-18 공지) 그대로:
    // 1기 1/17(일) 입소 · 1/18~1/29, 2기 1/31(일) 입소 · 2/1~2/16, 2/5(금) 설 연휴 귀가 · 2/9(화) 귀교, 간식 없음.

    /// 조식·중식만 하고 떠나는 날 — 1기 퇴소 1/29, 설 연휴 귀가 2/5, 2기 퇴소 2/16.
    private static let leaveDays: [LocalDate: String] = [d(1, 29): "퇴소", d(2, 5): "설 연휴 귀가", d(2, 16): "퇴소"]
    /// 설 연휴 의무 귀가(2/6~2/8)와 귀교일 2/9.
    private static let lunarHome = d(2, 6)...d(2, 9)
    private static let lunarReturn = d(2, 9)

    /// 방과후 시간표(방학 중, 오전 50분·오후 70분) — 잔류 평일의 낮 칸.
    static let afterSchool: [Int: (start: Int, end: Int)] = [
        1: (hm(8, 20), hm(9, 10)), 2: (hm(9, 20), hm(10, 10)), 3: (hm(10, 20), hm(11, 10)),
        4: (hm(11, 20), hm(12, 10)), 5: (hm(13, 30), hm(14, 40)), 6: (hm(14, 50), hm(16, 0)),
        7: (hm(16, 10), hm(17, 20)),
    ]
    static var afterSchoolPeriods: [Int] { afterSchool.keys.sorted() }

    private static func study(_ s: Int, _ e: Int, _ name: String) -> Item { .rest(start: s, end: e, name: name, accent: .study) }

    /// 저녁 뒤 — 방학 4타임, 휴식, 방학 5타임. 평일·주말 같음.
    private static let stayNight: [Item] = [
        study(hm(19, 0), hm(21, 0), "방학 4타임 자습"),
        .rest(start: hm(21, 0), end: hm(21, 30), name: "휴식 시간", accent: .breakTime),
        study(hm(21, 30), hm(23, 10), "방학 5타임 자습"),
    ]

    /// 잔류 평일 — 방과후 1~7교시 칸은 '자습'이고, 내가 넣은 방과후 수업이 그 칸을 대신합니다. 7교시 방과후는 17:20 에 끝나고
    /// 17:50 까지 면학실(방학 3타임 나머지).
    private static func stayWeekday() -> [Item] {
        let periods = afterSchoolPeriods
        return [.rest(start: hm(7, 0), end: hm(7, 55), name: "아침 식사", accent: .breakfast),
                .event(start: hm(8, 0), end: hm(8, 5), title: "출석체크 및 조회", place: "지정석")]
            + periods.filter { $0 <= 4 }.map { study(afterSchool[$0]!.start, afterSchool[$0]!.end, "\($0)교시 자습") }
            + [.rest(start: hm(12, 10), end: hm(13, 20), name: "점심 식사", accent: .lunch),
               .event(start: hm(13, 20), end: hm(13, 25), title: "출석체크 및 공지사항", place: "지정석")]
            + periods.filter { $0 >= 5 }.map { study(afterSchool[$0]!.start, afterSchool[$0]!.end, "\($0)교시 자습") }
            + [study(hm(17, 20), hm(17, 50), "방학 3타임 자습"),
               .rest(start: hm(17, 50), end: hm(18, 50), name: "저녁 식사", accent: .dinner)]
            + stayNight
    }

    /// 잔류 주말 — 오전은 자유 시간(방학 1타임).
    private static func stayWeekend() -> [Item] {
        [.rest(start: hm(7, 30), end: hm(8, 20), name: "아침 식사", accent: .breakfast),
         .rest(start: hm(8, 20), end: hm(12, 10), name: "자유 시간 (방학 1타임)", accent: .idle),
         .rest(start: hm(12, 10), end: hm(13, 30), name: "점심 식사", accent: .lunch),
         study(hm(13, 30), hm(16, 0), "방학 2타임 자습"),
         .rest(start: hm(16, 0), end: hm(16, 10), name: "휴식 시간", accent: .breakTime),
         study(hm(16, 10), hm(17, 50), "방학 3타임 자습"),
         .rest(start: hm(17, 50), end: hm(18, 50), name: "저녁 식사", accent: .dinner)] + stayNight
    }

    private static let entryCeremony: Item = .event(start: hm(21, 0), end: hm(21, 30), title: "입소식", place: "시청각실")

    /// 귀교(일 19~21시, 석식 없음) 뒤 5타임.
    private static let comeBack: [Item] = [
        .event(start: hm(19, 0), end: hm(21, 0), title: "귀교", label: "귀교"),
        study(hm(21, 30), hm(23, 10), "방학 5타임 자습"),
    ]

    private static func over(_ base: [Item], _ mine: [Item]) -> [Item] {
        base.filter { item in !mine.contains { $0.start < item.end && item.start < $0.end } } + mine
    }

    private static func classItem(_ c: VacationClass) -> Item { .event(start: c.start, end: c.end, title: c.title, place: c.place, label: "방학 일정", map: c.map ?? false) }

    /// 잔류하는 날 학교 일과 — nil 이면 학교에 없는 날(퇴소 뒤·설 연휴). [weekendHome] 이면 금 저녁에 귀가, 일 저녁 귀교.
    private static func stayBase(_ stay: WinterStay?, _ date: LocalDate, weekendHome: Bool, isRestDay: (LocalDate) -> Bool) -> [Item]? {
        let term: Int
        if date == firstEntry || stayFirst.contains(date) { term = 1 }
        else if date == secondEntry || staySecond.contains(date) { term = 2 }
        else { return nil }
        let mine: Bool
        switch stay {
        case .first: mine = term == 1
        case .second: mine = term == 2
        case .both: mine = true
        case .some(.none), nil: mine = false
        }
        guard mine else { return nil }
        if date == lunarReturn { return comeBack }
        if lunarHome.contains(date) { return nil }
        if date == firstEntry || date == secondEntry { return [entryCeremony] }
        if let what = leaveDays[date] {
            // 조식·중식만(운영 계획 달력) — 저녁 전까지 수업하고 떠남(오후 방과후가 있는지는 안내에 없어 평일 일과대로, 추측).
            return stayWeekday().filter { $0.end <= hm(17, 50) } + [.event(start: hm(17, 50), end: hm(18, 0), title: what)]
        }
        if weekendHome {
            switch date.weekday {
            case 5: return stayWeekday().filter { $0.end <= hm(18, 50) } + [.event(start: hm(18, 50), end: hm(20, 0), title: "주말 귀가", label: "귀가")]
            case 6: return nil
            case 7: return comeBack
            default: break
            }
        }
        return date.weekday >= 6 || isRestDay(date) ? stayWeekend() : stayWeekday()
    }

    /// 날짜별 일과 — [from]~[to] 안에서 단축 수업 날과 방학 날만. 학년은 그날의 학년도로 [cohort] 에서 계산합니다.
    static func days(cohort: StudentCohort, stay: WinterStay?, classes: [VacationClass], from: LocalDate, to: LocalDate,
                     weekendHome: Bool = false, isRestDay: (LocalDate) -> Bool) -> [LocalDate: Schedule.CustomDay] {
        var out: [LocalDate: Schedule.CustomDay] = [:]
        var date = max(from, shortTermStart)
        let last = min(to, vacationEnd)
        while date <= last {
            let mine = classes.filter { $0.occurs(on: date) }.map(classItem)
            if date < vacationStart {
                if let base = shortTerm(date, grade: Cohort.gradeOn(cohort.number, date)) { out[date] = Schedule.CustomDay(items: over(base, mine)) }
            } else if let base = stayBase(stay, date, weekendHome: weekendHome, isRestDay: isRestDay) {
                out[date] = Schedule.CustomDay(items: over(base, mine))
            } else {
                out[date] = Schedule.CustomDay(items: mine, gapName: "자유 시간")
            }
            date = date.adding(days: 1)
        }
        return out
    }
}

/// 잔류 여부·방학 일정 보관 — 앱과 위젯이 함께 보는 공유 저장소에(이 기기에만). [revision] 이 바뀌면 홈·타임라인이 다시 계산합니다.
@Observable
final class WinterStore {
    static let shared = WinterStore()
    private let d = SharedContainer.defaults
    private static let stayKey = "winter.stay", weekendKey = "winter.weekendHome", classesKey = "winter.classes"

    private(set) var revision = 0

    var stay: WinterStay? {
        _ = revision
        return d.string(forKey: Self.stayKey).flatMap(WinterStay.init(rawValue:))
    }

    func setStay(_ s: WinterStay) { d.set(s.rawValue, forKey: Self.stayKey); changed() }

    /// 잔류 중 주말마다 귀가하는지 — 학교 사전 설문의 '주말 미잔류'(금 18~20시 귀가, 일 19~21시 귀교).
    var weekendHome: Bool {
        _ = revision
        return d.bool(forKey: Self.weekendKey)
    }

    func setWeekendHome(_ on: Bool) { d.set(on, forKey: Self.weekendKey); changed() }

    var classes: [VacationClass] {
        _ = revision
        guard let data = d.data(forKey: Self.classesKey), let list = try? JSONDecoder().decode([VacationClass].self, from: data) else { return [] }
        return list.sorted { ($0.weekdays.min() ?? 8, $0.start, $0.title) < ($1.weekdays.min() ?? 8, $1.start, $1.title) }
    }

    func save(_ c: VacationClass) {
        var list = classes.filter { $0.id != c.id }
        list.append(c)
        write(list)
    }

    func delete(_ id: String) { write(classes.filter { $0.id != id }) }

    private func write(_ list: [VacationClass]) {
        if let data = try? JSONEncoder().encode(list) { d.set(data, forKey: Self.classesKey) }
        changed()
    }

    private func changed() { revision += 1 }

    /// 지금 값으로 계산한 날짜별 일과 — [from]~[to] 만(타임라인·위젯이 보는 며칠).
    func days(cohort: StudentCohort, from: LocalDate, to: LocalDate, isRestDay: (LocalDate) -> Bool) -> [LocalDate: Schedule.CustomDay] {
        WinterPlan.days(cohort: cohort, stay: stay, classes: classes, from: from, to: to, weekendHome: weekendHome, isRestDay: isRestDay)
    }
}
