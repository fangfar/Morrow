package cn.courselens;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.LayerDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class ControlGeometryTest {
 private static void layout(View view,int width){
  view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
   View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
  view.layout(0,0,width,view.getMeasuredHeight());
 }
 private static void touch(AiStrengthSlider slider,int action,float x){
  MotionEvent event=MotionEvent.obtain(0,1,action,x,slider.getHeight()*.5f,0);
  try{assertTrue(slider.onTouchEvent(event));}finally{event.recycle();}
 }
 @Test public void switchDiscFitsBothEndsOfTrack(){
  try(var controller=Robolectric.buildActivity(Activity.class).setup()){
   Activity a=controller.get();a.setTheme(R.style.AppTheme);
   for(Appearance.PageStyle style:Appearance.PageStyle.values()){
    Appearance.pageStyle(a,style);SecondaryUi ui=new SecondaryUi(a);
    Switch toggle=ui.toggle("test","测试",false);
    layout(toggle,ui.dp(80));
    assertTrue(toggle.getHeight()>=ui.dp(48));
    Bitmap bitmap=Bitmap.createBitmap(toggle.getWidth(),toggle.getHeight(),Bitmap.Config.ARGB_8888);
    for(boolean checked:new boolean[]{false,true}){
     toggle.setChecked(checked);toggle.jumpDrawablesToCurrentState();toggle.draw(new Canvas(bitmap));
     Rect track=toggle.getTrackDrawable().getBounds();
     Rect disc=((LayerDrawable)toggle.getThumbDrawable()).getDrawable(0).getBounds();
     assertTrue(track.contains(disc));assertEquals(ui.dp(24),disc.width());assertEquals(disc.width(),disc.height());
     assertEquals(ui.dp(2),disc.top-track.top,1);
     assertEquals(ui.dp(2),checked?track.right-disc.right:disc.left-track.left,1);
    }
    bitmap.recycle();
   }
  }
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void actionsWrapWithoutClippingAndReturnToEqualColumns(){
  try(var controller=Robolectric.buildActivity(Activity.class).setup()){
   Activity a=controller.get();a.setTheme(R.style.AppTheme);
   for(Appearance.PageStyle style:Appearance.PageStyle.values()){
    Appearance.pageStyle(a,style);SecondaryUi ui=new SecondaryUi(a);
    LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
    Button single=ui.action(body,"保存作息时间",()->{});
    LinearLayout row=ui.actionRow(body);
    Button cancel=ui.action(row,"取消",()->{}),save=ui.action(row,"验证并保存",()->{});
    ui.neutralAction(cancel);
    layout(body,ui.dp(336));assertEquals(body.getWidth(),single.getWidth());
    assertEquals(LinearLayout.HORIZONTAL,row.getOrientation());assertEquals(cancel.getWidth(),save.getWidth(),1);
    assertEquals(ui.dp(8),save.getLeft()-cancel.getRight());assertEquals(cancel.getHeight(),save.getHeight());
    save.setTextSize(26);layout(body,ui.dp(256));
    assertEquals(LinearLayout.VERTICAL,row.getOrientation());assertEquals(row.getWidth(),save.getWidth());
    assertEquals(ui.dp(8),save.getTop()-cancel.getBottom());assertEquals(1,save.getLineCount());
    layout(body,ui.dp(480));assertEquals(LinearLayout.HORIZONTAL,row.getOrientation());
    assertEquals(cancel.getTop(),save.getTop());assertEquals(ui.dp(8),save.getLeft()-cancel.getRight());
   }
  }
 }
 @Test public void navigationLensExactlyCoversEachCellAtRest(){
  try(var controller=Robolectric.buildActivity(Activity.class).setup()){
   Activity a=controller.get();a.setTheme(R.style.AppTheme);
   Appearance.pageStyle(a,Appearance.PageStyle.LIQUID_GLASS);Appearance.reduced(a,true);
   SecondaryUi ui=new SecondaryUi(a);
   AppNavigation nav=new AppNavigation(a,ui.SURFACE,ui.INK,ui.MUTED,0,i->{});
   View lens=nav.lensView();
   for(int width:new int[]{280,391,720}){
    layout(nav,ui.dp(width));int index=0;
    for(String tab:new String[]{"nav-timetable","nav-tasks","nav-parcels","nav-ai"}){
     nav.select(index++);View cell=(View)nav.findViewWithTag(tab).getParent();
     assertEquals(cell.getWidth(),lens.getWidth()*lens.getScaleX(),.1f);
     assertEquals(cell.getHeight(),lens.getHeight());
     assertEquals(cell.getLeft()+cell.getWidth()*.5f,lens.getX()+lens.getWidth()*.5f,.2f);
    }
   }
  }
 }
 @Test public void dragCancelAndFailedPersistenceReturnToLastCommittedLevel(){
  try(var controller=Robolectric.buildActivity(Activity.class).setup()){
   Activity a=controller.get();a.setTheme(R.style.AppTheme);Appearance.reduced(a,true);
   SecondaryUi ui=new SecondaryUi(a);int[] writes={0};
   AiStrengthSlider slider=new AiStrengthSlider(a,0,ui,target->{writes[0]++;return target!=2;});
   slider.setMinimumHeight(ui.dp(56));layout(slider,ui.dp(344));
   float last=slider.getWidth()*7/8f;
   touch(slider,MotionEvent.ACTION_DOWN,last);touch(slider,MotionEvent.ACTION_UP,last);
   assertEquals(3000,slider.getProgress());assertEquals(1,writes[0]);
   touch(slider,MotionEvent.ACTION_DOWN,last);touch(slider,MotionEvent.ACTION_MOVE,0);
   assertEquals(0,slider.getProgress());touch(slider,MotionEvent.ACTION_CANCEL,0);
   assertEquals(3,slider.level());assertEquals(3000,slider.getProgress());assertEquals(1,writes[0]);
   slider.commit(2);assertEquals(3,slider.level());assertEquals(3000,slider.getProgress());assertEquals(2,writes[0]);
   slider.commit(0);assertEquals(0,slider.getProgress());assertEquals(3,writes[0]);
  }
 }
}
