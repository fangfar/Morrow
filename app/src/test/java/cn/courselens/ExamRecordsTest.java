package cn.courselens;

import static org.junit.Assert.*;
import java.time.LocalDate;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class ExamRecordsTest {
    private static final String A = "{\"name\":\"甲\",\"date\":\"2026-12-31\"}";
    private static final String B = "{\"name\":\"乙\",\"date\":\"2026-12-31\",\"time\":\"09:00\"}";
    private static final String RAW = "[" + A + "," + B + "," + A + "]";

    @Test public void duplicateEntriesKeepTheirOwnPositionAndOriginalFields() throws Exception {
        ExamRecords snapshot = ExamRecords.parse(RAW);
        List<ExamRecords.Exam> day = snapshot.on(LocalDate.parse("2026-12-31"));
        assertEquals(3, day.size());
        assertEquals("甲 · 2026-12-31 · 时间未提供", day.get(0).description());
        assertEquals("乙", day.get(1).name);
        assertThrows(UnsupportedOperationException.class, day::clear);
        JSONArray remaining = new JSONArray(snapshot.withChange(day.get(2), null));
        assertEquals(2, remaining.length());
        assertFalse(remaining.getJSONObject(0).has("time"));
        assertEquals("乙", remaining.getJSONObject(1).getString("name"));
        assertEquals(3, snapshot.all.size());
        ExamRecords another = ExamRecords.parse(RAW);
        assertThrows(IllegalArgumentException.class, () -> another.withChange(day.get(0), null));
    }

    @Test public void contextIndicesNeverLeakIntoStoredDataAndUpdatesPreserveOptionalEnd() throws Exception {
        JSONArray context = DeepSeekPlan.examContext(RAW);
        assertEquals(3, context.getJSONObject(2).getInt("index"));
        assertFalse(context.getJSONObject(0).has("room"));
        DeepSeekPlan update = DeepSeekPlan.build(new JSONObject("{type:update_exam,index:2,value:{room:'A201'}}"),
                "", RAW, ClassTimes.DEFAULT);
        JSONObject changed = new JSONArray(update.exams).getJSONObject(1);
        assertFalse(changed.has("index"));
        assertFalse(changed.has("end_time"));
        assertEquals("09:00", changed.getString("time"));
        assertEquals("A201", changed.getString("room"));
    }

    @Test public void rejectUnreadableDataAndUnknownFieldsAsAnEntireSnapshot() {
        for (String invalid : new String[]{"{\"date\":\"2026-12-31\",\"name\":7}",
                "{\"name\":\"甲\",\"date\":\"2026-02-29\"}",
                "{\"name\":\"甲\",\"date\":\"2026-12-31\",\"index\":1}",
                "{\"name\":\"甲\",\"date\":\"2026-12-31\",\"end_time\":\"08:00\"}"}) {
            assertThrows(RuntimeException.class, () -> ExamRecords.parse("[" + A + "," + invalid + "]"));
        }
    }

    @Test public void limitAppliesBeforeSavingButAllowsEditingAndDeleting() throws Exception {
        JSONArray rows = new JSONArray();
        for (int i = 0; i < 500; i++) rows.put(new JSONObject(A));
        String full = rows.toString();
        assertEquals(500, ExamRecords.parse(full).all.size());
        assertThrows(IllegalArgumentException.class, () -> DeepSeekPlan.build(
                new JSONObject("{type:add_exam,value:" + A + "}"), "", full, ClassTimes.DEFAULT));
        DeepSeekPlan update = DeepSeekPlan.build(new JSONObject("{type:update_exam,index:500,value:{room:'B'}}"),
                "", full, ClassTimes.DEFAULT);
        assertEquals("B", ExamRecords.parse(update.exams).all.get(499).room);
        DeepSeekPlan delete = DeepSeekPlan.build(new JSONObject("{type:delete_exam,index:500}"),
                "", full, ClassTimes.DEFAULT);
        assertEquals(499, ExamRecords.parse(delete.exams).all.size());
        rows.put(new JSONObject(B));
        assertThrows(IllegalArgumentException.class, () -> ExamRecords.parse(rows.toString()));
    }

    @Test public void weekBoundariesAndUnknownTimesWorkAcrossNewYear() throws Exception {
        ExamRecords records = ExamRecords.parse("[" + A + "," + B
                + ",{\"name\":\"丙\",\"date\":\"2027-01-03\",\"time\":\"21:30\"}"
                + ",{\"name\":\"丁\",\"date\":\"2027-01-04\"}]");
        LocalDate start = LocalDate.parse("2026-12-28");
        ClassTimes times = ClassTimes.parse("09:00-09:45");
        TimetableWeek week = new TimetableWeek(start, times, records);
        assertEquals(2, week.cards.size());
        assertEquals(3, week.cards.get(0).day);
        assertEquals(0f, week.cards.get(0).top, 0f);
        assertEquals(6, week.cards.get(1).day);
        assertTrue(week.axis.height >= week.cards.get(1).top + week.cards.get(1).height);
        TimetableWeek next = new TimetableWeek(start.plusWeeks(1), times, records);
        assertTrue(next.hasExams);
        assertTrue(next.cards.isEmpty());
        assertEquals(1f, next.axis.height, 0f);
        assertFalse(new TimetableWeek(start.minusWeeks(1), times, records).hasExams);
    }
}
