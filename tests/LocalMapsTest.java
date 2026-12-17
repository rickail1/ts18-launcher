package local.ts18.desk;

import java.io.*;
import java.nio.file.*;
public final class LocalMapsTest {
 interface Task{void run()throws Exception;}
 static void rejected(Task f)throws Exception{
  try{f.run();throw new AssertionError("expected failure");}catch(IOException|RuntimeException expected){}
 }
 public static void main(String[] args)throws Exception{
  File dir=new File(args[0]),tmp=new File(dir,"in.tmp"),road=new File(dir,"user.map"),pbf=new File(args[1]);
  File grid=new File(dir,"user.grid"),active=new File(dir,"au.map"),part=new File(dir,"au.partial");
  assert !LocalMaps.enabled(false,false,active,part,false);
  assert active.createNewFile();
  assert LocalMaps.enabled(false,false,active,part,false);
  assert !LocalMaps.enabled(true,false,active,part,true);
  assert active.delete();assert part.createNewFile();assert LocalMaps.enabled(false,false,active,part,false);
  assert LocalMaps.copy(InputStream.nullInputStream(),"AU.map",0,true,tmp,x->{});
  rejected(()->LocalMaps.copy(InputStream.nullInputStream(),"au.map",0,true,tmp,x->{}));
  rejected(()->LocalMaps.copy(InputStream.nullInputStream(),"AU.map",0,false,tmp,x->{}));
  rejected(()->LocalMaps.copy(InputStream.nullInputStream(),"AU.map",14,true,tmp,x->{}));
  rejected(()->LocalMaps.copy(new InputStream(){public int read()throws IOException{throw new IOException();}},"AU.map",-1,true,tmp,x->{}));
  for(boolean roads:new boolean[]{false,true}){
   boolean[] reached={false};
   InputStream stop=new InputStream(){public int read()throws IOException{reached[0]=true;throw new IOException("stop");}};
   rejected(()->LocalMaps.copy(stop,roads?"test.map":"test.osm.pbf",roads?5000000001L:800000001L,roads,tmp,x->{}));
   assert reached[0];
  }
  File original=new File("work/maps/adelaide.map");
  try(InputStream in=new FileInputStream(original)){
   assert !LocalMaps.copy(in,"AU.map",original.length(),true,tmp,x->{});
  }
  LocalMaps info=new LocalMaps(tmp);
  LocalMaps.replace(tmp,road);
  assert info.box.contains(-34.9285,138.5997);
  assert !info.box.contains(40,-10);
  try(InputStream in=new FileInputStream(pbf)){
   assert !LocalMaps.copy(in,"local.osm.pbf",pbf.length(),false,tmp,x->{});
  }
  LimitBuilder.build(tmp,grid,new File(dir,"scratch"),x->{},true);
  tmp.delete();
  SpeedLimits db=SpeedLimits.open(grid);
  assert info.overlaps(db);
  assert !db.contains(-34.9285,138.5997-163.84);
  int hits=0;
  for(int i=-100;i<100;i++)for(int h=0;h<360;h+=15)if(db.match(-34.9285+i*.0001,138.5997,h,6)>0)hits++;
  assert hits>0;
  SpeedLimits legacy=SpeedLimits.open(new File(args[1]+".grid"));
  SpeedLimits paged=new SpeedLimits(new RandomAccessFile(grid,"r"));
  for(int i=-100;i<100;i++)for(int h=0;h<360;h+=15){
   double lat=-34.9285+i*.0001;
   int expected=legacy.match(lat,138.5997,h,6);
   assert db.match(lat,138.5997,h,6)==expected;
   assert paged.match(lat,138.5997,h,6)==expected;
  }
  paged.close();legacy.close();
  System.out.println("PASS 4800 old/mapped/paged comparisons and both oversized declared lengths");
  assert LimitBuilder.speed("30 mph")==180&&LimitBuilder.speed("70mph")==220;
  assert LimitBuilder.speed("60")==60&&LimitBuilder.speed("signals")==0;
  Files.write(tmp.toPath(),new byte[128]);rejected(()->new LocalMaps(tmp));
  rejected(()->LimitBuilder.build(tmp,new File(dir,"bad"),new File(dir,"scratch"),x->{},true));
  assert road.length()==original.length()&&SpeedLimits.open(grid).contains(-34.9285,138.5997);
  assert new LocalMaps(road).overlaps(db);
  System.out.println("PASS AU trigger, read error, migration, normal same-name map, bad inputs, private map + grid reopen, mph, coverage, hits="+hits);
 }
}
