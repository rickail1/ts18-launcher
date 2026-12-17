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
 double[] coverage;
 boolean contains(double lat,double lon){
  return coverage==null||(lat>=coverage[0]&&lat<=coverage[1]&&lon>=coverage[2]&&lon<=coverage[3]);
 }
 // Old indexes stay memory mapped when possible. Large indexes are read in pages.
 private RandomAccessFile disk;
 private long base;
 private int stride;
 private static final int PAGE=16384;
 private byte[] page;
 private long pageStart=-1;
 private int pageSize;
 static SpeedLimits open(File file)throws IOException{
  long size=file.length();
  if(size<12)throw new IOException("limit size");
  if(size<=Integer.MAX_VALUE){
   try(FileInputStream in=new FileInputStream(file)){
    ByteBuffer mapped=in.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_ONLY,0,size);
    if(!isWide(mapped))return new SpeedLimits(mapped);
   }catch(IOException|OutOfMemoryError ex){/* Try a paged reader if address space is fragmented. */}
  }
  RandomAccessFile f=new RandomAccessFile(file,"r");
  try{return new SpeedLimits(f);}
  catch(IOException|RuntimeException|Error e){f.close();throw e;}
 }
 static boolean isWide(ByteBuffer b){
  int end=b.limit();
  if(end>=36&&b.getInt(end-4)==0x4c4f4331)end-=20;
  return end>=16&&b.getInt(end-16)==0x41554c32&&b.getInt(end-12)!=0x41554c31;
 }
 SpeedLimits(RandomAccessFile f)throws IOException{
  keys=offsets=null;data=null;disk=f;
  long end=f.length();
  f.seek(end-4);
  if(f.readInt()==0x4c4f4331){
   end-=20;f.seek(end);coverage=new double[4];
   for(int i=0;i<4;i++)coverage[i]=f.readInt()/1e6;
  }
  f.seek(end-12);
  boolean wide=f.readInt()!=0x41554c31;
  if(wide){
   f.seek(end-16);if(f.readInt()!=0x41554c32)throw new IOException("grid version");
  }
  cells=f.readInt();base=wide?f.readLong():f.readInt();stride=wide?12:8;
  if(cells<=0||base<=0||base%10!=0||base!=end-(wide?16:12)-(long)cells*stride)throw new IOException("grid size");
  page=new byte[PAGE];
  long previous=-1;int last=-1;
  for(int i=0;i<cells;i++){
   long at=base+(long)i*stride;
   int key=diskInt(at);long offset=offset(at);
   if(key<=last||offset<=previous||offset>=base||offset%10!=0||i==0&&offset!=0)throw new IOException("grid index");
   previous=offset;last=key;
  }
 }
 private int octet(long pos)throws IOException{
  if(pos<pageStart||pos>=pageStart+pageSize){
   long start=pos&-((long)PAGE);
   disk.seek(start);
   int len=(int)Math.min(PAGE,disk.length()-start);
   pageSize=0;disk.readFully(page,0,len);pageStart=start;pageSize=len;
  }
  return page[(int)(pos-pageStart)]&255;
 }
 private int diskInt(long p)throws IOException{
  return octet(p)<<24|octet(p+1)<<16|octet(p+2)<<8|octet(p+3);
 }
 private long offset(long at)throws IOException{
  return stride==8?diskInt(at+4):((long)diskInt(at+4)<<32)|(diskInt(at+8)&0xffffffffL);
 }
 synchronized void close(){
  if(disk!=null)try{disk.close();}catch(IOException ignored){}
 }
 static void release(SpeedLimits grid){if(grid!=null)grid.close();}
 SpeedLimits(ByteBuffer mapped) throws IOException {
  ByteBuffer in=mapped.asReadOnlyBuffer();
  int end=in.limit();
  if(end>=32&&in.getInt(end-4)==0x4c4f4331&&in.getInt(end-32)==0x41554c31){
   coverage=new double[4];
   for(int i=0;i<4;i++)coverage[i]=in.getInt(end-20+i*4)/1e6;
   in.limit(end-20);
  }
  int footer=in.limit()-12;
  if(footer>=0&&in.getInt(footer)==0x41554c31){
   cells=in.getInt(footer+4);bytes=in.getInt(footer+8);
   if(cells<=0||bytes<=0||bytes%10!=0||bytes+8L*cells!=footer)throw new IOException("grid size");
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
  if(!contains(lat,lon)||!(lat>=-85&&lat<=85&&lon>=-180&&lon<=180&&accuracy>0&&accuracy<=12&&bearing>=0&&bearing<360))return 0;
  int x=(int)Math.floor(lon*200),y=(int)Math.floor(lat*200);
  int key=x*65536-y,from,to;
  if(disk!=null)return pagedMatch(hash(key),x,y,lat,lon,bearing,accuracy);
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
  try{return segments(from,to,x,y,lat,lon,bearing,accuracy);}
  catch(IOException e){return 0;}
 }
 private synchronized int pagedMatch(int key,int x,int y,double lat,double lon,double bearing,double accuracy){
  try{
   int lo=0,hi=cells;
   while(lo<hi){
    int mid=(lo+hi)>>>1;
    if(diskInt(base+(long)mid*stride)<key)lo=mid+1;else hi=mid;
   }
   long at=base+(long)lo*stride;
   if(lo==cells||diskInt(at)!=key)return 0;
   return segments(offset(at),lo+1==cells?base:offset(at+stride),x,y,lat,lon,bearing,accuracy);
  }catch(IOException ex){return 0;}
 }
 private short coord(long p)throws IOException{
  return disk==null?data.getShort((int)p):(short)(octet(p)<<8|octet(p+1));
 }
 private int segments(long from,long to,int x,int y,double lat,double lon,double bearing,double accuracy)throws IOException{
  double px=lon*1e6-x*5000,py=lat*1e6-y*5000;
  double east=.11132*Math.cos(Math.toRadians(lat));
  double hx=Math.sin(Math.toRadians(bearing)),hy=Math.cos(Math.toRadians(bearing));
  double best=Double.MAX_VALUE,other=best;
  int result=-1;
  for(long i=from;i<to;i+=10){
   double ax=(coord(i)-px)*east,ay=(coord(i+2)-py)*.11132;
   double dx=(coord(i+4)-px)*east-ax,dy=(coord(i+6)-py)*.11132-ay;
   double len=dx*dx+dy*dy;
   if(len==0)continue;
   double t=Math.max(0,Math.min(1,-(ax*dx+ay*dy)/len));
   double d=Math.hypot(ax+t*dx,ay+t*dy);
   if(d>21)continue;
   double dot=(dx*hx+dy*hy)/Math.sqrt(len);
   long p=i+(dot>0?8:9);
   int value=Math.abs(dot)>.8661?(disk==null?data.get((int)p)&255:octet(p)):0;
   // A crossing, unknown neighbour or conflicting zone can veto the match.
   if(d<best){
    if(value!=result)other=best;
    best=d;result=value;
   }else if(value!=result)other=Math.min(other,d);
  }
  return best<=Math.min(10,accuracy+4)&&other>best+Math.max(5,accuracy)&&((result>=10&&result<=130&&result%5==0)||(result>150&&result<=250))?result:0;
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
