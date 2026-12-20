package cn.courselens;

import android.content.Context;
import android.graphics.Rect;
import android.view.*;
import android.widget.*;
import androidx.core.view.*;

/** One progress drives a surface and its scrim, including direct manipulation and IME offsets. */
class MotionOverlay extends FrameLayout {
 private View panel,shade;private boolean menu,closing,dragging,bottomOrigin;private float downX,downY,downProgress,imeOffset,imeTranslation,backStart=1;private int imeTop,panelPaddingBottom,safeTop;
 boolean imeAnimating,overlapsAnchor;private VelocityTracker velocity;private ViewTreeObserver.OnPreDrawListener pending;
 private MotionOverlay parentSurface;
 private float menuPivotX=Float.NaN,menuPivotY=Float.NaN;
 private final Motion.Profile profile;
 private Runnable dismiss=()->{};final Motion.Progress motion=new Motion.Progress(0f,this::renderMotion);
 MotionOverlay(Context context){super(context);profile=Motion.of(context);motion.themed(profile);setClickable(true);}
 void bindMotion(View panel,View shade,boolean menu,Runnable dismiss){
  this.panel=panel;this.shade=shade;this.menu=menu;this.dismiss=dismiss;panelPaddingBottom=panel.getPaddingBottom();
  if(Appearance.glass(getContext())){
   panel.setElevation((menu?14:10)*getResources().getDisplayMetrics().density);
   if(menu)shade.setBackgroundColor(Appearance.dark(getContext())?0x52000610:0x24132440);
  }
  ViewCompat.setOnApplyWindowInsetsListener(this,(v,insets)->{androidx.core.graphics.Insets ime=insets.getInsets(WindowInsetsCompat.Type.ime()),bars=Appearance.safeBars(insets);if(safeTop!=bars.top){safeTop=bars.top;requestLayout();}setPadding(bars.left,0,bars.right,menu?Math.max(ime.bottom,bars.bottom):ime.bottom);panel.setPadding(panel.getPaddingLeft(),panel.getPaddingTop(),panel.getPaddingRight(),panelPaddingBottom+(menu||ime.bottom>0?0:bars.bottom));return insets;});
  ViewCompat.setWindowInsetsAnimationCallback(this,new WindowInsetsAnimationCompat.Callback(WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE){
   @Override public void onPrepare(WindowInsetsAnimationCompat a){if((a.getTypeMask()&WindowInsetsCompat.Type.ime())==0)return;imeAnimating=true;imeTop=panel.getTop();}
   @Override public WindowInsetsAnimationCompat.BoundsCompat onStart(WindowInsetsAnimationCompat a,WindowInsetsAnimationCompat.BoundsCompat bounds){if((a.getTypeMask()&WindowInsetsCompat.Type.ime())!=0){imeOffset=imeTop-panel.getTop();imeTranslation=imeOffset;renderMotion(motion.value);}return bounds;}
   @Override public WindowInsetsCompat onProgress(WindowInsetsCompat insets,java.util.List<WindowInsetsAnimationCompat> running){for(WindowInsetsAnimationCompat a:running)if((a.getTypeMask()&WindowInsetsCompat.Type.ime())!=0){imeTranslation=imeOffset*(1-a.getInterpolatedFraction());renderMotion(motion.value);}return insets;}
   @Override public void onEnd(WindowInsetsAnimationCompat a){if((a.getTypeMask()&WindowInsetsCompat.Type.ime())==0)return;imeAnimating=false;imeOffset=imeTranslation=0;renderMotion(motion.value);}
  });renderMotion(0);
 }
 int safeTop(){return safeTop;}
 Rect anchorBounds(View anchor){
  int[] at=new int[2],origin=new int[2];anchor.getLocationOnScreen(at);getLocationOnScreen(origin);
  int x=at[0]-origin[0],y=at[1]-origin[1];return new Rect(x,y,x+anchor.getWidth(),y+anchor.getHeight());
 }
 void placeMenu(int width,int height,Rect anchor){
  FrameLayout.LayoutParams size=(FrameLayout.LayoutParams)panel.getLayoutParams();
  int gap=Math.round(12*getResources().getDisplayMetrics().density),topLimit=safeTop+gap,bottomLimit=Math.max(topLimit+1,height-gap);
  int available=width-getPaddingLeft()-getPaddingRight();size.width=Math.min(size.width,Math.max(1,available-gap*2));
  if(anchor==null)anchor=new Rect(width-gap,topLimit,width-gap,topLimit);
  int belowTop=Math.max(topLimit,anchor.bottom),aboveBottom=Math.min(bottomLimit,anchor.top);
  int below=Math.max(0,bottomLimit-belowTop),above=Math.max(0,aboveBottom-topLimit);
  panel.measure(MeasureSpec.makeMeasureSpec(size.width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
  int natural=panel.getMeasuredHeight();bottomOrigin=natural>below&&above>below;
  size.height=Math.max(1,Math.min(natural,bottomOrigin?above:below));
  size.topMargin=bottomOrigin?aboveBottom-size.height:Math.min(belowTop,bottomLimit-size.height);
  panel.setPivotY(bottomOrigin?size.height:0);size.gravity=Gravity.TOP|Gravity.LEFT;
  size.leftMargin=Math.max(gap,Math.min(anchor.right-getPaddingLeft()-size.width,available-size.width-gap));size.rightMargin=0;
  if(profile==Motion.Profile.GLASS){menuPivotX=Math.max(0,Math.min(size.width,anchor.exactCenterX()-getPaddingLeft()-size.leftMargin));menuPivotY=bottomOrigin?size.height:0;}
 }
 void placeMenuOverAnchor(int width,int height,Rect anchor){
  FrameLayout.LayoutParams size=(FrameLayout.LayoutParams)panel.getLayoutParams();int gap=Math.round(12*getResources().getDisplayMetrics().density),topLimit=safeTop+gap;
  int available=width-getPaddingLeft()-getPaddingRight();size.width=Math.min(size.width,Math.max(1,available-gap*2));
  panel.measure(MeasureSpec.makeMeasureSpec(size.width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));int bottom=Math.min(height,Math.max(topLimit+1,anchor.bottom+gap));
  size.gravity=Gravity.TOP|Gravity.LEFT;size.leftMargin=Math.max(gap,Math.min(anchor.left-gap-getPaddingLeft(),available-size.width-gap));size.rightMargin=0;size.height=Math.min(panel.getMeasuredHeight(),Math.max(1,bottom-topLimit));size.topMargin=bottom-size.height;
  bottomOrigin=true;menuPivotX=anchor.exactCenterX()-getPaddingLeft()-size.leftMargin;menuPivotY=anchor.exactCenterY()-size.topMargin;
 }
 void above(MotionOverlay parent){parentSurface=parent;renderMotion(motion.value);}
 private float distance(){return menu?getResources().getDisplayMetrics().density*(profile==Motion.Profile.PAPER?3:6):Math.max(1,panel.getHeight());}
 private float baseTranslation(){return (menu&&!bottomOrigin?-1:1)*distance()*(1-motion.value);}
 private void renderMotion(float progress){
  if(panel==null)return;
  panel.setTranslationY(baseTranslation()+imeTranslation);panel.setAlpha(menu?progress:1f);
  float remaining=1f-progress;
  float classicScale=profile==Motion.Profile.PAPER?1f:.96f+.04f*progress;
  panel.setScaleX(menu?(profile==Motion.Profile.GLASS?1f-.13f*remaining:classicScale):1f);
  panel.setScaleY(menu?(profile==Motion.Profile.GLASS?1f-.19f*remaining:classicScale):1f);
  shade.setAlpha(parentSurface!=null&&!parentSurface.menu?0:progress);
 }
 void showMotion(){
  removePending();closing=false;
  pending=()->{removePending();if(!closing&&isAttachedToWindow()){panel.setPivotX(Float.isNaN(menuPivotX)?panel.getWidth():menuPivotX);panel.setPivotY(Float.isNaN(menuPivotY)?(bottomOrigin?panel.getHeight():0):menuPivotY);motion.to(1,menu?Motion.MENU_IN:Motion.SHEET_IN,profile==Motion.Profile.GLASS&&!menu,()->{});}return true;};getViewTreeObserver().addOnPreDrawListener(pending);requestApplyInsets();
 }
 void hideMotion(boolean animate,Runnable end){closing=true;removePending();if(animate&&isAttachedToWindow())motion.to(0,menu?Motion.MENU_OUT:Motion.SHEET_OUT,false,end);else{motion.set(0);end.run();}}
 void cancelMotion(){removePending();motion.stop();recycleVelocity();parentSurface=null;}
 void beginBack(){removePending();backStart=motion.value;motion.stop();}
 void backProgress(float progress){removePending();motion.set(backStart*(1-progress));}
 void cancelBack(){closing=false;motion.to(1,menu?Motion.MENU_IN:Motion.SHEET_IN,true,()->{});}
 private void removePending(){if(pending!=null){if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnPreDrawListener(pending);pending=null;}}
 @Override protected void onLayout(boolean changed,int l,int t,int r,int b){super.onLayout(changed,l,t,r,b);
  // A backdrop has no touch controls that could collide with a cutout.
  if(shade!=null)shade.layout(0,0,r-l,b-t);
  renderMotion(motion.value);}
 private boolean scrollingAt(View view,float x,float y){
  if(view instanceof EditText)return true;
  if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=group.getChildCount()-1;i>=0;i--){View child=group.getChildAt(i);if(child.getVisibility()!=VISIBLE)continue;float cx=x+view.getScrollX()-child.getX(),cy=y+view.getScrollY()-child.getY();if(cx>=0&&cy>=0&&cx<child.getWidth()&&cy<child.getHeight()&&scrollingAt(child,cx,cy))return true;}}
  return view.canScrollVertically(-1);
 }
 private boolean canDrag;
 @Override public boolean dispatchTouchEvent(MotionEvent event){return closing||super.dispatchTouchEvent(event);}
 @Override public boolean onInterceptTouchEvent(MotionEvent event){
  if(menu||closing)return super.onInterceptTouchEvent(event);
  if(event.getActionMasked()==MotionEvent.ACTION_DOWN){recycleVelocity();velocity=VelocityTracker.obtain();velocity.addMovement(event);downX=event.getX();downY=event.getY();downProgress=motion.value;dragging=false;Rect rect=new Rect();panel.getHitRect(rect);canDrag=rect.contains((int)downX,(int)downY)&&!scrollingAt(panel,downX-panel.getX(),downY-panel.getY());}
  else if(event.getActionMasked()==MotionEvent.ACTION_MOVE&&canDrag){if(velocity!=null)velocity.addMovement(event);float dy=event.getY()-downY;if(Math.abs(dy)>ViewConfiguration.get(getContext()).getScaledTouchSlop()&&Math.abs(dy)>Math.abs(event.getX()-downX)&&(dy>0||motion.value<1)){motion.stop();downProgress=motion.value;dragging=true;getParent().requestDisallowInterceptTouchEvent(true);return true;}}
  else if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL)recycleVelocity();
  return super.onInterceptTouchEvent(event);
 }
 @Override public boolean onTouchEvent(MotionEvent event){
  if(!dragging)return super.onTouchEvent(event);if(velocity!=null)velocity.addMovement(event);
  if(event.getActionMasked()==MotionEvent.ACTION_MOVE)motion.set(downProgress-(event.getY()-downY)/distance());
  else if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL){float speed=0;if(velocity!=null){velocity.computeCurrentVelocity(1000);speed=velocity.getYVelocity();}boolean close=event.getActionMasked()==MotionEvent.ACTION_UP&&(speed>ViewConfiguration.get(getContext()).getScaledMinimumFlingVelocity()*6||motion.value<.65f&&speed>=0);dragging=false;recycleVelocity();if(close)dismiss.run();if(!closing)cancelBack();}return true;
 }
 private void recycleVelocity(){if(velocity!=null){velocity.recycle();velocity=null;}}
 @Override protected void onDetachedFromWindow(){cancelMotion();super.onDetachedFromWindow();}
}
