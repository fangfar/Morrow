package cn.courselens;

import android.content.Context;
import android.content.SharedPreferences;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TimetableExamsTest {
    private static final String EXAMS = "[{\"name\":\"合成考试\",\"date\":\"2026-09-01\"}]";

    @Test public void reuseOnlyUnchangedRecordsWithinOneTimetable() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences first = Timetables.preferences(context);
        first.edit().putString("aiExams", EXAMS).commit();
        TimetableExams snapshot = new TimetableExams(context);
        assertSame(snapshot.records(), snapshot.forDisplay());
        ExamRecords.Exam exam = snapshot.records().all.get(0);
        Timetables.add(context, "合成第二课表", "squ", ClassTimes.DEFAULT, "2026-08-31");
        SharedPreferences second = Timetables.preferences(context);
        second.edit().putString("aiExams", EXAMS).commit();
        assertFalse(snapshot.isCurrent(context));
        assertEquals(TimetableExams.Result.STALE, snapshot.delete(context, exam));
        assertEquals(TimetableExams.Result.STALE, snapshot.clear(context));
        TimetableExams other = new TimetableExams(context);
        assertNotSame(snapshot.records(), other.records());
        assertEquals(TimetableExams.Result.STALE, other.delete(context, exam));
        assertEquals(EXAMS, first.getString("aiExams", null));
        assertEquals(EXAMS, second.getString("aiExams", null));
    }

    @org.robolectric.annotation.Implements(className = "android.app.SharedPreferencesImpl$EditorImpl",
            isInAndroidSdk = false)
    public static class DiskFailure {
        @org.robolectric.annotation.RealObject SharedPreferences.Editor editor;
        static int failures;

        @org.robolectric.annotation.Implementation protected boolean commit() {
            // Model Android updating the in-memory map even when the disk write fails.
            editor.apply();
            if (failures == 0) return true;
            failures--;
            return false;
        }
    }

    @Test @Config(shadows = DiskFailure.class)
    public void failedSaveRestoresSnapshotAndReportsRollbackFailures() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = Timetables.preferences(context);
        prefs.edit().putString("aiExams", EXAMS).apply();
        TimetableExams snapshot = new TimetableExams(context);
        DiskFailure.failures = 1;
        assertEquals(TimetableExams.Result.FAILED, snapshot.delete(context, snapshot.records().all.get(0)));
        assertEquals(EXAMS, prefs.getString("aiExams", null));
        DiskFailure.failures = 2;
        assertEquals(TimetableExams.Result.ROLLBACK_FAILED, snapshot.clear(context));
        assertEquals(0, DiskFailure.failures);
    }

    @Test public void displayFallbackNeverRewritesUnreadableRecords() {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = Timetables.preferences(context);
        prefs.edit().putString("aiExams", "[{}]").commit();
        TimetableExams invalid = new TimetableExams(context);
        assertTrue(invalid.forDisplay().all.isEmpty());
        assertThrows(IllegalArgumentException.class, invalid::records);
        assertEquals("[{}]", prefs.getString("aiExams", null));
        prefs.edit().putString("aiExams", EXAMS).commit();
        assertEquals(TimetableExams.Result.STALE, invalid.clear(context));
        assertEquals(EXAMS, prefs.getString("aiExams", null));
    }
}
