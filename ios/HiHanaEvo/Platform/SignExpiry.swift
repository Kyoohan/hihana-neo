import Foundation
import SQLite3
import UIKit
import UserNotifications

/// 사이드로딩 서명 만료 알림 (2026-12-03).
///
/// 무료 Apple ID 로 SideStore 가 서명한 앱은 7일 뒤 만료돼 열리지 않습니다. 만료 시각은 두 곳에서 읽습니다.
/// 1. SideStore 기록(2026-12-09) — SideStore 는 '새로 고침' 때 앱을 다시 서명하지 않고 기기에 새 프로필만 설치합니다(SideStore
///    `RefreshAppOperation`). 그래서 앱 안의 `embedded.mobileprovision` 은 처음 설치 때 것이 그대로 남아, 새로 고친 뒤에도 옛
///    만료일(사용자 제보: SideStore 6일, 앱 3일)을 보였습니다. SideStore 는 앱마다 진짜 만료일을 자기 App Group
///    (`group.com.SideStore.SideStore.<팀ID>`)에 두 군데 적습니다 — Core Data 데이터베이스(`Database/AltStore.sqlite`, 12월 이후
///    판은 `SideStore.sqlite`)와 SideStore 위젯이 읽는 `widget_data.json`. 우리 앱 권한에 `group.com.SideStore.SideStore` 를 넣어
///    같은 폴더를 받고 읽기만 합니다. SideStore 는 다른 앱 그룹 이름 뒤에 팀 ID 를 붙여 등록하므로
///    (`FetchProvisioningProfilesOperation.adjustedGroupIdentifier`) 이름이 SideStore 자신의 것과 같아집니다.
///    ※ 2026-12-19 아이패드(SideStore 0.7.0-20260911)에 USB 로 진단 빌드를 올려 확인: 파일 이름이 `AltStore.sqlite` 라서
///    `SideStore.sqlite` 만 찾던 16.4 까지는 한 번도 읽지 못하고 늘 설치 때 값을 보였습니다. 진짜 파일을 읽기 전용으로 열면
///    SideStore 로그의 프로필 만료(12/24 16:58)와 초 단위로 같았고, `immutable=1` 로 열면 8일 전 값이 나왔습니다(WAL 2.1MB).
/// 2. 앱 안 프로비저닝 파일 — 지금 깔린 바이너리의 프로필. SideStore 기록을 못 읽을 때(iloader 로 직접 설치 등) 쓰고, 읽었더라도 이쪽이
///    더 늦으면(마지막 새로 고침 뒤에 다시 설치) 이쪽을 씁니다 — 두 프로필 모두 유효하므로 늦은 쪽까지 앱이 열립니다. SideStore
///    기록 없이 이 시각이 이미 지났는데 앱이 열렸다면 새로 고친 것 — 모르는 값이니 아무것도 보이지 않습니다.
/// 앱을 열 때와 앞으로 돌아올 때마다 다시 읽어(SideStore 의 새로 고침은 우리 앱을 끄지 않음) 만료 하루 전 저녁 9시와 당일 아침 7시(서울)에
/// 로컬 알림을 걸어 둡니다 — 서버·푸시 없이. Xcode·시뮬레이터 설치처럼 둘 다 없으면 아무것도 하지 않습니다(디버그는 `-signExpiryIn <시간>`).
enum SignExpiry {
    private static let idPrefix = "sign-expiry-"
    private static let seoul = TimeZone(identifier: "Asia/Seoul")!
    /// SideStore 의 원래 App Group — 설치된 SideStore 는 여기에 ".<팀ID>" 가 붙은 이름을 씁니다(iloader `sideloader.rs`).
    static let sideStoreGroupBase = "group.com.SideStore.SideStore"

    /// 서명 만료 시각 — 없거나 알 수 없으면 nil. 앱을 열 때·돌아올 때 `reload()` 로 다시 읽습니다.
    private(set) static var expiration: Date? = load()
    /// 위 값을 어디서 읽었는지 — 정보 화면에 SideStore 기록을 못 읽었다고 알릴 때 씁니다(2026-12-19).
    private(set) static var fromSideStore = false

    /// 다시 읽기 — 메인 스레드에서(읽는 건 몇 ms, 복사로 물러나도 SideStore 데이터베이스는 수백 KB).
    static func reload() { expiration = load() }

    /// SideStore 데이터베이스에서 읽은 결과.
    enum Lookup: Equatable {
        case found(Date)
        /// 열렸는데 이 앱 줄이 없음 — SideStore 로 깐 앱이 아님.
        case noRow
        case failed(String)
    }

    private static func load(now: Date = Date()) -> Date? {
        #if DEBUG
        if let i = CommandLine.arguments.firstIndex(of: "-signExpiryIn"), i + 1 < CommandLine.arguments.count,
           let hours = Double(CommandLine.arguments[i + 1]) {
            return Date().addingTimeInterval(hours * 3600)
        }
        #endif
        let profile = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision")
            .flatMap { try? Data(contentsOf: $0) }.flatMap(profileInfo)
        let roots = sideStoreContainers(team: profile?.team)
        var notes = ["팀 \(profile?.team ?? "-") · 설치 파일 만료 \(profile?.expiration.map { "\($0)" } ?? "-")",
                     "SideStore 공유 폴더 \(roots.count)곳"]
        // 읽히는 곳은 모두 읽어 가장 늦은 값 — 만료일은 새로 고칠 때마다 뒤로만 가므로, 옛 이름 파일이 남아 있어도 최신 값이 이깁니다.
        var found: [Date] = []
        for root in roots {
            for name in databaseNames {
                let url = root.appendingPathComponent("Database/\(name)")
                guard FileManager.default.fileExists(atPath: url.path) else { notes.append("\(name): 없음"); continue }
                let r = sideStoreExpiration(database: url, bundleIDs: ownBundleIDs)
                notes.append("\(name): \(r)")
                if case .found(let d) = r { found.append(d) }
            }
            let widget = (try? Data(contentsOf: root.appendingPathComponent(widgetSnapshotName))).flatMap { widgetExpiration($0, bundleIDs: ownBundleIDs) }
            notes.append("\(widgetSnapshotName): \(widget.map { "\($0)" } ?? "없음")")
            if let widget { found.append(widget) }
        }
        fromSideStore = !found.isEmpty
        let result = resolve(sideStore: found.max(), profile: profile?.expiration, now: now)
        notes.append("결과 \(result.map { "\($0)" } ?? "없음") · SideStore 기록 \(fromSideStore ? "읽음" : "못 읽음")")
        writeDiagnostics(notes, now: now)
        return result
    }

    /// 무엇을 읽었는지 앱 캐시 폴더에 한 장 — 아이패드처럼 기기에서만 생기는 문제를 USB 로 확인할 때 봅니다(개인 정보 없음).
    private static func writeDiagnostics(_ lines: [String], now: Date) {
        guard let dir = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first else { return }
        try? (["\(now)"] + lines).joined(separator: "\n").write(to: dir.appendingPathComponent("sign-expiry.txt"), atomically: true, encoding: .utf8)
    }

    /// 어느 값을 믿을지 — SideStore 기록과 앱 안 파일 중 늦은 쪽(둘 다 이 앱에 유효한 프로필). SideStore 기록이 없으면 앱 안 파일 값,
    /// 그것도 이미 지났으면(새로 고친 것인데 기록을 못 읽음) nil.
    static func resolve(sideStore: Date?, profile: Date?, now: Date) -> Date? {
        if let sideStore { return max(sideStore, profile ?? sideStore) }
        guard let profile, profile > now else { return nil }
        return profile
    }

    /// SideStore 데이터베이스 파일 이름 — 9월판(0.7.0-20260911)까지는 AltStore 때 이름 그대로 `AltStore.sqlite`, 12월 소스부터
    /// `SideStore.sqlite`(`AppConstants.Database`, 옛 이름은 legacy). 둘 다 봅니다.
    static let databaseNames = ["AltStore.sqlite", "SideStore.sqlite"]
    /// SideStore 위젯이 읽는 앱 목록(`WidgetDataManager`) — 설치·새로 고침이 끝날 때마다 다시 씁니다.
    static let widgetSnapshotName = "widget_data.json"

    /// SideStore 공유 폴더 후보 — 다시 서명할 때 Info.plist `ALTAppGroups` 에 적힌 이름, 그다음 프로필의 팀 ID 로 만든 이름.
    private static func sideStoreContainers(team: String?) -> [URL] {
        var groups = (Bundle.main.object(forInfoDictionaryKey: "ALTAppGroups") as? [String] ?? []).filter { $0.hasPrefix(sideStoreGroupBase) }
        if let team { groups.append("\(sideStoreGroupBase).\(team)") }
        var seen = Set<String>()
        return groups.filter { seen.insert($0).inserted }
            .compactMap { FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: $0) }
    }

    /// `widget_data.json` 에서 이 앱의 만료일 — `allApps`·`activeApps` 의 `bundleIdentifier`(원래 ID)와 `expirationDate`
    /// (JSONEncoder 기본값: 2001-01-01 기준 초). 2020~2050년 밖의 숫자는 형식이 바뀐 것으로 보고 버립니다.
    static func widgetExpiration(_ data: Data, bundleIDs: [String]) -> Date? {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
        let apps = ["allApps", "activeApps"].flatMap { root[$0] as? [[String: Any]] ?? [] }
        return apps.filter { bundleIDs.contains($0["bundleIdentifier"] as? String ?? "") }
            .compactMap { ($0["expirationDate"] as? NSNumber)?.doubleValue }
            .filter { $0 > 599_616_000 && $0 < 1_546_300_800 }
            .max().map { Date(timeIntervalSinceReferenceDate: $0) }
    }

    /// 이 앱이 SideStore 에 적혀 있을 이름 — 다시 서명된 ID(팀 ID 가 붙은 지금 ID)와 원래 ID.
    private static var ownBundleIDs: [String] {
        let resigned = Bundle.main.bundleIdentifier ?? ""
        let original = (Bundle.main.object(forInfoDictionaryKey: "ALTBundleIdentifier") as? String)
            ?? String(SharedContainer.baseGroupID.dropFirst("group.".count))
        return [resigned, original].filter { !$0.isEmpty }
    }

    /// SideStore 데이터베이스(Core Data)에서 이 앱의 만료일 — 읽기 전용, 한 줄만. 표·칸 이름은 Core Data 규칙(엔터티 InstalledApp →
    /// ZINSTALLEDAPP, expirationDate → ZEXPIRATIONDATE, 2001-01-01 기준 초).
    ///
    /// Core Data 는 WAL 방식이라 SideStore 가 새로 고친 직후의 만료일은 `SideStore.sqlite-wal` 에만 있고 본 파일엔 옛 값이 남습니다.
    /// 예전엔 읽기 전용으로 못 열면 `immutable=1` 로 다시 열었는데, 그 방식은 WAL 을 보지 않아 새로 고치기 전 만료일을 읽었습니다
    /// (2026-12-19 아이패드 제보 '새로 고쳐도 그대로'를 맥에서 재현). 이제는 그 대신 본 파일과 WAL 을 임시 폴더로 복사해 엽니다 —
    /// SideStore 파일엔 쓰지 않고, 복사본에선 SQLite 가 WAL 을 합쳐 최신 값을 읽습니다.
    static func sideStoreExpiration(database url: URL, bundleIDs: [String]) -> Lookup {
        guard !bundleIDs.isEmpty else { return .failed("앱 ID 없음") }
        let encoded = url.path.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? url.path
        let direct = query(uri: "file:\(encoded)?mode=ro", flags: SQLITE_OPEN_READONLY | SQLITE_OPEN_URI, bundleIDs: bundleIDs)
        if case .failed(let why) = direct {
            let copied = queryCopy(of: url, bundleIDs: bundleIDs)
            if case .failed(let why2) = copied { return .failed("바로 열기 \(why) / 복사본 \(why2)") }
            return copied
        }
        return direct
    }

    /// 본 파일과 WAL 을 임시 폴더로 복사해 읽습니다(공유 메모리 파일은 SQLite 가 복사본 옆에 새로 만듭니다).
    static func queryCopy(of url: URL, bundleIDs: [String]) -> Lookup {
        let fm = FileManager.default
        let dir = fm.temporaryDirectory.appendingPathComponent("sidestore-db-\(UUID().uuidString)", isDirectory: true)
        defer { try? fm.removeItem(at: dir) }
        do {
            try fm.createDirectory(at: dir, withIntermediateDirectories: true)
            let copy = dir.appendingPathComponent(url.lastPathComponent)
            try fm.copyItem(at: url, to: copy)
            let wal = URL(fileURLWithPath: url.path + "-wal")
            if fm.fileExists(atPath: wal.path) { try fm.copyItem(at: wal, to: URL(fileURLWithPath: copy.path + "-wal")) }
            return query(uri: copy.path, flags: SQLITE_OPEN_READWRITE, bundleIDs: bundleIDs)
        } catch {
            return .failed("복사 실패 \((error as NSError).code)")
        }
    }

    private static func query(uri: String, flags: Int32, bundleIDs: [String]) -> Lookup {
        var db: OpaquePointer?
        let opened = sqlite3_open_v2(uri, &db, flags, nil)
        defer { sqlite3_close(db) }
        guard opened == SQLITE_OK else { return .failed("열기 \(opened)") }
        sqlite3_busy_timeout(db, 300)
        let marks = bundleIDs.map { _ in "?" }.joined(separator: ",")
        let sql = "SELECT ZEXPIRATIONDATE FROM ZINSTALLEDAPP WHERE ZRESIGNEDBUNDLEIDENTIFIER IN (\(marks)) OR ZBUNDLEIDENTIFIER IN (\(marks)) ORDER BY ZEXPIRATIONDATE DESC LIMIT 1"
        var stmt: OpaquePointer?
        let prepared = sqlite3_prepare_v2(db, sql, -1, &stmt, nil)
        defer { sqlite3_finalize(stmt) }
        guard prepared == SQLITE_OK else { return .failed("준비 \(prepared)") }
        let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)
        for (i, id) in (bundleIDs + bundleIDs).enumerated() { sqlite3_bind_text(stmt, Int32(i + 1), id, -1, transient) }
        switch sqlite3_step(stmt) {
        case SQLITE_ROW:
            guard sqlite3_column_type(stmt, 0) != SQLITE_NULL else { return .noRow }
            return .found(Date(timeIntervalSinceReferenceDate: sqlite3_column_double(stmt, 0)))
        case SQLITE_DONE: return .noRow
        case let code: return .failed("읽기 \(code)")
        }
    }

    /// 프로비저닝 파일(서명된 CMS 안의 XML plist)에서 ExpirationDate — 서명 검증 없이 plist 부분만 잘라 읽습니다.
    static func parse(_ data: Data) -> Date? { profileInfo(data)?.expiration }

    /// 프로비저닝 파일의 만료 시각과 팀 ID(SideStore App Group 이름을 만들 때 씀).
    static func profileInfo(_ data: Data) -> (expiration: Date?, team: String?)? {
        guard let start = data.range(of: Data("<?xml".utf8)),
              let end = data.range(of: Data("</plist>".utf8), in: start.lowerBound..<data.endIndex) else { return nil }
        let plist = data.subdata(in: start.lowerBound..<end.upperBound)
        guard let dict = try? PropertyListSerialization.propertyList(from: plist, format: nil) as? [String: Any] else { return nil }
        return (dict["ExpirationDate"] as? Date, (dict["TeamIdentifier"] as? [String])?.first)
    }

    /// 남은 날 — 정보 화면 표시용(올림 없이 하루 단위, 오늘 만료면 0).
    static func daysLeft(now: Date = Date()) -> Int? {
        guard let e = expiration else { return nil }
        var cal = Calendar(identifier: .gregorian); cal.timeZone = seoul
        return cal.dateComponents([.day], from: cal.startOfDay(for: now), to: cal.startOfDay(for: e)).day
    }

    /// 알릴 시각 — 만료 하루 전 21:00, 당일 07:00(서울). 이미 지났거나 만료 뒤인 것은 뺍니다.
    static func fireDates(expiration e: Date, now: Date = Date()) -> [(id: String, date: Date, sameDay: Bool)] {
        var cal = Calendar(identifier: .gregorian); cal.timeZone = seoul
        let day = cal.startOfDay(for: e)
        var out: [(String, Date, Bool)] = []
        if let prev = cal.date(byAdding: .day, value: -1, to: day), let eve = cal.date(bySettingHour: 21, minute: 0, second: 0, of: prev) {
            out.append(("eve", eve, false))
        }
        if let morning = cal.date(bySettingHour: 7, minute: 0, second: 0, of: day) { out.append(("morning", morning, true)) }
        return out.filter { $0.1 > now && $0.1 < e }.map { (id: $0.0, date: $0.1, sameDay: $0.2) }
    }

    /// 앱을 열 때·돌아올 때마다 — 옛 예약을 지우고 지금 만료 시각으로 다시 겁니다. 알림 권한이 없으면 걸어도 뜨지 않을 뿐 해는 없습니다.
    /// 만료 시각도 여기서 다시 읽습니다 — SideStore 에서 새로 고치고 돌아오면 바뀌어 있습니다.
    static func schedule() {
        reload()
        let expiration = expiration
        let center = UNUserNotificationCenter.current()
        center.getPendingNotificationRequests { pending in
            center.removePendingNotificationRequests(withIdentifiers: pending.map(\.identifier).filter { $0.hasPrefix(idPrefix) })
            guard let e = expiration else { return }
            let name = Bundle.main.object(forInfoDictionaryKey: "CFBundleDisplayName") as? String ?? "HiHana Evo"
            let f = DateFormatter()
            f.locale = Locale(identifier: "ko_KR"); f.timeZone = seoul; f.dateFormat = "a h:mm"
            let at = f.string(from: e)
            var cal = Calendar(identifier: .gregorian); cal.timeZone = seoul
            for item in fireDates(expiration: e) {
                let content = UNMutableNotificationContent()
                content.title = "\(name) 서명 만료 \(item.sameDay ? "오늘" : "내일")"
                content.body = "\(item.sameDay ? "오늘" : "내일") \(at)에 만료돼 앱이 열리지 않게 됩니다. 눌러서 SideStore에서 새로 고침해 주세요."
                content.sound = .default
                content.userInfo = ["open": "sidestore"]
                let comps = cal.dateComponents([.year, .month, .day, .hour, .minute], from: item.date)
                let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
                center.add(UNNotificationRequest(identifier: idPrefix + item.id, content: content, trigger: trigger))
            }
        }
    }

    /// 알림을 눌렀을 때 — SideStore 를 엽니다(설치돼 있지 않으면 아무 일 없음).
    @MainActor static func openSideStore() {
        guard let url = URL(string: "sidestore://") else { return }
        UIApplication.shared.open(url)
    }
}
