import SwiftUI

private extension LocalDate {
    var md: String { "\(month)/\(day)" }
}

private func vacationClock(_ m: Int) -> String { String(format: "%02d:%02d", m / 60, m % 60) }

/// 잔류 고르기 — 바꾸면 위젯·실시간 활동도 새 일과로.
@MainActor private func chooseStay(_ s: WinterStay) {
    WinterStore.shared.setStay(s)
    WidgetBridge.reload()
}

/// 홈 맨 위 — 겨울방학 잔류를 아직 고르지 않았으면 묻습니다(2026-12-19, 안드로이드 WinterStayCard 와 같음). 고르면 사라지고 방학
/// 시간표 화면이 열려, 잔류하지 않는 날의 수업·학원을 바로 넣을 수 있습니다. 나중에 바꾸는 곳은 타임라인의 방학 시간표 단추.
struct WinterStayCard: View {
    @SharedModel private var model
    @Environment(\.palette) private var palette
    private let store = WinterStore.shared

    var body: some View {
        let today = model.today
        if store.stay == nil && WinterPlan.asksStay(today) {
            OneUiCard(cornerRadius: 26, padding: EdgeInsets(top: 16, leading: 16, bottom: 16, trailing: 16)) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("겨울방학에 잔류하나요?").font(.ui(.titleMedium, .semibold)).foregroundStyle(palette.onSurface)
                    Text("잔류하는 기간엔 잔류 일과를, 나머지 방학엔 직접 넣은 수업·학원을 타임라인과 위젯에 보여 드려요. "
                         + "1기 \(WinterPlan.stayFirst.lowerBound.md)~\(WinterPlan.stayFirst.upperBound.md) · 2기 \(WinterPlan.staySecond.lowerBound.md)~\(WinterPlan.staySecond.upperBound.md)"
                         // 학교 공지(2026-12-18): 잔류 신청은 하이하나 설문, 12/18~12/27. 앱에서 고른 것이 신청이 되는 줄 알지 않게.
                         + (today <= WinterPlan.stayApplyEnd ? "\n학교 잔류 신청은 \(WinterPlan.stayApplyEnd.md)까지 하이하나 설문으로 따로 해야 해요." : ""))
                        .font(.ui(.bodySmall)).foregroundStyle(palette.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                    // 한 줄에 다 들어가면 한 줄, 좁으면 두 줄 두 칸.
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: 8) { ForEach(WinterStay.allCases, id: \.self) { chip($0) } }
                        Grid(horizontalSpacing: 8, verticalSpacing: 8) {
                            GridRow { chip(.none); chip(.first) }
                            GridRow { chip(.second); chip(.both) }
                        }
                    }
                    .padding(.top, 6)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }

    private func chip(_ s: WinterStay) -> some View {
        Button {
            chooseStay(s)
            model.nav.open(.vacation)
        } label: {
            Text(s.label).font(.ui(.labelLarge, .semibold)).foregroundStyle(palette.onSurface)
                .lineLimit(1).fixedSize()
                .padding(.horizontal, 14).frame(minHeight: 36).frame(maxWidth: .infinity)
                .background(Capsule().fill(palette.onSurface.opacity(palette.dark ? 0.14 : 0.07)))
        }
        .buttonStyle(PressStyle())
    }
}

/// 방학 시간표 — 잔류 여부와 직접 넣은 방학 일정(되풀이 수업·학원) 목록. 설정 앱의 목록처럼: 고르기는 체크 표시 줄, 켜고 끄기는 스위치.
struct VacationView: View {
    @SharedModel private var model
    private let store = WinterStore.shared

    var body: some View {
        let stay = store.stay
        List {
            Section {
                Picker("잔류", selection: Binding(get: { stay }, set: { if let s = $0 { chooseStay(s) } })) {
                    ForEach(WinterStay.allCases, id: \.self) { Text($0.label).tag(Optional($0)) }
                }
                .pickerStyle(.inline)
                .labelsHidden()
                .materialRow()
                if let stay, stay != .none {
                    Toggle(isOn: Binding(get: { store.weekendHome }, set: { store.setWeekendHome($0); WidgetBridge.reload() })) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("주말마다 귀가")
                            // verbatim — 글자 그대로의 문자열은 마크다운으로 읽혀 물결표 둘 사이가 취소선이 됐습니다.
                            Text(verbatim: "금요일 석식 뒤 18~20시 귀가, 일요일 19~21시 귀교(석식 없음)").font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                    .materialRow()
                }
            } header: {
                Text("겨울방학 잔류")
            } footer: {
                Text(stayFooter(stay))
            }

            Section {
                if store.classes.isEmpty {
                    Text("방학 중 듣는 수업·학원을 넣어 두세요. 예: 이정환 통합과학 정규 · 매주 월 · 08:20–10:10")
                        .font(.subheadline).foregroundStyle(.secondary).materialRow()
                }
                ForEach(store.classes) { c in
                    HStack(spacing: 12) {
                        Button { model.nav.present(VacationClassEditor(edit: c)) } label: {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(c.title).foregroundStyle(.primary)
                                Text(["\(c.repeatText) \(vacationClock(c.start))–\(vacationClock(c.end))", "\(c.from.md)~\(c.to.md)", c.place].compactMap { $0 }.joined(separator: " · "))
                                    .multilineTextAlignment(.leading)
                                    .font(.footnote).foregroundStyle(.secondary)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading).contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        if c.map == true, let place = c.place {
                            // 한 줄에 단추가 둘이라 모양을 정해 줘야 각자 따로 눌립니다.
                            Button("길찾기") { NaverMap.open(place) }.buttonStyle(.bordered).controlSize(.small)
                        }
                    }
                    .materialRow()
                }
                Button { model.nav.present(VacationClassEditor(edit: nil)) } label: { Label("방학 일정 추가", systemImage: "plus") }
                    .materialRow()
            } header: {
                Text("방학 일정")
            } footer: {
                Text("\(WinterPlan.shortTermStart.md)~\(SemesterCalendar.winterBreakCeremony.md) 단축 수업(30분 교시, 오후 행사)은 학교 일정 운영표대로 자동으로 들어갑니다(16기·17기). 방학 일정은 이 기기에만 저장됩니다.")
            }
        }
        .scrollContentBackground(.hidden)
        .navigationTitle("방학 시간표")
    }

    private func stayFooter(_ stay: WinterStay?) -> String {
        switch stay {
        case nil:
            return "잔류하는지 골라 주세요. 1기 \(WinterPlan.stayFirst.lowerBound.md)~\(WinterPlan.stayFirst.upperBound.md), 2기 \(WinterPlan.staySecond.lowerBound.md)~\(WinterPlan.staySecond.upperBound.md)."
        case .none?:
            return "방학 내내 아래 방학 일정만 보여 드려요."
        case let s?:
            let spans = [s != .second ? "\(WinterPlan.firstEntry.md) 입소~\(WinterPlan.stayFirst.upperBound.md)" : nil,
                         s != .first ? "\(WinterPlan.secondEntry.md) 입소~\(WinterPlan.staySecond.upperBound.md)" : nil].compactMap { $0 }
            return "잔류하는 동안(\(spans.joined(separator: ", ")))엔 운영 계획의 잔류 일과를, 그 밖의 방학엔 아래 방학 일정을 보여 드려요. "
                + "듣는 방과후 수업도 아래에 넣어 주세요(잔류하면 1과목 이상 필수)."
        }
    }
}

/// 방학 일정 추가·수정 — 제목, 장소, 반복 요일(여러 개), 시각(방과후 교시 단추로 채우기), 기간. 캘린더 앱의 '반복 → 매주, 요일 고르기,
/// 반복 종료'를 한 화면에 펼친 모양입니다. 안드로이드 VacationClassScreen 과 같음.
struct VacationClassEditor: View {
    let edit: VacationClass?
    @Environment(\.dismiss) private var dismiss
    @Environment(\.palette) private var palette
    @State private var title: String
    @State private var place: String
    // 새 일정은 켜 둡니다 — 방학 일정은 대개 학교 밖(학원)이고, 끄는 스위치가 장소 바로 아래 보입니다.
    @State private var map: Bool
    @State private var weekdays: Set<Int>
    @State private var start: Date
    @State private var end: Date
    @State private var from: Date
    @State private var to: Date
    @State private var confirmDelete = false
    private let firstDay: LocalDate

    init(edit: VacationClass?) {
        self.edit = edit
        let today = LocalDate.today()
        firstDay = max(today, WinterPlan.shortTermStart)
        _title = State(initialValue: edit?.title ?? "")
        _place = State(initialValue: edit?.place ?? "")
        _map = State(initialValue: edit.map { $0.map ?? false } ?? true)
        _weekdays = State(initialValue: edit?.weekdays ?? [])
        _start = State(initialValue: today.at(minutes: edit?.start ?? 8 * 60 + 20))
        _end = State(initialValue: today.at(minutes: edit?.end ?? 10 * 60 + 10))
        _from = State(initialValue: (edit?.from ?? max(today, WinterPlan.vacationStart)).startOfDay)
        _to = State(initialValue: (edit?.to ?? WinterPlan.vacationEnd).startOfDay)
    }

    private func minutes(_ d: Date) -> Int { Seoul.calendar.component(.hour, from: d) * 60 + Seoul.calendar.component(.minute, from: d) }
    private var hasPlace: Bool { !place.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    private var startMin: Int { minutes(start) }
    private var endMin: Int { minutes(end) }
    private var cleanTitle: String { title.trimmingCharacters(in: .whitespacesAndNewlines) }
    // 요일을 아직 안 고른 것은 빨간 글 없이 '추가'만 꺼 둡니다(처음 열자마자 오류가 뜨지 않게).
    private var orderError: String? {
        if endMin <= startMin { return "끝 시각은 시작 시각 뒤여야 합니다" }
        if to.localDate < from.localDate { return "끝나는 날은 시작하는 날과 같거나 뒤여야 합니다" }
        return nil
    }
    private var ready: Bool { !cleanTitle.isEmpty && !weekdays.isEmpty && orderError == nil }

    /// 지금 시각이 방과후 몇 교시부터 몇 교시인지 — 1교시를 누른 뒤 2교시를 누르면 1–2교시로 늘어납니다.
    private var selectedPeriods: [Int] {
        let ps = WinterPlan.afterSchoolPeriods.filter { WinterPlan.afterSchool[$0]!.start >= startMin && WinterPlan.afterSchool[$0]!.end <= endMin }
        guard let a = ps.first, let b = ps.last, WinterPlan.afterSchool[a]!.start == startMin, WinterPlan.afterSchool[b]!.end == endMin else { return [] }
        return ps
    }

    private func tapPeriod(_ p: Int) {
        let sel = selectedPeriods
        let range = !sel.isEmpty && p == sel.last! + 1 ? sel.first!...p : p...p
        let day = LocalDate.today()
        start = day.at(minutes: WinterPlan.afterSchool[range.lowerBound]!.start)
        end = day.at(minutes: WinterPlan.afterSchool[range.upperBound]!.end)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("제목 (예: 이정환 통합과학 정규)", text: $title).onChange(of: title) { _, v in if v.count > 60 { title = String(v.prefix(60)) } }
                    TextField("장소 (선택)", text: $place).onChange(of: place) { _, v in if v.count > 40 { place = String(v.prefix(40)) } }
                    if hasPlace {
                        Toggle("네이버 지도 길찾기", isOn: $map)
                        if map { Button("네이버 지도에서 확인") { NaverMap.open(place) } }
                    }
                } footer: {
                    if hasPlace { Text(map ? "학교 안 교실이면 끄세요. 지점 이름까지 적으면 정확하게 찾습니다." : "학교 밖 장소면 켜세요.") }
                }
                Section("반복 요일") {
                    // 미리 알림 앱의 '사용자화 → 매주'처럼 일곱 칸.
                    HStack(spacing: 6) {
                        ForEach(1...7, id: \.self) { day in
                            let on = weekdays.contains(day)
                            Button {
                                if on { weekdays.remove(day) } else { weekdays.insert(day) }
                            } label: {
                                Text(VacationClass.dayNames[day - 1]).font(.body.weight(on ? .semibold : .regular))
                                    .foregroundStyle(on ? palette.onPrimary : .primary)
                                    .frame(maxWidth: .infinity, minHeight: 38)
                                    .background(Circle().fill(on ? palette.primary : Color.primary.opacity(0.07)).frame(width: 38, height: 38))
                            }
                            .buttonStyle(.plain)
                            .accessibilityAddTraits(on ? .isSelected : [])
                        }
                    }
                }
                Section {
                    HStack(spacing: 6) {
                        ForEach(WinterPlan.afterSchoolPeriods, id: \.self) { p in
                            let on = selectedPeriods.contains(p)
                            Button { tapPeriod(p) } label: {
                                Text("\(p)").font(.body.weight(on ? .semibold : .regular))
                                    .foregroundStyle(on ? palette.onPrimary : .primary)
                                    .frame(maxWidth: .infinity, minHeight: 34)
                                    .background(Capsule().fill(on ? palette.primary : Color.primary.opacity(0.07)))
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("방과후 \(p)교시")
                        }
                    }
                    DatePicker("시작", selection: $start, displayedComponents: [.hourAndMinute])
                    DatePicker("끝", selection: $end, displayedComponents: [.hourAndMinute])
                } header: {
                    Text("시각")
                } footer: {
                    Text("숫자는 방과후 교시 — 누르면 그 교시 시각으로 채우고, 이어서 다음 교시를 누르면 늘어납니다.")
                }
                Section {
                    DatePicker("시작하는 날", selection: $from, in: firstDay.startOfDay...WinterPlan.vacationEnd.startOfDay, displayedComponents: [.date])
                    DatePicker("끝나는 날", selection: $to, in: from...WinterPlan.vacationEnd.startOfDay, displayedComponents: [.date])
                } footer: {
                    if let orderError { Text(orderError).foregroundStyle(.red) }
                }
                if let edit {
                    Section {
                        Button("방학 일정 삭제", role: .destructive) { confirmDelete = true }
                            .frame(maxWidth: .infinity)
                            .confirmationDialog("이 방학 일정을 지울까요?", isPresented: $confirmDelete, titleVisibility: .visible) {
                                Button("방학 일정 삭제", role: .destructive) { WinterStore.shared.delete(edit.id); WidgetBridge.reload(); dismiss() }
                            } message: { Text(edit.title) }
                    }
                }
            }
            .environment(\.timeZone, Seoul.zone)
            .onChange(of: start) { old, new in
                // 시작을 옮기면 길이는 그대로 두고 끝도 함께(캘린더 앱처럼).
                let length = max(10, minutes(end) - minutes(old))
                end = LocalDate.today().at(minutes: min(minutes(new) + length, 23 * 60 + 59))
            }
            .onChange(of: from) { _, new in if to < new { to = new } }
            .navigationTitle(edit == nil ? "방학 일정 추가" : "방학 일정 수정")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { CloseButton { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    ConfirmButton(edit == nil ? "추가" : "저장") { save() }.disabled(!ready)
                }
            }
        }
    }

    private func save() {
        guard ready else { return }
        let p = place.trimmingCharacters(in: .whitespacesAndNewlines)
        WinterStore.shared.save(VacationClass(
            id: edit?.id ?? UserAgendaStore.newID(), title: cleanTitle, place: p.isEmpty ? nil : p,
            start: startMin, end: endMin, weekdays: weekdays, from: from.localDate, to: to.localDate, map: map && !p.isEmpty))
        WidgetBridge.reload()
        dismiss()
    }
}
