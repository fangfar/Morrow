import SwiftUI

@main
struct MorrowApp: App {
    var body: some Scene {
        WindowGroup { Timetable() }
    }
}

private let days = ["一", "二", "三", "四", "五", "六", "日"]
private let clay = Color(red: 0.72, green: 0.32, blue: 0.21)
private let inks: [Color] = [clay, .teal, .indigo, .orange, .pink]

struct Timetable: View {
    @Environment(\.colorScheme) private var scheme
    @AppStorage("weeklyLessons.v1") private var saved: Data?
    @State private var selected = Date()
    @State private var editing: Lesson?
    @State private var error = false

    private var lessons: [Lesson] {
        guard let saved else { return Lesson.sample }
        return (try? JSONDecoder().decode([Lesson].self, from: saved))?.filter(\.valid) ?? []
    }

    private func date(for index: Int) -> Date {
        Calendar.current.date(byAdding: .day, value: index - Lesson.day(selected), to: selected) ?? selected
    }

    private func add() {
        let day = Lesson.day(selected)
        let free = Lesson.times.indices.first { slot in
            !lessons.contains { $0.weekday == day && $0.slot == slot }
        }
        editing = Lesson(title: "", room: "", weekday: day, slot: free ?? 0)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    HStack {
                        Text(selected, format: .dateTime.year().month(.wide))
                            .font(.headline)
                        Spacer()
                        Button("今天") { selected = Date() }
                    }
                    HStack(spacing: 3) {
                        ForEach(days.indices, id: \.self) { index in
                            let active = index == Lesson.day(selected)
                            Button {
                                selected = date(for: index)
                            } label: {
                                VStack(spacing: 7) {
                                    Text(days[index]).font(.caption)
                                    Text(date(for: index), format: .dateTime.day()).bold()
                                    Circle().frame(width: 5, height: 5)
                                        .opacity(lessons.contains { $0.weekday == index } ? 1 : 0)
                                }
                                .frame(maxWidth: .infinity).padding(.vertical, 12)
                                .foregroundStyle(active ? Color.white : Color.primary)
                                .background(active ? clay : .clear, in: Capsule())
                            }
                            .accessibilityLabel("星期\(days[index])")
                            .accessibilityAddTraits(active ? .isSelected : [])
                        }
                    }
                    let daily = lessons.filter { $0.weekday == Lesson.day(selected) }.sorted { $0.slot < $1.slot }
                    Text("周\(days[Lesson.day(selected)])  ·  \(daily.count) 门课")
                        .font(.title2.bold())
                    if daily.isEmpty {
                        ContentUnavailableView("今天没有课", systemImage: "cup.and.saucer",
                                               description: Text("点右上角的加号添加课程"))
                    }
                    ForEach(daily) { lesson in
                        Button { editing = lesson } label: {
                            HStack(spacing: 14) {
                                RoundedRectangle(cornerRadius: 3)
                                    .fill(inks[lesson.slot]).frame(width: 5)
                                VStack(alignment: .leading, spacing: 9) {
                                    Text(Lesson.times[lesson.slot]).font(.subheadline.monospacedDigit())
                                    Text(lesson.title).font(.title3.bold())
                                    Label(lesson.room.isEmpty ? "地点待定" : lesson.room, systemImage: "mappin")
                                        .font(.subheadline).foregroundStyle(.secondary)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundStyle(.secondary)
                            }
                            .padding().background(inks[lesson.slot].opacity(0.11), in: RoundedRectangle(cornerRadius: 20))
                        }.buttonStyle(.plain)
                    }
                    Text("每周重复 · 初始课程为示例 · 仅保存在本机")
                        .font(.footnote).foregroundStyle(.secondary)
                }.padding(20)
            }
            .background(scheme == .dark ? Color(red: 0.125, green: 0.122, blue: 0.11) :
                            Color(red: 0.98, green: 0.965, blue: 0.937))
            .navigationTitle("Morrow")
            .toolbar {
                Button("添加课程", systemImage: "plus", action: add)
            }
            .sheet(item: $editing) { original in
                Editor(draft: original, lessons: lessons) { replacement in
                    var updated = lessons.filter { $0.id != original.id }
                    if let replacement { updated.append(replacement) }
                    do {
                        saved = try JSONEncoder().encode(updated)
                        if let replacement { selected = date(for: replacement.weekday) }
                    } catch { error = true }
                    editing = nil
                }
            }
            .alert("课程保存失败", isPresented: $error) { Button("好") {} }
        }.tint(scheme == .dark ? .orange : clay)
    }
}

private struct Editor: View {
    @Environment(\.dismiss) private var dismiss
    @State var draft: Lesson
    let lessons: [Lesson]
    let save: (Lesson?) -> Void
    @State private var deleting = false

    var body: some View {
        let existing = lessons.contains { $0.id == draft.id }
        let conflict = draft.conflicts(with: lessons)
        NavigationStack {
            Form {
                TextField("课程名", text: $draft.title)
                TextField("上课地点", text: $draft.room)
                Picker("星期", selection: $draft.weekday) {
                    ForEach(days.indices, id: \.self) { Text("周" + days[$0]) }
                }
                Picker("时间", selection: $draft.slot) {
                    ForEach(Lesson.times.indices, id: \.self) { Text(Lesson.times[$0]) }
                }
                if conflict { Text("这个时段已有课，请换一个时段。").foregroundStyle(.red) }
                if existing {
                    Button("删除课程", role: .destructive) { deleting = true }
                        .confirmationDialog("删除每周的这门课？", isPresented: $deleting, titleVisibility: .visible) {
                            Button("删除", role: .destructive) { save(nil) }
                        }
                }
            }
            .navigationTitle(existing ? "编辑课程" : "添加课程")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("取消") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") { save(draft) }.disabled(!draft.valid || conflict)
                }
            }
        }
    }
}
