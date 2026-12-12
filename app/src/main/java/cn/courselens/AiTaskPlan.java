package cn.courselens;

import cn.courselens.ChaoxingClient.Result;
import cn.courselens.ChaoxingClient.Work;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The confirmation and its eventual write share these normalized values. */
record AiTaskPlan(String type, Target expected, TaskChange.Fields fields, String description) implements AiModulePlan {
    record Target(String key, String courseKey, String title, String course, String deadline, String status, boolean local) {
        static Target read(JSONObject row) throws JSONException {
            return new Target(row.optString("key"), row.optString("courseKey"), row.getString("title"),
                    row.getString("course"), row.getString("deadline"), row.optString("status"), row.optBoolean("local"));
        }

        boolean matches(Work work) {
            return local == work.local() && key.equals(work.workKey) && courseKey.equals(work.courseKey)
                    && title.equals(work.title) && course.equals(work.course)
                    && status.equals(work.status) && deadline.equals(work.deadline);
        }
    }

    static JSONArray context(Result manual, Result platform) throws JSONException {
        JSONArray rows = new JSONArray();
        for (Work work : manual.items) rows.put(item(work));
        if (platform != null) {
            var visible = ChaoxingCache.visibility(platform);
            for (Work work : platform.items) if (visible.test(work)) rows.put(item(work));
        }
        return rows;
    }

    private static JSONObject item(Work work) throws JSONException {
        return new JSONObject().put("key", work.workKey).put("courseKey", work.courseKey)
                .put("title", work.title).put("course", work.course).put("deadline", work.deadline)
                .put("status", work.status).put("local", work.local());
    }

    static AiTaskPlan build(JSONObject op, JSONObject context) throws JSONException {
        if (!context.optBoolean("tasks_available", true)) throw new IllegalArgumentException("任务数据尚未就绪");
        String type = op.getString("type");
        String label = switch (type) {
            case "add_task" -> "添加任务";
            case "update_task" -> "修改任务";
            case "complete_task" -> "标记完成任务";
            case "delete_task" -> "删除任务";
            default -> throw new IllegalArgumentException("不支持此任务操作");
        };
        Target target = null;
        if (!type.equals("add_task")) {
            JSONArray rows = context.getJSONArray("tasks");
            int index = JsonFields.integer(op, "index", 0);
            if (index < 1 || index > rows.length()) throw new IllegalArgumentException("目标已变化");
            target = Target.read(rows.getJSONObject(index - 1));
            label += "\n原内容：" + describe(target.title, target.course, target.deadline);
        }
        TaskChange.Fields fields = null;
        if (type.equals("add_task") || type.equals("update_task")) {
            JSONObject value = op.optJSONObject("value");
            if (value == null) throw new IllegalArgumentException("缺少操作内容");
            JsonFields.only(value, "title", "course", "deadline");
            String previous = target == null ? "" : target.deadline;
            fields = TaskChange.Fields.checked(JsonFields.text(value, "title", target == null ? "" : target.title),
                    JsonFields.text(value, "course", target == null ? "" : target.course),
                    JsonFields.text(value, "deadline", previous), previous);
            label += "\n填写内容：" + describe(fields.title(), fields.course(), fields.deadline());
        } else if (!op.isNull("value")) {
            throw new IllegalArgumentException("完成或删除操作不能同时修改字段");
        }
        if (target != null && !target.local) label += "\n只修改本机记录，不改变平台提交状态。";
        return new AiTaskPlan(type, target, fields, label);
    }

    private static String describe(String title, String course, String deadline) {
        return "名称：" + title + "  分类：" + course + "  截止：" + deadline;
    }

    TaskChange bind(Result manual, Result platform) {
        if (expected == null) return TaskChange.edit(null, fields);
        Result data = expected.local ? manual : platform;
        Work found = null;
        if (data != null) {
            for (Work row : data.items) {
                if (!expected.matches(row)) continue;
                if (found != null || !expected.local && !ChaoxingCache.visible(data, row)) throw new TaskChange.Stale();
                found = row;
            }
        }
        if (found == null) throw new TaskChange.Stale();
        return switch (type) {
            case "complete_task" -> TaskChange.complete(found);
            case "delete_task" -> TaskChange.delete(found);
            case "update_task" -> TaskChange.edit(found, fields);
            default -> throw new IllegalArgumentException("不支持此任务操作");
        };
    }
}
