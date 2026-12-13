package cn.courselens;

import cn.courselens.ChaoxingClient.Result;
import cn.courselens.ChaoxingClient.Work;
import java.time.DateTimeException;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class TaskChangeTest {
    private static Work work() {
        Work row = new Work("课程", "作业", "未完成", "");
        row.courseKey = "1:2";
        row.workKey = "7";
        row.deadline = "2026-12-20 21:00";
        return row;
    }

    @Test public void previewAndSaveUseTheSameValuesEvenAfterRawJsonChanges() throws Exception {
        JSONObject value = new JSONObject().put("title", "  复习  ").put("course", "  ").put("deadline", " ");
        JSONObject op = new JSONObject().put("type", "add_task").put("value", value);
        AiTaskPlan plan = (AiTaskPlan) AiModulePlan.build(op, new JSONObject());
        assertTrue(plan.description().contains("分类：手动任务"));
        assertTrue(plan.description().contains("截止：截止时间未知"));
        value.put("title", "其他内容");
        Result local = new Result();
        plan.bind(local, null).accept(local);
        assertEquals("复习", local.items.get(0).title);
        assertTrue(local.items.get(0).local());
        assertEquals("手动任务", local.items.get(0).course);
    }

    @Test public void assistantAndFormRejectBadDatesButKeepAnUnchangedLegacyDeadline() throws Exception {
        String invalid = "2026-02-29 12:00";
        assertThrows(DateTimeException.class, () -> TaskChange.Fields.checked("复习", "", invalid, ""));
        JSONObject op = new JSONObject().put("type", "add_task").put("value",
                new JSONObject().put("title", "任务").put("deadline", invalid));
        assertThrows(DateTimeException.class, () -> AiModulePlan.build(op, new JSONObject()));
        assertEquals("10-08 19:00", TaskChange.Fields.checked("复习", "", "10-08 19:00", "10-08 19:00").deadline());
    }

    @Test public void clearedDeadlineAndOriginalIdentitySurviveCompleteReopenAndSync() {
        Result data = new Result();
        Work source = work();
        data.items.add(source);
        TaskChange.edit(source, TaskChange.Fields.checked("本机修改", "课程", "", source.deadline)).accept(data);
        TaskChange.complete(data.items.get(0)).accept(data);
        assertTrue(data.items.get(0).completed());
        TaskChange.reopen(data.items.get(0)).accept(data);
        Result fresh = new Result();
        fresh.items.add(work());
        fresh.readCourses.put(source.courseKey, true);
        Work row = ChaoxingCache.merge(data, fresh).items.get(0);
        assertEquals("作业", row.originalTitle);
        assertEquals("本机修改", row.title);
        assertEquals("截止时间未知", row.deadline);
        assertTrue(row.deadlineEdited);
        assertFalse(row.completed());
    }

    @Test public void staleUndoDoesNotRestoreANewerDeletionOrDiscardHistory() {
        Result data = new Result();
        Work removed = work();
        removed.deletedAt = 100;
        data.deleted.add(removed);
        TaskChange undo = TaskChange.restore(removed);
        removed.deletedAt = 200;
        assertThrows(TaskChange.Stale.class, () -> undo.accept(data));
        assertTrue(data.items.isEmpty());
        data.items.add(work());
        assertThrows(TaskChange.Stale.class, () -> TaskChange.restore(removed).accept(data));
        assertEquals(1, data.deleted.size());
        assertEquals(200, removed.deletedAt);
    }

    @Test public void hidingCourseOrChangingStatusRejectsPendingEditWithoutChangingNeighbors() throws Exception {
        Result data = new Result();
        data.items.add(work());
        JSONObject context = new JSONObject().put("tasks", AiTaskPlan.context(new Result(), data));
        AiTaskPlan plan = (AiTaskPlan) AiModulePlan.build(new JSONObject("{type:delete_task,index:1}"), context);
        TaskChange change = plan.bind(new Result(), data);
        data.disabledCourses.add("1:2");
        assertThrows(TaskChange.Stale.class, () -> plan.bind(new Result(), data));
        assertThrows(TaskChange.Stale.class, () -> change.accept(data));
        data.disabledCourses.clear();
        TaskChange.complete(data.items.get(0)).accept(data);
        assertThrows(TaskChange.Stale.class, () -> change.accept(data));
        assertTrue(data.items.get(0).completed());
        assertTrue(data.deleted.isEmpty());
    }

    @Test public void ambiguousLegacyRowsCannotSelectAnArbitraryTarget() throws Exception {
        Result data = new Result();
        Work legacy = work();
        legacy.workKey = "";
        data.items.add(legacy);
        data.items.add(ChaoxingCache.copy(legacy));
        JSONObject context = new JSONObject().put("tasks", AiTaskPlan.context(new Result(), data));
        AiTaskPlan plan = (AiTaskPlan) AiModulePlan.build(new JSONObject("{type:complete_task,index:2}"), context);
        assertThrows(TaskChange.Stale.class, () -> plan.bind(new Result(), data));
        assertThrows(TaskChange.Stale.class, () -> TaskChange.delete(legacy).accept(data));
        assertEquals(2, data.items.size());
    }
}
