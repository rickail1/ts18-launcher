package local.ts18.desk;
import android.Manifest;
import android.content.*;
import android.content.pm.*;
import android.location.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import org.json.*;
import java.util.*;
final class Vehicle implements LocationListener {
 final Desk h;
 final Launcher launcher;
 final RadioFeed tuner=new RadioFeed(this);
 final LocationManager gps;
 final Offline maps;
 final SharedPreferences prefs;
 Location last;
 final SpeedLimits.Filter confirmed=new SpeedLimits.Filter();
 int limit;
 int limitFor(Location l,Integer speed){
  if(speed==null||speed<8||!l.hasBearing()||
     (l.hasBearingAccuracy()&&!(l.getBearingAccuracyDegrees()<=25)))return 0;
  return maps.match(l.getLatitude(),l.getLongitude(),l.getBearing(),l.getAccuracy());
 }
 float heading=Float.NaN;
 boolean listening,ready;
 int source=-1,bt=-1,calls=0,packets,fixes,errors,reverse=-1,sleep=-1;
 String caller="",lastProblem="",light="unknown";
 long fixAt;
 volatile IBinder bound;
 static final String CMD="com.tw.service.xt.aidl.ITWCommandAidl",CB="com.tw.service.xt.aidl.ITWCommandCallbackAidl";
 Vehicle(Desk host){
  h=host;launcher=new Launcher(h);gps=h.getSystemService(LocationManager.class);maps=new Offline(h);prefs=h.getSharedPreferences("desktop",0);
  light=prefs.getString("lamp","unknown");
 }
 boolean loaded;
 void loadAssets(){
  if(loaded||!h.live||!ready)return;
  loaded=true;
  maps.prepare();
 }
 void push(String fn,Object... fields){h.js(fn,new JSONArray(Arrays.asList(fields)).toString());}
 void start(){
  IntentFilter f=new IntentFilter();
  for(String a:new String[]{"net.easyconn.navi.night","net.easyconn.navi.daytime","com.zjinnova.zlink.action.OUT_DARK_START","com.zjinnova.zlink.action.OUT_DARK_STOP",Desk.PREFIX+"SEND_CALL_INFO",Intent.ACTION_SCREEN_ON})f.addAction(a);
  h.registerReceiver(rx,f);launcher.start(ready);maps.start();loadAssets();listen();snapshot();h.handler.post(tick);
  try{h.sendBroadcast(new Intent("net.easyconn.navi.checkstatus").setPackage("com.tw.service.xt"));h.sendBroadcast(new Intent(Desk.PREFIX+"GET_CALL_INFO").setPackage("com.tw.bt"));}catch(RuntimeException ignored){}
 }
 void stop(){
  h.handler.removeCallbacks(tick);h.unregisterReceiver(rx);launcher.stop();maps.stop();if(listening)gps.removeUpdates(this);
  limit=confirmed.update(0,0);listening=false;last=null;heading=Float.NaN;caller="";calls=0;source=bt=-1;
  tuner.enable(false);disconnect();
 }
 void listen(){
  if(!h.live||listening||gps==null||h.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=0)return;
  try{gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,800,0,this,Looper.getMainLooper());listening=true;}
  catch(RuntimeException e){lastProblem="定位服务不可用";}
 }
 long nextHealth;
 int callbacks;
 String gpsState="尚无回调";
 Location mapCenter;
 void staticMap(String reason){
  if(!ready)return;
  if(mapCenter==null&&listening){
   for(String provider:new String[]{"gps","network","passive"})try{
    Location cached=gps.getLastKnownLocation(provider);
    if(cached!=null&&!cached.isFromMockProvider()&&cached.hasAccuracy()&&cached.getAccuracy()<=3000&&
       (mapCenter==null||cached.getElapsedRealtimeNanos()>mapCenter.getElapsedRealtimeNanos()))mapCenter=cached;
   }catch(RuntimeException ignored){}
  }
  LocalMaps info=maps.local;
  if(!maps.hasMap()||(!maps.online&&info==null)){
   push("position",null,null,null,null,reason,null,0,null,null);
   return;
  }
  boolean cached=mapCenter!=null&&(maps.online||info.box.contains(mapCenter.getLatitude(),mapCenter.getLongitude()));
  double y=cached?mapCenter.getLatitude():maps.online?Region.CENTER[0]:info.center.latitude;
  double x=cached?mapCenter.getLongitude():maps.online?Region.CENTER[1]:info.center.longitude;
  push("position",null,null,null,null,reason+(cached?" · 上次位置":" · 预览"),null,0,y,x);
  maps.request(y,x);
 }
 final Runnable tick=new Runnable(){public void run(){
  if(!h.live)return;
  boolean previouslyListening=listening;listen();
  if(listening!=previouslyListening&&last==null)refresh();
  long now=SystemClock.elapsedRealtime();
  if(last!=null&&(now-fixAt>4500||(limit!=0&&now-fixAt>2200)))refresh();
  if(now>=nextHealth){maps.check(false);health();nextHealth=now+5000;}
  if(h.command==null&&!h.bound)h.bindControls();
  h.handler.postDelayed(this,1000);
 }};
 long headingAt;
 public void onLocationChanged(Location l){
  if(!h.live)return;
  callbacks++;
  if(!l.hasAccuracy()||!(l.getAccuracy()<=65)||l.isFromMockProvider()){
   gpsState=l.isFromMockProvider()?"模拟定位":!l.hasAccuracy()?"缺少精度":"精度不足 "+Math.round(l.getAccuracy())+"m";
   last=null;refresh();return;
  }
  long at=l.getElapsedRealtimeNanos()/1000000;
  long now=SystemClock.elapsedRealtime();
  if(at<=0||at>now){
   long age=System.currentTimeMillis()-l.getTime();
   if(age>=0&&age<=4500)at=now-age;
  }
  if(at<=fixAt||!Fix.timely(now,at)){gpsState="时间异常或过期";return;}
  gpsState="精度 "+Math.round(l.getAccuracy())+"m";
  mapCenter=l;
  last=l;fixAt=at;fixes++;
  if(l.hasBearing()&&l.hasSpeed()){
   float next=Fix.heading(Float.NaN,l.getBearing(),l.getSpeed(),l.hasBearingAccuracy()?l.getBearingAccuracyDegrees():0);
   if(!Float.isNaN(next)){heading=next;headingAt=at;}
  }
  refresh();
 }
 public void onProviderEnabled(String p){if(last==null)refresh();}
 public void onProviderDisabled(String p){last=null;refresh();}
 public void onStatusChanged(String p,int s,Bundle b){}
 void refresh(){
  if(!h.live)return;
  Location l=last;
  if(l==null||!Fix.timely(SystemClock.elapsedRealtime(),fixAt)){
   limit=confirmed.update(0,0);last=null;heading=Float.NaN;staticMap(!listening?"定位未就绪":gps.isProviderEnabled("gps")?"等待 GPS":"定位已关闭");return;
  }
  Integer speed=l.hasSpeed()?Fix.speed(l.getSpeed(),l.getAccuracy(),l.hasSpeedAccuracy()?l.getSpeedAccuracyMetersPerSecond():0):null;
  limit=confirmed.update(fixAt,SystemClock.elapsedRealtime()-fixAt<=2200?limitFor(l,speed):0);
  push("position",l.getLatitude(),l.getLongitude(),speed,Float.isNaN(heading)?null:heading,maps.hasMap()?"道路匹配中":"未导入地图",l.getAccuracy(),limit,null,null,fixAt,SystemClock.elapsedRealtime()-fixAt,fixAt-headingAt<=2000);
  maps.request(l.getLatitude(),l.getLongitude());
 }
 void snapshot(){
  maps.lat0=999;refresh();push("audioSource",source);tuner.publish();push("callEvent",calls,caller);push("illumination",light);health();
 }
 void health(){
  ConnectivityManager cm=h.getSystemService(ConnectivityManager.class);
  NetworkCapabilities cap=cm.getNetworkCapabilities(cm.getActiveNetwork());
  push("health",bt,cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),bound!=null,maps.status,packets,fixes,errors,lastProblem+"　GPS 回调 "+callbacks+" · "+gpsState,light,source,h.mix!=null,maps.prefs.getBoolean("auto",false),tuner.diagnostic(),maps.online,maps.localRoad.isFile(),maps.localGrid.isFile(),maps.fetching.get(),maps.active.isFile());
 }
 void call(int state,String name,String number){
  if(state<0||state>3)return;
  calls=state;caller=state==0?"":name==null||name.trim().isEmpty()?number==null?(h.english()?"Unknown caller":"未知来电"):number:name;
  push("callEvent",calls,caller);
 }
 final BroadcastReceiver rx=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
  String a=i.getAction();if(!h.live||a==null)return;
  if(a.equals(Intent.ACTION_SCREEN_ON)){snapshot();return;}
  if(a.equals(Desk.PREFIX+"SEND_CALL_INFO")){call(i.getIntExtra("state",-1),i.getStringExtra("callName"),i.getStringExtra("callNumber"));return;}
  light=a.endsWith("night")||a.endsWith("START")?"night":"day";
  prefs.edit().putString("lamp",light).apply();push("illumination",light);
 }};
 final Binder callback=new Binder(){
  protected boolean onTransact(int n,Parcel p,Parcel q,int flags)throws RemoteException{
   if(n==INTERFACE_TRANSACTION){q.writeString(CB);return true;}
   if(n<1||n>8)return false;
   p.enforceInterface(CB);
   final IBinder session=bound;
   if(n==8){
    Bundle b=p.readInt()!=0?Bundle.CREATOR.createFromParcel(p):null;
    if(b!=null&&"Source_recieve".equals(b.getString("action"))){
     int v=b.getInt("SourceValue",-1);
     h.handler.post(()->{if(h.live&&session==bound){source=v;push("audioSource",v);tuner.enable(v==1);}});
    }
   }else{
    int v=p.readInt();String name=n==4?p.readString():null,num=n==4?p.readString():null;
    h.handler.post(()->{
     if(!h.live||session!=bound)return;
     if(n==4)call(v,name,num);
     if(n==5){bt=v;if(bt!=2){call(0,"","");h.js("receive","null");h.caption.reset();h.lastMedia="";}}
     if(n==6)reverse=v;
     if(n==7){sleep=v;maps.lat0=999;refresh();}
    });
   }
   if(q!=null)q.writeNoException();return true;
  }
 };
 void transact(IBinder s,int n){transact(s,n,0);}
 void transact(IBinder s,int n,int channel){
  Parcel p=Parcel.obtain(),q=Parcel.obtain();
  try{
   if(s==null||!CMD.equals(s.getInterfaceDescriptor()))return;
   p.writeInterfaceToken(CMD);
   if(n==1||n==2)p.writeStrongBinder(callback);
   if(n==15)p.writeInt(channel);
   if(n==67){
    Bundle b=new Bundle();b.putString("project","system");b.putString("action","source_request");p.writeInt(1);b.writeToParcel(p,0);
   }
   if(!s.transact(n,p,q,0))throw new IllegalStateException();
   q.readException();
  }catch(Exception e){h.handler.post(()->{errors++;lastProblem="服务请求 "+n+" 未完成";});}
  finally{p.recycle();q.recycle();}
 }
 void connect(IBinder s){
  bound=s;h.worker.execute(()->{for(int n:new int[]{1,67,28})if(bound==s)transact(s,n);});
 }
 void disconnect(){
  IBinder s=bound;bound=null;if(s!=null)h.worker.execute(()->transact(s,2));
 }
 @JavascriptInterface public void action(String key){
  h.handler.post(()->{
   if(!h.live)return;
   switch(key){
    case "radioRetry":tuner.retry();return;
    case "homes":settings(Settings.ACTION_HOME_SETTINGS);return;
    case "location":settings(Settings.ACTION_LOCATION_SOURCE_SETTINGS);return;
    case "permissions":try{h.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+h.getPackageName())));}catch(Exception ignored){}return;
    case "language":
     if(maps.fetching.get()){h.notifyUser(h.english()?"Wait for the map operation to finish":"请等待地图任务完成");return;}
     h.getPreferences(0).edit().putBoolean("english",!h.english()).apply();
     ready=false;h.web.reload();return;
    case "roadFile":maps.picker.pick(true);return;
    case "limitFile":maps.picker.pick(false);return;
    case "removeRoad":case "removeLimits":case "removeSource":maps.picker.confirm(key);return;
    case "update":maps.check(true);health();return;
    case "auto":if(!maps.online)return;boolean val=!maps.prefs.getBoolean("auto",false);maps.prefs.edit().putBoolean("auto",val).apply();if(val){maps.checked=0;maps.check(false);}health();return;
    case "carSettings":settings(Settings.ACTION_SETTINGS);return;
   }
   if(source==1&&key.startsWith("station:")&&key.matches("station:[0-9]{3,5}")){
    int freq=Integer.parseInt(key.substring(8));
    IBinder service=bound;
    if(tuner.hasStation(freq)&&service!=null)h.worker.execute(()->{if(service==bound&&source==1)transact(service,15,freq);});
    return;
   }
   int code="answer".equals(key)&&calls==1?20:"hang".equals(key)&&calls>0?21:"radioNext".equals(key)&&source==1?13:"radioPrev".equals(key)&&source==1?14:"radioBand".equals(key)&&source==1?18:"presetNext".equals(key)&&source==1?11:"presetPrev".equals(key)&&source==1?12:0;
   IBinder s=bound;if(code!=0&&s!=null)h.worker.execute(()->{if(s==bound)transact(s,code);});else h.notifyUser(h.english()?"Service or source not ready":"原厂服务或音源尚未就绪");
  });
 }
 void settings(String a){try{h.startActivity(new Intent(a));}catch(RuntimeException e){h.notifyUser(h.english()?"Open this option in system settings":"请在系统设置中打开此项");}}
 @JavascriptInterface public boolean english(){return h.english();}
 @JavascriptInterface public String getPrefs(){return prefs.getString("shortcuts","{}");}
 @JavascriptInterface public boolean savePrefs(String value){return value.length()<8192&&prefs.edit().putString("shortcuts",value).commit();}
 @JavascriptInterface public void apps(){launcher.refresh();}
 @JavascriptInterface public void icons(String ids){launcher.icons(ids);}
 @JavascriptInterface public void manage(String id,boolean uninstall){launcher.manage(id,uninstall);}
 @JavascriptInterface public void launch(String id){launcher.launch(id);}
}
