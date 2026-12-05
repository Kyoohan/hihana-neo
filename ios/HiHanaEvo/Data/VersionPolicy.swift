import Foundation

/*
 * 사용 중지 버전 (2026-12-02) — 관리자가 위험하다고 표시한 버전은 학교 포털(hi.hana.hs.kr)에 아무 요청도 보내지 않게 합니다.
 * 버그가 있는 버전이 로그인·조회·신청을 잘못 보내 계정이 잠기거나 학교 서버에 폐를 끼치는 일을 막으려는 것. 받아 둔 자료와 위젯은 그대로 씁니다.
 * 서버(summary-worker /policy)는 `{ id, blockBelow?: "16.0", versions?: ["15.4"], message? }` 또는 204(정책 없음)를 줍니다.
 * 사용자 한 사람을 막는 기능은 없습니다 — 버전만(서버 policy 설명과 같음). 그래서 익명 앱 번호(x-install)도 보내지 않습니다.
 *
 * 마지막으로 받은 응답과 받은 시각은 SharedContainer.defaults 에 둡니다 — 백그라운드 새로 고침도 같은 값을 보게.
 * (위젯은 받아 둔 자료만 그리고 포털에 묻지 않아 이 값을 볼 일이 없습니다.)
 */
enum VersionPolicy {
    private static let endpoint = URL(string: "https://hihana-summary.kyoohan0711ultra.workers.dev/policy")!
    /// 마지막으로 받은 응답 — 200 이면 JSON, 204 면 빈 Data(정책 없음).
    private static let lastKey = "version_policy.last"
    /// 마지막으로 '성공해' 받은 시각. 15분 간격과 7일 만료를 이 하나로 셉니다 — 실패한 시도는 적지 않아, 다음 복귀 때 다시 묻습니다.
    private static let fetchedKey = "version_policy.fetched_at"
    /// 앱 공지(RemoteNoticeStore)와 같은 15분 — 복귀할 때마다 묻지 않게. 몇 분 늦게 퍼져도 되는 것은 공지와 같습니다.
    private static let interval: TimeInterval = 15 * 60
    /// 마지막 확인이 이보다 오래되면 막지 않습니다 — 서버가 정책을 지웠는데 오래 오프라인이던 기기가 옛 응답 때문에 계속 막혀 있지 않게.
    private static let maxAge: TimeInterval = 7 * 24 * 3600
    static let defaultMessage = "이 버전은 사용이 중지되었습니다. 업데이트해 주세요"

    /// 서버에 묻고 받은 것을 남깁니다 — 15분 안에 받았으면 묻지 않습니다(force 면 바로). 실패하면 예전 응답을 그대로 둡니다.
    /// 200·204 만 '받았다'로 칩니다(403 등은 서버 문제라 막힘을 풀지도 새로 걸지도 않음).
    static func refresh(force: Bool = false, now: Date = Date()) async {
        let d = SharedContainer.defaults
        if !force && now.timeIntervalSince1970 - d.double(forKey: fetchedKey) < interval { return }
        var req = URLRequest(url: endpoint)
        req.timeoutInterval = 6
        req.cachePolicy = .reloadIgnoringLocalCacheData
        req.setValue("hihana-neo", forHTTPHeaderField: "x-app")
        guard let (data, resp) = try? await URLSession.shared.data(for: req), let code = (resp as? HTTPURLResponse)?.statusCode,
              code == 200 || code == 204 else { return }
        // 200 인데 읽을 수 없는 본문이면 남기지 않습니다 — 깨진 응답으로 예전 정책(막힘 포함)을 지우지 않게.
        if code == 200, ((try? JSONSerialization.jsonObject(with: data)) as? [String: Any]) == nil { return }
        d.set(code == 200 ? data : Data(), forKey: lastKey)
        d.set(Date().timeIntervalSince1970, forKey: fetchedKey)
    }

    /// 지금 이 버전이 막혔으면 보여 줄 문구, 아니면 nil. 한 번도 받은 적 없거나 마지막 확인이 7일보다 오래되면 막지 않습니다.
    static func blockedMessage(now: Date = Date()) -> String? {
        let d = SharedContainer.defaults
        let fetched = d.double(forKey: fetchedKey)
        guard fetched > 0, now.timeIntervalSince1970 - fetched <= maxAge,
              let data = d.data(forKey: lastKey), !data.isEmpty,
              let o = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any] else { return nil }
        return evaluate(o, version: installedVersion)
    }

    static var isBlocked: Bool { blockedMessage() != nil }

    /// 정책 JSON 과 앱 버전 → 막혔으면 문구. 버전은 숫자만 비교합니다("15.5-dev" 처럼 꼬리가 붙어도 15.5, "15.5" 와 "15.5.0" 은 같음 — 서버 설명과 같게).
    static func evaluate(_ o: [String: Any], version: String) -> String? {
        let v = numeric(version)
        var blocked = false
        if let below = (o["blockBelow"] as? String).map(numeric), !below.isEmpty, AppUpdater.isNewer(below, than: v) { blocked = true }
        if let list = o["versions"] as? [String],
           list.map(numeric).contains(where: { !$0.isEmpty && !AppUpdater.isNewer($0, than: v) && !AppUpdater.isNewer(v, than: $0) }) { blocked = true }
        guard blocked else { return nil }
        let message = (o["message"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return message.isEmpty ? defaultMessage : message
    }

    /// "15.5-dev"·"15.5 (dev)" → "15.5". 지금 CFBundleShortVersionString 에는 꼬리가 붙지 않지만(빌드 표시는 따로 붙임),
    /// 붙더라도 isNewer 가 "5-dev" 를 0 으로 읽어 15.0 처럼 비교되지 않게 앞의 숫자·점만 씁니다.
    static func numeric(_ s: String) -> String {
        String(s.trimmingCharacters(in: .whitespaces).prefix { ($0.isASCII && $0.isNumber) || $0 == "." })
    }

    private static var installedVersion: String { AppUpdater.installedVersion }
}
