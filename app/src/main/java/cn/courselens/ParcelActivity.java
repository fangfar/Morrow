package cn.courselens;

import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

public class ParcelActivity extends Activity {
 static final String OPEN_SETTINGS="cn.courselens.PARCEL_SETTINGS";
 private SideNavigation sideNavigation;
 private ParcelPage page;
 private record Palette(Appearance.PageStyle style,int mode,int accent,boolean reduced){}
 private Palette palette;
 private Palette palette(){return new Palette(Appearance.pageStyle(this),Appearance.mode(this),Appearance.accent(this),Appearance.reduced(this));}
 private boolean navigatingMain,pendingStyleIntent;
 @Override protected void attachBaseContext(Context base){super.attachBaseContext(Appearance.wrap(base));}
 @Override public void onCreate(Bundle state){
  super.onCreate(state);SecondaryUi ui=new SecondaryUi(this);palette=palette();
  int ink=(ui.glass||ui.paper)?ui.INK:getColor(R.color.parcel_ink),muted=(ui.glass||ui.paper)?ui.NAV_MUTED:getColor(R.color.parcel_muted);
  int card=(ui.glass||ui.paper)?ui.CARD:getColor(R.color.parcel_card),surface=(ui.glass||ui.paper)?ui.SURFACE:getColor(R.color.parcel_surface);
  Appearance.edgeToEdge(this);
  page=new ParcelPage(this,state,()->sideNavigation.open(PrimaryPage.PARCELS.index));
  AppNavigation navigation=new AppNavigation(this,surface,ink,muted,PrimaryPage.PARCELS.index,this::selectPrimaryPage);
  View shell;
  if(ui.glass){
   page.setBackground(LiquidGlassStyle.air(ui.dark));
   shell=new GlassBackdrop(this,page,navigation,surface,page::setDockOverlap);
  }else{
   LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);column.setBackgroundColor(surface);
   column.addView(page,new LinearLayout.LayoutParams(-1,0,1));
   column.addView(navigation,new LinearLayout.LayoutParams(-1,-2));
   shell=column;
  }
  shell.setOnApplyWindowInsetsListener((view,insets)->{
   androidx.core.graphics.Insets safe=Appearance.safeBars(androidx.core.view.WindowInsetsCompat.toWindowInsetsCompat(insets,view));
   page.setPadding(safe.left,safe.top,safe.right,ui.glass?safe.bottom:0);
   navigation.setPadding(safe.left,0,safe.right,safe.bottom);
   return insets;
  });
  sideNavigation=new SideNavigation(this,shell,surface,card,ink,this::selectPrimaryPage,this::openMainSettings);
  sideNavigation.select(PrimaryPage.PARCELS.index);setContentView(sideNavigation);
  if(state==null||state.getBoolean("pendingStyleIntent"))page.handleIntent(getIntent());
 }
 private void selectPrimaryPage(int selected){
  PrimaryPage target=PrimaryPage.at(selected);
  if(navigatingMain||target==null||target==PrimaryPage.PARCELS)return;
  navigatingMain=true;
  startActivity(new Intent(this,MainActivity.class).setAction(MainActivity.OPEN_TAB)
    .putExtra(PrimaryPage.EXTRA,target.index).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
 }
 private void openMainSettings(){
  startActivity(new Intent(this,MainActivity.class).setAction(MainActivity.OPEN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
 }
 @Override public void onBackPressed(){if(sideNavigation!=null&&sideNavigation.close(true))return;if(navigatingMain)return;super.onBackPressed();}
 @Override protected void onResume(){
  super.onResume();navigatingMain=false;
  if(!palette.equals(palette())){recreate();return;}
  page.resume();
 }
 @Override protected void onPause(){page.pause();super.onPause();}
 @Override protected void onDestroy(){page.close();sideNavigation.dismiss();super.onDestroy();}
 @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);page.saveState(out);out.putBoolean("pendingStyleIntent",pendingStyleIntent);}
 @Override protected void onNewIntent(Intent intent){
  super.onNewIntent(intent);setIntent(intent);
  pendingStyleIntent=!palette.equals(palette());
  if(!pendingStyleIntent)page.handleIntent(intent);
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);page.onRequestPermissionsResult(request,permissions,grants);}
}
