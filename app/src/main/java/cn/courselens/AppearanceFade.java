package cn.courselens;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import androidx.core.view.OneShotPreDrawListener;

/** Only the appearance controls are drawn. Never capture another page, window or dialog. */
final class AppearanceFade {
 private Bitmap frame;

 static AppearanceFade capture(View page){
  int width=page.getWidth(),height=page.getHeight();
  if(width==0||height==0)return null;
  // Cap the short-lived preview at ~4 MB, including on high-density devices.
  float scale=Math.min(1f,(float)Math.sqrt(1000000d/width/height));
  AppearanceFade fade=new AppearanceFade();
  fade.frame=Bitmap.createBitmap(Math.max(1,Math.round(width*scale)),Math.max(1,Math.round(height*scale)),Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(fade.frame);canvas.scale(scale,scale);page.draw(canvas);
  return fade;
 }
 void reveal(View page,Motion.Profile profile){
  if(frame==null)return;
  BitmapDrawable cover=new BitmapDrawable(page.getResources(),frame);frame=null;
  OneShotPreDrawListener.add(page,()->{
   if(!profile.enabled())return;
   cover.setBounds(0,0,page.getWidth(),page.getHeight());
   page.getOverlay().add(cover);
   Motion.Progress fade=new Motion.Progress(0,p->cover.setAlpha(Math.round(255*(1-p)))).themed(profile);
   fade.to(1,205,false,()->page.getOverlay().remove(cover));
  });
 }
}
