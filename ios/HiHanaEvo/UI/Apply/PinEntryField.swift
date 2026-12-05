import SwiftUI

/// 본인확인번호 6자리 입력 칸 — 상벌점과 개별 공지(고사장)가 함께 씁니다. 6자리를 다 치면 바로 [onComplete]
/// (iOS 잠금 화면·은행 앱 PIN 처럼). 맞은 번호만 PortalPin 이 키체인에 둡니다.
struct PinEntryField: View {
    @Binding var pin: String
    @Binding var error: String?
    let verifying: Bool
    var focused: FocusState<Bool>.Binding
    let onComplete: () -> Void

    var body: some View {
        HStack {
            SecureField("숫자 6자리", text: $pin)
                .keyboardType(.numberPad)
                .focused(focused)
                .onChange(of: pin) { _, v in
                    // 확인하는 동안 들어온 입력은 버립니다 — 칸을 잠그면 키패드가 내려가 다시 치려면 칸을 또 눌러야 했습니다.
                    if verifying, !v.isEmpty { pin = ""; return }
                    let digits = String(v.filter(\.isNumber).prefix(6))
                    if digits != v { pin = digits }
                    // 사용자가 다시 칠 때만 지웁니다 — 틀려서 칸을 비울 때(pin = "")도 여기로 와, 방금 띄운 '틀렸다' 문구를 곧바로 지웠습니다.
                    if !digits.isEmpty { error = nil }
                    if digits.count == 6 { onComplete() }
                }
            if verifying { ProgressView() }
        }
    }
}
