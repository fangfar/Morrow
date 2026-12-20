package cn.courselens;

import android.app.Activity;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class UpdateDownload {
 private final String[] urls;
 private final ExecutorService pool=Executors.newFixedThreadPool(3);
 private volatile boolean cancelled;

 UpdateDownload(RemoteConfig c){urls=routes(c.versionName,c.downloadUrl(false));}
 static String[] routes(String version,String primary){
  if(version.matches("[0-9]+([.][0-9]+)+")){
   String name="Morrow-"+version+".apk";
   String site="https://morrow.xvyan.cn/downloads/"+name;
   String git=RemoteConfig.REPOSITORY+"/releases/download/v"+version+"/"+name;
   if(primary.equals(site)||primary.equals(git))return new String[]{primary,primary.equals(site)?git:site};
  }
  return new String[]{primary};
 }

 void start(Activity activity,Consumer<String> open){
  pool.execute(()->{
   try{
    int line=urls.length==1?0:choose(pool,this::probe,3000);
    activity.runOnUiThread(()->{if(!cancelled)open.accept(urls[line]);});
   }catch(InterruptedException ignored){Thread.currentThread().interrupt();}
   finally{pool.shutdownNow();}
  });
 }
 void cancel(){cancelled=true;pool.shutdownNow();}

 interface Probe {void read(int line)throws IOException;}
 static int choose(ExecutorService pool,Probe probe,long timeout)throws InterruptedException{
  CompletionService<Integer> race=new ExecutorCompletionService<>(pool);
  long end=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(timeout);
  for(int i=0;i<2;i++){
   int line=i;
   race.submit(()->{probe.read(line);return line;});
  }
  for(int i=0;i<2;i++){
   Future<Integer> result=race.poll(end-System.nanoTime(),TimeUnit.NANOSECONDS);
   if(result==null)break;
   try{return result.get();}catch(ExecutionException ignored){}
  }
  return 0;
 }

 private void probe(int line)throws IOException{
  HttpURLConnection h=connect(line);
  try(DataInputStream in=new DataInputStream(h.getInputStream())){
   if(in.readUnsignedByte()!='P'||in.readUnsignedByte()!='K')throw new IOException();
   in.readFully(new byte[65534]);
  }finally{h.disconnect();}
 }
 private HttpURLConnection connect(int index)throws IOException{
  URL url=new URL(urls[index]);
  for(int i=0;i<5;i++){
   HttpURLConnection h=(HttpURLConnection)url.openConnection();
   h.setInstanceFollowRedirects(false);h.setUseCaches(false);
   h.setConnectTimeout(2500);h.setReadTimeout(2500);
   h.setRequestProperty("Accept-Encoding","identity");
   h.setRequestProperty("Range","bytes=0-65535");
   try{
    int code=h.getResponseCode();
    if(code==200||code==206)return h;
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
}
