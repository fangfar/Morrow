package cn.courselens;

import android.content.*;import org.json.*;import java.util.UUID;

final class AiChats {
 private final SharedPreferences prefs;private JSONObject state;private final boolean temporary;
 AiChats(Context context)throws Exception{this(context,false);}
 AiChats(Context context,boolean temporary)throws Exception{this.temporary=temporary;prefs=context.getSharedPreferences("ai_chats",Context.MODE_PRIVATE);String saved=temporary?null:prefs.getString("state",null);if(saved==null){state=new JSONObject().put("projects",new JSONArray());newProject("默认项目");}else{state=new JSONObject(saved);project();chat();}}
 JSONArray projects()throws Exception{return state.getJSONArray("projects");}
 JSONObject project()throws Exception{JSONArray rows=projects();for(int i=0;i<rows.length();i++)if(rows.getJSONObject(i).getString("id").equals(state.getString("project")))return rows.getJSONObject(i);throw new IllegalStateException("项目记录无法读取");}
 JSONObject projectContext() throws Exception {
  JSONObject current = project();
  return new JSONObject().put("id", current.getString("id")).put("name", current.getString("name"))
    .put("memory", current.getString("memory")).put("temporary", temporary);
 }
 JSONObject chat()throws Exception{JSONArray rows=project().getJSONArray("chats");for(int i=0;i<rows.length();i++)if(rows.getJSONObject(i).getString("id").equals(state.getString("chat")))return rows.getJSONObject(i);throw new IllegalStateException("聊天记录无法读取");}
 // Resolve by ID again at completion. A deleted chat must never be recreated by a delayed result.
 record Destination(AiChats store, String projectId, String chatId) {
  boolean selected() throws Exception {
   return store.project().getString("id").equals(projectId) && store.chat().getString("id").equals(chatId);
  }

  void appendResult(String message) throws Exception {
   if (store.temporary) return;
   JSONArray projects = store.projects();
   for (int i = 0; i < projects.length(); i++) {
    JSONObject project = projects.getJSONObject(i);
    if (!projectId.equals(project.getString("id"))) continue;
    JSONArray chats = project.getJSONArray("chats");
    for (int j = 0; j < chats.length(); j++) {
     JSONObject chat = chats.getJSONObject(j);
     if (!chatId.equals(chat.getString("id"))) continue;
     chat.getJSONArray("messages").put(new JSONObject().put("role", "system").put("content", message));
     store.save();
     return;
    }
   }
  }
 }

 Destination destination() throws Exception {
  return new Destination(this, project().getString("id"), chat().getString("id"));
 }

 void newProject(String name)throws Exception{if(name.trim().isEmpty()||name.length()>40||projects().length()>=50)throw new IllegalArgumentException("项目名称应为1–40字，最多50个项目");JSONObject p=new JSONObject().put("id",UUID.randomUUID().toString()).put("name",name.trim()).put("memory","").put("chats",new JSONArray());projects().put(p);state.put("project",p.getString("id"));newChat();}
 void newChat()throws Exception{JSONArray chats=project().getJSONArray("chats");if(chats.length()>=200)throw new IllegalArgumentException("本项目聊天数量已达上限");JSONObject chat=blankChat();chats.put(chat);state.put("chat",chat.getString("id"));save();}
 private JSONObject blankChat()throws Exception{return new JSONObject().put("id",UUID.randomUUID().toString()).put("title","新聊天").put("strength",0).put("messages",new JSONArray());}
 void deleteChat(String projectId,String chatId)throws Exception{
  String before=state.toString();try{JSONArray projects=projects();for(int i=0;i<projects.length();i++){JSONObject project=projects.getJSONObject(i);if(!project.getString("id").equals(projectId))continue;JSONArray rows=project.getJSONArray("chats");for(int j=0;j<rows.length();j++){if(!rows.getJSONObject(j).getString("id").equals(chatId))continue;rows.remove(j);if(rows.length()==0)rows.put(blankChat());if(projectId.equals(state.getString("project"))&&chatId.equals(state.getString("chat")))state.put("chat",rows.getJSONObject(Math.min(j,rows.length()-1)).getString("id"));save();return;}}throw new IllegalArgumentException("聊天已经变化");}catch(Exception e){state=new JSONObject(before);throw e;}
 }
 void select(String projectId,String chatId)throws Exception{state.put("project",projectId);if(chatId==null){JSONArray chats=project().getJSONArray("chats");state.put("chat",chats.getJSONObject(chats.length()-1).getString("id"));}else state.put("chat",chatId);chat();save();}
 // Copy mutable JSON containers only. Encoding and parsing all prior messages for every
 // append also duplicates the large immutable attachment strings held by the live chat.
 private static Object snapshot(Object value) throws JSONException {
  if (value instanceof JSONArray rows) {
   JSONArray copy = new JSONArray();
   for (int i = 0; i < rows.length(); i++) copy.put(snapshot(rows.get(i)));
   return copy;
  }
  if (value instanceof JSONObject fields) {
   JSONObject copy = new JSONObject();
   for (java.util.Iterator<String> keys = fields.keys(); keys.hasNext();) {
    String key = keys.next();
    copy.put(key, snapshot(fields.get(key)));
   }
   return copy;
  }
  return value;
 }

 void messages(JSONArray messages) throws Exception {
  JSONObject current = chat();
  current.put("messages", snapshot(messages));
  if (current.getString("title").equals("新聊天")) {
   for (int i = 0; i < messages.length(); i++) {
    JSONObject message = messages.getJSONObject(i);
    if (!message.optString("role").equals("user")) continue;
    String text = message.optString("content");
    current.put("title", text.substring(0, Math.min(24, text.length())));
    break;
   }
  }
  save();
 }
 void strength(int value)throws Exception{if(value<0||value>3)throw new IllegalArgumentException();chat().put("strength",value);save();}
 void memory(String value)throws Exception{if(value.length()>8000)throw new IllegalArgumentException("项目记忆最多8000字");String before=state.toString();try{project().put("memory_previous",project().getString("memory")).put("memory",value);save();}catch(Exception e){state=new JSONObject(before);throw e;}}
 void organizeMemory(AiModulePlan.Memory change) throws Exception {
  if (!project().getString("id").equals(change.projectId())) throw new IllegalStateException("项目已变化");
  String previous = change.previous(), value = change.text();
  if (!change.replace()) {
   java.util.LinkedHashSet<String> lines = new java.util.LinkedHashSet<>(java.util.Arrays.asList((previous+"\n"+value).split("\n")));
   lines.remove("");
   value = String.join("\n", lines);
  }
  organizeMemory(previous, value);
 }

 void organizeMemory(String expected,String value)throws Exception{if(!project().getString("memory").equals(expected))throw new IllegalStateException("记忆已变化");memory(value);}
 void undoMemory()throws Exception{if(!project().has("memory_previous"))throw new IllegalStateException("没有可撤销的修改");String before=state.toString();try{project().put("memory",project().getString("memory_previous")).remove("memory_previous");save();}catch(Exception e){state=new JSONObject(before);throw e;}}
 private void save()throws Exception{if(temporary)return;String encoded=state.toString(),previous=prefs.getString("state",null);if(encoded.length()>4000000){if(previous!=null)state=new JSONObject(previous);throw new IllegalStateException("聊天记录较多，暂时无法保存更多内容");}if(!prefs.edit().putString("state",encoded).commit()){SharedPreferences.Editor rollback=prefs.edit();if(previous==null)rollback.remove("state");else rollback.putString("state",previous);rollback.commit();if(previous!=null)state=new JSONObject(previous);throw new java.io.IOException("聊天保存失败，请重试");}}
}
