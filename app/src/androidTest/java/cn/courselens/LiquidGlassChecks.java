package cn.courselens;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;

/** Device rendering and selector check. Run against a fresh, dedicated QA emulator. */
final class LiquidGlassChecks {
 private interface Work {void run()throws Exception;}
 private static void check(boolean passed,String message){if(!passed)throw new AssertionError(message);}
 private static void main(Instrumentation runner,Work work){
  AtomicReference<Throwable> failure=new AtomicReference<>();
  runner.runOnMainSync(()->{try{work.run();}catch(Throwable problem){failure.set(problem);}});
  if(failure.get()!=null)throw new AssertionError(failure.get());
 }
 private static void settled(Instrumentation runner){
  runner.waitForIdleSync();
  SystemClock.sleep(420);
  runner.waitForIdleSync();
 }
 private static Object get(Object object,String name)throws Exception{
  Field field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(object);
 }
 private static void set(Object object,String name,Object value)throws Exception{
  Field field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);
 }
 private static void call(Object object,String name)throws Exception{
  Method method=object.getClass().getDeclaredMethod(name);method.setAccessible(true);method.invoke(object);
 }
 private static View find(MainActivity activity,String tag){
  View view=activity.findViewById(android.R.id.content).findViewWithTag(tag);
  check(view!=null,"Missing view: "+tag);
  return view;
 }
 private static void tap(MainActivity activity,String tag){check(find(activity,tag).performClick(),"Cannot click: "+tag);}
 private static void capture(Instrumentation runner,MainActivity activity,String name)throws Exception{
  Bitmap bitmap=runner.getUiAutomation().takeScreenshot();
  check(bitmap!=null,"Screenshot unavailable");
  try(FileOutputStream out=activity.openFileOutput("qa-apple-"+name+".png",0)){
   check(bitmap.compress(Bitmap.CompressFormat.PNG,100,out),"Screenshot encoding failed");
   if(!name.equals("dock-refraction"))main(runner,()->checkStatusEdge(activity,bitmap,name));
  }finally{bitmap.recycle();}
 }
 // Compare pixels on the two sides of the actual system inset, away from icons and the camera.
 private static void checkStatusEdge(MainActivity activity,Bitmap frame,String name)throws Exception{
  View stage=(View)get(activity,"stage");
  int y=stage.getPaddingTop();
  androidx.core.view.WindowInsetsCompat insets=androidx.core.view.ViewCompat.getRootWindowInsets(stage);
  check(insets!=null&&Appearance.safeBars(insets).top==y,name+" has incorrect top inset");
  if(y==0)return;
  check(y>=6&&y+5<frame.getHeight(),name+" has invalid status bar height");
  View title=stage.findViewWithTag("primary-page-title");
  if(title!=null&&title.isShown()){
   int[] at=new int[2];title.getLocationOnScreen(at);
   check(at[1]>=y,name+" title overlaps status icons");
  }
  for(int percent:new int[]{28,72}){
   int x=frame.getWidth()*percent/100;
   int above=frame.getPixel(x,y-4),below=frame.getPixel(x,y+4);
   int delta=Math.max(Math.abs(Color.red(above)-Color.red(below)),
     Math.max(Math.abs(Color.green(above)-Color.green(below)),Math.abs(Color.blue(above)-Color.blue(below))));
   check(delta<=5,name+" has a status bar seam at "+x+","+y+" (channel delta "+delta+")");
  }
  if(Build.VERSION.SDK_INT>=30){
   android.view.Window active=activity.getWindow();
   if(name.contains("-strength-"))active=((android.app.Dialog)get(activity,"aiStrengthDialog")).getWindow();
   int appearance=active.getInsetsController().getSystemBarsAppearance();
   boolean darkIcons=(appearance&android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)!=0;
   check(darkIcons!=Appearance.dark(activity),name+" status icon contrast is reversed");
  }
 }
 private static MainActivity change(Instrumentation runner,MainActivity current,String tag)throws Exception{
  Instrumentation.ActivityMonitor monitor=runner.addMonitor(MainActivity.class.getName(),null,false);
  try{
   main(runner,()->tap(current,tag));
   MainActivity next=(MainActivity)runner.waitForMonitorWithTimeout(monitor,8000);
   check(next!=null&&next!=current,"Appearance change did not recreate the page");
   settled(runner);
   return next;
  }finally{runner.removeMonitor(monitor);}
 }

 static void run(NativeChecks runner){
  Bundle result=new Bundle();
  int status=Activity.RESULT_CANCELED;
  Field remote=null;Object previousClient=null;
  try{
   Context context=runner.getTargetContext();
   check(context.getPackageName().equals("cn.courselens.qa"),"Run against the QA package");
   check(context.getSharedPreferences("deepseek_key",0).getAll().isEmpty()
    &&context.getSharedPreferences("ai_chats",0).getAll().isEmpty()
    &&ParcelDatabase.get(context).parcels().all().isEmpty(),"Use a fresh QA installation with synthetic data");
   Appearance.pageStyle(context,Appearance.PageStyle.CLASSIC);
   Appearance.mode(context,Appearance.LIGHT);
   seed(context);
   // Keep live announcements out of synthetic screenshots and interaction checks.
   remote=RemoteConfigClient.class.getDeclaredField("instance");remote.setAccessible(true);previousClient=remote.get(null);
   remote.set(null,new RemoteConfigClient(context,"qa-style-checks",()->{throw new java.io.IOException("offline fixture");}));
   MainActivity classic=NativeChecks.startQaActivity(runner);
   settled(runner);
   main(runner,()->{call(classic,"menu");tap(classic,"dark-mode-setting");});
   settled(runner);
   capture(runner,classic,"classic-light");
   MainActivity quiet=change(runner,classic,"reduce-motion-row");
   main(runner,()->check(Appearance.reduced(quiet)&&!Motion.of(quiet).enabled(),"Reduce motion ignored"));
   capture(runner,quiet,"classic-toggle-on");
   MainActivity enabled=change(runner,quiet,"reduce-motion-row");
   main(runner,()->check(!Appearance.reduced(enabled),"Motion setting stuck"));
   MainActivity glass=change(runner,enabled,"page-style-liquid-glass");
   main(runner,()->{
    check(Appearance.glass(glass)&&find(glass,"page-style-liquid-glass").isSelected(),"Style selection did not persist");
    check(find(glass,"appearance-1").isSelected(),"Style switch changed display mode");
   });
   capture(runner,glass,"appearance");
   main(runner,glass::onBackPressed);
   settled(runner);
   main(runner,glass::onBackPressed);
   settled(runner);
   String[] pages={"timetable","tasks","parcels","ai"};
   String[] tags={"week-days-viewport","chaoxing-results","parcel-center","ai-composer"};
   for(int i=0;i<pages.length;i++){
    String page=pages[i],tab="nav-"+page,tag=tags[i];
    main(runner,()->tap(glass,tab));
    settled(runner);
    main(runner,()->{
     check(find(glass,tab).isSelected()&&find(glass,tag).isShown(),"Glass tab did not open: "+page);
     if(page.equals("timetable"))check(hasFixtureCourse(find(glass,"week-grid-1")),"Current synthetic timetable course missing");
     if(page.equals("tasks")){
      TaskPage tasks=(TaskPage)get(glass,"taskPage");
      ChaoxingClient.Result fixture=new ChaoxingClient.Result();
      fixture.items.add(new ChaoxingClient.Work("数字信号处理","合成任务 · 完成采样定理习题","未交",""));
      fixture.items.add(new ChaoxingClient.Work("模拟电子技术","合成任务 · 整理放大电路笔记","未交",""));
      set(tasks,"snapshot",fixture);
      call(tasks,"render");
     }
    });
    settled(runner);
    capture(runner,glass,page);
    if(page.equals("ai"))verifyStrength(runner,glass,"glass");
    if(page.equals("tasks")||page.equals("parcels")){
     verifyDatedPicker(runner,glass,page);verifyEditor(runner,glass,page,"glass");
    }
   }
   main(runner,()->tap(glass,"nav-timetable"));
   settled(runner);
   String optical=verifyRefraction(runner,glass);
   main(runner,()->{call(glass,"menu");tap(glass,"dark-mode-setting");});
   settled(runner);
   MainActivity dark=change(runner,glass,"appearance-2");
   main(runner,()->check(Appearance.dark(dark)&&Appearance.glass(dark),"Dark mode reset page style"));
   capture(runner,dark,"dark-appearance");
   MainActivity restored=change(runner,dark,"page-style-classic");
   main(runner,()->check(!Appearance.glass(restored)&&find(restored,"page-style-classic").isSelected(),"Classic style did not restore"));
   capture(runner,restored,"classic-dark");
   MainActivity paper=change(runner,restored,"page-style-paper");
   main(runner,()->check(Appearance.dark(paper)&&find(paper,"page-style-paper").isSelected(),"Paper did not preserve dark mode"));
   capture(runner,paper,"paper-dark");
   main(runner,paper::onBackPressed);
   settled(runner);
   main(runner,()->tap(paper,"settings-times"));
   settled(runner);
   capture(runner,paper,"paper-dark-times");
   main(runner,()->tap(paper,"class-time-1-start"));
   settled(runner);
   capture(runner,paper,"paper-dark-picker");
   main(runner,()->{
    android.app.TimePickerDialog picker=(android.app.TimePickerDialog)get(paper,"classPicker");
    picker.getWindow().getDecorView().findViewWithTag("minute-step-15").performClick();
    picker.getButton(-2).performClick();
    check(((TextView)find(paper,"class-time-1-start")).getText().toString().equals("08:00"),"Cancel changed the draft");
    paper.onBackPressed();
   });
   settled(runner);main(runner,()->tap(paper,"dark-mode-setting"));settled(runner);
   MainActivity lightPaper=change(runner,paper,"appearance-1");
   main(runner,()->check(Appearance.pageStyle(lightPaper)==Appearance.PageStyle.PAPER,"Display mode reset Paper"));
   capture(runner,lightPaper,"paper-appearance");
   main(runner,lightPaper::onBackPressed);
   settled(runner);
   main(runner,lightPaper::onBackPressed);
   settled(runner);
   for(int i=0;i<pages.length;i++){
    String page=pages[i],tag=tags[i];
    main(runner,()->tap(lightPaper,"nav-"+page));
    settled(runner);
    main(runner,()->{
     check(find(lightPaper,tag).isShown(),"Paper tab did not open: "+page);
     TextView title=(TextView)find(lightPaper,"primary-page-title");
     android.graphics.Typeface headingFont = lightPaper.getResources().getFont(R.font.paper_titles);
     check(headingFont.equals(title.getTypeface()) == !page.equals("timetable"),
       "Unexpected Paper typeface on " + page);
     if(page.equals("timetable"))check(hasFixtureCourse(find(lightPaper,"week-grid-1")),"Paper timetable missing fixture");
     if(page.equals("ai")){
      TextView reply=(TextView)find(lightPaper,"ai-assistant-message");
      check(!headingFont.equals(reply.getTypeface())
       &&find(lightPaper,"paper-reply-actions").isShown(),"Paper reply typography or actions missing");
     }
    });
    capture(runner,lightPaper,"paper-"+page);
    if(page.equals("ai"))verifyStrength(runner,lightPaper,"paper");
    if(page.equals("tasks")||page.equals("parcels"))verifyEditor(runner,lightPaper,page,"paper");
   }
   result.putString("stream","PASS: status edge and icon contrast across three styles in both modes, reduced motion, editor alignment, visible strength fill and popup, four synthetic pages per new style, class time cancel, deadline/reminder midnight rollover, Paper font and reply actions. Dock: "+optical);
   status=Activity.RESULT_OK;
  }catch(Throwable failure){
   result.putString("stream","FAIL: "+android.util.Log.getStackTraceString(failure));
  }finally{
   if(remote!=null)try{remote.set(null,previousClient);}catch(IllegalAccessException e){throw new AssertionError(e);}
   runner.finish(status,result);
  }
 }

 private static void verifyEditor(Instrumentation runner,MainActivity activity,String page,String style)throws Exception{
  boolean task=page.equals("tasks");
  main(runner,()->tap(activity,task?"task-add":"parcel-manual-add"));
  settled(runner);
  capture(runner,activity,style+"-"+page+"-editor");
  main(runner,()->{
   View container=task?activity.findViewById(android.R.id.content):
    ((android.app.Dialog)get(get(activity,"parcelPage"),"currentSheet")).getWindow().getDecorView();
   View save=container.findViewWithTag(task?"task-editor-save":"parcel-editor-save");
   ViewGroup row=(ViewGroup)save.getParent();
   TextView cancel=(TextView)row.getChildAt(0);
   check(cancel.getText().toString().equals("取消")&&row.getChildAt(1)==save,"Inconsistent action order");
   check(Math.abs(save.getWidth()-cancel.getWidth())<=1&&save.getHeight()==cancel.getHeight(),"Unequal editor buttons");
   check(cancel.getRight()<=save.getLeft()||cancel.getBottom()<=save.getTop(),"Editor buttons overlap");
   View field=container.findViewWithTag(task?"task-editor-title":"parcel-editor-code");
   int[] contentStart=new int[2],buttonStart=new int[2],buttonEnd=new int[2];
   field.getLocationOnScreen(contentStart);cancel.getLocationOnScreen(buttonStart);save.getLocationOnScreen(buttonEnd);
   check(Math.abs(contentStart[0]-buttonStart[0])<=1&&Math.abs(contentStart[0]+field.getWidth()-buttonEnd[0]-save.getWidth())<=1,
    "Footer edges differ from input field");
   android.graphics.Rect visible=new android.graphics.Rect();
   check(save.getGlobalVisibleRect(visible)&&visible.height()>=save.getHeight()-1,"Editor action clipped");
   cancel.performClick();
  });
  settled(runner);
 }
 private static void verifyStrength(Instrumentation runner,MainActivity activity,String style)throws Exception{
  View message=find(activity,"ai-message");
  android.view.inputmethod.InputMethodManager ime=activity.getSystemService(android.view.inputmethod.InputMethodManager.class);
  main(runner,()->{message.requestFocus();ime.showSoftInput(message,0);});
  settled(runner);settled(runner);
  main(runner,()->tap(activity,"ai-strength"));
  settled(runner);
  android.app.Dialog dialog=(android.app.Dialog)get(activity,"aiStrengthDialog");
  View content=dialog.findViewById(android.R.id.content);
  AiStrengthSlider slider=content.findViewWithTag("ai-strength-slider");
  for(int level:new int[]{1,3,0}){
   View item=content.findViewWithTag("strength-level-"+level);
   main(runner,()->check(item.performClick(),"Strength option not clickable"));
   settled(runner);
   main(runner,()->{
    check(item.isSelected()&&slider.level()==level&&slider.getProgress()==level*1000,"Strength failed to settle");
    int[] label=new int[2],bar=new int[2],anchor=new int[2];
    item.getLocationOnScreen(label);slider.getLocationOnScreen(bar);find(activity,"ai-composer").getLocationOnScreen(anchor);
    check(Math.abs(label[0]+item.getWidth()/2f-bar[0]-slider.getWidth()*(1+2*level)/8f)<2,"Detent label is off center");
    check(label[1]+item.getHeight()<=anchor[1],"Strength popup overlaps trigger");
   });
   if(level!=0)capture(runner,activity,style+"-strength-"+level);
   int[] position=new int[2];main(runner,()->slider.getLocationOnScreen(position));
   Bitmap frame=runner.getUiAutomation().takeScreenshot();
   try{
    int active=(int)get(activity,"PRIMARY");
    for(int gap=1;gap<=3;gap++){
     int pixel=frame.getPixel(position[0]+slider.getWidth()*gap/4,position[1]+slider.getHeight()/2);
     int delta=Math.abs(Color.red(pixel)-Color.red(active))+Math.abs(Color.green(pixel)-Color.green(active))+Math.abs(Color.blue(pixel)-Color.blue(active));
     check((delta<12)==(gap<=level),"Wrong visible fill at level "+level+", gap "+gap);
    }
   }finally{frame.recycle();}
  }
  main(runner,()->{dialog.dismiss();message.clearFocus();ime.hideSoftInputFromWindow(message.getWindowToken(),0);});
  settled(runner);
 }
 private static void verifyDatedPicker(Instrumentation runner,MainActivity activity,String page)throws Exception{
  boolean task=page.equals("tasks");
  AtomicReference<android.app.AlertDialog> dialog=new AtomicReference<>();
  main(runner,()->{
   Object host=get(activity,task?"taskPage":"parcelPage");
   Method open=host.getClass().getDeclaredMethod(task?"pickDeadline":"pickReminder",task?android.widget.EditText.class:ParcelRecord.class);
   open.setAccessible(true);open.invoke(host,task?new android.widget.EditText(activity):new ParcelRecord());
   dialog.set((android.app.AlertDialog)get(host,task?"deadlineDialog":"reminderDialog"));
  });
  settled(runner);
  capture(runner,activity,page+"-picker");
  main(runner,()->{
   View decor=dialog.get().getWindow().getDecorView();
   android.widget.TimePicker time=decor.findViewWithTag(task?"task-time-picker":"parcel-reminder-time");
   android.widget.DatePicker date=decor.findViewWithTag(task?"task-date-picker":"parcel-reminder-date");
   date.updateDate(2026,11,31);time.setHour(23);time.setMinute(55);
   decor.findViewWithTag("minute-step-5").performClick();
   check(time.getHour()==0&&time.getMinute()==0&&date.getYear()==2027&&date.getMonth()==0&&date.getDayOfMonth()==1,"Midnight rollover failed");
   dialog.get().getButton(-2).performClick();
  });
  settled(runner);
 }
 private static void seed(Context context)throws Exception{
  LocalDate monday=LocalDate.now(ZoneId.of("Asia/Shanghai")).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
  String courses=String.join("\n",
   new Course(1,1,2,"电路分析","教学楼 A203","1").encode(),
   new Course(2,3,4,"数字信号处理","教学楼 B102","1").encode(),
   new Course(3,6,7,"通信原理","教学楼 C405","1").encode(),
   new Course(4,7,8,"模拟电子技术","实验楼 301","1").encode(),
   new Course(5,9,10,"电子技术实验","实验楼 204","1").encode());
  check(Timetables.preferences(context).edit().putString("term",monday.toString()).putString("courses",courses).commit(),"Could not seed QA timetable");
  ParcelRecord parcel=new ParcelRecord();
  parcel.code="A2-2749";parcel.station="合成 · 东门驿站";parcel.confirmed=true;
  new ParcelRepository(context).save(parcel);
  JSONArray messages=new JSONArray()
   .put(new JSONObject().put("role","user").put("content","帮我整理这周的复习安排。"))
   .put(new JSONObject().put("role","assistant").put("content","可以先梳理电路分析的基本定律，再用两道题检查信号采样的理解。"));
  new AiChats(context).messages(messages);
 }

 private static boolean hasFixtureCourse(View view){
  CharSequence label=view.getContentDescription();
  if("course-card".equals(view.getTag())&&view.isShown()&&label!=null&&label.toString().startsWith("电路分析，")){
   check(view instanceof TextView title&&view.getBackground() instanceof GradientDrawable background
    &&androidx.core.graphics.ColorUtils.calculateContrast(title.getCurrentTextColor(),background.getColor().getDefaultColor())>=4.5,
    "Fixture course title contrast is below 4.5:1");
   return true;
  }
  if(view instanceof ViewGroup group){
   for(int i=0;i<group.getChildCount();i++)if(hasFixtureCourse(group.getChildAt(i)))return true;
  }
  return false;
 }

 private static String verifyRefraction(Instrumentation runner,MainActivity activity)throws Exception{
  AppNavigation[] dock=new AppNavigation[1];
  FrameLayout[] stage=new FrameLayout[1];
  View[] stripes=new View[1];
  int[] edge={0},geometry=new int[4];
  boolean[] hardware={false};
  main(runner,()->{
   dock[0]=(AppNavigation)find(activity,"bottom-navigation");
   View track=dock[0].trackView(),lens=dock[0].lensView();
   hardware[0]=Build.VERSION.SDK_INT>=33&&dock[0].isHardwareAccelerated();
   if(!hardware[0])return;
   check(track.getBackground()==null,"Dock fell back on a hardware-capable window");
   int[] location=new int[2];track.getLocationOnScreen(location);
   geometry[0]=Math.round(location[0]+lens.getX()+lens.getWidth()*.5f);
   geometry[1]=Math.round(lens.getWidth()*lens.getScaleX()*.5f);
   geometry[2]=location[1]-4;
   geometry[3]=Math.round(location[1]+lens.getY()+lens.getHeight()*.5f);
   stage[0]=(FrameLayout)get(activity,"stage");
   stripes[0]=new View(activity){
    private final Paint paint=new Paint();
    private final int[] origin=new int[2];
    @Override protected void onDraw(Canvas canvas){
     getLocationOnScreen(origin);
     canvas.drawColor(0xfff51e48);paint.setColor(0xff1646fa);
     canvas.drawRect(edge[0]-origin[0],0,getWidth(),getHeight(),paint);
    }
   };
   stage[0].addView(stripes[0],new FrameLayout.LayoutParams(-1,-1));
  });
  if(!hardware[0])return "translucent fallback";
  try{
   int previous=0;
   for(float section:new float[]{.42f,.54f}){
    int marker=Math.round(geometry[0]+section*geometry[1]);
    main(runner,()->{edge[0]=marker;stripes[0].invalidate();});
    settled(runner);
    Bitmap now=runner.getUiAutomation().takeScreenshot();
    check(now!=null,"Missing refraction screenshot");
    try{
     int left=marker-9,right=geometry[0]+geometry[1]-7;
     int outside=blueEdge(now,geometry[2],left,right);
     int inside=blueEdge(now,geometry[3],left,right);
     check(Math.abs(outside-marker)<=1,"Synthetic source edge missing");
     check(inside>=outside+2&&inside>previous,"Dock lens did not displace and follow the live source");
     previous=inside;
    }finally{now.recycle();}
   }
   capture(runner,activity,"dock-refraction");
   return "hardware sampled and displaced live pixels";
  }finally{main(runner,()->stage[0].removeView(stripes[0]));}
 }

 private static int blueEdge(Bitmap image,int y,int left,int right){
  for(int x=left;x<right;x++){
   int pixel=image.getPixel(x,y);
   if(Color.blue(pixel)>Color.red(pixel)+30)return x;
  }
  throw new AssertionError("Blue edge absent at row "+y);
 }
}
