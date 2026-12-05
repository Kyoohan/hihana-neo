import XCTest
@testable import HiHanaEvo

/// 하나뉴스 목록·본문 읽기 — 학교 홈페이지에서 받아 둔 실제 페이지(Fixtures/hananews-*.html)로. 안드로이드 쪽 테스트와 같은 항목.
final class HanaNewsTests: XCTestCase {
    /// 테스트 묶음 자원으로 들어간 표본(XcodeGen 이 .html 을 자원으로 넣음), 없으면 소스 폴더에서 바로.
    private func fixture(_ name: String) throws -> String {
        if let url = Bundle(for: Self.self).url(forResource: name, withExtension: "html") {
            return try String(contentsOf: url, encoding: .utf8)
        }
        let url = URL(fileURLWithPath: #filePath).deletingLastPathComponent().appendingPathComponent("Fixtures/\(name).html")
        return try String(contentsOf: url, encoding: .utf8)
    }

    func testFirstPage() throws {
        let page = HanaNewsParser.parseList(try fixture("hananews-list"))
        XCTAssertEqual(page.items.count, 9)
        XCTAssertFalse(page.isLast)
        let first = try XCTUnwrap(page.items.first)
        XCTAssertEqual(first.id, 59845)
        XCTAssertEqual(first.title, "2026학년도 2학기 1인2기 발표회 개최")
        XCTAssertEqual(first.date, LocalDate(year: 2026, month: 12, day: 1))
        XCTAssertEqual(first.image?.absoluteString, "https://www.hana.hs.kr/data//edit/img/imgfile_01533591244.JPG")
        XCTAssertTrue(first.excerpt?.hasPrefix("2026학년도 2학기 1인2기 발표회") == true)
        // 요약 맨 앞의 &nbsp; 는 풀어서 잘라 냅니다.
        XCTAssertEqual(page.items[2].excerpt?.hasPrefix("2026학년도 하나고등학교 축제"), true)
        XCTAssertEqual(Set(page.items.map(\.id)).count, 9)
    }

    func testLastPageHasNoPhotosAndEnds() throws {
        let page = HanaNewsParser.parseList(try fixture("hananews-list-page76"))
        XCTAssertEqual(page.items.count, 4)
        XCTAssertTrue(page.isLast)
        for item in page.items {
            XCTAssertNil(item.image, "noImg.jpg 는 사진 없음")
            XCTAssertNil(item.excerpt, "빈 <p></p> 는 요약 없음")
        }
        XCTAssertEqual(page.items[0].id, 5633)
        // 제목 속 겹친 빈칸은 하나로.
        XCTAssertEqual(page.items[0].title, "영국 명문 ‘이튼칼리지’ 교장 하나고 방문")
        XCTAssertEqual(page.items[0].date, LocalDate(year: 2010, month: 4, day: 22))
    }

    func testDetailBlocks() throws {
        let post = try XCTUnwrap(HanaNewsParser.parseDetail(try fixture("hananews-detail"), id: 59845))
        XCTAssertEqual(post.title, "2026학년도 2학기 1인2기 발표회 개최")
        XCTAssertEqual(post.date, LocalDate(year: 2026, month: 12, day: 1))
        XCTAssertEqual(post.views, 706)
        guard case .text(let lead) = post.blocks.first else { return XCTFail("첫 덩이는 문단이어야 합니다") }
        XCTAssertTrue(lead.hasPrefix("2026학년도 2학기 1인2기 발표회 ‘겨울의 여백에 아로새길 하나의 설렘’이 개최되었습니다."))
        let images = post.blocks.compactMap { if case .image(let u) = $0 { return u } else { return nil } }
        XCTAssertGreaterThanOrEqual(images.count, 10)
        XCTAssertEqual(images.first?.absoluteString, "https://www.hana.hs.kr/data//edit/img/imgfile_01533591244.JPG")
        assertGapsMerged(post.blocks)
        // 사진만 든 문단(<p><img><br></p>)은 빈 줄을 만들지 않습니다 — 사진 사이에 빈 줄이 없음.
        for (a, b) in zip(post.blocks, post.blocks.dropFirst()) {
            if case .image = a, b == .gap { XCTFail("사진 뒤에 빈 줄") }
        }
    }

    func testEmptyParagraphsMergeAndTablesBecomeText() {
        let blocks = HanaNewsParser.blocks(
            "<p><br></p><p>첫 문단</p><p><br></p><p>&nbsp;</p><p><br></p><p>둘째 줄<br>셋째 &amp; 넷째</p>"
            + "<p><img src=\"/data/edit/img/a.jpg\"><br></p><table><tr><td>가</td><td>나</td></tr></table><p><br></p>")
        XCTAssertEqual(blocks, [
            .text("첫 문단"), .gap, .text("둘째 줄\n셋째 & 넷째"),
            .image(URL(string: "https://www.hana.hs.kr/data/edit/img/a.jpg")!), .text("가 나"),
        ])
        assertGapsMerged(blocks)
    }

    func testImageURLRules() {
        XCTAssertNil(HanaNewsParser.imageURL("/assets/images/noImg.jpg"))
        XCTAssertNil(HanaNewsParser.imageURL(""))
        XCTAssertEqual(HanaNewsParser.imageURL("/data//edit/img/b.png")?.absoluteString, "https://www.hana.hs.kr/data//edit/img/b.png")
        XCTAssertEqual(HanaNewsParser.imageURL("http://www.hana.hs.kr/c.jpg")?.absoluteString, "https://www.hana.hs.kr/c.jpg")
    }

    private func assertGapsMerged(_ blocks: [HanaNewsBlock], file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertNotEqual(blocks.first, .gap, "맨 앞 빈 줄", file: file, line: line)
        XCTAssertNotEqual(blocks.last, .gap, "맨 뒤 빈 줄", file: file, line: line)
        for (a, b) in zip(blocks, blocks.dropFirst()) where a == .gap && b == .gap {
            XCTFail("빈 줄이 이어짐", file: file, line: line)
        }
    }
}
