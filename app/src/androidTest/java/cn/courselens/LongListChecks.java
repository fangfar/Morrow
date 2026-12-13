package cn.courselens;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

import static cn.courselens.NativeChecks.get;

/** In-memory fixtures only. View counts are assertions, heap samples are diagnostic. */
final class LongListChecks {
    private static <T> T main(NativeChecks runner, Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        runner.runOnMainSync(task);
        return task.get(10, TimeUnit.SECONDS);
    }

    private static int count(View root, String tag) {
        int n = tag.equals(root.getTag()) ? 1 : 0;
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) n += count(group.getChildAt(i), tag);
        }
        return n;
    }

    private static void awaitTasks(NativeChecks runner, TaskPage page) throws Exception {
        long timeout = SystemClock.uptimeMillis() + 30000;
        while (SystemClock.uptimeMillis() < timeout) {
            if (main(runner, () -> (boolean) get(page, "localReady") && get(page, "renderNext") == null)) {
                runner.waitForIdleSync();
                return;
            }
            SystemClock.sleep(32);
        }
        throw new AssertionError("Task list did not settle");
    }

    private static long usedHeap() {
        Runtime runtime = Runtime.getRuntime();
        runtime.gc();
        SystemClock.sleep(200);
        return (runtime.totalMemory() - runtime.freeMemory()) / 1024;
    }

    // Compare CPU work on the same thread and fixture without UI scheduling or frame waits.
    private static void measurePaging(Bundle result, ChaoxingClient.Result fixture) {
        var now = java.time.LocalDateTime.now();
        TaskList prepared = TaskList.prepare(fixture, null, now);
        long full = 0, reuse = 0;
        for (int i = 0; i < 16; i++) {
            int index = i % 5;
            long start = android.os.Debug.threadCpuTimeNanos();
            TaskList.Page rebuilt = TaskList.prepare(fixture, null, now).page(index);
            long middle = android.os.Debug.threadCpuTimeNanos();
            TaskList.Page page = prepared.forNavigation(fixture, null, now).page(index);
            long end = android.os.Debug.threadCpuTimeNanos();
            if (!page.equals(rebuilt)) throw new AssertionError("Inconsistent task order on page " + index);
            full += middle - start;
            reuse += end - middle;
        }
        result.putLong("rebuild16CpuUs", full / 1000);
        result.putLong("slice16CpuUs", reuse / 1000);
    }

    static void run(NativeChecks runner, boolean soak) {
        Bundle result = new Bundle();
        int code = Activity.RESULT_CANCELED;
        MainActivity started = null;
        try {
            if (!runner.getTargetContext().getPackageName().equals("cn.courselens.qa")) throw new AssertionError("QA only");
            MainActivity activity = NativeChecks.startQaActivity(runner);
            started = activity;
            TaskPage tasks = main(runner, () -> {
                runner.set(activity, "remoteResumed", false);
                runner.call(activity, "tasks");
                return (TaskPage) get(activity, "taskPage");
            });
            awaitTasks(runner, tasks);
            ChaoxingClient.Result fixture = new ChaoxingClient.Result();
            for (int i = 0; i < 240; i++) {
                var work = new ChaoxingClient.Work("合成课程" + (i / 60), "练习" + i, "未完成", "");
                work.workKey = "local:" + i;
                work.deadline = "12-25 18:00";
                fixture.items.add(work);
            }
            AiChats temp = new AiChats(activity, true);
            JSONArray messages = temp.chat().getJSONArray("messages");
            for (int i = 0; i < 480; i++) {
                messages.put(new JSONObject().put("role", i % 2 == 0 ? "user" : "assistant")
                        .put("content", "合成对话 " + i + "\n**重点** 复习课程与练习题"));
            }
            main(runner, () -> {
                runner.set(activity, "aiTemporaryStore", temp);
                runner.set(tasks, "localTasks", fixture);
                runner.set(tasks, "snapshot", new ChaoxingClient.Result());
                runner.call(tasks, "render");
                return null;
            });
            awaitTasks(runner, tasks);
            int rows = main(runner, () -> count(tasks, "task-work"));
            int lines = main(runner, () -> {
                runner.call(activity, "aiAssistant");
                View page = (View) get(activity, "aiPage");
                return count(page, "ai-user-message") + count(page, "ai-assistant-message");
            });
            runner.waitForIdleSync();
            result.putInt("taskRows", rows);
            result.putInt("chatLines", lines);
            result.putLong("javaHeapKiB", usedHeap());
            if (rows != 48 || lines != 32) throw new AssertionError("Unbounded or missing rows");
            int turns = soak ? 128 : 16;
            long[] pageWait = new long[turns];
            long start = SystemClock.elapsedRealtime();
            for (int i = 0; i < turns; i++) {
                boolean forward = i % 8 < 4;
                long begin = SystemClock.elapsedRealtime();
                main(runner, () -> {
                    runner.call(activity, "tasks");
                    tasks.findViewWithTag(forward ? "task-next" : "task-previous").performClick();
                    return null;
                });
                awaitTasks(runner, tasks);
                pageWait[i] = SystemClock.elapsedRealtime() - begin;
                int expected = (forward ? i % 8 + 1 : 7 - i % 8) * 48;
                main(runner, () -> {
                    android.widget.TextView first = tasks.findViewWithTag("task-work-title");
                    if (count(tasks, "task-work") != 48 || !first.getText().toString().equals("练习" + expected))
                        throw new AssertionError("Missing or duplicated task " + expected);
                    runner.call(activity, "showAiTab");
                    View page = (View) get(activity, "aiPage");
                    if (!page.findViewWithTag("ai-older").performClick())
                        throw new AssertionError("Archive action unavailable");
                    if (count(page, "ai-user-message") + count(page, "ai-assistant-message") > 64)
                        throw new AssertionError("Old chat views retained");
                    if (!page.findViewWithTag("ai-latest").performClick()
                            || count(page, "ai-user-message") + count(page, "ai-assistant-message") != 32)
                        throw new AssertionError("Latest chat window was not restored");
                    if (messages.length() != 480 || fixture.items.size() != 240) throw new AssertionError("Data loss");
                    return null;
                });
                runner.waitForIdleSync();
                if (i == 7) result.putLong("afterEightKiB", usedHeap());
                if (soak && (i + 1) % 32 == 0 && i + 1 < turns)
                    result.putLong("after" + (i + 1) + "KiB", usedHeap());
            }
            result.putLong("switchesMs", SystemClock.elapsedRealtime() - start);
            result.putInt("turns", turns);
            java.util.Arrays.sort(pageWait);
            result.putLong("pageWaitMedianMs", pageWait[turns / 2]);
            result.putLong("pageWaitP95Ms", pageWait[(int) Math.ceil(turns * .95) - 1]);
            result.putLong("afterSwitchesKiB", usedHeap());
            measurePaging(result, fixture);
            result.putString("result", "PASS: bounded task and chat views, full task navigation and chat return");
            code = Activity.RESULT_OK;
        } catch (Throwable e) {
            result.putString("error", android.util.Log.getStackTraceString(e));
        } finally {
            if (started != null) runner.runOnMainSync(started::finish);
            runner.finish(code, result);
        }
    }
}
