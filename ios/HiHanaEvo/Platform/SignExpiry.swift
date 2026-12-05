import Foundation
import UIKit
import UserNotifications

/// 사이드로딩 서명 만료 알림 (2026-12-03).
///
/// 무료 Apple ID 로 SideStore 가 다시 서명한 앱은 7일 뒤 만료돼 열리지 않습니다. SideStore 는 다시 서명할 때 앱 안에
/// `embedded.mobileprovision` 을 넣고, 그 안의 `ExpirationDate` 가 만료 시각입니다. 앱을 열 때마다 그 시각을 읽어
/// 만료 하루 전 저녁 9시와 당일 아침 7시(서울)에 로컬 알림을 걸어 둡니다 — 서버·푸시 없이.
/// SideStore 에서 새로 고치면 새 파일이 들어가 만료가 7일 뒤로 밀리고, 다음에 앱을 열 때 알림도 새 시각으로 다시 겁니다.
/// Xcode·시뮬레이터 설치처럼 파일이 없으면 아무것도 하지 않습니다(디버그는 `-signExpiryIn <시간>` 으로 시험).
enum SignExpiry {
    private static let idPrefix = "sign-expiry-"
    private static let seoul = TimeZone(identifier: "Asia/Seoul")!

    /// 서명 만료 시각 — 앱 안 프로비저닝 파일에서. 없으면 nil.
    static let expiration: Date? = {
        #if DEBUG
        if let i = CommandLine.arguments.firstIndex(of: "-signExpiryIn"), i + 1 < CommandLine.arguments.count,
           let hours = Double(CommandLine.arguments[i + 1]) {
            return Date().addingTimeInterval(hours * 3600)
        }
        #endif
        guard let url = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision"),
              let data = try? Data(contentsOf: url) else { return nil }
        return parse(data)
    }()

    /// 프로비저닝 파일(서명된 CMS 안의 XML plist)에서 ExpirationDate — 서명 검증 없이 plist 부분만 잘라 읽습니다.
    static func parse(_ data: Data) -> Date? {
        guard let start = data.range(of: Data("<?xml".utf8)),
              let end = data.range(of: Data("</plist>".utf8), in: start.lowerBound..<data.endIndex) else { return nil }
        let plist = data.subdata(in: start.lowerBound..<end.upperBound)
        let dict = try? PropertyListSerialization.propertyList(from: plist, format: nil) as? [String: Any]
        return dict?["ExpirationDate"] as? Date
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

    /// 앱을 열 때마다 — 옛 예약을 지우고 지금 만료 시각으로 다시 겁니다. 알림 권한이 없으면 걸어도 뜨지 않을 뿐 해는 없습니다.
    static func schedule() {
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
