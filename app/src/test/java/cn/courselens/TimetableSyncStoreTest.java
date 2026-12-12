package cn.courselens;

import android.content.SharedPreferences;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TimetableSyncStoreTest {
    private static final String OLD = "1|1|2|合成课程|旧教室|1-8";
    private static final String NEW = OLD.replace("旧教室", "新教室");
    private final TimetableSnapshot local = new TimetableSnapshot("", OLD, "2026-08-31", "", ClassTimes.DEFAULT.encode());

    private SharedPreferences initial() {
        SharedPreferences prefs = Timetables.preferences(RuntimeEnvironment.getApplication());
        prefs.edit().clear().putString("courses", OLD).putString("syncSource", "web")
                .putString(TimetableSync.BASELINE, OLD).putStringSet(TimetableSync.PROTECTED, Set.of("自选"))
                .putString("syncClassTimes", local.times()).putBoolean("schoolImported", true).apply();
        return prefs;
    }

    @Test public void changingTheSourceOrProtectedSetInvalidatesAResponse() {
        SharedPreferences prefs = initial();
        TimetableSyncStore sync = new TimetableSyncStore(prefs, local, "web");
        assertThrows(IllegalStateException.class, () -> sync.apply(local, "squ", NEW, null));
        prefs.edit().putStringSet(TimetableSync.PROTECTED, Set.of("合成课程")).apply();
        assertThrows(IllegalStateException.class, () -> sync.apply(local, "web", NEW, null));
        assertEquals(OLD, prefs.getString("courses", null));
        assertEquals(OLD, prefs.getString(TimetableSync.BASELINE, null));
    }

    @Test public void webSyncDoesNotOverwriteUnrelatedEditsOrRequireNewTimes() {
        SharedPreferences prefs = initial();
        TimetableSyncStore sync = new TimetableSyncStore(prefs, local, "web");
        prefs.edit().putString("notes", "新备注").putInt("week", 12).putString("aiExams", "[]").apply();
        TimetableSyncStore.Update result = sync.apply(local, "web", NEW, null);
        assertTrue(result.changed());
        assertEquals(NEW, result.courses());
        assertEquals(NEW, prefs.getString(TimetableSync.BASELINE, null));
        assertEquals(local.times(), result.times().encode());
        assertEquals("新备注", prefs.getString("notes", null));
        assertEquals(12, prefs.getInt("week", 0));
        assertEquals("[]", prefs.getString("aiExams", null));
    }

    @Test @Config(shadows = FailingPreferences.class)
    public void failedCommitRollsBackAllMergedFieldsAndPreservesLaterNotes() {
        SharedPreferences prefs = initial();
        TimetableSyncStore sync = new TimetableSyncStore(prefs, local, "web");
        prefs.edit().putString("notes", "保留备注").apply();
        Map<String, ?> before = prefs.getAll();
        FailingPreferences.failures = 1;
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> sync.apply(local, "web", NEW, ClassTimes.XZIT));
        assertEquals("本机保存失败", failure.getMessage());
        assertEquals(before, prefs.getAll());
        FailingPreferences.failures = 2;
        assertThrows(TimetableSyncStore.RollbackFailure.class, () -> sync.apply(local, "web", NEW, null));
        assertEquals(0, FailingPreferences.failures);
    }
}
