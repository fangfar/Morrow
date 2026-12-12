package cn.courselens;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.SeekBar;
import java.util.function.IntPredicate;

/** A single coordinate system for touch, the four detents, thumb and filled track. */
@android.annotation.SuppressLint("ViewConstructor")
final class AiStrengthSlider extends SeekBar {
 private final int primary,surface,muted,onPrimary;
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Motion.Progress motion;
 private final IntPredicate select;
 private int selected,startProgress;
 private float downX;
 private boolean tracking,moved,cancelling;

 AiStrengthSlider(Context context,int selected,SecondaryUi ui,IntPredicate select){
  super(context);
  primary=ui.PRIMARY;surface=ui.SOFT;muted=ui.MUTED;onPrimary=ui.ON_PRIMARY;
  this.selected=selected;this.select=select;
  setMax(3000);setKeyProgressIncrement(1000);setSplitTrack(false);
  setBackground(null);setProgressDrawable(new ColorDrawable(0));setTickMark(null);
  // Keep SeekBar's native gestures and accessibility, draw the thumb with the fill.
  setThumb(null);setThumbOffset(0);
  setProgress(selected*1000);
  motion=new Motion.Progress(selected/3f,value->setProgress(Math.round(value*3000))).themed(ui.motion);
  setOnSeekBarChangeListener(new OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar view){
    motion.stop();tracking=true;startProgress=getProgress();
   }
   public void onStopTrackingTouch(SeekBar view){
    tracking=false;
    if(cancelling){settle();return;}
    int target=Math.round(getProgress()/1000f);
    if(!moved)motion.set(startProgress/3000f);
    commit(target);
   }
   public void onProgressChanged(SeekBar view,int progress,boolean user){
    // The transparent platform drawable may ignore level changes. Redraw our canvas on every frame.
    invalidate();
    if(!user)return;
    if(tracking)motion.set(progress/3000f);
    else commit(Math.round(progress/1000f));
   }
  });
 }
 private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
 int level(){return selected;}
 void commit(int level){
  if(level!=selected&&select.test(level))selected=level;
  setContentDescription("思考强度，当前第 "+(selected+1)+" 档，共 4 档");
  settle();
 }
 private void settle(){motion.to(selected/3f,Motion.EXPAND,true,()->{});}
 // SeekBar owns taps and exposes range actions. This observer only distinguishes cancellation and dragging.
 @android.annotation.SuppressLint("ClickableViewAccessibility")
 @Override public boolean onTouchEvent(MotionEvent event){
  int action=event.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){downX=event.getX();moved=false;}
  if(action==MotionEvent.ACTION_MOVE&&Math.abs(event.getX()-downX)>ViewConfiguration.get(getContext()).getScaledTouchSlop())moved=true;
  cancelling=action==MotionEvent.ACTION_CANCEL;
  try{return super.onTouchEvent(event);}finally{cancelling=false;}
 }
 @Override public boolean onKeyDown(int key,android.view.KeyEvent event){if(key==android.view.KeyEvent.KEYCODE_DPAD_LEFT||key==android.view.KeyEvent.KEYCODE_MINUS){commit(Math.max(0,selected-1));return true;}if(key==android.view.KeyEvent.KEYCODE_DPAD_RIGHT||key==android.view.KeyEvent.KEYCODE_PLUS||key==android.view.KeyEvent.KEYCODE_EQUALS){commit(Math.min(3,selected+1));return true;}return super.onKeyDown(key,event);}
 @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(info);info.setRangeInfo(android.view.accessibility.AccessibilityNodeInfo.RangeInfo.obtain(android.view.accessibility.AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,0,3,selected));}
 @Override public boolean performAccessibilityAction(int action,android.os.Bundle args){if(action==android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD){commit(Math.min(3,selected+1));return true;}if(action==android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD){commit(Math.max(0,selected-1));return true;}if(action==android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId()&&args!=null){commit(Math.max(0,Math.min(3,Math.round(args.getFloat(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)))));return true;}return super.performAccessibilityAction(action,args);}
 @Override protected void onSizeChanged(int width,int height,int oldWidth,int oldHeight){
  int inset=Math.round(width/8f);
  setPadding(inset,0,inset,0);
  super.onSizeChanged(width,height,oldWidth,oldHeight);
 }
 @Override protected synchronized void onDraw(Canvas canvas){
  float center=getHeight()*.5f;
  float radius=Math.min(center,Math.min(dp(26),getPaddingLeft()));
  if(radius<=0)return;
  float start=getPaddingLeft(),end=getWidth()-getPaddingRight();
  float thumb=start+(end-start)*getProgress()/getMax();
  int restore=canvas.save();
  if(getLayoutDirection()==LAYOUT_DIRECTION_RTL)canvas.scale(-1,1,getWidth()*.5f,center);
  if(getProgress()<getMax()){
   paint.setColor(surface);
   canvas.drawRoundRect(start-radius,center-radius,end+radius,center+radius,radius,radius,paint);
  }
  paint.setColor(primary);
  canvas.drawRoundRect(start-radius,center-radius,thumb+radius,center+radius,radius,radius,paint);
  for(int i=0;i<4;i++){
   float x=start+(end-start)*i/3f;
   if(Math.abs(x-thumb)<radius+dp(4))continue;
   paint.setColor(x<thumb?onPrimary:muted);
   canvas.drawCircle(x,center,dp(3),paint);
  }
  paint.setColor(onPrimary);
  canvas.drawCircle(thumb,center,Math.max(0,radius-dp(4)),paint);
  paint.setColor(primary);
  canvas.drawCircle(thumb,center,dp(4),paint);
  if(isFocused()&&!isInTouchMode()){
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));
   canvas.drawCircle(thumb,center,radius-dp(8),paint);paint.setStyle(Paint.Style.FILL);
  }
  canvas.restoreToCount(restore);
 }
 @Override protected void onDetachedFromWindow(){motion.set(selected/3f);super.onDetachedFromWindow();}
}
