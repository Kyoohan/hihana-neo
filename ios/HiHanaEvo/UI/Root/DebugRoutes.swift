import Foundation

#if DEBUG
import SwiftUI

/// 급식 카드처럼 전체 화면(fullScreenCover)으로 사진 보기를 띄웁니다 — 시트로 띄우면 시트 자체의 '밀어서 닫기'와 섞여 확인이 안 됩니다.
private struct DebugFullScreenPhoto: View {
    let urls: [URL]
    @State private var shown = false
    var body: some View {
        Color.clear
            .onAppear { shown = true }
            .fullScreenCover(isPresented: $shown) { PhotoViewer(urls: urls) }
    }
}
/// 시뮬레이터 확인용 — 실행 인자 `-route 이름` 으로 화면을 바로 엽니다(쉼표로 여러 장).
enum DebugRoutes {
    @MainActor
    static func open(_ raw: String) {
        for name in raw.split(separator: ",") {
            let r: Route? = switch name {
            case "all": .allPanel
            case "meal": .meal(nil)
            case "mealweek": .meal(LocalDate.today())
            case "board": .board
            case "classroom": .classroom
            case "academic": .academic
            case "timetable": .timetable
            case "apply": .apply
            case "alim": .alim
            case "weather": .weather(until: nil)
            case "settings": .settings(nil)
            case "display": .settings(.display)
            case "about": .about
            case "privacy": .privacy
            case "changelog": .changelog
            case "midnight": .midnight
            case "search": .portalSearch
            case "unified": .search
            case "status": .classroomStatus
            case "library": .seats(.library)
            case "studyroom": .seats(.studyRoom)
            case "outing": .quickApply(.outing)
            case "classroomApply": .quickApply(.classroom)
            case "outingHistory": .history(.outing)
            case "libraryHistory": .history(.library)
            case "penalty": .penalty
            case "hananews": .hanaNews
            default: nil
            }
            if let r { Navigator.shared.open(r) }
            if name == "accountSheet" { Navigator.shared.present(AccountDialog()) }
            // 사진 크게 보기 확인용 — 하나고 공개 급식 게시판의 실제 사진 한 장.
            if name == "photo" {
                // 급식 카드와 같게 원본 → 썸네일 순서로(원본이 404 면 썸네일).
                let file = "imgfile_23887191128.jpg"
                Navigator.shared.present(DebugFullScreenPhoto(urls: [MealClient.fullURL(file), MealParser.thumbURL(file)].compactMap { $0 }))
            }
        }
    }

    /// `-penaltyDemo list|pin` — 상벌점 화면을 포털 없이 지어낸 기록(또는 본인확인 칸)으로. 시연·화면 확인용.
    static var penaltyDemo: String? { UserDefaults.standard.string(forKey: "penaltyDemo") }

    static func penaltySample(_ board: PenaltyBoard) -> PenaltyRecord {
        func row(_ y: String, _ g: Int, _ d: String, _ mp: String, _ code: String, _ p: Int, _ item: String, _ cont: String, carry: String = "N") -> [String: Any] {
            ["pm_year": y, "pm_grade": g, "pst_dt": d, "pht_mp": mp, "ph_cd": code, "pht_point": p, "pht_fw_gubun": carry,
             "ph_cd_name": item, "pht_cont": cont, "t_mem_name": "담당 선생님", "inputdate": "\(d) 10:00:00.0"]
        }
        let rows: [[String: Any]] = board == .school ? [
            row("2026", 2, "2026-11-12", "A", "PT01010200", 2, "상점활동 2", "체육대회 진행 도우미"),
            row("2026", 2, "2026-07-03", "M", "PT00000400", 1, "지각", "등교 지각"),
            row("2026", 2, "2026-03-03", "A", "PT01010200", 2, "상점활동 2", "입학식 도우미"),
            row("2026", 2, "2026-03-01", "M", "CARRY", 3, "전년도 이월", "학교 상벌점 전년도 이월", carry: "Y"),
            row("2025", 1, "2025-05-27", "M", "PT00000500", 2, "무단결과", "수업 무단 결과"),
            row("2025", 1, "2025-04-21", "M", "PT00000400", 1, "지각", "등교 지각"),
        ] : [
            row("2026", 2, "2026-10-19", "A", "SPT00000600", 1, "생활관활동 우수참여자 1", "호실 모의규정 우수"),
            row("2026", 2, "2026-07-13", "M", "SPT00201000", 1, "정리정돈 위반", "호실 정리 미흡"),
            row("2026", 2, "2026-06-29", "M", "SPT00201000", 1, "정리정돈 위반", "호실 정리 미흡"),
            row("2026", 2, "2026-03-14", "A", "SPT00000600", 1, "생활관활동 우수참여자 1", "층 대청소 참여"),
        ]
        return PenaltyAPI.parse(["result": "success", "pst_view_gubun": board == .school ? "A" : "C", "paging": ["result": rows]])
    }
}
#endif
