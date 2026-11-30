import Foundation

/*
 * 상벌점 — 안드로이드 PenaltyPoints.kt 와 같은 규칙. 포털 마이페이지의 학교·생활관 상벌점을 읽기만 합니다.
 * 목록 POST {dir}selectPointMemList.json {cp, pageSize} — 학생 번호를 비워 보내 로그인한 본인 것만 받습니다(다른 학생 번호는 보내지 않음).
 * 학생은 보기 전에 본인확인번호 6자리 확인이 필요합니다: 상태 GET /main/login/step-up/status.json?purpose=PENALTY_VIEW → {valid},
 * 확인 POST /main/login/auth/verifyPin {memPinNum, newEnv=false, authPurpose=PENALTY_VIEW}. 확인 없이 목록을 부르면 401.
 * 번호는 앱에 저장하지 않습니다 — 포털이 일부러 한 번 더 잠근 정보라 필요할 때마다 묻습니다.
 * 누계는 포털 화면과 같게: 학년별로 발생일 순으로 더하고(상점·지도 차감 +, 벌점 −), 맨 위 학년의 최종값이 지금 누계.
 */
enum PenaltyBoard: String, CaseIterable, Hashable {
    case school, living
    var label: String { self == .school ? "학교" : "생활관" }
    var dir: String { self == .school ? "/main/mypage_penalty/school/" : "/main/mypage_penalty/living/" }
    var page: String { dir + "penalty-mem-private.do" }
}

enum PenaltyKind { case merit, demerit, guidance
    var label: String {
        switch self { case .merit: "상점"; case .demerit: "벌점"; case .guidance: "지도 차감" }
    }
}

struct PenaltyEntry: Identifiable, Hashable {
    let id: String
    let year: String?
    let grade: Int?
    let date: LocalDate?
    let registered: String
    let kind: PenaltyKind
    let item: String
    let detail: String?
    let teacher: String?
    let points: Int
    let carry: Bool
    var signed: Int { kind == .demerit ? -points : points }
}

struct PenaltySection: Identifiable {
    let title: String
    /// 최근 것부터, 행마다 그때까지의 누계.
    let rows: [(entry: PenaltyEntry, net: Int)]
    let net: Int
    var id: String { title }
    private func sum(_ k: PenaltyKind) -> Int { rows.filter { !$0.entry.carry && $0.entry.kind == k }.reduce(0) { $0 + $1.entry.points } }
    var merit: Int { sum(.merit) }
    var demerit: Int { sum(.demerit) }
    var guidance: Int { sum(.guidance) }
    var carry: Int { rows.filter { $0.entry.carry }.reduce(0) { $0 + $1.entry.signed } }
}

struct PenaltyRecord {
    let sections: [PenaltySection]
    var current: PenaltySection? { sections.first }
}

/// "상 3" · "벌 2" · "0" — 포털과 같은 표기.
func penaltyNetLabel(_ net: Int) -> String { net > 0 ? "상 \(net)" : net < 0 ? "벌 \(-net)" : "0" }

enum PenaltyAPI {
    struct PinRequired: Error {}
    struct Failure: LocalizedError { let message: String; var errorDescription: String? { message } }
    private static let purpose = "PENALTY_VIEW"

    static func pinVerified() async throws -> Bool {
        let raw = try await PortalClient.shared.authenticatedRaw("/main/login/step-up/status.json", params: [("purpose", purpose)])
        guard let json = try? JSONSerialization.jsonObject(with: Data(raw.body.utf8)) as? [String: Any] else { return false }
        return (json["valid"] as? Bool) == true || json.str("valid") == "true" || json.str("valid") == "1"
    }

    /// 맞으면 nil, 틀리면 포털 문구.
    static func verifyPin(_ pin: String) async throws -> String? {
        let raw = try await PortalClient.shared.authenticatedRaw(
            "/main/login/auth/verifyPin",
            params: [("memPinNum", pin), ("newEnv", "false"), ("authPurpose", purpose)],
            method: "POST", referer: PortalClient.base + "/main/login/step-up.do")
        guard let json = try? JSONSerialization.jsonObject(with: Data(raw.body.utf8)) as? [String: Any] else { return "본인확인 중 오류가 발생했습니다" }
        let ok = (json["result"] as? Bool) == true || json.str("result") == "true" || json.str("result") == "1"
        return ok ? nil : (json.str("retMsg") ?? json.str("message") ?? "본인확인번호가 일치하지 않습니다")
    }

    static func fetch(_ board: PenaltyBoard) async throws -> PenaltyRecord {
        func once() async throws -> RawResponse {
            try await PortalClient.shared.authenticatedRaw(board.dir + "selectPointMemList.json", params: [("cp", "1"), ("pageSize", "1000")],
                                                           method: "POST", referer: PortalClient.base + board.page)
        }
        var raw = try await once()
        if raw.code == 401 { throw PinRequired() }
        guard var json = try? JSONSerialization.jsonObject(with: Data(raw.body.utf8)) as? [String: Any] else { throw Failure(message: "상벌점을 읽지 못했습니다") }
        // 세션이 끝났으면 {"result":"expired"} — 다시 로그인하면 본인확인도 풀려 그다음은 번호를 묻습니다.
        if json.str("result") == "expired" {
            try await PortalClient.shared.relogin()
            raw = try await once()
            if raw.code == 401 { throw PinRequired() }
            guard let again = try? JSONSerialization.jsonObject(with: Data(raw.body.utf8)) as? [String: Any] else { throw Failure(message: "상벌점을 읽지 못했습니다") }
            json = again
        }
        guard json.str("result") == "success" else { throw Failure(message: json.str("resMsg") ?? "상벌점을 읽지 못했습니다") }
        return parse(json)
    }

    static func parse(_ json: [String: Any]) -> PenaltyRecord {
        let list = json.dict("paging")?.array("result") ?? []
        var rows = list.enumerated().map { entry($0.element, index: $0.offset) }
        // 'C' 는 이번 학년도만 — nowYear 가 없으면 목록의 가장 큰 학년도.
        if json.str("pst_view_gubun") == "C", let now = json.str("nowYear") ?? rows.compactMap(\.year).max() {
            rows = rows.filter { $0.year == now }
        }
        let groups = Dictionary(grouping: rows.enumerated(), by: { $0.element.grade })
        let sections = groups.keys.sorted { ($0 ?? -1) > ($1 ?? -1) }.map { grade -> PenaltySection in
            let ordered = groups[grade]!.sorted {
                let a = $0.element, b = $1.element
                let da = a.date ?? LocalDate(year: 1, month: 1, day: 1), db = b.date ?? LocalDate(year: 1, month: 1, day: 1)
                if da != db { return da < db }
                if a.registered != b.registered { return a.registered < b.registered }
                return $0.offset < $1.offset
            }.map(\.element)
            var net = 0
            let withNet = ordered.map { e -> (entry: PenaltyEntry, net: Int) in net += e.signed; return (e, net) }
            let years = Array(Set(ordered.compactMap(\.year))).sorted(by: >)
            let title = [grade.map { "\($0)학년" }, years.isEmpty ? nil : years.map { "\($0)학년도" }.joined(separator: ", ")]
                .compactMap { $0 }.joined(separator: " · ")
            return PenaltySection(title: title.isEmpty ? "기타" : title, rows: withNet.reversed(), net: net)
        }
        return PenaltyRecord(sections: sections)
    }

    private static func entry(_ o: [String: Any], index: Int) -> PenaltyEntry {
        let code = (o.str("t_ph_cd") ?? o.str("ph_cd") ?? "").uppercased()
        let mp = o.str("pht_mp")?.uppercased()
        let kind: PenaltyKind =
            code.hasPrefix("PT01") || code.hasPrefix("SPT01") ? .merit
            : code.hasPrefix("PT02") || code.hasPrefix("SPT02") ? .demerit
            : code.hasPrefix("PT03") || code.hasPrefix("SPT03") ? .guidance
            : mp == "M" ? .demerit : mp == "G" ? .guidance : .merit
        let date = (o.str("pst_dt") ?? o.str("inputdate")).flatMap { LocalDate(iso: String($0.prefix(10))) }
        let item = o.str("ph_cd_name") ?? o.str("pht_cont") ?? "-"
        let detail = o.str("pht_cont").flatMap { $0 == item ? nil : $0 }
        let point = (o["pht_point"] as? NSNumber)?.intValue ?? Int(Double(o.str("pht_point") ?? "") ?? 0)
        return PenaltyEntry(
            id: o.str("pht_idx") ?? "row\(index)",
            year: o.str("pm_year") ?? date.map { String($0.year) },
            grade: o.int("pm_grade"),
            date: date,
            registered: o.str("inputdate") ?? "",
            kind: kind, item: item, detail: detail,
            teacher: o.str("t_mem_name"),
            points: abs(point),
            carry: o.str("pht_fw_gubun")?.uppercased() == "Y")
    }
}
