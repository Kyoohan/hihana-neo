import XCTest
@testable import HiHanaEvo

/// 포털 동기화가 넣은 위치 — 다음 동기화에 없으면 지우고(취소·반려), 그 사이 직접 고른 위치는 둡니다(2026-12-02 제보).
final class PlaceStoreTests: XCTestCase {
    // 오늘 데이터와 섞이지 않게 닷새 뒤(보관 범위 안)를 씁니다.
    private let day = LocalDate.today().adding(days: 5)
    private var a: PlanSlot { PlanSlot.allCases[0] }
    private var b: PlanSlot { PlanSlot.allCases[1] }

    override func tearDown() {
        PlaceStore.set(nil, slot: a, date: day)
        PlaceStore.set(nil, slot: b, date: day)
        PlaceStore.applyPortal([:], date: day, removeMissing: true)
    }

    func testCancelledSeatIsRemoved() {
        PlaceStore.applyPortal([a: .library(seat: "2-34"), b: .studyRoom(seat: "E 12")], date: day, removeMissing: true)
        XCTAssertEqual(PlaceStore.places(for: day)[a], .library(seat: "2-34"))
        // 도서관 신청을 취소해 포털에서 사라짐.
        PlaceStore.applyPortal([b: .studyRoom(seat: "E 12")], date: day, removeMissing: true)
        XCTAssertNotEqual(PlaceStore.places(for: day)[a], .library(seat: "2-34"))
        XCTAssertEqual(PlaceStore.places(for: day)[b], .studyRoom(seat: "E 12"))
    }

    func testManualChoiceIsKept() {
        PlaceStore.applyPortal([a: .library(seat: "2-34")], date: day, removeMissing: true)
        PlaceStore.set(.classroom("수학1"), slot: a, date: day)   // 사용자가 직접 바꿈
        PlaceStore.applyPortal([:], date: day, removeMissing: true)
        XCTAssertEqual(PlaceStore.places(for: day)[a], .classroom("수학1"))
    }

    func testPartialSyncDoesNotRemove() {
        PlaceStore.applyPortal([a: .classroom("물리")], date: day, removeMissing: true)
        // 교과교실 조회가 실패한 동기화 — 지우지 않습니다.
        PlaceStore.applyPortal([:], date: day, removeMissing: false)
        XCTAssertEqual(PlaceStore.places(for: day)[a], .classroom("물리"))
        // 다음 정상 동기화에서 정말 없으면 그때 지웁니다.
        PlaceStore.applyPortal([:], date: day, removeMissing: true)
        XCTAssertNotEqual(PlaceStore.places(for: day)[a], .classroom("물리"))
    }
}
