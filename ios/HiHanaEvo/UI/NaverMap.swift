import UIKit

/// 네이버 지도 앱 열기 — 안드로이드 NaverMap.kt 와 같음(2026-12-22). 길찾기 링크(nmap://route)는 도착지 좌표가 꼭 있어야 해서,
/// 장소 이름으로 찾은 결과를 열고 길찾기는 네이버 지도에서 누릅니다. 앱이 없으면 네이버 지도 웹.
enum NaverMap {
    private static func encode(_ s: String) -> String {
        let unreserved = CharacterSet(charactersIn: "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._")
        return s.trimmingCharacters(in: .whitespacesAndNewlines).addingPercentEncoding(withAllowedCharacters: unreserved) ?? ""
    }

    /// [appID] 는 네이버 지도가 요구하는 부르는 앱의 ID.
    static func appURL(_ place: String, appID: String) -> URL { URL(string: "nmap://search?query=\(encode(place))&appname=\(encode(appID))")! }
    static func webURL(_ place: String) -> URL { URL(string: "https://map.naver.com/p/search/\(encode(place))")! }

    @MainActor static func open(_ place: String) {
        UIApplication.shared.open(appURL(place, appID: Bundle.main.bundleIdentifier ?? "HiHanaEvo")) { opened in
            if !opened { UIApplication.shared.open(webURL(place)) }
        }
    }
}
