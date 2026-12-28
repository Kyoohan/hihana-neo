import XCTest
@testable import HiHanaEvo

/// 기말고사 뒤 단축 수업(학교 일정 운영표)과 방학(잔류 일과 · 직접 넣은 방학 일정), 그리고 기수 — 안드로이드 WinterPlanTest·CohortTest 와 같은 경우.
/// 과목 이름은 지어낸 값(요일 + 교시)입니다.
final class WinterTests: XCTestCase {
    private func d(_ m: Int, _ day: Int) -> LocalDate { LocalDate(year: m == 12 ? 2026 : 2027, month: m, day: day) }

    /// 요일마다 1~7교시, 과목 이름은 "화3" 처럼 요일과 교시.
    private let week: TimetableWeek = {
        let names = ["월", "화", "수", "목", "금"]
        var lessons: [Int: [Int: Lesson]] = [:]
        for wd in 1...5 { lessons[wd] = Dictionary(uniqueKeysWithValues: (1...7).map { p in (p, Lesson(subject: "\(names[wd - 1])\(p)", room: "R\(p)")) }) }
        return TimetableWeek(lessons: lessons)
    }()

    private var ctx = Schedule.Context()

    private let tongsa = VacationClass(id: "t1", title: "이정환 통합과학 정규", place: "302호", start: 8 * 60 + 20, end: 10 * 60 + 10,
                                       weekdays: [1], from: LocalDate(year: 2027, month: 1, day: 12), to: LocalDate(year: 2027, month: 2, day: 26))

    /// 2026학년도 기수 — 17기 1학년, 16기 2학년, 15기 3학년.
    private func install(_ cohort: Int, _ stay: WinterStay?, _ classes: [VacationClass] = [], weekendHome: Bool = false) {
        ctx = Schedule.Context(week: week)
        ctx.customDays = WinterPlan.days(cohort: StudentCohort(number: cohort), stay: stay, classes: classes, from: d(12, 20), to: WinterPlan.vacationEnd,
                                         weekendHome: weekendHome, isRestDay: { $0.weekday >= 6 })
    }

    private func at(_ date: LocalDate, _ h: Int, _ m: Int) -> Block {
        Schedule.block(at: date.at(minutes: h * 60 + m), in: Schedule.blocks(for: date, context: ctx))!
    }

    private func subject(_ b: Block) -> String? { if case .lesson(_, let l) = b.kind { l.subject } else { nil } }

    func testShortTermLessonsAreThirtyMinutes() {
        install(16, nil)
        let b = at(d(12, 29), 8, 30)
        XCTAssertEqual(subject(b), "화1")
        XCTAssertEqual(b.start, d(12, 29).at(minutes: 8 * 60 + 20))
        XCTAssertEqual(b.end, d(12, 29).at(minutes: 8 * 60 + 50))
        XCTAssertEqual(b.statusLabel, "1교시 수업 중")
        XCTAssertEqual(subject(at(d(12, 29), 13, 20)), "화7")
        XCTAssertEqual(at(d(12, 29), 12, 30).statusLabel, "점심시간")
        // 오후 행사 — 교시 대신 이름, 다음 일정의 교시 번호도 없음.
        let event = at(d(12, 29), 14, 30)
        XCTAssertEqual(event.headline, "8–9교시 학급특색활동 (자율자치연계)")
        if case .gap(let g) = at(d(12, 29), 13, 50).kind { XCTAssertNil(g.next?.period) } else { XCTFail("7교시 뒤는 쉬는 시간") }
        // 면학1 은 평소 1타임 자리.
        if case .study = at(d(12, 29), 19, 30).kind {} else { XCTFail("19:30 은 면학 1타임") }
    }

    /// 1/5(화)는 금요일 시간표(포털 공지 4177).
    func testJanuaryFifthUsesFriday() {
        install(17, nil)
        XCTAssertEqual(subject(at(d(1, 5), 9, 45)), "금3")
    }

    /// 같은 날도 기수마다 다릅니다 — 12/28 10·11교시: 17기(1학년) 자습, 16기(2학년) 지역연계 발표회. 15기는 표에 없음.
    func testCohortsDiffer() {
        install(17, nil)
        if case .study = at(d(12, 28), 16, 30).kind {} else { XCTFail("17기는 자습") }
        install(16, nil)
        XCTAssertEqual(at(d(12, 28), 16, 30).title, "지역연계 발표회")
        install(15, nil)
        XCTAssertNil(ctx.customDays[d(12, 29)])
    }

    /// 귀가하는 날은 일과 뒤가 빕니다. 방학식 날은 10:10 까지.
    func testLeaveDaysEndEarly() {
        install(16, nil)
        XCTAssertEqual(at(d(12, 31), 15, 55).headline, "담임시간")
        XCTAssertTrue(at(d(12, 31), 16, 30).isBlank)
        XCTAssertEqual(at(d(1, 11), 9, 30).headline, "2–3교시 방학식 (아트센터)")
        XCTAssertTrue(at(d(1, 11), 11, 0).isBlank)
    }

    /// 잔류하지 않으면 방학엔 직접 넣은 일정만 — 없는 날은 하루가 빕니다(2학기 시간표가 나오지 않음).
    func testVacationShowsOnlyMyClasses() {
        install(16, WinterStay.none, [tongsa])
        let monday = d(1, 18)
        XCTAssertEqual(at(monday, 9, 0).headline, "방학 일정 이정환 통합과학 정규")
        XCTAssertEqual(at(monday, 9, 0).room, "302호")
        XCTAssertTrue(at(monday, 7, 0).isBlank)
        XCTAssertTrue(at(monday, 11, 0).isBlank)
        XCTAssertTrue(at(d(1, 19), 9, 0).isBlank)
        XCTAssertTrue(at(d(1, 20), 9, 0).isBlank)
    }

    /// 1기만 잔류 — 평일 일과(내 일정이 겹치는 방과후 칸을 대신), 주말 일과, 1/17 입소식, 1/29 저녁 전 퇴소, 2기 기간은 내 일정만. 간식 없음.
    func testStayFirstTerm() {
        install(16, .first, [tongsa])
        XCTAssertEqual(at(d(1, 17), 21, 10).title, "입소식")
        XCTAssertEqual(at(d(1, 17), 21, 10).room, "시청각실")
        XCTAssertEqual(at(d(1, 18), 9, 0).headline, "방학 일정 이정환 통합과학 정규")
        XCTAssertEqual(at(d(1, 18), 10, 30).statusLabel, "3교시 자습")
        XCTAssertEqual(at(d(1, 19), 8, 30).statusLabel, "1교시 자습")
        XCTAssertEqual(at(d(1, 19), 7, 30).statusLabel, "아침 식사")
        XCTAssertEqual(at(d(1, 19), 13, 0).statusLabel, "점심 식사")
        XCTAssertEqual(at(d(1, 19), 17, 30).statusLabel, "방학 3타임 자습")
        XCTAssertEqual(at(d(1, 19), 19, 30).statusLabel, "방학 4타임 자습")
        XCTAssertEqual(at(d(1, 19), 21, 10).statusLabel, "휴식 시간")
        XCTAssertEqual(at(d(1, 19), 22, 0).statusLabel, "방학 5타임 자습")
        XCTAssertEqual(at(d(1, 23), 10, 0).statusLabel, "자유 시간 (방학 1타임)")
        XCTAssertEqual(at(d(1, 23), 14, 0).statusLabel, "방학 2타임 자습")
        XCTAssertEqual(at(d(1, 29), 16, 30).statusLabel, "7교시 자습")
        XCTAssertTrue(at(d(1, 29), 19, 30).isBlank)
        XCTAssertTrue(at(d(1, 30), 9, 0).isBlank)
        XCTAssertEqual(at(d(2, 1), 9, 0).headline, "방학 일정 이정환 통합과학 정규")
        XCTAssertTrue(at(d(2, 2), 9, 0).isBlank)
    }

    /// 2기 — 1/31 입소, 2/5 설 연휴 귀가(저녁 전), 2/6~2/8 집, 2/9 밤 귀교, 2/16 퇴소.
    func testStaySecondTermAroundLunarNewYear() {
        install(16, .second)
        XCTAssertEqual(ctx.customDays[d(1, 18)]?.items, [])
        XCTAssertEqual(at(d(1, 31), 21, 10).title, "입소식")
        XCTAssertEqual(at(d(2, 1), 8, 30).statusLabel, "1교시 자습")
        XCTAssertTrue(at(d(2, 5), 19, 30).isBlank)
        XCTAssertTrue(at(d(2, 8), 14, 0).isBlank)
        XCTAssertEqual(at(d(2, 9), 19, 30).title, "귀교")
        XCTAssertEqual(at(d(2, 9), 22, 0).statusLabel, "방학 5타임 자습")
        XCTAssertEqual(at(d(2, 10), 8, 30).statusLabel, "1교시 자습")
        XCTAssertEqual(at(d(2, 14), 14, 0).statusLabel, "방학 2타임 자습")
        XCTAssertTrue(at(d(2, 16), 19, 30).isBlank)
        XCTAssertTrue(at(d(2, 17), 9, 0).isBlank)
    }

    /// 주말마다 귀가 — 금 석식 뒤 귀가, 토 비움, 일 19~21시 귀교 뒤 5타임.
    func testWeekendHome() {
        install(16, .both, weekendHome: true)
        XCTAssertEqual(at(d(1, 22), 18, 0).statusLabel, "저녁 식사")
        XCTAssertEqual(at(d(1, 22), 19, 0).title, "주말 귀가")
        XCTAssertTrue(at(d(1, 22), 21, 0).isBlank)
        XCTAssertTrue(at(d(1, 23), 14, 0).isBlank)
        XCTAssertEqual(at(d(1, 24), 19, 30).title, "귀교")
        XCTAssertEqual(at(d(1, 24), 22, 0).statusLabel, "방학 5타임 자습")
    }

    /// 귀가 기간(학사일정의 귀가~귀교)이어도 방학 일정이 있는 날은 그 일정을 보여 줍니다.
    func testHomeStayKeepsVacationClasses() {
        install(16, WinterStay.none, [tongsa])
        ctx.homeStay = [d(1, 18): .away, d(1, 19): .away]
        XCTAssertEqual(at(d(1, 18), 9, 0).headline, "방학 일정 이정환 통합과학 정규")
        XCTAssertTrue(at(d(1, 19), 9, 0).isBlank)
    }

    func testRepeatText() {
        XCTAssertEqual(tongsa.repeatText, "매주 월")
        var c = tongsa; c.weekdays = [5, 1, 3]
        XCTAssertEqual(c.repeatText, "매주 월·수·금")
        c.weekdays = Set(1...5)
        XCTAssertEqual(c.repeatText, "평일 매일")
    }

    func testClassCodableRoundTrip() throws {
        let data = try JSONEncoder().encode(tongsa)
        XCTAssertEqual(try JSONDecoder().decode(VacationClass.self, from: data), tongsa)
    }

    // MARK: 기수

    /// 학년은 3월 1일에 오릅니다 — 16기: 2027-02-28 2학년, 2027-03-01 3학년.
    func testGradeAdvancesOnMarchFirst() {
        XCTAssertEqual(Cohort.gradeOn(16, LocalDate(year: 2026, month: 12, day: 19)), 2)
        XCTAssertEqual(Cohort.gradeOn(16, LocalDate(year: 2027, month: 2, day: 28)), 2)
        XCTAssertEqual(Cohort.gradeOn(16, LocalDate(year: 2027, month: 3, day: 1)), 3)
        XCTAssertEqual(Cohort.of(grade: 2, on: LocalDate(year: 2026, month: 12, day: 19)), 16)
        XCTAssertEqual(Cohort.enrolled(LocalDate(year: 2026, month: 12, day: 19)), [15, 16, 17])
    }

    /// 게시글 일정은 적은 학년도로 견줍니다 — 2026학년도에 적은 '2학년'은 3월 뒤 날짜여도 16기.
    func testBoardEventsCompareInTheirOwnYear() {
        let item = AgendaItem(id: "b", source: .board, title: "2학년 설명회", date: LocalDate(year: 2027, month: 3, day: 5), grades: [2], gradeYear: 2026)
        XCTAssertTrue(item.forCohort(StudentCohort(number: 16)))
        XCTAssertFalse(item.forCohort(StudentCohort(number: 17)))
        var later = item; later.gradeYear = nil
        XCTAssertTrue(later.forCohort(StudentCohort(number: 17)))
    }

    /// 귀가 계산은 줄마다 그날의 학년으로 — 3월 귀가는 16기에겐 3학년 줄.
    func testHomeStayUsesEachDaysGrade() {
        let marks = [HomeStaySchedule.Mark(date: LocalDate(year: 2027, month: 3, day: 5), leave: true, grades: [3]),
                     HomeStaySchedule.Mark(date: LocalDate(year: 2027, month: 3, day: 7), leave: false, grades: [3])]
        let map = HomeStaySchedule.compute(marks: marks, cohort: StudentCohort(number: 16))
        XCTAssertEqual(map[LocalDate(year: 2027, month: 3, day: 6)], .away)
        XCTAssertTrue(HomeStaySchedule.compute(marks: marks, cohort: StudentCohort(number: 17)).isEmpty)
    }

    /// 길찾기를 켠 방학 일정만 지도 장소가 있고, 첫 일정 전에도 오늘 찾아갈 곳으로 나옵니다.
    func testMapPlaceOnlyWhenTurnedOn() {
        var academy = tongsa
        academy.id = "a1"; academy.title = "수학"; academy.place = "대치 시대인재"; academy.start = 13 * 60; academy.end = 15 * 60; academy.map = true
        install(16, WinterStay.none, [tongsa, academy])
        let monday = d(1, 18)
        XCTAssertNil(at(monday, 9, 0).mapPlace)
        XCTAssertEqual(at(monday, 14, 0).mapPlace, "대치 시대인재")
        let blocks = Schedule.blocks(for: monday, context: ctx)
        XCTAssertEqual(Schedule.nextMapBlock(blocks, now: monday.at(minutes: 7 * 60))?.title, "수학")
        XCTAssertNil(Schedule.nextMapBlock(blocks, now: monday.at(minutes: 15 * 60)))
    }

    /// 이 값이 없던 때 저장한 방학 일정도 그대로 읽힙니다.
    func testOldVacationClassDecodes() throws {
        var o = try JSONSerialization.jsonObject(with: JSONEncoder().encode(tongsa)) as! [String: Any]
        o["map"] = nil
        let old = try JSONDecoder().decode(VacationClass.self, from: JSONSerialization.data(withJSONObject: o))
        XCTAssertEqual(old, tongsa)
        XCTAssertNil(old.map)
    }

    func testNaverMapURLsAreEncoded() {
        XCTAssertEqual(NaverMap.appURL(" A&B 학원 ", appID: "com.yhjang.timetable").absoluteString, "nmap://search?query=A%26B%20%ED%95%99%EC%9B%90&appname=com.yhjang.timetable")
        XCTAssertEqual(NaverMap.webURL("A&B 학원").absoluteString, "https://map.naver.com/p/search/A%26B%20%ED%95%99%EC%9B%90")
    }
}
