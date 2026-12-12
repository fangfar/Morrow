package cn.courselens;

import android.app.Activity;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class AccentAndProviderTest {
 @Test public void allAccentPalettesApplyToControlsAndKeepTheirSelection(){
  for(String qualifier:new String[]{"notnight","night"}){RuntimeEnvironment.setQualifiers(qualifier);for(int color=0;color<10;color++){
   Appearance.accent(RuntimeEnvironment.getApplication(),color);
   try(ActivityController<Activity> c=Robolectric.buildActivity(Activity.class).setup()){
    Activity a=c.get();a.setTheme(R.style.AppTheme);SecondaryUi ui=new SecondaryUi(a);assertEquals(color,Appearance.accent(a));assertEquals(Appearance.themeColor(a,R.attr.appAccent),ui.PRIMARY);assertEquals(Appearance.themeColor(a,R.attr.appOnAccent),ui.ON_PRIMARY);assertEquals(Appearance.themeColor(a,R.attr.appSelection),ui.AQUA);Button action=ui.action(new LinearLayout(a),"测试",()->{});assertEquals(ui.ON_PRIMARY,action.getCurrentTextColor());assertEquals(ui.PRIMARY,action.getBackgroundTintList().getDefaultColor());
   }
  }}Appearance.accent(RuntimeEnvironment.getApplication(),999);assertEquals(6,Appearance.accent(RuntimeEnvironment.getApplication()));
 }
 @Test public void appearanceRecreationKeepsThePageAndChatDraft(){
  Bundle state=new Bundle();
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity a=c.get();callInstanceMethod(a,"aiAssistant");EditText input=((View)getField(a,"root")).findViewWithTag("ai-message");input.setText("保留颜色切换草稿");input.setSelection(2,5);setField(a,"settingsFromAi",true);callInstanceMethod(a,"menu");callInstanceMethod(a,"appearanceSettings");assertNotNull(((View)getField(a,"root")).findViewWithTag("accent-setting"));Appearance.accent(a,0);c.saveInstanceState(state);
  }
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup(state)){
   MainActivity a=c.get();assertEquals("外观",((View)getField(a,"root")).getTag());callInstanceMethod(a,"backPage");callInstanceMethod(a,"backPage");EditText input=((View)getField(a,"root")).findViewWithTag("ai-message");assertNotNull(input);assertEquals("保留颜色切换草稿",input.getText().toString());assertEquals(2,input.getSelectionStart());assertEquals(5,input.getSelectionEnd());
  }
 }
 @Test public void pageStyleSwitchPersistsAndKeepsTheAppearancePageAndDraft(){
  Appearance.mode(RuntimeEnvironment.getApplication(),Appearance.DARK);
  Appearance.accent(RuntimeEnvironment.getApplication(),2);
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();
   callInstanceMethod(activity,"aiAssistant");
   EditText input=((View)getField(activity,"root")).findViewWithTag("ai-message");
   input.setText("保留风格切换草稿");input.setSelection(2,5);
   setField(activity,"settingsFromAi",true);
   callInstanceMethod(activity,"menu");
   ((View)getField(activity,"root")).findViewWithTag("dark-mode-setting").performClick();
   View appearance=getField(activity,"root");
   assertTrue(appearance.findViewWithTag("page-style-classic").isSelected());
   appearance.findViewWithTag("page-style-liquid-glass").performClick();
   assertTrue(Appearance.glass(activity));
   shadowOf(Looper.getMainLooper()).idle();
   activity=controller.get();
   appearance=getField(activity,"root");
   assertEquals("外观",appearance.getTag());
   assertTrue(appearance.findViewWithTag("page-style-liquid-glass").isSelected());
   assertEquals(Appearance.DARK,Appearance.mode(activity));
   assertEquals(2,Appearance.accent(activity));
   appearance.findViewWithTag("page-style-classic").performClick();
   shadowOf(Looper.getMainLooper()).idle();
   activity=controller.get();
   assertFalse(Appearance.glass(activity));
   callInstanceMethod(activity,"backPage");callInstanceMethod(activity,"backPage");
   input=((View)getField(activity,"root")).findViewWithTag("ai-message");
   assertNotNull(input);
   assertEquals("保留风格切换草稿",input.getText().toString());
   assertEquals(2,input.getSelectionStart());assertEquals(5,input.getSelectionEnd());
  }
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void temporaryChatAndUnsentAttachmentSurviveAStyleSwitchInMemory()throws Exception{
  try(ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity activity=controller.get();
   callInstanceMethod(activity,"aiTemporaryChat");
   AiChats temporaryChat=getField(activity,"aiTemporaryStore");
   assertNotNull(temporaryChat);
   AiAttachment attachment=AiAttachment.decode(activity,"synthetic.txt","合成附件".getBytes(java.nio.charset.StandardCharsets.UTF_8)).get(0);
   java.util.List<AiAttachment> pending=getField(activity,"aiPendingAttachments");
   pending.add(attachment);
   setField(activity,"settingsFromAi",true);
   callInstanceMethod(activity,"menu");callInstanceMethod(activity,"appearanceSettings");
   ((View)getField(activity,"root")).findViewWithTag("page-style-liquid-glass").performClick();
   shadowOf(Looper.getMainLooper()).idle();
   activity=controller.get();
   callInstanceMethod(activity,"backPage");callInstanceMethod(activity,"backPage");
   assertSame(temporaryChat,getField(activity,"aiTemporaryStore"));
   java.util.List<AiAttachment> restored=getField(activity,"aiPendingAttachments");
   assertEquals(java.util.List.of(attachment),restored);
  }
 }
 @Test public void domesticPresetsAndCustomUseTheSameEditableForm()throws Exception{
  assertEquals(6,AiProviders.presets().size());for(AiProviders.Config preset:AiProviders.presets())assertEquals(preset.base,AiProviders.base(preset.base));
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity a=c.get();callInstanceMethod(a,"menu");callInstanceMethod(a,"aiProviderChoices");View choices=getField(a,"root");assertNotNull(choices.findViewWithTag("ai-provider-custom"));choices.findViewWithTag("preset-qwen").performClick();View form=getField(a,"root");assertEquals("https://dashscope.aliyuncs.com/compatible-mode/v1",((EditText)form.findViewWithTag("ai-provider-base")).getText().toString());assertEquals("qwen-plus",((EditText)form.findViewWithTag("ai-provider-model")).getText().toString());assertEquals("",((EditText)form.findViewWithTag("ai-key")).getText().toString());assertNull(form.findViewWithTag("ai-key-delete"));callInstanceMethod(a,"aiProviderChoices");((View)getField(a,"root")).findViewWithTag("ai-provider-custom").performClick();form=getField(a,"root");assertEquals("",((EditText)form.findViewWithTag("ai-provider-base")).getText().toString());assertEquals("",((EditText)form.findViewWithTag("ai-provider-model")).getText().toString());
  }
 }
 @Test public void providerFormReturnsToChoicesBeforeApiSettings(){
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity a=c.get();callInstanceMethod(a,"menu");callInstanceMethod(a,"aiSettings");callInstanceMethod(a,"aiProviderChoices");
   ((View)getField(a,"root")).findViewWithTag("preset-qwen").performClick();callInstanceMethod(a,"backPage");
   assertNotNull("Back skipped the provider choices",((View)getField(a,"root")).findViewWithTag("preset-qwen"));
   callInstanceMethod(a,"backPage");assertEquals("API 配置",((View)getField(a,"root")).getTag());
  }
 }
 @Test public void apiKeyUsesOrdinaryKeyboardAndAcceptsPaste(){
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity a=c.get();callInstanceMethod(a,"aiProviderChoices");((View)getField(a,"root")).findViewWithTag("ai-provider-custom").performClick();
   EditText key=((View)getField(a,"root")).findViewWithTag("ai-key");
   assertEquals(0,key.getInputType()&android.text.InputType.TYPE_MASK_VARIATION);
   android.view.inputmethod.EditorInfo editor=new android.view.inputmethod.EditorInfo();assertNotNull(key.onCreateInputConnection(editor));
   assertEquals(0,editor.inputType&android.text.InputType.TYPE_MASK_VARIATION);
   assertTrue((editor.imeOptions&android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0);
   android.content.ClipboardManager clipboard=a.getSystemService(android.content.ClipboardManager.class);clipboard.setPrimaryClip(android.content.ClipData.newPlainText("test","synthetic-key"));
   key.requestFocus();key.setSelection(0);assertTrue(key.onTextContextMenuItem(android.R.id.paste));assertEquals("synthetic-key",key.getText().toString());
   assertFalse(key.isSaveEnabled());assertNotNull(key.getTransformationMethod());
  }
 }
 @Test public void editingExistingProviderReturnsToApiSettings(){
  try(ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity a=c.get();callInstanceMethod(a,"aiEditProvider",ClassParameter.from(AiProviders.Config.class,AiProviders.defaultConfig("synthetic-key")));
   callInstanceMethod(a,"backPage");assertEquals("API 配置",((View)getField(a,"root")).getTag());
  }
 }
}
