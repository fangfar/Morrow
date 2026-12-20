package cn.courselens;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Shared secondary-page controls used by settings and platform connections. */
final class SecondaryUi {
 static final int SPACE=8, CONTROL_HEIGHT=56, ICON_SIZE=48, CARD_RADIUS=16, MENU_WIDTH=168, MENU_VERTICAL_PADDING=SPACE;
 final int INK,MUTED,SURFACE,CARD,PRIMARY,AQUA,SOFT,NAVY,BLUE,DIVIDER,DANGER,DISABLED,ON_PRIMARY,HANDLE,COURSE_BORDER,NAV_MUTED,WARNING,CHIP;
 final boolean dark,glass,paper;
 final Motion.Profile motion;
 final float dim;
 static int scrim(android.content.Context context){
  return Appearance.dark(context)?0x69000000:Appearance.pageStyle(context)==Appearance.PageStyle.PAPER?0x36221c11:0x30000000;
 }
 private final Activity activity;
 private final Set<String> paperTitles;
 SecondaryUi(Activity activity){
  this.activity=activity;motion=Motion.of(activity);dim=Color.alpha(scrim(activity))/255f;
  dark=Appearance.dark(activity);Appearance.PageStyle style=Appearance.pageStyle(activity);
  glass=style==Appearance.PageStyle.LIQUID_GLASS;paper=style==Appearance.PageStyle.PAPER;
  paperTitles = paper ? new HashSet<>(Arrays.asList(activity.getResources().getStringArray(R.array.paper_titles)))
    : Collections.emptySet();
  activity.getTheme().applyStyle(glass?R.style.GlassControls:paper?R.style.PaperControls:Appearance.accentStyle(activity),true);
  INK=color(R.color.app_ink);MUTED=color(R.color.app_muted);SURFACE=color(R.color.app_surface);CARD=color(R.color.app_card);PRIMARY=color(R.color.app_primary);AQUA=color(R.color.app_selected);SOFT=color(R.color.app_soft);NAVY=INK;BLUE=color(R.color.app_blue);DIVIDER=color(R.color.app_divider);DANGER=color(R.color.app_danger);DISABLED=color(R.color.app_disabled);ON_PRIMARY=color(R.color.app_on_primary);HANDLE=color(R.color.app_handle);COURSE_BORDER=color(R.color.app_course_border);NAV_MUTED=color(R.color.app_nav_muted);WARNING=color(R.color.app_warning);CHIP=color(R.color.app_chip);
 }
 private int color(int resource){
  if(resource==R.color.app_primary)return Appearance.themeColor(activity,R.attr.appAccent);
  if(resource==R.color.app_on_primary)return Appearance.themeColor(activity,R.attr.appOnAccent);
  if(resource==R.color.app_selected)return Appearance.themeColor(activity,R.attr.appSelection);
  if(paper){
   if(resource==R.color.app_surface)return dark?0xff211f1b:0xfffaf9f5;
   if(resource==R.color.app_handle)return dark?0xff746c60:0xffc3bfb5;
   if(resource==R.color.app_danger)return dark?0xffffa98e:0xffa33f24;
   if(resource==R.color.app_card||resource==R.color.app_chip)return dark?0xff292620:Color.WHITE;
   if(resource==R.color.app_ink||resource==R.color.app_blue)return dark?0xfff6f1e8:0xff141413;
   if(resource==R.color.app_muted||resource==R.color.app_nav_muted)return dark?0xffc4bdb2:0xff5e5d59;
   if(resource==R.color.app_soft)return dark?0xff36312a:0xfff0eee6;
   if(resource==R.color.app_divider||resource==R.color.app_course_border)return dark?0xff494238:0xffe6e3da;
  }
  if(glass){
   if(resource==R.color.app_surface)return LiquidGlassStyle.airBase(dark);
   if(resource==R.color.app_handle)return dark?0xff777b87:0xffb2b6c0;
   if(resource==R.color.app_card||resource==R.color.app_chip)return dark?0xff25272f:0xfffefeff;
   if(resource==R.color.app_ink||resource==R.color.app_blue)return dark?0xfff1f2f6:0xff111114;
   if(resource==R.color.app_muted||resource==R.color.app_nav_muted)return dark?0xffbec0c9:0xff63636a;
   if(resource==R.color.app_soft)return dark?0xff30323b:0xffeeeef2;
   if(resource==R.color.app_divider)return dark?0xff3b3d46:0xffe0e1e6;
   if(resource==R.color.app_danger)return dark?0xffffa985:0xffb23b17;
  }
  return activity.getColor(resource);
 }
 int dp(int value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}
 TextView text(String value,int size,int color){TextView view=new TextView(activity);view.setText(value);view.setTextSize(size);view.setTextColor(color);view.setIncludeFontPadding(false);return view;}
 GradientDrawable bg(int color,int radius){GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(dp(radius));return shape;}
 Drawable cardSurface(){return cardSurface(CARD_RADIUS);}
 Drawable cardSurface(int classicRadius){
  if(paper)return paperSurface(CARD,18);
  if(!glass)return bg(CARD,classicRadius);
  int rimWidth=Math.max(1,dp(1));
  GradientDrawable rim=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
    dark?new int[]{0xff50535e,0xff33353e}:new int[]{0xffffffff,0xffdfe1e8});
  rim.setCornerRadius(dp(26));
  GradientDrawable content=bg(CARD,26);
  content.setCornerRadius(dp(26)-rimWidth);
  LayerDrawable card=new LayerDrawable(new Drawable[]{rim,content});
  card.setLayerInset(1,rimWidth,rimWidth,rimWidth,rimWidth);
  return card;
 }
 GradientDrawable paperSurface(int fill,int radius){
  GradientDrawable shape=bg(fill,radius);
  shape.setStroke(Math.max(1,dp(1)),DIVIDER);
  return shape;
 }
 void paperTitle(TextView view,int size){
  if(!paper)return;
  if (paperTitles.contains(view.getText().toString())) {
   view.setTypeface(activity.getResources().getFont(R.font.paper_titles));
  }
  view.setTextSize(size);
 }
 Drawable glassAction(boolean primary){
  StateListDrawable states=new StateListDrawable();
  if(primary)states.addState(new int[]{-android.R.attr.state_enabled},bg(0xff777980,24));
  states.addState(new int[]{android.R.attr.state_pressed,android.R.attr.state_enabled},glassSurface(primary,true));
  states.addState(new int[]{},glassSurface(primary,false));
  return states;
 }
 private GradientDrawable glassSurface(boolean primary,boolean pressed){
  int color=primary?(dark?0xfff1f2f6:0xff111114):(dark?0xff454952:0xffeeeff4);
  int alpha=primary?(pressed?0xff:0xeb):(pressed?0xf2:0xb8);
  GradientDrawable shape=bg((color&0x00ffffff)|(alpha<<24),24);
  int rim=primary?(dark?0xfffefeff:0xff555661):(dark?0xff737884:0xffdfe1e8);
  shape.setStroke(Math.max(1,dp(1)),rim);
  return shape;
 }
 GradientDrawable popupSurface(){
  if(glass)return glassPanel(false);
  GradientDrawable shape=bg(CARD,paper?18:24);
  shape.setStroke(dp(1),DIVIDER);
  return shape;
 }
 private GradientDrawable glassPanel(boolean sheet){
  // Keep text legible over busy content and seal the system bar edge of sheets.
  int highlight=dark?0xfa484c57:0xfcffffff;
  int body=dark?0xed2c303b:0xeef1f5fc;
  int base=sheet?CARD:dark?0xf4373b46:0xf8fafbff;
  GradientDrawable shape=new GradientDrawable(sheet?GradientDrawable.Orientation.TOP_BOTTOM:
    GradientDrawable.Orientation.TL_BR,new int[]{highlight,body,base});
  shape.setCornerRadius(dp(26));
  shape.setStroke(Math.max(1,dp(1)),dark?0x55ffffff:0xfaffffff);
  return shape;
 }
 Drawable sheetSurface(){
  GradientDrawable shape=glass?glassPanel(true):popupSurface();
  float radius=dp(glass?26:paper?18:24);
  shape.setCornerRadii(new float[]{radius,radius,radius,radius,0,0,0,0});
  LayerDrawable edge=new LayerDrawable(new Drawable[]{shape});edge.setLayerInset(0,0,0,0,-dp(1));return edge;
 }
 TextView popupItem(LinearLayout body,String label,Runnable run){TextView item=text(label,14,INK);item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(dp(16),dp(SPACE),dp(16),dp(SPACE));item.setMinHeight(dp(ICON_SIZE));item.setFocusable(true);item.setOnClickListener(v->run.run());popupChecked(item,false);focusOutline(item);body.addView(item,new LinearLayout.LayoutParams(-1,-2));return item;}
 void popupChecked(TextView item,boolean selected){android.graphics.drawable.Drawable mark=selected?activity.getDrawable(R.drawable.ic_check).mutate():new ColorDrawable(Color.TRANSPARENT);mark.setTint(INK);mark.setBounds(0,0,dp(18),dp(18));item.setCompoundDrawables(mark,null,null,null);item.setCompoundDrawablePadding(dp(8));item.setSelected(selected);}
 void popupDivider(LinearLayout body){View line=new View(activity);line.setBackgroundColor(DIVIDER);LinearLayout.LayoutParams bounds=new LinearLayout.LayoutParams(-1,dp(1));bounds.setMargins(dp(8),dp(2),dp(8),dp(2));body.addView(line,bounds);}
 void focusOutline(View view){outline(view,8,PRIMARY);Motion.press(view,motion);}
 private void outline(View view,int radius,int color){StateListDrawable states=new StateListDrawable();GradientDrawable outline=bg(Color.TRANSPARENT,radius);outline.setStroke(dp(2),color);states.addState(new int[]{android.R.attr.state_focused},outline);states.addState(new int[]{},new ColorDrawable(Color.TRANSPARENT));view.setForeground(states);}
 void glassControl(View view,boolean primary){
  view.setBackgroundTintList(null);
  view.setBackground(glassAction(primary));
  glassFocus(view,primary?ON_PRIMARY:INK);
 }
 private void glassFocus(View view,int color){
  outline(view,24,color);
  Motion.press(view,motion);
 }

 static void buttonTextSize(Button button,int size){
  // Inherited auto-sizing makes setTextSize a no-op.
  button.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);button.setTextSize(size);
 }

 Switch toggle(String tag,String label,boolean checked){
  Switch toggle=new Switch(activity){
   @Override public void setChecked(boolean value){
    super.setChecked(value);
    if(!motion.enabled())jumpDrawablesToCurrentState();
   }
  };
  toggle.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
  toggle.setTag(tag);toggle.setContentDescription(label);
  toggle.setMinHeight(dp(48));toggle.setSwitchMinWidth(dp(52));toggle.setShowText(false);toggle.setSplitTrack(false);
  toggle.setThumbTintList(null);toggle.setTrackTintList(null);
  toggle.setThumbDrawable(activity.getDrawable(R.drawable.settings_switch_thumb));
  toggle.setTrackDrawable(activity.getDrawable(R.drawable.settings_switch_track));toggle.setChecked(checked);
  return toggle;
 }
 void neutralAction(Button button){
  button.setTextColor(INK);button.setBackgroundTintList(null);
  if(glass)glassControl(button,false);
  else button.setBackground(paper?paperSurface(SOFT,24):bg(SOFT,24));
 }
 void primaryAction(Button button){
  button.setTextColor(ON_PRIMARY);button.setBackgroundTintList(null);
  if(glass)glassControl(button,true);
  else{
   button.setBackground(bg(PRIMARY,24));
   button.setBackgroundTintList(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{DISABLED,PRIMARY}));
   focusOutline(button);
  }
 }
 Button action(LinearLayout body,String label,Runnable run){
  Button button=new Button(activity);button.setText(label);buttonTextSize(button,15);button.setAllCaps(false);
  boolean row="secondary-actions".equals(body.getTag());
  if(paper&&!row){neutralAction(button);focusOutline(button);}else primaryAction(button);
  button.setGravity(Gravity.CENTER);button.setMinWidth(0);button.setMinimumWidth(0);button.setMinHeight(dp(ICON_SIZE));button.setMinimumHeight(dp(ICON_SIZE));
  button.setPadding(dp(16),dp(SPACE),dp(16),dp(SPACE));button.setOnClickListener(v->run.run());
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(row?0:body.getOrientation()==LinearLayout.VERTICAL?-1:-2,row?-1:-2,row?1:0);
  lp.topMargin=row?0:dp(8);lp.bottomMargin=row?0:dp(12);body.addView(button,lp);return button;
 }
 // Use actual text metrics, including font scaling. Re-evaluate on rotation and when actions change.
 LinearLayout actionStrip(){
  LinearLayout row=new LinearLayout(activity){
   @Override protected void onMeasure(int width,int height){
    int count=0,widest=0;
    for(int i=0;i<getChildCount();i++){
     TextView child=(TextView)getChildAt(i);if(child.getVisibility()==GONE)continue;
     int text=(int)Math.ceil(android.text.Layout.getDesiredWidth(child.getText(),child.getPaint()));
     widest=Math.max(widest,text+child.getCompoundPaddingLeft()+child.getCompoundPaddingRight());count++;
    }
    int available=MeasureSpec.getSize(width)-getPaddingLeft()-getPaddingRight();
    boolean stack=count>1&&MeasureSpec.getMode(width)!=MeasureSpec.UNSPECIFIED&&widest*count+dp(SPACE)*(count-1)>available;
    setOrientation(stack?VERTICAL:HORIZONTAL);
    int gap=0;
    for(int i=0;i<getChildCount();i++){
     View child=getChildAt(i);if(child.getVisibility()==GONE)continue;
     LayoutParams lp=(LayoutParams)child.getLayoutParams();
     lp.width=stack?-1:0;lp.height=stack?-2:-1;lp.weight=stack?0:1;
     lp.setMargins(stack?0:gap,stack?gap:0,0,0);gap=dp(SPACE);
    }
    super.onMeasure(width,height);
   }
  };
  row.setTag("secondary-actions");row.setBaselineAligned(false);row.setGravity(Gravity.CENTER_VERTICAL);
  return row;
 }
 LinearLayout actionRow(LinearLayout body){
  LinearLayout row=actionStrip();LinearLayout.LayoutParams bounds=new LinearLayout.LayoutParams(-1,-2);
  bounds.setMargins(0,dp(16),0,dp(12));body.addView(row,bounds);return row;
 }
 void styleIcon(TextView view,int drawable){
  view.setTextColor(INK);view.setBackgroundTintList(null);
  if(glass)glassControl(view,false);
  else{
   GradientDrawable circle=paper?paperSurface(SOFT,24):bg(CARD,24);if(!paper)circle.setStroke(dp(1),SOFT);view.setBackground(circle);focusOutline(view);
  }
  view.setClipToOutline(true);
  Drawable icon=activity.getDrawable(drawable).mutate();
  icon.setTintList(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{DISABLED,INK}));
  int size=dp(glass?20:24),space=dp(ICON_SIZE)-size;
  icon.setBounds(0,0,size,size);view.setCompoundDrawables(icon,null,null,null);
  view.setPadding(space/2,0,space-space/2,0);
 }
 Button iconAction(LinearLayout body,int drawable,String label,Runnable run){Button button=action(body,"",run);button.setContentDescription(label);button.setTooltipText(label);styleIcon(button,drawable);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(ICON_SIZE),dp(ICON_SIZE));lp.leftMargin=dp(8);body.updateViewLayout(button,lp);return button;}
 Button menuAction(LinearLayout body,Runnable run){Button button=iconAction(body,R.drawable.ic_menu,"打开导航菜单",run);button.setTag("side-menu-button");LinearLayout.LayoutParams size=(LinearLayout.LayoutParams)button.getLayoutParams();size.leftMargin=0;size.rightMargin=dp(8);return button;}
 void headerStyle(LinearLayout row){row.setBaselineAligned(false);row.setPadding(dp(16),dp(8),dp(16),dp(6));for(int i=0;i<row.getChildCount();i++){View child=row.getChildAt(i);if(child.getLayoutParams() instanceof LinearLayout.LayoutParams&&child.getLayoutParams().height==dp(48))((LinearLayout.LayoutParams)child.getLayoutParams()).gravity=Gravity.TOP;}}
 void fitHeader(LinearLayout row,View title){fitHeader(row,title,title);}
 // A subtitle can ellipsize. Only the non-truncatable heading determines whether the row must split.
 void fitHeader(LinearLayout row,View title,View heading){
  ViewGroup parent=(ViewGroup)row.getParent();int index=parent.indexOfChild(row);ViewGroup.LayoutParams original=row.getLayoutParams();View spacer=row.getChildAt(1);int spacerWidth=spacer.getLayoutParams().width;final int controlsWidth=dp(112)+spacerWidth*2;parent.removeView(row);
  LinearLayout.LayoutParams inlineTitle=new LinearLayout.LayoutParams(0,-2,1),stackedTitle=new LinearLayout.LayoutParams(-1,-2),inlineSpacer=new LinearLayout.LayoutParams(spacerWidth,1),stackedSpacer=new LinearLayout.LayoutParams(0,1,1);stackedTitle.setMargins(dp(16),dp(8),dp(16),0);
  LinearLayout shell=new LinearLayout(activity){
   @Override protected void onMeasure(int width,int height){
    int unconstrained=View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED);
    heading.measure(unconstrained,unconstrained);
    int needed=heading.getMeasuredWidth()+controlsWidth+row.getPaddingLeft()+row.getPaddingRight();
    boolean stacked=View.MeasureSpec.getMode(width)!=View.MeasureSpec.UNSPECIFIED&&View.MeasureSpec.getSize(width)<needed;
    if(stacked&&title.getParent()==row){row.removeView(title);addView(title,stackedTitle);spacer.setLayoutParams(stackedSpacer);}
    else if(!stacked&&title.getParent()==this){removeView(title);row.addView(title,2,inlineTitle);spacer.setLayoutParams(inlineSpacer);}
    super.onMeasure(width,height);
   }
  };shell.setOrientation(LinearLayout.VERTICAL);shell.addView(row,new LinearLayout.LayoutParams(-1,-2));parent.addView(shell,index,original);
 }
 void styleDialog(AlertDialog dialog,boolean destructive){
  Window window=dialog.getWindow();window.setLayout(Math.min(activity.getResources().getDisplayMetrics().widthPixels-dp(40),dp(440)),-2);window.setDimAmount(dim);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setWindowAnimations(motion.dialog());window.setBackgroundDrawable(popupSurface());
  if(glass)window.setElevation(dp(16));
  // Match system icons to the page underneath the floating dialog.
  Appearance.barIcons(window,dark);
  TextView message=dialog.findViewById(android.R.id.message);if(message==null||!message.isShown())message=window.getDecorView().findViewWithTag("remote-message");
  if(message!=null){message.setTextSize(15);message.setTextColor(MUTED);message.setLineSpacing(dp(4),1);message.setPadding(message.getPaddingLeft(),message.getPaddingTop(),message.getPaddingRight(),dp(16));}
  int dangerButton=dark?(glass?0xffa63712:0xffa83f56):DANGER;
  List<Button> buttons=new ArrayList<>();for(int which:new int[]{AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL,AlertDialog.BUTTON_POSITIVE}){Button button=dialog.getButton(which);if(button==null||button.getVisibility()!=View.VISIBLE)continue;boolean primary=which==AlertDialog.BUTTON_POSITIVE;button.setAllCaps(false);buttonTextSize(button,14);button.setTypeface(null,Typeface.NORMAL);button.setMinWidth(0);button.setMinimumWidth(0);button.setMinHeight(dp(48));button.setMinimumHeight(Math.max(dp(48),(int)Math.ceil(button.getTextSize()*1.4f)+dp(20)));button.setPadding(dp(16),dp(10),dp(16),dp(10));button.setSingleLine(false);button.setMaxLines(Integer.MAX_VALUE);
   boolean danger=primary&&destructive;button.setTextColor(primary?(danger?Color.WHITE:ON_PRIMARY):INK);
   if(glass&&!danger)glassControl(button,primary);
   else{button.setBackgroundTintList(null);button.setBackground(bg(primary?(danger?dangerButton:PRIMARY):SOFT,24));button.setStateListAnimator(null);focusOutline(button);}
   buttons.add(button);
  }
  if(!buttons.isEmpty()){
   ViewGroup host=(ViewGroup)buttons.get(0).getParent();boolean common=false;
   while(!common){common=true;for(Button button:buttons){ViewParent at=button.getParent();while(at!=null&&at!=host)at=at.getParent();if(at==null){common=false;break;}}if(!common)host=(ViewGroup)host.getParent();}
   // The platform button bar may override its orientation; keep our actions in an independent child.
   LinearLayout actions=new LinearLayout(activity);actions.setBaselineAligned(false);actions.setOrientation(LinearLayout.HORIZONTAL);actions.setGravity(Gravity.END);actions.setTag("dialog-actions");actions.setPadding(dp(20),dp(16),dp(20),dp(16));int reserved=0;
   for(Button button:buttons){reserved=Math.max(reserved,button.getMinimumHeight());((ViewGroup)button.getParent()).removeView(button);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(4),0,dp(4),0);actions.addView(button,lp);}
   actions.setMinimumHeight(reserved+dp(32));host.removeAllViews();host.setPadding(0,0,0,0);host.setMinimumHeight(reserved+dp(32));host.addView(actions,new ViewGroup.LayoutParams(-1,-2));
  }
 }

}
