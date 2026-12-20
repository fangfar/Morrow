package cn.courselens;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.*;
import android.view.View;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class UpdateDownload {
 private final Activity activity;
 private final RemoteConfig config;
 private final String[] urls;
 private final String[] names={"官网 CDN","GitHub"};
 private final RadioGroup choices;
 private final TextView status;
 private final ProgressBar progress;
 private final Button action;
 private volatile int generation;
 private Future<?> task;
 private File ready;
 private final ExecutorService pool=Executors.newFixedThreadPool(3);

 static boolean supported(RemoteConfig c){
  if(!c.versionName.matches("[0-9]+(\\.[0-9]+)+"))return false;
  String file="Morrow-"+c.versionName+".apk";
  return c.liteApkUrl.equals("https://morrow.xvyan.cn/downloads/"+file)
    && c.githubApkUrl.equals(RemoteConfig.REPOSITORY+"/releases/download/v"+c.versionName+"/"+file)
    && c.apkBytes>0 && c.apkBytes<=100*1024*1024 && c.apkSha256.matches("[0-9a-f]{64}");
 }

 UpdateDownload(Activity a,LinearLayout card,RemoteConfig c,int ink,int muted,int accent,Consumer<String> browser){
  activity=a;config=c;
  urls=new String[]{c.downloadUrl(false),c.githubApkUrl};
  boolean enabled=supported(c);
  choices=new RadioGroup(a);
  if(enabled){
   card.addView(choices);
   for(String name:new String[]{"自动选择 · 失败时换线",names[0],names[1]}){
    RadioButton radio=new RadioButton(a);
    radio.setTag("update-line-"+choices.getChildCount());radio.setText(name);radio.setTextColor(ink);radio.setId(View.generateViewId());
    radio.setMinHeight(Math.round(48*a.getResources().getDisplayMetrics().density));
    choices.addView(radio);
   }
   choices.check(choices.getChildAt(0).getId());
  }
  progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
  progress.setMax(100);progress.setVisibility(View.GONE);card.addView(progress);
  status=new TextView(a);status.setTextColor(muted);status.setTextSize(14);
  status.setText(enabled?String.format(Locale.CHINA,"%.2f MB · 离开此页会取消下载",c.apkBytes/1e6):"此版本请使用浏览器下载");
  card.addView(status);
  action=new Button(a);action.setText("开始下载");action.setTag("update-download");
  if(enabled)card.addView(action);
  action.setOnClickListener(v->{
   if(ready!=null){install();return;}
   if(task!=null){cancel();return;}
   int id=++generation, selection=selected();
   action.setText("取消下载");progress.setVisibility(View.VISIBLE);progress.setProgress(0);
   status.setText(selection<0?"正在比较两条线路…":"正在连接…");
   task=pool.submit(()->run(id,selection));
  });
  choices.setOnCheckedChangeListener((group,id)->{if(task!=null)cancel();});
  Button external=new Button(a);external.setTag("update-browser");external.setText("使用浏览器下载");
  external.setTextColor(accent);external.setBackgroundColor(0);card.addView(external);
  external.setOnClickListener(v->{if(task!=null)cancel();browser.accept(urls[Math.max(0,selected())]);});
  card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
   public void onViewAttachedToWindow(View v){}
   public void onViewDetachedFromWindow(View v){generation++;pool.shutdownNow();}
  });
 }
 private int selected(){return choices.indexOfChild(choices.findViewById(choices.getCheckedRadioButtonId()))-1;}
 private void cancel(){
  generation++;task.cancel(true);task=null;progress.setVisibility(View.GONE);
  status.setText("下载已取消，可重新选择线路");action.setText("开始下载");
 }
 private void post(int id,Runnable r){activity.runOnUiThread(()->{if(id==generation)r.run();});}
 private void check(int id)throws InterruptedIOException{
  if(id!=generation||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
 }
 private HttpURLConnection connect(int index,boolean probe)throws IOException{
  URL url=new URL(urls[index]);
  for(int i=0;i<5;i++){
   HttpURLConnection h=(HttpURLConnection)url.openConnection();
   h.setInstanceFollowRedirects(false);h.setUseCaches(false);
   h.setConnectTimeout(probe?4000:9000);h.setReadTimeout(probe?4000:12000);
   h.setRequestProperty("Accept-Encoding","identity");
   if(probe)h.setRequestProperty("Range","bytes=0-65535");
   try{
    int code=h.getResponseCode();
    if(code==200||(probe&&code==206))return h;
    String location=h.getHeaderField("Location");
    if(code<300||code>=400||location==null)throw new IOException();
    url=new URL(url,location);
    if(index!=1||!"https".equals(url.getProtocol())||!"release-assets.githubusercontent.com".equals(url.getHost())
       ||url.getUserInfo()!=null||url.getPort()!=-1)throw new IOException();
   }catch(IOException e){h.disconnect();throw e;}
   h.disconnect();
  }
  throw new IOException();
 }
 private int fastest(int id)throws InterruptedException{
  CompletionService<Integer> race=new ExecutorCompletionService<>(pool);
  List<Future<Integer>> pending=new ArrayList<>();
  try{
   for(int i=0;i<2;i++){
    int line=i;
    pending.add(race.submit(()->{
     HttpURLConnection h=connect(line,true);
     try(DataInputStream in=new DataInputStream(h.getInputStream())){
      in.readFully(new byte[(int)Math.min(65536,config.apkBytes)]);check(id);return line;
     }finally{h.disconnect();}
    }));
   }
   long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(6);
   for(int i=0;i<2;i++){
    Future<Integer> result=race.poll(end-System.nanoTime(),TimeUnit.NANOSECONDS);
    if(result==null)break;
    try{return result.get();}catch(ExecutionException ignored){}
   }
   return 0;
  }finally{for(Future<?> f:pending)f.cancel(true);}
 }
 private void run(int id,int selection){
  try{
   int first=selection<0?fastest(id):selection;
   for(int n=0;n<(selection<0?2:1);n++){
    check(id);
    int line=first^n;
    String label=(n==0?"正在连接":"正在换到")+names[line]+"…";
    post(id,()->{status.setText(label);progress.setProgress(0);});
    try{
     File file=download(id,line,selection<0 && n==0);
     post(id,()->{task=null;ready=file;progress.setProgress(100);status.setText("安装包已校验 · "+names[line]);action.setText("安装更新");});
     return;
    }catch(Exception ignored){check(id);}
   }
   post(id,()->{task=null;status.setText("下载或校验失败，请换线或使用浏览器");action.setText("重新下载");});
  }catch(InterruptedException|InterruptedIOException ignored){Thread.currentThread().interrupt();}
 }
 private File download(int id,int line,boolean allowFallback)throws Exception{
  File dir=new File(activity.getCacheDir(),"updates");
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
  File[] old=dir.listFiles();
  if(old!=null)for(File f:old)if(f.lastModified()<System.currentTimeMillis()-86400000L)f.delete();
  File part=File.createTempFile("update", ".apk",dir);
  try{
   MessageDigest digest=MessageDigest.getInstance("SHA-256");
   HttpURLConnection h=connect(line,false);
   long size=0,start=System.nanoTime(),last=start;
   try(InputStream in=h.getInputStream();FileOutputStream out=new FileOutputStream(part)){
    byte[] buf=new byte[32768];
    for(int count;(count=in.read(buf))!=-1;){
     check(id);size+=count;if(size>config.apkBytes)throw new IOException();
     out.write(buf,0,count);digest.update(buf,0,count);
     long now=System.nanoTime();
     if(allowFallback && now-start>12000000000L && size<262144 && size<config.apkBytes/2)throw new IOException();
     if(now-last>250000000L){
      last=now;
      int percent=(int)(size*100/config.apkBytes);
      double speed=size*1e9/(now-start);
      String message=String.format(Locale.CHINA,"%s · %d%% · %.0f KB/s · 约 %.0f 秒",names[line],percent,speed/1000,(config.apkBytes-size)/speed);
      post(id,()->{progress.setProgress(percent);status.setText(message);});
     }
    }
   }finally{h.disconnect();}
   check(id);
   if(size!=config.apkBytes||!String.format(Locale.ROOT,"%064x",new java.math.BigInteger(1,digest.digest())).equals(config.apkSha256))throw new IOException();
   verifyPackage(part);
   File apk=new File(dir,config.apkSha256+".apk");
   if(!part.renameTo(apk))throw new IOException();
   return apk;
  }finally{if(part.exists())part.delete();}
 }
 @SuppressWarnings("deprecation")
 private void verifyPackage(File file)throws Exception{
  PackageManager pm=activity.getPackageManager();
  PackageInfo installed=pm.getPackageInfo(activity.getPackageName(),PackageManager.GET_SIGNATURES);
  PackageInfo apk=pm.getPackageArchiveInfo(file.getPath(),PackageManager.GET_SIGNATURES);
  if(apk==null||!installed.packageName.equals(apk.packageName)||apk.versionCode!=config.versionCode
     ||apk.versionCode<=installed.versionCode||!config.versionName.equals(apk.versionName)
     ||apk.signatures==null||apk.signatures.length==0||!Arrays.equals(installed.signatures,apk.signatures))throw new IOException();
 }
 private void install(){
  try{
   if(!activity.getPackageManager().canRequestPackageInstalls()){
    status.setText("允许安装后，请返回此页再点安装更新");
    activity.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,android.net.Uri.parse("package:"+activity.getPackageName())));
    return;
   }
   activity.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(FileProvider.getUriForFile(activity,activity.getPackageName()+".ocr.files",ready),"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
  }catch(RuntimeException e){status.setText("无法打开安装器，请使用浏览器下载");}
 }
}
