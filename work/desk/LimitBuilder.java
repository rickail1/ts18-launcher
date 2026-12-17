package local.ts18.desk;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

/** One Geofabrik extract at a time. Scratch nodes live on disk, not in a Java object graph. */
final class LimitBuilder {
 interface Progress {void check(int percent)throws IOException;}
 private static final int MAX=32<<20;
 private static void require(boolean ok)throws IOException{if(!ok)throw new IOException("PBF format");}
 private static final class Msg {
  final byte[] b; int p,end,field;long v;int start,stop;
  Msg(byte[] bytes){this(bytes,0,bytes.length);}
  Msg(byte[] bytes,int a,int z){b=bytes;p=a;end=z;}
  long num()throws IOException{
   long n=0;
   for(int shift=0;shift<64&&p<end;shift+=7){
    int x=b[p++];n|=(long)(x&127)<<shift;if(x>=0)return n;
   }
   throw new IOException("PBF varint");
  }
  long delta()throws IOException{long n=num();return (n>>>1)^-(n&1);}
  boolean next()throws IOException{
   if(p==end)return false;
   int tag=(int)num();field=tag>>>3;start=stop=-1;
   switch(tag&7){
    case 0:v=num();break;
    case 1:p+=8;break;
    case 2:int n=(int)num();require(n>=0&&n<=end-p);start=p;p+=n;stop=p;break;
    case 5:p+=4;break;
    default:throw new IOException("PBF type");
   }
   require(p<=end);return true;
  }
  Msg sub()throws IOException{require(start>=0);return new Msg(b,start,stop);}
  String text(){return new String(b,start,stop-start,StandardCharsets.UTF_8);}
 }
 private static final Set<String> ROADS=new HashSet<>(Arrays.asList("motorway trunk primary secondary tertiary residential unclassified road living_street service track construction".split(" ")));
 final File dir;
 final Progress progress;
 private final DataOutputStream[] bins=new DataOutputStream[128];
 private long[] starts=new long[1024];
 private long count;
 private int pages;
 private long previous;
 private DataOutputStream nodes;
 private ByteBuffer lookup;
 // A fragmented 32-bit address space may not have room for a single node mapping.
 private RandomAccessFile paged;
 private final ByteBuffer[] pagesCache=new ByteBuffer[256];
 private final int[] pageIds=new int[256];
 private final File nodeFile;
 private int west=Integer.MAX_VALUE,east=Integer.MIN_VALUE,south=Integer.MAX_VALUE,north=Integer.MIN_VALUE;
 private boolean local;
 private LimitBuilder(File tmp,Progress check){dir=tmp;progress=check;nodeFile=new File(tmp,"nodes");}
 private File bin(int i){return new File(dir,"bin"+i);}
 static void build(File input,File output,File tmp,Progress check)throws IOException{
  build(input,output,tmp,check,false);
 }
 static void build(File input,File output,File tmp,Progress check,boolean local)throws IOException{
  if(!tmp.isDirectory()&&!tmp.mkdirs())throw new IOException("scratch");
  LimitBuilder job=new LimitBuilder(tmp,check);
  try{
   job.local=local;
   job.parse(input);
   job.finish(output);
  }finally{
   job.lookup=null;
   if(job.paged!=null)job.paged.close();
   new File(tmp,"index").delete();
   if(job.nodes!=null)job.nodes.close();
   job.nodeFile.delete();
   for(int i=0;i<job.bins.length;i++){
    if(job.bins[i]!=null)job.bins[i].close();
    job.bin(i).delete();
   }
  }
 }
 private void parse(File file)throws IOException{
  nodes=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(nodeFile),131072));
  Inflater z=new Inflater();
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
   long read=0,size=file.length();
   while(read<size){
    progress.check((int)(85.0*read/size));
    int len=in.readInt();require(len>0&&len<65536);
    Msg head=new Msg(new byte[len]);in.readFully(head.b);
    String type="";int n=0;
    while(head.next()){if(head.field==1)type=head.text();if(head.field==3)n=(int)head.v;}
    require(n>0&&n<=MAX);
    Msg blob=new Msg(new byte[n]);in.readFully(blob.b);read+=4+len+n;
    if("OSMHeader".equals(type))continue;
    require("OSMData".equals(type));
    int raw=0;Msg block=null;
    while(blob.next()){
     if(blob.field==1)block=blob.sub();
     if(blob.field==2)raw=(int)blob.v;
     if(blob.field==3){
      require(raw>0&&raw<=MAX);
      z.reset();z.setInput(blob.b,blob.start,blob.stop-blob.start);
      byte[] bytes=new byte[raw];require(z.inflate(bytes)==raw&&z.finished());
      block=new Msg(bytes);
     }
    }
    require(block!=null);readBlock(block);
   }
  }catch(DataFormatException e){throw new IOException(e);}finally{z.end();}
  require(lookup!=null);
  lookup=null;if(paged!=null){paged.close();paged=null;}nodeFile.delete();
 }
 private void readBlock(Msg block)throws IOException{
  Msg table=null;
  List<Msg> groups=new ArrayList<>();
  while(block.next()){
   if(block.field==1)table=block.sub();
   if(block.field==2)groups.add(block.sub());
   if(block.field==17)require(block.v==100);
   if(block.field==19||block.field==20)require(block.v==0);
  }
  List<String> strings=null;
  for(Msg g:groups)while(g.next()){
   if(g.field==1)throw new IOException("non-dense nodes");
   if(g.field==2)dense(g.sub());
   if(g.field==3){
    if(lookup==null){
     nodes.close();nodes=null;require(count>0);
     try(FileInputStream f=new FileInputStream(nodeFile)){
      if(nodeFile.length()>Integer.MAX_VALUE)throw new IOException("paged");
      lookup=f.getChannel().map(FileChannel.MapMode.READ_ONLY,0,nodeFile.length());
     }catch(IOException|OutOfMemoryError mappingFailed){
      paged=new RandomAccessFile(nodeFile,"r");
      lookup=ByteBuffer.allocate(0);
     }
    }
    if(strings==null){
     require(table!=null);strings=new ArrayList<>();
     while(table.next())if(table.field==1)strings.add(table.text());
    }
    way(g.sub(),strings);
   }
  }
 }
 private void dense(Msg m)throws IOException{
  Msg ids=null,lat=null,lon=null;
  while(m.next()){
   if(m.field==1)ids=m.sub();if(m.field==8)lat=m.sub();if(m.field==9)lon=m.sub();
  }
  require(ids!=null&&lat!=null&&lon!=null&&nodes!=null);
  long id=0,y=0,x=0;
  while(ids.p<ids.end){
   id+=ids.delta();x+=lon.delta();y+=lat.delta();
   require(x>=-1800000000L&&x<=1800000000L&&y>=-900000000L&&y<=900000000L);
   require(id>previous);previous=id;
   if(count%1024==0){
    if(pages==starts.length)starts=Arrays.copyOf(starts,Math.multiplyExact(pages,2));
    starts[pages++]=id;
   }
   long relative=id-starts[pages-1];require(relative<Integer.MAX_VALUE);
   nodes.writeInt((int)relative);nodes.writeInt((int)Math.rint(x/10.0));nodes.writeInt((int)Math.rint(y/10.0));count++;
  }
 }
 private int find(long id)throws IOException{
  int page=Arrays.binarySearch(starts,0,pages,id);
  if(page<0)page=-page-2;
  require(page>=0);
  long rel=id-starts[page];
  long first=page*1024L;
  int lo=0,hi=(int)Math.min(1024L,count-first)-1;
  if(paged!=null){
   int slot=page&255;
   if(pageIds[slot]!=page+1){
    if(pagesCache[slot]==null)pagesCache[slot]=ByteBuffer.allocate(12288);
    paged.seek(first*12);
    paged.readFully(pagesCache[slot].array(),0,(hi-lo+1)*12);
    pageIds[slot]=page+1;
   }
   lookup=pagesCache[slot];
  }else{lo=(int)first;hi+=lo;}
  while(lo<=hi){
   int mid=(lo+hi)>>>1;
   int key=lookup.getInt(mid*12);
   if(key==rel)return mid*12;
   if(key<rel)lo=mid+1;else hi=mid-1;
  }
  throw new IOException("missing road node");
 }
 static int speed(String s){
  if(s==null||s.length()>12)return 0;
  boolean miles=s.endsWith("mph");
  if(miles)s=s.substring(0,s.length()-3).trim();
  if(s.length()>3)return 0;
  int v=0;for(int i=0;i<s.length();i++){int d=s.charAt(i)-48;if(d<0||d>9)return 0;v=v*10+d;}
  if(miles)return v>=1&&v<=100?150+v:0;
  return v>=10&&v<=130&&v%5==0?v:0;
 }
 private void way(Msg m,List<String> tags)throws IOException{
  Msg keys=null,vals=null,refs=null;
  while(m.next()){
   if(m.field==2)keys=m.sub();if(m.field==3)vals=m.sub();if(m.field==8)refs=m.sub();
  }
  if(keys==null||refs==null||vals==null)return;
  String road=null,base=null,f=null,b=null,one=null;
  boolean skip=false;
  while(keys.p<keys.end){
   String k=tags.get((int)keys.num()),v=tags.get((int)vals.num());
   switch(k){
    case "highway":road=v.endsWith("_link")?v.substring(0,v.length()-5):v;break;
    case "maxspeed":base=v;break;
    case "maxspeed:forward":f=v;break;
    case "maxspeed:backward":b=v;break;
    case "oneway":one=v;break;
    case "junction":skip|="roundabout".equals(v);break;
    case "access":skip|="private".equals(v)||"no".equals(v);break;
    case "school_zone":skip=true;break;
    default:if(k.startsWith("maxspeed:")&&!k.equals("maxspeed:type")&&!k.equals("maxspeed:source"))skip=true;
   }
  }
  if(!ROADS.contains(road))return;
  skip|=road.equals("construction")||road.equals("track");
  int forward=skip||"-1".equals(one)?0:speed(f==null?base:f);
  int back=skip||road.equals("motorway")||"yes".equals(one)||"1".equals(one)||"true".equals(one)?0:speed(b==null?base:b);
  long id=0;int x=0,y=0;boolean previousNode=false;
  while(refs.p<refs.end){
   id+=refs.delta();int addr=find(id);
   int u=lookup.getInt(addr+4),v=lookup.getInt(addr+8);
   if(previousNode)segment(x,y,u,v,forward,back);
   previousNode=true;
   x=u;y=v;
  }
 }
 private void segment(int x,int y,int u,int v,int f,int b)throws IOException{
  if(local){
   west=Math.min(west,Math.min(x,u));east=Math.max(east,Math.max(x,u));
   south=Math.min(south,Math.min(y,v));north=Math.max(north,Math.max(y,v));
   require(east-west<163000000);
  }
  int steps=1+Math.max(Math.abs(u-x),Math.abs(v-y))/4000;
  int a=x,c=y;
  for(int i=1;i<=steps;i++){
   int d=x+(int)Math.rint((u-x)*(double)i/steps),e=y+(int)Math.rint((v-y)*(double)i/steps);
   if(a==d&&c==e)continue;
   for(int ix=Math.floorDiv(Math.min(a,d)-300,5000);ix<=Math.floorDiv(Math.max(a,d)+300,5000);ix++)
    for(int iy=Math.floorDiv(Math.min(c,e)-300,5000);iy<=Math.floorDiv(Math.max(c,e)+300,5000);iy++){
     int key=SpeedLimits.hash(ix*65536-iy),bucket=key>>>24;
     DataOutputStream out=bins[bucket];
     if(out==null)bins[bucket]=out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(bin(bucket))));
     out.writeInt(key);out.writeShort(a-ix*5000);out.writeShort(c-iy*5000);
     out.writeShort(d-ix*5000);out.writeShort(e-iy*5000);out.writeByte(f);out.writeByte(b);
    }
   a=d;c=e;
  }
 }
 private boolean wide;
 private int cells;
 private long bytes;
 private void index(DataOutputStream keys,int key)throws IOException{
  keys.writeInt(key);
  if(wide)keys.writeLong(bytes);else keys.writeInt((int)bytes);
  cells++;
 }
 // Bound working memory, not the input. Subdivide by further hash digits in key order.
 private void sort(File file,int shift,DataOutputStream keys,OutputStream data)throws IOException{
  long length=file.length();require(length%14==0);
  if(length>4L*1024*1024){
   if(shift<0){
    // One exceptionally dense cell. Two passes avoid keeping all its segments in RAM.
    int k=0;boolean known=false;
    for(int pass=0;pass<2;pass++){
     try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
      byte[] row=new byte[10];
      for(long i=0;i<length;i+=14){
       k=in.readInt();in.readFully(row);
       if(pass==0)known|=row[8]!=0||row[9]!=0;
       else{data.write(row);bytes+=10;}
      }
     }
     if(!known)break;
     if(pass==0)index(keys,k);
    }
   }else{
    File[] parts=new File[16];OutputStream[] outputs=new OutputStream[16];
    try{
     try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
      byte[] row=new byte[14];ByteBuffer buf=ByteBuffer.wrap(row);
      for(long i=0;i<length;i+=14){
       if((i&0xffff)==0&&Thread.currentThread().isInterrupted())throw new InterruptedIOException();
       in.readFully(row);int part=(buf.getInt(0)>>>shift)&15;
       if(outputs[part]==null){
        parts[part]=new File(dir,"split"+shift+"_"+part);
        outputs[part]=new BufferedOutputStream(new FileOutputStream(parts[part]));
       }
       outputs[part].write(row);
      }
     }finally{
      IOException error=null;
      for(OutputStream out:outputs)if(out!=null)try{out.close();}catch(IOException ex){error=ex;}
      if(error!=null)throw error;
     }
     file.delete();
     for(File child:parts)if(child!=null)sort(child,shift-4,keys,data);
    }finally{for(File child:parts)if(child!=null)child.delete();}
   }
  }else{
   byte[] raw=new byte[(int)length];
   try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(raw);}
   ByteBuffer buf=ByteBuffer.wrap(raw);long[] order=new long[raw.length/14];
   for(int j=0;j<order.length;j++)order[j]=((long)buf.getInt(j*14)<<32)|(j*14);
   Arrays.sort(order);
   for(int a=0;a<order.length;){
    int k=(int)(order[a]>>>32),z=a;boolean known=false;
    while(z<order.length&&(int)(order[z]>>>32)==k){
     int pos=(int)order[z++];known|=raw[pos+12]!=0||raw[pos+13]!=0;
    }
    if(known){
     index(keys,k);
     for(int j=a;j<z;j++){data.write(raw,(int)order[j]+4,10);bytes+=10;}
    }
    a=z;
   }
  }
  file.delete();
 }
 private void finish(File output)throws IOException{
  File index=new File(dir,"index");
  long records=0;
  for(int i=0;i<bins.length;i++)if(bins[i]!=null){
   bins[i].close();records+=bin(i).length()/14;
  }
  // Keep the original grid layout whenever all offsets are representable.
  wide=records>Integer.MAX_VALUE/10;
  try(DataOutputStream keys=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(index)));
      BufferedOutputStream data=new BufferedOutputStream(new FileOutputStream(output))){
   for(int i=0;i<bins.length;i++){
    progress.check(85+i*14/bins.length);
    if(bins[i]==null)continue;
    bins[i]=null;
    sort(bin(i),20,keys,data);
   }
  }
  require(cells>0&&bytes>0);
  try(FileOutputStream f=new FileOutputStream(output,true);DataOutputStream out=new DataOutputStream(new BufferedOutputStream(f));InputStream in=new FileInputStream(index)){
   byte[] buf=new byte[65536];int n;while((n=in.read(buf))>0)out.write(buf,0,n);
   if(wide){out.writeInt(0x41554c32);out.writeInt(cells);out.writeLong(bytes);}
   else{out.writeInt(0x41554c31);out.writeInt(cells);out.writeInt((int)bytes);}
   // Persist local coverage with the index so a replacement is a single atomic rename.
   if(local){out.writeInt(south);out.writeInt(north);out.writeInt(west);out.writeInt(east);out.writeInt(0x4c4f4331);}
   out.flush();f.getFD().sync();
  }finally{index.delete();}
 }
}
