package local.ts18.desk;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.util.*;
import org.json.*;

final class Launcher {
 static final String[] DEFAULTS={"com.google.android.apps.maps","com.tw.bt","com.tw.bt","com.tw.radio","com.tw.eq","com.dofun.carsetting"};
 private final Desk h;
 // Only the worker touches the inventory. Keep aliases distinct, including multiple entries per package.
 private final Map<String,ResolveInfo> entries=new LinkedHashMap<>();
 Launcher(Desk host){h=host;}
 private void send(String fn,JSONArray data){
  String payload=data.toString();
  h.handler.post(()->{if(h.live)h.js(fn,payload);});
 }
 private final BroadcastReceiver packages=new BroadcastReceiver(){
  @Override public void onReceive(Context context,Intent intent){refresh(true);}
 };
 void start(boolean ready){
  IntentFilter changes=new IntentFilter();
  changes.addAction(Intent.ACTION_PACKAGE_ADDED);
  changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
  changes.addAction(Intent.ACTION_PACKAGE_CHANGED);
  changes.addDataScheme("package");
  h.registerReceiver(packages,changes);
  if(ready)refresh(false);
 }
 void stop(){h.unregisterReceiver(packages);}
 void refresh(){refresh(false);}
 private void refresh(boolean invalidate){
  h.worker.execute(()->{
   PackageManager pm=h.getPackageManager();
   JSONArray rows=new JSONArray();
   String eq="";
   Map<String,String> labels=new LinkedHashMap<>();
   try{
    Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    List<ResolveInfo> found=pm.queryIntentActivities(query,0);
    entries.clear();
    for(ResolveInfo r:found){
     ActivityInfo a=r.activityInfo;
     if(a==null||!a.exported||!a.enabled||!a.applicationInfo.enabled)continue;
     if(a.permission!=null&&h.checkSelfPermission(a.permission)!=PackageManager.PERMISSION_GRANTED)continue;
     String id=new ComponentName(a.packageName,a.name).flattenToString();
     if(entries.containsKey(id))continue;
     String label=a.packageName;
     try{CharSequence text=r.loadLabel(pm);if(text!=null&&text.length()>0)label=text.toString();}catch(RuntimeException ignored){}
     labels.put(id,label);entries.put(id,r);
    }
    // The factory radio opens EQ explicitly. Some ROMs omit its launcher filter.
    for(String activity:new String[]{"EQActivity","DSPActivity"})try{
     ComponentName component=new ComponentName(DEFAULTS[4],DEFAULTS[4]+"."+activity);
     ActivityInfo a=pm.getActivityInfo(component,0);
     if(a.exported&&a.enabled&&a.applicationInfo.enabled&&(a.permission==null||h.checkSelfPermission(a.permission)==PackageManager.PERMISSION_GRANTED)){
      eq=component.flattenToString();
      ResolveInfo r=new ResolveInfo();r.activityInfo=a;
      entries.putIfAbsent(eq,r);labels.put(eq,h.english()?"EQ":"音效");break;
     }
    }catch(PackageManager.NameNotFoundException|RuntimeException ignored){}
    List<String> keys=new ArrayList<>(labels.keySet());
    java.text.Collator order=java.text.Collator.getInstance();
    keys.sort((a,b)->order.compare(labels.get(a),labels.get(b)));
    for(String id:keys)rows.put(new JSONArray().put(id).put(labels.get(id)).put(removable(entries.get(id))));
   }catch(RuntimeException ex){h.handler.post(()->h.notifyUser(h.english()?"Cannot load apps":"无法读取应用列表"));}
   JSONArray defaults=new JSONArray();
   for(int i=0;i<5;i++){
    String id="";
    try{
     Intent intent=pm.getLaunchIntentForPackage(DEFAULTS[i]);
     if(intent!=null&&intent.getComponent()!=null)id=intent.getComponent().flattenToString();
    }catch(RuntimeException ignored){}
    if(i==4&&!eq.isEmpty())id=eq;
    if(i==2){
     for(String c:entries.keySet())if(!c.equals(defaults.optString(1))){
      CharSequence name=labels.get(c);
      if(name!=null&&name.toString().matches("(?i)(拨打电话|电话|拨号|dialer|phone)")){id=c;break;}
     }
    }
    defaults.put(id);
   }
   send("launcherReady",new JSONArray().put(rows).put(defaults).put(invalidate));
  });
 }
 void icons(String request){
  h.worker.execute(()->{
   JSONArray ids;
   try{ids=new JSONArray(request);}catch(JSONException bad){return;}
   for(int i=0;i<Math.min(15,ids.length());i++){
    String id=ids.optString(i);
    ResolveInfo entry=entries.get(id);
    String png="";
    if(entry!=null){
     try{
      Drawable icon=entry.loadIcon(h.getPackageManager());
      Bitmap bitmap=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);
      try{
       Canvas canvas=new Canvas(bitmap);
       int width=Math.max(1,icon.getIntrinsicWidth()),height=Math.max(1,icon.getIntrinsicHeight());
       float scale=128f/Math.max(width,height);
       int x=Math.round((128-width*scale)/2),y=Math.round((128-height*scale)/2);
       icon.setBounds(x,y,128-x,128-y);icon.draw(canvas);
       ByteArrayOutputStream out=new ByteArrayOutputStream();
       if(bitmap.compress(Bitmap.CompressFormat.PNG,100,out))png=Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
      }finally{bitmap.recycle();}
     }catch(RuntimeException ignored){}
    }
    send("appIconReady",new JSONArray().put(id).put(png));
   }
  });
 }
 private boolean removable(ResolveInfo entry){
  ApplicationInfo app=entry.activityInfo.applicationInfo;
  return !h.getPackageName().equals(app.packageName)&&(app.flags&ApplicationInfo.FLAG_SYSTEM)==0;
 }
 void manage(String id,boolean uninstall){
  h.worker.execute(()->{
   ResolveInfo entry=entries.get(id);
   if(entry==null||uninstall&&!removable(entry)){
    h.handler.post(()->h.notifyUser(h.english()?"App unavailable or cannot be uninstalled":"该应用不可用或不支持卸载"));return;
   }
   android.net.Uri uri=android.net.Uri.fromParts("package",entry.activityInfo.packageName,null);
   Intent details=new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,uri);
   h.handler.post(()->{
    if(!h.live)return;
    if(uninstall){
     // Android owns the confirmation dialog and performs the removal.
     try{h.startActivity(new Intent(Intent.ACTION_DELETE,uri));return;}
     catch(ActivityNotFoundException|SecurityException ignored){h.notifyUser(h.english()?"Manage this app in App info":"请在应用详情中管理");}
    }
    try{h.startActivity(details);}
    catch(RuntimeException ex){h.notifyUser(h.english()?"Cannot open app info":"无法打开应用详情");}
   });
  });
 }
 void launch(String id){
  h.worker.execute(()->{
   if(!entries.containsKey(id)){h.handler.post(()->h.notifyUser(h.english()?"App unavailable. Choose another app.":"应用不可用，请重新选择"));return;}
   ComponentName c=ComponentName.unflattenFromString(id);
   h.handler.post(()->{
    if(!h.live)return;
    try{
     Intent intent=DEFAULTS[4].equals(c.getPackageName())?new Intent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK):Intent.makeMainActivity(c);
     h.startActivity(intent);
    }
    catch(RuntimeException ex){h.notifyUser(h.english()?"App unavailable. Choose another app.":"应用不可用，请重新选择");refresh();}
   });
  });
 }
}
