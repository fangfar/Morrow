package cn.courselens;

import android.app.Dialog;
import android.graphics.Color;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk={33,34,35})
public class SystemBarsTest {
 private static WindowInsets withCutout(int left,int top,int right){
  return new WindowInsetsCompat.Builder()
   .setInsets(WindowInsetsCompat.Type.statusBars(),Insets.of(0,64,0,0))
   .setInsets(WindowInsetsCompat.Type.navigationBars(),Insets.of(0,0,0,32))
   .setInsets(WindowInsetsCompat.Type.displayCutout(),Insets.of(left,top,right,0))
   .build().toWindowInsets();
 }
 private static void transparent(Window window){
  assertEquals(Color.TRANSPARENT,window.getStatusBarColor());
  assertFalse(window.isStatusBarContrastEnforced());
  assertEquals(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES,
   window.getAttributes().layoutInDisplayCutoutMode);
 }
 @Test public void cutoutAndSystemBarClearancesAreCombinedOnce(){
  try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();transparent(activity.getWindow());
   View stage=getField(activity,"stage"),nav=getField(activity,"bottomNavigation");
   for(int i=0;i<2;i++){
    stage.dispatchApplyWindowInsets(withCutout(88,94,16));
    nav.dispatchApplyWindowInsets(withCutout(88,94,16));
    assertEquals(94,stage.getPaddingTop());assertEquals(88,stage.getPaddingLeft());
    assertEquals(16,stage.getPaddingRight());assertEquals(32,nav.getPaddingBottom());
    assertEquals(88,nav.getPaddingLeft());assertEquals(16,nav.getPaddingRight());
    assertEquals(0,nav.getPaddingTop());
   }
   stage.dispatchApplyWindowInsets(withCutout(0,0,0));
   assertEquals(64,stage.getPaddingTop());assertEquals(0,stage.getPaddingLeft());
   assertEquals(0,stage.getPaddingRight());
  }
 }
 @Test public void strengthBackdropFillsWindowButControlsRespectCutouts(){
  try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();callInstanceMethod(activity,"aiAssistant");
   View root=getField(activity,"root");root.findViewWithTag("ai-strength").performClick();
   Dialog dialog=getField(activity,"aiStrengthDialog");transparent(dialog.getWindow());
   View content=dialog.findViewById(android.R.id.content);
   View slider=content.findViewWithTag("ai-strength-slider");
   View body=(View)slider.getParent(),mask=(View)body.getParent();
   mask.dispatchApplyWindowInsets(withCutout(92,106,18));
   mask.measure(View.MeasureSpec.makeMeasureSpec(920,View.MeasureSpec.EXACTLY),
    View.MeasureSpec.makeMeasureSpec(1700,View.MeasureSpec.EXACTLY));
   mask.layout(0,0,920,1700);
   assertTrue(body.getTop()>=106);assertTrue(body.getLeft()>=92);
   assertTrue(body.getRight()<=902);assertEquals(0,mask.getTop());
   dialog.dismiss();
  }
 }
 @Test public void blackPreviewUsesWhiteIconsAndInsetsItsContent(){
  try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();
   Dialog preview=new Dialog(activity,R.style.MotionSurfaceDialog);
   android.widget.FrameLayout container=new android.widget.FrameLayout(activity);
   preview.setContentView(container);
   callInstanceMethod(activity,"fullScreenSurface",ClassParameter.from(Dialog.class,preview),
    ClassParameter.from(View.class,container),ClassParameter.from(boolean.class,true));
   preview.show();
   transparent(preview.getWindow());
   container.dispatchApplyWindowInsets(withCutout(24,110,85));
   assertEquals(110,container.getPaddingTop());assertEquals(85,container.getPaddingRight());
   assertEquals(0,preview.getWindow().getInsetsController().getSystemBarsAppearance()
     &android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
   preview.dismiss();
  }
 }
}
