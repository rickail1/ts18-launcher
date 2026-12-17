package local.ts18.desk;
import android.app.AlertDialog;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;

final class ImportPicker {
 private static final int ROAD=310, LIMIT=311;
 final Offline m;
 volatile boolean removing;
 private Uri selected;
 private boolean road;
 ImportPicker(Offline maps){m=maps;}
 Desk host(){return m.host;}
 String tr(String zh,String en){return host().english()?en:zh;}
 void pick(boolean roads){
  if(m.online||removing||m.fetching.get())return;
  Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{host().startActivityForResult(intent,roads?ROAD:LIMIT);}
  catch(ActivityNotFoundException missing){
   try{host().startActivityForResult(intent.setAction(Intent.ACTION_GET_CONTENT),roads?ROAD:LIMIT);}
   catch(RuntimeException e){host().notifyUser(tr("系统没有可用的文件选择器","No file picker available"));}
  }catch(RuntimeException e){host().notifyUser(tr("无法打开文件选择器","Cannot open file picker"));}
 }
 void result(int code,Uri uri){
  if(code!=ROAD&&code!=LIMIT||uri==null)return;
  if(!"content".equals(uri.getScheme())){host().notifyUser(tr("无法读取此文件","Cannot access this file"));return;}
  selected=uri;road=code==ROAD;if(host().live)resume();
 }
 void resume(){
  if(selected==null||m.online||!m.fetching.compareAndSet(false,true))return;
  Uri uri=selected;selected=null;boolean roads=road;
  m.status="正在读取文件";host().vehicle.health();
  m.down.execute(()->install(uri,roads));
 }
 void progress(String message)throws IOException{
  if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
  m.status=message;
 }
 void install(Uri uri,boolean roads){
  File temp=m.file("import.tmp"),output=m.file("import.building");
  boolean activate=false;
  try{
   android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
   ContentResolver resolver=host().getContentResolver();
   String name;long size=-1;
   try(Cursor c=resolver.query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){
    if(c==null||!c.moveToFirst())throw new IOException("metadata");
    name=c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));
    int i=c.getColumnIndex(OpenableColumns.SIZE);
    if(i>=0&&!c.isNull(i))size=c.getLong(i);
   }
   if(name==null)throw new IOException("extension");
   boolean key;
   try(InputStream in=resolver.openInputStream(uri)){
    if(in==null)throw new IOException("input");
    key=LocalMaps.copy(in,name,size,roads,temp,this::progress);
   }
   progress("正在校验");
   if(key){
    m.io.submit(()->{
     if(!m.prefs.edit().putBoolean("sourceEnabled",true).commit())throw new IOException("save");
     m.closeRoads();m.online=true;SpeedLimits.release(m.imported);m.imported=null;m.local=null;
     m.loadGrids();m.status=m.onlineStatus();m.changed();return true;
    }).get();
    activate=true;
   }else if(roads){
    LocalMaps next=new LocalMaps(temp);
    m.io.submit(()->{
     m.closeRoads();LocalMaps.replace(temp,m.localRoad);m.local=next;return true;
    }).get();
   }else{
    LimitBuilder.build(temp,output,m.file("limit-work"),p->progress("整理限速 "+p+"%"),true);
    SpeedLimits next=SpeedLimits.open(output);
    try{
     if(next.coverage==null)throw new IOException("grid");
     LocalMaps.replace(output,m.localGrid);
    }catch(Exception e){next.close();throw e;}
    SpeedLimits.release(m.imported);m.imported=next;
   }
   if(!key){
    m.status=m.localStatus();
    host().notifyUser(tr("导入成功，可以移除外部存储","Import complete. You can remove the drive."));
    m.changed();
   }
  }catch(Exception|OutOfMemoryError e){
   String cause=e.getMessage();
   m.status="space".equals(cause)||cause!=null&&cause.contains("ENOSPC")?"空间不足":
    "extension".equals(cause)?(roads?"请选择 .map":"请选择 .osm.pbf"):"导入失败，请检查文件和可用空间";
   host().notifyUser(host().english()?"空间不足".equals(m.status)?"Not enough space":"Import failed. Check file and storage.":m.status);
  }finally{
   temp.delete();output.delete();m.fetching.set(false);
   boolean start=activate;
   host().handler.post(()->{
    if(start){m.pending=true;m.check(true);}
    if(host().live)host().vehicle.health();
   });
  }
 }
 void confirm(String key){
  boolean source=key.equals("removeSource"),roads=key.equals("removeRoad");
  if(m.online!=source||removing||(!source&&m.fetching.get()))return;
  String question=source?tr("卸载 AU 并删除其下载数据？本地导入的数据会保留。","Remove AU and its downloads? Local imports will be kept."):
   roads?tr("删除已导入的路网？保留限速数据。","Delete the imported map? Speed limits will be kept."):
   tr("删除已导入的限速数据？保留路网。","Delete imported speed limits? The map will be kept.");
  new AlertDialog.Builder(host()).setMessage(question).setNegativeButton(tr("取消","Cancel"),null)
   .setPositiveButton(tr("删除","Remove"),(dialog,id)->remove(source,roads)).show();
 }
 void remove(boolean source,boolean roads){
  if(m.online!=source||removing||(!source&&m.fetching.get()))return;
  removing=true;m.pending=false;m.fetching.set(true);m.status="正在删除";
  if(m.connection!=null)m.downCancel(m.connection);
  m.down.execute(()->{
   try{
    m.io.submit(()->{
     if(source){
      if(!m.prefs.edit().clear().putBoolean("sourceEnabled",false).commit())throw new IOException();
      m.closeRoads();m.online=false;for(SpeedLimits g:m.grids)SpeedLimits.release(g);m.grids=new SpeedLimits[m.regions.length];m.count=0;
      m.verified=false;m.checked=0;
      m.loadLocal();
      delete(m.active,m.part,m.backup);
      for(String r:m.regions)delete(m.file(r+".grid"),m.file(r+".pbf.part"),m.file(r+".building"));
     }else{
      if(roads){m.closeRoads();delete(m.localRoad);m.local=null;}
      else{delete(m.localGrid);SpeedLimits.release(m.imported);m.imported=null;}
      m.status=m.localStatus();
     }
     return true;
    }).get();
   }catch(Exception e){m.status="删除未完成";}
   finally{removing=false;m.fetching.set(false);m.changed();}
  });
 }
 private void delete(File... files)throws IOException{
  for(File f:files)if(f.exists()&&!f.delete())throw new IOException();
 }
}
