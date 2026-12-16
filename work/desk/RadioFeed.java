package local.ts18.desk;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Message;

// One factory status request per activation. No tuning, scanning or polling here.
final class RadioFeed {
 private final Vehicle v;
 private HandlerThread thread;
 private Handler requests;
 private int events,frequencyEvents,stationEvents;
 private volatile int generation;
 private boolean active;
 volatile String status="未监听";
 private int band=-1,freq;
 private final android.util.SparseIntArray stations=new android.util.SparseIntArray();
 RadioFeed(Vehicle vehicle){v=vehicle;}
 void enable(boolean on){
  if(active==on)return;
  active=on;status=on?"连接中":"未监听";
  final int token=++generation;
  band=-1;freq=events=frequencyEvents=stationEvents=0;stations.clear();
  requests=null;
  if(thread!=null){thread.quitSafely();thread=null;}
  if(!on)return;
  // Some factory builds create a Handler during initialization and require a Looper.
  thread=new HandlerThread("DeskRadio"){
   @Override public void run(){
    try{super.run();}finally{closeDevice(device);}
   }
   private Object device;
   @Override protected void onLooperPrepared(){
    if(token!=generation)return;
    String stage="加载接口";
    try{
     Class<?> type=Class.forName("android.tw.john.TWUtil");
     stage="创建接口";
     device=type.getConstructor(int.class).newInstance(1);
     stage="订阅";
     Object result=type.getMethod("open",short[].class).invoke(device,(Object)new short[]{1025,1026});
     if(!Integer.valueOf(0).equals(result)){
      report(token,"订阅失败 "+result);quitSafely();return;
     }
     Handler listener=new Handler(Looper.getMainLooper(),m->{
      if(token==generation&&v.h.live&&v.source==1)accept(m);
      return true;
     });
     stage="注册监听";
     type.getMethod("addHandler",String.class,Handler.class).invoke(device,"DeskRadio",listener);
     stage="启动监听";
     type.getMethod("start").invoke(device);
     if(token!=generation)return;
     // Same two-argument snapshot request as the factory RadioModel startup.
     // The separate three-argument 1026 command would tune to a station.
     Handler queue=new Handler(Looper.myLooper(),m->{
      if(token==generation)request(device,token);
      return true;
     });
     v.h.handler.post(()->{if(token==generation)requests=queue;});
     if(token==generation)request(device,token);
    }catch(Exception|LinkageError ex){
     Throwable cause=ex.getCause()==null?ex:ex.getCause();
     report(token,stage+"失败 "+cause.getClass().getSimpleName());
     quitSafely();
    }
   }
  };
  thread.start();
 }
 private void request(Object device,int token){
  try{
   device.getClass().getMethod("write",int.class,int.class).invoke(device,1025,255);
   report(token,"已请求，暂无回传");
  }catch(Exception|LinkageError ex){
   Throwable cause=ex.getCause()==null?ex:ex.getCause();
   report(token,"请求状态失败 "+cause.getClass().getSimpleName());
  }
 }
 private void report(int token,String text){
  v.h.handler.post(()->{
   if(token!=generation||!active||!v.h.live)return;
   if(freq<=0&&stations.size()==0)status=text;
   publish();
  });
 }
 void retry(){
  if(!active||v.source!=1)return;
  Handler queue=requests;
  if(queue!=null){
   queue.removeMessages(1);
   if(queue.sendEmptyMessage(1))return;
  }
  enable(false);enable(true);publish();
 }
 String diagnostic(){
  return status+" 回调 "+events+" 频率 "+frequencyEvents+" 台表 "+stationEvents;
 }
 private void closeDevice(Object stream){
  if(stream==null)return;
  Class<?> type=stream.getClass();
  try{type.getMethod("removeHandler",String.class).invoke(stream,"DeskRadio");}catch(Exception|LinkageError ignored){}
  for(String op:new String[]{"stop","close"})try{type.getMethod(op).invoke(stream);}catch(Exception|LinkageError ignored){}
 }
 private void accept(Message m){
  events++;
  int a=m.arg1,b=m.arg2;
  if(m.what==1025&&a==1){
   if(b==band)return;
   if(band!=-1){freq=0;stations.clear();}
   band=b>=0&&b<=2?b:-1;
  }else if(m.what==1025&&a==2){
   frequencyEvents++;
   if(freq==b)return;
   freq=b;
  }else if(m.what==1026){
   stationEvents++;
   int index=a&255;
   // Factory messages encode the original station slot in the low byte.
   if(index==255||stations.get(index)==b)return;
   if(b>0)stations.put(index,b);else stations.delete(index);
  }else return;
  status=freq>0?"已收到频率":"等待频率";
  publish();
 }
 private boolean valid(int n){
  return (band==2||band<0&&freq>=500&&freq<=1800)?n>=500&&n<=1800:n>=6500&&n<=11000;
 }
 boolean hasStation(int n){
  return active&&valid(n)&&stations.indexOfValue(n)>=0;
 }
 void publish(){
  if(!active||!v.ready)return;
  org.json.JSONArray row=new org.json.JSONArray();
  for(int i=0;i<stations.size();i++){
   int n=stations.valueAt(i);
   if(valid(n))row.put(n);
  }
  int shownBand=band;
  if(band<0&&freq>=500&&freq<=1800)shownBand=2;
  v.push("radioData",shownBand,freq,row,status);
 }
}
