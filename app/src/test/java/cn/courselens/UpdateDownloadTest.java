package cn.courselens;

import java.io.IOException;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class UpdateDownloadTest {
 @Test public void sameVersionRoutes(){
  String site="https://morrow.xvyan.cn/downloads/Morrow-3.2.1.apk";
  String git="https://github.com/fangfar/Morrow/releases/download/v3.2.1/Morrow-3.2.1.apk";
  assertArrayEquals(new String[]{site,git},UpdateDownload.routes("3.2.1",site));
  assertArrayEquals(new String[]{git,site},UpdateDownload.routes("3.2.1",git));
  assertArrayEquals(new String[]{site},UpdateDownload.routes("3.2.2",site));
 }
 @Test public void chooseWorkingSourceOrDefault()throws Exception{
  ExecutorService pool=Executors.newFixedThreadPool(2);
  try{
   assertEquals(1,UpdateDownload.choose(pool,i->{if(i==0)throw new IOException();},1000));
   assertEquals(0,UpdateDownload.choose(pool,i->{throw new IOException();},1000));
   assertEquals(0,UpdateDownload.choose(pool,i->{try{Thread.sleep(2000);}catch(InterruptedException ignored){}},25));
  }finally{pool.shutdownNow();}
 }
}
