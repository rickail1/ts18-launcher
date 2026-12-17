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
 final Desk host;
 final File active,part,backup,localRoad,localGrid;
 volatile boolean online;
 volatile LocalMaps local;
 volatile SpeedLimits imported;
 volatile int count;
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
  String store=Region.STORAGE.isEmpty()?"maps":"maps-"+Region.STORAGE;
  if(!Region.STORAGE.isEmpty()){dir=new File(dir,store);dir.mkdirs();}
  active=new File(dir,Region.ID+".map");part=new File(dir,Region.ID+".partial");backup=new File(dir,Region.ID+".previous");
  localRoad=file("user.map");localGrid=file("user.grid");
  prefs=h.getSharedPreferences(store,0);
  try{MapSwap.recover(active,backup);}catch(IOException ignored){}
  online=LocalMaps.enabled(prefs.contains("sourceEnabled"),prefs.getBoolean("sourceEnabled",false),
   active,part,prefs.contains("installed")||prefs.contains("lastAll")||prefs.getBoolean("auto",false));
  if(!prefs.contains("sourceEnabled"))prefs.edit().putBoolean("sourceEnabled",online).apply();
  status=online?"AU · 正在读取地图":"正在读取本地数据";
 }
 void prepare(){
  io.execute(()->{
   file("import.tmp").delete();file("import.building").delete();
   if(online)loadGrids();else loadLocal();
  });
 }
 void loadLocal(){
  local=null;SpeedLimits.release(imported);imported=null;
  try{if(localRoad.isFile())local=new LocalMaps(localRoad);}catch(Exception ignored){}
  try{if(localGrid.isFile())imported=SpeedLimits.open(localGrid);}catch(Exception ignored){}
  status=localStatus();
  changed();
 }
 String localStatus(){
  return "路网 "+(local!=null?"已安装":localRoad.isFile()?"读取失败":"未导入")+" · 限速 "+
   (imported==null?(localGrid.isFile()?"读取失败":"未导入"):local==null?"已保存，等待路网":local.overlaps(imported)?"已安装":"范围不符，未启用");
 }
 boolean hasMap(){return online?active.isFile():local!=null;}
 void closeRoads(){if(db!=null){db.close();db=null;}}
 void changed(){
  host.handler.post(()->{
   generation++;lat0=999;host.vehicle.confirmed.update(0,0);
   if(host.live){host.js("roadData","null");host.refreshFix();host.vehicle.health();}
  });
 }
 final ImportPicker picker=new ImportPicker(this);
 void start(){stopped=false;generation++;lat0=999;picker.resume();check(false);}
 void stop(){stopped=true;if(pending)checked=0;generation++;HttpURLConnection c=connection;if(c!=null)downCancel(c);}
 void downCancel(HttpURLConnection c){new Thread(c::disconnect).start();}
 void release(){stop();down.shutdownNow();io.execute(()->{closeRoads();SpeedLimits.release(imported);for(SpeedLimits g:grids)SpeedLimits.release(g);});io.shutdown();}
 void request(double lat,double lon){
  if(stopped||!host.vehicle.ready||!hasMap()||Math.hypot((lat-lat0)*111320,(lon-lon0)*91000)<380)return;
  lat0=lat;lon0=lon;int id=++generation;
  io.execute(()->{
   if(stopped||id!=generation)return;
   try{
    if(db==null)db=new Roads((online?active:localRoad).getPath());
    if(stopped||id!=generation)return;
    String packet=db.area(lat,lon);
    host.handler.post(()->{if(id==generation&&!stopped)host.js("roadData",packet);});
   }catch(Exception e){status="地图读取失败，请更换地图";host.handler.post(()->lat0=999);}
  });
 }
 Network wifi(){
  ConnectivityManager cm=host.getSystemService(ConnectivityManager.class);
  Network n=cm.getActiveNetwork();NetworkCapabilities cap=cm.getNetworkCapabilities(n);
  return cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?n:null;
 }
 static final String[] regions=Region.IDS;
 static final double[][] bounds=Region.BOUNDS;
 volatile SpeedLimits[] grids=new SpeedLimits[regions.length];
 File file(String name){return new File(active.getParentFile(),name);}
 File grid(int i){return file(regions[i]+".grid");}
 void loadGrids(){
  SpeedLimits[] next=new SpeedLimits[regions.length];int loaded=0;
  for(int i=0;i<next.length;i++){
   File f=grid(i);
   if(f.exists())try{next[i]=SpeedLimits.open(f);loaded++;}catch(IOException|RuntimeException ignored){}
  }
  for(SpeedLimits g:grids)SpeedLimits.release(g);
  grids=next;count=loaded;
  if(loaded<regions.length)prefs.edit().remove("lastAll").apply();
  if(!fetching.get()&&!pending)status=onlineStatus();
  host.handler.post(()->{if(host.live)host.vehicle.health();});
 }
 boolean hasLimits(){return online?count>0:imported!=null;}
 String onlineStatus(){
  return active.isFile()?"路网已安装 · 限速 "+count+"/"+regions.length:"尚未下载";
 }
 int match(double lat,double lon,double bearing,double accuracy){
  if(!online){
   LocalMaps map=local;SpeedLimits grid=imported;
   return map!=null&&grid!=null&&map.box.contains(lat,lon)?grid.match(lat,lon,bearing,accuracy):0;
  }
  int answer=0;
  SpeedLimits[] current=grids;
  for(int i=0;i<bounds.length;i++){
   double[] b=bounds[i];
   if(lat<b[0]||lat>b[1]||lon<b[2]||lon>b[3])continue;
   SpeedLimits db=current[i];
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
  if(picker.removing||!online||Region.URL.isEmpty()||stopped||fetching.get())return;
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
   }finally{connection=null;fetching.set(false);host.handler.post(()->{if(host.live)host.vehicle.health();});}
  });
 }
 void running()throws InterruptedIOException{
  if(picker.removing||!online||stopped||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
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
    status=phase+"下载 "+((int)(100.0*received/size))+"%";
   }
  },url,speed);
 }
 void receive(MapTransfer item,File target)throws IOException{
  String key="resume."+target.getName();
  String version=item.url+" "+item.etag+" "+item.size;
  if(!version.equals(prefs.getString(key,""))||target.length()>item.size){
   if(target.exists()&&!target.delete())throw new IOException("partial");
   if(!prefs.edit().putString(key,version).commit())throw new IOException("metadata");
  }
  if(new StatFs(target.getParent()).getAvailableBytes()<item.size-target.length())throw new IOException("space");
  item.fetch(target);running();
 }
 void download(Network net,boolean manual)throws Exception{
  phase=Region.NAME+"路网";
  // Discard only unfinished derived files after process death. Keep resumable inputs.
  File scratch=file("limit-work");
  File[] leftovers=scratch.listFiles();
  if(leftovers!=null)for(File f:leftovers)if(f.getName().matches("nodes|index|bin[0-9]+|split[0-9]+_[0-9]+"))f.delete();
  for(String region:regions)file(region+".building").delete();
  if(active.isFile()&&backup.exists()){
   try{MapSwap.verify(active);backup.delete();}catch(IOException e){prefs.edit().remove("installed").commit();}
  }
  MapTransfer map=source(net,Region.URL,false);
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
   receive(map,part);
   status="校验"+Region.NAME+"路网";
   String digest=MapTransfer.digest(part,"SHA-256");running();
   io.submit(()->{
    if(db!=null){db.close();db=null;}
    try{MapSwap.install(part,active,backup);}
    catch(IOException e){part.delete();throw e;}
    prefs.edit().putString("installed",map.etag).putString("mapHash",digest).commit();
    backup.delete();
    host.handler.post(()->{lat0=999;host.refreshFix();});return true;
   }).get();
  }
  verified=true;
  for(int i=0;i<regions.length;i++){
   running();
   String r=regions[i];
   phase="限速 "+(i+1)+"/"+regions.length+" "+Region.LABELS[i];
   MapTransfer item=source(net,Region.BASE+r+"/"+r+"-latest.osm.pbf",true);
   File installed=grid(i),raw=file(r+".pbf.part"),temp=file(r+".building");
   String key="limits.v1."+r;
   if(item.md5.equals(prefs.getString(key,""))&&installed.isFile()&&grids[i]!=null&&
      MapTransfer.digest(installed,"SHA-256").equals(prefs.getString(key+".hash",""))){raw.delete();continue;}
   receive(item,raw);
   try{
    LimitBuilder.build(raw,temp,file("limit-work"),p->{running();status=phase+"整理 "+p+"%";});
    SpeedLimits ready=SpeedLimits.open(temp);
    String digest;
    try{
     digest=MapTransfer.digest(temp,"SHA-256");running();
     LocalMaps.replace(temp,installed);
    }catch(Exception e){ready.close();throw e;}
    final int slot=i;
    io.submit(()->{
     SpeedLimits[] next=grids.clone();
     SpeedLimits previous=next[slot];next[slot]=ready;grids=next;
     SpeedLimits.release(previous);
     int loaded=0;for(SpeedLimits g:next)if(g!=null)loaded++;count=loaded;
     host.handler.post(()->{host.vehicle.confirmed.update(0,0);host.refreshFix();});
     return true;
    }).get();
    prefs.edit().putString(key,item.md5).putString(key+".hash",digest).commit();
    raw.delete();
   }finally{temp.delete();}
  }
  prefs.edit().putLong("lastAll",System.currentTimeMillis()).commit();
  status=onlineStatus();
 }
}
