package cn.courselens;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A confirmed parcel operation targets the exact record shown in its preview. */
record AiParcelPlan(String type, Target expected, String code, String station, String tracking, int state,
                    String description) implements AiModulePlan {
    record Target(long id, String code, String station, String tracking, int state, boolean confirmed, long updatedAt) {
        static Target from(ParcelRecord row) {
            return new Target(row.id, row.code, row.station, row.trackingNumber, row.state, row.confirmed, row.updatedAt);
        }

        static Target read(JSONObject row) throws JSONException {
            return new Target(row.getLong("id"), row.getString("code"), row.getString("station"),
                    row.getString("tracking"), row.getInt("state"), row.getBoolean("confirmed"), row.getLong("updatedAt"));
        }
    }

    static JSONObject item(ParcelRecord row) throws JSONException {
        return new JSONObject().put("id", row.id).put("code", row.code).put("station", row.station)
                .put("tracking", row.trackingNumber).put("state", row.state).put("confirmed", row.confirmed)
                .put("updatedAt", row.updatedAt);
    }

    static JSONArray context(Context context) throws JSONException {
        JSONArray rows = new JSONArray();
        for (ParcelRecord record : ParcelDatabase.get(context).parcels().all()) rows.put(item(record));
        return rows;
    }

    static AiParcelPlan build(JSONObject op, JSONObject context) throws JSONException {
        if (!context.optBoolean("parcels_available", true)) throw new IllegalArgumentException("快递数据尚未就绪");
        String type = op.getString("type");
        String label = switch (type) {
            case "add_parcel" -> "添加快递";
            case "update_parcel" -> "修改快递";
            case "complete_parcel" -> "标记完成快递";
            case "delete_parcel" -> "删除快递";
            default -> throw new IllegalArgumentException("不支持此快递操作");
        };
        Target target = null;
        ParcelRecord next = new ParcelRecord();
        if (!type.equals("add_parcel")) {
            JSONArray rows = context.getJSONArray("parcels");
            int index = JsonFields.integer(op, "index", 0);
            if (index < 1 || index > rows.length()) throw new IllegalArgumentException("目标已变化");
            target = Target.read(rows.getJSONObject(index - 1));
            next.code = target.code;
            next.station = target.station;
            next.trackingNumber = target.tracking;
            next.state = target.state;
            label += "\n原内容：" + describe(next);
        }
        if (type.equals("add_parcel") || type.equals("update_parcel")) {
            JSONObject value = op.optJSONObject("value");
            if (value == null) throw new IllegalArgumentException("缺少操作内容");
            JsonFields.only(value, "code", "station", "tracking");
            next.code = JsonFields.text(value, "code", next.code);
            next.station = JsonFields.text(value, "station", next.station);
            next.trackingNumber = JsonFields.text(value, "tracking", next.trackingNumber);
            if (target == null && next.code.isEmpty()) next.state = ParcelRecord.TRANSIT;
            ParcelRepository.validate(next);
            label += "\n填写内容：" + describe(next);
        } else if (!op.isNull("value")) {
            throw new IllegalArgumentException("完成或删除操作不能同时修改字段");
        }
        if (type.equals("complete_parcel")) {
            if (!target.confirmed) throw new IllegalArgumentException("请先在快递页核对该记录");
            next.state = ParcelRecord.DONE;
        }
        return new AiParcelPlan(type, target, next.code, next.station, next.trackingNumber, next.state, label);
    }

    private static String describe(ParcelRecord row) {
        return "取件码：" + row.code + "  地址：" + row.station + "  运单：" + row.trackingNumber;
    }

    void apply(Context context) {
        ParcelDatabase db = ParcelDatabase.get(context);
        ParcelRepository repository = new ParcelRepository(context);
        db.runInTransaction(() -> {
            ParcelRecord row = expected == null ? new ParcelRecord() : db.parcels().get(expected.id);
            if (row == null || expected != null && !expected.equals(Target.from(row))) {
                throw new IllegalStateException("快递已变化，请重新提问");
            }
            if (type.equals("delete_parcel")) {
                repository.delete(row.id);
                return;
            }
            row.code = code;
            row.station = station;
            row.trackingNumber = tracking;
            row.state = state;
            repository.save(row);
        });
    }
}
