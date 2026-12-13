package cn.courselens;

import java.io.IOException;
import java.time.DateTimeException;
import java.util.Iterator;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One outbound conversation turn. It can propose an action but cannot apply it. */
final class AiTurn {
    // The account binding stays local. Only the visible task fields enter the API request.
    record Baseline(TimetableSnapshot timetable, String exams, ChaoxingCache taskAccount) {
        Baseline(TimetableSnapshot timetable, String exams) { this(timetable, exams, null); }

        boolean matches(Baseline current, DeepSeekPlan plan) {
            if (!timetable.equals(current.timetable) || !exams.equals(current.exams)) return false;
            if (plan == null || !(plan.module instanceof AiTaskPlan task)
                    || task.expected() == null || task.expected().local()) return true;
            return taskAccount != null && taskAccount.sameAccount(current.taskAccount);
        }
    }

    record Reply(String content, String reasoning, DeepSeekPlan plan) {
        boolean operation(String type) {
            return plan != null && plan.module != null && type.equals(plan.module.type());
        }

        private boolean needsConfirmation() {
            return plan != null && !operation("remember_project") && !operation("request_phone_access");
        }

        String displayText(boolean onChatPage) {
            if (!needsConfirmation()) return content;
            return content + (onChatPage ? "\n\n请核对操作后确认。" : "\n\n操作尚未确认；请重新提出该操作后确认保存。");
        }

        String historyText() {
            return needsConfirmation() ? "建议操作（尚未执行）：" + plan.description + "\n" + content : content;
        }
    }

    interface Sender {
        JSONObject request(JSONArray messages) throws Exception;
    }

    final Baseline baseline;
    final String input;
    final int userIndex;
    final DeepSeekClient.Call call = new DeepSeekClient.Call();
    private final JSONArray messages = new JSONArray();
    private final JSONObject user;
    private final int week;

    AiTurn(Baseline baseline, int week, JSONArray history, String input) throws JSONException {
        this.baseline = baseline;
        this.week = week;
        this.input = input;
        userIndex = history.length();
        for (int i = Math.max(0, userIndex - 32); i < userIndex; i++) {
            // Copy message fields, leaving potentially large attachment bodies read-only.
            JSONObject entry = history.getJSONObject(i);
            JSONObject copy = new JSONObject();
            for (Iterator<String> keys = entry.keys(); keys.hasNext();) {
                String key = keys.next();
                copy.put(key, entry.get(key));
            }
            messages.put(copy);
        }
        user = new JSONObject().put("role", "user").put("content", input);
        messages.put(user);
    }

    void attach(JSONArray uploaded) throws JSONException {
        user.put("attachments", uploaded);
    }

    Reply send(AiProviders.Config provider, int strength, JSONObject modules, Consumer<String> progress) throws Exception {
        TimetableSnapshot table = baseline.timetable();
        return execute(modules, history -> DeepSeekClient.request(provider, history, table.courses(), baseline.exams(),
                table.term(), week, table.times(), table.adjustments(), modules, strength, progress, call));
    }

    Reply execute(JSONObject modules, Sender sender) throws Exception {
        for (int attempt = 0; ; attempt++) {
            if (call.cancelled) throw new IOException("已停止回复");
            JSONObject response = sender.request(messages);
            if (call.cancelled) throw new IOException("已停止回复");
            try {
                return checkedReply(response, modules);
            } catch (IllegalArgumentException | DateTimeException | JSONException invalid) {
                if (attempt == 1) {
                    return new Reply("我还需要确认具体安排，请补充要操作的对象、日期或时间；也可以继续和我讨论。",
                            response.optString("reasoning_content"), null);
                }
                // Only the request gets correction messages. They never become saved conversation entries.
                messages.put(new JSONObject().put("role", "assistant").put("content", response.toString()));
                messages.put(new JSONObject().put("role", "system").put("content",
                        "应用未执行操作：信息不完整或不符合课表规则。请根据已有对话纠正操作；若缺少必要信息，用自然语言具体询问用户，不要猜测。直接自然回答；需要应用操作才调用工具。"));
            }
        }
    }

    private Reply checkedReply(JSONObject response, JSONObject modules) throws Exception {
        String content = response.getString("reply").trim();
        if (content.isEmpty() || content.length() > 64000) throw new IllegalArgumentException("回复内容不完整");
        DeepSeekPlan plan = null;
        Object proposed = response.opt("operation");
        if (proposed != null && proposed != JSONObject.NULL) {
            if (!(proposed instanceof JSONObject operation)) throw new IllegalArgumentException("操作信息不完整");
            TimetableSnapshot table = baseline.timetable();
            plan = AiModulePlan.supports(operation.getString("type"))
                    ? DeepSeekPlan.module(AiModulePlan.build(operation, modules), table.courses(), baseline.exams())
                    : DeepSeekPlan.build(operation, table.courses(), baseline.exams(), ClassTimes.parse(table.times()));
        }
        return new Reply(content, response.optString("reasoning_content"), plan);
    }
}
