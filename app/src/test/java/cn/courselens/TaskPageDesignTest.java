package cn.courselens;

import android.view.*;
import android.widget.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import java.util.concurrent.ExecutorService;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
public class TaskPageDesignTest {
 @Test public void categoryArrowKeepsSelectorOpenAndPreservesEditorDraft()throws Exception{
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();callInstanceMethod(activity,"prepareTasks");TaskPage page=getField(activity,"taskPage");ExecutorService worker=getField(page,"worker");worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idle();
   ChaoxingClient.Result data=new ChaoxingClient.Result();data.courses.add(new ChaoxingClient.Subject("程序设计","1","1",""));setField(page,"snapshot",data);
   callInstanceMethod(page,"editTask",ClassParameter.from(ChaoxingClient.Work.class,(ChaoxingClient.Work)null));MainActivity.NavigationOverlay editor=getField(activity,"navigationOverlay");EditText title=editor.body.findViewWithTag("task-editor-title"),category=editor.body.findViewWithTag("task-editor-course");title.setText("保留草稿");category.setText("自定义分类");category.requestFocus();
   for(int i=0;i<3;i++){
    editor.body.findViewWithTag("task-category-open").performClick();MainActivity.NavigationOverlay picker=getField(activity,"navigationOverlay");layout(activity.findViewById(android.R.id.content),activity);shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1));assertTrue(picker.open);assertTrue(picker.corner);assertSame(editor.body.findViewWithTag("task-category-open"),picker.anchor);assertEquals(1,picker.panel.getChildCount());assertSame(editor,picker.previous);assertNotNull(picker.body.findViewWithTag("task-category-selection"));
    if(i==0){snapshot(activity.findViewById(android.R.id.content),"task-category-picker");((TextView)picker.body.getChildAt(0)).performClick();assertEquals("程序设计",category.getText().toString());}else{picker.requestClose();assertEquals("程序设计",category.getText().toString());}
    shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600));assertSame(editor,getField(activity,"navigationOverlay"));assertEquals("保留草稿",title.getText().toString());
   }
   category.setText("仍可输入新分类");assertEquals("仍可输入新分类",category.getText().toString());editor.close(false);
  }
 }
 @Test @Config(shadows={CourseAccount.class,FailedLogin.class,DataManagementTest.AtomicRename.class}) public void courseLoadingSwitchesStayDraftUntilSaved()throws Exception{courseLoadingSwitches(false);}
 @Test @Config(shadows={CourseAccount.class,FailedLogin.class,DataManagementTest.AtomicRename.class}) public void courseLoadingSupportsNarrowScreenAndLargeFont()throws Exception{courseLoadingSwitches(true);}
 @org.robolectric.annotation.Implements(ChaoxingAccount.class)
 public static class CourseAccount {
  @org.robolectric.annotation.Implementation protected boolean configured(){return true;}
  @org.robolectric.annotation.Implementation protected ChaoxingAccount.Saved load(){return new ChaoxingAccount.Saved("qa-course-loading","synthetic-password");}
 }
 private void courseLoadingSwitches(boolean large)throws Exception{
  if(large){RuntimeEnvironment.setQualifiers("w320dp-h640dp");android.content.res.Configuration config=RuntimeEnvironment.getApplication().getResources().getConfiguration();config.fontScale=1.5f;RuntimeEnvironment.getApplication().getResources().updateConfiguration(config,null);}
  ChaoxingClient.Result fixture = new ChaoxingClient.Result();
  ChaoxingClient.Subject course = new ChaoxingClient.Subject("用于检查换行的较长课程名称：程序设计基础与计算思维实验","1","1","");
  fixture.courses.add(course);
  fixture.lastAttempt = System.currentTimeMillis();
  new ChaoxingCache(RuntimeEnvironment.getApplication(), "qa-course-loading").save(fixture);
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();
   callInstanceMethod(activity,"prepareTasks");
   TaskPage page=getField(activity,"taskPage");
   ExecutorService worker=getField(page,"worker");
   drainTaskJobs(page);
   ChaoxingClient.Result data=getField(page,"snapshot");
   assertEquals(1, data.courses.size());
   callInstanceMethod(page,"courses");MainActivity.NavigationOverlay sheet=getField(activity,"navigationOverlay");Switch toggle=sheet.body.findViewWithTag("task-course-"+course.key());toggle.performClick();assertTrue(data.disabledCourses.isEmpty());assertEquals("已开启 0 / 1 门课程",((TextView)sheet.body.findViewWithTag("task-courses-count")).getText().toString());assertNull(sheet.body.findViewWithTag("task-courses-save"));assertNotNull(sheet.panel.findViewWithTag("task-courses-save"));layout(activity.findViewById(android.R.id.content),activity);snapshot(activity.findViewById(android.R.id.content),"task-course-loading"+(large?"-large":""));assertTrue(toggle.getHeight()>=new SecondaryUi(activity).dp(56));sheet.close(false);
   callInstanceMethod(page,"courses");sheet=getField(activity,"navigationOverlay");toggle=sheet.body.findViewWithTag("task-course-"+course.key());assertTrue(toggle.isChecked());toggle.performClick();sheet.panel.findViewWithTag("task-courses-save").performClick();for(int i=0;i<3;i++){worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idle();}assertTrue(((ChaoxingClient.Result)getField(page,"snapshot")).disabledCourses.contains(course.key()));assertFalse(sheet.open);
  }
 }
 @Test public void emptyPageOffersLocalTaskAndNotesToggleResets()throws Exception{
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();activity.findViewById(android.R.id.content).findViewWithTag("nav-tasks").performClick();TaskPage page=activity.findViewById(android.R.id.content).findViewWithTag("tasks-page");
   try{
    ExecutorService worker=getField(page,"worker");worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idle();
    callInstanceMethod(page,"render");layout(activity.findViewById(android.R.id.content),activity);TextView action=page.findViewWithTag("task-empty-action");assertEquals("登录学习通",action.getText().toString());action.performClick();shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1));
    View content=activity.findViewById(android.R.id.content);assertNotNull(content.findViewWithTag("task-account-input"));assertNotNull(content.findViewWithTag("task-password-input"));assertTrue((activity.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
    content.findViewWithTag("task-account-cancel").performClick();shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1));assertSame(page,content.findViewWithTag("tasks-page"));assertNull(getField(page,"configuration"));assertEquals(0,activity.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE);layout(content,activity);snapshot(content,"task-empty");
    ChaoxingClient.Result result=new ChaoxingClient.Result();result.warnings.add("合成课程读取失败，原任务保留");setField(page,"snapshot",result);callInstanceMethod(page,"readingNotes");
    TextView expand=page.findViewWithTag("task-banner-expand");View details=page.findViewWithTag("task-read-notes");assertEquals(View.GONE,details.getVisibility());
    expand.performClick();assertEquals("收起",expand.getText().toString());assertEquals(View.VISIBLE,details.getVisibility());
    expand.performClick();assertEquals("展开",expand.getText().toString());assertEquals(View.GONE,details.getVisibility());
    expand.performClick();callInstanceMethod(page,"readingNotes");assertEquals("展开",expand.getText().toString());assertEquals(View.GONE,details.getVisibility());
    page.findViewWithTag("task-empty-add").performClick();assertNotNull(activity.findViewById(android.R.id.content).findViewWithTag("task-editor-title"));
   }finally{page.close();}
  }
 }
 @Test @Config(shadows=DataManagementTest.AtomicRename.class)
 public void failedManualTaskWriteRetriesTheSameLocalChangeWithoutAnAccount()throws Exception{
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();
   ChaoxingClient.Work task=new ChaoxingClient.Work("合成分类","合成待办","未完成","");
   task.courseKey="local";task.workKey="local:test";
   ChaoxingClient.Result data=new ChaoxingClient.Result();data.items.add(task);
   ChaoxingCache cache=new ChaoxingCache(activity,"");cache.save(data);
   TaskPage page=new TaskPage(activity,null);
   try{
    drainTaskJobs(page);
    android.util.AtomicFile atomic=getField(cache,"file");
    java.nio.file.Path blocked=java.nio.file.Path.of(atomic.getBaseFile().getPath()+".new");
    java.nio.file.Files.createDirectory(blocked);
    java.nio.file.Path marker=java.nio.file.Files.createFile(blocked.resolve("keep"));
    callInstanceMethod(page,"delete",ClassParameter.from(ChaoxingClient.Work.class,task));
    drainTaskJobs(page);
    View retry=page.findViewWithTag("task-banner-retry");
    assertEquals(View.VISIBLE,retry.getVisibility());
    assertEquals("学习通 · 未配置",((TextView)page.findViewWithTag("task-connected-platforms")).getText());
    assertEquals(1,cache.load().items.size());
    java.nio.file.Files.delete(marker);java.nio.file.Files.delete(blocked);
    assertTrue(retry.performClick());drainTaskJobs(page);
    assertEquals(View.GONE,retry.getVisibility());
    assertTrue(cache.load().items.isEmpty());assertEquals(task.workKey,cache.load().deleted.get(0).workKey);
    assertNull(getField(page,"configuration"));
   }finally{page.close();}
  }
 }
 @Test @Config(shadows=DataManagementTest.AtomicRename.class)
 public void unreadableLocalTasksCanBeReloadedWithoutAnAccount()throws Exception{
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();
   ChaoxingCache cache=new ChaoxingCache(activity,"");
   android.util.AtomicFile atomic=getField(cache,"file");
   java.nio.file.Files.write(atomic.getBaseFile().toPath(),"invalid json".getBytes(java.nio.charset.StandardCharsets.UTF_8));
   TaskPage page=new TaskPage(activity,null);
   try{
    drainTaskJobs(page);
    View retry=page.findViewWithTag("task-banner-retry");
    assertEquals(View.VISIBLE,retry.getVisibility());
    assertFalse((boolean)getField(page,"localReady"));
    cache.save(new ChaoxingClient.Result());
    assertTrue(retry.performClick());drainTaskJobs(page);
    assertTrue((boolean)getField(page,"localReady"));
    assertEquals(View.GONE,retry.getVisibility());
   }finally{page.close();}
  }
 }
 @Test @Config(shadows={SyncAccount.class,FailedLogin.class,DataManagementTest.AtomicRename.class})
 public void networkFailureRetriesThePlatformRequest()throws Exception{
  // Stop before onResume so the foreground timer cannot race the explicit refresh.
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create().start()){
   ChaoxingCache cache=new ChaoxingCache(controller.get(),"qa-task-retry");
   ChaoxingClient.Result offline=new ChaoxingClient.Result();
   offline.items.add(new ChaoxingClient.Work("合成课程","离线作业","未完成",""));
   cache.save(offline);
   TaskPage page=new TaskPage(controller.get(),null);
   try{
    drainTaskJobs(page);
    page.findViewWithTag("task-connected-platforms").performClick();drainTaskJobs(page);
    View retry=page.findViewWithTag("task-banner-retry");
    assertEquals(View.VISIBLE,retry.getVisibility());
    assertEquals("学习通 · 同步失败",((TextView)page.findViewWithTag("task-connected-platforms")).getText());
    ChaoxingClient first=getField(page,"client");
    FailedLogin firstLogin=org.robolectric.shadow.api.Shadow.extract(first);
    assertEquals(1,firstLogin.attempts);
    assertTrue(retry.performClick());drainTaskJobs(page);
    ChaoxingClient second=getField(page,"client");
    assertNotSame(first,second);
    FailedLogin secondLogin=org.robolectric.shadow.api.Shadow.extract(second);
    assertEquals(1,secondLogin.attempts);
    assertEquals("离线作业",cache.load().items.get(0).title);
    ChaoxingClient.Result displayed=getField(page,"snapshot");
    assertEquals("离线作业",displayed.items.get(0).title);
    assertEquals(View.VISIBLE,retry.getVisibility());
   }finally{page.close();}
  }
 }
 @Test @Config(shadows={SyncAccount.class,OutOfOrderSync.class,DataManagementTest.AtomicRename.class})
 public void lateNetworkResponseReloadsLatestTasksWithoutOfferingOldResult()throws Exception{
  // Only the explicit refresh and the simulated newer request should write this account.
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).create().start()){
   TaskPage page=new TaskPage(controller.get(),null);
   try{
    drainTaskJobs(page);
    assertFalse((boolean)getField(page,"refreshing"));
    assertTrue(page.findViewWithTag("task-connected-platforms").performClick());
    assertTrue((boolean)getField(page,"refreshing"));
    drainTaskJobs(page);
    ChaoxingClient.Result shown=getField(page,"snapshot");
    assertEquals(1,shown.items.size());
    assertEquals("较新作业",shown.items.get(0).title);
    assertNotEquals(View.VISIBLE,page.findViewWithTag("task-banner-retry").getVisibility());
    assertFalse((boolean)getField(page,"refreshing"));
    ChaoxingClient.Result stored=new ChaoxingCache(controller.get(),"qa-task-retry").load();
    assertEquals(1,stored.items.size());
    assertEquals("较新作业",stored.items.get(0).title);
   }finally{page.close();}
  }
 }
 @org.robolectric.annotation.Implements(ChaoxingClient.class)
 public static class OutOfOrderSync{
  @org.robolectric.annotation.Implementation protected void login(String account,String password){}
  @org.robolectric.annotation.Implementation protected ChaoxingClient.Result sync(
    java.util.function.Consumer<String> progress,java.util.Set<String> disabled,java.util.Set<String> details)throws Exception{
   ChaoxingCache otherPage=new ChaoxingCache(RuntimeEnvironment.getApplication(),"qa-task-retry");
   ChaoxingClient.Result latest=new ChaoxingClient.Result();
   latest.items.add(new ChaoxingClient.Work("合成课程","较新作业","未完成",""));
   otherPage.beginRefresh().commit(latest);
   ChaoxingClient.Result late=new ChaoxingClient.Result();
   late.items.add(new ChaoxingClient.Work("合成课程","过期作业","未完成",""));
   return late;
  }
 }
 @org.robolectric.annotation.Implements(ChaoxingAccount.class)
 public static class SyncAccount{
  @org.robolectric.annotation.Implementation protected boolean configured(){return true;}
  @org.robolectric.annotation.Implementation protected ChaoxingAccount.Saved load(){return new ChaoxingAccount.Saved("qa-task-retry","synthetic-password");}
 }
 @org.robolectric.annotation.Implements(ChaoxingClient.class)
 public static class FailedLogin{
  int attempts;
  @org.robolectric.annotation.Implementation protected void login(String account,String password)throws java.io.IOException{
   attempts++;throw new java.io.IOException("Synthetic network failure");
  }
 }
 private void drainTaskJobs(TaskPage page)throws Exception{
  ExecutorService worker=getField(page,"worker"),network=getField(page,"network");
  for(int i=0;i<3;i++){
   worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idle();
   network.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idle();
  }
 }

 private void addRow(TaskPage page, LinearLayout card, ChaoxingClient.Work work) {
  var timing = TaskDeadline.resolve(work.deadline, java.time.LocalDateTime.now());
  callInstanceMethod(page, "addWork", ClassParameter.from(LinearLayout.class, card),
    ClassParameter.from(TaskDeadline.Entry.class, new TaskDeadline.Entry(work, timing)));
 }

 private void addHero(TaskPage page, LinearLayout list, ChaoxingClient.Result data) {
  var tasks = TaskList.prepare(new ChaoxingClient.Result(), data, java.time.LocalDateTime.now());
  if (tasks.nearest() != null) callInstanceMethod(page, "addDeadlineHero", ClassParameter.from(LinearLayout.class, list),
    ClassParameter.from(TaskDeadline.Entry.class, tasks.nearest()));
 }

 @Test public void taskRowAnnouncesExpandedActions(){
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   TaskPage page=new TaskPage(controller.get(),null);
   try{
    LinearLayout card=new LinearLayout(controller.get());card.setOrientation(LinearLayout.VERTICAL);ChaoxingClient.Work work=new ChaoxingClient.Work("合成课程","合成任务","未完成","");
    addRow(page,card,work);
    TextView deadline=card.findViewWithTag("task-work-deadline");assertEquals("截止时间未知，可补录",deadline.getContentDescription());assertEquals(View.GONE,((View)deadline.getParent()).getVisibility());
    work.deadline="10-29 10:26";LinearLayout partial=new LinearLayout(controller.get());addRow(page,partial,work);assertTrue(((TextView)partial.findViewWithTag("task-work-deadline")).getText().toString().contains("10-29 10:26"));assertEquals(View.VISIBLE,((View)partial.findViewWithTag("task-work-deadline").getParent()).getVisibility());
    View content=(View)card.findViewWithTag("task-work-title").getParent();content.performClick();assertTrue(content.getContentDescription().toString().contains("收起"));content.performClick();assertTrue(content.getContentDescription().toString().contains("展开"));
   }finally{page.close();}
  }
 }

 @Test public void detachedRefreshReplacesAndReleasesPendingLayoutCallbacks() throws Exception {
  try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
   var page = new TaskPage(controller.get(), null);
   try {
    ExecutorService worker = getField(page, "worker");
    worker.submit(() -> {}).get();
    shadowOf(android.os.Looper.getMainLooper()).idle();
    ScrollView scroll = getField(page, "pager");
    View.OnLayoutChangeListener previous = getField(page, "pendingScroll");
    assertNotNull(previous);
    callInstanceMethod(page, "render");
    View.OnLayoutChangeListener current = getField(page, "pendingScroll");
    assertNotSame(previous, current);
    previous.onLayoutChange(scroll, 0, 0, 10, 10, 0, 0, 0, 0);
    assertSame(current, getField(page, "pendingScroll"));
    page.close();
    assertNull(getField(page, "pendingScroll"));
   } finally { page.close(); }
  }
 }

 @Test public void taskPageRestoresPageNumberAndClampsAfterDeletion() throws Exception {
  try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
   MainActivity activity = controller.get();
   callInstanceMethod(activity, "tasks");
   TaskPage page = getField(activity, "taskPage");
   ExecutorService worker = getField(page, "worker");
   worker.submit(() -> {}).get();
   var ui = shadowOf(android.os.Looper.getMainLooper());
   ui.idle();
   var data = new ChaoxingClient.Result();
   for (int i = 0; i < 49; i++) data.items.add(new ChaoxingClient.Work("数学", "题目" + i, "未交", ""));
   setField(page, "localTasks", data);
   callInstanceMethod(page, "render");
   worker.submit(() -> {}).get();
   ui.idleFor(java.time.Duration.ofSeconds(6));
   View next = page.findViewWithTag("task-next");
   next.performClick();
   worker.submit(() -> {}).get();
   ui.idleFor(java.time.Duration.ofSeconds(2));
   assertEquals("题目48", ((TextView) page.findViewWithTag("task-work-title")).getText().toString());
   assertFalse(page.findViewWithTag("task-next").isEnabled());
   android.os.Bundle state = new android.os.Bundle();
   page.saveState(state);
   assertEquals(1, state.getInt("taskPageIndex"));
   assertEquals(0, state.getIntArray("filterScrollY")[0]);
   next.performClick();
   assertNull(getField(page, "renderNext"));
   new ChaoxingCache(activity, "").save(data);
   TaskPage restored = new TaskPage(activity, state);
   try {
    ExecutorService restoredWorker = getField(restored, "worker");
    restoredWorker.submit(() -> {}).get();
    ui.idle();
    restoredWorker.submit(() -> {}).get();
    ui.idleFor(java.time.Duration.ofSeconds(2));
    assertEquals("题目48", ((TextView) restored.findViewWithTag("task-work-title")).getText().toString());
   } finally { restored.close(); }
   var shortened = new ChaoxingClient.Result();
   shortened.items.add(data.items.get(0));
   setField(page, "localTasks", shortened);
   callInstanceMethod(page, "render");
   worker.submit(() -> {}).get();
   ui.idleFor(java.time.Duration.ofSeconds(2));
   assertNull(page.findViewWithTag("task-next"));
   assertEquals("题目0", ((TextView) page.findViewWithTag("task-work-title")).getText().toString());
   page.saveState(state);
   assertEquals(0, state.getInt("taskPageIndex"));
  }
 }

 @Test public void pendingRenderCannotReplaceANewerListOrReattachAfterClose() throws Exception {
  try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
   MainActivity activity = controller.get();
   callInstanceMethod(activity, "tasks");
   TaskPage page = getField(activity, "taskPage");
   ExecutorService worker = getField(page, "worker");
   worker.submit(() -> {}).get();
   var ui = shadowOf(android.os.Looper.getMainLooper());
   ui.idle();
   var old = new ChaoxingClient.Result();
   old.items.add(new ChaoxingClient.Work("合成课程", "旧任务", "未交", ""));
   var latest = new ChaoxingClient.Result();
   latest.items.add(new ChaoxingClient.Work("合成课程", "新任务", "未交", ""));
   setField(page, "snapshot", old);
   callInstanceMethod(page, "render");
   worker.submit(() -> {}).get();
   setField(page, "snapshot", latest);
   callInstanceMethod(page, "render");
   worker.submit(() -> {}).get();
   ui.idleFor(java.time.Duration.ofSeconds(1));
   TextView title = page.findViewWithTag("task-work-title");
   assertEquals("新任务", title.getText().toString());
   assertNull(getField(page, "renderNext"));
   setField(page, "snapshot", old);
   callInstanceMethod(page, "render");
   worker.submit(() -> {}).get();
   page.close();
   ui.idleFor(java.time.Duration.ofSeconds(1));
   assertSame(title, page.findViewWithTag("task-work-title"));
   assertNull(getField(page, "renderNext"));
  }
 }

 @Test public void taskCardsRenderAtNormalAndLargeFont()throws Exception{
  for(float font:new float[]{1f,2f}){
   RuntimeEnvironment.setQualifiers(font==1f?"w380dp-h800dp-notnight":"w320dp-h640dp-night");RuntimeEnvironment.setFontScale(font);
   try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
    MainActivity activity=controller.get();View root=activity.findViewById(android.R.id.content);root.findViewWithTag("nav-tasks").performClick();TaskPage page=root.findViewWithTag("tasks-page");
    ExecutorService worker=getField(page,"worker");worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idle();
    ChaoxingClient.Result data=new ChaoxingClient.Result();ChaoxingClient.Work work=new ChaoxingClient.Work("合成课程","第五章课后练习与实验报告","未完成","");work.deadline=java.time.LocalDateTime.now().plusDays(2).withSecond(0).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));data.items.add(work);data.items.add(new ChaoxingClient.Work("合成课程","待补录截止时间的任务","未完成",""));data.items.add(new ChaoxingClient.Work("合成课程","已经完成的任务","已完成",""));setField(page,"snapshot",data);
    layout(root,activity);callInstanceMethod(page,"render");worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1));layout(root,activity);
    assertNull(root.findViewWithTag("task-complete-toggle"));assertNull(root.findViewWithTag("task-filter-0"));assertNull(root.findViewWithTag("task-filter-pager"));LinearLayout[] lists=getField(page,"lists");assertEquals(1,lists.length);assertEquals(2,countRows(lists[0]));assertEquals(3,data.items.size());assertNotNull(root.findViewWithTag("task-deadline-hero"));assertNotNull(root.findViewWithTag("task-work-title"));snapshot(root,font==1f?"task-cards":"task-dark-large");
    LinearLayout group=root.findViewWithTag("task-course-group");assertNotNull(group.getBackground());assertTrue(group.getClipToOutline());assertEquals(2,group.getChildCount());View first=group.getChildAt(0),second=group.getChildAt(1);assertNull(first.getBackground());assertEquals(View.GONE,first.findViewWithTag("task-divider").getVisibility());assertEquals(View.VISIBLE,second.findViewWithTag("task-divider").getVisibility());
    View firstContent=(View)first.findViewWithTag("task-work-title").getParent(),secondContent=(View)second.findViewWithTag("task-work-title").getParent();View firstActions=first.findViewWithTag("task-inline-actions"),secondActions=second.findViewWithTag("task-inline-actions");assertEquals(View.GONE,firstActions.getVisibility());assertEquals(0,((ViewGroup)firstActions).getChildCount());int collapsed=group.getHeight();if(font>1f){ScrollView[] scrolls=getField(page,"scrolls");scrolls[0].scrollTo(0,group.getTop()-(int)(36*activity.getResources().getDisplayMetrics().density));layout(root,activity);snapshot(root,"task-dark-large");}
    firstContent.performClick();settleActions(first);layout(root,activity);assertEquals(View.VISIBLE,firstActions.getVisibility());assertTrue(group.getHeight()>collapsed);assertTrue(firstActions.getBottom()<=first.getHeight());assertSame(lists[0],group.getParent());assertNull(first.findViewWithTag("task-work-status"));snapshot(root,font==1f?"task-cards-expanded":"task-dark-large-expanded");
    secondContent.performClick();settleActions(first);settleActions(second);assertEquals(View.GONE,firstActions.getVisibility());assertEquals(View.VISIBLE,secondActions.getVisibility());secondContent.performClick();settleActions(first);settleActions(second);assertEquals(View.GONE,secondActions.getVisibility());
    firstContent.performClick();callInstanceMethod(page,"render");worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1));layout(root,activity);assertEquals(View.VISIBLE,root.findViewWithTag("task-inline-actions").getVisibility());
   }
  }
 }
 @Test public void deadlineHeroAcceptsMonthDayWithoutInventingCountdown()throws Exception{
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   TaskPage page=new TaskPage(controller.get(),null);
   try{
    ExecutorService worker=getField(page,"worker");worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idle();
    ChaoxingClient.Result data=new ChaoxingClient.Result();ChaoxingClient.Work later=new ChaoxingClient.Work("合成课程","较晚的月日任务","未完成","");later.deadline="11-02 12:00";ChaoxingClient.Work earlier=new ChaoxingClient.Work("合成课程","较早的月日任务","未完成","");earlier.deadline="10-29 10:25";data.items.add(later);data.items.add(earlier);setField(page,"snapshot",data);
    LinearLayout list=new LinearLayout(controller.get());addHero(page,list,data);LinearLayout hero=list.findViewWithTag("task-deadline-hero");assertNotNull(hero);assertEquals(earlier.title,((TextView)hero.getChildAt(1)).getText().toString());assertEquals("10-29 10:25 截止",((TextView)hero.getChildAt(2)).getText().toString());assertTrue(hero.getChildAt(4) instanceof ProgressBar);
    ChaoxingClient.Work full=new ChaoxingClient.Work("合成课程","完整日期任务","未完成","");full.deadline=java.time.LocalDateTime.now().getYear()+"-12-01 12:00";data.items.add(full);list.removeAllViews();addHero(page,list,data);hero=list.findViewWithTag("task-deadline-hero");assertEquals(earlier.title,((TextView)hero.getChildAt(1)).getText().toString());data.items.clear();data.items.add(full);list.removeAllViews();addHero(page,list,data);hero=list.findViewWithTag("task-deadline-hero");assertEquals("12-01 12:00 截止",((TextView)hero.getChildAt(2)).getText().toString());assertTrue(hero.getChildAt(4) instanceof ProgressBar);
    data.items.clear();ChaoxingClient.Work invalid=new ChaoxingClient.Work("合成课程","无有效时间","未完成","");invalid.deadline="02-30 12:00";data.items.add(invalid);list.removeAllViews();addHero(page,list,data);assertNull(list.findViewWithTag("task-deadline-hero"));
   }finally{page.close();}
  }
 }
 @Test public void expansionIsExclusiveAcrossCoursesAndDeleteCanBeCancelled()throws Exception{
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   TaskPage page=new TaskPage(controller.get(),null);
   try{
    ExecutorService worker=getField(page,"worker");worker.submit(()->{}).get();shadowOf(android.os.Looper.getMainLooper()).idle();
    LinearLayout first=new LinearLayout(controller.get()),second=new LinearLayout(controller.get());ChaoxingClient.Work a=new ChaoxingClient.Work("课程甲","任务甲","未完成",""),b=new ChaoxingClient.Work("课程乙","任务乙","未完成","");
    addRow(page,first,a);addRow(page,second,b);
    View ac=(View)first.findViewWithTag("task-work-title").getParent(),bc=(View)second.findViewWithTag("task-work-title").getParent();for(int i=0;i<5;i++){ac.performClick();bc.performClick();settleActions(first.getChildAt(0));settleActions(second.getChildAt(0));assertEquals(View.GONE,first.findViewWithTag("task-inline-actions").getVisibility());assertEquals(View.VISIBLE,second.findViewWithTag("task-inline-actions").getVisibility());}
    ViewGroup actions=second.findViewWithTag("task-inline-actions");assertEquals(2,actions.getChildCount());actions.getChildAt(1).performClick();android.app.AlertDialog dialog=getField(page,"deleteDialog");assertTrue(dialog.isShowing());dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();shadowOf(android.os.Looper.getMainLooper()).idle();assertNull(getField(page,"deleteDialog"));assertEquals(View.VISIBLE,actions.getVisibility());assertSame(b,getField(page,"expandedTask"));assertFalse((boolean)getField(page,"busy"));
   }finally{page.close();}
  }
 }
 // Layout assertions describe settled states; the device suite samples the intervening heights.
 private void settleActions(View row){Motion.Progress expansion=getField(row,"expansion");android.animation.ValueAnimator animator=getField(expansion,"animator");if(animator!=null)animator.end();shadowOf(android.os.Looper.getMainLooper()).idle();}
 private int countRows(View view){int count="task-work".equals(view.getTag())?1:0;if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)count+=countRows(((ViewGroup)view).getChildAt(i));return count;}
 private void layout(View root,android.app.Activity activity){android.util.DisplayMetrics dm=activity.getResources().getDisplayMetrics();root.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(dm.heightPixels,View.MeasureSpec.EXACTLY));root.layout(0,0,dm.widthPixels,dm.heightPixels);}
 private void snapshot(View root,String name)throws Exception{String directory=System.getProperty("courselens.parcelPreviewDir");if(directory==null)return;java.io.File folder=new java.io.File(directory);folder.mkdirs();android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(root.getWidth(),root.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);root.draw(new android.graphics.Canvas(bitmap));try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(folder,name+".png"))){bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}bitmap.recycle();}
}
