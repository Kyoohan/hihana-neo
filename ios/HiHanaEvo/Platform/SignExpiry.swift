import Foundation
import SQLite3
import UIKit
import UserNotifications

/// 사이드로딩 서명 만료 알림 (2026-12-03).
///
/// 무료 Apple ID 로 SideStore 가 서명한 앱은 7일 뒤 만료돼 열리지 않습니다. 만료 시각은 두 곳에서 읽습니다.
/// 1. SideStore 데이터베이스(정확한 값, 2026-12-09) — SideStore 는 '새로 고침' 때 앱을 다시 서명하지 않고 기기에 새 프로필만
///    설치합니다(SideStore `RefreshAppOperation`). 그래서 앱 안의 `embedded.mobileprovision` 은 처음 설치 때 것이 그대로 남아,
///    새로 고친 뒤에도 옛 만료일(사용자 제보: SideStore 6일, 앱 3일)을 보였습니다. SideStore 는 앱마다 진짜 만료일을 자기 App Group
///    (`group.com.SideStore.SideStore.<팀ID>`)의 `Database/SideStore.sqlite` 에 두므로(SideStore 위젯이 읽는 곳), 우리 앱 권한에
///    `group.com.SideStore.SideStore` 를 넣어 같은 폴더를 받고 그 한 줄만 읽기 전용으로 읽습니다. SideStore 는 다른 앱 그룹 이름 뒤에
///    팀 ID 를 붙여 등록하므로(`FetchProvisioningProfilesOperation.adjustedGroupIdentifier`) 이름이 SideStore 자신의 것과 같아집니다.
/// 2. 앱 안 프로비저닝 파일 — 데이터베이스를 못 읽을 때(iloader 로 직접 설치, SideStore 가 구조를 바꿈 등). 새로 고침 뒤엔 실제 만료가
///    이보다 늦을 뿐 이르지는 않으므로, 이 시각이 이미 지났는데 앱이 열렸다면 새로 고친 것 — 모르는 값이니 아무것도 보이지 않습니다.
/// 앱을 열 때와 앞으로 돌아올 때마다 다시 읽어(SideStore 의 새로 고침은 우리 앱을 끄지 않음) 만료 하루 전 저녁 9시와 당일 아침 7시(서울)에
/// 로컬 알림을 걸어 둡니다 — 서버·푸시 없이. Xcode·시뮬레이터 설치처럼 둘 다 없으면 아무것도 하지 않습니다(디버그는 `-signExpiryIn <시간>`).
enum SignExpiry {
    private static let idPrefix = "sign-expiry-"
    private static let seoul = TimeZone(identifier: "Asia/Seoul")!
    /// SideStore 의 원래 App Group — 설치된 SideStore 는 여기에 ".<팀ID>" 가 붙은 이름을 씁니다(iloader `sideloader.rs`).
    static let sideStoreGroupBase = "group.com.SideStore.SideStore"

    /// 서명 만료 시각 — 없거나 알 수 없으면 nil. 앱을 열 때·돌아올 때 `reload()` 로 다시 읽습니다.
    private(set) static var expiration: Date? = load()

    /// 다시 읽기 — 메인 스레드에서(읽는 건 몇 ms).
    static func reload() { expiration = load() }

    private static func load(now: Date = Date()) -> Date? {
        #if DEBUG
        if let i = CommandLine.arguments.firstIndex(of: "-signExpiryIn"), i + 1 < CommandLine.arguments.count,
           let hours = Double(CommandLine.arguments[i + 1]) {
            return Date().addingTimeInterval(hours * 3600)
        }
        #endif
        let profile = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision")
            .flatMap { try? Data(contentsOf: $0) }.flatMap(profileInfo)
        let fromSideStore = sideStoreDatabaseURLs(team: profile?.team).lazy
            .compactMap { sideStoreExpiration(database: $0, bundleIDs: ownBundleIDs) }.first
        return resolve(sideStore: fromSideStore, profile: profile?.expiration, now: now)
    }

    /// 어느 값을 믿을지 — SideStore 값이 있으면 그것, 없으면 앱 안 파일 값(이미 지났으면 새로 고친 것이라 nil).
    static func resolve(sideStore: Date?, profile: Date?, now: Date) -> Date? {
        if let sideStore { return sideStore }
        guard let profile, profile > now else { return nil }
        return profile
    }

    /// SideStore 데이터베이스 후보 — 다시 서명할 때 Info.plist `ALTAppGroups` 에 적힌 이름, 그다음 프로필의 팀 ID 로 만든 이름.
    private static func sideStoreDatabaseURLs(team: String?) -> [URL] {
        var groups = (Bundle.main.object(forInfoDictionaryKey: "ALTAppGroups") as? [String] ?? []).filter { $0.hasPrefix(sideStoreGroupBase) }
        if let team { groups.append("\(sideStoreGroupBase).\(team)") }
        var seen = Set<String>()
        return groups.filter { seen.insert($0).inserted }.compactMap {
            FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: $0)?
                .appendingPathComponent("Database/SideStore.sqlite")
        }.filter { FileManager.default.fileExists(atPath: $0.path) }
    }

    /// 이 앱이 SideStore 에 적혀 있을 이름 — 다시 서명된 ID(팀 ID 가 붙은 지금 ID)와 원래 ID.
    private static var ownBundleIDs: [String] {
        let resigned = Bundle.main.bundleIdentifier ?? ""
        let original = (Bundle.main.object(forInfoDictionaryKey: "ALTBundleIdentifier") as? String)
            ?? String(SharedContainer.baseGroupID.dropFirst("group.".count))
        return [resigned, original].filter { !$0.isEmpty }
    }

    /// SideStore 데이터베이스(Core Data)에서 이 앱의 만료일 — 읽기 전용, 한 줄만. 표·칸 이름은 Core Data 규칙(엔터티 InstalledApp →
    /// ZINSTALLEDAPP, expirationDate → ZEXPIRATIONDATE, 2001-01-01 기준 초). 열거나 읽지 못하면 nil(파일 값으로 물러남).
    static func sideStoreExpiration(database url: URL, bundleIDs: [String]) -> Date? {
        guard !bundleIDs.isEmpty else { return nil }
        // 보통은 읽기 전용으로. SideStore 가 꺼져 있어 공유 메모리 파일이 없으면 열리지 않을 수 있어 그때는 immutable 로 한 번 더.
        let encoded = url.path.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? url.path
        for uri in ["file:\(encoded)?mode=ro", "file:\(encoded)?immutable=1"] {
            var db: OpaquePointer?
            guard sqlite3_open_v2(uri, &db, SQLITE_OPEN_READONLY | SQLITE_OPEN_URI, nil) == SQLITE_OK else { sqlite3_close(db); continue }
            defer { sqlite3_close(db) }
            sqlite3_busy_timeout(db, 300)
            let marks = bundleIDs.map { _ in "?" }.joined(separator: ",")
            let sql = "SELECT ZEXPIRATIONDATE FROM ZINSTALLEDAPP WHERE ZRESIGNEDBUNDLEIDENTIFIER IN (\(marks)) OR ZBUNDLEIDENTIFIER IN (\(marks)) ORDER BY ZEXPIRATIONDATE DESC LIMIT 1"
            var stmt: OpaquePointer?
            guard sqlite3_prepare_v2(db, sql, -1, &stmt, nil) == SQLITE_OK else { sqlite3_finalize(stmt); continue }
            defer { sqlite3_finalize(stmt) }
            let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)
            for (i, id) in (bundleIDs + bundleIDs).enumerated() { sqlite3_bind_text(stmt, Int32(i + 1), id, -1, transient) }
            switch sqlite3_step(stmt) {
            case SQLITE_ROW:
                guard sqlite3_column_type(stmt, 0) != SQLITE_NULL else { return nil }
                return Date(timeIntervalSinceReferenceDate: sqlite3_column_double(stmt, 0))
            case SQLITE_DONE: return nil   // 열렸는데 이 앱 줄이 없음 — SideStore 로 깐 앱이 아님.
            default: continue
            }
        }
        return nil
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
