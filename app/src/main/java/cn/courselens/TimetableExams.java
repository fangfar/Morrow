package cn.courselens;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.DateTimeException;
import org.json.JSONException;

/** A screen may reuse this snapshot until the active timetable or its serialized records change. */
final class TimetableExams {
    enum Result { SAVED, STALE, FAILED, ROLLBACK_FAILED }

    private static final String KEY = "aiExams";
    private final String id;
    private final SharedPreferences prefs;
    private final String raw;
    private final boolean existed;
    private ExamRecords records;

    TimetableExams(Context context) {
        id = Timetables.active(context);
        prefs = Timetables.preferences(context, id);
        existed = prefs.contains(KEY);
        raw = prefs.getString(KEY, "[]");
    }

    boolean isCurrent(Context context) {
        return id.equals(Timetables.active(context)) && existed == prefs.contains(KEY)
                && raw.equals(prefs.getString(KEY, "[]"));
    }

    ExamRecords records() throws JSONException {
        if (records == null) records = ExamRecords.parse(raw);
        return records;
    }

    // Bad records must not hide ordinary classes. The records page still reports the error.
    ExamRecords forDisplay() {
        try {
            return records();
        } catch (JSONException | IllegalArgumentException | DateTimeException invalid) {
            return ExamRecords.EMPTY;
        }
    }

    Result delete(Context context, ExamRecords.Exam exam) {
        if (records == null || !records.all.contains(exam)) return Result.STALE;
        try {
            return save(context, records.withChange(exam, null));
        } catch (JSONException invalid) {
            return Result.FAILED;
        }
    }

    Result clear(Context context) {
        // Explicit clearing must also work for unreadable data.
        return save(context, null);
    }

    private Result save(Context context, String next) {
        if (!isCurrent(context)) return Result.STALE;
        SharedPreferences.Editor edit = prefs.edit();
        if (next == null) edit.remove(KEY);
        else edit.putString(KEY, next);
        if (edit.commit()) return Result.SAVED;
        // A failed disk write may already have replaced the in-memory preference.
        SharedPreferences.Editor rollback = prefs.edit();
        if (existed) rollback.putString(KEY, raw);
        else rollback.remove(KEY);
        return rollback.commit() ? Result.FAILED : Result.ROLLBACK_FAILED;
    }
}
