import XCTest
@testable import HiHanaEvo

final class AppUpdateTests: XCTestCase {
    func testVersionOrder() {
        XCTAssertTrue(AppUpdater.isNewer("14.10", than: "14.9"))
        XCTAssertTrue(AppUpdater.isNewer("15.0", than: "14.4"))
        XCTAssertFalse(AppUpdater.isNewer("14.4", than: "14.4"))
        XCTAssertFalse(AppUpdater.isNewer("14.3", than: "14.4"))
    }

    func testParsePicksIPAOnlyWhenNewer() {
        let o: [String: Any] = ["tag_name": "v14.5", "html_url": "https://github.com/Kyoohan/hihana-neo/releases/tag/v14.5", "body": "고침\n둘째 줄",
                                "assets": [["name": "hihana-neo-14.5.apk", "browser_download_url": "https://x/a.apk"],
                                           ["name": "hihana-neo-14.5-ios.ipa", "browser_download_url": "https://x/b.ipa"]]]
        let u = AppUpdater.parse(o, installed: "14.4")
        XCTAssertEqual(u?.version, "14.5")
        XCTAssertEqual(u?.ipa.absoluteString, "https://x/b.ipa")
        XCTAssertNil(AppUpdater.parse(o, installed: "14.5"))
        var noIPA = o; noIPA["assets"] = [["name": "a.apk", "browser_download_url": "https://x/a.apk"]]
        XCTAssertNil(AppUpdater.parse(noIPA, installed: "14.4"), "안드로이드만 올린 릴리스는 아이폰에 알리지 않습니다")
    }

    func testInstallLinkEncodesURL() {
        let u = AppUpdate(version: "14.5", ipa: URL(string: "https://github.com/Kyoohan/hihana-neo/releases/download/v14.5/hihana-neo-14.5-ios.ipa")!,
                          page: URL(string: "https://github.com")!, notes: "")
        let link = AppUpdater.installLink(u)
        XCTAssertEqual(link.scheme, "sidestore")
        XCTAssertEqual(link.host, "install")
        XCTAssertEqual(URLComponents(url: link, resolvingAgainstBaseURL: false)?.queryItems?.first?.value, u.ipa.absoluteString)
    }
}

final class RemoteNoticeTests: XCTestCase {
    private let today = LocalDate(year: 2026, month: 11, day: 23)
    private func notice(_ extra: [String: Any] = [:]) -> [String: Any] {
        ["id": "2026-11-23T07:25:18Z", "title": "(중요) 업데이트 요망", "body": "최신 업데이트(14.5)를 설치하세요"].merging(extra) { $1 }
    }

    func testBelowHidesFromUpdatedApps() {
        XCTAssertNil(RemoteNoticeStore.parse(notice(["below": "14.5"]), today: today, version: "15.0"))
        XCTAssertNil(RemoteNoticeStore.parse(notice(["below": "14.5"]), today: today, version: "14.5"))
        XCTAssertNotNil(RemoteNoticeStore.parse(notice(["below": "14.5"]), today: today, version: "14.4"))
    }

    func testWithoutBelowShowsToEveryone() {
        XCTAssertNotNil(RemoteNoticeStore.parse(notice(), today: today, version: "15.0", audience: .release))
    }

    /// 대상 빌드(2026-12-02) — 안드로이드와 같게: dev 는 개발만, public 은 정식만, 모르는 값은 띄우지 않음.
    func testAudience() {
        func shown(_ to: String, _ a: NoticeAudience) -> Bool {
            RemoteNoticeStore.parse(notice(["to": to]), today: today, version: "15.0", audience: a) != nil
        }
        XCTAssertTrue(shown("dev", .dev)); XCTAssertFalse(shown("dev", .release))
        XCTAssertFalse(shown("public", .dev)); XCTAssertTrue(shown("public", .release))
        XCTAssertFalse(shown("beta", .dev)); XCTAssertFalse(shown("beta", .release))
    }

    func testOS() {
        XCTAssertNil(RemoteNoticeStore.parse(notice(["os": "android"]), today: today, version: "15.0", audience: .release))
        XCTAssertNotNil(RemoteNoticeStore.parse(notice(["os": "ios"]), today: today, version: "15.0", audience: .release))
    }

    /// action "update" 는 링크를 쓰지 않고 버튼 기본 글자가 '업데이트', 나머지 칸은 참일 때만 켜짐.
    func testActionAndFlags() {
        let n = RemoteNoticeStore.parse(notice(["action": "update", "link": "https://example.com", "urgent": true, "repeat": true, "push": true]),
                                        today: today, version: "15.0", audience: .release)
        XCTAssertEqual(n?.update, true)
        XCTAssertNil(n?.link)
        XCTAssertEqual(n?.button, "업데이트")
        XCTAssertEqual(n?.urgent, true); XCTAssertEqual(n?.repeats, true); XCTAssertEqual(n?.push, true)
        XCTAssertEqual(n?.displayTitle.hasPrefix("⚠︎"), true)
        let plain = RemoteNoticeStore.parse(notice(["link": "https://example.com"]), today: today, version: "15.0", audience: .release)
        XCTAssertEqual(plain?.update, false); XCTAssertEqual(plain?.button, "열기"); XCTAssertEqual(plain?.repeats, false)
    }

    /// 번호는 하나를 같이 쓰고 한쪽만 바뀐 버전은 건너뜀 — 안드로이드만 낸 15.3 뒤에 있는 아이폰 15.2 를 찾습니다.
    func testBestSkipsOtherPlatformReleases() {
        func rel(_ tag: String, _ asset: String, draft: Bool = false) -> [String: Any] {
            ["tag_name": tag, "draft": draft, "body": "",
             "assets": [["name": asset, "browser_download_url": "https://example.com/\(asset)"]]]
        }
        let list = [rel("v15.4", "a.ipa", draft: true), rel("v15.3", "a.apk"), rel("v15.2", "a.ipa"), rel("v15.1", "a.ipa")]
        XCTAssertEqual(AppUpdater.best(list, installed: "15.1")?.version, "15.2")
        XCTAssertNil(AppUpdater.best(list, installed: "15.2"))
    }

    func testNotesForThisPlatform() {
        let body = "아이패드 화면을 다듬었습니다.\n- [iOS] 잠금 화면 현황 배경\n- [안드로이드] 위젯 글자 크기\n- 공통 수정"
        XCTAssertEqual(AppUpdater.notesForThisPlatform(body), "아이패드 화면을 다듬었습니다.\n- 잠금 화면 현황 배경\n- 공통 수정")
    }

    /// 사용 중지 버전 판단(2026-12-02) — 숫자만 비교, 꼬리("-dev")는 떼고, 문구가 없으면 기본 문구.
    func testVersionPolicyEvaluate() {
        let below: [String: Any] = ["id": "x", "blockBelow": "16.0"]
        XCTAssertEqual(VersionPolicy.evaluate(below, version: "15.5"), VersionPolicy.defaultMessage)
        XCTAssertEqual(VersionPolicy.evaluate(below, version: "15.5-dev"), VersionPolicy.defaultMessage)
        XCTAssertNil(VersionPolicy.evaluate(below, version: "16.0"))
        XCTAssertNil(VersionPolicy.evaluate(below, version: "16.1"))
        let list: [String: Any] = ["id": "x", "versions": ["15.4", "15.5"], "message": "15.5는 좌석 신청 오류로 중지했습니다"]
        XCTAssertEqual(VersionPolicy.evaluate(list, version: "15.5"), "15.5는 좌석 신청 오류로 중지했습니다")
        XCTAssertEqual(VersionPolicy.evaluate(list, version: "15.5.0"), "15.5는 좌석 신청 오류로 중지했습니다")
        XCTAssertNil(VersionPolicy.evaluate(list, version: "15.6"))
        XCTAssertNil(VersionPolicy.evaluate(["id": "x"], version: "15.5"))
    }
}
