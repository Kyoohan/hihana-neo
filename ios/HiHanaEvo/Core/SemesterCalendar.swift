import Foundation

/// 2026학년도 2학기 학사 달력 — 학교 배부 '2026학년도 2학기 학사일정(2026.08.26.기준)'을 그대로 옮긴 하드코딩입니다(2026-12-05).
/// 포털 학사일정은 받기가 실패하거나 귀가일이 빠지는 일이 있어(아이폰·아이패드에서 12/4~12/6 귀가가 안 잡힌 제보), 정기고사와
/// 귀가·귀교는 이 표를 먼저 씁니다. 귀가·귀교는 포털 것과 합쳐(합집합) 기존 짝 짓기 규칙으로 계산합니다.
/// 위젯도 일과(시험 날 블록·귀가)를 계산하므로 Core 에 둡니다. 다음 학기 표가 나오면 여기만 바꾸면 됩니다.
enum SemesterCalendar {
    /// 정기고사 한 번 — 학년별.
    struct ExamTerm: Equatable {
        let name: String
        let start: LocalDate
        let end: LocalDate
        let grades: Set<Int>

        func contains(_ d: LocalDate) -> Bool { d >= start && d <= end }

        /// 교과교실 사용 금지가 시작하는 날 — 시험 주 전 목요일 0타임부터(연수 자료, 중간고사 10/8(목)~10/16).
        /// 기말고사도 같은 규칙으로 12/10(목)~12/18 이라고 가정합니다.
        var classroomBanStart: LocalDate { start.monday.adding(days: -4) }
    }

    /// 귀가·귀교 한 줄 — HomeStaySchedule.Mark 와 같은 뜻(Data 쪽 타입은 위젯에 없어 따로 둡니다).
    struct HomeMark: Equatable { let date: LocalDate; let leave: Bool; let grades: Set<Int> }

    private static func d(_ y: Int, _ m: Int, _ day: Int) -> LocalDate { LocalDate(year: y, month: m, day: day) }
    private static let all: Set<Int> = [1, 2, 3]
    private static let lower: Set<Int> = [1, 2]

    /// 이 표가 책임지는 기간 — 2학기(8월)부터 겨울방학 끝(2월 말)까지. 이 안의 정기고사는 포털이 아니라 표로만 판단합니다.
    static let coverageStart = LocalDate(year: 2026, month: 8, day: 1)
    static let coverageEnd = LocalDate(year: 2027, month: 2, day: 28)

    static func covers(_ date: LocalDate) -> Bool { date >= coverageStart && date <= coverageEnd }

    static let exams: [ExamTerm] = [
        ExamTerm(name: "중간고사", start: d(2026, 10, 12), end: d(2026, 10, 16), grades: all),
        ExamTerm(name: "기말고사", start: d(2026, 12, 14), end: d(2026, 12, 18), grades: lower),
    ]

    /// 겨울방학식(학사일정 원문, 1·2학년) — 아래 귀가 표의 1/11.
    static let winterBreakCeremony = LocalDate(year: 2027, month: 1, day: 11)
    /// 2027학년도 개학 — 포털 학사일정 "개학일"(공식 학사일정, 2026-12-19 확인).
    static let nextTermStart = LocalDate(year: 2027, month: 3, day: 2)

    /// 시험이 끝난 뒤의 D-day — 겨울방학식 전날까지는 방학식, 방학식 날부터 개학 날까지는 개학(사용자 요청: '겨울방학식이 되면
    /// 개학일로'). 1·2학년만 — 3학년은 12/11 완전귀가라 방학식이 없습니다. 내 학년 시험이 남았거나 개학이 지났으면 nil.
    /// (위젯에도 들어가는 파일이라 화면용 `ExamDday` 는 Academic.swift 의 `breakDday` 가 만듭니다.)
    static func breakTarget(today: LocalDate, grade: Int) -> (name: String, date: LocalDate, label: String)? {
        guard lower.contains(grade), nextExamTerm(from: today, grade: grade) == nil else { return nil }
        if today < winterBreakCeremony { return ("겨울방학식", winterBreakCeremony, "방학식까지") }
        if today <= nextTermStart { return ("개학", nextTermStart, "개학까지") }
        return nil
    }

    static let homeMarks: [HomeMark] = [
        HomeMark(date: d(2026, 8, 17), leave: false, grades: all),
        HomeMark(date: d(2026, 9, 4), leave: true, grades: all), HomeMark(date: d(2026, 9, 6), leave: false, grades: all),
        HomeMark(date: d(2026, 9, 23), leave: true, grades: all), HomeMark(date: d(2026, 9, 27), leave: false, grades: all),
        HomeMark(date: d(2026, 10, 16), leave: true, grades: all), HomeMark(date: d(2026, 10, 18), leave: false, grades: all),
        HomeMark(date: d(2026, 10, 30), leave: true, grades: all), HomeMark(date: d(2026, 11, 1), leave: false, grades: all),
        HomeMark(date: d(2026, 11, 18), leave: true, grades: lower), HomeMark(date: d(2026, 11, 19), leave: false, grades: lower),
        HomeMark(date: d(2026, 11, 20), leave: true, grades: all), HomeMark(date: d(2026, 11, 22), leave: false, grades: all),
        HomeMark(date: d(2026, 12, 4), leave: true, grades: lower), HomeMark(date: d(2026, 12, 6), leave: false, grades: lower),
        // 3학년 완전귀가 — 짝 귀교 없음(그날만 귀가로).
        HomeMark(date: d(2026, 12, 11), leave: true, grades: [3]),
        HomeMark(date: d(2026, 12, 18), leave: true, grades: lower), HomeMark(date: d(2026, 12, 27), leave: false, grades: lower),
        HomeMark(date: d(2026, 12, 31), leave: true, grades: lower), HomeMark(date: d(2027, 1, 3), leave: false, grades: lower),
        HomeMark(date: d(2027, 1, 8), leave: true, grades: lower),
        // 겨울방학식 — 짝 귀교 없음.
        HomeMark(date: d(2027, 1, 11), leave: true, grades: lower),
    ]

    /// [date] 가 든 내 학년의 정기고사.
    static func examTerm(on date: LocalDate, grade: Int) -> ExamTerm? {
        exams.first { $0.grades.contains(grade) && $0.contains(date) }
    }

    /// 오늘 이후(진행 중 포함) 가장 가까운 내 학년의 정기고사.
    static func nextExamTerm(from today: LocalDate, grade: Int) -> ExamTerm? {
        exams.filter { $0.grades.contains(grade) && $0.end >= today }.min { $0.start < $1.start }
    }

    /// 시험 기간 안내(신청 화면)를 띄울 정기고사 — 교과교실 금지 시작(시험 주 전 목요일)부터 시험 끝날까지.
    static func noticeTerm(on date: LocalDate, grade: Int) -> ExamTerm? {
        exams.first { $0.grades.contains(grade) && date >= $0.classroomBanStart && date <= $0.end }
    }

    /// 개별 공지의 고사장을 저절로 받는 기간 — 시험 시작 21일 전부터 끝날까지(그 밖엔 부르지 않음).
    static func inSeatFetchWindow(_ date: LocalDate, grade: Int) -> Bool {
        exams.contains { $0.grades.contains(grade) && date >= $0.start.adding(days: -21) && date <= $0.end }
    }
}

// MARK: - 시험 날 일과

/// 개별 공지에서 받은 내 시험 한 교시 — 날짜·교시·고사실·과목. 이것만 캐시합니다(본인확인번호는 PortalPin 이 키체인에 따로).
struct ExamSeat: Codable, Equatable, Hashable {
    let date: LocalDate
    let period: Int
    /// "A302" — 끝의 '고사실'은 뗀 것. 비어 있으면 nil.
    let room: String?
    let subject: String
}

/// 시험 날 시각 — 출처: '2026학년도 2학기 기말고사 시간표'(2026-12-14 사용자 제공). 1·2학년 모두 3교시까지.
/// 예전 값(08:20부터 10분 전 입실, 4교시 13:00)은 중간고사 연수 자료로 짐작한 것이었음.
enum ExamDayTimes {
    /// 교시 → (본령, 종료령) 자정 기준 분.
    static let periods: [Int: (start: Int, end: Int)] = [
        1: (8 * 60 + 30, 9 * 60 + 20),
        2: (9 * 60 + 55, 10 * 60 + 45),
        3: (11 * 60 + 20, 12 * 60 + 10),
    ]
    /// 마지막 교시 뒤 점심 — 끝 13:00 은 예전 시험 날 점심 끝을 그대로 쓴 가정.
    static let lunch = (start: 12 * 60 + 10, end: 13 * 60)
    /// 예비령 — 각 교시 20분 전 입실(08:10·09:35·11:00).
    static let checkInBefore = 20
    /// 마지막 교시.
    static var lastPeriod: Int { periods.keys.max() ?? 3 }
    static let study1A = StudySession(name: "면학 1타임A", start: 14 * 60 + 10, end: 15 * 60 + 30)
    static let study1B = StudySession(name: "면학 1타임B", start: 16 * 60, end: 17 * 60 + 30)
    static let dinner = (start: 17 * 60 + 30, end: 18 * 60 + 50)
    static let study1C = StudySession(name: "면학 1타임C", start: 19 * 60, end: 21 * 60)
    static let study2 = StudySession(name: "면학 2타임", start: 21 * 60 + 30, end: 23 * 60 + 10)

    /// "8:10" — 앞자리 0 없이.
    static func clock(_ minutes: Int) -> String { String(format: "%d:%02d", minutes / 60, minutes % 60) }
}

/// 시험 날 하루 — 그날 내 시험(교시 → 시험)과, 개별 공지를 받아 과목·고사장을 아는지.
struct ExamDayInfo: Equatable {
    let date: LocalDate
    let seats: [Int: ExamSeat]
    /// false 면 아직 개별 공지를 못 받아(또는 이번 시험 글이 아직 없어) 교시만 압니다.
    let known: Bool

    /// 그날 내 마지막 시험이 끝나는 시각(자정 기준 분) — 모르면 마지막 교시 끝, 알고 시험이 없으면 nil.
    var lastExamEnd: Int? {
        if !known { return ExamDayTimes.periods[ExamDayTimes.lastPeriod]?.end }
        return seats.keys.compactMap { ExamDayTimes.periods[$0]?.end }.max()
    }
}

/// 시험 날 판정에 쓰는 것 — 하드코딩 시험 기간(내 학년)과 개별 공지에서 받은 내 시험. 앱과 위젯이 같은 값으로 계산합니다.
struct ExamPlan: Equatable {
    var grade: Int
    /// 개별 공지에서 받은 내 시험 — nil 이면 한 번도 못 받음.
    var seats: [ExamSeat]?

    /// v2: 예전 "exam_seats" 에는 다른 학생의 고사장이 들었을 수 있어(2026-12-12) 이름을 바꿈 — 앱이 예전 것을 지웁니다.
    static let cacheName = "exam_seats_v2"
    static let legacyCacheName = "exam_seats"
    /// 하루 한 번 저절로 받은 날 — 캐시와 함께 이름을 바꿔, 고친 판을 설치한 날 바로 다시 받게.
    static let autoDayKey = "exam_seats_v2.auto_day"

    /// 받아 둔 내 시험(캐시)으로 — 위젯·앱이 함께.
    static func load(grade: Int) -> ExamPlan { ExamPlan(grade: grade, seats: JSONCache.read([ExamSeat].self, cacheName)?.value) }

    /// 시험 날 = 내 학년 시험 기간에 든 평일(휴일 제외), 또는 받은 내 시험이 있는 날.
    func day(_ date: LocalDate, isRestDay: Bool) -> ExamDayInfo? {
        let mine = (seats ?? []).filter { $0.date == date && ExamDayTimes.periods[$0.period] != nil }
        let inTerm = !isRestDay && SemesterCalendar.examTerm(on: date, grade: grade) != nil
        guard !mine.isEmpty || inTerm else { return nil }
        return ExamDayInfo(date: date, seats: Dictionary(mine.map { ($0.period, $0) }, uniquingKeysWith: { a, _ in a }), known: knows(date))
    }

    /// 그날 과목·고사장을 아는지 — 받은 목록에 그날, 또는 그날이 든 시험 기간의 시험이 하나라도 있으면.
    /// (지난 중간고사 목록만 받아 둔 채 기말고사가 오면 모르는 것으로 — 모든 교시를 '자습'으로 그리지 않게.)
    func knows(_ date: LocalDate) -> Bool {
        guard let seats, !seats.isEmpty else { return false }
        if seats.contains(where: { $0.date == date }) { return true }
        guard let term = SemesterCalendar.examTerm(on: date, grade: grade) else { return false }
        return seats.contains { term.contains($0.date) }
    }
}
