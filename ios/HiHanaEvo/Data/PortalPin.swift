import Foundation

/**
 * 포털 본인확인번호(6자리) — 확인과 자동 입력 (2026-12-05).
 *
 * 확인: POST /main/login/auth/verifyPin {memPinNum, newEnv=false[, authPurpose]}. 상벌점은 authPurpose=PENALTY_VIEW,
 * 개별 공지(시험 고사장)는 포털 화면처럼 authPurpose 없이.
 *
 * 손으로 넣어 맞은 번호는 하이하나 아이디·비밀번호와 같은 키체인에 두고, 포털이 다시 물을 때 한 번만 대신 넣습니다.
 * - 틀렸다는 답이 오면 그 자리에서 번호를 지웁니다 — 같은 틀린 번호를 다시 보내지 않습니다(틀린 번호가 쌓이면 포털이 막을 수 있음).
 * - 같은 용도로는 10분에 한 번만 시도합니다 — 네트워크 오류 등으로 실패해도 곧바로 되풀이하지 않고, 그때는 번호 입력 칸을 보여 줍니다.
 * - 로그아웃하거나 다른 아이디로 바꾸면 지웁니다(Credentials).
 * 안드로이드 PenaltyPoints.kt 의 PortalPin 과 같은 규칙입니다.
 */
enum PortalPin {
    private static let account = "portalPin"
    private static let gap: TimeInterval = 10 * 60
    private nonisolated(unsafe) static var lastTry: [String: Date] = [:]
    private static let lock = NSLock()

    static func forget() { Keychain.remove(account) }

    /// 손으로 넣은 번호 확인 — 맞으면 nil(번호를 기억), 틀리면 포털 문구.
    static func verify(_ pin: String, purpose: String?) async throws -> String? {
        let result = try await check(pin, purpose: purpose)
        if result == nil { Keychain.set(pin, for: account) }
        return result?.message
    }

    /// 기억한 번호로 한 번 — 됐으면 true. 번호가 없거나, 10분 안에 이미 해 봤거나, 실패하면 false.
    static func autoVerify(purpose: String?) async -> Bool {
        guard let pin = Keychain.get(account) else { return false }
        let key = purpose ?? "notice"
        let now = Date()
        let allowed: Bool = lock.withLock {
            if let prev = lastTry[key], now.timeIntervalSince(prev) < gap { return false }
            lastTry[key] = now
            return true
        }
        guard allowed else { return false }
        let result: (wrong: Bool, message: String)?
        do { result = try await check(pin, purpose: purpose) } catch { return false }
        // 맞았다는 답이 아닌데 포털이 '틀렸다'고 했으면 번호를 버립니다. 응답이 이상할 땐 두고(다음 기회에) 입력 칸으로.
        if let result {
            if result.wrong { forget() }
            return false
        }
        return true
    }

    /// 맞으면 nil, 아니면 (포털이 번호를 틀렸다고 했는지, 문구).
    private static func check(_ pin: String, purpose: String?) async throws -> (wrong: Bool, message: String)? {
        var params = [("memPinNum", pin), ("newEnv", "false")]
        if let purpose { params.append(("authPurpose", purpose)) }
        let raw = try await PortalClient.shared.authenticatedRaw(
            "/main/login/auth/verifyPin", params: params,
            method: "POST", referer: PortalClient.base + "/main/login/step-up.do")
        guard let json = try? JSONSerialization.jsonObject(with: Data(raw.body.utf8)) as? [String: Any], json["result"] != nil else {
            return (false, "본인확인 중 오류가 발생했습니다")
        }
        let r = json.str("result")
        let ok = (json["result"] as? Bool) == true || r == "true" || r == "1" || r == "success"
        return ok ? nil : (true, json.str("retMsg") ?? json.str("message") ?? json.str("resMsg") ?? "본인확인번호가 일치하지 않습니다")
    }
}
