package cn.courselens;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;
import static android.view.View.VISIBLE;
import static android.view.View.GONE;
import static android.util.TypedValue.COMPLEX_UNIT_SP;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class CourseWidget extends AppWidgetProvider {
 private static final int[] CONTENT={R.id.widget_content,R.id.widget_content_second,R.id.widget_content_third,R.id.widget_content_fourth},
  TITLE={R.id.widget_title,R.id.widget_title_second,R.id.widget_title_third,R.id.widget_title_fourth},
  TIME={R.id.widget_time,R.id.widget_time_second,R.id.widget_time_third,R.id.widget_time_fourth},
  ROOM={R.id.widget_room,R.id.widget_room_second,R.id.widget_room_third,R.id.widget_room_fourth},
  CLOCK={R.id.widget_clock,R.id.widget_clock_second,R.id.widget_clock_third,R.id.widget_clock_fourth},
  MARKER={R.id.widget_marker,R.id.widget_marker_second,R.id.widget_marker_third,R.id.widget_marker_fourth};
 public static final String OPEN="cn.courselens.OPEN_WIDGET",REFRESH="cn.courselens.REFRESH_WIDGET";
 @Override public void onUpdate(Context context,AppWidgetManager manager,int[] ids){for(int id:ids)manager.updateAppWidget(id,views(context,id,LocalDateTime.now(ZoneId.of("Asia/Shanghai"))));}
 @Override public void onAppWidgetOptionsChanged(Context context,AppWidgetManager manager,int id,Bundle options){onUpdate(context,manager,new int[]{id});}
 @Override public void onReceive(Context context,Intent intent){super.onReceive(context,intent);String action=intent.getAction();if(REFRESH.equals(action)||Intent.ACTION_DATE_CHANGED.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action))updateAll(context);}
 public static void updateAll(Context context){AppWidgetManager manager=AppWidgetManager.getInstance(context);for(Class<?> provider:new Class<?>[]{CourseWidget.class,CourseWidgetWide.class,CourseWidgetLarge.class}){int[] ids=manager.getAppWidgetIds(new ComponentName(context,provider));if(ids.length>0)new CourseWidget().onUpdate(context,manager,ids);}}
 static int count(Context context){AppWidgetManager manager=AppWidgetManager.getInstance(context);int count=0;for(Class<?> provider:new Class<?>[]{CourseWidget.class,CourseWidgetWide.class,CourseWidgetLarge.class})count+=manager.getAppWidgetIds(new ComponentName(context,provider)).length;return count;}
 static RemoteViews views(Context context,int id,LocalDateTime now){
  AppWidgetManager manager=AppWidgetManager.getInstance(context);AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);Bundle options=manager.getAppWidgetOptions(id);android.graphics.Rect padding=AppWidgetHostView.getDefaultPaddingForWidget(context,new ComponentName(context,CourseWidget.class),null);float density=context.getResources().getDisplayMetrics().density;
  int width=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,info!=null&&!info.provider.getClassName().equals(CourseWidget.class.getName())?340:164)-Math.round((padding.left+padding.right)/density),height=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,info!=null&&info.provider.getClassName().equals(CourseWidgetLarge.class.getName())?340:190)-Math.round((padding.top+padding.bottom)/density);if(width<=0)width=148;if(height<=0)height=148;
  return render(context,id,now,width,height);
 }
 static RemoteViews render(Context context,int id,LocalDateTime now,int width,int height){
  TimetableStore store=new TimetableStore(context);
  float density=context.getResources().getDisplayMetrics().density;
  boolean narrow=width<240, square=narrow&&height<260;
  int available=square?Math.min(width,height):height;
  float scale=Math.max(1f,context.getResources().getConfiguration().fontScale);
  // Reserve the date row and both 6dp insets before fitting course rows.
  int heading=30;
  int capacity=Math.max(1,(int)((available-heading-12)/(43*scale)));
  int limit=Math.min(height>=260?4:2,capacity);
  RemoteViews views=new RemoteViews(context.getPackageName(),square?R.layout.course_widget_square:R.layout.course_widget);
  Palette palette=new Palette(context);
  views.setInt(R.id.widget_surface,"setBackgroundResource",palette.surfaceBackground);
  int side=Math.round((narrow?12:18)*density),vertical=Math.round(6*density);
  views.setViewPadding(R.id.widget_surface,side,vertical,side,vertical);
  views.setTextColor(R.id.widget_date,palette.muted);
  views.setInt(R.id.widget_sync_icon,"setColorFilter",palette.header);
  views.setTextViewTextSize(R.id.widget_date,COMPLEX_UNIT_SP,narrow?12:14);
  views.setTextViewText(R.id.widget_date,now.format(DateTimeFormatter.ofPattern(narrow?"M/d  E":"M月d日  EEEE",Locale.CHINA)));
  views.setViewVisibility(R.id.widget_empty_panel,GONE);
  String term=TimetableSnapshot.DEFAULT_TERM;
  try{
   TimetableStore.Loaded table=store.read();
   term=table.term();
   ClassTimes times=table.times();
   WidgetSchedule schedule=WidgetSchedule.from(table.courses(),term,table.adjustments(),table.choices(),now,times);
   int count=Math.min(limit,schedule.remainingCount);
   int upcoming=0;
   while(upcoming<count&&!now.toLocalTime().isBefore(LocalTime.parse(times.starts[schedule.remaining.get(upcoming).start-1])))upcoming++;
   boolean wrap=narrow&&(available-heading-12)>=count*52*scale;
   for(int slot=0;slot<CONTENT.length;slot++){
    views.setViewVisibility(CONTENT[slot],slot<count?VISIBLE:GONE);
    if(slot>=count)continue;
    Course c=schedule.remaining.get(slot);
    boolean active=slot<Math.max(1,upcoming);
    String status=slot<upcoming?"上课中":slot==upcoming?"下一节":"待上课";
    course(views,slot,c,times,narrow,wrap,active,status,palette);
    views.setOnClickPendingIntent(CONTENT[slot],open(context,store.id,id,slot,c,term,now.toLocalDate()));
   }
   if(count==0){
    views.setViewVisibility(R.id.widget_empty_panel,VISIBLE);
    views.setTextColor(R.id.widget_empty_title,palette.ink);
    views.setTextViewText(R.id.widget_empty_title,schedule.todayCount>0?"今日课程已结束":"今日无课");
    views.setTextViewTextSize(R.id.widget_empty_title,COMPLEX_UNIT_SP,narrow?15:20);
    views.setViewPadding(R.id.widget_empty_panel,0,0,0,Math.round(heading*density));
    views.setOnClickPendingIntent(R.id.widget_empty_panel,open(context,store.id,id,4,null,term,now.toLocalDate()));
   }
  }catch(RuntimeException e){
   for(int slot=0;slot<CONTENT.length;slot++)views.setViewVisibility(CONTENT[slot],slot==0?VISIBLE:GONE);
   views.setViewVisibility(R.id.widget_empty_panel,GONE);
   for(int child:new int[]{CLOCK[0],MARKER[0],TIME[0],ROOM[0]})views.setViewVisibility(child,GONE);
   views.setTextViewText(TITLE[0],"请检查课表设置");
   views.setInt(TITLE[0],"setMaxLines",2);
   views.setTextColor(TITLE[0],palette.ink);
   views.setContentDescription(CONTENT[0],"请检查课表设置，点击打开课表");
   views.setOnClickPendingIntent(CONTENT[0],open(context,store.id,id,0,null,term,now.toLocalDate()));
  }
  views.setContentDescription(R.id.widget_refresh,"刷新课表，上次更新 "+now.format(DateTimeFormatter.ofPattern("HH:mm")));
  Intent refresh=new Intent(context,CourseWidget.class).setAction(REFRESH).setData(Uri.parse("courselens-widget://refresh/"+id));views.setOnClickPendingIntent(R.id.widget_refresh,PendingIntent.getBroadcast(context,id,refresh,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
  return views;
 }
 private static void course(RemoteViews views,int slot,Course c,ClassTimes times,boolean narrow,boolean wrap,boolean active,String status,Palette palette){
  String start=times.starts[c.start-1],end=times.ends[c.end-1];
  String title=SchoolParser.clean(c.name),room=c.room.isEmpty()?"地点未填写":SchoolParser.clean(c.room);
  int color=active?palette.nextStatus:palette.ink;
  views.setContentDescription(CONTENT[slot],status+"，"+title+"，"+start+"至"+end+"，第"+c.start+"到"+c.end+"节，"+room);
  views.setViewVisibility(MARKER[slot],VISIBLE);
  views.setInt(MARKER[slot],"setColorFilter",active?color:palette.divider);
  views.setViewVisibility(CLOCK[slot],narrow?GONE:VISIBLE);
  views.setTextViewText(CLOCK[slot],start+"\n"+end);
  views.setTextColor(CLOCK[slot],active?color:palette.muted);
  views.setTextViewText(TITLE[slot],title);
  views.setTextColor(TITLE[slot],color);
  views.setTextViewTextSize(TITLE[slot],COMPLEX_UNIT_SP,narrow?15:17);
  views.setInt(TITLE[slot],"setMaxLines",wrap?2:1);
  views.setViewVisibility(TIME[slot],narrow?VISIBLE:GONE);
  views.setTextViewText(TIME[slot],start);
  views.setTextColor(TIME[slot],palette.muted);
  views.setViewVisibility(ROOM[slot],VISIBLE);
  views.setTextViewText(ROOM[slot],room);
  views.setTextColor(ROOM[slot],palette.muted);
  views.setTextViewTextSize(ROOM[slot],COMPLEX_UNIT_SP,narrow?12:13);
 }
 private static final class Palette {
  final int ink,header,muted,nextStatus,surfaceBackground,divider;
  Palette(Context context){
   boolean dark=Appearance.dark(context);Context themed=Appearance.wrap(context);
   ink=themed.getColor(R.color.widget_ink);header=themed.getColor(R.color.widget_header);muted=themed.getColor(R.color.widget_muted);
   nextStatus=themed.getColor(R.color.widget_status_next);
   surfaceBackground=dark?R.drawable.widget_background_dark:R.drawable.widget_background;
   divider=themed.getColor(R.color.widget_divider);
  }
 }
 private static PendingIntent open(Context context,String timetable,int id,int slot,Course course,String term,LocalDate date){
  Intent intent=new Intent(context,MainActivity.class).setAction(OPEN).setData(Uri.parse("courselens-widget://open/"+id+"/"+slot)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  intent.putExtra("widgetTimetable",timetable);
  if(course!=null){int week=(int)(ChronoUnit.DAYS.between(LocalDate.parse(term),date)/7)+1;intent.putExtra("widgetWeek",week).putExtra("widgetCourse",CourseDisplay.key(week,course)).putExtra("widgetTerm",term);}
  return PendingIntent.getActivity(context,id,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }

}
