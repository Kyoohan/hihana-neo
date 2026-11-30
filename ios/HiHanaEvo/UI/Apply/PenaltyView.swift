import SwiftUI

/// 상벌점 — 위에서 학교·생활관을 고르고(세그먼트), 지금 누계와 학년별 기록. 안드로이드 PenaltyScreen 과 같은 내용.
/// 포털이 본인확인번호를 요구하면 그 자리에 6자리 입력 칸을 띄웁니다(번호는 저장하지 않음).
struct PenaltyView: View {
    @State private var board: PenaltyBoard = .school
    @State private var records: [PenaltyBoard: PenaltyRecord] = [:]
    @State private var loading = true
    @State private var error: String?
    @State private var needPin = false
    @State private var pin = ""
    @State private var pinError: String?
    @State private var verifying = false
    @FocusState private var pinFocused: Bool

    private static let red = Color(argb: 0xFFE5484D)

    var body: some View {
        List {
            if needPin {
                pinSection
            } else if let error {
                ContentUnavailableView("불러오지 못했습니다", systemImage: "exclamationmark.triangle", description: Text(error)).listRowBackground(Color.clear)
            } else if let record = records[board] {
                if record.sections.allSatisfy({ $0.rows.isEmpty }) {
                    ContentUnavailableView("\(board.label) 상벌점 기록이 없습니다", systemImage: "rosette").listRowBackground(Color.clear)
                } else {
                    if let now = record.current { summary(now) }
                    ForEach(record.sections) { section in
                        Section(section.title) {
                            ForEach(section.rows, id: \.entry.id) { row in entryRow(row.entry, net: row.net) }
                        }
                    }
                }
            } else if loading {
                HStack(spacing: 10) { ProgressView(); Text("상벌점을 불러오는 중").foregroundStyle(.secondary) }.listRowBackground(Color.clear)
            }
        }
        .navigationTitle("상벌점")
        .topBar {
            Picker("구분", selection: $board) { ForEach(PenaltyBoard.allCases, id: \.self) { Text("\($0.label) 상벌점").tag($0) } }.pickerStyle(.segmented)
        }
        .toolbar { ToolbarItem(placement: .topBarTrailing) { PortalLink(path: board.page, title: "\(board.label) 상벌점") } }
        .refreshable { await load(force: true) }
        .task(id: board) { await load(force: false) }
    }

    // MARK: 부품

    private var pinSection: some View {
        Section {
            // 6자리를 다 치면 바로 확인합니다(iOS 잠금 화면·은행 앱 PIN 처럼) — 목록 줄로 둔 '확인' 단추는 입력 칸처럼 보여 뺐습니다.
            HStack {
                SecureField("숫자 6자리", text: $pin)
                    .keyboardType(.numberPad)
                    .focused($pinFocused)
                    .onChange(of: pin) { _, v in
                        // 확인하는 동안 들어온 입력은 버립니다 — 칸을 잠그면 키패드가 내려가 다시 치려면 칸을 또 눌러야 했습니다.
                        if verifying, !v.isEmpty { pin = ""; return }
                        let digits = String(v.filter(\.isNumber).prefix(6))
                        if digits != v { pin = digits }
                        // 사용자가 다시 칠 때만 지웁니다 — 틀려서 칸을 비울 때(pin = "")도 여기로 와, 방금 띄운 '틀렸다' 문구를 곧바로 지웠습니다.
                        if !digits.isEmpty { pinError = nil }
                        if digits.count == 6 { submit() }
                    }
                if verifying { ProgressView() }
            }
            .materialRow()
        } header: {
            Text("본인확인번호")
        } footer: {
            if let pinError {
                Text(pinError).foregroundStyle(Self.red)
            } else {
                Text("포털이 상벌점을 보여 주기 전에 본인확인번호 6자리를 한 번 더 묻습니다. 6자리를 다 넣으면 바로 확인하고, 번호는 앱에 저장하지 않습니다.")
            }
        }
        .onAppear { pinFocused = true }
    }

    private func summary(_ now: PenaltySection) -> some View {
        Section {
            VStack(alignment: .leading, spacing: 4) {
                Text("\(board.label) 상벌점 누계").font(.footnote).foregroundStyle(.secondary)
                Text(penaltyNetLabel(now.net)).font(.largeTitle.bold())
                    .foregroundStyle(now.net > 0 ? AnyShapeStyle(.tint) : now.net < 0 ? AnyShapeStyle(Self.red) : AnyShapeStyle(.primary))
                let parts = ["상점 \(now.merit)", "벌점 \(now.demerit)"]
                    + (now.guidance > 0 ? ["지도 차감 \(now.guidance)"] : [])
                    + (now.carry != 0 ? ["이월 \(penaltyNetLabel(now.carry))"] : [])
                Text(([now.title] + parts).joined(separator: " · ")).font(.footnote).foregroundStyle(.secondary)
            }
            .padding(.vertical, 4)
            .materialRow()
        }
    }

    private func entryRow(_ e: PenaltyEntry, net: Int) -> some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(e.carry ? "전년도 이월" : e.item).fontWeight(.semibold)
                let sub = [e.date.map { "\($0.month)/\($0.day)" }, e.carry ? nil : e.detail, e.teacher].compactMap { $0 }.joined(separator: " · ")
                if !sub.isEmpty { Text(sub).font(.footnote).foregroundStyle(.secondary) }
            }
            Spacer(minLength: 8)
            VStack(alignment: .trailing, spacing: 2) {
                Text(e.carry ? penaltyNetLabel(e.signed) : "\(e.kind.label) \(e.points)").font(.headline)
                    .foregroundStyle(e.kind == .demerit ? AnyShapeStyle(Self.red) : AnyShapeStyle(.tint))
                Text("누계 \(penaltyNetLabel(net))").font(.caption).foregroundStyle(.secondary)
            }
        }
        .materialRow()
    }

    // MARK: 불러오기

    private func load(force: Bool) async {
        if !force, records[board] != nil { return }
        #if DEBUG
        if let demo = DebugRoutes.penaltyDemo {
            if demo == "pin" && records.isEmpty { needPin = true } else { records[board] = DebugRoutes.penaltySample(board) }
            loading = false
            return
        }
        #endif
        loading = true
        error = nil
        defer { loading = false }
        do {
            guard try await PenaltyAPI.pinVerified() else { needPin = true; return }
            records[board] = try await PenaltyAPI.fetch(board)
            needPin = false
        } catch is PenaltyAPI.PinRequired {
            needPin = true
        } catch is CancellationError {
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func submit() {
        guard pin.count == 6, !verifying else { return }
        verifying = true
        let code = pin
        Task {
            let message: String?
            #if DEBUG
            if DebugRoutes.penaltyDemo != nil {
                // 시연: 123456 만 맞는 번호로.
                try? await Task.sleep(nanoseconds: 400_000_000)
                verifying = false
                pin = ""
                if code == "123456" { needPin = false; records[board] = DebugRoutes.penaltySample(board) } else { pinError = "본인확인번호가 일치하지 않습니다."; pinFocused = true }
                return
            }
            #endif
            do { message = try await PenaltyAPI.verifyPin(code) } catch { message = error.localizedDescription }
            verifying = false
            pin = ""
            if let message {
                pinError = message
                pinFocused = true
            } else {
                needPin = false
                records = [:]
                await load(force: true)
            }
        }
    }
}
