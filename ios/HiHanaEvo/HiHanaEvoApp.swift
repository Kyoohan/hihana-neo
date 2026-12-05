import SwiftUI
import UserNotifications

@main
struct HiHanaEvoApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    @State private var model: AppModel

    init() {
        Keychain.wipeIfFreshInstall()
        LiveSchedule.seedDefault()
        let model = AppModel()
        AppModel.current = model
        _model = State(initialValue: model)
        #if DEBUG
        // 시뮬레이터 확인용 — 키체인에 쓰고 읽히는지(값은 남기지 않음).
        if CommandLine.arguments.contains("-keychainCheck") {
            let ok = Keychain.set("x", for: "selftest") && Keychain.get("selftest") == "x"
            Keychain.remove("selftest")
            print("KEYCHAIN_CHECK", ok ? "ok" : "fail")
        }
        #endif
    }

    var body: some Scene {
        WindowGroup {
            RootView().environment(model)
        }
    }
}

/// 백그라운드 새로 고침 등록과 알림 — 알림을 누르면 그 화면으로.
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        BackgroundWork.register()
        BackgroundWork.scheduleRefresh()
        UNUserNotificationCenter.current().delegate = self
        // 사이드로딩 서명 만료 하루 전·당일 알림(2026-12-03).
        SignExpiry.schedule()
        #if DEBUG
        LiveDayTest.startIfAsked()
        #endif
        return true
    }

    /// 앱을 보고 있을 때 온 브리핑·게시판 알림은 배너로(알리미는 Notifier 가 앞에 있을 땐 아예 만들지 않습니다).
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .list]
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        let info = response.notification.request.content.userInfo
        let id = response.notification.request.identifier
        await MainActor.run {
            let nav = Navigator.shared
            // 떠 있던 시트(내 일정 편집·계정 연결 등)는 닫습니다 — 안 닫으면 옮겨 간 화면이 시트 뒤에 가려졌습니다.
            nav.sheet = nil
            switch info["open"] as? String {
            case "alim":
                // 아이패드는 사이드바의 그 칸으로(홈 스택에 쌓으면 사이드바엔 '홈'이 고른 채로 보였습니다).
                if isPad { nav.open(.alim) } else { nav.tab = .home; nav.paths[.home] = [.alim] }
            case "outing":
                if isPad { nav.open(.history(.outing)) } else { nav.tab = .home; nav.paths[.home] = [.history(.outing)] }
            case "post":
                if let url = info["url"] as? String {
                    if isPad { nav.tab = .board; nav.select(.boardPost(url: url, title: nil)) }
                    else { nav.tab = .home; nav.paths[.home] = [.boardPost(url: url, title: nil)] }
                }
            case "board":
                // 여러 새 글을 묶은 알림 — 그 게시판 목록으로(안드로이드 BoardNotifier 와 같게, 2026-12-02 점검).
                if let raw = info["board"] as? Int, let c = BoardCategory(rawValue: raw) { AppModel.current?.selectBoard(c) }
                if isPad { nav.open(.board) } else { nav.tab = .home; nav.paths[.home] = [.board] }
            case "sidestore":
                // 서명 만료 알림 — SideStore 에서 새로 고치도록 바로 엽니다(2026-12-03).
                SignExpiry.openSideStore()
            case "notice":
                // 앱 공지(2026-12-02) — 옮겨 갈 화면은 없고, 앱이 앞으로 오면 RootView.checkPrompts 가 아직 닫지 않은 그 공지를 팝업으로 띄웁니다.
                break
            default:
                // 데일리 브리핑 — 홈 맨 위의 브리핑으로.
                if id.hasPrefix("brief-") { nav.tab = .home; nav.paths[.home] = [] }
            }
        }
    }
}
