package cn.courselens;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Binds reads and edits to the timetable that was loaded, even if the selection later changes. */
final class TimetableStore {
    record Loaded(String courses, String term, String adjustments, ClassTimes times,
                  Set<String> choices, int week, String school, String notes) {}

    private final Context context;
    final String id;
    private final SharedPreferences prefs;

    TimetableStore(Context context) {
        this.context = context.getApplicationContext();
        id = Timetables.active(context);
        prefs = Timetables.preferences(context, id);
    }

    Loaded read() {
        Map<String, ?> fields = prefs.getAll();
        Set<String> choices = new HashSet<>();
        if (fields.get("displayChoices") instanceof Set<?> values) {
            for (Object value : values) choices.add((String) value);
        }
        return new Loaded(text(fields, "courses", ""), text(fields, "term", TimetableSnapshot.DEFAULT_TERM),
                text(fields, "courseAdjustments", ""), ClassTimes.parse(text(fields, "classTimes", "")),
                choices, fields.get("week") instanceof Integer week ? week : 1,
                text(fields, "school", "squ"), text(fields, "notes", ""));
    }

    private static String text(Map<String, ?> fields, String key, String fallback) {
        return fields.get(key) instanceof String value ? value : fallback;
    }

    boolean active() {
        return id.equals(Timetables.active(context));
    }

    void saveWeek(int week) {
        if (active()) prefs.edit().putInt("week", week).apply();
    }

    Set<String> prefer(Course course) {
        Set<String> choices = new HashSet<>(prefs.getStringSet("displayChoices", Collections.emptySet()));
        CourseDisplay.prefer(course, choices);
        prefs.edit().putStringSet("displayChoices", choices).apply();
        return choices;
    }

    boolean imported() {
        return Timetables.imported(prefs);
    }

    String webOrigin() {
        return prefs.getString("webTimetableUrl", "");
    }

    String exams() {
        return prefs.getString("aiExams", "[]");
    }

    TimetableSyncStore beginSync(TimetableSnapshot expected, String source) {
        return new TimetableSyncStore(prefs, expected, source);
    }

    boolean matches(TimetableSnapshot expected) {
        return id.equals(expected.id()) && active() && expected.matchesStored(prefs.getAll());
    }

    private TimetableWrite edit(TimetableSnapshot expected) {
        if (!matches(expected)) throw new IllegalStateException("课表已切换或更新，请重新打开课表。");
        return new TimetableWrite(prefs);
    }

    void saveTerm(TimetableSnapshot expected, String term) {
        edit(expected).put("term", term).commit();
    }

    void saveTimes(TimetableSnapshot expected, ClassTimes times) {
        times.validate(Course.parse(expected.courses()));
        for (CourseAdjustment change : CourseAdjustment.parse(expected.adjustments())) {
            if (change.replacement != null) times.validate(Collections.singletonList(change.replacement));
        }
        edit(expected).put("classTimes", times.encode()).commit();
    }

    void saveCourses(TimetableSnapshot expected, String courses) {
        ClassTimes.parse(expected.times()).validate(Course.parse(courses));
        edit(expected).put("courses", courses).commit();
    }

    String changeAdjustment(TimetableSnapshot expected, CourseAdjustment target, boolean remove) {
        List<CourseAdjustment> rows = CourseAdjustment.parse(expected.adjustments());
        rows.removeIf(row -> row.key().equals(target.key()));
        if (!remove) {
            if (!target.applies(Course.parse(expected.courses()), expected.term())) {
                throw new IllegalArgumentException("原课程已更新，请重新打开");
            }
            rows.add(target);
        }
        List<String> encoded = new ArrayList<>();
        for (CourseAdjustment row : rows) encoded.add(row.encode());
        String value = String.join("\n", encoded);
        edit(expected).put("courseAdjustments", value).commit();
        return value;
    }

    void saveSuggestion(TimetableSnapshot expected, String previousExams, String courses, String exams) {
        TimetableWrite write = edit(expected);
        if (!previousExams.equals(exams())) {
            throw new IllegalStateException("考试记录已更新，请重新发送请求。");
        }
        if (!courses.equals(expected.courses())) write.put("courses", courses);
        if (!exams.equals(previousExams)) write.put("aiExams", exams);
        write.commit();
    }

    String importSchool(TimetableSnapshot expected, String source, String courses, ClassTimes times,
                        String courseNotes, int week) {
        int count = validateImport(courses, times);
        String notes = "已从学校同步 · " + count + " 条课程\n" + courseNotes;
        initialImport(expected, source, courses, times).put("notes", notes).put("week", week).commit();
        return notes;
    }

    void importWeb(TimetableSnapshot expected, String courses, ClassTimes times, String origin) {
        int count = validateImport(courses, times);
        initialImport(expected, "web", courses, times).put("notes", "已从网页导入 · " + count + " 条课程")
                .put("webTimetableUrl", origin).commit();
    }

    private static int validateImport(String courses, ClassTimes times) {
        List<Course> rows = Course.parse(courses);
        if (rows.isEmpty()) throw new IllegalArgumentException("来源未返回课程。");
        times.validate(rows);
        return rows.size();
    }

    // Later imports from the same source use the merge path instead.
    private TimetableWrite initialImport(TimetableSnapshot expected, String source, String courses, ClassTimes times) {
        return edit(expected).put("courses", courses).put("classTimes", times.encode())
                .put("school", source).put("schoolImported", true)
                .put(TimetableSync.BASELINE, courses).remove(TimetableSync.PROTECTED)
                .put("syncClassTimes", times.encode()).put("syncSource", source);
    }

    void clear(TimetableSnapshot expected, String notes, String school) {
        if (!notes.equals(prefs.getString("notes", "")) || !school.equals(prefs.getString("school", "squ"))) {
            throw new IllegalStateException("课表信息已更新，请重新打开后确认。");
        }
        edit(expected).put("courses", "").put("notes", "").remove("courseAdjustments")
                .remove("displayChoices").remove("schoolImported").remove(TimetableSync.BASELINE)
                .remove(TimetableSync.PROTECTED).remove("syncClassTimes").remove("syncSource").commit();
    }
}
