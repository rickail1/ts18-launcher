package local.ts18.desk;

import java.util.*;
import org.mapsforge.core.model.*;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.datastore.*;

final class Roads {
 static String tag(List<Tag> tags,String key){
  for(Tag t:tags)if(t.key.equals(key))return t.value;
  return "";
 }
 static String quote(String s){
  StringBuilder b=new StringBuilder("\"");
  for(int i=0;i<s.length();i++){
   char c=s.charAt(i);
   if(c=='"'||c=='\\')b.append('\\');
   if(c>=32&&c!=0x2028&&c!=0x2029)b.append(c);
  }
  return b.append('"').toString();
 }
 static int rank(String h){
  if(h.startsWith("motorway")||h.startsWith("trunk"))return 4;
  if(h.startsWith("primary")||h.startsWith("secondary"))return 3;
  if(h.startsWith("tertiary")||h.equals("unclassified"))return 2;
  if(h.equals("residential")||h.equals("living_street")||h.equals("road"))return 1;
  return 0;
 }
 static final byte Z=14;
 final MapFile db;
 final LinkedHashMap<Long,MapReadResult> cache=new LinkedHashMap<Long,MapReadResult>(16,.75f,true){
  protected boolean removeEldestEntry(Map.Entry<Long,MapReadResult> e){return size()>12;}
 };
 Roads(String path){db=new MapFile(path,"en");}
 void close(){db.close();cache.clear();}
 String area(double lat,double lon){
  if(!db.boundingBox().contains(lat,lon))return "null";
  int x=MercatorProjection.longitudeToTileX(lon,Z),y=MercatorProjection.latitudeToTileY(lat,Z);
  double east=111320*Math.cos(Math.toRadians(lat));
  StringBuilder out=new StringBuilder(80000);out.append('[').append(lat).append(',').append(lon).append(",[");
  boolean comma=false;
  for(int u=x-1;u<=x+1;u++)for(int v=y-1;v<=y+1;v++){
   long key=((long)u<<32)|v;
   MapReadResult tile=cache.get(key);
   if(tile==null){tile=db.readMapData(new Tile(u,v,Z,256));if(tile==null)continue;cache.put(key,tile);}
   for(PointOfInterest poi:tile.pois){
    String name=tag(poi.tags,"name");if(name.isEmpty()||tag(poi.tags,"place").isEmpty())continue;
    if(comma)out.append(',');comma=true;
    out.append("[0,").append(quote(name)).append(",\"\",").append(Math.round((poi.position.longitude-lon)*east)).append(',').append(Math.round((lat-poi.position.latitude)*111320)).append(']');
   }
   for(Way w:tile.ways){
    int r=rank(tag(w.tags,"highway"));if(r==0)continue;
    for(LatLong[] line:w.latLongs){
     if(line.length<2)continue;
     int minX=Integer.MAX_VALUE,minY=minX,maxX=Integer.MIN_VALUE,maxY=maxX;
     StringBuilder path=new StringBuilder();int px=999999,py=999999;
     for(LatLong pt:line){
      int i=(int)Math.round((pt.longitude-lon)*east),j=(int)Math.round((lat-pt.latitude)*111320);
      if(i==px&&j==py)continue;
      path.append(',').append(i).append(',').append(j);px=i;py=j;
      minX=Math.min(minX,i);maxX=Math.max(maxX,i);minY=Math.min(minY,j);maxY=Math.max(maxY,j);
     }
     if(minX>2300||maxX< -2300||minY>2300||maxY< -2300||(minX==maxX&&minY==maxY))continue;
     if(comma)out.append(',');comma=true;
     out.append('[').append(r).append(',').append(quote(tag(w.tags,"name"))).append(',').append(quote(tag(w.tags,"ref"))).append(path).append(']');
    }
   }
  }
  return out.append("]]").toString();
 }
}
