import SwiftUI
import UIKit
import ImageIO

/// 하나뉴스 — 학교 홈페이지 소식. 맨 위 글은 큰 사진 카드, 그 아래는 왼쪽 사진 · 오른쪽 제목·요약·날짜 줄.
/// 끝까지 내리면 다음 쪽을 이어 받고, 당겨서 새로 고칩니다. 1쪽은 30분 캐시를 먼저 보여 주고 지났으면 뒤에서 새로 받습니다.
struct HanaNewsView: View {
    @State private var items: [HanaNewsItem] = []
    /// 받은 마지막 쪽 번호.
    @State private var page = 0
    @State private var isLast = false
    @State private var started = false
    @State private var refreshing = false
    @State private var fetchingMore = false
    /// 보여 줄 글이 없는데 1쪽을 못 받음.
    @State private var failed = false
    /// 다음 쪽을 못 받음 — 맨 아래 줄이 '다시 시도'로.
    @State private var moreFailed = false

    var body: some View {
        List {
            if let lead = items.first {
                Section { featured(lead) }
                if items.count > 1 {
                    Section {
                        ForEach(items.dropFirst()) { item in
                            RouteLink(.hanaNewsPost(id: item.id)) { row(item) }
                        }
                    }
                }
                if !isLast { moreRow }
            } else if failed {
                ContentUnavailableView {
                    Label("불러오지 못했습니다", systemImage: "wifi.exclamationmark")
                } description: {
                    Text("학교 홈페이지에서 하나뉴스를 받지 못했습니다.")
                } actions: {
                    Button("다시 시도") { Task { await reload() } }.buttonStyle(.bordered)
                }
                .listRowBackground(Color.clear)
            } else if refreshing || !started {
                HStack(spacing: 10) { ProgressView(); Text("하나뉴스를 불러오는 중").foregroundStyle(.secondary) }.listRowBackground(Color.clear)
            } else {
                ContentUnavailableView("하나뉴스 글이 없습니다", systemImage: "text.below.photo").listRowBackground(Color.clear)
            }
        }
        .navigationTitle("하나뉴스")
        .refreshable { await reload() }
        .task { await start() }
    }

    // MARK: 줄

    /// 맨 위 글 — 16:9 사진 아래 제목 두 줄과 날짜.
    private func featured(_ item: HanaNewsItem) -> some View {
        Button { Navigator.shared.open(.hanaNewsPost(id: item.id)) } label: {
            VStack(alignment: .leading, spacing: 10) {
                NewsThumbnail(url: item.image, maxPixel: 1200, symbolSize: 34)
                    .aspectRatio(16 / 9, contentMode: .fit)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                VStack(alignment: .leading, spacing: 4) {
                    Text(item.title).font(.title3.weight(.semibold)).foregroundStyle(Color.primary)
                        .lineLimit(2).multilineTextAlignment(.leading)
                    if let d = item.date { Text(newsDateText(d)).font(.subheadline).foregroundStyle(Color.secondary) }
                }
                .padding(.horizontal, 4)
            }
            .contentShape(Rectangle())
        }
        .listRowInsets(EdgeInsets(top: 12, leading: 12, bottom: 14, trailing: 12))
        .materialRow()
    }

    /// 그 아래 글 — 왼쪽 정사각 사진, 오른쪽 제목 두 줄 · 요약 한 줄 · 날짜.
    private func row(_ item: HanaNewsItem) -> some View {
        HStack(alignment: .top, spacing: 12) {
            NewsThumbnail(url: item.image, maxPixel: 300, symbolSize: 22)
                .frame(width: 76, height: 76)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            VStack(alignment: .leading, spacing: 3) {
                Text(item.title).font(.body.weight(.semibold)).lineLimit(2).multilineTextAlignment(.leading)
                if let excerpt = item.excerpt { Text(excerpt).font(.subheadline).foregroundStyle(Color.secondary).lineLimit(1) }
                if let d = item.date { Text(newsDateText(d)).font(.footnote).foregroundStyle(Color.secondary) }
            }
        }
        .padding(.vertical, 4)
    }

    /// 맨 아래 — 보이면 다음 쪽을 받고, 못 받으면 '다시 시도'. 쪽이 바뀌면 새 줄로 그려(id) 아직 보이면 또 받습니다.
    private var moreRow: some View {
        Group {
            if moreFailed {
                Button { moreFailed = false; Task { await loadMore() } } label: {
                    Text("불러오지 못했습니다 · 다시 시도").frame(maxWidth: .infinity)
                }
            } else {
                HStack(spacing: 10) { ProgressView(); Text("더 불러오는 중").foregroundStyle(.secondary) }
                    .frame(maxWidth: .infinity)
                    .onAppear { Task { await loadMore() } }
            }
        }
        .id("more-\(page)")
        .listRowBackground(Color.clear)
    }

    // MARK: 불러오기

    /// 처음 들어올 때 한 번 — 글 화면에서 돌아와도 다시 받지 않습니다.
    private func start() async {
        guard !started else { return }
        started = true
        guard let cached = HanaNewsCache.read() else { await reload(); return }
        items = cached.page.items
        isLast = cached.page.isLast
        page = 1
        if cached.fresh { return }
        // 30분이 지났으면 뒤에서 1쪽을 새로 받아 앞에 합칩니다 — 못 받으면 조용히 캐시 그대로.
        guard let fresh = try? await HanaNewsAPI.list(page: 1), !fresh.items.isEmpty else { return }
        HanaNewsCache.write(fresh)
        let ids = Set(fresh.items.map(\.id))
        items = fresh.items + items.filter { !ids.contains($0.id) }
        if page <= 1 { isLast = fresh.isLast }
    }

    /// 1쪽부터 다시 — 당겨서 새로 고침, 첫 진입(캐시 없음), 다시 시도.
    private func reload() async {
        refreshing = true
        defer { refreshing = false }
        do {
            let first = try await HanaNewsAPI.list(page: 1)
            HanaNewsCache.write(first)
            items = first.items
            page = 1
            isLast = first.isLast
            failed = false
            moreFailed = false
        } catch {
            // 화면을 떠나 끊긴 것이면 다음에 들어올 때 다시 받습니다.
            if Task.isCancelled { if items.isEmpty { started = false }; return }
            if items.isEmpty { failed = true }
        }
    }

    private func loadMore() async {
        guard !fetchingMore, !isLast, !moreFailed, page > 0 else { return }
        fetchingMore = true
        defer { fetchingMore = false }
        do {
            let next = try await HanaNewsAPI.list(page: page + 1)
            // 그사이 새 글이 올라와 쪽이 밀리면 앞 쪽 글이 다시 오므로 이미 있는 번호는 버립니다.
            let ids = Set(items.map(\.id))
            items += next.items.filter { !ids.contains($0.id) }
            page += 1
            isLast = next.isLast || next.items.isEmpty
        } catch {
            if !Task.isCancelled { moreFailed = true }
        }
    }
}

/// 하나뉴스 글 — 제목, 날짜 · 조회, 그 아래 문단과 사진을 차례로. 맨 아래 '홈페이지에서 보기'(Safari).
struct HanaNewsPostView: View {
    let id: Int
    @Environment(\.openURL) private var openURL
    @State private var post: HanaNewsPost?
    @State private var failed = false
    @State private var attempt = 0
    @State private var zoom: URL?

    /// 빈 줄은 덩이로 그리지 않고 다음 덩이 위를 더 띄웁니다.
    private struct Line { let block: HanaNewsBlock; let spaced: Bool }

    var body: some View {
        List {
            if let post {
                PostHeader(title: post.title, meta: meta(post))
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
                    .listRowSeparator(.hidden)
                let lines = Self.lines(post.blocks)
                if !lines.isEmpty {
                    Section {
                        ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                            block(line.block)
                                .listRowInsets(EdgeInsets(top: line.spaced ? 16 : 6, leading: 20, bottom: 6, trailing: 20))
                                .listRowSeparator(.hidden)
                                .materialRow()
                        }
                    }
                }
                Section {
                    Button { openURL(HanaNewsAPI.detailURL(id)) } label: { Label("홈페이지에서 보기", systemImage: "safari") }
                        .materialRow()
                }
            } else if failed {
                ContentUnavailableView {
                    Label("불러오지 못했습니다", systemImage: "wifi.exclamationmark")
                } description: {
                    Text("학교 홈페이지에서 글을 받지 못했습니다.")
                } actions: {
                    Button("다시 시도") { failed = false; attempt += 1 }.buttonStyle(.bordered)
                    Button("홈페이지에서 보기") { openURL(HanaNewsAPI.detailURL(id)) }
                }
                .listRowBackground(Color.clear)
            } else {
                HStack(spacing: 10) { ProgressView(); Text("글을 불러오는 중").foregroundStyle(.secondary) }.listRowBackground(Color.clear)
            }
        }
        .fullScreenCover(item: Binding(get: { zoom.map(IdentifiedURL.init) }, set: { zoom = $0?.url })) { PhotoViewer(urls: [$0.url]) }
        .task(id: attempt) {
            guard post == nil else { return }
            do {
                post = try await HanaNewsAPI.post(id)
            } catch {
                if !Task.isCancelled { failed = true }
            }
        }
    }

    @ViewBuilder private func block(_ b: HanaNewsBlock) -> some View {
        switch b {
        case .text(let s):
            Text(s).font(.ui(.bodyLarge)).lineSpacing(4).textSelection(.enabled)
                .frame(maxWidth: .infinity, alignment: .leading)
        case .image(let url):
            NewsBodyPhoto(url: url).contentShape(Rectangle()).onTapGesture { zoom = url }
        case .gap:
            EmptyView()
        }
    }

    private func meta(_ p: HanaNewsPost) -> String {
        [p.date.map { "\($0.year)년 \($0.headerText)" }, p.views.map { "조회 \($0)" }].compactMap { $0 }.joined(separator: " · ")
    }

    private static func lines(_ blocks: [HanaNewsBlock]) -> [Line] {
        var out: [Line] = []
        var spaced = false
        for b in blocks {
            if b == .gap { spaced = !out.isEmpty; continue }
            out.append(Line(block: b, spaced: spaced))
            spaced = false
        }
        return out
    }
}

/// 목록의 날짜 — 오늘·어제는 말로(Mail 처럼), 올해는 '12월 1일', 그 전은 '2010년 4월 22일'.
private func newsDateText(_ d: LocalDate) -> String {
    let today = LocalDate.today()
    switch LocalDate.days(from: d, to: today) {
    case 0: return "오늘"
    case 1: return "어제"
    default: return d.year == today.year ? "\(d.month)월 \(d.day)일" : "\(d.year)년 \(d.month)월 \(d.day)일"
    }
}

// MARK: - 사진

/// 칸을 꽉 채우는 사진(넘치는 곳은 잘라 냄) — 받는 동안 옅은 자리, 사진 없는 글은 옅은 자리에 기호.
private struct NewsThumbnail: View {
    let url: URL?
    let maxPixel: CGFloat
    var symbolSize: CGFloat = 22
    @Environment(\.palette) private var palette
    @State private var image: UIImage?
    @State private var failed = false

    var body: some View {
        Rectangle().fill(palette.onSurface.opacity(0.08))
            .overlay {
                if let image {
                    Image(uiImage: image).resizable().scaledToFill()
                } else if url == nil || failed {
                    Image(systemName: "text.below.photo").font(.system(size: symbolSize)).foregroundStyle(.tertiary)
                }
            }
            .clipped()
            .task(id: url) {
                guard let url else { return }
                if let hit = NewsPhotoLoader.cached(url, maxPixel: maxPixel) { image = hit; return }
                let loaded = await NewsPhotoLoader.load(url, maxPixel: maxPixel)
                guard !Task.isCancelled else { return }
                withAnimation(.easeOut(duration: 0.2)) { image = loaded; failed = loaded == nil }
            }
    }
}

/// 본문 사진 — 화면 폭에 맞추고 비율을 지킵니다(둥근 모서리). 받는 동안은 옅은 자리(비율을 알면 그 비율, 모르면 4:3).
/// 화면 밖으로 나가면 그림을 내려놓고 다시 보이면 캐시에서 꺼내 — 사진 30여 장짜리 글도 메모리가 쌓이지 않게.
private struct NewsBodyPhoto: View {
    let url: URL
    @Environment(\.palette) private var palette
    @State private var image: UIImage?
    @State private var failed = false

    private static let maxPixel: CGFloat = 1400

    var body: some View {
        let known: CGFloat? = image.map { $0.size.width / max($0.size.height, 1) } ?? NewsPhotoLoader.ratio(url)
        Rectangle().fill(palette.onSurface.opacity(0.08))
            .aspectRatio(known ?? 4 / 3, contentMode: .fit)
            .overlay {
                if let image {
                    Image(uiImage: image).resizable().scaledToFill()
                } else if failed {
                    Image(systemName: "photo").font(.title2).foregroundStyle(.tertiary)
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: OneUi.cornerSmall, style: .continuous))
            .task(id: url) {
                if let hit = NewsPhotoLoader.cached(url, maxPixel: Self.maxPixel) { image = hit; return }
                let loaded = await NewsPhotoLoader.load(url, maxPixel: Self.maxPixel)
                guard !Task.isCancelled else { return }
                withAnimation(.easeOut(duration: 0.2)) { image = loaded; failed = loaded == nil }
            }
            .onDisappear { image = nil }
    }
}

/// 사진 받기 — 하나뉴스 본문엔 사진이 30장 넘게 붙기도 해서(표본 글 32장) AsyncImage 처럼 원본 크기로 풀면 메모리가 수백 MB 로
/// 붑니다. ImageIO 로 화면에 필요한 크기까지만 풀고, 푼 것은 메모리 캐시(80MB 까지)에서 다시 씁니다. 받기는 쿠키 없는 하나뉴스 세션.
enum NewsPhotoLoader {
    private static let images: NSCache<NSString, UIImage> = {
        let c = NSCache<NSString, UIImage>()
        c.totalCostLimit = 80 * 1024 * 1024
        return c
    }()
    /// 사진의 가로/세로 — 그림을 내려놓은 뒤에도 자리 높이를 그대로 두려고(스크롤이 튀지 않게).
    private static let ratios = NSCache<NSURL, NSNumber>()

    static func cached(_ url: URL, maxPixel: CGFloat) -> UIImage? { images.object(forKey: key(url, maxPixel)) }

    static func ratio(_ url: URL) -> CGFloat? { ratios.object(forKey: url as NSURL).map { CGFloat($0.doubleValue) } }

    static func load(_ url: URL, maxPixel: CGFloat) async -> UIImage? {
        if let hit = cached(url, maxPixel: maxPixel) { return hit }
        var req = URLRequest(url: url)
        req.setValue(HanaNewsAPI.userAgent, forHTTPHeaderField: "User-Agent")
        guard let (data, resp) = try? await HanaNewsAPI.session.data(for: req), (resp as? HTTPURLResponse)?.statusCode == 200,
              let image = downsample(data, maxPixel: maxPixel) else { return nil }
        let w = image.size.width, h = image.size.height
        images.setObject(image, forKey: key(url, maxPixel), cost: Int(w * h * 4))
        if h > 0 { ratios.setObject(NSNumber(value: Double(w / h)), forKey: url as NSURL) }
        return image
    }

    private static func key(_ url: URL, _ maxPixel: CGFloat) -> NSString { "\(Int(maxPixel))|\(url.absoluteString)" as NSString }

    /// 긴 변을 [maxPixel] 까지만(작은 사진은 그대로), 사진의 회전 정보도 반영해 풉니다.
    private static func downsample(_ data: Data, maxPixel: CGFloat) -> UIImage? {
        guard let source = CGImageSourceCreateWithData(data as CFData, [kCGImageSourceShouldCache: false] as CFDictionary) else { return nil }
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceShouldCacheImmediately: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixel,
        ]
        guard let cg = CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary) else { return nil }
        return UIImage(cgImage: cg)
    }
}
