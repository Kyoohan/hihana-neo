import AVFoundation
import SwiftUI
import UIKit

/// 17.0 투어 첫 장의 소개 영상 — 앱에 든 파일(Resources/tour-17.mp4, 1.3MB)을 소리 없이 되풀이해 틉니다. 짧고 작아서 오프닝 영상과 달리
/// 받지 않고 앱에 넣었습니다(인터넷 없이도 나옴). 안드로이드 TourFilm.kt 와 같은 동작입니다.
/// 지금 보고 있는 장이고 앱이 앞에 있을 때만 재생합니다. 동작 줄이기를 켰거나 파일이 없으면 17 로고 정지 화면.
struct TourFilm: View {
    let active: Bool
    @Environment(\.accessibilityReduceMotion) private var reduce
    @Environment(\.scenePhase) private var phase

    var body: some View {
        ZStack {
            Color(argb: 0xFF1B1147)
            if !reduce, let url = Bundle.main.url(forResource: "tour-17", withExtension: "mp4") {
                FilmLayer(url: url, playing: active && phase == .active)
            } else {
                VersionLogo(major: 17, size: 168)
            }
        }
        .aspectRatio(1080 / 1200, contentMode: .fit)
        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityAddTraits(.isImage)
    }
}

private struct FilmLayer: UIViewRepresentable {
    let url: URL
    let playing: Bool

    final class PlayerView: UIView {
        override static var layerClass: AnyClass { AVPlayerLayer.self }
        var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
        var looper: AVPlayerLooper?
    }

    func makeUIView(context: Context) -> PlayerView {
        let v = PlayerView()
        let player = AVQueuePlayer()
        player.isMuted = true
        player.preventsDisplaySleepDuringVideoPlayback = false
        // 소리 없는 영상이라 다른 앱 음악을 끊지 않게.
        try? AVAudioSession.sharedInstance().setCategory(.ambient, options: [.mixWithOthers])
        v.looper = AVPlayerLooper(player: player, templateItem: AVPlayerItem(url: url))
        v.playerLayer.player = player
        v.playerLayer.videoGravity = .resizeAspectFill
        return v
    }

    func updateUIView(_ v: PlayerView, context: Context) {
        if playing { v.playerLayer.player?.play() } else { v.playerLayer.player?.pause() }
    }

    static func dismantleUIView(_ v: PlayerView, coordinator: ()) {
        v.playerLayer.player?.pause()
        v.looper?.disableLooping()
        v.playerLayer.player = nil
    }
}
