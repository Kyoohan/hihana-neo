import Foundation

/*
 * 하나뉴스 — 학교 홈페이지(hana.hs.kr, 공개·로그인 없음)의 '하나뉴스' 게시판을 읽기만 합니다. 안드로이드와 같은 규칙(명세 SPEC.md).
 * 목록 GET /board/hananewsList.do?pageIndex=N (N=1부터, 한 쪽 9개, 최신순) — div.galleryBoxList 안의 div.box 반복.
 * 본문 GET /board/hananewsDetail.do?bbs_idx=<번호> — span.title · span.date · span.look, 내용은 div.detailTxtArea.
 * 포털(hi.hana.hs.kr)이 아니라 홈페이지라 PortalClient 의 세션·쿠키·버전 차단과 섞지 않습니다. 앱의 공용 쿠키 저장소는
 * 포털 웹 화면에 '도메인에 hana.hs.kr 이 든 쿠키'를 모두 넘기므로(PortalClient.sessionCookies), 홈페이지 쿠키가 거기 섞이지
 * 않게 쿠키를 받지도 보내지도 않는 따로 된 세션을 씁니다.
 */

/// 목록의 글 하나.
struct HanaNewsItem: Codable, Hashable, Identifiable {
    let id: Int
    let title: String
    /// 홈페이지가 '...'로 잘라 둔 앞부분 — 비어 있으면 nil.
    let excerpt: String?
    let date: LocalDate?
    /// 대표 사진 — 홈페이지의 '사진 없음' 그림(noImg.jpg)이면 nil.
    let image: URL?
}

/// 목록 한 쪽 — [isLast] 면 다음 쪽이 없습니다.
struct HanaNewsPage: Codable, Equatable {
    let items: [HanaNewsItem]
    let isLast: Bool
}

/// 본문의 한 덩이 — 문단 글, 사진, 빈 줄(`<p><br></p>`, 이어진 빈 줄은 하나로).
enum HanaNewsBlock: Hashable {
    case text(String)
    case image(URL)
    case gap
}

/// 본문.
struct HanaNewsPost: Equatable {
    let id: Int
    let title: String
    let date: LocalDate?
    let views: Int?
    let blocks: [HanaNewsBlock]
}

/// 받기 — 쿠키 없는 따로 된 세션, 평범한 모바일 브라우저 User-Agent.
enum HanaNewsAPI {
    static let base = "https://hana.hs.kr"
    /// 사진은 홈페이지가 www 주소로 적어 둡니다 — 상대 경로면 이 앞에 붙입니다.
    static let imageBase = "https://www.hana.hs.kr"
    static let userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1"

    static let session: URLSession = {
        let c = URLSessionConfiguration.ephemeral
        c.httpCookieStorage = nil
        c.httpShouldSetCookies = false
        c.httpCookieAcceptPolicy = .never
        c.timeoutIntervalForRequest = 15
        return URLSession(configuration: c)
    }()

    struct Failure: LocalizedError { var errorDescription: String? { "불러오지 못했습니다" } }

    static func listURL(page: Int) -> URL { URL(string: "\(base)/board/hananewsList.do?pageIndex=\(page)")! }
    static func detailURL(_ id: Int) -> URL { URL(string: "\(base)/board/hananewsDetail.do?bbs_idx=\(id)")! }

    static func list(page: Int) async throws -> HanaNewsPage {
        HanaNewsParser.parseList(try await get(listURL(page: page)))
    }

    static func post(_ id: Int) async throws -> HanaNewsPost {
        let html = try await get(detailURL(id))
        guard let post = HanaNewsParser.parseDetail(html, id: id) else { throw Failure() }
        return post
    }

    private static func get(_ url: URL) async throws -> String {
        var req = URLRequest(url: url)
        req.setValue(userAgent, forHTTPHeaderField: "User-Agent")
        req.setValue("text/html,application/xhtml+xml,*/*;q=0.8", forHTTPHeaderField: "Accept")
        req.setValue("ko-KR,ko;q=0.9", forHTTPHeaderField: "Accept-Language")
        let (data, resp) = try await session.data(for: req)
        guard (resp as? HTTPURLResponse)?.statusCode == 200 else { throw Failure() }
        return String(decoding: data, as: UTF8.self)
    }
}

/// 1쪽 목록만 30분 — 다시 들어오면 이것을 먼저 보여 주고, 지났으면 뒤에서 새로 받습니다. 본문은 캐시하지 않습니다.
enum HanaNewsCache {
    static let name = "hananews_page1"
    static let ttl: TimeInterval = 30 * 60

    static func read() -> (page: HanaNewsPage, fresh: Bool)? {
        guard let e = JSONCache.read(HanaNewsPage.self, name) else { return nil }
        return (e.value, JSONCache.isFresh(e.at, ttl: ttl))
    }

    static func write(_ page: HanaNewsPage) {
        guard !page.items.isEmpty else { return }
        JSONCache.write(page, name)
    }
}

// MARK: - 읽기

enum HanaNewsParser {
    static let pageSize = 9

    /// 목록 한 쪽. 받은 글이 9개보다 적거나, 쪽 번호 줄에서 지금 쪽이 마지막 쪽이면 끝입니다.
    static func parseList(_ html: String) -> HanaNewsPage {
        let start = html.range(of: "galleryBoxList")?.upperBound ?? html.startIndex
        let paging = html.range(of: "pagingArea", range: start..<html.endIndex)
        let area = String(html[start..<(paging?.lowerBound ?? html.endIndex)])

        // div.box 마다 한 덩이 — 다음 box 가 시작하는 곳까지.
        let boxRe = regex(#"<div[^>]*\bclass\s*=\s*"box(?:\s[^"]*)?""#)
        let starts = boxRe.matches(in: area, range: NSRange(area.startIndex..., in: area)).compactMap { Range($0.range, in: area)?.lowerBound }
        var items: [HanaNewsItem] = []
        var seen = Set<Int>()
        for (i, s) in starts.enumerated() {
            let e = i + 1 < starts.count ? starts[i + 1] : area.endIndex
            let box = String(area[s..<e])
            guard let id = first(#"moveDetail\(\s*'?(\d+)'?\s*\)"#, in: box).flatMap({ Int($0) }), seen.insert(id).inserted else { continue }
            let title = text(first(#"<span[^>]*class\s*=\s*"boxTitle"[^>]*>(.*?)</span>"#, in: box) ?? "")
            let txt = box.range(of: "boxTxt").map { String(box[$0.upperBound...]) } ?? box
            let excerpt = text(first(#"<p[^>]*>(.*?)</p>"#, in: txt) ?? "")
            items.append(HanaNewsItem(
                id: id,
                title: title.isEmpty ? "(제목 없음)" : title,
                excerpt: excerpt.isEmpty ? nil : excerpt,
                date: first(#"class\s*=\s*"date"[^>]*>(.*?)</span>"#, in: box).flatMap { date(text($0)) },
                image: imageURL(first(#"<img[^>]*?\ssrc\s*=\s*["']([^"']*)["']"#, in: box))))
        }

        var isLast = items.count < pageSize
        if let paging {
            let bar = String(html[paging.upperBound...].prefix(4000))
            let current = first(#"<a[^>]*class\s*=\s*"on"[^>]*>\s*(\d+)\s*</a>"#, in: bar).flatMap { Int($0) }
            let last = first(#"class\s*=\s*"[^"]*\blast\b[^"]*"[^>]*movePage\(\s*(\d+)\s*\)"#, in: bar).flatMap { Int($0) }
            if let current, let last, current >= last { isLast = true }
        }
        return HanaNewsPage(items: items, isLast: isLast)
    }

    /// 본문. 제목도 내용도 못 찾으면 nil(다른 화면·오류 페이지).
    static func parseDetail(_ html: String, id: Int) -> HanaNewsPost? {
        // 머리글에도 빈 span.title 이 있어 본문 영역(detailPage)부터 찾습니다.
        let page = html.range(of: "detailPage").map { String(html[$0.upperBound...]) } ?? html
        let titles = all(#"<span[^>]*class\s*=\s*"title(?:\s[^"]*)?"[^>]*>(.*?)</span>"#, in: page).map(text)
        let title = titles.first { !$0.isEmpty } ?? ""
        let posted = first(#"<span[^>]*class\s*=\s*"date"[^>]*>(.*?)</span>"#, in: page).flatMap { date(text($0)) }
        let views = first(#"<span[^>]*class\s*=\s*"look"[^>]*>(.*?)</span>"#, in: page)
            .flatMap { first(#"(\d[\d,]*)"#, in: text($0)) }
            .flatMap { Int($0.replacingOccurrences(of: ",", with: "")) }
        let body = content(page).map { blocks($0) } ?? []
        if title.isEmpty && body.isEmpty { return nil }
        return HanaNewsPost(id: id, title: title.isEmpty ? "(제목 없음)" : title, date: posted, views: views, blocks: body)
    }

    /// div.detailTxtArea 의 안쪽 HTML — 안에 div 가 겹쳐 있어도 짝을 맞춰 닫히는 곳까지.
    static func content(_ html: String) -> String? {
        guard let open = regex(#"<div[^>]*class\s*=\s*"detailTxtArea(?:\s[^"]*)?"[^>]*>"#)
            .firstMatch(in: html, range: NSRange(html.startIndex..., in: html)),
              let openRange = Range(open.range, in: html) else { return nil }
        let rest = String(html[openRange.upperBound...])
        var depth = 1
        for m in regex(#"<(/?)div\b[^>]*>"#).matches(in: rest, range: NSRange(rest.startIndex..., in: rest)) {
            guard let closing = Range(m.range(at: 1), in: rest), let whole = Range(m.range, in: rest) else { continue }
            depth += rest[closing].isEmpty ? 1 : -1
            if depth == 0 { return String(rest[..<whole.lowerBound]) }
        }
        return rest
    }

    /// 본문 HTML → 덩이 목록. `<p>` · `<div>` 같은 덩이 태그마다 문단을 끊고, `<br>` 은 문단 안 줄바꿈, `<img>` 는 사진 한 덩이.
    /// 표·목록 같은 그 밖의 태그는 글자만 남겨 문단으로(표는 한 줄이 한 문단).
    static func blocks(_ html: String) -> [HanaNewsBlock] {
        let cleaned = html
            .replacingOccurrences(of: #"(?is)<(script|style)[^>]*>.*?</\1>"#, with: "", options: .regularExpression)
            .replacingOccurrences(of: #"(?s)<!--.*?-->"#, with: "", options: .regularExpression)
        let tagRe = regex(#"<(/?)([a-zA-Z][a-zA-Z0-9]*)([^>]*)>"#)
        let blockTags: Set<String> = ["p", "div", "li", "ul", "ol", "tr", "table", "tbody", "thead", "h1", "h2", "h3", "h4", "h5", "h6",
                                      "blockquote", "section", "article", "figure", "figcaption", "pre", "dl", "dt", "dd", "hr"]
        var out: [HanaNewsBlock] = []
        var buffer = ""
        // 지금 문단에 글이나 사진이 있었는지 — 사진만 있던 문단(<p><img><br></p>)이 닫힐 때 빈 줄을 만들지 않게.
        var hadContent = false

        func flush(closingParagraph: Bool) {
            let t = paragraph(buffer)
            if !t.isEmpty {
                out.append(.text(t))
            } else if closingParagraph && !hadContent {
                out.append(.gap)
            }
            buffer = ""
            hadContent = false
        }

        var last = cleaned.startIndex
        for m in tagRe.matches(in: cleaned, range: NSRange(cleaned.startIndex..., in: cleaned)) {
            guard let whole = Range(m.range, in: cleaned), let slash = Range(m.range(at: 1), in: cleaned),
                  let nameR = Range(m.range(at: 2), in: cleaned), let attrsR = Range(m.range(at: 3), in: cleaned) else { continue }
            // 소스의 줄바꿈·들여쓰기는 빈칸 하나 — 줄바꿈은 <br> 로만.
            buffer += cleaned[last..<whole.lowerBound].replacingOccurrences(of: #"[ \t\r\n\f]+"#, with: " ", options: .regularExpression)
            last = whole.upperBound
            let name = cleaned[nameR].lowercased()
            let closing = !cleaned[slash].isEmpty
            switch name {
            case "br":
                buffer += "\n"
            case "img":
                if let url = imageURL(attribute("src", in: String(cleaned[attrsR]))) {
                    let t = paragraph(buffer)
                    if !t.isEmpty { out.append(.text(t)) }
                    buffer = ""
                    out.append(.image(url))
                    hadContent = true
                }
            case "td", "th":
                if closing { buffer += " " }
            case "p":
                if closing { flush(closingParagraph: true) } else { flush(closingParagraph: false) }
            default:
                if blockTags.contains(name) { flush(closingParagraph: false) }
            }
        }
        buffer += cleaned[last...].replacingOccurrences(of: #"[ \t\r\n\f]+"#, with: " ", options: .regularExpression)
        flush(closingParagraph: false)

        // 이어진 빈 줄은 하나로, 맨 앞·맨 뒤 빈 줄은 뺍니다.
        var merged: [HanaNewsBlock] = []
        for b in out where !(b == .gap && (merged.isEmpty || merged.last == .gap)) { merged.append(b) }
        while merged.last == .gap { merged.removeLast() }
        return merged
    }

    // MARK: 도우미

    /// 사진 주소 — 상대 경로면 홈페이지(www) 주소를 붙이고, http 는 https 로. 홈페이지의 '사진 없음' 그림이면 nil.
    static func imageURL(_ src: String?) -> URL? {
        guard let raw = src.map({ HTML.unescape($0).trimmingCharacters(in: .whitespacesAndNewlines) }), !raw.isEmpty,
              !raw.lowercased().hasPrefix("data:") else { return nil }
        if raw.lowercased().hasSuffix("/noimg.jpg") || raw.lowercased() == "noimg.jpg" { return nil }
        let encoded = URL(string: raw) != nil ? raw : (raw.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? raw)
        guard let base = URL(string: HanaNewsAPI.imageBase + "/board/"), let resolved = URL(string: encoded, relativeTo: base)?.absoluteURL,
              var c = URLComponents(url: resolved, resolvingAgainstBaseURL: false), c.host != nil else { return nil }
        if c.scheme?.lowercased() == "http" { c.scheme = "https" }
        guard c.scheme?.lowercased() == "https" else { return nil }
        return c.url
    }

    /// "2026.12.01" → 날짜.
    static func date(_ s: String) -> LocalDate? {
        guard let m = regex(#"(\d{4})\s*[.\-/]\s*(\d{1,2})\s*[.\-/]\s*(\d{1,2})"#).firstMatch(in: s, range: NSRange(s.startIndex..., in: s)) else { return nil }
        func g(_ i: Int) -> Int? { Range(m.range(at: i), in: s).flatMap { Int(s[$0]) } }
        guard let y = g(1), let mo = g(2), let d = g(3), (1...12).contains(mo), (1...31).contains(d) else { return nil }
        return LocalDate(year: y, month: mo, day: d)
    }

    /// 태그를 지우고 엔티티를 풀어 한 줄로(제목·요약·날짜).
    static func text(_ html: String) -> String {
        let noTags = html.replacingOccurrences(of: #"<[^>]+>"#, with: " ", options: .regularExpression)
        return unescape(noTags).replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// 문단 하나의 글 — 엔티티를 풀고 줄마다 빈칸을 정리, 앞뒤 빈 줄은 빼고 빈 줄은 두 줄까지만.
    private static func paragraph(_ raw: String) -> String {
        guard !raw.isEmpty else { return "" }
        let lines = unescape(raw).replacingOccurrences(of: "\u{00A0}", with: " ").replacingOccurrences(of: "\u{FEFF}", with: "")
            .components(separatedBy: "\n")
            .map { $0.replacingOccurrences(of: #"[ \t\u{3000}]+"#, with: " ", options: .regularExpression).trimmingCharacters(in: .whitespaces) }
        return lines.joined(separator: "\n")
            .replacingOccurrences(of: #"\n{3,}"#, with: "\n\n", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// HTML.unescape 가 모르는 따옴표·말줄임표 같은 이름 엔티티를 먼저 풉니다.
    private static func unescape(_ s: String) -> String {
        guard s.contains("&") else { return s }
        var out = s
        let named = ["&hellip;": "…", "&lsquo;": "‘", "&rsquo;": "’", "&ldquo;": "“", "&rdquo;": "”", "&ndash;": "–", "&mdash;": "—",
                     "&bull;": "•", "&middot;": "·", "&times;": "×", "&lt;": "<", "&gt;": ">", "&#160;": " "]
        for (k, v) in named { out = out.replacingOccurrences(of: k, with: v) }
        return HTML.unescape(out)
    }

    private static func attribute(_ name: String, in attrs: String) -> String? {
        first(#"\b"# + name + #"\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))"#, in: attrs, groups: [1, 2, 3])
    }

    private static func regex(_ pattern: String) -> NSRegularExpression {
        try! NSRegularExpression(pattern: pattern, options: [.caseInsensitive, .dotMatchesLineSeparators])
    }

    private static func first(_ pattern: String, in s: String, groups: [Int] = [1]) -> String? {
        guard let m = regex(pattern).firstMatch(in: s, range: NSRange(s.startIndex..., in: s)) else { return nil }
        for g in groups { if let r = Range(m.range(at: g), in: s) { return String(s[r]) } }
        return nil
    }

    private static func all(_ pattern: String, in s: String) -> [String] {
        regex(pattern).matches(in: s, range: NSRange(s.startIndex..., in: s)).compactMap { m in Range(m.range(at: 1), in: s).map { String(s[$0]) } }
    }
}
