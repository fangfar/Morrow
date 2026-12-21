import Foundation

struct Lesson: Identifiable, Codable, Equatable {
    var id = UUID()
    var title: String
    var room: String
    var weekday: Int
    var slot: Int

    // Pairs from Android NextClass.START_TIMES and END_TIMES, skipping the standalone fifth period.
    static let times = ["08:00–09:30", "09:50–11:20", "14:00–15:30", "15:50–17:20", "18:40–20:10"]
    static let sample = [
        Lesson(title: "线性代数", room: "明理楼 201", weekday: 0, slot: 0),
        Lesson(title: "数字电路", room: "实验楼 302", weekday: 0, slot: 2),
        Lesson(title: "大学英语", room: "文远楼 105", weekday: 1, slot: 1),
        Lesson(title: "数据结构", room: "明理楼 208", weekday: 2, slot: 0),
        Lesson(title: "体育", room: "田径场", weekday: 2, slot: 3),
        Lesson(title: "线性代数", room: "明理楼 201", weekday: 3, slot: 1),
        Lesson(title: "数字电路", room: "实验楼 302", weekday: 4, slot: 2)
    ]

    var valid: Bool {
        !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
        (0..<7).contains(weekday) && Self.times.indices.contains(slot)
    }

    func conflicts(with list: [Lesson]) -> Bool {
        list.contains { $0.id != id && $0.weekday == weekday && $0.slot == slot }
    }

    static func day(_ date: Date, calendar: Calendar = .current) -> Int {
        (calendar.component(.weekday, from: date) + 5) % 7
    }
}
