package cn.courselens;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.TextView;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TimetableEditsTest {
    private static final String COURSE = "1|1|2|合成课程|A101|1-8";

    private static View changeDate(MainActivity activity) {
        callInstanceMethod(activity, "termPicker");
        View page = getField(activity, "root");
        ((DatePicker) page.findViewWithTag("term-date")).updateDate(2026, 8, 7);
        return page.findViewWithTag("save-term");
    }

    @Test public void dateEditorCannotOverwriteCoursesFromAnotherPage() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            View save = changeDate(activity);
            SharedPreferences prefs = activity.getPreferences(0);
            prefs.edit().putString("courses", COURSE).apply();
            Map<String, ?> before = prefs.getAll();
            save.performClick();
            assertEquals(before, prefs.getAll());
            assertSame(save, ((View) getField(activity, "root")).findViewWithTag("save-term"));
        }
    }

    @Test public void changingTermOnlyWritesTermEvenOnLegacyTimetable() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            View save = changeDate(activity);
            SharedPreferences prefs = activity.getPreferences(0);
            prefs.edit().putInt("week", 15).putString("notes", "独立备注").apply();
            Map<String, Object> expected = new java.util.HashMap<>(prefs.getAll());
            expected.put("term", "2026-09-07");
            save.performClick();
            assertEquals(expected, prefs.getAll());
            assertEquals("2026-09-07", getField(activity, "term"));
        }
    }

    @Test public void courseFormRejectsAChangedScheduleAndKeepsTheDraft() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            View content = activity.findViewById(android.R.id.content);
            content.findViewWithTag("timetable-settings").performClick();
            content.findViewWithTag("timetable-add-course").performClick();
            View form = getField(activity, "root");
            EditText name = form.findViewWithTag("course-name");
            name.setText("合成课程");
            SharedPreferences prefs = activity.getPreferences(0);
            prefs.edit().putString("classTimes", ClassTimes.XZIT.encode()).apply();
            Map<String, ?> before = prefs.getAll();
            form.findViewWithTag("save-course").performClick();
            assertEquals(before, prefs.getAll());
            assertSame(form, getField(activity, "root"));
            assertEquals("合成课程", name.getText().toString());
            assertTrue(((TextView) form.findViewWithTag("course-error")).getText().toString().contains("更新"));
        }
    }

    @Test public void clearConfirmationCannotTargetAnIdenticalButDifferentTimetable() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            SharedPreferences first = activity.getPreferences(0);
            first.edit().putString("courses", COURSE).apply();
            callInstanceMethod(activity, "reloadTimetable");
            AlertDialog dialog = callInstanceMethod(activity, "confirmClear");
            Timetables.add(activity, "第二份", "squ", ClassTimes.DEFAULT, TimetableSnapshot.DEFAULT_TERM);
            SharedPreferences second = activity.getPreferences(0);
            second.edit().putString("courses", COURSE).apply();
            Map<String, ?> before = second.getAll();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(before, second.getAll());
            assertEquals(COURSE, first.getString("courses", null));
        }
    }

    @Test @Config(shadows = FailingPreferences.class)
    public void failedDateCommitPreservesDraftAndCanBeRetried() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            View save = changeDate(activity);
            SharedPreferences prefs = activity.getPreferences(0);
            Map<String, ?> before = prefs.getAll();
            FailingPreferences.failures = 1;
            save.performClick();
            assertEquals(before, prefs.getAll());
            assertEquals(TimetableSnapshot.DEFAULT_TERM, getField(activity, "term"));
            assertSame(save, ((View) getField(activity, "root")).findViewWithTag("save-term"));
            save.performClick();
            assertEquals("2026-09-07", prefs.getString("term", null));
        } finally {
            FailingPreferences.failures = 0;
        }
    }

    private static void importSchool(MainActivity activity, String courses) {
        callInstanceMethod(activity, "acceptImport", ClassParameter.from(String.class, courses),
                ClassParameter.from(SchoolClient.class, new SchoolClient()), ClassParameter.from(String.class, "squ"));
    }

    @Test @Config(shadows = FailingPreferences.class)
    public void failedImportRestoresOriginalFieldsAndLeavesPageUnchanged() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            SharedPreferences prefs = activity.getPreferences(0);
            prefs.edit().putInt("week", 8).putStringSet(TimetableSync.PROTECTED, java.util.Set.of("合成")).apply();
            Map<String, ?> before = prefs.getAll();
            FailingPreferences.failures = 1;
            importSchool(activity, COURSE);
            assertEquals(before, prefs.getAll());
            assertEquals("", getField(activity, "data"));
            importSchool(activity, COURSE);
            assertEquals(COURSE, prefs.getString("courses", null));
            assertEquals(COURSE, prefs.getString(TimetableSync.BASELINE, null));
            assertTrue(prefs.getBoolean("schoolImported", false));
            assertFalse(prefs.contains(TimetableSync.PROTECTED));
        } finally {
            FailingPreferences.failures = 0;
        }
    }

    @Test public void legacySchoolReimportProtectsLocalCoursesWhenEstablishingBaseline() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            SharedPreferences prefs = activity.getPreferences(0);
            prefs.edit().putString("notes", "已从学校同步 · 1 条课程").putString("courses", COURSE).apply();
            callInstanceMethod(activity, "reloadTimetable");
            String fresh = COURSE.replace("A101", "B202");
            importSchool(activity, fresh);
            assertEquals(COURSE, prefs.getString("courses", null));
            assertEquals(fresh, prefs.getString(TimetableSync.BASELINE, null));
            assertEquals(COURSE, getField(activity, "data"));
        }
    }

    @Test @Config(shadows = FailingPreferences.class)
    public void failedSwitchAndRenameRestoreTheActualRegistry() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            Timetables.add(activity, "第二份", "squ", ClassTimes.DEFAULT, TimetableSnapshot.DEFAULT_TERM);
            String id = Timetables.active(activity);
            FailingPreferences.failures = 1;
            assertThrows(IllegalStateException.class, () -> Timetables.select(activity, ""));
            assertEquals(id, Timetables.active(activity));
            FailingPreferences.failures = 1;
            assertThrows(IllegalStateException.class, () -> Timetables.rename(activity, id, "新名称"));
            assertEquals("第二份", Timetables.names(activity).get(id));
        } finally {
            FailingPreferences.failures = 0;
        }
    }

    @Test public void webReimportCannotCommitIfItsNewBindingIsInvalid() {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            SharedPreferences prefs = activity.getPreferences(0);
            prefs.edit().putString("courses", COURSE).putString("school", "web")
                    .putString("syncSource", "web").putBoolean("schoolImported", true)
                    .putString(TimetableSync.BASELINE, COURSE).putString("webTimetableUrl", "https://old.example/").apply();
            callInstanceMethod(activity, "reloadTimetable");
            Map<String, ?> before = prefs.getAll();
            android.content.Intent result = new android.content.Intent().putExtra("timetable", Timetables.active(activity))
                    .putExtra("baseline", COURSE).putExtra("courses", COURSE.replace("A101", "B202"))
                    .putExtra("url", "https://new.example/").putExtra("syncUrl", "https://new.example/" + "a".repeat(8193));
            callInstanceMethod(activity, "acceptWebTimetable", ClassParameter.from(android.content.Intent.class, result));
            assertEquals(before, prefs.getAll());
            assertEquals(COURSE, getField(activity, "data"));
        }
    }
}
