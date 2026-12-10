package cn.courselens;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** Small timetable illustration for comparing styles in Appearance settings. */
@android.annotation.SuppressLint("ViewConstructor")
final class PageStylePreview extends View {
 private static final int WIDTH=148,HEIGHT=96;
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final boolean dark,glass,paper;
 private final int accent;
 private final LinearGradient air;

 PageStylePreview(Context context,Appearance.PageStyle style){
  super(context);
  dark=Appearance.dark(context);
  glass=style==Appearance.PageStyle.LIQUID_GLASS;
  paper=style==Appearance.PageStyle.PAPER;
  accent=Appearance.ACCENT_SWATCHES[Appearance.accent(context)];
  air=new LinearGradient(0,0,WIDTH,HEIGHT,dark?0xff202833:0xffe4ecf4,
   dark?0xff182923:0xffe3f0ea,Shader.TileMode.CLAMP);
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
 }

 @Override protected void onDraw(Canvas canvas){
  super.onDraw(canvas);
  float scale=Math.min(getWidth()/(float)WIDTH,getHeight()/(float)HEIGHT);
  canvas.save();
  canvas.translate((getWidth()-WIDTH*scale)/2,(getHeight()-HEIGHT*scale)/2);
  canvas.scale(scale,scale);
  if(paper){
   drawPaper(canvas);
   canvas.restore();
   return;
  }
  int card=glass?(dark?0xff25272f:0xfffefeff):(dark?0xff202428:0xffffffff);
  int ink=dark?0xfff1f2f6:0xff111114;
  int muted=dark?0xffbec0c9:0xff63636a;
  int line=dark?0xff3c4049:0xffe5e7eb;
  paint.setColor(dark?0xff121416:0xfff3f4f5);
  if(glass)paint.setShader(air);
  canvas.drawRoundRect(0,0,WIDTH,HEIGHT,9,9,paint);
  paint.setShader(null);

  pill(canvas,9,10,glass?44:39,15,2,ink);
  pill(canvas,9,19,28,21,1,muted);
  pill(canvas,108,7,123,22,7,card);
  pill(canvas,125,7,140,22,7,card);
  pill(canvas,113,13,118,15,1,muted);
  pill(canvas,130,13,135,15,1,ink);

  pill(canvas,8,27,140,glass?87:77,glass?8:3,card);
  for(int i=1;i<5;i++)pill(canvas,10+26*i,29,11+26*i,glass?86:75,0,line);
  for(int i=0;i<3;i++)pill(canvas,9,37+14*i,139,38+14*i,0,line);
  int first=glass?(dark?0xff485562:0xffdce7ef):accent;
  int second=glass?(dark?0xff49464d:0xffeee7df):(dark?0xff315475:0xffa5c9ed);
  pill(canvas,13,40,33,65,3,first);
  pill(canvas,39,55,59,74,3,second);
  pill(canvas,92,42,112,58,3,first);
  pill(canvas,118,67,136,82,3,second);

  if(glass){
   pill(canvas,26,76,122,93,9,dark?0xde22252e:0xdeffffff);
   pill(canvas,28,77,53,92,8,dark?0xff454953:0xffe4e8ed);
  }else{
   pill(canvas,1,79,147,95,7,card);
  }
  for(int i=0;i<4;i++){
   int x=glass?38+23*i:23+34*i;
   pill(canvas,x,glass?82:84,x+5,glass?87:89,2,i==0?ink:muted);
  }
  canvas.restore();
 }

 private void drawPaper(Canvas canvas){
  int ink=dark?0xfff6f1e8:0xff141413,muted=dark?0xffc4bdb2:0xff5e5d59;
  int line=dark?0xff494238:0xffe6e3da,card=dark?0xff292620:0xffffffff;
  pill(canvas,0,0,WIDTH,HEIGHT,9,dark?0xff211f1b:0xfffaf9f5);
  paint.setTypeface(getResources().getFont(R.font.noto_serif_sc));
  paint.setTextSize(17);paint.setColor(ink);canvas.drawText("周课表",9,22,paint);
  pill(canvas,110,11,127,24,6,line);
  for(int i=0;i<4;i++){
   int x=13+25*i;
   pill(canvas,x,32,x+8,35,1,muted);
   pill(canvas,x,41,x+19,65-3*i,3,card);
   pill(canvas,x+2,45,x+15,47,1,ink);
  }
  pill(canvas,8,75,140,76,0,line);
  for(int i=0;i<4;i++)pill(canvas,21+34*i,84,27+34*i,90,2,i==0?ink:muted);
 }

 private void pill(Canvas canvas,float left,float top,float right,float bottom,float radius,int color){
  paint.setColor(color);
  canvas.drawRoundRect(left,top,right,bottom,radius,radius,paint);
 }
}
