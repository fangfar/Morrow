package cn.courselens;

import android.content.SharedPreferences;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A pending sync owns the original input and writes only the fields it merged. */
final class TimetableSyncStore {
    record Update(String courses, ClassTimes times, boolean firstSync, boolean changed) {}

    private final SharedPreferences prefs;
    private final TimetableSnapshot original;
    private final String source;
    private final Map<String, Object> before;

    TimetableSyncStore(SharedPreferences prefs, TimetableSnapshot original, String source) {
        this.prefs = prefs;
        this.original = original;
        this.source = source;
        before = inputs(prefs);
    }

    String timetableId() {
        return original.id();
    }

    // Ignore unrelated edits such as changing the visible week or adding an exam.
    private static Map<String, Object> inputs(SharedPreferences prefs) {
        Map<String, ?> all = prefs.getAll();
        Map<String, Object> result = new HashMap<>();
        for (String key : new String[]{"courses", "classTimes", "term", "courseAdjustments", "school",
                "schoolImported", "syncSource", "syncClassTimes", TimetableSync.BASELINE, TimetableSync.PROTECTED}) {
            Object value = all.get(key);
            if (value != null) result.put(key, value instanceof Set<?> set ? new HashSet<>(set) : value);
        }
        return result;
    }

    Update apply(TimetableSnapshot current, String school, String remoteCourses, ClassTimes remoteTimes) {
        if (!source.equals(school)) throw new IllegalStateException("课表来源已变化");
        if (!original.matchesStored(before)) {
            throw new IllegalStateException("页面与已存课表不同，请重新打开课表后同步");
        }
        if (!original.equals(current) || !before.equals(inputs(prefs))) {
            throw new IllegalStateException("课表已修改，请重新同步");
        }
        if (before.containsKey("syncSource") && !source.equals(before.get("syncSource"))) {
            throw new IllegalStateException("同步来源不匹配，请重新导入");
        }
        List<Course> incoming = Course.parse(remoteCourses);
        if (incoming.isEmpty()) throw new IllegalArgumentException("来源未返回课程");
        if (remoteTimes != null) remoteTimes.validate(incoming);

        String baseline = (String) before.get(TimetableSync.BASELINE);
        Set<String> protectedNames = prefs.getStringSet(TimetableSync.PROTECTED, Collections.emptySet());
        TimetableSync.Result merged = TimetableSync.merge(baseline, original.courses(), remoteCourses,
                protectedNames, original.adjustments());
        boolean followSource = baseline != null && original.times().equals(before.get("syncClassTimes"));
        ClassTimes next = remoteTimes != null && followSource ? remoteTimes : ClassTimes.parse(original.times());
        next.validate(Course.parse(merged.courses));
        for (CourseAdjustment change : CourseAdjustment.parse(original.adjustments())) {
            if (change.replacement != null) next.validate(Collections.singletonList(change.replacement));
        }

        Map<String, Object> writes = new HashMap<>();
        writes.put("courses", merged.courses);
        writes.put("classTimes", next.encode());
        writes.put(TimetableSync.BASELINE, remoteCourses);
        writes.put(TimetableSync.PROTECTED, merged.protectedNames);
        writes.put("syncClassTimes", remoteTimes == null ? original.times() : remoteTimes.encode());
        writes.put("syncSource", source);
        writes.put("schoolImported", true);
        if (!before.equals(inputs(prefs))) throw new IllegalStateException("课表已修改，请重新同步");
        if (!write(writes.keySet(), writes)) {
            if (!write(writes.keySet(), before)) throw new RollbackFailure();
            throw new IllegalStateException("本机保存失败");
        }
        boolean changed = !original.courses().equals(merged.courses) || !original.times().equals(next.encode());
        return new Update(merged.courses, next, baseline == null, changed);
    }

    // SharedPreferences can change its in-memory values even when commit() reports a disk failure.
    private boolean write(Set<String> keys, Map<String, Object> values) {
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : keys) {
            Object value = values.get(key);
            if (value == null) editor.remove(key);
            else if (value instanceof String text) editor.putString(key, text);
            else if (value instanceof Boolean flag) editor.putBoolean(key, flag);
            else if (value instanceof Set<?> names) {
                Set<String> copy = new HashSet<>();
                for (Object name : names) copy.add((String) name);
                editor.putStringSet(key, copy);
            } else throw new IllegalArgumentException("课表字段格式异常");
        }
        return editor.commit();
    }

    static final class RollbackFailure extends IllegalStateException {
        RollbackFailure() {
            super("课表保存和回退均失败，请重新打开核对课表。");
        }
    }
}
