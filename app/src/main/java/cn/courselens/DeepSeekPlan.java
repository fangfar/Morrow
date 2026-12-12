package cn.courselens;

import java.util.*;
import org.json.*;

final class DeepSeekPlan {
 final String courses,exams,description;
 final AiModulePlan module;
 static DeepSeekPlan module(AiModulePlan module,String courses,String exams){
  return new DeepSeekPlan(courses,exams,module.description(),module);
 }
 private DeepSeekPlan(String courses,String exams,String description){this(courses,exams,description,null);}
 private DeepSeekPlan(String courses,String exams,String description,AiModulePlan module){
  this.courses=courses;this.exams=exams;this.description=description;this.module=module;
 }
 static String courseText(Course c){return c.name+" · 星期"+"一二三四五六日".charAt(c.day-1)+" · 第 "+c.start+"–"+c.end+" 节 · 第 "+c.weeks+" 周"+(c.room.isEmpty()?"":" · "+c.room)+(c.teacher.isEmpty()?"":" · "+c.teacher)+(c.details.isEmpty()?"":" · "+c.details)+(c.className.isEmpty()?"":" · "+c.className);}
 static DeepSeekPlan build(JSONObject operation, String raw, String examRaw, ClassTimes times) throws Exception {
  JsonFields.only(operation, "type", "index", "value");
  String type = operation.getString("type");
  List<Course> rows = Course.parse(raw);
  ExamRecords exams = ExamRecords.parse(examRaw);
  int index = JsonFields.integer(operation, "index", -1) - 1;
  JSONObject value = operation.optJSONObject("value");
  String before = "", after = "";
  boolean add = type.startsWith("add_"), delete = type.startsWith("delete_");
  String title = add ? "添加" : delete ? "删除" : "修改";
  if (type.equals("add_course") || type.equals("update_course") || type.equals("delete_course")) {
   title += "课程时段";
   Course old = null;
   if (!add) {
    if (index < 0 || index >= rows.size()) throw new IllegalArgumentException("课程已不存在，请重新提问");
    old = rows.get(index);
    before = courseText(old);
   }
   if (delete) {
    if (value != null) throw new IllegalArgumentException("删除操作格式不正确");
    rows.remove(index);
   } else {
    if (value == null) throw new IllegalArgumentException("课程信息不完整");
    Course next = editedCourse(value, old, times);
    after = courseText(next);
    if (add) rows.add(next);
    else rows.set(index, next);
   }
   List<String> encoded = new ArrayList<>();
   for (Course course : rows) encoded.add(course.encode());
   raw = String.join("\n", encoded);
  } else if (type.equals("add_exam") || type.equals("update_exam") || type.equals("delete_exam")) {
   title += "考试记录";
   ExamRecords.Exam old = null, next = null;
   if (!add) {
    if (index < 0 || index >= exams.all.size()) throw new IllegalArgumentException("考试记录已不存在，请重新提问");
    old = exams.all.get(index);
    before = old.description();
   }
   if (delete) {
    if (value != null) throw new IllegalArgumentException("删除操作格式不正确");
   } else {
    if (value == null) throw new IllegalArgumentException("考试信息不完整");
    next = new ExamRecords.Exam(value, old);
    after = next.description();
   }
   examRaw = exams.withChange(old, next);
  } else throw new IllegalArgumentException("不支持此操作");
  String description = title + (before.isEmpty() ? "" : "\n原内容：" + before)
    + (after.isEmpty() ? "" : "\n新内容：" + after);
  return new DeepSeekPlan(raw, examRaw, description);
 }

 private static Course editedCourse(JSONObject value, Course old, ClassTimes times) throws JSONException {
  JsonFields.only(value, "name", "day", "start", "end", "weeks", "room", "teacher", "details");
  String details = JsonFields.text(value, "details", old == null ? "" : old.details);
  if (old != null && old.schoolAdjusted() && !Arrays.asList(details.split("；")).contains(Course.SCHOOL_ADJUSTED)) {
   details = Course.optionalText(details + "；" + Course.SCHOOL_ADJUSTED);
  }
  Course course = new Course(
    JsonFields.integer(value, "day", old == null ? 0 : old.day),
    JsonFields.integer(value, "start", old == null ? 0 : old.start),
    JsonFields.integer(value, "end", old == null ? 0 : old.end),
    JsonFields.text(value, "name", old == null ? "" : old.name),
    JsonFields.text(value, "room", old == null ? "" : old.room),
    JsonFields.text(value, "weeks", old == null ? "" : old.weeks),
    JsonFields.text(value, "teacher", old == null ? "" : old.teacher),
    details, old == null ? "" : old.className);
  Course.parse(course.encode());
  times.validate(Collections.singletonList(course));
  return course;
 }

 static JSONArray courseContext(String raw)throws Exception{JSONArray out=new JSONArray();List<Course> rows=Course.parse(raw);for(int i=0;i<rows.size();i++){Course c=rows.get(i);out.put(new JSONObject().put("index",i+1).put("name",c.name).put("day",c.day).put("start",c.start).put("end",c.end).put("weeks",c.weeks).put("room",c.room).put("teacher",c.teacher).put("details",c.details));}return out;}
 static JSONArray examContext(String raw) throws JSONException {
  JSONArray exams = ExamRecords.parse(raw).copyRows();
  for (int i = 0; i < exams.length(); i++) exams.getJSONObject(i).put("index", i + 1);
  return exams;
 }
}
