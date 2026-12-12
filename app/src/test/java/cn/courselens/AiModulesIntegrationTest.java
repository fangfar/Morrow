package cn.courselens;

import android.os.Looper;
import android.widget.TextView;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;

import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, shadows = DataManagementTest.AtomicRename.class)
public class AiModulesIntegrationTest {
 private void drain(TaskPage page) throws Exception {
  ExecutorService worker = getField(page, "worker");
  worker.submit(() -> {}).get(10, TimeUnit.SECONDS);
  Shadows.shadowOf(Looper.getMainLooper()).idle();
 }

 @After public void closeDatabase() throws Exception {
  // A widget update can be queued by the parcel writer. Drain both before releasing Room.
  for (int i = 0; i < 2; i++) {
   ParcelRepository.IO.submit(() -> {}).get(10, TimeUnit.SECONDS);
   Shadows.shadowOf(Looper.getMainLooper()).idle();
  }
  ParcelDatabase db = getStaticField(ParcelDatabase.class, "instance");
  if (db != null) db.close();
  setStaticField(ParcelDatabase.class, "instance", null);
 }

 @Test public void cacheRoundtripAcrossUpdates() throws Exception {
  ChaoxingCache cache = new ChaoxingCache(RuntimeEnvironment.getApplication(), "synthetic");
  ChaoxingClient.Result data = new ChaoxingClient.Result();
  data.items.add(new ChaoxingClient.Work("测试", "测试", "未完成", ""));
  cache.save(data);
  data.items.clear();
  data.items.add(new ChaoxingClient.Work("测试", "测试", "已完成", ""));
  cache.save(data);
  assertEquals("已完成", cache.load().items.get(0).status);
 }

 @Test public void tasksUseExistingSaveAndRecovery()throws Exception{
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity a=c.get();
   callInstanceMethod(a,"prepareTasks");
   TaskPage page=getField(a,"taskPage");
   drain(page);
   execute(a,AiModulePlan.build(new JSONObject("{type:add_task,value:{title:'合成复习任务'}}"),new JSONObject()));
   drain(page);
   assertEquals("合成复习任务",page.aiContext().getJSONObject(0).getString("title"));
   execute(a,AiModulePlan.build(new JSONObject("{type:complete_task,index:1}"),new JSONObject().put("tasks",page.aiContext())));
   drain(page);
   assertEquals("已完成",page.aiContext().getJSONObject(0).getString("status"));
   assertEquals("disk completed", "已完成",new ChaoxingCache(a,"").load().items.get(0).status);
   execute(a,AiModulePlan.build(new JSONObject("{type:delete_task,index:1}"),new JSONObject().put("tasks",page.aiContext())));
   drain(page);
   ChaoxingClient.Result saved=new ChaoxingCache(a,"").load();
   assertEquals(0,saved.items.size());
   assertEquals(1,saved.deleted.size());
   JSONArray chat=getField(a,"aiChat");
   assertTrue(chat.getJSONObject(chat.length()-1).getString("content").contains("成功保存"));
  }
 }
 @Test public void parcelsUseRepositoryAndDeletionHistory()throws Exception{
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity = c.get();
   JSONObject context = new JSONObject().put("parcels", new JSONArray());
   AiModulePlan add = AiModulePlan.build(new JSONObject("{type:add_parcel,value:{code:'1-23',station:'合成驿站'}}"), context);
   execute(activity, add);
   List<ParcelRecord> records = ParcelRepository.IO.submit(() ->
     ParcelDatabase.get(activity).parcels().all()).get(10, TimeUnit.SECONDS);
   assertEquals(1, records.size());
   context.put("parcels", new JSONArray().put(AiParcelPlan.item(records.get(0))));
   execute(activity, AiModulePlan.build(new JSONObject("{type:delete_parcel,index:1}"), context));
   List<ParcelRecord> deleted = ParcelRepository.IO.submit(() ->
     ParcelDatabase.get(activity).parcels().deleted()).get(10, TimeUnit.SECONDS);
   assertEquals(1, deleted.size());
   assertEquals(records.get(0).id, deleted.get(0).id);
  }
 }
 @Test public void parcelConfirmationCannotDeleteAnUpdatedRecord() throws Exception {
  try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
   MainActivity activity = controller.get();
   AiParcelPlan removal = ParcelRepository.IO.submit(() -> {
    ParcelRepository repository = new ParcelRepository(activity);
    ParcelRecord row = new ParcelRecord();
    row.station = "合成驿站";
    row.code = "2-31";
    repository.save(row);
    JSONObject context = new JSONObject().put("parcels", new JSONArray().put(AiParcelPlan.item(row)));
    AiParcelPlan plan = (AiParcelPlan) AiModulePlan.build(new JSONObject("{type:delete_parcel,index:1}"), context);
    row.code = "2-32";
    repository.save(row);
    return plan;
   }).get();
   execute(activity, removal);
   ParcelRecord saved = ParcelRepository.IO.submit(() ->
     ParcelDatabase.get(activity).parcels().get(removal.expected().id())).get();
   assertNotNull(saved);
   assertEquals("2-32", saved.code);
   assertTrue(((JSONArray) getField(activity, "aiChat")).toString().contains("快递操作未保存"));
  }
 }

 @Test public void temporaryParcelResultNeverEntersSavedChat() throws Exception {
  try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
   MainActivity activity = controller.get();
   AiChats saved = callInstanceMethod(activity, "aiStore");
   AiChats temporary = new AiChats(activity, true);
   setField(activity, "aiTemporaryStore", temporary);
   AiModulePlan add = AiModulePlan.build(new JSONObject("{type:add_parcel,value:{code:'3-48'}}"), new JSONObject());
   callInstanceMethod(activity, "executeAiModule", ClassParameter.from(AiModulePlan.class, add),
     ClassParameter.from(TextView.class, new TextView(activity)));
   setField(activity, "aiTemporaryStore", null);
   callInstanceMethod(activity, "loadAiChat");
   ParcelRepository.IO.submit(() -> {}).get();
   Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   assertEquals(0, saved.chat().getJSONArray("messages").length());
   assertEquals(0, new AiChats(activity).chat().getJSONArray("messages").length());
   assertEquals(0, ((JSONArray) getField(activity, "aiChat")).length());
  }
 }

 private void execute(MainActivity activity, AiModulePlan plan) throws Exception {
  callInstanceMethod(activity, "executeAiModule", ClassParameter.from(AiModulePlan.class, plan),
    ClassParameter.from(TextView.class, new TextView(activity)));
  if (plan instanceof AiParcelPlan) ParcelRepository.IO.submit(() -> {}).get(10, TimeUnit.SECONDS);
  Shadows.shadowOf(Looper.getMainLooper()).idle();
 }
}
