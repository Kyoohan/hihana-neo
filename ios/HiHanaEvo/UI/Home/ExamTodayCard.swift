import SwiftUI

/// 시험 날 홈의 '오늘 시험'(전날 18시 이후·오늘 시험이 끝난 뒤엔 '내일 시험') — 데일리 브리핑이 있던 자리에, 브리핑 카드와 같은
/// 새벽빛 판·글꼴·색으로. 줄마다 교시 · 시간 · 과목 · 고사실, 지나간 교시는 흐리게, 다음 시험은 굵고 크게.
/// 개별 공지를 아직 못 받았으면 교시 시간만 보여 주고, 본인확인이 필요하면 번호를 넣는 단추를 둡니다.
struct ExamTodayCard: View {
    let card: AppModel.ExamCard
    let now: Date
    let needsPin: Bool
    let loading: Bool
    let onPin: () -> Void
    @Environment(\.palette) private var palette
    /// 접으면 카드 날짜 시험만, 펼치면 뒤에 남은 시험 날까지 — 데일리 브리핑처럼 카드를 눌러서(2026-12-05 요청). 날짜가 바뀌면 다시 접힘.
    @State private var expanded = false

    private struct Row: Identifiable {
        let period: Int
        let start: Int
        let end: Int
        let subject: String?
        let room: String?
        var id: Int { period }
    }

    private func rows(_ d: ExamDayInfo) -> [Row] {
        let periods = d.known ? d.seats.keys.sorted() : ExamDayTimes.periods.keys.sorted()
        return periods.compactMap { p in
            guard let t = ExamDayTimes.periods[p] else { return nil }
            return Row(period: p, start: t.start, end: t.end, subject: d.seats[p]?.subject, room: d.seats[p]?.room)
        }
    }

    var body: some View {
        let p = BriefPalette.make(dark: palette.dark)
        let shape = RoundedRectangle(cornerRadius: 22, style: .continuous)
        let minutes = card.tomorrow ? -1 : now.minutesOfDay
        let list = rows(card.day)
        let expandable = !card.later.isEmpty
        let open = expanded && expandable
        let nextID = list.first { $0.end > minutes }?.id
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 6) {
                Image(systemName: "pencil.and.list.clipboard").font(.system(size: 12, weight: .semibold)).foregroundStyle(p.text)
                Text(card.finished ? "시험 끝" : card.tomorrow ? "내일 시험" : "오늘 시험").font(.ui(.labelMedium, .semibold)).foregroundStyle(p.sub)
                Spacer()
                if loading { ProgressView().controlSize(.mini) }
                else { Text(card.day.date.shortText).font(.ui(.labelSmall)).foregroundStyle(p.sub) }
                if expandable {
                    Image(systemName: "chevron.down").font(.system(size: 12, weight: .semibold)).foregroundStyle(p.sub)
                        .rotationEffect(.degrees(open ? 180 : 0))
                        .accessibilityLabel(open ? "남은 시험 접기" : "남은 시험 펼치기")
                }
            }
            if let done = card.doneText {
                Text(done).font(.ui(.titleMedium, .heavy)).foregroundStyle(p.text).padding(.top, 4)
                if open { laterDays(p) }
            } else {
                VStack(spacing: 0) {
                    ForEach(list) { r in row(r, p: p, past: r.end <= minutes, next: r.id == nextID) }
                }
                .padding(.top, 6)
                if open { laterDays(p) }
                if !card.day.known {
                    Text("개별 공지에 고사장이 올라오면 과목과 고사장이 표시됩니다").font(.ui(.labelSmall)).foregroundStyle(p.sub).padding(.top, 6)
                    if needsPin {
                        Button(action: onPin) {
                            Label("본인확인번호로 고사장 불러오기", systemImage: "lock.open")
                                .font(.ui(.labelLarge, .semibold)).foregroundStyle(p.text)
                                .padding(.horizontal, 12).padding(.vertical, 8)
                                .background(Capsule().fill(p.chip))
                        }
                        .buttonStyle(PressStyle())
                        .padding(.top, 8)
                    }
                }
            }
        }
        .padding(.horizontal, 16).padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(shape.fill(LinearGradient(colors: p.colors, startPoint: .topLeading, endPoint: .bottomTrailing)))
        .overlay(shape.strokeBorder(p.edge, lineWidth: 1))
        .contentShape(shape)
        .onTapGesture { if expandable { withAnimation(.spring(response: 0.3, dampingFraction: 0.9)) { expanded.toggle() } } }
        .onChange(of: card.day.date) { expanded = false }
        .animation(.spring(response: 0.35, dampingFraction: 0.9), value: nextID)
    }

    /// 펼쳤을 때 — 뒤에 남은 시험 날마다 날짜 한 줄과 그날 교시. 그날 줄은 굵기·'입실' 표시 없이(다음 할 일은 카드 날짜의 줄뿐).
    /// 날짜 머리로만 나눕니다(iOS 캘린더 목록 보기처럼, 구분선 없음).
    private func laterDays(_ p: BriefPalette) -> some View {
        ForEach(card.later, id: \.date) { day in
            VStack(alignment: .leading, spacing: 0) {
                Text(day.date.shortText).font(.ui(.labelMedium, .semibold)).foregroundStyle(p.sub).padding(.top, 10)
                ForEach(rows(day)) { r in row(r, p: p, past: false, next: false) }
            }
            .transition(.opacity)
        }
    }

    private func row(_ r: Row, p: BriefPalette, past: Bool, next: Bool) -> some View {
        let time = "\(ExamDayTimes.clock(r.start))–\(ExamDayTimes.clock(r.end))"
        return HStack(alignment: .firstTextBaseline, spacing: 10) {
            Text("\(r.period)교시").font(.ui(.labelLarge, .semibold)).foregroundStyle(p.text).frame(width: 44, alignment: .leading)
            VStack(alignment: .leading, spacing: 1) {
                Text(r.subject ?? time).font(next ? Font.ui(.titleMedium, .heavy) : Font.ui(.bodyMedium, .semibold)).foregroundStyle(p.text).lineLimit(1)
                // 과목을 모르면 윗줄이 시간이라 아랫줄엔 입실 시각만.
                let sub = r.subject == nil ? "\(ExamDayTimes.clock(r.start - ExamDayTimes.checkInBefore)) 입실"
                    : [time, r.room].compactMap { $0 }.joined(separator: " · ")
                Text(sub).font(.ui(.labelSmall)).foregroundStyle(p.sub).lineLimit(1)
            }
            Spacer(minLength: 0)
            if next, r.subject != nil {
                Text("\(ExamDayTimes.clock(r.start - ExamDayTimes.checkInBefore)) 입실").font(.ui(.labelSmall, .semibold)).foregroundStyle(p.text)
                    .padding(.horizontal, 8).padding(.vertical, 3).background(Capsule().fill(p.chip))
            }
        }
        .padding(.vertical, 5)
        .opacity(past ? 0.45 : 1)
    }
}

/// 고사장 글을 보기 전 본인확인 — 상벌점과 같은 입력 칸. 맞은 번호는 PortalPin 이 기억하고, 맞으면 바로 고사장을 다시 받습니다.
struct ExamPinSheet: View {
    @SharedModel private var model
    @Environment(\.dismissDialog) private var dismiss
    @State private var pin = ""
    @State private var pinError: String?
    @State private var verifying = false
    @FocusState private var focused: Bool

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    PinEntryField(pin: $pin, error: $pinError, verifying: verifying, focused: $focused, onComplete: submit)
                } header: {
                    Text("본인확인번호")
                } footer: {
                    if let pinError {
                        Text(pinError).foregroundStyle(Color(argb: 0xFFE5484D))
                    } else {
                        Text("포털이 개별 공지를 보여 주기 전에 본인확인번호 6자리를 묻습니다. 6자리를 다 넣으면 바로 확인하고, 맞은 번호는 비밀번호처럼 이 기기에 암호화해 두고, 다음부터 자동으로 넣습니다.")
                    }
                }
            }
            .navigationTitle("고사장 불러오기")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { CloseButton { dismiss() } } }
        }
        .presentationDetents([.medium])
        .onAppear { focused = true }
    }

    private func submit() {
        guard pin.count == 6, !verifying else { return }
        verifying = true
        let code = pin
        Task {
            let message: String?
            do { message = try await ExamSeatsAPI.verifyPin(code) } catch { message = error.localizedDescription }
            verifying = false
            pin = ""
            if let message {
                pinError = message
                focused = true
            } else {
                dismiss()
                await model.loadExamSeats(force: true)
            }
        }
    }
}
