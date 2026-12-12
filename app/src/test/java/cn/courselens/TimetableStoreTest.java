package cn.courselens;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Map;
import java.util.Set;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = FailingPreferences.class)
public class TimetableStoreTest {
    private static final String COURSE = "1|1|2|合成课程|A101|1-8";
    private static final String OTHER = COURSE.replace("A101", "B202");
    private static final String TERM = TimetableSnapshot.DEFAULT_TERM;
    private final Context context = RuntimeEnvironment.getApplication();
    private final TimetableStore store = new TimetableStore(context);
    private final SharedPreferences prefs = Timetables.preferences(context);
    private final TimetableSnapshot expected = new TimetableSnapshot(store.id, COURSE, TERM, "", ClassTimes.DEFAULT.encode());

    @After public void resetFailures() { FailingPreferences.failures = 0; }

    @Test public void failedSuggestionDoesNotCreateMissingKeysOrTouchOtherRecords() {
        prefs.edit().putString("courses", COURSE).putString("notes", "保留").apply();
        Map<String, ?> previous = prefs.getAll();
        FailingPreferences.failures = 1;
        assertThrows(TimetableWrite.Failure.class, () -> store.saveSuggestion(expected, "[]", OTHER, "[]"));
        assertEquals(previous, prefs.getAll());
        FailingPreferences.failures = 2;
        assertThrows(TimetableWrite.RollbackFailure.class, () -> store.saveSuggestion(expected, "[]", COURSE,
                "[{\"name\":\"合成考试\",\"date\":\"2026-09-01\"}]"));
        assertEquals(previous, prefs.getAll());
        assertFalse(prefs.contains("aiExams"));
    }

    @Test public void adjustmentAndRestoreRejectConcurrentChangesAndRetryAfterFailure() {
        prefs.edit().putString("courses", COURSE).apply();
        CourseAdjustment cancel = new CourseAdjustment(TERM, 1, Course.parse(COURSE).get(0), null);
        FailingPreferences.failures = 1;
        assertThrows(TimetableWrite.Failure.class, () -> store.changeAdjustment(expected, cancel, false));
        assertFalse(prefs.contains("courseAdjustments"));
        String saved = store.changeAdjustment(expected, cancel, false);
        assertEquals(cancel.encode(), saved);
        assertThrows(IllegalStateException.class, () -> store.changeAdjustment(expected, cancel, true));
        assertThrows(IllegalStateException.class, () -> store.saveTimes(expected, ClassTimes.XZIT));
        TimetableSnapshot changed = new TimetableSnapshot(store.id, COURSE, TERM, saved, expected.times());
        assertEquals("", store.changeAdjustment(changed, cancel, true));
        assertEquals(COURSE, prefs.getString("courses", null));
    }

    @Test public void clearFailureRestoresEveryBindingAndLeavesExamsAlone() {
        prefs.edit().putString("courses", COURSE).putString("notes", "保留")
                .putString("school", "web").putString("syncSource", "web")
                .putString("syncClassTimes", expected.times()).putBoolean("schoolImported", true)
                .putStringSet("displayChoices", Set.of("课程")).putString("aiExams", "[]")
                .putString(TimetableSync.BASELINE, OTHER).putStringSet(TimetableSync.PROTECTED, Set.of("合成课程")).apply();
        Map<String, ?> previous = prefs.getAll();
        FailingPreferences.failures = 1;
        assertThrows(TimetableWrite.Failure.class, () -> store.clear(expected, "保留", "web"));
        assertEquals(previous, prefs.getAll());
        store.clear(expected, "保留", "web");
        assertFalse(store.imported());
        assertFalse(prefs.contains("displayChoices"));
        assertFalse(prefs.contains(TimetableSync.BASELINE));
        assertFalse(prefs.contains(TimetableSync.PROTECTED));
        assertEquals("[]", prefs.getString("aiExams", null));
    }

    @Test public void invalidOrStaleWebImportLeavesOriginalSourceUntouched() {
        prefs.edit().putString("courses", COURSE).putString("notes", "合成备注").apply();
        Map<String, ?> previous = prefs.getAll();
        String origin = "https://school.example/";
        assertThrows(IllegalArgumentException.class, () -> store.importWeb(expected, "", ClassTimes.DEFAULT, origin));
        FailingPreferences.failures = 1;
        assertThrows(TimetableWrite.Failure.class, () -> store.importWeb(expected, OTHER, ClassTimes.XZIT, origin));
        assertEquals(previous, prefs.getAll());
        prefs.edit().putString("courses", OTHER).apply();
        assertThrows(IllegalStateException.class, () -> store.importWeb(expected, COURSE, ClassTimes.DEFAULT, origin));
        assertFalse(store.imported());
        assertEquals(OTHER, store.read().courses());
    }

    @Test public void widgetAndEditorReadSameTableAfterAnotherSelection() {
        prefs.edit().putString("courses", COURSE).putStringSet("displayChoices", Set.of("首选")).apply();
        Timetables.add(context, "另一份", "xzit", ClassTimes.XZIT, TERM);
        Timetables.preferences(context).edit().putString("courses", OTHER).apply();
        TimetableStore.Loaded first = store.read();
        TimetableStore.Loaded second = new TimetableStore(context).read();
        assertEquals(COURSE, first.courses());
        assertEquals(ClassTimes.DEFAULT.encode(), first.times().encode());
        assertEquals(OTHER, second.courses());
        assertEquals(ClassTimes.XZIT.encode(), second.times().encode());
        assertTrue(second.choices().isEmpty());
        first.choices().clear();
        assertEquals(Set.of("首选"), store.read().choices());
        assertThrows(IllegalStateException.class, () -> store.saveCourses(expected, OTHER));
        assertEquals(COURSE, prefs.getString("courses", null));
    }
}
