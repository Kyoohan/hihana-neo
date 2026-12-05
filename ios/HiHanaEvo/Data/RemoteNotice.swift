import Foundation
import UserNotifications

/*
 * 원격 공지 — 안드로이드 RemoteNotice.kt 와 같은 서버 공지(summary-worker /notice, 관리 도구·`node notice.mjs` 로 올림)를 앱을 열 때 한 번 띄웁니다.
 * 업데이트가 아니어도 중요한 안내를 알리려는 것. 닫은 공지(id)는 다시 띄우지 않습니다(repeat 공지는 다음 날 다시).
 * 칸의 뜻은 summary-worker/src/index.ts 의 noticeAdmin 위 설명이 기준입니다.
 */
struct RemoteNotice: Identifiable, Equatable {
    let id: String
    let title: String
    let body: String
    let link: URL?
    let button: String?
    /// action "update" — 버튼이 이 앱의 업데이트(SideStore)를 엽니다. 버튼을 띄울지는 띄우기 직전에 새 버전이 있는지 보고 정합니다(2026-12-02).
    var update = false
    /// 급한 공지 — 제목 앞에 경고 표시(2026-12-02).
    var urgent = false
    /// 닫아도 다음 날(서울 날짜) 다시 — 조건이 맞는 동안 하루 한 번까지(2026-12-02).
    var repeats = false
    /// 앱을 열지 않아도 백그라운드 새로 고침 때 알림으로(2026-12-02).
    var push = false

    /// 팝업·알림 제목 — 급한 공지는 '⚠︎'를 앞에 붙입니다. 시스템 알림 창은 제목 색을 바꿀 수 없어 기호로 구분합니다(2026-12-02).
    /// 이모지(⚠️)가 아닌 글자 모양(U+FE0E)이라 시스템 글꼴 색 그대로 보입니다.
    var displayTitle: String { urgent ? "⚠︎ \(title)" : title }
}

/// 공지 대상(to)을 가르는 빌드 종류 — 안드로이드 BuildConfig.DEV 와 같은 구분(2026-12-02).
enum NoticeAudience: Equatable {
    case dev, release

    static var current: NoticeAudience {
        #if DEBUG
        return .dev
        #else
        return .release
        #endif
    }

    /// dev 는 개발 빌드만, public 은 일반 빌드만. 모르는 대상은 띄우지 않습니다(안드로이드 parse 와 같게).
    func matches(_ to: String) -> Bool {
        switch to {
        case "dev": return self == .dev
        case "public": return self == .release
        default: return false
        }
    }
}

enum RemoteNoticeStore {
    private static let endpoint = URL(string: "https://hihana-summary.kyoohan0711ultra.workers.dev/notice")!
    private static let checkedKey = "remote_notice.checked"
    private static let seenKey = "remote_notice.seen"
    private static let installKey = "remote_notice.install_id"
    /// 마지막으로 받은 서버 응답(앞·백그라운드 어느 쪽이든). 빈 Data 면 '공지 없음'(204) — 2026-12-02.
    private static let lastKey = "remote_notice.last"
    /// 백그라운드 확인의 15분 간격 — 앞 확인(checkedKey)과 따로 둡니다. 같이 쓰면 백그라운드가 받은 직후 앱을 연 사람은
    /// 앞 확인을 건너뛰어 '오늘 연 사람'으로 세지지 않습니다(2026-12-02).
    private static let backgroundCheckedKey = "remote_notice.bg_checked"
    /// repeat 공지를 닫은 서울 날짜 — [id: "YYYY-MM-DD"]. 그날만 숨깁니다(2026-12-02).
    private static let closedDaysKey = "remote_notice.closed_days"
    /// 알림으로 보냈거나 팝업으로 이미 보여 준 공지 id — push 알림은 id 하나에 한 번만(2026-12-02).
    private static let pushedKey = "remote_notice.pushed"

    /// 익명 앱 번호 — 처음 부를 때 무작위 UUID 를 만들어 이 기기에만 저장합니다. 이름·학번·계정과 이어지지 않고, 앱을 지우면 사라져
    /// 다시 깔면 새 번호입니다. 서버는 이걸 한 번 더 뒤섞어 '오늘·이번 달에 쓴 사람 수'만 셉니다(안드로이드 RemoteNotice.kt 와 같음).
    private static func installID() -> String {
        let d = SharedContainer.defaults
        if let id = d.string(forKey: installKey) { return id }
        let id = UUID().uuidString.lowercased()
        d.set(id, forKey: installKey)
        return id
    }
    /// 복귀할 때마다 묻지 않게 — 공지는 몇 분 늦어도 됩니다.
    private static let interval: TimeInterval = 15 * 60
    private static let keepSeen = 20
    /// iOS 판을 되살린 날 — 그 전에 올린 공지는 안드로이드 앱 이야기(예: 14.4 업데이트 안내)라 아이폰에는 띄우지 않습니다.
    private static let iosSince = LocalDate(year: 2026, month: 11, day: 19)

    /// 띄울 공지 — 없거나 이미 닫았거나, 기한이 지났거나, 이 앱이 대상이 아니면 nil. 15분 안에 물어봤으면 서버에 묻지 않습니다.
    static func pending(now: Date = Date()) async -> RemoteNotice? {
        let d = SharedContainer.defaults
        let data: Data
        if now.timeIntervalSince1970 - d.double(forKey: checkedKey) < interval {
            // 15분 안이면 묻지 않고 마지막으로 받아 둔 응답을 씁니다(2026-12-02) — 백그라운드가 받아 알림을 보낸 공지를 눌러 들어왔을 때
            // 앞 확인이 막 끝난 참이라도 팝업이 뜨게. 앞 확인이 15분 안에 응답을 새로 적었으므로 이 응답은 15분보다 오래되지 않았고,
            // 닫은 공지는 아래 isClosed 가 거릅니다(예전처럼 nil 만 돌려주면 그 15분 동안 알림을 눌러도 아무것도 안 떴음).
            guard let cached = d.data(forKey: lastKey) else { return nil }
            data = cached
        } else {
            // 사용자 수(익명) — 앱을 연 때만 무작위 앱 번호를 함께 보냅니다(서버가 하루 한 번만 셈, 개인정보 보호 화면에 안내).
            guard let fresh = await fetch(countUser: true) else { return nil }
            d.set(now.timeIntervalSince1970, forKey: checkedKey)
            data = fresh
        }
        guard let notice = decode(data, now: now), !isClosed(notice, today: now.localDate) else { return nil }
        return notice
    }

    /// 서버에 묻기 — 200 이면 그 JSON, 204 면 빈 Data, 실패면 nil. 받은 응답은 lastKey 에 남깁니다.
    /// countUser 가 false 면(백그라운드) x-install 을 붙이지 않습니다 — 서버는 이 헤더가 있을 때만 '오늘 연 사람'으로 세므로,
    /// 앱을 열지 않은 사람이 iOS 가 깨운 백그라운드 확인 때문에 세지지 않게(2026-12-02, 서버 /notice 설명과 같음).
    private static func fetch(countUser: Bool) async -> Data? {
        var req = URLRequest(url: endpoint)
        req.timeoutInterval = 8
        req.setValue("hihana-neo", forHTTPHeaderField: "x-app")
        // 시뮬레이터는 세지 않습니다(2026-12-02) — 시험하며 지웠다 깔 때마다 새 번호가 생겨 사용자 수가 부풀었습니다.
        #if !targetEnvironment(simulator)
        if countUser { req.setValue(installID(), forHTTPHeaderField: "x-install") }
        #endif
        req.setValue("ios", forHTTPHeaderField: "x-platform")
        req.setValue(version, forHTTPHeaderField: "x-version")
        guard let (data, resp) = try? await URLSession.shared.data(for: req), let code = (resp as? HTTPURLResponse)?.statusCode,
              code == 200 || code == 204 else { return nil }
        let body = code == 200 ? data : Data()
        SharedContainer.defaults.set(body, forKey: lastKey)
        return body
    }

    private static func decode(_ data: Data, now: Date) -> RemoteNotice? {
        guard !data.isEmpty, let o = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
        return parse(o, today: now.localDate)
    }

    /// 닫은 공지인지 — 보통 공지는 id 로 한 번, repeat 공지는 닫은 날(서울)에만 숨깁니다.
    /// repeat 공지라도 '더는 띄우지 않음'으로 닫은 것(예: 이미 최신이라 업데이트 버튼이 없던 업데이트 공지)은 seen 에 들어가 계속 숨습니다.
    private static func isClosed(_ n: RemoteNotice, today: LocalDate) -> Bool {
        if seen().contains(n.id) { return true }
        return n.repeats && closedDays()[n.id] == today.iso
    }

    /// 팝업을 닫음 — repeat 공지는 오늘만 숨기고(forever 가 아니면), 나머지는 이 id 를 다시 띄우지 않습니다.
    /// 알림 센터에 남은 같은 공지 알림도 지웁니다(팝업으로 읽었으니 — 메시지 앱이 읽은 대화의 알림을 치우는 것처럼).
    static func markSeen(_ n: RemoteNotice, forever: Bool = false, now: Date = Date()) {
        let d = SharedContainer.defaults
        if n.repeats && !forever {
            var days = closedDays()
            days[n.id] = now.localDate.iso
            // 오래된 날짜부터 버려 최근 keepSeen 개만 — 서버 공지는 한 번에 하나라 이 정도면 충분합니다.
            let kept = days.sorted { $0.value > $1.value }.prefix(keepSeen)
            d.set(Dictionary(uniqueKeysWithValues: kept.map { ($0.key, $0.value) }), forKey: closedDaysKey)
        } else {
            var list = seen().filter { $0 != n.id }
            list.append(n.id)
            d.set(Array(list.suffix(keepSeen)), forKey: seenKey)
        }
        UNUserNotificationCenter.current().removeDeliveredNotifications(withIdentifiers: [notificationID(n.id)])
    }

    /// 팝업으로 보여 줌 — push 알림을 따로 보내지 않게 적어 둡니다(이미 본 공지를 나중에 알림으로 또 알리지 않음, 2026-12-02).
    static func notePresented(_ n: RemoteNotice) { remember(n.id, in: pushedKey) }

    /// 백그라운드 새로 고침 때 — push 공지를 로컬 알림으로 한 번 보냅니다(2026-12-02, 안드로이드 5~30분 확인의 아이폰 판).
    /// iOS 가 깨워 줄 때만이라 언제 올지는 정할 수 없습니다(best-effort). 알림을 누르면 앱이 열리고, 아직 닫지 않은 공지라
    /// 앱을 열 때의 확인(pending)이 팝업을 띄웁니다. 대상·기한·버전 거르기(parse)와 닫음 확인을 먼저 하고 알립니다.
    @MainActor
    static func notifyInBackground(now: Date = Date()) async {
        let d = SharedContainer.defaults
        guard now.timeIntervalSince1970 - d.double(forKey: backgroundCheckedKey) >= interval else { return }
        // x-install 없이 — 앱을 연 사람만 세도록(fetch 설명).
        guard let data = await fetch(countUser: false) else { return }
        d.set(now.timeIntervalSince1970, forKey: backgroundCheckedKey)
        guard let n = decode(data, now: now), n.push, !isClosed(n, today: now.localDate),
              !(d.stringArray(forKey: pushedKey) ?? []).contains(n.id) else { return }
        if n.update {
            // 업데이트 공지는 새 버전이 확실히 있을 때만 알립니다 — 이미 최신인 사람을 깨워 '업데이트하세요'라고 하지 않게.
            // 백그라운드로 새로 뜬 앱은 받아 둔 결과(available)가 비어 있어, 확인한 적이 없으면(최신 여부를 모르면) 6시간 간격을 무시하고 묻습니다.
            // 이 빌드의 경로 그대로(빌드마다 업데이트를 받는 곳) — 채널을 바꾸지 않습니다. 모르거나 최신이면 알리지 않고(pushed 에도 안 적음) 다음에 다시 봅니다.
            let updater = AppUpdater.shared
            await updater.check(force: updater.available == nil && !updater.upToDate)
            guard updater.available != nil else { return }
        }
        let content = UNMutableNotificationContent()
        content.title = n.displayTitle
        // 학교 게시판 '공지사항' 새 글 알림과 헷갈리지 않게 앱이 보낸 공지임을 밝힙니다.
        content.subtitle = "앱 공지"
        content.body = n.body.isEmpty ? "눌러서 공지를 확인하세요" : n.body
        content.userInfo = ["open": "notice", "id": n.id]
        try? await UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: notificationID(n.id), content: content, trigger: nil))
        remember(n.id, in: pushedKey)
    }

    private static func notificationID(_ id: String) -> String { "notice-\(id)" }

    private static func remember(_ id: String, in key: String) {
        let d = SharedContainer.defaults
        var list = (d.stringArray(forKey: key) ?? []).filter { $0 != id }
        list.append(id)
        d.set(Array(list.suffix(keepSeen)), forKey: key)
    }

    private static func seen() -> [String] { SharedContainer.defaults.stringArray(forKey: seenKey) ?? [] }
    private static func closedDays() -> [String: String] { SharedContainer.defaults.dictionary(forKey: closedDaysKey) as? [String: String] ?? [:] }

    private static var version: String { (Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String) ?? "0" }

    static func parse(_ o: [String: Any], today: LocalDate, version: String = version, audience: NoticeAudience = .current) -> RemoteNotice? {
        guard let id = (o["id"] as? String).flatMap({ $0.isEmpty ? nil : $0 }),
              let title = (o["title"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines), !title.isEmpty else { return nil }
        // 대상 빌드 (2026-12-02) — 예전엔 dev·public 이 안드로이드 빌드 구분이라 to 가 있으면 아이폰은 아예 버렸습니다.
        // 16.0 부터 아이폰도 같은 뜻으로 읽습니다: dev 는 개발(DEBUG) 빌드만, public 은 그 밖의 정식 빌드.
        if let to = (o["to"] as? String)?.trimmingCharacters(in: .whitespaces), !to.isEmpty, !audience.matches(to) { return nil }
        // 플랫폼 (2026-12-02) — "android" 면 아이폰엔 띄우지 않습니다. 대소문자는 가리지 않습니다(서버는 소문자만 받지만 손으로 올린 값 대비).
        if let os = (o["os"] as? String)?.trimmingCharacters(in: .whitespaces).lowercased(), !os.isEmpty, os != "ios" { return nil }
        if let until = (o["until"] as? String).flatMap(LocalDate.init(iso:)), today > until { return nil }
        // 버전 대상 — "below": "14.5" 면 14.5 보다 낮은 앱에만(이미 그 버전 이상이면 '업데이트하세요' 안내가 맞지 않음).
        if let below = (o["below"] as? String).flatMap({ $0.isEmpty ? nil : $0 }), !AppUpdater.isNewer(below, than: version) { return nil }
        let posted = ISO8601DateFormatter().date(from: id)?.localDate
        if let posted, posted < iosSince { return nil }
        // action "update" 면 링크는 쓰지 않습니다(서버도 action 이 있으면 link 를 저장하지 않음). 버튼 글자 기본값도 서버와 같게.
        let update = (o["action"] as? String) == "update"
        let link = update ? nil : (o["link"] as? String).flatMap { $0.hasPrefix("https://") ? URL(string: $0) : nil }
        let label = (o["button"] as? String)?.trimmingCharacters(in: .whitespaces).nilIfEmpty
        let button: String? = update ? (label ?? "업데이트") : (link == nil ? nil : label ?? "열기")
        return RemoteNotice(id: id, title: title, body: ((o["body"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines), link: link, button: button,
                            update: update, urgent: (o["urgent"] as? Bool) == true, repeats: (o["repeat"] as? Bool) == true, push: (o["push"] as? Bool) == true)
    }
}
