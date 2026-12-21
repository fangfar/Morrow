import Foundation

let list = Lesson.sample
precondition(list.allSatisfy { $0.valid && !$0.conflicts(with: list) })
var copy = list[0]
copy.id = UUID()
precondition(copy.conflicts(with: list))
copy.title = " "
precondition(!copy.valid)
copy = list[0]
copy.slot = 5
precondition(!copy.valid)
let restored = try JSONDecoder().decode([Lesson].self, from: JSONEncoder().encode(list))
precondition(restored == list)
let calendar = Calendar(identifier: .gregorian)
for day in 0..<7 {
    let date = calendar.date(from: DateComponents(year: 2026, month: 12, day: 21 + day))!
    precondition(Lesson.day(date, calendar: calendar) == day)
}
print("Timetable checks passed")
