package local.ts18.desk;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.webkit.*;
import android.media.audiofx.Visualizer;
import android.Manifest;
import org.json.JSONArray;

import local.ts18.mediacheck.CloudCaption;

public class Desk extends Activity {
 Vehicle vehicle;
 volatile int soundSamples;
 int jsErrors;
 String systemBars(){
  android.view.WindowInsets insets=web.getRootWindowInsets();
  return " topInset="+(insets==null?-1:insets.getSystemWindowInsetTop())+
   " bottomInset="+(insets==null?-1:insets.getSystemWindowInsetBottom())+
   " webWidth="+web.getWidth()+" webHeight="+web.getHeight();
 }
 @Override public void dump(String prefix,java.io.FileDescriptor fd,java.io.PrintWriter out,String[] args){
  if(vehicle!=null)out.println("TS18_CHECK foreground="+live+" web="+vehicle.ready+systemBars()+" jsErrors="+jsErrors+
   " service="+(vehicle.bound!=null)+" source="+vehicle.source+" bt="+vehicle.bt+
   " fftInterval="+fftInterval+" slowFrames="+slowFrames+" advancing="+caption.playing(SystemClock.elapsedRealtime())+" trackChanges="+caption.changes+" lyricUpdates="+caption.lines+" seeks="+caption.seeks+
   " id3="+vehicle.packets+" fft="+soundSamples+" fixes="+vehicle.fixes+" gps="+vehicle.listening+
   " limitDb="+(vehicle.maps.hasLimits())+" limitVisible="+(vehicle.limit>0)+" light="+vehicle.light+" errors="+vehicle.errors+" tuner="+vehicle.tuner.diagnostic()+" map="+vehicle.maps.status);
 }
 void js(String fn,String arg){if(live&&vehicle.ready)web.evaluateJavascript("window."+fn+" && "+fn+"("+arg+")",null);}
 void refreshFix(){vehicle.refresh();}
 @Override public void onBackPressed(){web.evaluateJavascript("window.homeAction && homeAction()",null);}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);onBackPressed();}

 static final String PREFIX="com.unisound.intent.action.";
 final Handler handler=new Handler(Looper.getMainLooper());
 final CloudCaption caption=new CloudCaption();
 WebView web;
 long retryFFT,lastDispatch;
 String lastMedia="";
 volatile SpectrumPump pump;
 static final int FFT_INTERVAL=17;
 int fftInterval=FFT_INTERVAL;
 volatile int slowFrames;

 boolean live;
 Visualizer mix;
 byte[] fft;

 final int[] lo=new int[64],hi=new int[64],peaks=new int[64];

 KickDetector kicks;
 void prepareBands(){
  double rate=mix.getSamplingRate()/1000.0;
  if(rate<8000)rate=48000;
  kicks=new KickDetector(fft.length,rate);
  // Logarithmic spacing from the first resolvable frequency.
  for(int i=0;i<64;i++){
   double start=Math.max(45,rate/fft.length)*Math.pow(16000/Math.max(45,rate/fft.length),i/64.0);
   double end=Math.max(45,rate/fft.length)*Math.pow(16000/Math.max(45,rate/fft.length),(i+1)/64.0);
   lo[i]=Math.max(1,Math.min(fft.length/2-1,(int)(start*fft.length/rate)));
   hi[i]=Math.max(lo[i]+1,Math.min(fft.length/2,(int)(end*fft.length/rate)));
  }

 }
 void beginFFT(){
  if(!live||mix!=null||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=0)return;
  try{
   mix=new Visualizer(0);
   int[] size=Visualizer.getCaptureSizeRange();
   fft=new byte[Math.max(size[0],Math.min(size[1],1024))];
   if(mix.getEnabled()||mix.setCaptureSize(fft.length)!=0||mix.setEnabled(true)!=0){endFFT();return;}
   prepareBands();handler.post(sample);
  }catch(RuntimeException e){endFFT();}
 }
 final Runnable releaseIdle=()->{
  if(live&&mix!=null&&!caption.playing(SystemClock.elapsedRealtime())){endFFT();retryFFT=0;}
 };
 void endFFT(){
  handler.removeCallbacks(releaseIdle);
  handler.removeCallbacks(sample);
  pump=null;
  if(mix!=null){Visualizer old=mix;fftWorker.execute(old::release);}
  mix=null;fft=null;
  web.evaluateJavascript("window.useFFT && useFFT(null)",null);
 }
 final Runnable sample=new Runnable(){
  public void run(){
   if(!live||mix==null)return;
   try{
    long now=SystemClock.elapsedRealtime();
    if(!caption.playing(now)||vehicle.calls!=0||vehicle.source==1){
     pump=null;
     web.evaluateJavascript("window.stopSpectrum && stopSpectrum()",null);
     if(!handler.hasCallbacks(releaseIdle))handler.postDelayed(releaseIdle,5000);
     return;
    }
    handler.removeCallbacks(releaseIdle);
    if(pump==null){
     pump=new SpectrumPump();
     fftWorker.execute(pump);
    }
    // Playback state is owned by the main thread, not the capture clock.
    handler.postDelayed(this,150);
   }catch(RuntimeException e){endFFT();}
  }
 };
 final java.util.concurrent.ScheduledExecutorService fftWorker=java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
 final class SpectrumPump implements Runnable {
  final Visualizer source=mix;
  final byte[] buffer=fft;
  final int[] low=lo.clone(),high=hi.clone();
  final KickDetector detector=kicks;
  private StringBuilder pending;
  private int strongest;
  private long strongestAt;
  // Keep the newest spectrum and only the strongest recent onset between draws.
  synchronized void offer(StringBuilder bands,int onset,long now){
   if(pending!=null)slowFrames++;
   pending=bands;
   if(onset>=strongest||now-strongestAt>80||bands.length()==1){
    strongest=onset;
    strongestAt=now;
   }
  }
  synchronized String take(){
   lastRead=SystemClock.elapsedRealtime();
   if(pending==null)return null;
   StringBuilder frame=pending;
   pending=null;
   if(frame.length()>1)frame.append(',').append(lastRead-strongestAt<=80?strongest:0);
   strongest=0;
   return frame.append(']').toString();
  }
  volatile long lastRead;
  long lastWake;
  int quiet;
  boolean sentSilence;
  public void run(){
   if(pump!=this)return;
   long started=SystemClock.elapsedRealtime();
   try{
    if(source.getFft(buffer)!=0)throw new IllegalStateException();
    byte[] fft=buffer;
    java.util.Arrays.fill(peaks,0);
    for(int i=0;i<64;i++){
     for(int j=low[i];j<high[i];j++){
      int a=fft[j*2],b=fft[j*2+1];
      peaks[i]=Math.max(peaks[i],a*a+b*b);
     }
    }
    int max=0;
    StringBuilder data=new StringBuilder("[");
    for(int i=0;i<64;i++){
     max=Math.max(max,peaks[i]);
     if(i>0)data.append(',');
     data.append(Math.round(Math.sqrt(peaks[i])));
     peaks[i]=0;
    }
    int onset=detector.sample(fft,started);
    boolean silent=max<4;
    if(pump!=this)return;
    if(!silent)soundSamples++;
    quiet=silent?quiet+1:0;
    if(!silent||(!sentSilence&&quiet>=2)){
     if(silent)data.setLength(1);
     offer(data,silent?0:onset,started);
     long now=SystemClock.elapsedRealtime();
     if(silent||sentSilence||now-Math.max(lastWake,lastRead)>120){
      lastWake=now;
      handler.post(()->{if(pump==this)web.evaluateJavascript("window.spectrumReady && spectrumReady()",null);});
     }
     sentSilence=silent;
    }
    long elapsed=SystemClock.elapsedRealtime()-started;
    if(pump==this)fftWorker.schedule(this,sentSilence?240:Math.max(0,FFT_INTERVAL-elapsed),java.util.concurrent.TimeUnit.MILLISECONDS);
   }catch(RuntimeException ex){handler.post(()->{if(pump==this)endFFT();});}
  }
 }
 @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
  if(code==1){if(caption.playing(SystemClock.elapsedRealtime()))beginFFT();vehicle.listen();}
 }

 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  // Leave the navigation keys, indicators and notification shade to TS18 SystemUI.
  getWindow().setStatusBarColor(0xff0c1827);
  if(!getPreferences(0).contains("english"))
   getPreferences(0).edit().putBoolean("english",!getPreferences(0).getBoolean("asked",false)).apply();
  vehicle=new Vehicle(this);web=new WebView(this);web.addJavascriptInterface(vehicle,"Vehicle");
  WebSettings settings=web.getSettings();
  settings.setJavaScriptEnabled(true);
  settings.setAllowFileAccess(false);
  settings.setAllowContentAccess(false);
  settings.setBlockNetworkLoads(true);
  web.addJavascriptInterface(new Controls(),"Car");
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onConsoleMessage(ConsoleMessage message){
    if(message.messageLevel()==ConsoleMessage.MessageLevel.ERROR)jsErrors++;
    return true;
   }
  });
  web.setWebViewClient(new WebViewClient(){
   @Override public void onPageFinished(WebView view,String url){vehicle.ready=true;lastMedia=null;if(live){vehicle.launcher.refresh();vehicle.loadAssets();vehicle.snapshot();}}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail details){
    if(!isFinishing())recreate();
    return true;
   }
   @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){return true;}
  });
  setContentView(web);
  web.loadUrl("file:///android_asset/index.html");
  if(!getPreferences(0).getBoolean("asked",false)){
   getPreferences(0).edit().putBoolean("asked",true).apply();
   requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.ACCESS_FINE_LOCATION},1);
  }
 }
 final Runnable poll=new Runnable(){
  public void run(){
   if(!live)return;
   try{if(!caption.playing(SystemClock.elapsedRealtime())||SystemClock.elapsedRealtime()-lastDispatch>1100)sendBroadcast(new Intent(PREFIX+"GET_ID3_INFO").setPackage("com.tw.bt"));}
   catch(SecurityException ignored){}
   handler.postDelayed(this,1500);
  }
 };
 final BroadcastReceiver receiver=new BroadcastReceiver(){
  public void onReceive(Context context,Intent i){
   if(!live||vehicle.bt==0||vehicle.bt==1)return;
   try{
    String t=i.getStringExtra("musicTitle"),a=i.getStringExtra("musicArtist");
    int pos=i.getIntExtra("musicProgress",-1),len=i.getIntExtra("musicDuration",-1);
    vehicle.packets++;long now=SystemClock.elapsedRealtime();
    String[] fields=caption.update(t,a,pos,len,now);
    if(mix==null&&vehicle.ready&&caption.playing(now)&&now>=retryFFT){
     retryFFT=now+5000;beginFFT();
    }
    if(mix!=null&&pump==null&&caption.playing(now)&&!handler.hasCallbacks(sample)){
     handler.post(sample);
    }
    JSONArray data=new JSONArray().put(fields[0]).put(fields[1]).put(fields[2])
     .put(caption.position()).put(caption.duration()).put(caption.playing(now));
    String payload=data.toString();
    if(!vehicle.ready||payload.equals(lastMedia)&&now-lastDispatch<1200)return;
    lastDispatch=now;lastMedia=payload;
    web.evaluateJavascript("window.receive && receive("+payload+")",null);
   }catch(RuntimeException ignored){}
  }
 };
 @Override protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(result==RESULT_OK&&data!=null)vehicle.maps.picker.result(code,data.getData());
 }
 @Override protected void onStart(){
  super.onStart();live=true;web.onResume();web.resumeTimers();bindControls();vehicle.start();
  registerReceiver(receiver,new IntentFilter(PREFIX+"SEND_ID3_INFO"));poll.run();
 }
 @Override protected void onStop(){
  live=false;vehicle.stop();unbindControls();endFFT();handler.removeCallbacks(poll);unregisterReceiver(receiver);
  caption.reset();lastMedia="";retryFFT=0;
  web.evaluateJavascript("window.receive && receive(null);window.callEvent && callEvent([0, '']);window.position && position([null,null,null,null,'等待定位'])",null);
  web.onPause();web.pauseTimers();super.onStop();
 }
 volatile IBinder command;
 boolean bound;
 final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
 private final ServiceConnection connection=new ServiceConnection(){
  public void onServiceConnected(ComponentName n,IBinder b){if(live){command=b;vehicle.connect(b);}}
  public void onServiceDisconnected(ComponentName n){command=null;vehicle.bound=null;vehicle.tuner.enable(false);vehicle.source=-1;vehicle.push("audioSource",-1);}
  public void onBindingDied(ComponentName n){vehicle.bound=null;unbindControls();}
 };
 void bindControls(){
  Intent i=new Intent("com.tw.service.xt.CommandService.Bind").setClassName("com.tw.service.xt","com.tw.service.xt.CommandService");
  try{bound=bindService(i,connection,BIND_AUTO_CREATE);}catch(SecurityException e){bound=false;}
 }
 void unbindControls(){if(bound)unbindService(connection);bound=false;command=null;}
 boolean english(){return getPreferences(0).getBoolean("english",true);}
 void notifyUser(String msg){handler.post(()->{if(live)android.widget.Toast.makeText(this,msg,android.widget.Toast.LENGTH_SHORT).show();});}
 class Controls {
  @JavascriptInterface public String takeSpectrum(){
   SpectrumPump current=pump;
   if(current==null)return null;
   return current.take();
  }
  @JavascriptInterface public String loadMix(){
   return getSharedPreferences("visualizer",MODE_PRIVATE).getString("overrides","{}");
  }
  @JavascriptInterface public boolean saveMix(String data){
   if(data==null||data.length()>4096)return false;
   try{
    new org.json.JSONObject(data);
    return getSharedPreferences("visualizer",MODE_PRIVATE).edit().putString("overrides",data).commit();
   }catch(Exception e){return false;}
  }
  @JavascriptInterface public void transport(String action){
   // Original ITWCommandAidl vended on this TS18. Never request a source change.
   int code="prev".equals(action)?24:"next".equals(action)?25:"toggle".equals(action)?23:0;
   if(code==0)return;
   handler.post(()->{
    if(!live)return;
    IBinder service=command;
    if(service==null){notifyUser(english()?"Bluetooth service disconnected":"原厂蓝牙控制服务未连接");return;}
    worker.execute(()->{
     if(service!=command)return;
     Parcel data=Parcel.obtain(),reply=Parcel.obtain();
     try{
      String descriptor="com.tw.service.xt.aidl.ITWCommandAidl";
      if(!descriptor.equals(service.getInterfaceDescriptor())){notifyUser(english()?"Incompatible factory service":"原厂接口版本不匹配");return;}
      data.writeInterfaceToken(descriptor);
      if(service.transact(code,data,reply,0))reply.readException();
      else notifyUser(english()?"Bluetooth controls unavailable":"原厂蓝牙控制不可用");
     }catch(RemoteException|RuntimeException e){notifyUser(english()?"Bluetooth command failed":"原厂蓝牙指令未能送达");}
     finally{data.recycle();reply.recycle();}
    });
   });
  }
  @JavascriptInterface public void open(int i){
   handler.post(()->{
    if(!live)return;
    String[] apps=Launcher.DEFAULTS;
    if(i<0||i>=apps.length)return;
    Intent intent=getPackageManager().getLaunchIntentForPackage(apps[i]);
    try{if(intent!=null)startActivity(intent);else notifyUser(english()?"App not found":"未找到应用入口");}
    catch(RuntimeException e){notifyUser(english()?"Cannot open factory app":"无法打开原厂应用");}
   });
  }
 }
 @Override protected void onDestroy(){vehicle.maps.release();worker.shutdown();fftWorker.shutdown();web.resumeTimers();web.destroy();super.onDestroy();}
}
