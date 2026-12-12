package cn.courselens;

import android.app.Activity;
import android.widget.*;
import androidx.core.graphics.ColorUtils;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class ThemeMotionTest {
 @Test public void reducedMotionCommitsOnceWithoutAFrame(){
  var app=RuntimeEnvironment.getApplication();
  for(Appearance.PageStyle style:Appearance.PageStyle.values()){
   Appearance.pageStyle(app,style);Appearance.reduced(app,true);
   Motion.Profile profile=Motion.of(app);
   assertEquals(0,profile.dialog());assertEquals(0,profile.ms(Motion.EXPAND));
   int[] renders={0},ends={0};
   Motion.Progress progress=new Motion.Progress(.25f,p->renders[0]++).themed(profile);
   progress.to(1,Motion.SHEET_IN,true,()->ends[0]++);
   assertFalse(progress.running());assertEquals(1,progress.value,0);assertEquals(1,renders[0]);assertEquals(1,ends[0]);
   Appearance.reduced(app,false);
   assertNotSame(profile,Motion.of(app));assertSame(style,Appearance.pageStyle(app));
  }
 }
 @Test public void controlsAndFieldsRemainLegible(){
  for(boolean night:new boolean[]{false,true}){
   RuntimeEnvironment.setQualifiers(night?"night":"notnight");
   for(Appearance.PageStyle style:Appearance.PageStyle.values()){
    Appearance.pageStyle(RuntimeEnvironment.getApplication(),style);
    try(ActivityController<Activity> controller=Robolectric.buildActivity(Activity.class).setup()){
     Activity a=controller.get();a.setTheme(R.style.AppTheme);
     for(int accent=0;accent<Appearance.ACCENT_NAMES.length;accent++){
      Appearance.accent(a,accent);SecondaryUi ui=new SecondaryUi(a);
      String id=style+" dark="+night+" "+accent;
      assertEquals(id,night,ui.dark);
      if(style==Appearance.PageStyle.CLASSIC)assertEquals(id,ui.PRIMARY,Appearance.swatch(a,accent));
      assertTrue(id,ColorUtils.calculateContrast(ui.ON_PRIMARY,ui.PRIMARY)>=4.5);
      assertTrue(id,ColorUtils.calculateContrast(ui.INK,Appearance.themeColor(a,R.attr.fieldFill))>=4.5);
      assertTrue(id,ColorUtils.calculateContrast(ui.MUTED,ui.SURFACE)>=4.5);
      assertTrue(id,ColorUtils.calculateContrast(ui.MUTED,ui.CARD)>=4.5);
      assertTrue(id,ColorUtils.calculateContrast(ui.INK,ui.AQUA)>=4.5);
     }
    }
   }
  }
 }
 @Test public void nudgesRespectClassBoundariesAndDatedMidnight(){
  try(ActivityController<Activity> controller=Robolectric.buildActivity(Activity.class).setup()){
   Activity a=controller.get();a.setTheme(R.style.AppTheme);SecondaryUi ui=new SecondaryUi(a);
   LinearLayout group=new LinearLayout(a);TimePicker time=new TimePicker(a);time.setIs24HourView(true);
   time.setHour(23);time.setMinute(55);MinuteSteps.add(group,ui,time,null);
   group.findViewWithTag("minute-step-5").performClick();assertEquals(23,time.getHour());assertEquals(55,time.getMinute());
   DatePicker date=new DatePicker(a);date.updateDate(2026,11,31);
   group.removeAllViews();MinuteSteps.add(group,ui,time,date);
   group.findViewWithTag("minute-step-15").performClick();
   assertEquals(2027,date.getYear());assertEquals(0,date.getMonth());assertEquals(1,date.getDayOfMonth());
   assertEquals(0,time.getHour());assertEquals(10,time.getMinute());
   group.findViewWithTag("minute-step--15").performClick();
   assertEquals(2026,date.getYear());assertEquals(11,date.getMonth());assertEquals(31,date.getDayOfMonth());
   assertEquals(23,time.getHour());assertEquals(55,time.getMinute());
  }
 }
}
