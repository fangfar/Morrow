package cn.courselens;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One validated snapshot of a timetable's aiExams, in storage order. */
final class ExamRecords {
    private static final int LIMIT = 500;
    static final ExamRecords EMPTY = new ExamRecords();
    private final String raw;
    final List<Exam> all;
    private final Map<LocalDate, List<Exam>> days = new HashMap<>();

    static final class Exam {
        final String name, time, endTime, room;
        final LocalDate date;
        private final boolean includeEnd;

        Exam(JSONObject value, Exam previous) throws JSONException {
            JsonFields.only(value, "name", "date", "time", "end_time", "room");
            name = JsonFields.text(value, "name", previous == null ? "" : previous.name);
            String day = JsonFields.text(value, "date", previous == null ? "" : previous.date.toString());
            time = JsonFields.text(value, "time", previous == null ? "" : previous.time);
            room = JsonFields.text(value, "room", previous == null ? "" : previous.room);
            endTime = JsonFields.text(value, "end_time", previous == null ? "" : previous.endTime);
            includeEnd = value.has("end_time") || (previous != null && previous.includeEnd);

            if (name.isEmpty() || !day.matches("\\d{4}-\\d{2}-\\d{2}")) {
                throw new IllegalArgumentException("考试需要名称和完整日期");
            }
            date = LocalDate.parse(day);
            LocalTime start = null;
            if (!time.isEmpty()) {
                if (!time.matches("\\d{2}:\\d{2}")) throw new IllegalArgumentException("考试时间应为 HH:mm");
                start = LocalTime.parse(time);
            }
            if (!endTime.isEmpty() && (start == null || !endTime.matches("\\d{2}:\\d{2}")
                    || !LocalTime.parse(endTime).isAfter(start))) {
                throw new IllegalArgumentException("考试结束时间应晚于开始时间");
            }
        }

        private JSONObject json() throws JSONException {
            JSONObject result = new JSONObject().put("name", name).put("date", date.toString())
                    .put("time", time).put("room", room);
            if (includeEnd) result.put("end_time", endTime);
            return result;
        }

        String description() {
            String when = time.isEmpty() ? " · 时间未提供" : " " + time + (endTime.isEmpty() ? "" : "–" + endTime);
            return name + " · " + date + when + (room.isEmpty() ? "" : " · " + room);
        }
    }

    static ExamRecords parse(String raw) throws JSONException {
        return "[]".equals(raw) ? EMPTY : new ExamRecords(raw);
    }

    private ExamRecords() {
        raw = "[]";
        all = Collections.emptyList();
    }

    private ExamRecords(String raw) throws JSONException {
        this.raw = raw;
        JSONArray rows = new JSONArray(raw);
        if (rows.length() > LIMIT) throw new IllegalArgumentException("考试记录过多");
        List<Exam> exams = new ArrayList<>(rows.length());
        for (int i = 0; i < rows.length(); i++) {
            Exam exam = new Exam(rows.getJSONObject(i), null);
            exams.add(exam);
            days.computeIfAbsent(exam.date, ignored -> new ArrayList<>()).add(exam);
        }
        days.replaceAll((date, entries) -> Collections.unmodifiableList(entries));
        all = Collections.unmodifiableList(exams);
    }

    List<Exam> on(LocalDate date) {
        return days.getOrDefault(date, Collections.emptyList());
    }

    JSONArray copyRows() throws JSONException {
        return new JSONArray(raw);
    }

    // Edit a fresh copy to preserve optional fields on untouched records and keep UI snapshots immutable.
    String withChange(Exam previous, Exam replacement) throws JSONException {
        if (previous == null && replacement == null) throw new IllegalArgumentException("考试信息不完整");
        JSONArray rows = copyRows();
        if (previous == null) {
            if (rows.length() >= LIMIT) throw new IllegalArgumentException("考试记录过多");
            rows.put(replacement.json());
        } else {
            int index = all.indexOf(previous);
            if (index < 0) throw new IllegalArgumentException("考试记录已不存在。");
            if (replacement == null) rows.remove(index);
            else rows.put(index, replacement.json());
        }
        return rows.toString();
    }
}
