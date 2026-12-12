package cn.courselens;

import android.animation.*;
import android.content.Context;
import android.view.View;
import android.view.animation.PathInterpolator;
import java.util.function.Consumer;

/** Shared timings and a cancellable scalar: cancelling never commits an obsolete destination. */
final class Motion {
 static final int PRESS=120,MENU_IN=220,MENU_OUT=180,DIALOG_IN=260,DIALOG_OUT=200,SHEET_IN=340,SHEET_OUT=280,PAGE_IN=220,PAGE_OUT=180,EXPAND=260,COLLAPSE=220;
 static final PathInterpolator ENTER=new PathInterpolator(.2f,0f,0f,1f),EXIT=new PathInterpolator(.4f,0f,1f,1f);
 private Motion(){}
 // The timings are based on Classic. A gesture always tracks the finger directly.
 enum Profile {
  CLASSIC(1f,ENTER,EXIT,.08f,12),
  GLASS(1.08f,new PathInterpolator(.18f,.75f,.19f,1f),new PathInterpolator(.32f,0,.7f,.45f),.15f,18),
  PAPER(.82f,new PathInterpolator(.24f,.1f,.28f,1f),new PathInterpolator(.34f,0,.72f,.65f),.025f,4),
  STILL(0,ENTER,EXIT,0,0);
  final float pace,depth;
  final PathInterpolator enter,exit;
  final int drawerOffset;
  Profile(float pace,PathInterpolator enter,PathInterpolator exit,float depth,int drawerOffset){
   this.pace=pace;this.enter=enter;this.exit=exit;this.depth=depth;this.drawerOffset=drawerOffset;
  }
  boolean enabled(){return this!=STILL&&ValueAnimator.areAnimatorsEnabled();}
  int ms(int base){return enabled()?Math.round(base*pace):0;}
  int dialog(){
   if(!enabled())return 0;
   return this==GLASS?R.style.GlassDialogMotion:this==PAPER?R.style.PaperDialogMotion:R.style.CenterPopupMotion;
  }
  android.transition.Transition resize(boolean open){
   return new android.transition.TransitionSet().addTransition(new android.transition.ChangeBounds())
    .addTransition(new android.transition.Fade()).setDuration(ms(open?EXPAND:COLLAPSE)).setInterpolator(enter);
  }
 }
 static Profile of(Context context){
  if(Appearance.reduced(context))return Profile.STILL;
  return switch(Appearance.pageStyle(context)){
   case PAPER -> Profile.PAPER;
   case LIQUID_GLASS -> Profile.GLASS;
   case CLASSIC -> Profile.CLASSIC;
  };
 }
 static void press(View view){press(view,of(view.getContext()));}
 static void press(View view,Profile profile){
  StateListAnimator states=new StateListAnimator();
  ObjectAnimator down,up;
  if(profile==Profile.GLASS){
   down=scale(view,.97f);up=scale(view,1f);
  }else{
   down=ObjectAnimator.ofFloat(view,View.ALPHA,profile==Profile.PAPER?.80f:.72f);
   up=ObjectAnimator.ofFloat(view,View.ALPHA,1f);
  }
  down.setDuration(profile.ms(75));up.setDuration(profile.ms(profile==Profile.GLASS?165:PRESS));
  down.setInterpolator(profile.enter);up.setInterpolator(profile.enter);
  states.addState(new int[]{android.R.attr.state_pressed,android.R.attr.state_enabled},down);
  states.addState(new int[]{},up);view.setStateListAnimator(states);
 }
 private static ObjectAnimator scale(View view,float value){
  return ObjectAnimator.ofPropertyValuesHolder(view,PropertyValuesHolder.ofFloat(View.SCALE_X,value),PropertyValuesHolder.ofFloat(View.SCALE_Y,value));
 }
 static final class Progress {
  float value;private ValueAnimator animator;private final Consumer<Float> render;
  Progress(float initial,Consumer<Float> render){value=initial;this.render=render;}
  boolean running(){return animator!=null;}
  void stop(){if(animator!=null){ValueAnimator old=animator;animator=null;old.removeAllListeners();old.removeAllUpdateListeners();old.cancel();}}
  void set(float next){stop();draw(next);}
  private void draw(float next){value=Math.max(0f,Math.min(1f,next));render.accept(value);}
  private Profile profile=Profile.CLASSIC;
  Progress themed(Profile next){profile=next;return this;}
  void to(float target,int duration,boolean spring,Runnable end){
   duration=profile.ms(duration);
   stop();if(duration==0||Math.abs(target-value)<.0001f){draw(target);end.run();return;}
   animator=ValueAnimator.ofFloat(value,target);ValueAnimator current=animator;
   current.setDuration(Math.max(1,Math.round(duration*Math.max(.18f,Math.abs(target-value)))));
   // Critically damped spring response; normalized so it lands exactly, without overshoot.
   current.setInterpolator(spring&&profile!=Profile.PAPER?t->{double x=8*t;return (float)((1-(1+x)*Math.exp(-x))/(1-9*Math.exp(-8)));}:target>value?profile.enter:profile.exit);
   current.addUpdateListener(a->draw((float)a.getAnimatedValue()));
   current.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){if(animator!=current)return;animator=null;draw(target);end.run();}});current.start();
  }
 }
}
