package cn.courselens;

import android.content.Intent;
import android.view.View;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class UpdateDownloadTest {
 private final String site="https://morrow.xvyan.cn/downloads/Morrow-9.0.apk";
 private final String git=RemoteConfig.REPOSITORY+"/releases/download/v9.0/Morrow-9.0.apk";
 private RemoteConfig config(String github)throws Exception{
  JSONObject android=new JSONObject().put("versionCode",99).put("versionName","9.0").put("changelog","测试")
    .put("apkUrl",site).put("liteApkUrl",site).put("diskUrl","");
  if(github!=null)android.put("githubApkUrl",github).put("apkBytes",4500000).put("apkSha256",String.format("%064d",1));
  return RemoteConfig.parse(new JSONObject().put("schemaVersion",1).put("announcements",new org.json.JSONArray())
    .put("android",android).put("repositoryUrl",RemoteConfig.REPOSITORY).toString());
 }
 @Test public void requiresMatchingOfficialRelease()throws Exception{
  assertTrue(UpdateDownload.supported(config(git)));
  assertFalse(UpdateDownload.supported(config(null)));
  assertFalse(UpdateDownload.supported(config(git.replace("github.com","github.com.example.org"))));
  assertFalse(UpdateDownload.supported(config(git.replace("9.0","9.1"))));
 }
 @Test public void browserUsesSelectedRouteAndLegacyFeedStillWorks()throws Exception{
  try(var controller=Robolectric.buildActivity(MainActivity.class).setup()){
   MainActivity a=controller.get();
   for(String source:new String[]{git,null}){
    callInstanceMethod(a,"updateDownload",ClassParameter.from(RemoteConfig.class,config(source)));
    View root=getField(a,"root");
    assertEquals("下载更新",root.getTag());
    if(source!=null){
     assertNotNull(root.findViewWithTag("update-download"));
     root.findViewWithTag("update-line-2").performClick();
    }else assertNull(root.findViewWithTag("update-download"));
    root.findViewWithTag("update-browser").performClick();
    Intent intent=shadowOf(a).getNextStartedActivity();
    assertEquals(Intent.ACTION_VIEW,intent.getAction());
    assertEquals(source==null?site:git,intent.getDataString());
   }
  }
 }
}
