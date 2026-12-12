package cn.courselens;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import cn.courselens.ChaoxingClient.Result;
import cn.courselens.ChaoxingClient.Work;
import org.junit.Test;
import static org.junit.Assert.*;

public class TaskMatchesTest {
    private static Work row(String courseKey, String key, String title) {
        Work row = new Work("同名课程", title, "未交", "");
        row.courseKey = courseKey;
        row.workKey = key;
        return row;
    }

    @Test public void duplicateIdsNeverFallBackToAnOtherwiseUniqueTitle() {
        Work target = row("1:2", "7", "一");
        List<Work> rows = Arrays.asList(row("1:2", "7", "一"), row("1:2", "7", "二"));
        assertNull(new TaskMatches.Course(rows, Collections.singletonList(target)).previous(target));
        assertNull(new TaskMatches.History(rows).find(target));
        assertNull(ChaoxingCache.find(rows, target));
    }

    @Test public void countsAndIndividualEditsAgreeAcrossLegacyAndKeyedCourses() {
        Work legacy = row("", "", "原题");
        Work edited = row("1:2", "7", "本机改名");
        edited.originalTitle = "原题";
        Work other = row("2:3", "7", "原题");
        List<Work> rows = Arrays.asList(legacy, edited, other);
        TaskMatches.History history = new TaskMatches.History(rows);
        assertSame(edited, history.find(row("1:2", "7", "平台改名")));
        assertSame(other, history.find(row("2:3", "7", "平台改名")));
        assertSame(legacy, history.find(row("3:4", "8", "原题")));
        assertNull(history.find(row("1:2", "", "原题")));
        assertNull(history.find(row("", "7", "原题")));
        for (String course : Arrays.asList("", "1:2", "2:3", "3:4")) {
            for (String key : Arrays.asList("", "7", "8")) {
                Work lookup = row(course, key, "原题");
                assertSame(ChaoxingCache.find(rows, lookup), history.find(lookup));
            }
        }
    }

    @Test public void legacyDeletionBindsOnlyWhenBothTitlesAreUnique() {
        Result old = new Result(), fresh = new Result();
        old.deleted.add(row("1:2", "", "报告"));
        fresh.items.add(row("1:2", "15", "报告"));
        fresh.items.add(row("1:2", "16", "报告"));
        assertEquals(2, ChaoxingCache.merge(old, fresh).items.size());
        fresh.items.remove(1);
        fresh.items.add(row("1:2", "15", "更名报告"));
        Result merged = ChaoxingCache.merge(old, fresh);
        assertTrue(merged.items.isEmpty());
        assertEquals("15", merged.deleted.get(0).workKey);
        assertTrue(old.deleted.get(0).workKey.isEmpty());
    }

    @Test public void fullCacheRetainsEditsAndSuppressesDeletedRowsInServerOrder() {
        Result old = new Result(), fresh = new Result();
        fresh.readCourses.put("1:2", true);
        for (int i = 0; i < 20000; i++) {
            Work previous = row("1:2", String.valueOf(i), "本机" + i);
            previous.edited = true;
            if (i % 2 == 0) old.deleted.add(previous);
            else old.items.add(previous);
            fresh.items.add(row("1:2", String.valueOf(i), "平台" + i));
        }
        Collections.reverse(fresh.items);
        Result result = ChaoxingCache.merge(old, fresh);
        assertEquals(10000, result.items.size());
        assertEquals(10000, result.deleted.size());
        assertEquals("本机19999", result.items.get(0).title);
        assertEquals("本机1", result.items.get(9999).title);
        assertEquals("平台19999", fresh.items.get(0).title);
        assertEquals("本机1", old.items.get(0).title);
    }
}
