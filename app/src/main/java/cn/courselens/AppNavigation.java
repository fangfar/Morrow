package cn.courselens;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;

@android.annotation.SuppressLint("ViewConstructor")
final class AppNavigation extends LinearLayout {
 private static final String[] LABELS={"课表","任务","快递","AI"};
 private static final String[] TAGS={"nav-timetable","nav-tasks","nav-parcels","nav-ai"};
 private static final int[] OUTLINED={R.drawable.ic_calendar,R.drawable.ic_tasks,R.drawable.ic_parcel,R.drawable.ic_chat_outline};
 private static final int[] FILLED={R.drawable.ic_calendar_filled,R.drawable.ic_tasks_filled,R.drawable.ic_parcel_filled,R.drawable.ic_chat};
 private static final OvershootInterpolator LENS_TRAVEL=new OvershootInterpolator(1.0f);
 private static final int LENS_DURATION=300;

 private final ImageButton[] tabs=new ImageButton[LABELS.length];
 private final int ink,glassMuted;
 private final boolean paper;
 private final Motion.Profile profile;
 private final android.graphics.Paint indicator=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
 private int muted;
 private final FrameLayout track;
 private final View lens;
 private final TextView[] captions;
 private final GradientDrawable trackMaterial,lensMaterial;
 private final Motion.Progress lensProgress=new Motion.Progress(1f,this::renderLens);
 private int selected=-1;
 private float lensStart,lensPosition,startStretch,lensStretch;
 private Runnable redrawBackdrop;

 AppNavigation(Context context,int surface,int ink,int muted,int selected,IntConsumer onSelected){
  super(context);
  this.ink=ink;
  profile=Motion.of(context);
  lensProgress.themed(profile);
  indicator.setColor(ink);
  paper=Appearance.pageStyle(context)==Appearance.PageStyle.PAPER;
  setTag("bottom-navigation");
  setOrientation(VERTICAL);
  LinearLayout items=new LinearLayout(context);
  if(Appearance.glass(context)){
   track=new FrameLayout(context);
   track.setTag("navigation-glass-track");
   boolean dark=Appearance.dark(context);
   glassMuted=dark?0xffcbd0da:0xff4e4e56;
   trackMaterial=material(dark?0xd926272c:0xe6fdfdff,dark?0x37ffffff:0xebffffff);
   lensMaterial=material(dark?0xe05e6068:0xd9dfe1e7,dark?0x5cffffff:0xffffffff);
   track.setBackground(trackMaterial);
   LayoutParams trackSize=new LayoutParams(-1,-2);
   trackSize.gravity=Gravity.CENTER_HORIZONTAL;
   trackSize.setMargins(dp(16),dp(4),dp(16),dp(8));
   addView(track,trackSize);
   lens=new View(context);
   lens.setTag("navigation-lens");
   lens.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
   lens.setBackground(lensMaterial);
   track.addView(lens,new FrameLayout.LayoutParams(dp(68),dp(44),Gravity.START|Gravity.CENTER_VERTICAL));
   items.setPadding(dp(4),dp(4),dp(4),dp(4));
   track.addView(items,new FrameLayout.LayoutParams(-1,-2));
   captions=new TextView[LABELS.length];
  }else{
   track=null;
   lens=null;
   captions=null;
   glassMuted=0;
   trackMaterial=null;
   lensMaterial=null;
   setBackgroundColor(surface);
   if(paper){
    View rule=new View(context);rule.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    rule.setBackgroundColor(Appearance.dark(context)?0xff494238:0xffe6e3da);
    addView(rule,new LayoutParams(-1,Math.max(1,dp(1))));
   }
   items.setPadding(dp(16),dp(4),dp(16),dp(4));
   addView(items,new LayoutParams(-1,-2));
  }

  for(int i=0;i<tabs.length;i++){
   int index=i;
   ImageButton tab=new ImageButton(context);
   tab.setTag(TAGS[i]);
   tab.setContentDescription(LABELS[i]);
   tab.setTooltipText(LABELS[i]);
   tab.setMinimumHeight(dp(48));
   tab.setScaleType(ImageView.ScaleType.CENTER);
   tab.setBackground(null);
   Motion.press(tab,profile);
   tab.setOnClickListener(v->onSelected.accept(index));
   tabs[i]=tab;
   if(track==null){
    tab.setPadding(dp(8),dp(10),dp(8),dp(10));
    LayoutParams size=new LayoutParams(0,-2,1);
    size.setMargins(dp(4),0,dp(4),0);
    items.addView(tab,size);
   }else{
    TextView caption=new TextView(context);
    caption.setText(LABELS[i]);
    caption.setTextSize(12);
    caption.setIncludeFontPadding(false);
    caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    captions[i]=caption;
    tab.setPadding(0,0,0,caption.getLineHeight()+dp(3));
    FrameLayout segment=new FrameLayout(context);
    segment.addView(tab,new FrameLayout.LayoutParams(-1,-1));
    FrameLayout.LayoutParams labelSize=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);
    labelSize.bottomMargin=dp(3);
    segment.addView(caption,labelSize);
    LayoutParams segmentSize=new LayoutParams(0,Math.max(dp(48),dp(30)+caption.getLineHeight()),1);
    items.addView(segment,segmentSize);
    lens.getLayoutParams().height=segmentSize.height;
   }
  }
  select(selected,muted);
 }

 private GradientDrawable material(int fill,int rim){
  GradientDrawable capsule=new GradientDrawable();
  capsule.setColor(fill);
  capsule.setCornerRadius(dp(80));
  capsule.setStroke(Math.max(1,dp(1)),rim);
  return capsule;
 }

 private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
 static int icon(int index,boolean selected){return (selected?FILLED:OUTLINED)[index];}

 FrameLayout trackView(){return track;}
 View lensView(){return lens;}

 void useBackdrop(Runnable redraw){
  track.setBackground(redraw==null?trackMaterial:null);
  lens.setBackground(redraw==null?lensMaterial:null);
  redrawBackdrop=redraw;
  if(redraw!=null)redraw.run();
 }

 void drawFallback(android.graphics.Canvas canvas,int x,int y){
  trackMaterial.setBounds(x,y,x+track.getWidth(),y+track.getHeight());
  trackMaterial.draw(canvas);
  float cx=x+lens.getX()+lens.getWidth()*.5f;
  float cy=y+lens.getY()+lens.getHeight()*.5f;
  float halfWidth=lens.getWidth()*lens.getScaleX()*.5f;
  float halfHeight=lens.getHeight()*lens.getScaleY()*.5f;
  lensMaterial.setBounds(Math.round(cx-halfWidth),Math.round(cy-halfHeight),Math.round(cx+halfWidth),Math.round(cy+halfHeight));
  lensMaterial.draw(canvas);
 }

 void select(int selected){select(selected,muted);}
 void select(int selected,int muted){
  if(this.selected==selected&&this.muted==muted)return;
  this.muted=muted;
  int previous=this.selected;
  this.selected=selected;
  for(int i=0;i<tabs.length;i++){
   boolean active=i==selected;
   ImageButton tab=tabs[i];
   int tint=active?ink:(track==null?muted:glassMuted);
   tab.setSelected(active);
   tab.setImageResource(icon(i,active&&!paper));
   tab.setImageTintList(ColorStateList.valueOf(tint));
   if(captions!=null){
    captions[i].setTypeface(null,active?Typeface.BOLD:Typeface.NORMAL);
    captions[i].setTextColor(tint);
   }
  }
  if(selected==previous)return;
  lensStart=lensPosition;
  startStretch=lensStretch;
  if(previous>=0&&isLaidOut()&&isShown()){
   lensProgress.set(0f);
   lensProgress.to(1f,track==null?185:LENS_DURATION,false,()->{});
  }else lensProgress.set(1f);
 }

 private View segment(int index){return (View)tabs[index].getParent();}
 private float center(int index){
  View segment=segment(index);
  return ((View)segment.getParent()).getLeft()+segment.getLeft()+segment.getWidth()*.5f;
 }

 @Override protected void dispatchDraw(android.graphics.Canvas canvas){
  super.dispatchDraw(canvas);
  if(track!=null||selected<0)return;
  float x=((View)tabs[0].getParent()).getLeft()+tabs[0].getLeft()+tabs[0].getWidth()*.5f
    +lensPosition*(tabs[1].getLeft()-tabs[0].getLeft());
  float y=paper?dp(1):getHeight()-getPaddingBottom()-dp(4);
  float half=dp(paper?14:4),radius=Math.max(1,dp(1));
  canvas.drawRoundRect(x-half,y-radius,x+half,y+radius,radius,radius,indicator);
 }
 private void renderLens(float progress){
  if(track==null){
   lensPosition=lensStart+(selected-lensStart)*progress;
   invalidate();return;
  }
  lensPosition=lensStart+(selected-lensStart)*LENS_TRAVEL.getInterpolation(progress);
  int left=Math.max(0,Math.min(tabs.length-2,(int)Math.floor(lensPosition)));
  float offset=lensPosition-left;
  float center=center(left)+(center(left+1)-center(left))*offset;
  // The lens stretches while it travels and settles at the exact center of its tab.
  lensStretch=(1f-progress)*startStretch+.22f*(float)Math.sin(Math.PI*progress);
  lensStretch=Math.min(.30f,lensStretch);
  float fraction=Math.max(0f,Math.min(1f,offset));
  float segmentWidth=segment(left).getWidth()+(segment(left+1).getWidth()-segment(left).getWidth())*fraction;
  float scale=segmentWidth/Math.max(1f,lens.getWidth())*(1f+lensStretch);
  scale=Math.max(.35f,scale);
  float halfWidth=Math.min(track.getWidth()*.5f,lens.getWidth()*scale*.5f+dp(4));
  center=Math.max(halfWidth,Math.min(track.getWidth()-halfWidth,center));
  lens.setTranslationX(center-lens.getLeft()-lens.getWidth()*.5f);
  lens.setScaleX(scale);
  lens.setScaleY(1f-lensStretch*.45f);
  if(redrawBackdrop!=null)redrawBackdrop.run();
 }

 @Override protected void onMeasure(int width,int height){
  if(track!=null){
   LayoutParams size=(LayoutParams)track.getLayoutParams();
   int available=MeasureSpec.getMode(width)==MeasureSpec.UNSPECIFIED?dp(464):MeasureSpec.getSize(width)-getPaddingLeft()-getPaddingRight();
   int margin=Math.min(dp(16),Math.max(0,(available-tabs.length*dp(48)-dp(8))/2));
   size.leftMargin=margin;
   size.rightMargin=margin;
   size.width=Math.min(dp(432),Math.max(0,available-2*margin));
   // One cell at rest. The shader, fallback and touch area use the same bounds.
   lens.getLayoutParams().width=Math.max(1,Math.round((size.width-2*dp(4))/(float)tabs.length));
  }
  super.onMeasure(width,height);
 }

 @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
  super.onLayout(changed,left,top,right,bottom);
  if(track!=null)renderLens(lensProgress.value);
 }

 @Override protected void onDetachedFromWindow(){
  lensProgress.set(1f);
  super.onDetachedFromWindow();
 }
}
