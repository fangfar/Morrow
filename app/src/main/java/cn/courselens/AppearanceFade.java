package cn.courselens;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import androidx.core.view.OneShotPreDrawListener;

/** Only the appearance controls are drawn. Never capture another page, window or dialog. */
final class AppearanceFade {
 private Bitmap frame;
 private boolean darkBackground;

 static AppearanceFade capture(View stage,View page){
  int width=stage.getWidth(),height=stage.getHeight();
  if(width==0||height==0)return null;
  // Cap the short-lived preview at ~4 MB, including on high-density devices.
  float scale=Math.min(1f,(float)Math.sqrt(1000000d/width/height));
  AppearanceFade fade=new AppearanceFade();
  fade.darkBackground=Appearance.dark(stage.getContext());
  fade.frame=Bitmap.createBitmap(Math.max(1,Math.round(width*scale)),Math.max(1,Math.round(height*scale)),Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(fade.frame);canvas.scale(scale,scale);
  // Include the paint behind the status icons, without drawing siblings or recording system contents.
  stage.getBackground().draw(canvas);
  canvas.translate(page.getLeft(),page.getTop());page.draw(canvas);
  return fade;
 }
 void reveal(Activity activity,View stage,Motion.Profile profile){
  if(frame==null)return;
  BitmapDrawable cover=new BitmapDrawable(stage.getResources(),frame);frame=null;
  OneShotPreDrawListener.add(stage,()->{
   if(!profile.enabled())return;
   boolean nextDark=Appearance.dark(activity);
   cover.setBounds(0,0,stage.getWidth(),stage.getHeight());
   stage.getOverlay().add(cover);
   if(darkBackground!=nextDark)Appearance.barIcons(activity.getWindow(),darkBackground);
   Motion.Progress fade=new Motion.Progress(0,p->{
    cover.setAlpha(Math.round(255*(1-p)));
    if(p>=.5f&&darkBackground!=nextDark){
     darkBackground=nextDark;
     if(stage.isAttachedToWindow())Appearance.barIcons(activity.getWindow(),nextDark);
    }
   }).themed(profile);
   fade.to(1,205,false,()->stage.getOverlay().remove(cover));
  });
 }
}
