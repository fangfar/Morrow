package cn.courselens;

import java.util.Locale;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

/** Validated operations. Each variant retains the values needed for its own confirmation. */
interface AiModulePlan {
    String type();
    String description();

    record Memory(String projectId, String previous, String text, boolean replace) implements AiModulePlan {
        private static final Pattern CREDENTIAL = Pattern.compile(
                "(?i)sk-[a-z0-9_-]{10,}|(?:password|api.?key|密码|密钥|验证码)\\s*[:：=]\\s*\\S+");

        static Memory read(JSONObject value, JSONObject project) throws JSONException {
            JsonFields.only(value, "text", "mode");
            if (!(value.opt("text") instanceof String text)) throw new IllegalArgumentException("请说明要整理的记忆");
            String mode = value.optString("mode", "append");
            text = text.trim();
            if (!mode.equals("append") && !mode.equals("replace") || text.length() > 8000
                    || mode.equals("append") && text.isEmpty()) throw new IllegalArgumentException("记忆内容或整理方式无效");
            if (CREDENTIAL.matcher(text).find()) throw new IllegalArgumentException("不能保存凭据和验证码");
            return new Memory(project.getString("id"), project.getString("memory"), text, mode.equals("replace"));
        }

        public String type() { return "remember_project"; }
        public String description() { return "整理当前项目记忆：\n" + text; }
    }

    record PhoneAction(String payload, String description) implements AiModulePlan {
        public String type() { return "phone_action"; }
    }

    record PhoneAccess(String source) implements AiModulePlan {
        public String type() { return "request_phone_access"; }
        public String description() { return "请求手机权限：" + source; }

        static PhoneAccess read(JSONObject value, JSONObject phone) throws JSONException {
            JsonFields.only(value, "source");
            String source = value.getString("source");
            if (!source.equals("calendar") && !source.equals("notifications") && !source.equals("screen")) {
                throw new IllegalArgumentException("权限来源不支持");
            }
            JSONObject state = phone == null ? null : phone.optJSONObject(source);
            if (state != null && (state.optBoolean("available") || source.equals("screen") && state.optBoolean("sharing"))) {
                throw new IllegalArgumentException("该来源已授权，请直接使用已有上下文；共享已开启但没有画面时提示用户打开目标 App 后返回");
            }
            return new PhoneAccess(source);
        }
    }

    enum Page implements AiModulePlan {
        TIMETABLE("课表"), TASKS("任务"), PARCELS("快递"), SETTINGS("设置"), EXAMS("考试记录"),
        TERM("开学日期"), TIMES("作息时间"), TIMETABLES("课表管理"), PHONE("手机信息与权限");

        private final String label;
        Page(String label) { this.label = label; }
        public String type() { return "open_page"; }
        public String description() { return "打开" + label; }

        static Page read(JSONObject value) throws JSONException {
            JsonFields.only(value, "page");
            String page = value.getString("page");
            for (Page target : values()) if (target.name().toLowerCase(Locale.ROOT).equals(page)) return target;
            throw new IllegalArgumentException("页面不支持");
        }
    }

    static boolean supports(String type) {
        return type.endsWith("_task") || type.endsWith("_parcel") || type.equals("open_page")
                || type.equals("remember_project") || type.equals("phone_action") || type.equals("request_phone_access");
    }

    static AiModulePlan build(JSONObject op, JSONObject context) throws Exception {
        JsonFields.only(op, "type", "index", "value");
        String type = op.getString("type");
        if (type.endsWith("_task")) return AiTaskPlan.build(op, context);
        if (type.endsWith("_parcel")) return AiParcelPlan.build(op, context);
        JSONObject value = op.optJSONObject("value");
        if (value == null) throw new IllegalArgumentException("缺少操作内容");
        return switch (type) {
            case "remember_project" -> Memory.read(value, context.getJSONObject("project"));
            case "phone_action" -> new PhoneAction(value.toString(), AiPhoneActions.describe(value));
            case "request_phone_access" -> PhoneAccess.read(value, context.optJSONObject("phone"));
            case "open_page" -> Page.read(value);
            default -> throw new IllegalArgumentException("不支持此操作");
        };
    }
}
