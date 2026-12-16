package local.ts18.desk;
import android.content.*;
import android.net.*;
import android.os.StatFs;
import java.io.*;
import java.net.*;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;

final class Offline {
 static final String URL_MAP="https://download.mapsforge.org/maps/v5/australia-oceania/australia.map";
 final Desk host;
 final File active,part,backup,starter;
 final SharedPreferences prefs;
 final ExecutorService io=Executors.newSingleThreadExecutor(),down=Executors.newSingleThreadExecutor();
 volatile String status;
 volatile boolean stopped=true;
 volatile HttpURLConnection connection;
 volatile long checked=0;
 final AtomicBoolean fetching=new AtomicBoolean();
 Roads db;
 double lat0=999,lon0=999;
 volatile int generation=0;
 Offline(Desk h){
  host=h;File dir=h.getNoBackupFilesDir();
  starter=new File(dir,"adelaide14.map");active=new File(dir,"au.map");part=new File(dir,"au.partial");backup=new File(dir,"au.previous");
  prefs=h.getSharedPreferences("maps",0);
  try{MapSwap.recover(active,backup);}catch(IOException ignored){}
  status=active.exists()?"全澳地图已安装":"正在准备内置城区地图";
 }
 void prepare(){
  io.execute(this::loadGrids);
  if(!active.exists())io.execute(()->{
   File tmp=new File(starter.getParentFile(),"starter.tmp");
   try{
    if(starter.length()!=22027054L){
     try(InputStream in=host.getAssets().open("adelaide.map");FileOutputStream out=new FileOutputStream(tmp)){
      byte[] buf=new byte[65536];int n;while((n=in.read(buf))>0)out.write(buf,0,n);
      out.getFD().sync();
     }
     if(tmp.length()!=22027054L)throw new IOException();
     Files.move(tmp.toPath(),starter.toPath(),StandardCopyOption.REPLACE_EXISTING);
    }
    status="内置大阿德路网和限速 · 2026-11";
    host.handler.post(()->{lat0=999;host.refreshFix();});
   }catch(Exception e){status="内置地图不可用";}
  });
 }
 void start(){stopped=false;generation++;lat0=999;check(false);}
 void stop(){stopped=true;if(pending)checked=0;generation++;HttpURLConnection c=connection;if(c!=null)downCancel(c);}
 void downCancel(HttpURLConnection c){new Thread(c::disconnect).start();}
 void release(){stop();down.shutdownNow();io.execute(()->{if(db!=null)db.close();});io.shutdown();}
 void request(double lat,double lon){
  if(stopped||!host.vehicle.ready||(!active.exists()&&!starter.exists())||Math.hypot((lat-lat0)*111320,(lon-lon0)*91000)<380)return;
  lat0=lat;lon0=lon;int id=++generation;
  io.execute(()->{
   if(stopped||id!=generation)return;
   try{
    if(db==null)db=new Roads((active.exists()?active:starter).getPath());
    if(stopped||id!=generation)return;
    String packet=db.area(lat,lon);
    host.handler.post(()->{if(id==generation&&!stopped)host.js("roadData",packet);});
   }catch(Exception e){status="地图读取失败，请重新下载";host.handler.post(()->lat0=999);}
  });
 }
 Network wifi(){
  ConnectivityManager cm=host.getSystemService(ConnectivityManager.class);
  Network n=cm.getActiveNetwork();NetworkCapabilities cap=cm.getNetworkCapabilities(n);
  return cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?n:null;
 }
 static final String[] regions={"south-australia","northern-territory","western-australia","queensland","new-south-wales","victoria"};
 static final String[] labels={"南澳","北领地","西澳","昆州","新州及首都领地","维州"};
 // Coarse bounds only avoid touching distant mapped indexes. Border extracts overlap.
 static final double[][] bounds={{-38.3,-25.9,128.9,141.1},{-26.1,-9,128.9,138.1},{-35.5,-13,112,129.1},
  {-29.4,-9,137.9,154},{-37.7,-27.9,140.9,154},{-39.25,-33.9,140.9,150.2}};
 volatile SpeedLimits[] grids=new SpeedLimits[regions.length];
 File file(String name){return new File(active.getParentFile(),name);}
 File grid(int i){return file(regions[i]+".grid");}
 void loadGrids(){
  SpeedLimits[] next=new SpeedLimits[regions.length];int loaded=0;
  for(int i=0;i<next.length;i++){
   File f=grid(i);
   if(f.exists())try{next[i]=SpeedLimits.open(f);loaded++;}catch(IOException|RuntimeException ignored){}
  }
  grids=next;
  if(loaded<regions.length)prefs.edit().remove("lastAll").apply();
  if(active.exists()&&!fetching.get())status="全澳路网 · 大陆限速 "+loaded+"/6";
 }
 int match(SpeedLimits starterGrid,double lat,double lon,double bearing,double accuracy){
  int answer=0;
  SpeedLimits[] current=grids;
  for(int i=0;i<current.length;i++){
   double[] b=bounds[i];
   if(lat<b[0]||lat>b[1]||lon<b[2]||lon>b[3])continue;
   SpeedLimits db=current[i];
   if(i==0&&db==null)db=starterGrid;
   if(db==null)continue;
   int found=db.match(lat,lon,bearing,accuracy);
   if(found==0)continue;
   if(answer!=0&&answer!=found)return 0;
   answer=found;
  }
  return answer;
 }
 volatile String phase="";
 volatile boolean pending,verified;
 void check(boolean manual){
  if(stopped||fetching.get())return;
  if(manual){pending=true;verified=false;}
  if(!pending&&!prefs.getBoolean("auto",false))return;
  long now=System.currentTimeMillis();
  if(!manual&&now>=checked&&now-checked<60000)return;
  checked=now;
  long last=prefs.getLong("lastAll",0);
  if(!pending&&active.exists()&&now>=last&&now-last<7*86400000L){
   boolean complete=true;
   for(int i=0;i<regions.length;i++)complete&=grid(i).exists();
   if(complete)return;
  }
  Network n=wifi();
  if(n==null){status="等待非计费 Wi-Fi";return;}
  if(!fetching.compareAndSet(false,true))return;
  status="正在检查路网和限速";
  down.execute(()->{
   try{
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
    download(n,pending);
    pending=false;
   }catch(Exception e){
    status=phase+"暂停 · "+("space".equals(e.getMessage())?"空间不足":"可重试")+" · 已安装数据可用";
    android.util.Log.w("TS18Maps",phase,e);
   }finally{connection=null;fetching.set(false);}
  });
 }
 void running()throws InterruptedIOException{
  if(stopped||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
 }
 MapTransfer source(Network net,String url,boolean speed)throws IOException{
  status="检查"+phase;
  return new MapTransfer(new MapTransfer.Network(){
   public HttpURLConnection open(String link,String method)throws IOException{
    running();if(!net.equals(wifi()))throw new IOException("wifi");
    HttpURLConnection c=(HttpURLConnection)net.openConnection(new URL(link));
    c.setConnectTimeout(18000);c.setReadTimeout(35000);c.setRequestMethod(method);
    c.setInstanceFollowRedirects(false);c.setUseCaches(false);
    c.setRequestProperty("Accept-Encoding","identity");connection=c;return c;
   }
   public void progress(long received,long size)throws IOException{
    running();if(!net.equals(wifi()))throw new InterruptedIOException();
    status=phase+"下载 "+(received*100/size)+"%";
   }
  },url,speed);
 }
 void receive(MapTransfer item,File target,long reserve)throws IOException{
  String key="resume."+target.getName();
  String version=item.url+" "+item.etag+" "+item.size;
  if(!version.equals(prefs.getString(key,""))||target.length()>item.size){
   if(target.exists()&&!target.delete())throw new IOException("partial");
   if(!prefs.edit().putString(key,version).commit())throw new IOException("metadata");
  }
  if(new StatFs(target.getParent()).getAvailableBytes()<item.size-target.length()+reserve)throw new IOException("space");
  item.fetch(target);running();
 }
 void download(Network net,boolean manual)throws Exception{
  phase="全澳路网";
  // Discard only unfinished derived files after process death. Keep resumable inputs.
  File scratch=file("limit-work");
  File[] leftovers=scratch.listFiles();
  if(leftovers!=null)for(File f:leftovers)if(f.getName().matches("nodes|index|bin[0-9]+"))f.delete();
  for(String region:regions)file(region+".building").delete();
  if(active.isFile()&&backup.exists()){
   try{MapSwap.verify(active);backup.delete();}catch(IOException e){prefs.edit().remove("installed").commit();}
  }
  MapTransfer map=source(net,URL_MAP,false);
  boolean same=active.length()==map.size&&map.etag.equals(prefs.getString("installed",""));
  if(same&&manual&&!verified){
   status="校验已安装路网";
   String saved=prefs.getString("mapHash","");
   if(!saved.isEmpty())same=saved.equals(MapTransfer.digest(active,"SHA-256"));
   else{
    try{MapSwap.verify(active);}catch(IOException e){same=false;}
    if(same)prefs.edit().putString("mapHash",MapTransfer.digest(active,"SHA-256")).commit();
   }
  }
  if(!same){
   receive(map,part,350000000L);
   status="校验全澳路网";
   String digest=MapTransfer.digest(part,"SHA-256");running();
   io.submit(()->{
    if(db!=null){db.close();db=null;}
    try{MapSwap.install(part,active,backup);}
    catch(IOException e){part.delete();throw e;}
    prefs.edit().putString("installed",map.etag).putString("mapHash",digest).commit();
    backup.delete();starter.delete();
    host.handler.post(()->{lat0=999;host.refreshFix();});return true;
   }).get();
  }
  verified=true;
  for(int i=0;i<regions.length;i++){
   running();
   String r=regions[i];
   phase="限速 "+(i+1)+"/6 "+labels[i];
   MapTransfer item=source(net,"https://download.geofabrik.de/australia-oceania/australia/"+r+"/"+r+"-latest.osm.pbf",true);
   File installed=grid(i),raw=file(r+".pbf.part"),temp=file(r+".building");
   String key="limits.v1."+r;
   if(item.md5.equals(prefs.getString(key,""))&&installed.isFile()&&grids[i]!=null&&
      MapTransfer.digest(installed,"SHA-256").equals(prefs.getString(key+".hash",""))){raw.delete();continue;}
   receive(item,raw,item.size*4+150000000L);
   try{
    LimitBuilder.build(raw,temp,file("limit-work"),p->{running();status=phase+"整理 "+p+"%";});
    SpeedLimits ready=SpeedLimits.open(temp);
    String digest=MapTransfer.digest(temp,"SHA-256");running();
    Files.move(temp.toPath(),installed.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    final int slot=i;
    io.submit(()->{
     SpeedLimits[] next=grids.clone();next[slot]=ready;grids=next;
     host.handler.post(()->{host.vehicle.confirmed.update(0,0);host.refreshFix();});
     return true;
    }).get();
    prefs.edit().putString(key,item.md5).putString(key+".hash",digest).commit();
    raw.delete();
   }finally{temp.delete();}
  }
  prefs.edit().putLong("lastAll",System.currentTimeMillis()).commit();
  status="全澳路网和大陆限速已就绪 · 6/6";
 }
}
