package cn.courselens;

import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = DataManagementTest.AtomicRename.class)
public class TaskMutationTest {
    private final ChaoxingCache cache;

    public TaskMutationTest() throws Exception {
        cache = new ChaoxingCache(RuntimeEnvironment.getApplication(), "");
    }

    private static ChaoxingClient.Work sample(String title) {
        ChaoxingClient.Work work = new ChaoxingClient.Work("复习", title, "未完成", "");
        work.courseKey = "local";
        work.workKey = "local:test";
        return work;
    }

    private void seed(String title) throws Exception {
        ChaoxingClient.Result data = new ChaoxingClient.Result();
        data.items.add(sample(title));
        cache.save(data);
    }

    private static void drain(TaskPage page) throws Exception {
        ExecutorService worker = getField(page, "worker");
        worker.submit(() -> {}).get(10, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static TaskPage ready(MainActivity activity) throws Exception {
        callInstanceMethod(activity, "prepareTasks");
        TaskPage page = getField(activity, "taskPage");
        drain(page);
        return page;
    }

    private static void execute(MainActivity activity, TaskPage page, String operation) throws Exception {
        JSONObject context = new JSONObject().put("tasks", page.aiContext());
        AiModulePlan plan = AiModulePlan.build(new JSONObject(operation), context);
        callInstanceMethod(activity, "executeAiModule", ClassParameter.from(AiModulePlan.class, plan),
                ClassParameter.from(TextView.class, new TextView(activity)));
    }

    @Test public void clearedCacheCannotBeRecreatedByOldCompletion() throws Exception {
        seed("已清空");
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            TaskPage page = ready(activity);
            ChaoxingCache.clearAll(activity);
            execute(activity, page, "{type:complete_task,index:1}");
            drain(page);
            assertNull(cache.load());
            assertFalse(((JSONArray) getField(activity, "aiChat")).toString().contains("成功保存"));
        }
    }

    @Test public void staleDeleteDoesNotRemoveAnEditedTaskWithTheSameKey() throws Exception {
        seed("旧名称");
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            TaskPage page = ready(controller.get());
            seed("新名称");
            callInstanceMethod(page, "delete", ClassParameter.from(ChaoxingClient.Work.class, sample("旧名称")));
            drain(page);
            assertTrue(cache.load().deleted.isEmpty());
            assertEquals("新名称", cache.load().items.get(0).title);
        }
    }

    @Test public void staleEditorKeepsDraftWithoutOverwritingANewerTask() throws Exception {
        seed("旧名称");
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            TaskPage page = ready(activity);
            callInstanceMethod(page, "editTask", ClassParameter.from(ChaoxingClient.Work.class, sample("旧名称")));
            View content = activity.findViewById(android.R.id.content);
            EditText title = content.findViewWithTag("task-editor-title");
            title.setText("未保存的草稿");
            seed("其他页面的修改");
            content.findViewWithTag("task-editor-save").performClick();
            drain(page);
            assertEquals("其他页面的修改", cache.load().items.get(0).title);
            assertEquals("未保存的草稿", title.getText().toString());
            TextView error = content.findViewWithTag("task-editor-save-error");
            assertEquals(View.VISIBLE, error.getVisibility());
            assertTrue(error.getText().toString().contains("变化"));
        }
    }

    @Test public void completionReturnsToItsOriginalChatAfterSwitch() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            TaskPage page = ready(activity);
            AiChats chats = callInstanceMethod(activity, "aiStore");
            String project = chats.project().getString("id");
            String original = chats.chat().getString("id");
            execute(activity, page, "{type:add_task,value:{title:'  合成待办  ',course:'   '}}");
            chats.newChat();
            callInstanceMethod(activity, "loadAiChat");
            drain(page);
            assertEquals(0, ((JSONArray) getField(activity, "aiChat")).length());
            AiChats reopened = new AiChats(activity);
            assertEquals(0, reopened.chat().getJSONArray("messages").length());
            reopened.select(project, original);
            assertTrue(reopened.chat().getJSONArray("messages").toString().contains("成功保存"));
            assertEquals("合成待办", cache.load().items.get(0).title);
            assertEquals("手动任务", cache.load().items.get(0).course);
        }
    }

    @Test public void disabledPlatformCoursesStayOutOfAssistantContext() throws Exception {
        seed("手动任务");
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            TaskPage page = ready(controller.get());
            ChaoxingClient.Result platform = new ChaoxingClient.Result();
            ChaoxingClient.Work hidden = new ChaoxingClient.Work("隐藏课程", "隐藏作业", "未完成", "");
            hidden.courseKey = "1:2";
            hidden.workKey = "abc";
            platform.items.add(hidden);
            platform.disabledCourses.add(hidden.courseKey);
            setField(page, "snapshot", platform);
            assertEquals(1, page.aiContext().length());
            platform.disabledCourses.clear();
            assertEquals(2, page.aiContext().length());
        }
    }

    @org.robolectric.annotation.Implements(ChaoxingAccount.class)
    public static class SwitchAccount {
        static String selected;
        @org.robolectric.annotation.Implementation protected boolean configured() { return true; }
        @org.robolectric.annotation.Implementation protected ChaoxingAccount.Saved load() {
            return new ChaoxingAccount.Saved(selected, "synthetic");
        }
    }

    @Test @Config(shadows = {DataManagementTest.AtomicRename.class, SwitchAccount.class})
    public void identicalTasksFromDifferentPlatformAccountsCannotBeInterchanged() throws Exception {
        SwitchAccount.selected = "synthetic-first";
        var context = RuntimeEnvironment.getApplication();
        ChaoxingCache first = new ChaoxingCache(context, SwitchAccount.selected);
        ChaoxingCache second = new ChaoxingCache(context, "synthetic-second");
        ChaoxingClient.Result data = new ChaoxingClient.Result();
        ChaoxingClient.Work work = new ChaoxingClient.Work("合成课程", "同名作业", "未完成", "");
        work.courseKey = "1:2";
        work.workKey = "same-id";
        data.items.add(work);
        data.lastAttempt = System.currentTimeMillis();
        first.save(data);
        second.save(data);
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            TaskPage page = ready(activity);
            AiTurn.Baseline baseline = callInstanceMethod(activity, "aiBaseline");
            AiModulePlan action = AiModulePlan.build(new JSONObject("{type:complete_task,index:1}"),
                    new JSONObject().put("tasks", page.aiContext()));
            SwitchAccount.selected = "synthetic-second";
            execute(activity, page, "{type:complete_task,index:1}");
            drain(page);
            assertFalse(first.load().items.get(0).completed());
            assertFalse(second.load().items.get(0).completed());

            callInstanceMethod(page, "loadLocal");
            drain(page);
            TextView status = new TextView(activity);
            DeepSeekPlan plan = DeepSeekPlan.module(action, baseline.timetable().courses(), baseline.exams());
            callInstanceMethod(activity, "confirmAiPlan", ClassParameter.from(DeepSeekPlan.class, plan),
                    ClassParameter.from(AiTurn.Baseline.class, baseline),
                    ClassParameter.from(int.class, (int) getField(activity, "screen")),
                    ClassParameter.from(TextView.class, status),
                    ClassParameter.from(android.widget.LinearLayout.class, new android.widget.LinearLayout(activity)));
            org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
                    .getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(Looper.getMainLooper()).idle();
            drain(page);
            assertTrue(status.getText().toString().contains("数据已变化"));
            assertFalse(second.load().items.get(0).completed());
        }
    }

    @Test public void deletedChatStaysDeletedWhileItsTaskIsSaved() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            TaskPage page = ready(activity);
            AiChats chats = callInstanceMethod(activity, "aiStore");
            String project = chats.project().getString("id"), chat = chats.chat().getString("id");
            execute(activity, page, "{type:add_task,value:{title:'合成任务'}}");
            chats.deleteChat(project, chat);
            callInstanceMethod(activity, "loadAiChat");
            drain(page);
            AiChats reopened = new AiChats(activity);
            assertNotEquals(chat, reopened.chat().getString("id"));
            assertEquals(1, reopened.project().getJSONArray("chats").length());
            assertEquals(0, reopened.chat().getJSONArray("messages").length());
            assertEquals(1, cache.load().items.size());
        }
    }
}
