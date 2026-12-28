import XCTest
@testable import HiHanaEvo

/// 시험 기간 — 정기고사 이름 판정, 하드코딩 D-day, 개별 공지 고사장 파싱, 시험 날 일과.
/// 과목·고사실은 모두 지어낸 값입니다(공개 저장소로 나가므로 실제 학생 것을 쓰지 않음).
final class ExamTests: XCTestCase {
    func d(_ y: Int, _ m: Int, _ day: Int) -> LocalDate { LocalDate(year: y, month: m, day: day) }
    func e(_ name: String, _ date: LocalDate) -> HanaScheduleEntry {
        HanaScheduleEntry(code: "SG01010000", name: name, place: nil, startTime: nil, endTime: nil, allDay: true, date: date)
    }

    // MARK: 이름 판정

    func testExamNameIsStrict() {
        for name in ["기말고사", "중간고사(1,2,3)", "2학기 기말고사", "1학기 중간고사 (1,2)", " 기말 고사 "] {
            XCTAssertTrue(AcademicAPI.isExamName(name), name)
        }
        for name in ["기말고사 학생 연수", "중간고사 이의제기", "기말고사 대비 자습", "다짐고사", "중간고사 결과 공지(1,2)", "3학년 기말고사"] {
            XCTAssertFalse(AcademicAPI.isExamName(name), name)
        }
    }

    // MARK: D-day

    func testDdayUsesSemesterCalendarFirst() {
        // 포털 학사일정이 비어 있어도 학사 달력의 기말고사(1,2학년).
        let dday = examDday([], today: d(2026, 11, 24), grade: 2)
        XCTAssertEqual(dday?.date, d(2026, 12, 14))
        XCTAssertEqual(dday?.days, 20)
        XCTAssertEqual(dday?.name, "기말고사")
        // 시험 중이면 오늘이 D-day.
        XCTAssertEqual(examDday([], today: d(2026, 12, 16), grade: 1)?.days, 0)
        // 3학년은 2학기 기말고사가 없음 — 표의 기간 안 포털 일정('연수' 포함)은 보지 않습니다.
        let portal = [e("기말고사(1,2)", d(2026, 12, 14)), e("기말고사 학생 연수", d(2026, 12, 10))]
        XCTAssertNil(examDday(portal, today: d(2026, 11, 24), grade: 3))
    }

    func testDdayFallsBackToPortalOutsideCalendar() {
        let portal = [e("기말고사 학생 연수", d(2027, 3, 10)), e("1학기 중간고사", d(2027, 4, 26)), e("1학기 중간고사", d(2027, 4, 27))]
        let dday = examDday(portal, today: d(2027, 3, 2), grade: 2)
        XCTAssertEqual(dday?.date, d(2027, 4, 26))
        XCTAssertEqual(dday?.days, 55)
    }

    func testClassroomBanStartsThursdayBefore() {
        XCTAssertEqual(SemesterCalendar.exams[0].classroomBanStart, d(2026, 10, 8))
        XCTAssertEqual(SemesterCalendar.exams[1].classroomBanStart, d(2026, 12, 10))
        XCTAssertNotNil(SemesterCalendar.noticeTerm(on: d(2026, 12, 10), grade: 2))
        XCTAssertNil(SemesterCalendar.noticeTerm(on: d(2026, 12, 9), grade: 2))
        XCTAssertNil(SemesterCalendar.noticeTerm(on: d(2026, 12, 14), grade: 3))
        XCTAssertTrue(SemesterCalendar.inSeatFetchWindow(d(2026, 11, 23), grade: 1))
        XCTAssertFalse(SemesterCalendar.inSeatFetchWindow(d(2026, 11, 22), grade: 1))
        XCTAssertFalse(SemesterCalendar.inSeatFetchWindow(d(2026, 12, 19), grade: 1))
    }

    // MARK: 개별 공지 파싱

    func testParseSeatLine() {
        let posted = d(2026, 10, 8)
        let seat = ExamSeatsAPI.parseLine("10/12(월) /3교시 /Z901고사실 /가상과학Ⅱ", posted: posted)
        XCTAssertEqual(seat, ExamSeat(date: d(2026, 10, 12), period: 3, room: "Z901", subject: "가상과학Ⅱ"))
        // 빈 칸은 "0".
        XCTAssertNil(ExamSeatsAPI.parseLine("0", posted: posted))
        XCTAssertNil(ExamSeatsAPI.parseLine(" 0 ", posted: posted))
        XCTAssertNil(ExamSeatsAPI.parseLine("10/13(화) /2교시 /Z902고사실 /0", posted: posted))
        XCTAssertNil(ExamSeatsAPI.parseLine("고사실 안내", posted: posted))
        // 공백이 달라도.
        XCTAssertEqual(ExamSeatsAPI.parseLine(" 10/14 (수)/ 1 교시/ Z903 고사실/ 가상 언어 ", posted: posted),
                       ExamSeat(date: d(2026, 10, 14), period: 1, room: "Z903", subject: "가상 언어"))
        // 12월에 올린 1월 시험은 다음 해.
        XCTAssertEqual(ExamSeatsAPI.parseLine("1/5(화) /4교시 /Z904고사실 /가상수학", posted: d(2026, 12, 20))?.date, d(2027, 1, 5))
        // 같은 해 앞선 달(6달 안)은 그 해 그대로.
        XCTAssertEqual(ExamSeatsAPI.parseLine("7/1(수) /1교시 /Z905고사실 /가상수학", posted: d(2026, 10, 2))?.date, d(2026, 7, 1))
    }

    /// 2026-12-12 제보: 대상 목록에 학생 전원이 들어와 [0] 이 다른 학생이었음 — 로그인 아이디가 든 대상만, 없으면 아무것도.
    func testUsesOnlyMyTarget() {
        let other: [String: Any] = ["mem_id": "other7", "mem_no": 11, "contVoList": [["pct_cont": "12/14(월) /1교시 /Z401고사실 /남의과목"]]]
        let me: [String: Any] = ["mem_id": "Me01", "mem_no": 25001, "contVoList": [["pct_cont": "12/14(월) /2교시 /Z305고사실 /내과목"]]]
        let both: [String: Any] = ["result": "success", "data": ["targetVoList": [other, me]]]
        guard case .seats(let seats) = ExamSeatsAPI.parseDetail(both, posted: d(2026, 12, 9), memId: "me01") else { return XCTFail() }
        XCTAssertEqual(seats.map(\.subject), ["내과목"])
        let onlyOther: [String: Any] = ["result": "success", "data": ["targetVoList": [other]]]
        XCTAssertEqual(ExamSeatsAPI.parseDetail(onlyOther, posted: d(2026, 12, 9), memId: "me01"), .notMine)
        XCTAssertEqual(ExamSeatsAPI.parseDetail(both, posted: d(2026, 12, 9), memId: nil), .notMine)
        XCTAssertNotNil(ExamSeatsAPI.mine([other, me], memId: "25001"))
    }

    func testParseDetailAndPosts() {
        let json: [String: Any] = ["result": "success", "data": ["targetVoList": [["mem_id": "me01", "contVoList": [
            ["pct_title": "과목1", "pct_cont": "12/14(월) /1교시 /Z911고사실 /가상역사"],
            ["pct_title": "과목2", "pct_cont": "0"],
            ["pct_title": "과목3", "pct_cont": "12/15(화) /3교시 /Z912고사실 /가상지리"],
        ]]]]]
        guard case .seats(let seats) = ExamSeatsAPI.parseDetail(json, posted: d(2026, 12, 9), memId: "me01") else { return XCTFail() }
        XCTAssertEqual(seats.count, 2)
        XCTAssertEqual(seats.first?.room, "Z911")
        // 재시험 글처럼 내용이 비면 빈 목록, 대상 목록이 없으면 본인확인이 필요한 것으로.
        let emptyCont: [String: Any] = ["mem_id": "me01", "contVoList": [[String: Any]]()]
        let retest: [String: Any] = ["data": ["targetVoList": [emptyCont]]]
        XCTAssertEqual(ExamSeatsAPI.parseDetail(retest, posted: d(2026, 12, 9), memId: "me01"), .seats([]))
        let locked: [String: Any] = ["result": "success", "data": [String: Any]()]
        XCTAssertEqual(ExamSeatsAPI.parseDetail(locked, posted: d(2026, 12, 9), memId: "me01"), .notDetail)

        let rows: [[String: Any]] = [
            ["prv_idx": 3, "prv_title": "2026학년도 2학기 기말고사 학생 고사장 조회", "inputdate": "2026-12-09 10:00:00.0"],
            ["prv_idx": 2, "prv_title": "2학기 기말고사 학생 연수 안내", "inputdate": "2026-12-08 10:00:00.0"],
            ["prv_idx": 1, "prv_title": "2026학년도 2학기 중간고사 재시험 고사장 조회", "inputdate": "2026-10-20 12:59:27.0"],
            ["prv_idx": 0, "prv_title": "2026학년도 1학기 기말고사 학생 고사장 조회", "inputdate": "2026-06-30 09:00:00.0"],
        ]
        let posts = ExamSeatsAPI.pickPosts(rows, today: d(2026, 12, 10))
        XCTAssertEqual(posts.map(\.idx), ["3", "1"])   // 연수 글은 고사장 글이 아니고, 6월 글은 120일 밖
    }

    func testMergeKeepsNewestPost() {
        let newer = [ExamSeat(date: d(2026, 10, 20), period: 1, room: "Z921", subject: "가상재시험")]
        let older = [ExamSeat(date: d(2026, 10, 20), period: 1, room: "Z920", subject: "가상본시험"),
                     ExamSeat(date: d(2026, 10, 12), period: 2, room: "Z920", subject: "가상본시험2")]
        let merged = ExamSeatsAPI.merge([newer, older])
        XCTAssertEqual(merged.map(\.room), ["Z920", "Z921"])
        XCTAssertEqual(merged.last?.subject, "가상재시험")
    }

    // MARK: 시험 날 일과

    let mon = LocalDate(year: 2026, month: 12, day: 14)

    func context(seats: [ExamSeat]?, grade: Int = 2) -> Schedule.Context {
        let lessons: [Int: Lesson] = [1: Lesson(subject: "가상국어", room: "Z001"), 2: Lesson(subject: "가상국어", room: "Z001")]
        return Schedule.Context(
            week: TimetableWeek(lessons: Dictionary(uniqueKeysWithValues: (1...5).map { ($0, lessons) })),
            placeFor: { date, slot in
                switch (date.day, slot) {
                case (13, .weekend1): .studyRoom(seat: "Z-9")
                case (14, .weekday1): .library(seat: "L-1")
                case (14, .weekday2): .library(seat: "L-2")
                default: nil
                }
            },
            exams: ExamPlan(grade: grade, seats: seats))
    }

    func block(_ blocks: [Block], _ h: Int, _ m: Int) -> Block? { Schedule.block(at: mon.at(minutes: h * 60 + m), in: blocks) }

    func testExamDayReplacesTimetable() {
        let seats = [ExamSeat(date: mon, period: 1, room: "Z101", subject: "가상수학"),
                     ExamSeat(date: mon, period: 3, room: "Z102", subject: "가상영어")]
        let blocks = Schedule.blocks(for: mon, context: context(seats: seats))
        XCTAssertEqual(blocks.first?.start, mon.at(minutes: 0))
        XCTAssertEqual(blocks.last?.end, mon.at(minutes: 24 * 60))
        for (a, b) in zip(blocks, blocks.dropFirst()) { XCTAssertEqual(a.end, b.start, "\(a.statusLabel) → \(b.statusLabel)") }
        XCTAssertFalse(blocks.contains { if case .lesson = $0.kind { true } else { false } })

        let p1 = block(blocks, 8, 30)
        XCTAssertEqual(p1?.statusLabel, "1교시 시험")
        XCTAssertEqual(p1?.title, "가상수학")
        XCTAssertEqual(p1?.room, "Z101 · 8:10 입실")
        XCTAssertEqual(block(blocks, 8, 15)?.title, "가상수학")   // 입실 전 쉬는 시간의 '다음'
        // 내 시험이 없는 교시는 자습 — 전날(일요일) 1타임 자리.
        let p2 = block(blocks, 10, 0)
        XCTAssertEqual(p2?.statusLabel, "2교시 자습")
        XCTAssertEqual(p2?.room, "면학실 Z-9")
        XCTAssertEqual(block(blocks, 9, 30)?.statusLabel, "쉬는 시간")
        XCTAssertEqual(block(blocks, 12, 30)?.statusLabel, "점심시간")
        XCTAssertEqual(block(blocks, 11, 30)?.room, "Z102 · 11:00 입실")
        // 기말고사는 3교시까지 — 점심 뒤엔 1타임A 전 쉬는 시간.
        XCTAssertEqual(block(blocks, 13, 20)?.statusLabel, "쉬는 시간")
        // 오후는 1타임 A·B·C(그날 1타임 위치)와 2타임.
        XCTAssertEqual(block(blocks, 14, 30)?.statusLabel, "면학 1타임A")
        XCTAssertEqual(block(blocks, 14, 30)?.title, "도서관")
        XCTAssertEqual(block(blocks, 16, 30)?.statusLabel, "면학 1타임B")
        XCTAssertEqual(block(blocks, 18, 0)?.statusLabel, "저녁시간")
        XCTAssertEqual(block(blocks, 19, 30)?.statusLabel, "면학 1타임C")
        XCTAssertEqual(block(blocks, 21, 10)?.statusLabel, "간식시간")
        let two = block(blocks, 22, 0)
        XCTAssertEqual(two?.statusLabel, "면학 2타임")
        XCTAssertEqual(two?.title, "도서관")
        XCTAssertEqual(two?.room, "L-2 · 시험 기간 도서관 2타임 사용 불가")
    }

    func testExamDayWithoutSeatsShowsPeriodsOnly() {
        // 개별 공지를 못 받음 — 교시만.
        let blocks = Schedule.blocks(for: mon, context: context(seats: nil))
        XCTAssertEqual(block(blocks, 8, 30)?.title, "1교시 시험")
        XCTAssertEqual(block(blocks, 8, 30)?.room, "8:10 입실")
        // 지난 중간고사 목록만 있으면 이번 기말고사는 아직 모르는 것으로(자습으로 그리지 않음).
        let old = [ExamSeat(date: d(2026, 10, 12), period: 1, room: "Z101", subject: "가상수학")]
        XCTAssertEqual(Schedule.blocks(for: mon, context: context(seats: old)).first { $0.start == mon.at(minutes: 9 * 60 + 55) }?.title, "2교시 시험")
    }

    func testNotExamDayKeepsTimetable() {
        // 3학년은 2학기 기말고사가 없음 — 평소 시간표.
        let blocks = Schedule.blocks(for: mon, context: context(seats: nil, grade: 3))
        XCTAssertTrue(blocks.contains { if case .lesson = $0.kind { true } else { false } })
        // 시험 기간 밖의 날도 평소대로.
        let friday = LocalDate(year: 2026, month: 12, day: 11)
        XCTAssertTrue(Schedule.blocks(for: friday, context: context(seats: nil)).contains { if case .lesson = $0.kind { true } else { false } })
    }

    func testMidnightStillAppendsOnExamDay() {
        var ctx = context(seats: nil)
        ctx.midnight = [mon: [Schedule.MidnightBooking(session: 1, start: 23 * 60 + 20, end: 24 * 60 + 30, seat: "7")]]
        let blocks = Schedule.blocks(for: mon, context: ctx)
        XCTAssertEqual(blocks.last { !$0.isBlank }?.statusLabel, "심야 1타임")
    }

    // MARK: 홈 시험 카드 — 접기·펼치기와 수고 인사

    func testCardLaterDaysAndFinished() {
        func info(_ day: LocalDate, _ periods: [Int]) -> ExamDayInfo {
            ExamDayInfo(date: day, seats: Dictionary(uniqueKeysWithValues: periods.map { ($0, ExamSeat(date: day, period: $0, room: "Z901", subject: "가상과목")) }), known: true)
        }
        // 14·15·17일 내 시험, 16·18일은 시험 기간이지만 내 시험 없음.
        let days: [LocalDate: ExamDayInfo] = [
            d(2026, 12, 14): info(d(2026, 12, 14), [1, 3]), d(2026, 12, 15): info(d(2026, 12, 15), [2]),
            d(2026, 12, 16): info(d(2026, 12, 16), []), d(2026, 12, 17): info(d(2026, 12, 17), [1]),
            d(2026, 12, 18): info(d(2026, 12, 18), []),
        ]
        func card(_ day: LocalDate, _ h: Int, _ m: Int = 0) -> AppModel.ExamCard? {
            AppModel.ExamCard.make(today: day, minutes: h * 60 + m) { days[$0] }
        }
        // 아침: 오늘 줄, 펼치면 15·17일(내 시험 없는 날은 빠짐).
        let morning = card(d(2026, 12, 14), 8)!
        XCTAssertFalse(morning.tomorrow)
        XCTAssertNil(morning.doneText)
        XCTAssertEqual(morning.later.map(\.date), [d(2026, 12, 15), d(2026, 12, 17)])
        // 16일(내 시험 없음) → 내일 시험(17일), 그 뒤 없음.
        let gap = card(d(2026, 12, 16), 9)!
        XCTAssertTrue(gap.tomorrow)
        XCTAssertEqual(gap.day.date, d(2026, 12, 17))
        XCTAssertTrue(gap.later.isEmpty)
        // 17일 마지막 시험이 끝나면 인사, 18일 밤까지도 인사.
        XCTAssertTrue(card(d(2026, 12, 17), 12)!.finished)
        let friday = card(d(2026, 12, 18), 21)!
        XCTAssertTrue(friday.finished)
        XCTAssertEqual(friday.doneText, "기말고사가 종료되었습니다. 수고하셨습니다.")
        XCTAssertEqual(AppModel.ExamCard.finishedText("시험"), "시험이 종료되었습니다. 수고하셨습니다.")
        // 시험 기간 다음 날은 카드 없음.
        XCTAssertNil(card(d(2026, 12, 19), 9))
        // 전날 18시부터 내일 시험.
        XCTAssertNil(card(d(2026, 12, 13), 17))
        XCTAssertEqual(card(d(2026, 12, 13), 19)?.later.map(\.date), [d(2026, 12, 15), d(2026, 12, 17)])
    }
}

/// 시험이 끝난 뒤 홈 D-day — 겨울방학식, 방학식 날부터 개학(2026-12-19 요청).
final class BreakDdayTests: XCTestCase {
    private func d(_ y: Int, _ m: Int, _ day: Int) -> LocalDate { LocalDate(year: y, month: m, day: day) }

    func testExamFirstThenBreakThenTerm() {
        XCTAssertEqual(homeDday([], today: d(2026, 12, 14), grade: 2)?.label, "시험까지")
        let after = homeDday([], today: d(2026, 12, 19), grade: 2)
        XCTAssertEqual(after, ExamDday(name: "겨울방학식", date: d(2027, 1, 11), days: 23, label: "방학식까지"))
        XCTAssertEqual(homeDday([], today: d(2027, 1, 10), grade: 1)?.days, 1)
        XCTAssertEqual(homeDday([], today: d(2027, 1, 11), grade: 2), ExamDday(name: "개학", date: d(2027, 3, 2), days: 50, label: "개학까지"))
        XCTAssertEqual(homeDday([], today: d(2027, 3, 2), grade: 2)?.days, 0)
        XCTAssertNil(breakDday(today: d(2027, 3, 3), grade: 2))
        XCTAssertNil(breakDday(today: d(2026, 12, 19), grade: 3))
    }
}
