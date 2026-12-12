import Foundation

/*
 * 개별 공지의 내 고사장·과목 — 포털 '개별 공지'(privacy)에서 읽기만 합니다(2026-12-05).
 *   목록 POST /main/privacy/privacy-sch-list.json {pageSize=20, cp=1} → paging.result[] {prv_idx, prv_title, inputdate}
 *   상세 POST /main/privacy/privacy-sch-detail.json {prvIdx, viewYn=N} → data.targetVoList[].contVoList[] {pct_title, pct_cont}
 *        targetVoList 에는 그 글의 학생 전원(2026-12-12 기말 글: 408명)이 들어옵니다 — [0] 을 쓰던 때 다른 학생의 고사장을 띄웠음
 *        (사용자 제보). mem_id 가 로그인 아이디와 같은 대상만 내 것으로 씁니다([mine]). 다른 학생 것은 저장·기록하지 않습니다.
 *        viewYn=N 이면 조회수가 오르지 않습니다.
 * 포털 화면은 글을 열 때 본인확인번호(6자리)를 묻고 POST /main/login/auth/verifyPin {memPinNum, newEnv=false}(authPurpose 없음)로 확인합니다.
 * 서버가 상세 조회에 확인을 강제하는지는 모릅니다 — 먼저 그냥 상세를 부르고, 401·result≠success·targetVoList 없음이면 본인확인이 필요한
 * 것으로 봅니다. 맞은 번호는 PortalPin 이 기억해 다음부터 한 번 대신 넣습니다(상벌점과 같음). 받은 시험 목록(날짜·교시·고사실·과목)만 캐시합니다.
 */
enum ExamSeatsAPI {
    struct PinRequired: Error {}

    private static let listPath = "/main/privacy/privacy-sch-list.json"
    private static let detailPath = "/main/privacy/privacy-sch-detail.json"
    /// 최근 몇 일 안에 올라온 고사장 글만.
    static let recentDays = 120
    /// 한 번에 열어 볼 고사장 글 수 — 본 시험 글과 재시험 글을 함께 보려고 둘보다 조금 넉넉히.
    private static let maxPosts = 3

    struct Post: Equatable { let idx: String; let title: String; let posted: LocalDate }

    /// 고사장 글인지 — 제목에 '중간고사'·'기말고사'와 '고사장'이 함께("…중간고사 학생 고사장 조회", "…중간고사 재시험 고사장 조회").
    static func isSeatTitle(_ title: String) -> Bool {
        title.range(of: "(중간|기말)고사", options: .regularExpression) != nil && title.contains("고사장")
    }

    /// 목록에서 고사장 글만, 최근 것부터 — inputdate 가 오늘로부터 [recentDays] 안인 것.
    static func pickPosts(_ rows: [[String: Any]], today: LocalDate) -> [Post] {
        rows.compactMap { o -> Post? in
            guard let idx = o.str("prv_idx"), let title = o.str("prv_title").map({ HTML.decode($0) }), isSeatTitle(title),
                  let posted = o.str("inputdate").flatMap({ LocalDate(iso: String($0.prefix(10))) }) else { return nil }
            let age = LocalDate.days(from: posted, to: today)
            return age >= 0 && age <= recentDays ? Post(idx: idx, title: title, posted: posted) : nil
        }
        .sorted { $0.posted > $1.posted }
    }

    /// "10/12(월) /3교시 /A302고사실 /과목" → 1: 월, 2: 일, 3: 교시, 4: 고사실, 5: 과목.
    private static let line = try! NSRegularExpression(pattern: #"^\s*(\d{1,2})/(\d{1,2})\s*\([^)]*\)\s*/\s*(\d)\s*교시\s*/\s*(.+?)\s*/\s*(.+?)\s*$"#)

    /// pct_cont 한 줄 — 빈 칸("0")이나 꼴이 다르면 nil. 연도는 글 올린 해, 단 (시험 달 − 올린 달) < −6 이면 다음 해(12월에 올린 1월 시험).
    static func parseLine(_ raw: String, posted: LocalDate) -> ExamSeat? {
        let text = HTML.decode(raw)
        guard text != "0", !text.isEmpty else { return nil }
        let ns = text as NSString
        guard let m = line.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) else { return nil }
        func g(_ i: Int) -> String { ns.substring(with: m.range(at: i)).trimmingCharacters(in: .whitespaces) }
        guard let month = Int(g(1)), let day = Int(g(2)), let period = Int(g(3)), (1...12).contains(month), (1...31).contains(day) else { return nil }
        var room = g(4)
        if room.hasSuffix("고사실") { room = String(room.dropLast(3)).trimmingCharacters(in: .whitespaces) }
        let subject = g(5)
        guard !subject.isEmpty, subject != "0" else { return nil }
        let year = posted.year + (month - posted.month < -6 ? 1 : 0)
        return ExamSeat(date: LocalDate(year: year, month: month, day: day), period: period,
                        room: room.isEmpty || room == "0" ? nil : room, subject: subject)
    }

    /// 상세 응답 읽기 — 상세 모양이 아님(본인확인 필요로 봄), 내 줄이 없음, 내 시험.
    enum Detail: Equatable { case notDetail, notMine, seats([ExamSeat]) }

    /// 상세 응답 → 내 시험. targetVoList 가 없거나 비면 notDetail(본인확인이 필요한 것으로 봄). 로그인 아이디가 든 대상이 없으면
    /// notMine — 다른 학생 것은 절대 쓰지 않습니다. 내 대상의 내용이 비어 있으면(재시험 글 등) 빈 목록.
    static func parseDetail(_ json: [String: Any], posted: LocalDate, memId: String?) -> Detail {
        guard let targets = json.dict("data")?.array("targetVoList") ?? json.array("targetVoList"), !targets.isEmpty else { return .notDetail }
        guard let target = mine(targets, memId: memId) else { return .notMine }
        let conts = target.array("contVoList") ?? []
        return .seats(conts.compactMap { $0.str("pct_cont").flatMap { parseLine($0, posted: posted) } })
    }

    /// 대상 목록에서 내 것 — 글자·숫자 칸(안쪽 객체 포함, 배열 제외) 중 하나가 로그인 아이디와 같은 대상(대소문자 무시).
    /// 대상이 하나뿐이어도 아이디가 맞아야 씁니다. 아이디가 없거나 맞는 대상이 없으면 nil. 안드로이드 ExamNoticeParser.mine 과 같음.
    static func mine(_ targets: [[String: Any]], memId: String?) -> [String: Any]? {
        guard let id = memId?.trimmingCharacters(in: .whitespaces), !id.isEmpty else { return nil }
        func holds(_ o: [String: Any]) -> Bool {
            o.values.contains { v in
                switch v {
                case let s as String: return s.trimmingCharacters(in: .whitespaces).caseInsensitiveCompare(id) == .orderedSame
                case let n as NSNumber: return n.stringValue == id
                case let d as [String: Any]: return holds(d)
                default: return false
                }
            }
        }
        return targets.first(where: holds)
    }

    /// 여러 글을 합칩니다 — 같은 날·같은 교시는 [lists] 의 앞(더 최근 글)이 이깁니다.
    static func merge(_ lists: [[ExamSeat]]) -> [ExamSeat] {
        var seen = Set<String>()
        return lists.flatMap { $0 }.filter { seen.insert("\($0.date.iso)|\($0.period)").inserted }
            .sorted { ($0.date, $0.period) < ($1.date, $1.period) }
    }

    /// 고사장 글을 찾아 내 시험을 받습니다 — 본인확인을 물으면 기억한 번호로 한 번만 대신 넣고 한 번만 다시 받습니다.
    /// 그래도 안 되면 PinRequired(카드의 단추로).
    static func fetch(today: LocalDate = .today()) async throws -> [ExamSeat] {
        do { return try await fetchOnce(today: today) } catch is PinRequired {
            guard await PortalPin.autoVerify(purpose: nil) else { throw PinRequired() }
            return try await fetchOnce(today: today)
        }
    }

    private static func fetchOnce(today: LocalDate) async throws -> [ExamSeat] {
        let list = try await PortalClient.shared.authenticatedJSON(listPath, params: [("pageSize", "20"), ("cp", "1")],
                                                                    isValid: { $0.dict("paging")?["result"] != nil })
        let posts = Array(pickPosts(list.dict("paging")?.array("result") ?? [], today: today).prefix(maxPosts))
        let memId = Credentials.memId
        var lists: [[ExamSeat]] = []
        // 내 줄이 없는 글은 건너뜁니다 — 다른 학생 것을 채워 넣지 않게. 어디에도 없으면 빈 목록(고사장 공지 전처럼 교시 시각만).
        for post in posts { if let seats = try await detail(post, memId: memId) { lists.append(seats) } }
        return merge(lists)
    }

    private static func detail(_ post: Post, memId: String?) async throws -> [ExamSeat]? {
        func once() async throws -> RawResponse {
            try await PortalClient.shared.authenticatedRaw(detailPath, params: [("prvIdx", post.idx), ("viewYn", "N")], method: "POST")
        }
        var raw = try await once()
        if raw.code == 401 { throw PinRequired() }
        guard var json = try? JSONSerialization.jsonObject(with: Data(raw.body.utf8)) as? [String: Any] else { throw PinRequired() }
        // 세션이 끝났으면 {"result":"expired"} — 다시 로그인해 한 번 더(상벌점과 같은 처리).
        if json.str("result") == "expired" {
            try await PortalClient.shared.relogin()
            raw = try await once()
            if raw.code == 401 { throw PinRequired() }
            guard let again = try? JSONSerialization.jsonObject(with: Data(raw.body.utf8)) as? [String: Any] else { throw PinRequired() }
            json = again
        }
        if let r = json.str("result"), r != "success" { throw PinRequired() }
        switch parseDetail(json, posted: post.posted, memId: memId) {
        case .notDetail: throw PinRequired()
        case .notMine: return nil
        case .seats(let seats): return seats
        }
    }

    /// 본인확인 — 맞으면 nil, 틀리면 포털 문구. 개별 공지는 authPurpose 없이(포털 화면과 같게). 맞은 번호는 PortalPin 이 기억합니다.
    static func verifyPin(_ pin: String) async throws -> String? { try await PortalPin.verify(pin, purpose: nil) }
}

// MARK: - 시험 기간 신청 안내

/// 신청 화면 맨 위의 한 줄 — 연수 자료의 규칙. 시험 주 전 목요일부터 시험 끝날까지(내 학년 시험만).
enum ExamApplyNotice {
    enum Screen { case library, studyRoom, classroom }

    static func text(_ screen: Screen, today: LocalDate, grade: Int) -> String? {
        guard let term = SemesterCalendar.noticeTerm(on: today, grade: grade) else { return nil }
        switch screen {
        case .library:
            return "시험 기간 · 시험 날 8–14시는 전날 1타임 좌석, 14:10–21시는 그날 1타임 좌석을 씁니다. 도서관 2타임은 쓸 수 없습니다."
        case .studyRoom:
            return "시험 기간 · 시험 날 8–14시는 전날 1타임 좌석, 14:10–21시는 그날 1타임 좌석을 씁니다."
        case .classroom:
            let s = term.classroomBanStart, e = term.end
            return "시험 기간 · 교과교실은 \(s.month)/\(s.day)(\(s.weekdayShort)) 0타임부터 \(e.month)/\(e.day)(\(e.weekdayShort))까지 쓸 수 없습니다."
        }
    }
}
