import XCTest
@testable import HiHanaEvo

/// 사이드로딩 서명 만료 알림(2026-12-03) — 프로비저닝 파일 읽기와 알릴 시각.
final class SignExpiryTests: XCTestCase {
    private let seoul = TimeZone(identifier: "Asia/Seoul")!

    private func kst(_ y: Int, _ mo: Int, _ d: Int, _ h: Int, _ mi: Int = 0) -> Date {
        var c = DateComponents(); c.year = y; c.month = mo; c.day = d; c.hour = h; c.minute = mi
        var cal = Calendar(identifier: .gregorian); cal.timeZone = seoul
        return cal.date(from: c)!
    }

    /// 서명 바이트 사이에 끼인 XML plist 에서 ExpirationDate 만 꺼냅니다.
    func testParseProvisioningProfile() {
        let xml = """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
        <plist version="1.0"><dict>
        <key>AppIDName</key><string>HiHana Evo</string>
        <key>ExpirationDate</key><date>2026-12-09T06:12:00Z</date>
        </dict></plist>
        """
        var data = Data([0x30, 0x82, 0x01, 0x00, 0xFF, 0x00])
        data.append(Data(xml.utf8))
        data.append(Data([0xA0, 0x82, 0x00, 0x10, 0x00]))
        XCTAssertEqual(SignExpiry.parse(data), kst(2026, 12, 9, 15, 12))
        XCTAssertNil(SignExpiry.parse(Data("no plist here".utf8)))
    }

    /// 보통: 전날 21:00 과 당일 07:00 두 번.
    func testFireDatesBoth() {
        let d = SignExpiry.fireDates(expiration: kst(2026, 12, 9, 15, 12), now: kst(2026, 12, 3, 12))
        XCTAssertEqual(d.map(\.date), [kst(2026, 12, 8, 21), kst(2026, 12, 9, 7)])
        XCTAssertEqual(d.map(\.sameDay), [false, true])
    }

    /// 새벽에 만료되면 당일 07:00 은 이미 늦으므로 전날 저녁만.
    func testFireDatesEarlyMorningExpiry() {
        let d = SignExpiry.fireDates(expiration: kst(2026, 12, 9, 3), now: kst(2026, 12, 3, 12))
        XCTAssertEqual(d.map(\.date), [kst(2026, 12, 8, 21)])
    }

    /// 전날 저녁이 이미 지났으면 당일 아침만.
    func testFireDatesAfterEvening() {
        let d = SignExpiry.fireDates(expiration: kst(2026, 12, 9, 15), now: kst(2026, 12, 8, 22))
        XCTAssertEqual(d.map(\.date), [kst(2026, 12, 9, 7)])
    }
}
