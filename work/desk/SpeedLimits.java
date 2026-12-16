package local.ts18.desk;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Immutable road grid. Each 10-byte segment has four signed microdegree
 * offsets and two unsigned directional limits. Zero is an unknown road. */
final class SpeedLimits {
 private final int[] keys, offsets;
 private final ByteBuffer data;
 static int hash(int key){return key*0x9e3779b1&0x7fffffff;}
 private int cells,bytes;
 static SpeedLimits open(File file)throws IOException{
  try(FileInputStream in=new FileInputStream(file)){
   long size=in.getChannel().size();
   if(size<12||size>500000000)throw new IOException("limit size");
   return new SpeedLimits(in.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_ONLY,0,size));
  }
 }
 SpeedLimits(ByteBuffer mapped) throws IOException {
  ByteBuffer in=mapped.asReadOnlyBuffer();
  int footer=in.limit()-12;
  if(footer>=0&&in.getInt(footer)==0x41554c31){
   cells=in.getInt(footer+4);bytes=in.getInt(footer+8);
   if(cells<=100||bytes<=0||bytes%10!=0||bytes+8L*cells!=footer)throw new IOException("grid size");
   int last=-1,prev=-1;
   for(int i=bytes;i<footer;i+=8){
    int key=in.getInt(i),offset=in.getInt(i+4);
    if(key<=last||offset<=prev||offset>=bytes||offset%10!=0||(i==bytes&&offset!=0))throw new IOException("grid index");
    last=key;prev=offset;
   }
   data=in;keys=offsets=null;return;
  }
  if(in.remaining()<12||in.getInt()!=0x53414c32)throw new IOException("mapped version");
  int count=in.getInt(),size=in.getInt();
  if(count<=0||count>200000||size<=0||size>24000000||in.remaining()!=count*8+size)
   throw new IOException("mapped size");
  keys=new int[count];offsets=new int[count+1];
  for(int i=0;i<count;i++){
   keys[i]=in.getInt();offsets[i]=in.getInt();
   if(offsets[i]<0||offsets[i]>=size||offsets[i]%10!=0||
      (i==0?offsets[i]!=0:keys[i]<=keys[i-1]||offsets[i]<=offsets[i-1]))
    throw new IOException("mapped tile");
  }
  if(size%10!=0)throw new IOException("mapped length");
  offsets[count]=size;
  data=in.slice();
 }
 // Original source format for desktop comparison tests.
 SpeedLimits(InputStream input) throws IOException {
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(input))){
   if(in.readInt()!=0x53414c31)throw new IOException("grid version");
   int count=in.readInt(),size=in.readInt();
   if(count<=0||count>200000||size<=0||size>24000000)throw new IOException("grid size");
   keys=new int[count];offsets=new int[count+1];data=ByteBuffer.allocate(size);
   for(int i=0;i<count;i++){
    keys[i]=in.readInt();
    int n=in.readInt();
    if((i>0&&keys[i]<=keys[i-1])||n<=0||n%10!=0||n>size-offsets[i])throw new IOException("tile");
    in.readFully(data.array(),offsets[i],n);
    offsets[i+1]=offsets[i]+n;
   }
   if(offsets[count]!=size||in.read()!=-1)throw new IOException("grid length");
  }
 }
 int match(double lat,double lon,double bearing,double accuracy){
  if(!(lat>=-39.25&&lat<=-9&&lon>=112&&lon<=154&&accuracy>0&&accuracy<=12&&bearing>=0&&bearing<360))return 0;
  int x=(int)Math.floor(lon*200),y=(int)Math.floor(lat*200);
  int key=x*65536-y,from,to;
  if(keys!=null){
   int tile=Arrays.binarySearch(keys,key);
   if(tile<0)return 0;
   from=offsets[tile];to=offsets[tile+1];
  }else{
   int lo=0,hi=cells;key=hash(key);
   while(lo<hi){
    int mid=(lo+hi)>>>1;
    if(data.getInt(bytes+mid*8)<key)lo=mid+1;else hi=mid;
   }
   int index=bytes+lo*8;
   if(lo==cells||data.getInt(index)!=key)return 0;
   from=data.getInt(index+4);to=lo+1==cells?bytes:data.getInt(index+12);
  }
  double px=lon*1e6-x*5000,py=lat*1e6-y*5000;
  double east=.11132*Math.cos(Math.toRadians(lat));
  double hx=Math.sin(Math.toRadians(bearing)),hy=Math.cos(Math.toRadians(bearing));
  double best=Double.MAX_VALUE,other=best;
  int result=-1;
  for(int i=from;i<to;i+=10){
   double ax=(data.getShort(i)-px)*east,ay=(data.getShort(i+2)-py)*.11132;
   double dx=(data.getShort(i+4)-px)*east-ax,dy=(data.getShort(i+6)-py)*.11132-ay;
   double len=dx*dx+dy*dy;
   if(len==0)continue;
   double t=Math.max(0,Math.min(1,-(ax*dx+ay*dy)/len));
   double d=Math.hypot(ax+t*dx,ay+t*dy);
   if(d>21)continue;
   double dot=(dx*hx+dy*hy)/Math.sqrt(len);
   int value=Math.abs(dot)>.8661?data.get(i+(dot>0?8:9))&255:0;
   // A crossing, unknown neighbour or conflicting zone can veto the match.
   if(d<best){
    if(value!=result)other=best;
    best=d;result=value;
   }else if(value!=result)other=Math.min(other,d);
  }
  return best<=Math.min(10,accuracy+4)&&other>best+Math.max(5,accuracy)&&result>=10&&result<=130&&result%5==0?result:0;
 }
 static final class Filter {
  private long previous=-1;
  private int pending,shown;
  int update(long time,int value){
   if(value==0){previous=-1;pending=shown=0;return 0;}
   if(time==previous)return value==pending?shown:0;
   shown=time>previous&&time-previous<=2500&&pending==value?value:0;
   previous=time;pending=value;
   return shown;
  }
 }
}
