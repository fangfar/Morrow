package cn.courselens;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;
import android.graphics.Color;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** App-wide display mode, accent and page style preferences. */
final class Appearance {
 static final String PREFS="appSettings",KEY="themeMode";
 static final int SYSTEM=0,LIGHT=1,DARK=2;
 private static final String PAGE_STYLE_KEY="pageStyle";

 enum PageStyle {
  CLASSIC("classic","经典"), LIQUID_GLASS("liquid-glass","液态玻璃"), PAPER("paper","暖纸");

  final String id,label;

  PageStyle(String id,String label){this.id=id;this.label=label;}
 }

 static PageStyle pageStyle(Context context){
  try{
   String id=context.getSharedPreferences(PREFS,0).getString(PAGE_STYLE_KEY,null);
   for(PageStyle style:PageStyle.values())if(style.id.equals(id))return style;
  }catch(ClassCastException ignored){}
  return PageStyle.CLASSIC;
 }

 static void pageStyle(Context context,PageStyle style){
  context.getSharedPreferences(PREFS,0).edit().putString(PAGE_STYLE_KEY,style.id).apply();
 }

 static boolean reduced(Context context){
  try{return context.getSharedPreferences(PREFS,0).getBoolean("reduceMotion",false);}
  catch(ClassCastException ignored){return false;}
 }
 static void reduced(Context context,boolean value){
  context.getSharedPreferences(PREFS,0).edit().putBoolean("reduceMotion",value).apply();
 }

 static boolean glass(Context context){return pageStyle(context)==PageStyle.LIQUID_GLASS;}

 static final String[] ACCENT_NAMES={"蓝色","青色","绿色","青柠绿","黄色","橙色","粉色","洋红色","紫色","黑色"};
 static int swatch(Context context,int index){
  android.content.res.TypedArray colors=context.obtainStyledAttributes(ACCENT_STYLES[index],new int[]{R.attr.appAccent});
  try{return colors.getColor(0,context.getColor(R.color.app_primary));}finally{colors.recycle();}
 }
 static final int[] ACCENT_STYLES={R.style.AccentBlue,R.style.AccentCyan,R.style.AccentGreen,R.style.AccentLime,R.style.AccentYellow,R.style.AccentOrange,R.style.AccentPink,R.style.AccentMagenta,R.style.AccentPurple,R.style.AccentBlack};
 static int accent(Context context){try{int value=context.getSharedPreferences(PREFS,0).getInt("accentColor",6);return value>=0&&value<ACCENT_NAMES.length?value:6;}catch(RuntimeException e){return 6;}}
 static void accent(Context context,int value){context.getSharedPreferences(PREFS,0).edit().putInt("accentColor",value>=0&&value<ACCENT_NAMES.length?value:6).apply();}
 static int accentStyle(Context context){return ACCENT_STYLES[accent(context)];}
 static int themeColor(Context context,int attribute){android.util.TypedValue value=new android.util.TypedValue();if(!context.getTheme().resolveAttribute(attribute,value,true))throw new IllegalStateException("Missing app palette");return value.data;}

 private Appearance(){}

 static int mode(Context context){
  try{int value=context.getSharedPreferences(PREFS,0).getInt(KEY,SYSTEM);return value==LIGHT||value==DARK?value:SYSTEM;}
  catch(RuntimeException e){return SYSTEM;}
 }

 static void mode(Context context,int value){
  context.getSharedPreferences(PREFS,0).edit().putInt(KEY,value==LIGHT||value==DARK?value:SYSTEM).apply();
 }

 static boolean dark(Context context){
  int mode=mode(context);
  if(mode==DARK)return true;
  if(mode==LIGHT)return false;
  return (context.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
 }

 static String label(Context context){
  int mode=mode(context);
  if(mode==DARK)return "深色";
  if(mode==LIGHT)return "浅色";
  return dark(context)?"跟随系统 · 当前深色":"跟随系统 · 当前浅色";
 }

 static Context wrap(Context base){
  int mode=mode(base);
  Configuration configuration=new Configuration(base.getResources().getConfiguration());
  int width=configuration.screenWidthDp;
  boolean phone=configuration.orientation==Configuration.ORIENTATION_PORTRAIT&&configuration.smallestScreenWidthDp<600&&width>=360&&width<600;
  if(mode==SYSTEM&&(!phone||width==400))return base;
  if(phone&&width!=400){
   // Keep phone pages at the same proportions without changing system or widget resources.
   float ratio=width/400f;
   configuration.densityDpi=Math.round(configuration.densityDpi*ratio);
   configuration.screenWidthDp=400;configuration.screenHeightDp=Math.round(configuration.screenHeightDp/ratio);
   configuration.smallestScreenWidthDp=Math.round(configuration.smallestScreenWidthDp/ratio);
  }
  if(mode!=SYSTEM){int night=mode==DARK?Configuration.UI_MODE_NIGHT_YES:Configuration.UI_MODE_NIGHT_NO;configuration.uiMode=(configuration.uiMode&~Configuration.UI_MODE_NIGHT_MASK)|night;}
  return base.createConfigurationContext(configuration);
 }

 /** The background runs behind the system icons. Only the controls need safe margins. */
 static Insets safeBars(WindowInsetsCompat insets){
  return insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
 }

 static void edgeToEdge(Activity activity){edgeToEdge(activity.getWindow(),dark(activity));}
 static void edgeToEdge(Window window,boolean dark){
  WindowCompat.setDecorFitsSystemWindows(window,false);
  window.setStatusBarColor(Color.TRANSPARENT);
  window.setNavigationBarColor(Color.TRANSPARENT);
  if(Build.VERSION.SDK_INT>=28){
   WindowManager.LayoutParams params=window.getAttributes();
   params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
   window.setAttributes(params);
  }
  if(Build.VERSION.SDK_INT>=29){
   window.setStatusBarContrastEnforced(false);
   window.setNavigationBarContrastEnforced(false);
  }
  barIcons(window,dark);
 }

 static void systemBars(Activity activity){barIcons(activity.getWindow(),dark(activity));}
 static void barIcons(Window window,boolean dark){
  // The compat controller also preserves the layout flags on Android 8–10.
  WindowInsetsControllerCompat controller=WindowCompat.getInsetsController(window,window.getDecorView());
  controller.setAppearanceLightStatusBars(!dark);
  controller.setAppearanceLightNavigationBars(!dark);
 }
}
