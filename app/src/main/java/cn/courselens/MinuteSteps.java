package cn.courselens;

import android.view.Gravity;
import android.widget.*;
import java.util.Locale;

/** Minute nudges edit only the picker. A class period may never cross midnight. */
final class MinuteSteps {
 private MinuteSteps(){}
 static void add(LinearLayout parent,SecondaryUi ui,TimePicker time,DatePicker date){
  TextView caption=ui.text("微调时间（分钟）",13,ui.MUTED);
  caption.setGravity(Gravity.CENTER);caption.setPadding(0,ui.dp(4),0,ui.dp(4));
  parent.addView(caption,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout row=new LinearLayout(parent.getContext());
  row.setBaselineAligned(false);row.setPadding(ui.dp(12),ui.dp(4),ui.dp(12),ui.dp(6));
  parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
  for(int delta:new int[]{-15,-5,5,15}){
   String label=(delta<0?"−":"+")+Math.abs(delta);
   TextView step=ui.text(label,15,ui.INK);step.setTag("minute-step-"+delta);
   step.setContentDescription((delta<0?"提前":"推迟")+Math.abs(delta)+"分钟");
   step.setMinHeight(ui.dp(48));step.setGravity(Gravity.CENTER);step.setFocusable(true);
   step.setBackground(ui.paper?ui.paperSurface(ui.SOFT,14):ui.bg(ui.SOFT,ui.glass?24:14));
   ui.focusOutline(step);
   LinearLayout.LayoutParams bounds=new LinearLayout.LayoutParams(0,-2,1);
   bounds.setMargins(ui.dp(3),0,ui.dp(3),0);row.addView(step,bounds);
   step.setOnClickListener(v->{
    time.clearFocus();if(date!=null)date.clearFocus();
    int minutes=time.getHour()*60+time.getMinute()+delta;
    if(minutes<0||minutes>=1440){
     if(date==null){Toast.makeText(parent.getContext(),"作息时间不能跨天",Toast.LENGTH_SHORT).show();return;}
     java.time.LocalDate next=java.time.LocalDate.of(date.getYear(),date.getMonth()+1,date.getDayOfMonth()).plusDays(minutes<0?-1:1);
     date.updateDate(next.getYear(),next.getMonthValue()-1,next.getDayOfMonth());
     if(date.getYear()!=next.getYear()||date.getMonth()!=next.getMonthValue()-1||date.getDayOfMonth()!=next.getDayOfMonth())return;
    }
    int adjusted=Math.floorMod(minutes,1440);
    time.setHour(adjusted/60);time.setMinute(adjusted%60);
    v.announceForAccessibility(String.format(Locale.ROOT,"%02d:%02d",time.getHour(),time.getMinute()));
   });
  }
 }
}
