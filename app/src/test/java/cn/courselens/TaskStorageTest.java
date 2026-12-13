package cn.courselens;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.util.Collections;
import org.json.JSONException;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = TaskStorageTest.Rename.class)
public class TaskStorageTest {
    @Implements(AtomicFile.class)
    public static class Rename extends DataManagementTest.AtomicRename {
        static boolean drop;
        @Implementation protected static void rename(File source, File target) throws IOException {
            if (!drop) DataManagementTest.AtomicRename.rename(source, target);
        }
    }

    private Context context;
    private ChaoxingCache cache;
    private File base;

    @Before public void setUp() throws Exception {
        Rename.drop = false;
        context = RuntimeEnvironment.getApplication();
        cache = new ChaoxingCache(context, "qa-storage");
        AtomicFile file = ReflectionHelpers.getField(cache, "file");
        base = file.getBaseFile();
    }

    private ChaoxingClient.Result tasks(String title) {
        ChaoxingClient.Result data = new ChaoxingClient.Result();
        ChaoxingClient.Work work = new ChaoxingClient.Work("合成课程", title, "未完成", "");
        work.courseKey = "1:2";
        work.workKey = "3";
        data.items.add(work);
        return data;
    }

    @Test public void onlyMostRecentRefreshPerAccountCanCommitOnce() throws Exception {
        ChaoxingCache secondPage = new ChaoxingCache(context, "qa-storage");
        ChaoxingCache other = new ChaoxingCache(context, "qa-other");
        ChaoxingCache.Attempt old = cache.beginRefresh();
        ChaoxingCache.Attempt latest = secondPage.beginRefresh();
        ChaoxingCache.Attempt independent = other.beginRefresh();
        latest.commit(tasks("新请求"));
        assertThrows(TaskChange.Stale.class, () -> old.commit(tasks("旧请求")));
        assertThrows(TaskChange.Stale.class, () -> latest.commit(tasks("重复提交")));
        independent.commit(tasks("独立账号"));
        assertEquals("新请求", cache.load().items.get(0).title);
        assertEquals("独立账号", other.load().items.get(0).title);
    }

    @Test public void clearingTasksInvalidatesEvenARetryAfterRecreation() throws Exception {
        ChaoxingCache.Attempt request = cache.beginRefresh();
        Rename.drop = true;
        assertThrows(IOException.class, () -> request.commit(tasks("迟到的作业")));
        Rename.drop = false;
        ChaoxingCache.clearAll(context);
        cache.save(tasks("恢复后的作业"));
        assertThrows(TaskChange.Stale.class, () -> request.commit(tasks("迟到的作业")));
        assertEquals("恢复后的作业", cache.load().items.get(0).title);
    }

    @Test public void retryMergesWithLocalChangesMadeAfterDiskFailure() throws Exception {
        cache.save(tasks("原作业"));
        ChaoxingCache.Attempt request = cache.beginRefresh();
        Rename.drop = true;
        assertThrows(IOException.class, () -> request.commit(tasks("远端更新")));
        Rename.drop = false;
        cache.update(data -> {
            ChaoxingClient.Work edited = tasks("本地改名").items.get(0);
            edited.edited = true;
            data.items.set(0, edited);
        });
        request.commit(tasks("远端更新"));
        assertEquals(1, cache.load().items.size());
        assertEquals("本地改名", cache.load().items.get(0).title);
    }

    @Test public void silentRenameFailureIsReportedAndCanBeRetried() throws Exception {
        cache.save(tasks("旧任务"));
        Rename.drop = true;
        assertThrows(IOException.class, () -> cache.save(tasks("新任务")));
        assertEquals("旧任务", cache.load().items.get(0).title);
        Rename.drop = false;
        cache.save(tasks("新任务"));
        assertEquals("新任务", cache.load().items.get(0).title);
    }

    @Test public void invalidEntryCannotReplaceReadableTasks() throws Exception {
        cache.save(tasks("有效任务"));
        String oversized = String.join("", Collections.nCopies(8193, "a"));
        assertThrows(JSONException.class, () -> cache.save(tasks(oversized)));
        assertThrows(JSONException.class, () -> cache.update(data -> data.warnings.add(oversized + oversized)));
        assertThrows(JSONException.class, () -> cache.update(data -> data.checked = 1));
        assertThrows(JSONException.class, () -> cache.update(data -> data.disabledCourses.add("bad")));
        assertEquals("有效任务", cache.load().items.get(0).title);
    }

    @Test public void unreadableCacheIsDifferentFromFirstUse() throws Exception {
        assertNull(cache.load());
        assertTrue(base.mkdir());
        assertThrows(IOException.class, cache::load);
        assertThrows(IOException.class, () -> cache.update(data -> fail("Must not edit empty data")));
    }

    @Test public void legacyBackupIsBoundedBeforeReading() throws Exception {
        try (RandomAccessFile backup = new RandomAccessFile(base + ".bak", "rw")) {
            backup.setLength(10 * 1024 * 1024 + 1);
        }
        assertThrows(IOException.class, cache::load);
    }
}
