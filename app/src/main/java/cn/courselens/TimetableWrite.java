package cn.courselens;

import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Commit related timetable fields together. Never restore keys outside this change. */
final class TimetableWrite {
    private final SharedPreferences prefs;
    private final Map<String, Object> changes = new HashMap<>();

    TimetableWrite(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    TimetableWrite put(String key, Object value) {
        changes.put(key, value);
        return this;
    }

    TimetableWrite remove(String key) {
        return put(key, null);
    }

    void commit() {
        if (changes.isEmpty()) return;
        Map<String, ?> before = prefs.getAll();
        if (write(changes)) return;
        // Android may have updated the in-memory map despite reporting a failed disk write.
        if (!write(before)) throw new RollbackFailure();
        throw new Failure("本机保存失败");
    }

    private boolean write(Map<String, ?> values) {
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : changes.keySet()) {
            Object value = values.get(key);
            if (value == null) editor.remove(key);
            else if (value instanceof String text) editor.putString(key, text);
            else if (value instanceof Boolean flag) editor.putBoolean(key, flag);
            else if (value instanceof Integer number) editor.putInt(key, number);
            else if (value instanceof Set<?> names) {
                Set<String> copy = new HashSet<>();
                for (Object name : names) copy.add((String) name);
                editor.putStringSet(key, copy);
            } else throw new IllegalArgumentException("课表字段格式异常");
        }
        return editor.commit();
    }

    static class Failure extends IllegalStateException {
        Failure(String message) { super(message); }
    }

    static final class RollbackFailure extends Failure {
        RollbackFailure() { super("课表保存和回退均失败，请重新打开核对课表。"); }
    }
}
