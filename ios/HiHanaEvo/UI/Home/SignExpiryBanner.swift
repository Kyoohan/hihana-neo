import SwiftUI

/// 사이드로딩 서명 만료가 사흘 안이면 홈 맨 위의 얇은 한 줄 — 누르면 SideStore. 닫기 없음(만료되면 앱이 안 열려서).
struct SignExpiryBanner: View {
    let days: Int
    @Environment(\.palette) private var palette

    var body: some View {
        let orange = Color(argb: palette.dark ? 0xFFFFB067 : 0xFFC25A00)
        Button { SignExpiry.openSideStore() } label: {
            HStack(spacing: 8) {
                Image(systemName: "exclamationmark.triangle.fill").font(.system(size: 13, weight: .semibold))
                Text(days <= 0 ? "오늘 서명 만료 · 눌러서 SideStore에서 새로 고침" : "서명 만료까지 \(days)일 · 눌러서 SideStore에서 새로 고침")
                    .font(.ui(.labelLarge, .semibold)).lineLimit(1).minimumScaleFactor(0.8)
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").font(.system(size: 12, weight: .semibold))
            }
            .foregroundStyle(orange)
            .padding(.horizontal, 14)
            .frame(height: 36)
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Color(argb: 0xFFFF8A1F).opacity(palette.dark ? 0.18 : 0.14)))
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .accessibilityHint("SideStore를 엽니다")
    }
}
