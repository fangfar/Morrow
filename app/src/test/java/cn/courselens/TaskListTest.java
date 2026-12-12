package cn.courselens;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import org.junit.Test;
import cn.courselens.ChaoxingClient.Result;
import cn.courselens.ChaoxingClient.Subject;
import cn.courselens.ChaoxingClient.Work;
import static org.junit.Assert.*;

public class TaskListTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 1, 0, 0);

    private static Work work(String course, String title, String deadline) {
        Work row = new Work(course, title, "未完成", "");
        row.deadline = deadline;
        return row;
    }

    @Test public void filtersBeforeChoosingHeroAndKeepsTiesStableAcrossSources() {
        Result local = new Result(), platform = new Result();
        Work first = work("数学", "手动", "06-08 12:00");
        first.workKey = "local:1";
        local.items.add(first);
        platform.courses.add(new Subject("隐藏", "1", "2", ""));
        platform.disabledCourses.add("1:2");
        platform.items.add(work("隐藏", "隐藏项", "01-01 12:00"));
        platform.items.add(new Work("历史", "已交项", "已提交", ""));
        platform.items.add(work("物理", "未知", "未提供截止时间"));
        platform.items.add(work("数学", "同一时刻", "2027-06-08 12:00"));

        TaskList list = TaskList.prepare(local, platform, NOW);
        assertEquals(Arrays.asList("数学", "物理"), new ArrayList<>(list.groups().keySet()));
        assertSame(first, list.nearest().work());
        assertSame(list.nearest(), list.groups().get("数学").get(0));
        assertEquals("同一时刻", list.groups().get("数学").get(1).work().title);
        assertEquals(4, platform.items.size());
        assertEquals("", platform.items.get(0).courseKey);
    }

    @Test public void sameNameAloneCannotHideALegacyTask() {
        Result platform = new Result();
        platform.courses.add(new Subject("数学", "1", "2", ""));
        platform.courses.add(new Subject("数学", "3", "4", ""));
        platform.disabledCourses.add("1:2");
        platform.items.add(work("数学", "保留", "截止时间未知"));
        Work hidden = work("数学", "隐藏", "04-01 12:34");
        hidden.courseKey = "1:2";
        platform.items.add(hidden);
        TaskList list = TaskList.prepare(new Result(), platform, NOW);
        assertNull(list.nearest());
        assertEquals(1, list.groups().get("数学").size());
        assertSame(platform.items.get(0), list.groups().get("数学").get(0).work());
    }

    @Test public void leapDayIsDisplayableWithoutGuessingADifferentDate() {
        Result local = new Result();
        local.items.add(work("数学", "未知", "截止时间未知"));
        local.items.add(work("数学", "闰日", "02-29 10:25"));
        var fallback = TaskList.prepare(local, null, NOW).nearest();
        assertEquals("02-29 10:25", fallback.timing().display());
        assertNull(fallback.timing().due());
        assertEquals(LocalDateTime.of(2028, 2, 29, 10, 25),
                TaskList.prepare(local, null, NOW.plusYears(1)).nearest().timing().due());
        local.items.add(work("数学", "可倒计时", "2027/03/01 12:00:59"));
        var timed = TaskList.prepare(local, null, NOW).nearest();
        assertEquals("可倒计时", timed.work().title);
        assertEquals(59, timed.timing().due().getSecond());
    }
}
