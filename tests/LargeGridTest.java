package local.ts18.desk;
import java.io.*;
import java.lang.reflect.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.util.*;
public class LargeGridTest{
 public static void main(String[] args)throws Exception{
  File dir=new File(args[0]);
  // Keep actual tile offsets intact and pad only the tail. This is not a country-size dataset.
  Path padded=dir.toPath().resolve("padded.map");
  long logical=5000000001L;
  try(FileChannel f=FileChannel.open(padded,StandardOpenOption.WRITE,StandardOpenOption.CREATE_NEW,StandardOpenOption.SPARSE);
      FileChannel source=FileChannel.open(Path.of("work/maps/adelaide.map"),StandardOpenOption.READ)){
   long done=0;
   while(done<source.size()){
    long n=source.transferTo(done,source.size()-done,f);if(n==0)throw new EOFException();done+=n;
   }
   f.write(ByteBuffer.wrap(new byte[1]),logical-1);
   f.write((ByteBuffer)ByteBuffer.allocate(8).putLong(logical).flip(),28);
  }
  LocalMaps paddedMap=new LocalMaps(padded.toFile());
  assert paddedMap.box.contains(-34.9285,138.6007);
  System.out.println("PASS map reader, sparse padded length "+Files.size(padded));
  // Last cell crosses the signed 32-bit offset boundary. Earlier space is unused in this fixture.
  int key=SpeedLimits.hash(27600*65536+7000);
  for(boolean wide:new boolean[]{false,true}){
   long start=wide?2147483650L:500000010L;
   File grid=new File(dir,"large"+wide);
   try(RandomAccessFile r=new RandomAccessFile(grid,"rw")){
    r.seek(start);
    r.writeShort(0);r.writeShort(-500);r.writeShort(0);r.writeShort(500);r.writeByte(60);r.writeByte(80);
    long base=r.getFilePointer();
    r.writeInt(0);
    if(wide)r.writeLong(0);else r.writeInt(0);
    r.writeInt(key);
    if(wide)r.writeLong(start);else r.writeInt((int)start);
    r.writeInt(wide?0x41554c32:0x41554c31);r.writeInt(2);
    if(wide)r.writeLong(base);else r.writeInt((int)base);
    r.writeInt(-36000000);r.writeInt(-34000000);r.writeInt(137000000);r.writeInt(139000000);r.writeInt(0x4c4f4331);
   }
   SpeedLimits db=SpeedLimits.open(grid);
   assert db.match(-35,138,0,5)==60&&db.match(-35,138,180,5)==80;
   assert db.match(-35,138,90,5)==0;
   System.out.println("PASS grid "+grid.length()+" bytes, forward and reverse");
   db.close();
  }
  Constructor<LimitBuilder> ctor=LimitBuilder.class.getDeclaredConstructor(File.class,LimitBuilder.Progress.class);
  ctor.setAccessible(true);
  LimitBuilder builder=ctor.newInstance(dir,(LimitBuilder.Progress)p->{});
  Method sort=LimitBuilder.class.getDeclaredMethod("sort",File.class,int.class,DataOutputStream.class,OutputStream.class);
  sort.setAccessible(true);
  File bin=new File(dir,"test-bin");
  try(DataOutputStream s=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(bin)))){
   for(int i=0;i<900000;i++){s.writeInt((i%3)<<20);s.writeLong(0);s.writeShort(i%3==1?0:60);}
  }
  ByteArrayOutputStream index=new ByteArrayOutputStream();
  File output=new File(dir,"sorted");
  try(OutputStream o=new BufferedOutputStream(new FileOutputStream(output))){
   sort.invoke(builder,bin,20,new DataOutputStream(index),o);
  }
  ByteBuffer offsets=ByteBuffer.wrap(index.toByteArray());
  assert offsets.remaining()==16&&offsets.getInt()==0&&offsets.getInt()==0&&offsets.getInt()==(2<<20)&&offsets.getInt()==3000000;
  assert output.length()==6000000;
  System.out.println("PASS 12600000-byte sorting bucket with dense cells");
 }
}
