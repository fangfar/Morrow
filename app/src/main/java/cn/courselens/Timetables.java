package cn.courselens;

import android.content.*;
import java.util.*;

final class Timetables {
 private static SharedPreferences registry(Context context){return context.getSharedPreferences("timetables",Context.MODE_PRIVATE);}
 static String active(Context context){return registry(context).getString("active","");}
 static SharedPreferences preferences(Context context){return preferences(context,active(context));}
 static SharedPreferences preferences(Context context,String id){return context.getSharedPreferences(preferenceName(context,id),Context.MODE_PRIVATE);}
 static String preferenceName(Context context,String id){
  String name=MainActivity.class.getName(),prefix=context.getPackageName()+".";if(name.startsWith(prefix))name=name.substring(prefix.length());
  return name+(id.isEmpty()?"":".timetable."+id);
 }
 static Map<String,String> names(Context context){
  SharedPreferences registry=registry(context);Map<String,String> names=new LinkedHashMap<>();names.put("",registry.getString("name.","我的课表"));
  for(String id:registry.getString("ids","").split("\n"))if(!id.isEmpty())names.put(id,registry.getString("name."+id,"课表"));return names;
 }
 static boolean imported(SharedPreferences prefs) {
  String notes = prefs.getString("notes", "");
  return prefs.contains("syncSource") || prefs.getBoolean("schoolImported",
    notes.startsWith("已从学校同步") || notes.startsWith("已从网页导入"));
 }
 static String sourceLabel(Context context,String id){
  SharedPreferences prefs=preferences(context,id);
  if(!imported(prefs))return "本地课表 · 未绑定来源";
  String school=prefs.getString("syncSource",prefs.getString("school","squ"));
  if(school.equals("squ"))return "宿迁学院";
  if(school.equals("xzit"))return "徐州工程学院";
  if(school.equals("web")){
   String url=prefs.getString("webTimetableUrl","");if(SchoolClient.allowed(url))return "宿迁学院 · 网页导入";
   if(WebTimetableActivity.allowed(url)){String host=java.net.URI.create(url).getHost();if(host.equalsIgnoreCase("jwglxt.xzit.edu.cn"))return "徐州工程学院 · 网页导入";return "网页导入 · "+host;}
   return "网页导入 · 来源待绑定";
  }
  return "来源待绑定";
 }
 static void select(Context context,String id){
  if(!names(context).containsKey(id))throw new IllegalArgumentException("课表不存在。");SharedPreferences prefs=preferences(context,id);ClassTimes times=ClassTimes.parse(prefs.getString("classTimes",""));times.validate(Course.parse(prefs.getString("courses","")));
  new TimetableWrite(registry(context)).put("active",id).commit();
 }
 private static String checkedName(String name){name=name.trim();if(name.isEmpty()||name.length()>40)throw new IllegalArgumentException("课表名称请填写 1–40 个字。");return name;}
 static void rename(Context context,String id,String name){
  if(!names(context).containsKey(id))throw new IllegalArgumentException("课表不存在。");
  new TimetableWrite(registry(context)).put("name."+id,checkedName(name)).commit();
 }
 static void add(Context context,String name,String school,ClassTimes times,String term){
  name=checkedName(name);
  String id=UUID.randomUUID().toString();
  new TimetableWrite(preferences(context,id)).put("school", school).put("classTimes", times.encode())
    .put("term", term).put("week", 1).commit();
  SharedPreferences registry = registry(context);
  String ids = registry.getString("ids", "");
  try {
   new TimetableWrite(registry).put("ids", ids.isEmpty() ? id : ids+"\n"+id)
     .put("name."+id, name).put("active", id).commit();
  } catch (TimetableWrite.RollbackFailure uncertain) {
   // The on-disk index may still reference the new table.
   throw uncertain;
  } catch (TimetableWrite.Failure failed) {
   context.deleteSharedPreferences(preferenceName(context,id));
   throw failed;
  }
 }
}
