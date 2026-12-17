package local.ts18.desk;

import java.io.*;
import java.nio.file.*;
import java.util.Locale;
import org.mapsforge.core.model.*;

/** Local imports use the same road reader and segment index as network downloads. */
final class LocalMaps {
 interface Progress {void update(String text)throws IOException;}
 static boolean enabled(boolean saved,boolean value,File active,File part,boolean previous){
  return saved?value:active.isFile()||part.isFile()||previous;
 }
 static boolean copy(InputStream in,String name,long size,boolean roads,File tmp,Progress progress)throws IOException{
  String lower=name.toLowerCase(Locale.ROOT);
  if(!lower.endsWith(roads?".map":".osm.pbf"))throw new IOException("extension");
  if(size>0&&tmp.getParentFile().getUsableSpace()<size)throw new IOException("space");
  long total=0,next=0;
  try(FileOutputStream out=new FileOutputStream(tmp)){
   byte[] buf=new byte[131072];
   for(int n;(n=in.read(buf))!=-1;){
    if(n==0||size>=0&&n>size-total)throw new IOException("length");
    if(total>=next){
     progress.update("正在复制"+(size>0?" "+(int)(100.0*total/size)+"%":" "+total/1048576+" MB"));
     next=total+1048576;
     if(tmp.getParentFile().getUsableSpace()<n)throw new IOException("space");
    }
    out.write(buf,0,n);total+=n;
   }
   if(size>=0&&size!=total)throw new IOException("length");
   if(total==0){
    if(roads&&name.equals(Region.ID.toUpperCase(Locale.ROOT)+".map")&&!Region.URL.isEmpty())return true;
    throw new IOException("empty");
   }
   out.getFD().sync();
  }
  return false;
 }
 final BoundingBox box;
 final LatLong center;
 LocalMaps(File f)throws IOException{
  Roads reader=new Roads(f.getPath());
  try{
   if(reader.db.getMapFileInfo().fileSize!=f.length())throw new IOException("length");
   box=reader.db.boundingBox();
   LatLong pos=reader.db.getMapFileInfo().startPosition;
   center=pos!=null&&box.contains(pos)?pos:box.getCenterPoint();
   reader.area(center.latitude,center.longitude);
  }finally{reader.close();}
 }
 boolean overlaps(SpeedLimits g){
  if(g==null||g.coverage==null)return false;
  double[] b=g.coverage;
  return b[1]>=box.minLatitude&&b[0]<=box.maxLatitude&&b[3]>=box.minLongitude&&b[2]<=box.maxLongitude;
 }
 static void replace(File temp,File target)throws IOException{
  Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
 }
}
