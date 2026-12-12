package cn.courselens;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import androidx.annotation.RequiresApi;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** A floating dock that samples the part of the live page directly behind it. */
@android.annotation.SuppressLint("ViewConstructor")
final class GlassBackdrop extends FrameLayout {
 private final View stage;
 private final AppNavigation navigation;
 private final IntConsumer setOverlap;
 private final int surface;
 private boolean optical;
 private Optics optics;

 GlassBackdrop(Context context,View stage,AppNavigation navigation,int surface,IntConsumer setOverlap){
  super(context);
  this.stage=stage;
  this.navigation=navigation;
  this.setOverlap=setOverlap;
  this.surface=surface;
  setBackgroundColor(surface);
  addView(stage,new LayoutParams(-1,-1));
  addView(navigation,new LayoutParams(-1,-2,Gravity.BOTTOM));
 }

 @Override protected void onAttachedToWindow(){
  super.onAttachedToWindow();
  optical=Build.VERSION.SDK_INT>=33&&isHardwareAccelerated();
  if(optical)navigation.useBackdrop(this::invalidate);
 }

 @Override protected void onDetachedFromWindow(){
  if(optical)navigation.useBackdrop(null);
  optical=false;
  if(Build.VERSION.SDK_INT>=33&&optics!=null){
   optics.release();
   optics=null;
  }
  super.onDetachedFromWindow();
 }

 @Override protected void onMeasure(int widthSpec,int heightSpec){
  int width=MeasureSpec.getSize(widthSpec),height=MeasureSpec.getSize(heightSpec);
  int navHeight=0,systemInset=0;
  if(navigation.getVisibility()!=GONE){
   measureChildWithMargins(navigation,widthSpec,0,heightSpec,0);
   navHeight=navigation.getMeasuredHeight();
   systemInset=Math.min(navHeight,navigation.getPaddingBottom());
  }
  setOverlap.accept(navHeight-systemInset);
  stage.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),
   MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
  setMeasuredDimension(width,height);
 }

 @Override protected boolean drawChild(Canvas canvas,View child,long time){
  if(Build.VERSION.SDK_INT>=33&&optical&&child==navigation){
   View track=navigation.trackView(),lens=navigation.lensView();
   if(track.getWidth()>0&&track.getHeight()>0){
    int x=navigation.getLeft()+track.getLeft(),y=navigation.getTop()+track.getTop();
    if(canvas.isHardwareAccelerated()){
     try{
      if(optics==null)optics=new Optics(surface,getResources().getDisplayMetrics().density,Appearance.dark(getContext()));
      optics.draw(canvas,x,y,track,lens,strip->super.drawChild(strip,stage,time));
     }catch(RuntimeException unsupported){
      // Some GPU drivers cannot compile a RuntimeShader even when the API is present.
      if(optics!=null)optics.release();
      optics=null;
      optical=false;
      navigation.useBackdrop(null);
     }
    }else{
     // A software screenshot of a hardware-backed window still shows both materials.
     navigation.drawFallback(canvas,x,y);
    }
   }
  }
  return super.drawChild(canvas,child,time);
 }

 @RequiresApi(33)
 private static final class Optics {
  private static final String SOURCE="""
   uniform shader page;
   uniform float2 dock;
   uniform float4 lens;
   uniform float density;
   uniform float dark;
   uniform half3 air;

   float roundedDistance(float2 p,float2 size,float radius) {
     float2 q=abs(p)-size+radius;
     return length(max(q,0.0))+min(max(q.x,q.y),0.0)-radius;
   }

   half4 main(float2 p) {
     float2 fromDock=p-dock-floor(20.0*density+0.5);
     float rim=roundedDistance(fromDock,dock,min(dock.x,dock.y));
     if(rim>1.0)return half4(0.0);

     half3 color=mix(page.eval(p).rgb,air,0.62);
     float2 fromLens=p-lens.xy;
     float radius=min(lens.z,lens.w);
     float lensRim=roundedDistance(fromLens,lens.zw,radius);
     if(lensRim<1.0) {
       float edge=1.0-smoothstep(-12.0*density,0.0,lensRim);
       float2 inner=max(lens.zw-radius,0.0);
       float2 normal=normalize(fromLens-clamp(fromLens,-inner,inner)+float2(0.0001));
       float2 bend=normal*(16.0*density*edge*edge);
       float2 sampleAt=lens.xy+0.86*fromLens-bend;
       half3 refracted=half3(page.eval(sampleAt-0.06*bend).r,page.eval(sampleAt).g,page.eval(sampleAt+0.06*bend).b);
       half3 tone=dark>0.5?half3(0.35):half3(0.85);
       refracted=mix(refracted,tone,0.54);
       float gloss=(1.0-smoothstep(0.0,1.7*density,abs(lensRim+0.8*density)))*(0.26-0.20*normal.y);
       refracted=mix(refracted,half3(1.0),gloss);
       color=mix(color,refracted,1.0-smoothstep(-0.65,0.65,lensRim));
     }

     float rimLight=(1.0-smoothstep(0.0,1.4*density,abs(rim+0.6*density)))*(fromDock.y<0.0?0.54:0.19);
     color=mix(color,half3(1.0),rimLight);
     // Keep dark or light captions legible even when high contrast content scrolls below.
     float luminance=dot(color,half3(0.213,0.715,0.072));
     color=clamp(color+(dark>0.5?min(0.0,0.30-luminance):max(0.0,0.78-luminance)),0.0,1.0);
     float coverage=1.0-smoothstep(-0.65,0.65,rim);
     return half4(color*coverage,coverage);
   }
   """;

  private final RenderNode strip=new RenderNode("Dock content");
  private final RuntimeShader shader=new RuntimeShader(SOURCE);
  private final int surface,apron;
  private float lastCenterX=Float.NaN,lastCenterY,lastLensWidth,lastLensHeight;
  private int lastWidth,lastHeight;

  Optics(int surface,float density,boolean dark){
   this.surface=surface;
   apron=Math.round(20*density);
   shader.setFloatUniform("density",density);
   shader.setFloatUniform("dark",dark?1f:0f);
   shader.setFloatUniform("air",Color.red(surface)/255f,Color.green(surface)/255f,Color.blue(surface)/255f);
  }

  void release(){strip.discardDisplayList();}

  void draw(Canvas canvas,int x,int y,View track,View lens,Consumer<Canvas> recordPage){
   int width=track.getWidth(),height=track.getHeight();
   float cx=apron+lens.getX()+lens.getWidth()*.5f,cy=apron+lens.getY()+lens.getHeight()*.5f;
   float lensWidth=lens.getWidth()*lens.getScaleX()*.5f,lensHeight=lens.getHeight()*lens.getScaleY()*.5f;
   int recordingWidth=width+2*apron,recordingHeight=height+2*apron;
   if(width!=lastWidth||height!=lastHeight||cx!=lastCenterX||cy!=lastCenterY||lensWidth!=lastLensWidth||lensHeight!=lastLensHeight){
    shader.setFloatUniform("dock",width*.5f,height*.5f);
    shader.setFloatUniform("lens",cx,cy,lensWidth,lensHeight);
    strip.setPosition(0,0,recordingWidth,recordingHeight);
    strip.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader,"page"));
    lastWidth=width;
    lastHeight=height;
    lastCenterX=cx;
    lastCenterY=cy;
    lastLensWidth=lensWidth;
    lastLensHeight=lensHeight;
   }
   Canvas source=strip.beginRecording(recordingWidth,recordingHeight);
   try{
    source.drawColor(surface);
    source.translate(apron-x,apron-y);
    recordPage.accept(source);
   }finally{
    strip.endRecording();
   }
   int save=canvas.save();
   try{
    canvas.translate(x-apron,y-apron);
    canvas.drawRenderNode(strip);
   }finally{
    canvas.restoreToCount(save);
   }
  }
 }
}
