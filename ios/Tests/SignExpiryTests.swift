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
                       .found(Date(timeIntervalSinceReferenceDate: 787000000)))
    }

    func testReadsOwnRowByOriginalID() {
        XCTAssertEqual(SignExpiry.sideStoreExpiration(database: dbURL, bundleIDs: ["x.unknown", "com.skh.hihanaevo"]),
                       .found(Date(timeIntervalSinceReferenceDate: 787000000)))
    }

    func testMissingRowOrFile() {
        XCTAssertEqual(SignExpiry.sideStoreExpiration(database: dbURL, bundleIDs: ["com.other.app"]), .noRow)
        if case .found = SignExpiry.sideStoreExpiration(database: dbURL.appendingPathExtension("none"), bundleIDs: ["com.skh.hihanaevo"]) {
            XCTFail("없는 파일에서 값을 읽음")
        }
    }

    /// 새로 고친 만료일이 아직 WAL 에만 있을 때(SideStore 가 켜져 있어 본 파일로 합치지 않음) — 바로 읽기와 복사본 읽기 모두 새 값.
    /// 예전 `immutable=1` 물러나기는 여기서 옛 값(787000000)을 읽었습니다(2026-12-19 아이패드 제보).
    func testReadsRefreshStillInWAL() {
        var writer: OpaquePointer?
        XCTAssertEqual(sqlite3_open(dbURL.path, &writer), SQLITE_OK)
        defer { sqlite3_close(writer) }
        XCTAssertEqual(sqlite3_exec(writer, "PRAGMA wal_checkpoint(TRUNCATE); PRAGMA wal_autocheckpoint=0; UPDATE ZINSTALLEDAPP SET ZEXPIRATIONDATE = 788000000.0 WHERE Z_PK = 2;", nil, nil, nil), SQLITE_OK)
        let wal = (try? FileManager.default.attributesOfItem(atPath: dbURL.path + "-wal")[.size] as? Int) ?? 0
        XCTAssertGreaterThan(wal, 0, "새 값이 WAL 에 있어야 함")
        let fresh = SignExpiry.Lookup.found(Date(timeIntervalSinceReferenceDate: 788000000))
        XCTAssertEqual(SignExpiry.sideStoreExpiration(database: dbURL, bundleIDs: ["com.skh.hihanaevo"]), fresh)
        XCTAssertEqual(SignExpiry.queryCopy(of: dbURL, bundleIDs: ["com.skh.hihanaevo"]), fresh)
    }

    /// 아이패드(SideStore 0.7.0-20260911)에서 꺼낸 `widget_data.json` 그대로(이름만 줄임) — 원래 앱 ID 로 찾고, 숫자는 2001년 기준 초.
    func testWidgetSnapshot() {
        let json = """
        {"allApps":[{"expirationDate":819791884,"name":"HiHana Evo","bundleIdentifier":"com.skh.hihanaevo","refreshedDate":819187084},
        {"expirationDate":819845641,"name":"IRIS","bundleIdentifier":"com.iris.app","refreshedDate":819240845.181456}],
        "activeApps":[{"expirationDate":819791884,"name":"HiHana Evo","bundleIdentifier":"com.skh.hihanaevo","refreshedDate":819187084}],
        "lastUpdated":819240845.192298}
        """
        let ids = ["com.skh.hihanaevo.2BB6TY2WDN", "com.skh.hihanaevo"]
        XCTAssertEqual(SignExpiry.widgetExpiration(Data(json.utf8), bundleIDs: ids), Date(timeIntervalSinceReferenceDate: 819791884))
        XCTAssertNil(SignExpiry.widgetExpiration(Data(json.utf8), bundleIDs: ["com.other.app"]))
        XCTAssertNil(SignExpiry.widgetExpiration(Data("[]".utf8), bundleIDs: ids))
        // 날짜 형식이 바뀌어 엉뚱한 숫자가 오면 버립니다.
        XCTAssertNil(SignExpiry.widgetExpiration(Data(#"{"allApps":[{"bundleIdentifier":"com.skh.hihanaevo","expirationDate":1798099084000}]}"#.utf8), bundleIDs: ids))
    }

    /// 파일 이름 — 9월판 SideStore 는 `AltStore.sqlite`(16.4 까지 `SideStore.sqlite` 만 찾아 한 번도 못 읽음), 12월 소스는 `SideStore.sqlite`.
    func testDatabaseNames() {
        XCTAssertEqual(SignExpiry.databaseNames, ["AltStore.sqlite", "SideStore.sqlite"])
    }

    /// SideStore 값이 있으면 그것, 없으면 앱 안 값 — 단 그 값이 이미 지났으면(새로 고친 것) 모름.
    func testResolve() {
        let now = Date(timeIntervalSinceReferenceDate: 1000)
        let later = now.addingTimeInterval(3600), earlier = now.addingTimeInterval(-3600)
        XCTAssertEqual(SignExpiry.resolve(sideStore: later, profile: earlier, now: now), later)
        // 마지막 새로 고침 뒤에 다시 설치했으면 앱 안 프로필이 더 늦습니다 — 늦은 쪽까지 열립니다.
        XCTAssertEqual(SignExpiry.resolve(sideStore: earlier, profile: later, now: now), later)
        XCTAssertEqual(SignExpiry.resolve(sideStore: later, profile: nil, now: now), later)
        XCTAssertEqual(SignExpiry.resolve(sideStore: nil, profile: later, now: now), later)
        XCTAssertNil(SignExpiry.resolve(sideStore: nil, profile: earlier, now: now))
        XCTAssertNil(SignExpiry.resolve(sideStore: nil, profile: nil, now: now))
    }
}
