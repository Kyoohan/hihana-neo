import OSLog
import SwiftUI
import UIKit

/*
 * 의견 보내기 (2026-12-02) — 안드로이드 Feedback.kt 와 같은 규칙. 요약 서버(/feedback)로 보내고, 개발자는 '하이하나 관리자' 앱에서 읽습니다.
 * '기기 정보와 앱 기록 함께 보내기'(기본 켬)를 켜면 기기 정보와 이 앱이 이번 실행에 남긴 기록(OSLogStore, 현재 프로세스만)을
 * 붙입니다. 둘 다 아이디·비밀번호·학번(다섯 자리 숫자)·이메일 꼴을 가린 뒤 보내고, 보내기 전에 그대로 볼 수 있습니다.
 */
enum Feedback {
    static let endpoint = URL(string: "https://hihana-summary.kyoohan0711ultra.workers.dev/feedback")!
    private static let logLines = 400

    static var version: String {
        let v = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
        return "\(v) (정식)"
    }
    static var build: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? "" }

    /// 기종 식별자("iPhone17,2") — 이름보다 정확합니다.
    static var model: String {
        var u = utsname()
        uname(&u)
        return withUnsafeBytes(of: &u.machine) { String(decoding: $0.prefix { $0 != 0 }, as: UTF8.self) }
    }

    @MainActor
    static func info() -> String {
        let synced = Prefs.shared.lastSyncAt.map { $0.formatted(.dateTime.month(.defaultDigits).day().hour().minute()) } ?? "없음"
        let size = UIScreen.main.bounds.size
        return scrub([
            "앱: HiHana Evo \(version) · 빌드 \(build)",
            "iOS: \(UIDevice.current.systemVersion)",
            "기종: \(model) (\(UIDevice.current.userInterfaceIdiom == .pad ? "아이패드" : "아이폰"))",
            "화면: \(Int(size.width))×\(Int(size.height))pt",
            "하이하나 연동: \(Credentials.hasAny ? "됨" : "안 됨")",
            "자동 로그인: \(PortalClient.loginBlocked ? "멈춤 (계정 재입력 필요)" : "정상")",
            "마지막 동기화: \(synced)",
        ].joined(separator: "\n"))
    }

    /// 이 앱이 이번 실행에 남긴 기록 — 앱 자신의 기록과 다른 곳의 오류만(시스템 프레임워크의 잡다한 기록은 뺌).
    static func log() -> String {
        do {
            let store = try OSLogStore(scope: .currentProcessIdentifier)
            let bundle = Bundle.main.bundleIdentifier ?? ""
            let fmt = DateFormatter()
            fmt.dateFormat = "HH:mm:ss"
            let lines = try store.getEntries(at: store.position(timeIntervalSinceLatestBoot: 0))
                .compactMap { $0 as? OSLogEntryLog }
                .filter { $0.subsystem.isEmpty || $0.subsystem.hasPrefix(bundle) || $0.level == .error || $0.level == .fault }
                .suffix(logLines)
                .map { e -> String in
                    let level = switch e.level { case .error: "E"; case .fault: "F"; case .notice: "N"; case .info: "I"; default: "D" }
                    let where_ = e.subsystem.isEmpty ? e.process : "\(e.subsystem) \(e.category)"
                    return "\(fmt.string(from: e.date)) \(level) [\(where_)] \(e.composedMessage)"
                }
            return scrub(lines.isEmpty ? "(이번 실행에 남은 기록 없음)" : lines.joined(separator: "\n"))
        } catch {
            return "기록을 읽지 못했습니다: \(error.localizedDescription)"
        }
    }

    static func scrub(_ text: String) -> String {
        var out = text
        if let pwd = Credentials.memPwd, pwd.count >= 4 { out = out.replacingOccurrences(of: pwd, with: "<비밀번호>") }
        if let id = Credentials.memId, id.count >= 3 { out = out.replacingOccurrences(of: id, with: "<아이디>", options: .caseInsensitive) }
        out = out.replacingOccurrences(of: #"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"#, with: "<이메일>", options: .regularExpression)
        out = out.replacingOccurrences(of: #"(?<![\d.:])\d{5}(?![\d.:])"#, with: "<학번>", options: .regularExpression)
        out = out.replacingOccurrences(of: #"(?i)(bearer|token|memPinNum|mem_pwd)([=: ]+)\S+"#, with: "$1$2<가림>", options: .regularExpression)
        return out
    }

    /// 보내기 — 실패하면 보여 줄 문구.
    static func send(message: String, contact: String, info: String?, log: String?) async -> String? {
        var body: [String: Any] = [
            "message": String(message.trimmingCharacters(in: .whitespacesAndNewlines).prefix(2000)),
            "contact": contact.trimmingCharacters(in: .whitespaces),
            "platform": "ios", "version": version, "build": build,
        ]
        if let info, let log {
            body["device"] = model
            body["os"] = "iOS \(await UIDevice.current.systemVersion)"
            body["info"] = info
            body["log"] = log
        }
        var req = URLRequest(url: endpoint)
        req.httpMethod = "POST"
        req.timeoutInterval = 20
        req.setValue("hihana-neo", forHTTPHeaderField: "x-app")
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONSerialization.data(withJSONObject: body)
        guard let (_, resp) = try? await URLSession.shared.data(for: req), let code = (resp as? HTTPURLResponse)?.statusCode else {
            return "인터넷에 연결되어 있는지 확인해 주세요."
        }
        switch code {
        case 200..<300: return nil
        case 429: return "잠시 뒤에 다시 보내 주세요. 한 시간에 다섯 번까지 보낼 수 있습니다."
        default: return "보내지 못했습니다 (\(code))."
        }
    }
}

/// 의견 보내기 — 메일 작성 화면처럼 시트로 올라오고, 오른쪽 위 '보내기'.
struct FeedbackView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var message = ""
    @State private var contact = ""
    @State private var withDetails = true
    @State private var showDetails = false
    @State private var details: (info: String, log: String)?
    @State private var sending = false
    @State private var error: String?
    @State private var sent = false
    @FocusState private var focused: Bool

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("고장 난 곳, 불편한 점, 있었으면 하는 기능", text: $message, axis: .vertical)
                        .lineLimit(6...14)
                        .focused($focused)
                        .onChange(of: message) { _, v in if v.count > 2000 { message = String(v.prefix(2000)) }; error = nil }
                    TextField("답장 받을 연락처 (선택)", text: $contact)
                        .textInputAutocapitalization(.never)
                } footer: {
                    if let error { Text(error).foregroundStyle(.red) } else { Text("만든 사람이 직접 읽습니다.") }
                }
                Section {
                    Toggle("기기 정보와 앱 기록 함께 보내기", isOn: $withDetails)
                    if withDetails {
                        DisclosureGroup("보낼 내용 보기", isExpanded: $showDetails) {
                            if let details {
                                Text(details.info + "\n\n── 앱 기록 ──\n" + details.log)
                                    .font(.system(size: 11, design: .monospaced))
                                    .textSelection(.enabled)
                            } else {
                                ProgressView()
                            }
                        }
                    }
                } footer: {
                    Text("앱 버전·기종과 이 앱이 이번 실행에 남긴 기록입니다. 아이디·학번·이메일은 가려서 보냅니다.")
                }
            }
            .navigationTitle("의견 보내기")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("취소") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    if sending { ProgressView() } else {
                        Button("보내기", action: send).disabled(message.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                }
            }
            .task(id: showDetails) { if showDetails, details == nil { details = await collect() } }
            .alert("보냈습니다", isPresented: $sent) { Button("확인") { dismiss() } } message: { Text("고맙습니다. 읽고 고칠게요.") }
            .onAppear { focused = true }
        }
    }

    private func collect() async -> (String, String) {
        let info = Feedback.info()
        let log = await Task.detached(priority: .userInitiated) { Feedback.log() }.value
        return (info, log)
    }

    private func send() {
        sending = true
        error = nil
        Task {
            var extra: (String, String)?
            if withDetails {
                if let details { extra = (details.info, details.log) } else { extra = await collect() }
            }
            let failure = await Feedback.send(message: message, contact: contact, info: extra?.0, log: extra?.1)
            sending = false
            if let failure { error = failure } else { sent = true }
        }
    }
}
