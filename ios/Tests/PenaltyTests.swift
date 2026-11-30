import XCTest
@testable import HiHanaEvo

/// 상벌점 응답 → 학년별 누계 — 안드로이드 PenaltyParseTest 와 같은 경우(행 모양은 실제 응답, 값은 지어낸 것).
final class PenaltyTests: XCTestCase {
    private func row(_ year: String, _ grade: Int, _ date: String, _ mp: String, _ code: String?, _ point: Int, carry: String? = "N") -> [String: Any] {
        ["pm_year": year, "pm_grade": grade, "pst_dt": date, "pht_mp": mp, "ph_cd": code ?? NSNull(), "pht_point": point,
         "pht_fw_gubun": carry ?? NSNull(), "ph_cd_name": "항목", "pht_cont": "내용", "inputdate": "\(date) 10:00:00.0"]
    }
    private func response(_ view: String, _ rows: [[String: Any]]) -> [String: Any] {
        ["result": "success", "pst_view_gubun": view, "paging": ["result": rows]]
    }

    func testSchoolAllYearsGroupsByGradeAndCarries() {
        let record = PenaltyAPI.parse(response("A", [
            row("2026", 2, "2026-07-03", "M", "PT00000400", 1),
            row("2026", 2, "2026-03-03", "A", "PT01010200", 2),
            row("2026", 2, "2026-03-01", "M", "CARRY", 3, carry: "Y"),
            row("2025", 1, "2025-05-27", "M", "PT00000500", 2, carry: nil),
            row("2025", 1, "2025-04-21", "M", "PT00000400", 1, carry: nil),
        ]))
        XCTAssertEqual(record.sections.map(\.title), ["2학년 · 2026학년도", "1학년 · 2025학년도"])
        let now = record.current!
        XCTAssertEqual(now.net, -2)
        XCTAssertEqual(penaltyNetLabel(now.net), "벌 2")
        XCTAssertEqual(now.merit, 2)
        XCTAssertEqual(now.demerit, 1)
        XCTAssertEqual(now.carry, -3)
        XCTAssertEqual(now.rows.map(\.net), [-2, -1, -3])
        XCTAssertEqual(record.sections[1].net, -3)
    }

    func testLivingCurrentYearOnlyAndGuidanceAdds() {
        let record = PenaltyAPI.parse(response("C", [
            row("2026", 2, "2026-10-19", "A", "SPT00000600", 1),
            row("2026", 2, "2026-07-13", "M", "SPT00201000", 1),
            row("2026", 2, "2026-08-01", "G", "SPT03000100", 1),
            row("2025", 1, "2025-09-01", "M", "SPT00201000", 5),
        ]))
        XCTAssertEqual(record.sections.count, 1)
        XCTAssertEqual(record.current?.net, 1)
        XCTAssertEqual(record.current?.guidance, 1)
    }
}
