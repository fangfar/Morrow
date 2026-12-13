package cn.courselens;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/** Account-scoped offline display data; never stores passwords, cookies or signed URLs. */
final class ChaoxingCache {
 static final int MAX_BYTES=10*1024*1024;
 private final AtomicFile file;
 ChaoxingCache(Context context,String account)throws Exception {
  byte[] digest=MessageDigest.getInstance("SHA-256").digest(account.trim().getBytes(StandardCharsets.UTF_8));StringBuilder key=new StringBuilder();for(byte value:digest)key.append(String.format(java.util.Locale.ROOT,"%02x",value&255));
  file=new AtomicFile(new File(context.getFilesDir(),"chaoxing-work-"+key+".json"));
 }
 boolean sameAccount(ChaoxingCache other) {
  return other != null && file.getBaseFile().equals(other.file.getBaseFile());
 }

 // Pages share the same account file. Failed or abandoned network requests must not
 // keep a page or its task snapshot alive. All accesses hold ChaoxingCache.class.
 private static final Set<Attempt> active = Collections.newSetFromMap(new WeakHashMap<>());

 static synchronized void clearAll(Context context)throws IOException {
  active.clear();
  File[] files=context.getFilesDir().listFiles();if(files==null)throw new IOException("任务数据目录无法读取");
  for(File cached:files)if(cached.getName().matches("chaoxing-work-[0-9a-f]{64}\\.json(\\.bak|\\.new)?")&&!cached.delete()&&cached.exists())throw new IOException("任务缓存删除失败");
 }
 private static void checkSize(int count) throws JSONException {
  if (count > 20000) throw new JSONException("Cache entries exceed limit");
 }

 private static String text(String value) throws JSONException {
  if (value == null || value.length() > 8192) throw new JSONException("Invalid cached field");
  return value;
 }

 private static String text(JSONObject item, String key) throws JSONException {
  return text(item.getString(key));
 }

 private static long deletionTime(long value) throws JSONException {
  if (value < 0) throw new JSONException("Invalid deletion time");
  return value;
 }

 private static JSONArray encodeWorks(List<ChaoxingClient.Work> works) throws JSONException {
  checkSize(works.size());
  JSONArray items = new JSONArray();
  for (ChaoxingClient.Work work : works) {
   items.put(new JSONObject().put("course", text(work.course)).put("title", text(work.title))
     .put("status", text(work.status)).put("deadline", text(work.deadline))
     .put("courseKey", text(work.courseKey)).put("workKey", text(work.workKey))
     .put("deletedAt", deletionTime(work.deletedAt)).put("edited", work.edited)
     .put("deadlineEdited", work.deadlineEdited).put("originalTitle", text(work.originalTitle)));
  }
  return items;
 }

 private static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("[0-9]{1,256}");
 private static final java.util.regex.Pattern COURSE_KEY = java.util.regex.Pattern.compile("[0-9]{1,256}:[0-9]{1,256}");

 private static void validate(ChaoxingClient.Result result) throws JSONException {
  if (result.total < 0 || result.checked < 0 || result.checked > result.total)
   throw new JSONException("Invalid cached counts");
  if (result.intervalMinutes < 0 || result.intervalMinutes > TaskRefresh.MAX_MINUTES || result.lastAttempt < 0)
   throw new JSONException("Invalid refresh settings");
  checkSize(result.warnings.size());
  checkSize(result.courses.size());
  checkSize(result.disabledCourses.size());
  for (String warning : result.warnings)
   if (warning == null || warning.length() > 16384) throw new JSONException("Invalid cached warning");
  for (ChaoxingClient.Subject course : result.courses) {
   text(course.name);
   if (!ID.matcher(text(course.id)).matches() || !ID.matcher(text(course.clazz)).matches())
    throw new JSONException("Invalid course identity");
  }
  for (String key : result.disabledCourses)
   if (!COURSE_KEY.matcher(text(key)).matches()) throw new JSONException("Invalid disabled course");
 }

 static String encode(ChaoxingClient.Result result) throws JSONException {
  validate(result);
  JSONArray courses = new JSONArray();
  for (ChaoxingClient.Subject course : result.courses)
   courses.put(new JSONObject().put("name", course.name).put("id", course.id).put("clazz", course.clazz));
  return new JSONObject().put("schema", 1).put("total", result.total).put("checked", result.checked)
    .put("items", encodeWorks(result.items)).put("warnings", new JSONArray(result.warnings))
    .put("courses", courses).put("disabledCourses", new JSONArray(result.disabledCourses))
    .put("deleted", encodeWorks(result.deleted)).put("intervalMinutes", result.intervalMinutes)
    .put("lastAttempt", result.lastAttempt).toString();
 }

 private static JSONArray array(JSONObject value, String key) throws JSONException {
  JSONArray items = value.has(key) ? value.getJSONArray(key) : new JSONArray();
  checkSize(items.length());
  return items;
 }
 private static void decodeWorks(JSONArray items,List<ChaoxingClient.Work> result)throws JSONException {
  for(int i=0;i<items.length();i++){JSONObject item=items.getJSONObject(i);ChaoxingClient.Work work=new ChaoxingClient.Work(text(item,"course"),text(item,"title"),text(item,"status"),"");work.deadline=text(item,"deadline");work.courseKey=item.has("courseKey")?text(item,"courseKey"):"";work.workKey=item.has("workKey")?text(item,"workKey"):"";work.edited=item.optBoolean("edited",false);work.deadlineEdited=item.optBoolean("deadlineEdited",false);work.originalTitle=item.has("originalTitle")?text(item,"originalTitle"):"";work.deletedAt=item.has("deletedAt")?deletionTime(item.getLong("deletedAt")):0;result.add(work);}
 }
 static ChaoxingClient.Result decode(String json)throws JSONException {
  JSONObject value = new JSONObject(json);
  if (value.getInt("schema") != 1) throw new JSONException("Unsupported cache schema");
  if (!value.has("items") || !value.has("warnings")) throw new JSONException("Missing cache data");
  ChaoxingClient.Result result = new ChaoxingClient.Result();
  result.total = value.getInt("total");
  result.checked = value.getInt("checked");
  result.intervalMinutes = value.has("intervalMinutes") ? value.getInt("intervalMinutes") : 60;
  result.lastAttempt = value.has("lastAttempt") ? value.getLong("lastAttempt") : 0;
  JSONArray warnings = array(value, "warnings"), courses = array(value, "courses"), disabled = array(value, "disabledCourses");
  for (int i = 0; i < warnings.length(); i++) result.warnings.add(warnings.getString(i));
  for (int i = 0; i < courses.length(); i++) {
   JSONObject course = courses.getJSONObject(i);
   result.courses.add(new ChaoxingClient.Subject(course.getString("name"), course.getString("id"), course.getString("clazz"), ""));
  }
  for (int i = 0; i < disabled.length(); i++) result.disabledCourses.add(disabled.getString(i));
  validate(result);
  decodeWorks(array(value, "items"), result.items);
  decodeWorks(array(value, "deleted"), result.deleted);
  return result;
 }

 ChaoxingClient.Result load() throws Exception {
  synchronized (ChaoxingCache.class) {
   if (!AtomicStorage.exists(file)) return null;
   return decode(new String(AtomicStorage.read(file, MAX_BYTES), StandardCharsets.UTF_8));
  }
 }

 void save(ChaoxingClient.Result result) throws Exception {
  synchronized (ChaoxingCache.class) {
   byte[] data = encode(result).getBytes(StandardCharsets.UTF_8);
   if (data.length > MAX_BYTES) throw new IOException("Offline data too large");
   AtomicStorage.write(file, data);
  }
 }
 // Hold the same lock as load, save and clearAll across the entire read-modify-write.
 ChaoxingClient.Result update(java.util.function.Consumer<ChaoxingClient.Result> edit) throws Exception {
  synchronized (ChaoxingCache.class) {
   ChaoxingClient.Result latest = load();
   if (latest == null) latest = new ChaoxingClient.Result();
   edit.accept(latest);
   save(latest);
   return latest;
  }
 }

 record Refresh(ChaoxingClient.Result data, int added, int updated) {}

 final class Attempt {
  final ChaoxingClient.Result start;

  private Attempt(ChaoxingClient.Result start) { this.start = start; }
  ChaoxingCache cache() { return ChaoxingCache.this; }
  Refresh commit(ChaoxingClient.Result fresh) throws Exception {
   return mergeAndSave(this, fresh);
  }
 }

 Attempt beginRefresh() throws Exception {
  synchronized (ChaoxingCache.class) {
   Attempt next = new Attempt(update(data -> data.lastAttempt = System.currentTimeMillis()));
   active.removeIf(request -> sameAccount(request.cache()));
   active.add(next);
   return next;
  }
 }

 private Refresh mergeAndSave(Attempt request, ChaoxingClient.Result fresh) throws Exception {
  ChaoxingClient.Result before, result;
  synchronized (ChaoxingCache.class) {
   if (!active.contains(request)) throw new TaskChange.Stale();
   before = load();
   if (before == null) throw new TaskChange.Stale();
   result = merge(before, fresh);
   save(result);
   active.remove(request);
  }
  TaskMatches.History history = new TaskMatches.History(before.items);
  int added = 0, updated = 0;
  for (ChaoxingClient.Work item : result.items) {
   ChaoxingClient.Work previous = history.find(item);
   if (previous == null) added++;
   else if (!previous.title.equals(item.title) || !previous.deadline.equals(item.deadline)
     || !previous.status.equals(item.status)) updated++;
  }
  return new Refresh(result, added, updated);
 }

 static ChaoxingClient.Work copy(ChaoxingClient.Work value){ChaoxingClient.Work copy=new ChaoxingClient.Work(value.course,value.title,value.status,value.url);copy.deadline=value.deadline;copy.courseKey=value.courseKey;copy.workKey=value.workKey;copy.deletedAt=value.deletedAt;copy.edited=value.edited;copy.deadlineEdited=value.deadlineEdited;copy.originalTitle=value.originalTitle;return copy;}
 static ChaoxingClient.Work find(List<ChaoxingClient.Work> items, ChaoxingClient.Work target) {
  return TaskMatches.find(items, target);
 }
 static ChaoxingClient.Result copy(ChaoxingClient.Result source){
  ChaoxingClient.Result result=new ChaoxingClient.Result();if(source==null)return result;result.total=source.total;result.checked=source.checked;result.courses.addAll(source.courses);result.warnings.addAll(source.warnings);result.disabledCourses.addAll(source.disabledCourses);result.intervalMinutes=source.intervalMinutes;result.lastAttempt=source.lastAttempt;for(ChaoxingClient.Work item:source.items)result.items.add(copy(item));for(ChaoxingClient.Work item:source.deleted)result.deleted.add(copy(item));return result;
 }
 private static Map<String, String> courseNames(List<ChaoxingClient.Subject> courses) {
  Map<String, String> names = new HashMap<>();
  for (ChaoxingClient.Subject course : courses) names.merge(course.name, course.key(), (a, b) -> "");
  return names;
 }

 private static String courseKey(ChaoxingClient.Work work, Map<String, String> names) {
  if (work.courseKey.isEmpty()) work.courseKey = names.getOrDefault(work.course, "");
  return work.courseKey.isEmpty() ? "legacy:" + work.course : work.courseKey;
 }
 static java.util.function.Predicate<ChaoxingClient.Work> visibility(ChaoxingClient.Result result) {
  if (result.disabledCourses.isEmpty()) return work -> true;
  Map<String, String> names = courseNames(result.courses);
  return work -> !result.disabledCourses.contains(work.courseKey.isEmpty()
    ? names.getOrDefault(work.course, "") : work.courseKey);
 }

 static boolean visible(ChaoxingClient.Result result, ChaoxingClient.Work work) {
  if (!work.courseKey.isEmpty()) return !result.disabledCourses.contains(work.courseKey);
  return visibility(result).test(work);
 }
 static ChaoxingClient.Result merge(ChaoxingClient.Result old,ChaoxingClient.Result fresh){
  ChaoxingClient.Result result = new ChaoxingClient.Result();
  result.total = fresh.total;
  result.checked = fresh.checked;
  result.warnings.addAll(fresh.warnings);
  Map<String, ChaoxingClient.Subject> courses = new LinkedHashMap<>();
  if (old != null) {
   result.intervalMinutes = old.intervalMinutes;
   result.lastAttempt = old.lastAttempt;
   result.disabledCourses.addAll(old.disabledCourses);
   for (ChaoxingClient.Work row : old.deleted) result.deleted.add(copy(row));
   for (ChaoxingClient.Subject course : old.courses) courses.put(course.key(), course);
  }
  for (ChaoxingClient.Subject course : fresh.courses)
   courses.put(course.key(), new ChaoxingClient.Subject(course.name, course.id, course.clazz, ""));
  result.courses.addAll(courses.values());
  Map<String, String> names = courseNames(result.courses);
  Map<String,List<ChaoxingClient.Work>> before=new LinkedHashMap<>(),after=new LinkedHashMap<>(),deleted=new LinkedHashMap<>();
  if(old!=null)for(ChaoxingClient.Work value:old.items){ChaoxingClient.Work work=copy(value);String key=courseKey(work,names);before.computeIfAbsent(key,k->new ArrayList<>()).add(work);}
  for(ChaoxingClient.Work work:result.deleted)deleted.computeIfAbsent(courseKey(work,names),k->new ArrayList<>()).add(work);
  for(ChaoxingClient.Work work:fresh.items)after.computeIfAbsent(work.courseKey,k->new ArrayList<>()).add(work);
  Set<String> keys=new LinkedHashSet<>(before.keySet());keys.addAll(after.keySet());int retained=0;
  for(String key:keys){List<ChaoxingClient.Work> previous=before.getOrDefault(key,Collections.emptyList()),updated=after.getOrDefault(key,Collections.emptyList());
   TaskMatches.Course index = new TaskMatches.Course(previous, updated);
   Set<ChaoxingClient.Work> replaced = Collections.newSetFromMap(new IdentityHashMap<>());
   List<ChaoxingClient.Work> incoming = new ArrayList<>(updated.size());
   for (ChaoxingClient.Work value : updated) {
    ChaoxingClient.Work earlier = index.previous(value);
    if (earlier != null) replaced.add(earlier);
    ChaoxingClient.Work work;
    if (earlier != null && earlier.edited) {
     work = copy(earlier);
     if (!earlier.deadlineEdited && earlier.deadline.equals("截止时间未知")) work.deadline = value.deadline;
     work.courseKey = value.courseKey;
     work.workKey = value.workKey;
    } else {
     work = copy(value);
     if (earlier != null && work.deadline.equals("截止时间未知")) work.deadline = earlier.deadline;
    }
    incoming.add(work);
   }
   boolean complete = Boolean.TRUE.equals(fresh.readCourses.get(key));
   for (ChaoxingClient.Work work : previous)
    if (!replaced.contains(work) && (work.edited || !complete)) result.items.add(work);
   if (!complete && !previous.isEmpty() && !fresh.requested.contains(key)
     && !result.disabledCourses.contains(key)) retained++;
   result.items.addAll(incoming);
  }
  // Resolve legacy keys before filtering. Only courses with deletion history need another index.
  Map<String, List<ChaoxingClient.Work>> combined = new HashMap<>();
  for (ChaoxingClient.Work work : result.items) {
   String key = courseKey(work, names);
   if (deleted.containsKey(key)) combined.computeIfAbsent(key, k -> new ArrayList<>()).add(work);
  }
  Set<ChaoxingClient.Work> hidden = Collections.newSetFromMap(new IdentityHashMap<>());
  for (Map.Entry<String, List<ChaoxingClient.Work>> group : combined.entrySet()) {
   TaskMatches.Course index = new TaskMatches.Course(deleted.get(group.getKey()), group.getValue());
   for (ChaoxingClient.Work work : group.getValue()) if (index.deleted(work)) hidden.add(work);
  }
  if (!hidden.isEmpty()) result.items.removeIf(hidden::contains);
  if(retained>0)result.warnings.add("另有 "+retained+" 门课程本次未刷新，继续显示本机作业。");return result;
 }
}
