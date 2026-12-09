import XCTest
import SQLite3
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

/// SideStore 데이터베이스에서 정확한 만료일 읽기(2026-12-09) — 새로 고침은 앱 안 프로필을 바꾸지 않아서.
final class SignExpirySideStoreTests: XCTestCase {
    private var dbURL: URL!

    /// SideStore(Core Data)와 같은 모양의 표 — 실제로 쓰는 칸만.
    override func setUpWithError() throws {
        dbURL = FileManager.default.temporaryDirectory.appendingPathComponent("SideStore-\(UUID().uuidString).sqlite")
        var db: OpaquePointer?
        XCTAssertEqual(sqlite3_open(dbURL.path, &db), SQLITE_OK)
        defer { sqlite3_close(db) }
        let sql = """
        PRAGMA journal_mode=WAL;
        CREATE TABLE ZINSTALLEDAPP (Z_PK INTEGER PRIMARY KEY, ZBUNDLEIDENTIFIER VARCHAR, ZRESIGNEDBUNDLEIDENTIFIER VARCHAR, ZEXPIRATIONDATE TIMESTAMP);
        INSERT INTO ZINSTALLEDAPP VALUES (1, 'com.SideStore.SideStore', 'com.SideStore.SideStore.ABCDE12345', 100.0);
        INSERT INTO ZINSTALLEDAPP VALUES (2, 'com.skh.hihanaevo', 'com.skh.hihanaevo.ABCDE12345', 787000000.0);
        """
        XCTAssertEqual(sqlite3_exec(db, sql, nil, nil, nil), SQLITE_OK)
    }

    override func tearDownWithError() throws {
        for suffix in ["", "-wal", "-shm"] { try? FileManager.default.removeItem(atPath: dbURL.path + suffix) }
    }

    func testReadsOwnRowByResignedID() {
        XCTAssertEqual(SignExpiry.sideStoreExpiration(database: dbURL, bundleIDs: ["com.skh.hihanaevo.ABCDE12345"]),
                       Date(timeIntervalSinceReferenceDate: 787000000))
    }

    func testReadsOwnRowByOriginalID() {
        XCTAssertEqual(SignExpiry.sideStoreExpiration(database: dbURL, bundleIDs: ["x.unknown", "com.skh.hihanaevo"]),
                       Date(timeIntervalSinceReferenceDate: 787000000))
    }

    func testMissingRowOrFile() {
        XCTAssertNil(SignExpiry.sideStoreExpiration(database: dbURL, bundleIDs: ["com.other.app"]))
        XCTAssertNil(SignExpiry.sideStoreExpiration(database: dbURL.appendingPathExtension("none"), bundleIDs: ["com.skh.hihanaevo"]))
    }

    /// SideStore 값이 있으면 그것, 없으면 앱 안 값 — 단 그 값이 이미 지났으면(새로 고친 것) 모름.
    func testResolve() {
        let now = Date(timeIntervalSinceReferenceDate: 1000)
        let later = now.addingTimeInterval(3600), earlier = now.addingTimeInterval(-3600)
        XCTAssertEqual(SignExpiry.resolve(sideStore: later, profile: earlier, now: now), later)
        XCTAssertEqual(SignExpiry.resolve(sideStore: nil, profile: later, now: now), later)
        XCTAssertNil(SignExpiry.resolve(sideStore: nil, profile: earlier, now: now))
        XCTAssertNil(SignExpiry.resolve(sideStore: nil, profile: nil, now: now))
    }
}
