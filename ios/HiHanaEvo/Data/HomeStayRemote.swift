import Foundation

/// 귀가·귀교 보정 (2026-12-05) — 운영 쪽에서 요약 서버(/homestay)에 올린 목록을 받아 귀가 계산에 합칩니다
/// (안드로이드 HomeStayRemote.kt 와 같은 규칙). 하드코딩한 학사 달력(SemesterCalendar)과 포털 학사일정만으로는 학교가 귀가일을 새로 정하거나
/// 취소한 것을 앱 업데이트 없이 따라가지 못해서, 관리자가 바로 더하거나(추가) 뺄(그날 그 종류를 무시) 수 있게 했습니다.
/// 받는 때: 앱을 열 때·돌아올 때·켜 둔 동안 10분마다(5분에 한 번까지), iOS 가 깨워 주는 백그라운드 새로 고침 때.
/// 실패하면 마지막으로 받은 목록을 그대로 씁니다.
enum HomeStayRemote {
    private static let endpoint = URL(string: "https://hihana-summary.kyoohan0711ultra.workers.dev/homestay")!
    private static let rawKey = "homestay_remote.raw"
    private static let checkedKey = "homestay_remote.checked"
    private static let interval: TimeInterval = 5 * 60

    /// 보정 한 건 — remove 면 그날 그 종류(귀가·귀교)를 무시합니다. 학년이 비면 모든 학년.
    struct Fix: Equatable { let date: LocalDate; let leave: Bool; let grades: Set<Int>; let remove: Bool }

    /// 마지막으로 받은 보정 — 네트워크 없이.
    static func fixes() -> [Fix] {
        guard let data = SharedContainer.defaults.data(forKey: rawKey), !data.isEmpty,
              let o = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return [] }
        return parse(o)
    }

    /// 서버 응답 → 보정 목록. 읽지 못하는 줄은 건너뜁니다.
    static func parse(_ o: [String: Any]) -> [Fix] {
        guard let items = o["items"] as? [[String: Any]] else { return [] }
        return items.compactMap { x in
            guard let s = x["date"] as? String, let date = LocalDate(iso: s),
                  let kind = x["kind"] as? String, kind == "leave" || kind == "return" else { return nil }
            let grades = Set(((x["grades"] as? [Any]) ?? []).compactMap { ($0 as? NSNumber)?.intValue }.filter { (1...3).contains($0) })
            return Fix(date: date, leave: kind == "leave", grades: grades, remove: (x["remove"] as? Bool) ?? false)
        }
    }

    /// 서버에 묻고(5분에 한 번까지, force 면 늘) 목록이 바뀌었으면 true. 200 이면 저장, 204 면 비움, 다른 응답·실패면 그대로.
    static func refresh(force: Bool = false, now: Date = Date()) async -> Bool {
        let d = SharedContainer.defaults
        if !force, now.timeIntervalSince1970 - d.double(forKey: checkedKey) < interval { return false }
        var req = URLRequest(url: endpoint)
        req.timeoutInterval = 8
        req.setValue("hihana-neo", forHTTPHeaderField: "x-app")
        req.setValue("ios", forHTTPHeaderField: "x-platform")
        guard let (data, resp) = try? await URLSession.shared.data(for: req), let code = (resp as? HTTPURLResponse)?.statusCode else { return false }
        let body: Data
        switch code {
        case 200:
            // 읽지 못한 응답으로 받아 둔 목록을 망가뜨리지 않습니다.
            guard (try? JSONSerialization.jsonObject(with: data)) is [String: Any] else { return false }
            body = data
        case 204: body = Data()
        default: return false
        }
        let before = fixes()
        d.set(body, forKey: rawKey)
        d.set(now.timeIntervalSince1970, forKey: checkedKey)
        return fixes() != before
    }
}
