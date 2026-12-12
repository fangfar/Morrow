package cn.courselens;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import org.json.JSONException;
import org.json.JSONObject;

/** Strict fields shared by course, exam and assistant edits. Never coerce a JSON value. */
final class JsonFields {
    private JsonFields() {}

    static void only(JSONObject value, String... allowed) {
        Set<String> names = new HashSet<>(Arrays.asList(allowed));
        Iterator<String> keys = value.keys();
        while (keys.hasNext()) {
            if (!names.contains(keys.next())) {
                throw new IllegalArgumentException("操作包含未知字段，请重新描述");
            }
        }
    }

    static String text(JSONObject value, String key, String fallback) throws JSONException {
        if (!value.has(key)) return fallback;
        Object field = value.get(key);
        if (!(field instanceof String)) throw new IllegalArgumentException("字段格式不正确：" + key);
        String text = (String) field;
        if (text.length() > 200 || text.contains("|") || text.contains("\n") || text.contains("\r")) {
            throw new IllegalArgumentException("内容过长或包含无效字符");
        }
        return text.trim();
    }

    static int integer(JSONObject value, String key, int fallback) throws JSONException {
        if (!value.has(key)) return fallback;
        Object field = value.get(key);
        if (!(field instanceof Number) || ((Number) field).doubleValue() != ((Number) field).intValue()) {
            throw new IllegalArgumentException("数字格式不正确：" + key);
        }
        return ((Number) field).intValue();
    }
}
