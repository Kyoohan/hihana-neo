import SwiftUI

/// 버전 로고 — 14 부터는 둥근 판 위 실크 그라데이션과 흰 숫자(안드로이드 SilkVersionLogo). 그 전 버전은 차분한 판에 숫자.
struct VersionLogo: View {
    var major: Int = Int(appVersion.split(separator: ".").first ?? "14") ?? 14
    var size: CGFloat = 120

    var body: some View {
        Canvas { ctx, sz in
            let u = min(sz.width, sz.height) / 100
            ctx.translateBy(x: (sz.width - 100 * u) / 2, y: (sz.height - 100 * u) / 2)
            ctx.scaleBy(x: u, y: u)
            var plate = Path()
            plate.move(to: CGPoint(x: 50, y: 6))
            plate.addCurve(to: CGPoint(x: 94, y: 50), control1: CGPoint(x: 90, y: 6), control2: CGPoint(x: 94, y: 10))
            plate.addCurve(to: CGPoint(x: 50, y: 94), control1: CGPoint(x: 94, y: 90), control2: CGPoint(x: 90, y: 94))
            plate.addCurve(to: CGPoint(x: 6, y: 50), control1: CGPoint(x: 10, y: 94), control2: CGPoint(x: 6, y: 90))
            plate.addCurve(to: CGPoint(x: 50, y: 6), control1: CGPoint(x: 6, y: 10), control2: CGPoint(x: 10, y: 6))
            plate.closeSubpath()
            let ink = Color(argb: 0xFF14233D)
            ctx.fill(plate.offsetBy(dx: 0, dy: 0.55), with: .color(ink.opacity(0.07)))
            if major >= 17 {
                // 17 · 감긴 천 — 안드로이드 VersionLogo.kt 의 CoilSilk 와 같은 값(2026-12-22). 다음 버전도 새로 그리기 전까지 이 구조.
                var clipped = ctx
                clipped.clip(to: plate)
                clipped.fill(plate, with: .linearGradient(Gradient(colors: [CoilSilk.base0, CoilSilk.base1]), startPoint: CGPoint(x: 10, y: 90), endPoint: CGPoint(x: 90, y: 10)))
                for layer in CoilSilk.layers {
                    let r = layer.radius
                    let circle = Path(ellipseIn: CGRect(x: layer.center.x - r, y: layer.center.y - r, width: r * 2, height: r * 2))
                    clipped.fill(circle.offsetBy(dx: -1.6, dy: 2), with: .color(CoilSilk.shadow.opacity(0.28)))
                    clipped.fill(circle, with: .radialGradient(Gradient(stops: [.init(color: layer.core, location: 0), .init(color: layer.core, location: 0.55),
                                                                                .init(color: layer.body, location: 0.86), .init(color: layer.rim, location: 1)]),
                                                               center: layer.center, startRadius: 0, endRadius: r))
                    clipped.stroke(circle, with: .color(.white.opacity(0.28)), lineWidth: 0.32)
                }
                clipped.stroke(plate, with: .linearGradient(Gradient(colors: [.white.opacity(0.24), .white.opacity(0.02)]), startPoint: CGPoint(x: 15, y: 6), endPoint: CGPoint(x: 85, y: 94)), lineWidth: 0.6)
            } else if major == 16 {
                // 16 · 겹친 띠 — 안드로이드 VersionLogo.kt 의 RibbonColors·띠 경로와 같은 값(2026-12-02).
                var clipped = ctx
                clipped.clip(to: plate)
                clipped.fill(plate, with: .linearGradient(Gradient(stops: [.init(color: Color(argb: 0xFF0A3B34), location: 0), .init(color: Color(argb: 0xFF0C5247), location: 0.55),
                                                                           .init(color: Color(argb: 0xFF0B2F3F), location: 1)]),
                                                         startPoint: CGPoint(x: 20, y: 6), endPoint: CGPoint(x: 80, y: 94)))
                var mint = Path()
                mint.move(to: CGPoint(x: 34, y: -12))
                mint.addCurve(to: CGPoint(x: 112, y: 26), control1: CGPoint(x: 56, y: 8), control2: CGPoint(x: 84, y: 20))
                mint.addLine(to: CGPoint(x: 112, y: -12)); mint.closeSubpath()
                clipped.fill(mint, with: .linearGradient(Gradient(stops: [.init(color: Color(argb: 0xFFC6F7E9).opacity(0.55), location: 0),
                                                                          .init(color: Color(argb: 0xFF5ED6BD).opacity(0.35), location: 0.5), .init(color: .clear, location: 1)]),
                                                        startPoint: CGPoint(x: 96, y: 2), endPoint: CGPoint(x: 70, y: 26)))
                var tealEdge = Path()
                tealEdge.move(to: CGPoint(x: -12, y: 14))
                tealEdge.addCurve(to: CGPoint(x: 112, y: 50), control1: CGPoint(x: 25, y: 10), control2: CGPoint(x: 70, y: 38))
                var teal = tealEdge
                teal.addLine(to: CGPoint(x: 112, y: 86))
                teal.addCurve(to: CGPoint(x: -12, y: 50), control1: CGPoint(x: 70, y: 74), control2: CGPoint(x: 25, y: 46))
                teal.closeSubpath()
                var amberEdge = Path()
                amberEdge.move(to: CGPoint(x: -12, y: 108))
                amberEdge.addCurve(to: CGPoint(x: 112, y: 48), control1: CGPoint(x: 25, y: 94), control2: CGPoint(x: 70, y: 72))
                var amber = amberEdge
                amber.addLine(to: CGPoint(x: 112, y: 86))
                amber.addCurve(to: CGPoint(x: -12, y: 132), control1: CGPoint(x: 70, y: 106), control2: CGPoint(x: 25, y: 118))
                amber.closeSubpath()
                clipped.fill(teal.offsetBy(dx: 0, dy: 1.6), with: .color(.black.opacity(0.2)))
                clipped.fill(teal, with: .linearGradient(Gradient(stops: [.init(color: Color(argb: 0xFF8BEAD3), location: 0), .init(color: Color(argb: 0xFF19B7A0), location: 0.3),
                                                                          .init(color: Color(argb: 0xFF0B6B60), location: 1)]),
                                                        startPoint: CGPoint(x: 40, y: 21), endPoint: CGPoint(x: 30, y: 66)))
                clipped.fill(amber.offsetBy(dx: 0, dy: 1.8), with: .color(.black.opacity(0.24)))
                clipped.fill(amber, with: .linearGradient(Gradient(stops: [.init(color: Color(argb: 0xFFFFE2A0), location: 0), .init(color: Color(argb: 0xFFF6A93B), location: 0.35),
                                                                           .init(color: Color(argb: 0xFFC96A12), location: 1)]),
                                                         startPoint: CGPoint(x: 60, y: 70), endPoint: CGPoint(x: 72, y: 100)))
                clipped.fill(plate, with: .linearGradient(Gradient(stops: [.init(color: .clear, location: 0.32), .init(color: .white.opacity(0.12), location: 0.52), .init(color: .clear, location: 0.72)]),
                                                         startPoint: CGPoint(x: 8, y: 25), endPoint: CGPoint(x: 88, y: 80)))
                for edge in [tealEdge, amberEdge] {
                    clipped.stroke(edge, with: .color(.white.opacity(0.2)), lineWidth: 0.32)
                }
                clipped.stroke(plate, with: .linearGradient(Gradient(colors: [.white.opacity(0.24), .white.opacity(0.02)]), startPoint: CGPoint(x: 15, y: 6), endPoint: CGPoint(x: 85, y: 94)), lineWidth: 0.6)
            } else if major >= 14 {
                let p = SilkPalette.palette(for: major)
                var cool = Path()
                cool.move(to: CGPoint(x: -10, y: -12)); cool.addLine(to: CGPoint(x: 82, y: -12))
                cool.addCurve(to: CGPoint(x: 42, y: 23), control1: CGPoint(x: 76, y: 6), control2: CGPoint(x: 55, y: 11))
                cool.addCurve(to: CGPoint(x: 40, y: 69), control1: CGPoint(x: 24, y: 39), control2: CGPoint(x: 25, y: 57))
                cool.addCurve(to: CGPoint(x: 34, y: 114), control1: CGPoint(x: 58, y: 84), control2: CGPoint(x: 53, y: 105))
                cool.addLine(to: CGPoint(x: -10, y: 114)); cool.closeSubpath()
                var warm = Path()
                warm.move(to: CGPoint(x: 94, y: -12))
                warm.addCurve(to: CGPoint(x: 68, y: 33), control1: CGPoint(x: 98, y: 10), control2: CGPoint(x: 83, y: 20))
                warm.addCurve(to: CGPoint(x: 70, y: 82), control1: CGPoint(x: 49, y: 50), control2: CGPoint(x: 52, y: 70))
                warm.addCurve(to: CGPoint(x: 87, y: 112), control1: CGPoint(x: 84, y: 92), control2: CGPoint(x: 90, y: 103))
                warm.addLine(to: CGPoint(x: 112, y: 112)); warm.addLine(to: CGPoint(x: 112, y: -12)); warm.closeSubpath()
                var clipped = ctx
                clipped.clip(to: plate)
                clipped.fill(plate, with: .linearGradient(Gradient(stops: [.init(color: p.purple, location: 0), .init(color: p.indigo, location: 0.48),
                                                                           .init(color: p.purple, location: 0.82), .init(color: p.blue, location: 1)]),
                                                         startPoint: CGPoint(x: 32, y: 5), endPoint: CGPoint(x: 65, y: 104)))
                clipped.fill(cool, with: .linearGradient(Gradient(stops: [.init(color: p.mint, location: 0), .init(color: p.cyan, location: 0.36),
                                                                          .init(color: p.blue, location: 0.72), .init(color: p.indigo, location: 1)]),
                                                        startPoint: CGPoint(x: 12, y: 8), endPoint: CGPoint(x: 42, y: 100)))
                clipped.fill(warm, with: .linearGradient(Gradient(stops: [.init(color: p.gold, location: 0), .init(color: p.coral, location: 0.42),
                                                                          .init(color: p.pink, location: 1)]),
                                                        startPoint: CGPoint(x: 92, y: 9), endPoint: CGPoint(x: 68, y: 100)))
                clipped.fill(plate, with: .linearGradient(Gradient(stops: [.init(color: .clear, location: 0.32), .init(color: .white.opacity(0.12), location: 0.52), .init(color: .clear, location: 0.72)]),
                                                         startPoint: CGPoint(x: 8, y: 25), endPoint: CGPoint(x: 88, y: 80)))
                clipped.stroke(plate, with: .linearGradient(Gradient(colors: [.white.opacity(0.24), .white.opacity(0.02)]), startPoint: CGPoint(x: 15, y: 6), endPoint: CGPoint(x: 85, y: 94)), lineWidth: 0.6)
            } else {
                ctx.fill(plate, with: .linearGradient(Gradient(colors: [Color(argb: 0xFF5C6B8A), Color(argb: 0xFF2E3A55)]), startPoint: CGPoint(x: 20, y: 6), endPoint: CGPoint(x: 80, y: 94)))
            }
            ctx.stroke(plate, with: .color(ink.opacity(0.12)), lineWidth: 0.6)
            if major >= 16, let number = OutfitDigits.path(for: major) {
                // 16 부터는 Outfit 숫자 윤곽(안드로이드와 같은 경로) — 판 높이의 약 48%, 긴 번호는 폭에 맞춰 줄입니다.
                let scale = min(48.0 / 64.0, 72.0 / number.width)
                let origin = CGPoint(x: (100 - number.width * scale) / 2, y: (100 - 64 * scale) / 2)
                let placed = number.path.applying(CGAffineTransform(translationX: origin.x, y: origin.y).scaledBy(x: scale, y: scale))
                ctx.fill(placed.offsetBy(dx: 0, dy: 0.35), with: .color(ink.opacity(0.14)))
                ctx.fill(placed, with: .linearGradient(Gradient(stops: [.init(color: .white, location: 0.75), .init(color: Color(argb: 0xFFF2F5FC), location: 1)]),
                                                       startPoint: CGPoint(x: 50, y: origin.y), endPoint: CGPoint(x: 50, y: origin.y + 64 * scale)))
            } else {
                let text = ctx.resolve(Text("\(major)").font(.system(size: major >= 10 ? 46 : 54, weight: .heavy, design: .rounded)).foregroundStyle(.white))
                ctx.draw(text, at: CGPoint(x: 50, y: 50.5))
            }
        }
        .frame(width: size, height: size)
    }
}

/// 17 · 감긴 천 — 오른쪽 위로 말려 올라가는 비단 네 단, 남보라 밤에서 얼음빛·눈빛으로. 안드로이드 VersionLogo.kt 의 CoilSilk 와 같은 값.
/// 가장 밝은 단은 숫자에 닿지 않는 모서리에만 둡니다(흰 숫자가 잘 읽히게).
enum CoilSilk {
    struct Layer {
        let center: CGPoint
        let radius: CGFloat
        let rim, body, core: Color
    }

    static let base0 = Color(argb: 0xFF1B1147)
    static let base1 = Color(argb: 0xFF2A1B78)
    static let shadow = Color(argb: 0xFF0C0630)
    /// 바깥(아래)부터 안쪽(위) 순서.
    static let layers: [Layer] = [
        Layer(center: CGPoint(x: 70, y: 16), radius: 96, rim: Color(argb: 0xFF5A3FC4), body: Color(argb: 0xFF35218C), core: Color(argb: 0xFF22145F)),
        Layer(center: CGPoint(x: 80, y: 12), radius: 72, rim: Color(argb: 0xFF8E72EE), body: Color(argb: 0xFF5A3DC2), core: Color(argb: 0xFF38258F)),
        Layer(center: CGPoint(x: 90, y: 6), radius: 50, rim: Color(argb: 0xFF93DDF5), body: Color(argb: 0xFF5277DB), core: Color(argb: 0xFF3F45B4)),
        Layer(center: CGPoint(x: 98, y: -2), radius: 26.5, rim: Color(argb: 0xFFFFFFFF), body: Color(argb: 0xFFDCE6FF), core: Color(argb: 0xFFA9BBF5)),
    ]
}

/// 16 부터의 숫자 — Outfit(OFL, 굵기 800) 0~9 윤곽을 64 높이로 옮긴 것. 안드로이드 VersionLogo.kt outfitDigits 와 같은 경로(2026-12-02).
/// '1' 은 두 막대가 겹친 모양이라 기본 채우기(non-zero)로 그립니다. 원 글꼴: github.com/google/fonts ofl/outfit, SIL OFL 1.1.
enum OutfitDigits {
    private static let outlines: [(CGFloat, String)] = [
        (53.95, "M27.07 64 Q19.32 64 13.2 59.91 Q7.08 55.83 3.54 48.58 Q0 41.33 0 31.92 Q0 22.51 3.49 15.31 Q6.99 8.11 13.06 4.07 Q19.14 0.02 26.9 0.02 Q34.74 0.02 40.85 4.06 Q46.96 8.11 50.45 15.31 Q53.95 22.52 53.95 32.02 Q53.95 41.49 50.45 48.71 Q46.96 55.92 40.9 59.96 Q34.83 64 27.07 64 Z M26.97 50.5 Q30.53 50.5 33.06 48.38 Q35.59 46.26 36.95 42.12 Q38.3 37.98 38.3 31.99 Q38.3 26.02 36.95 21.92 Q35.59 17.81 33.05 15.67 Q30.5 13.53 26.89 13.53 Q23.42 13.53 20.88 15.63 Q18.33 17.74 16.99 21.84 Q15.64 25.94 15.64 31.91 Q15.64 37.91 16.99 42.05 Q18.33 46.19 20.88 48.34 Q23.42 50.5 26.97 50.5 Z"),
        (27.23, "M11.78 62.99 L11.78 1.03 L27.23 1.03 L27.23 62.99 Z M0 14.03 L0 1.03 L26.35 1.03 L26.35 14.03 Z"),
        (46.21, "M0.37 54.5 L24.63 29.76 Q26.44 27.9 27.56 26.36 Q28.69 24.82 29.18 23.45 Q29.67 22.07 29.67 20.6 Q29.67 17.28 27.53 15.36 Q25.39 13.44 21.87 13.44 Q18.55 13.44 15.82 15.33 Q13.09 17.22 10.27 21.59 L0 12.48 Q3.78 6.34 9.65 3.18 Q15.51 0.02 23.07 0.02 Q29.8 0.02 34.71 2.46 Q39.61 4.89 42.27 9.38 Q44.92 13.88 44.92 19.99 Q44.92 23.64 43.97 26.76 Q43.02 29.87 40.9 32.88 Q38.78 35.9 35.33 39.27 L19.27 54.89 Z M0.37 62.99 L0.37 54.5 L13.42 49.99 L46.21 49.99 L46.21 62.99 Z"),
        (46.32, "M21.37 64 Q14.86 64 9.33 61.77 Q3.8 59.54 0 55.39 L9.9 45.62 Q11.47 47.9 14.6 49.33 Q17.72 50.76 21.13 50.76 Q24.04 50.76 26.25 49.75 Q28.47 48.75 29.74 46.87 Q31.01 44.99 31.01 42.39 Q31.01 39.75 29.71 37.89 Q28.41 36.03 25.99 35.04 Q23.58 34.04 20.21 34.04 Q18.51 34.04 16.62 34.26 Q14.73 34.48 13.61 34.92 L20.43 26.4 Q23.18 25.7 25.5 25.22 Q27.82 24.73 29.67 24.73 Q34.39 24.73 38.16 26.94 Q41.93 29.15 44.13 33.21 Q46.32 37.28 46.32 42.85 Q46.32 49.12 43.23 53.89 Q40.14 58.67 34.53 61.33 Q28.93 64 21.37 64 Z M13.61 34.92 L13.61 26.42 L27.99 9.53 L44.97 9.53 L30.09 26.42 Z M4.24 14.03 L4.24 1.03 L44.97 1.03 L44.97 9.53 L33.17 14.03 Z"),
        (50.41, "M0 41.8 L19.47 1.03 L36.21 1.03 L16.28 41.8 Z M0 50.34 L0 41.8 L4.61 37.34 L50.41 37.34 L50.41 50.34 Z M29.15 62.99 L29.15 25.72 L44.4 25.72 L44.4 62.99 Z"),
        (46.65, "M21.78 64 Q15.4 64 9.6 61.77 Q3.8 59.54 0 55.39 L9.96 45.62 Q11.54 47.9 14.64 49.33 Q17.74 50.76 21.22 50.76 Q24.28 50.76 26.5 49.69 Q28.73 48.62 30 46.62 Q31.27 44.62 31.27 41.95 Q31.27 39.24 29.98 37.21 Q28.69 35.18 26.32 34.04 Q23.95 32.91 20.69 32.91 Q17.72 32.91 15.2 33.76 Q12.67 34.61 10.71 36.1 L12.21 26.13 Q14.53 24.69 16.37 23.74 Q18.2 22.79 20.26 22.34 Q22.31 21.89 25.11 21.89 Q32.16 21.89 36.94 24.73 Q41.71 27.58 44.18 32.27 Q46.65 36.97 46.65 42.54 Q46.65 48.81 43.59 53.68 Q40.53 58.54 34.98 61.27 Q29.43 64 21.78 64 Z M10.71 36.1 L4.54 30.53 L7.65 1.03 L21.61 1.03 L18.4 29.56 Z M9.53 14.03 L7.65 1.03 L43.24 1.03 L43.24 14.03 Z"),
        (47.0, "M23.49 64 Q16.85 64 11.53 61.13 Q6.21 58.25 3.1 53.35 Q0 48.44 0 42.32 Q0 34.72 5.27 27.01 L23.01 1.03 L40.47 1.03 L20.34 28.93 L14.51 28.43 Q15.84 26.29 17.2 24.75 Q18.55 23.21 20.58 22.35 Q22.62 21.5 25.87 21.5 Q31.79 21.5 36.54 24.25 Q41.3 27.01 44.15 31.68 Q47 36.36 47 42.24 Q47 48.38 43.89 53.3 Q40.77 58.23 35.47 61.12 Q30.18 64 23.49 64 Z M23.49 50.76 Q25.96 50.76 27.89 49.61 Q29.83 48.46 30.93 46.43 Q32.03 44.4 32.03 41.84 Q32.03 39.29 30.93 37.27 Q29.83 35.24 27.89 34.11 Q25.96 32.97 23.49 32.97 Q21.02 32.97 19.09 34.12 Q17.15 35.27 16.06 37.28 Q14.97 39.29 14.97 41.84 Q14.97 44.4 16.06 46.43 Q17.15 48.46 19.09 49.61 Q21.02 50.76 23.49 50.76 Z"),
        (43.42, "M8.02 62.99 L28.27 9.57 L43.42 9.57 L24.01 62.99 Z M0 14.03 L0 1.03 L43.42 1.03 L43.42 9.57 L38.68 14.03 Z"),
        (45.36, "M22.68 64 Q15.8 64 10.71 61.63 Q5.62 59.26 2.81 55.13 Q0 51 0 45.71 Q0 41.21 1.72 37.66 Q3.43 34.11 6.53 31.79 Q9.64 29.48 13.66 28.69 L13.39 31.55 Q9.9 30.85 7.43 28.7 Q4.96 26.55 3.64 23.45 Q2.32 20.34 2.32 17.04 Q2.32 12.08 4.89 8.24 Q7.47 4.39 12.07 2.2 Q16.67 0 22.68 0 Q28.71 0 33.27 2.2 Q37.82 4.39 40.4 8.24 Q42.98 12.08 42.98 17.04 Q42.98 20.34 41.69 23.45 Q40.4 26.55 37.94 28.7 Q35.49 30.85 31.97 31.55 L31.64 28.69 Q35.75 29.48 38.84 31.79 Q41.93 34.11 43.65 37.66 Q45.36 41.21 45.36 45.71 Q45.36 51 42.56 55.13 Q39.77 59.26 34.67 61.63 Q29.56 64 22.68 64 Z M22.68 50.98 Q25 50.98 26.77 49.99 Q28.54 49.01 29.55 47.3 Q30.57 45.58 30.57 43.42 Q30.57 41.23 29.55 39.56 Q28.54 37.89 26.77 36.91 Q25 35.92 22.68 35.92 Q20.36 35.92 18.59 36.91 Q16.82 37.89 15.81 39.56 Q14.79 41.23 14.79 43.42 Q14.79 45.58 15.81 47.3 Q16.82 49.01 18.59 49.99 Q20.36 50.98 22.68 50.98 Z M22.68 24.84 Q25.35 24.84 27.04 23.15 Q28.73 21.46 28.73 18.86 Q28.73 16.19 27.04 14.44 Q25.35 12.7 22.68 12.7 Q20.04 12.7 18.3 14.38 Q16.56 16.06 16.56 18.73 Q16.56 21.33 18.3 23.09 Q20.04 24.84 22.68 24.84 Z"),
        (47.0, "M6.53 62.99 L26.68 35.09 L32.49 35.59 Q31.16 37.71 29.8 39.27 Q28.45 40.82 26.46 41.67 Q24.47 42.52 21.13 42.52 Q15.3 42.52 10.5 39.77 Q5.7 37.01 2.85 32.33 Q0 27.64 0 21.78 Q0 15.64 3.12 10.72 Q6.25 5.79 11.57 2.91 Q16.89 0.02 23.51 0.02 Q30.22 0.02 35.51 2.9 Q40.79 5.77 43.9 10.66 Q47 15.56 47 21.7 Q47 29.3 41.73 37.01 L23.99 62.99 Z M23.51 31.05 Q25.98 31.05 27.91 29.9 Q29.85 28.76 30.94 26.73 Q32.03 24.71 32.03 22.18 Q32.03 19.6 30.94 17.58 Q29.85 15.56 27.91 14.41 Q25.98 13.26 23.51 13.26 Q21.04 13.26 19.11 14.41 Q17.17 15.56 16.07 17.58 Q14.97 19.6 14.97 22.18 Q14.97 24.73 16.07 26.74 Q17.17 28.76 19.12 29.9 Q21.06 31.05 23.51 31.05 Z"),
    ]
    private static let digits: [(width: CGFloat, path: Path)] = outlines.map { ($0.0, parse($0.1)) }

    /// 숫자들을 5 간격으로 이어 붙인 경로와 전체 폭.
    static func path(for number: Int) -> (path: Path, width: CGFloat)? {
        var out = Path()
        var x: CGFloat = 0
        let chars = String(number).compactMap { $0.wholeNumberValue }
        guard !chars.isEmpty else { return nil }
        for (i, d) in chars.enumerated() {
            out.addPath(digits[d].path, transform: CGAffineTransform(translationX: x, y: 0))
            x += digits[d].width + (i < chars.count - 1 ? 5 : 0)
        }
        return (out, x)
    }

    /// M·L·Q·C·Z 만 쓰는 절대 좌표 경로(생성기가 그렇게 씀).
    private static func parse(_ d: String) -> Path {
        var p = Path()
        var nums: [CGFloat] = []
        var op: Character = " "
        func flush() {
            switch op {
            case "M": if nums.count >= 2 { p.move(to: CGPoint(x: nums[0], y: nums[1])) }
            case "L": if nums.count >= 2 { p.addLine(to: CGPoint(x: nums[0], y: nums[1])) }
            case "Q": if nums.count >= 4 { p.addQuadCurve(to: CGPoint(x: nums[2], y: nums[3]), control: CGPoint(x: nums[0], y: nums[1])) }
            case "C": if nums.count >= 6 { p.addCurve(to: CGPoint(x: nums[4], y: nums[5]), control1: CGPoint(x: nums[0], y: nums[1]), control2: CGPoint(x: nums[2], y: nums[3])) }
            case "Z": p.closeSubpath()
            default: break
            }
            nums.removeAll()
        }
        for token in d.split(separator: " ") {
            if let first = token.first, first.isLetter {
                flush()
                op = first
                if let v = Double(token.dropFirst()) { nums.append(CGFloat(v)) }
                if op == "Z" { flush(); op = " " }
            } else if let v = Double(token) {
                nums.append(CGFloat(v))
            }
        }
        flush()
        return p
    }
}

/// 버전별 실크 색(안드로이드 VersionLogo.kt 의 silkPalettes 와 같은 값) — 새 버전은 한 줄을 더하고, 미정인 버전은 Evo 색.
struct SilkPalette {
    let mint, cyan, blue, indigo, purple, gold, coral, pink: Color

    static let evo = SilkPalette(mint: Color(argb: 0xFF38EAA8), cyan: Color(argb: 0xFF25ACEA), blue: Color(argb: 0xFF0873F9), indigo: Color(argb: 0xFF2616D7),
                                 purple: Color(argb: 0xFF4925FB), gold: Color(argb: 0xFFFFE095), coral: Color(argb: 0xFFFF8B83), pink: Color(argb: 0xFFF24C9E))
    // 15 · iOS 출시와 외출·외박 승인 알림 — 새벽 하늘(하늘색·남색)에서 복숭앗빛 아침으로.
    static let dawn = SilkPalette(mint: Color(argb: 0xFF8FE3FF), cyan: Color(argb: 0xFF4FB3FF), blue: Color(argb: 0xFF3D7BFF), indigo: Color(argb: 0xFF1E2A8C),
                                  purple: Color(argb: 0xFF3A2E9E), gold: Color(argb: 0xFFFFD9A8), coral: Color(argb: 0xFFFF9E8A), pink: Color(argb: 0xFFE86AA6))

    static func palette(for major: Int) -> SilkPalette { major == 15 ? dawn : evo }
}

/// 'HiHana Evo 정보' — 설정 › 일반 › 정보처럼: 맨 위 아이콘·이름·설명 카드, 이름·버전·빌드 값 줄, 아래 목록.
/// 업데이트는 SideStore 로 — 새 버전이면 '업데이트'(SideStore 가 받아 설치), 'SideStore에 소스 추가'로 SideStore 안에서도 알림.
struct AboutView: View {
    @State private var updater = AppUpdater.shared
    /// 로고 연타 — 0.6초 안에 이어 누른 횟수, 다섯 번째에 오프닝(안드로이드 정보 화면과 같은 규칙).
    @State private var logoTaps = 0
    @State private var lastLogoTap = Date.distantPast
    @State private var logoBounce = 0
    @State private var opening = false
    @State private var feedback = false
    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 10) {
                    Image("AppLogo").resizable().frame(width: 60, height: 60)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        // 누를 때마다 살짝 눌렸다 튀어 오릅니다.
                        .keyframeAnimator(initialValue: CGFloat(1), trigger: logoBounce) { content, scale in
                            content.scaleEffect(scale)
                        } keyframes: { _ in
                            CubicKeyframe(0.9, duration: 0.06)
                            SpringKeyframe(1, duration: 0.45, spring: .init(response: 0.35, dampingRatio: 0.45))
                        }
                        .onTapGesture(perform: tapLogo)
                        .accessibilityHidden(true)
                    Text("HiHana Evo").font(.title2.bold())
                    Text("하나고 시간표·급식·게시판·신청을 한곳에서 보는 학생용 앱입니다.")
                        .font(.subheadline).foregroundStyle(.secondary)
                }
                .padding(.vertical, 8)
                .materialRow()
            }
            Section {
                LabeledContent("이름", value: "HiHana Evo").materialRow()
                LabeledContent("버전", value: appVersion).materialRow()
                LabeledContent("빌드", value: (Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String) ?? "").materialRow()
            }
            Section {
                if let u = updater.available {
                    Button("\(u.version) 업데이트") { AppUpdater.install(u) }.fontWeight(.semibold).materialRow()
                } else {
                    Button(updater.checking ? "확인 중…" : "업데이트 확인") { Task { await updater.check(force: true) } }
                        .disabled(updater.checking).materialRow()
                }
                // 사이드로딩 서명 만료(2026-12-03) — SideStore 로 깐 앱에만 보입니다. 이틀 이하면 주황색과 새로 고침 단추.
                if let e = SignExpiry.expiration, let left = SignExpiry.daysLeft() {
                    LabeledContent("서명 만료") {
                        Text("\(e.formatted(.dateTime.month().day().hour().minute().locale(Locale(identifier: "ko_KR")))) · \(left <= 0 ? "오늘" : "\(left)일 남음")")
                            .foregroundStyle(left <= 2 ? Color.orange : Color.secondary)
                    }.materialRow()
                    // SideStore 기록을 못 읽어 설치 때 값으로 물러났으면 그렇다고 — 새로 고쳤어도 이 날짜가 그대로일 수 있어서(2026-12-19).
                    if !SignExpiry.fromSideStore {
                        Text("SideStore 기록을 읽지 못해 설치할 때의 만료일을 보여 줍니다. SideStore에서 새로 고쳤다면 실제로는 이보다 늦습니다.")
                            .font(.footnote).foregroundStyle(.secondary).materialRow()
                    }
                    if left <= 2 && AppUpdater.hasSideStore {
                        Button("SideStore에서 새로 고침") { SignExpiry.openSideStore() }.materialRow()
                    }
                }
                Button("SideStore에 HiHana 소스 추가") { UIApplication.shared.open(AppUpdater.addSourceLink) }
                    .disabled(!AppUpdater.hasSideStore).materialRow()
            } header: { Text("업데이트") } footer: {
                if let u = updater.available {
                    Text(u.notes.isEmpty ? "누르면 SideStore가 새 버전을 받아 설치합니다. 앱 데이터는 그대로 남습니다." : u.notes)
                } else if let e = updater.lastError {
                    Text(e)
                } else if updater.upToDate {
                    Text("최신 버전이 설치되어 있습니다.")
                } else {
                    Text("SideStore에 소스를 한 번 추가해 두면 새 버전이 나왔을 때 SideStore에서도 알려 줍니다.")
                }
            }
            // 만든 사람·의견 보내기 — 이름은 본명 대신 GitHub 아이디(누르면 공개 저장소). 2026-12-02.
            Section("만든 사람") {
                Link(destination: URL(string: "https://github.com/Kyoohan/hihana-neo")!) {
                    LabeledContent("만든 사람", value: "Kyoohan").foregroundStyle(.primary)
                }.materialRow()
                Button("의견 보내기") { feedback = true }.materialRow()
            }
            Section {
                RouteLink("변경 사항", value: Route.changelog)
                RouteLink("개인정보 보호", value: Route.privacy)
                RouteLink("오픈소스 라이선스", value: Route.licenses)
                RouteLink("법적 고지", value: Route.legal)
            }
        }
        // 업데이트 뒤 '정보' 줄과 설정 톱니의 'N' 은 바뀐 점을 보러 이 화면에 들어오면 지웁니다 — 예전엔 설정 화면이 닫힐 때만 지워
        // 정보에 들어갔다 나와도(아이패드는 설정 목록이 그대로 떠 있어 끝내) 남아 있었습니다.
        .onAppear { if WhatsNew.shared.pending { WhatsNew.shared.markSeen() } }
        .sheet(isPresented: $feedback) { FeedbackView() }
        // 오프닝은 제 배경을 직접 그리고 끝에 그 배경이 걷히며 정보 화면이 드러나므로, 시트처럼 올라오지 않게 애니메이션 없이 띄웁니다.
        .fullScreenCover(isPresented: $opening) {
            EvoOpeningAuto { withoutAnimation { opening = false } }
                .presentationBackground(.clear)
        }
    }

    private func tapLogo() {
        let now = Date()
        logoTaps = now.timeIntervalSince(lastLogoTap) < 0.6 ? logoTaps + 1 : 1
        lastLogoTap = now
        logoBounce += 1
        UISelectionFeedbackGenerator().selectionChanged()
        if logoTaps >= 5 && !opening {
            logoTaps = 0
            withoutAnimation { opening = true }
        }
    }

    private func withoutAnimation(_ change: () -> Void) {
        var t = Transaction()
        t.disablesAnimations = true
        withTransaction(t, change)
    }
}

/// 변경 사항 — 큰 버전별로 묶고 묶음 머리에 그 버전의 로고. 13 이전은 안드로이드 앱(HiHana Neo)의 기록입니다.
struct ChangelogView: View {
    var body: some View {
        let groups = Dictionary(grouping: changelog, by: { String($0.version.split(separator: ".").first ?? "") })
        let order = changelog.map { String($0.version.split(separator: ".").first ?? "") }.reduce(into: [String]()) { if !$0.contains($1) { $0.append($1) } }
        List {
            ForEach(order, id: \.self) { major in
                Section {
                    ForEach(groups[major] ?? [], id: \.version) { entry in
                        VStack(alignment: .leading, spacing: 6) {
                            Text(entry.version == appVersion ? "\(entry.version) (설치됨)" : entry.version).font(.headline)
                            ForEach(Array(entry.items.enumerated()), id: \.offset) { _, line in
                                HStack(alignment: .top, spacing: 8) {
                                    Text("·").foregroundStyle(.secondary)
                                    Text(line).font(.subheadline).fixedSize(horizontal: false, vertical: true)
                                }
                            }
                        }
                        .padding(.vertical, 4)
                        .materialRow()
                    }
                } header: {
                    HStack(spacing: 12) {
                        VersionLogo(major: Int(major) ?? 0, size: 52)
                        VStack(alignment: .leading, spacing: 0) {
                            Text((Int(major) ?? 0) >= 14 ? "HiHana Evo" : "HiHana Neo · 안드로이드").font(.caption)
                            Text(major).font(.title2.weight(.heavy)).foregroundStyle(.primary)
                        }
                    }
                    .textCase(nil)
                    .padding(.vertical, 6)
                }
            }
        }
    }
}

/// 오픈소스 라이선스 — 아이폰판은 바깥 코드 라이브러리 없이 Apple 기본 프레임워크만 씁니다. 버전 로고 숫자는 Outfit(OFL) 윤곽.
struct LicensesView: View {
    private let libs: [(String, String, String)] = [
        ("SwiftUI · Foundation · WebKit · WidgetKit · ActivityKit", "Apple 플랫폼 기본 프레임워크", "https://developer.apple.com/documentation"),
        ("SF Symbols", "Apple — 앱 안 아이콘", "https://developer.apple.com/sf-symbols/"),
        ("Outfit", "SIL Open Font License 1.1 — 16부터 버전 로고의 숫자 모양", "https://github.com/Outfitio/Outfit-Fonts"),
    ]

    var body: some View {
        List {
            Section {
                ForEach(libs, id: \.0) { lib in
                    if let u = URL(string: lib.2) {
                        Link(destination: u) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(lib.0).foregroundStyle(Color.primary)
                                Text(lib.1).font(.footnote).foregroundStyle(Color.secondary)
                            }
                        }
                        .materialRow()
                    }
                }
            } footer: { Text("코드 라이브러리는 쓰지 않고, 글꼴 윤곽 하나만 가져다 씁니다.") }
        }
    }
}

/// 법적 고지 — 약관 형식(조·항·호). 제3조는 인공지능기본법 제31조의 사전 고지와 결과물 표시를 겸합니다.
struct LegalView: View {
    private let sections: [(String, [String])] = [
        ("제1조(서비스의 성격)", [
            "① HiHana Evo(이하 \"본 앱\"이라 합니다)는 하나고등학교 재학생의 편의를 위하여 개인이 제작·배포하는 비공식 애플리케이션으로서, 하나고등학교 및 하이하나 포털을 포함한 학교의 공식 정보시스템과 제휴하거나 그 승인을 받지 아니하였습니다.",
            "② \"하나고등학교\", \"하이하나\" 등의 명칭 및 이와 관련된 일체의 권리는 각 권리자에게 귀속됩니다.",
        ]),
        ("제2조(정보의 정확성)", [
            "① 본 앱이 제공하는 시간표, 급식, 학사일정, 게시물, 신청·예약 결과 등의 정보는 학교 정보시스템으로부터 수집하여 가공한 것으로서 원본과 상이하거나 반영이 지연될 수 있습니다. 이용자는 중요한 일정 및 신청·예약 결과를 반드시 학교의 공식 정보시스템을 통하여 확인하여야 합니다.",
            "② 본 앱이 학사일정에 따라 자동으로 조정하여 표시하는 일정(귀가 기간의 일정 표시를 포함합니다)은 학사일정의 등록 내용에 따르며, 실제 일정과 다를 수 있습니다.",
        ]),
        ("제3조(생성형 인공지능의 이용)", [
            "① 본 앱은 「인공지능 발전과 신뢰 기반 조성 등에 관한 기본법」 제31조에 따라 이 조의 사항을 고지합니다.",
            "② 본 앱의 게시물 요약 기능(게시판 목록의 한 줄 요약, 게시물 상세 화면의 요약, 새 게시물 알림의 요약 및 게시물에 적힌 일정을 뽑아 홈·학사일정에 표시하는 기능을 포함합니다), 데일리 브리핑 및 급식 특식 고르기(이하 \"AI 요약\"이라 합니다)는 생성형 인공지능을 이용하여 제공되며, AI 요약은 생성형 인공지능에 의하여 생성된 결과물입니다.",
            "③ AI 요약은 참고 목적으로만 제공되며, 본 앱은 그 정확성 및 완전성을 보증하지 아니합니다. 이용자는 중요한 사항(특히 AI 요약이 뽑아낸 일정의 날짜·시각)에 관하여 반드시 게시물 원문을 확인하여야 합니다.",
            "④ AI 요약은 Cloudflare, Inc.가 제공하는 Workers AI를 통하여 생성되며, 이를 위하여 게시물의 제목, 본문 및 본문에 포함된 이미지, 데일리 브리핑에 쓸 과목·일정 제목, 급식 메뉴 이름이 요약 서버로 전송됩니다. 이용자의 계정 정보, 학번 등 개인을 식별할 수 있는 정보는 전송되지 아니합니다.",
            "⑤ 생성된 AI 요약은 동일한 게시물을 열람하는 다른 이용자에게 제공하기 위하여 요약 서버에 최대 180일간 보관됩니다.",
            "⑥ 이용자는 설정의 게시판 메뉴에서 AI 요약과 AI 데일리 브리핑을 각각 사용하지 아니하도록 설정할 수 있으며, 이 경우 해당 내용은 요약 서버로 전송되지 아니합니다.",
            "⑦ 본 앱은 AI 요약 외의 기능에 생성형 인공지능을 이용하지 아니합니다.",
        ]),
        ("제4조(계정 정보 및 개인정보의 처리)", [
            "① 이용자가 입력한 하이하나 계정의 아이디 및 비밀번호는 이용자의 단말기 키체인에 암호화하여 저장되며, 로그인을 위하여 암호화된 통신(HTTPS)으로 하이하나 포털(hi.hana.hs.kr)에만 전송됩니다. 개발자는 이를 수집하거나 보관하지 아니합니다.",
            "② 제1항의 암호화에 사용되는 키는 iOS 의 보안 영역(Secure Enclave)이 보호하며, 본 앱 및 개발자는 이를 단말기 외부로 반출할 수 없습니다.",
            "③ 심야면학 서비스의 로그인 정보는 해당 서비스에만 전송되며, 단말기에는 로그인 상태의 유지에 필요한 정보만 암호화하여 저장됩니다.",
            "④ 제1항 및 제3항의 정보는 백업이나 기기 이전으로 다른 기기로 옮겨지지 아니합니다. 본 앱을 삭제한 뒤에도 키체인에 남는 정보는 본 앱을 다시 설치하여 처음 실행할 때 삭제됩니다.",
            "⑤ 본 앱은 광고 및 이용자의 행태를 추적·분석하는 도구를 포함하지 아니합니다.",
        ]),
        ("제4조의2(Google 클래스룸 연동)", [
            "① 이용자가 설정에서 클래스룸을 연결하면, 학교 Google 계정으로 실행되는 웹 앱(Apps Script)이 이용자 본인의 권한으로 수업 목록, 공지, 과제와 본인의 제출 상태, 수업 자료를 읽어 옵니다. 본 앱은 Google 계정의 비밀번호를 입력받거나 저장하지 아니합니다.",
            "② 읽어 온 내용은 단말기에서 만든 비밀키로 암호화되어 중계 서버를 거쳐 단말기로 전달되며, 중계 서버는 암호문만 보관하여 내용을 볼 수 없습니다. 클래스룸 정보는 단말기에만 저장됩니다.",
            "③ 본 앱은 클래스룸에 글을 쓰거나 과제를 제출하는 등 어떠한 변경도 하지 아니합니다.",
            "④ 이용자는 설정의 클래스룸 메뉴에서 언제든지 연결을 해제할 수 있으며, 이 경우 단말기에 저장된 클래스룸 정보와 중계 서버의 사본이 삭제됩니다.",
        ]),
        ("제5조(정보의 출처)", [
            "본 앱이 제공하는 정보의 출처는 다음 각 호와 같습니다.",
            "1. 시간표, 학사일정, 게시판, 신청 및 도서관: 하이하나 포털(hi.hana.hs.kr)",
            "1의2. 클래스룸 공지·과제·자료: Google 클래스룸(이용자가 연결한 경우에 한함)",
            "2. 급식 식단: 하나고등학교 홈페이지(www.hana.hs.kr)",
            "3. 급식의 열량, 영양성분 및 원산지: 나이스 교육정보 개방 포털(open.neis.go.kr)",
            "4. 심야면학 좌석 및 신청 현황: 심야면학 신청 사이트(midnight-study.vercel.app)",
            "5. 날씨: 기상청 단기예보(공공데이터포털)를 요약 서버를 거쳐 제공하고, 기상청 서비스 장애 시에는 Open-Meteo(open-meteo.com)의 예보로 대신하며, 이 과정에서 이용자의 위치 등 어떠한 정보도 전송되지 아니합니다",
        ]),
        ("제6조(책임의 제한)", [
            "① 본 앱은 무상으로 제공되며, 개발자는 본 앱이 중단 없이 또는 오류 없이 작동함을 보증하지 아니합니다.",
            "② 개발자는 이용자가 본 앱에 표시된 정보에 의존함으로써 발생한 신청 누락, 일정 착오 그 밖의 손해에 대하여, 개발자의 고의 또는 중대한 과실이 없는 한 책임을 지지 아니합니다.",
        ]),
    ]

    var body: some View {
        List {
            ForEach(sections, id: \.0) { title, items in
                Section(title) {
                    VStack(alignment: .leading, spacing: 8) {
                        ForEach(Array(items.enumerated()), id: \.offset) { _, line in
                            let (marker, rest) = split(line)
                            HStack(alignment: .top, spacing: 6) {
                                if let marker { Text(marker).frame(minWidth: 18, alignment: .leading) }
                                Text(rest).fixedSize(horizontal: false, vertical: true)
                            }
                            .font(.subheadline)
                        }
                    }
                    .padding(.vertical, 4)
                    .materialRow()
                }
            }
        }
    }

    /// 항·호 번호(①, 1.)를 떼어 왼쪽 칸에.
    private func split(_ line: String) -> (String?, String) {
        if let f = line.unicodeScalars.first, (0x2460...0x2473).contains(f.value) { return (String(f), String(line.dropFirst()).trimmingCharacters(in: .whitespaces)) }
        if let r = line.range(of: #"^(\d+(의\d+)?\.)\s+"#, options: .regularExpression) {
            return (String(line[r]).trimmingCharacters(in: .whitespaces), String(line[r.upperBound...]))
        }
        return (nil, line)
    }
}
