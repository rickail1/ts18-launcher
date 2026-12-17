package local.ts18.desk;
import java.io.*;
import java.util.*;
public class CheckLimits {
 static SpeedLimits fake(int adjacent)throws Exception{return fake(adjacent,27600*65536+7000);}
 static SpeedLimits fake(int adjacent,int key)throws Exception{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  DataOutputStream o=new DataOutputStream(bytes);
  o.writeInt(0x53414c31);o.writeInt(1);o.writeInt(20);
  o.writeInt(key);o.writeInt(20);
  for(int i=0;i<2;i++){
   int x=i==0?0:adjacent;
   o.writeShort(x);o.writeShort(-500);o.writeShort(x);o.writeShort(500);
   o.writeByte(i==0?60:0);o.writeByte(i==0?80:0);
  }
  return new SpeedLimits(new ByteArrayInputStream(bytes.toByteArray()));
 }
 public static void main(String[] args)throws Exception{
  assert fake(200,-2000*65536-8000).match(40,-10,0,5)==60;
  SpeedLimits test=fake(200);
  assert test.match(-35,138,0,5)==60;
  assert test.match(-35,138,180,5)==80;
  assert test.match(-35,138,90,5)==0;
  assert test.match(-35,138,0,13)==0;
  assert test.match(-35,138,Double.NaN,5)==0;
  assert fake(40).match(-35,138,0,5)==0;
  assert test.match(-35,138.0002,0,5)==0;
  SpeedLimits.Filter f=new SpeedLimits.Filter();
  assert f.update(1000,60)==0&&f.update(1000,60)==0;
  assert f.update(2000,60)==60&&f.update(3000,80)==0;
  assert f.update(4000,80)==80&&f.update(8000,80)==0;
  assert f.update(9000,80)==80&&f.update(9000,0)==0&&f.update(10000,80)==0;
  SpeedLimits db=new SpeedLimits(new FileInputStream("work/maps/limits.bin"));
  assert db.match(-33.86,151.21,0,5)==0;
  int[][] route={{-44,554},{-48,496},{-56,336},{-61,260},{-65,193},{-72,175},{-81,161},{-121,101},{-130,77},{-135,0},{-133,-49},{-118,-84},{-97,-127},{-89,-148},{-91,-196},{-95,-265},{-104,-421},{-110,-530}};
  List<Integer> replay=new ArrayList<>();
  f=new SpeedLimits.Filter();
  for(int i=0;i<65;i++){
   double y=536-i*16.1;
   int j=1;while(y<route[j][1])j++;
   int[] a=route[j-1],b=route[j];
   double x=a[0]+(b[0]-a[0])*(y-a[1])/(b[1]-a[1]);
   double brg=Math.toDegrees(Math.atan2(b[0]-a[0],a[1]-b[1]));
   int v=db.match(-34.9285-y/111320.,138.6007+x/(111320*Math.cos(Math.toRadians(-34.9285))),brg+360,6);
   replay.add(f.update(i*1000,v));
  }
  assert replay.stream().anyMatch(v->v>0)&&replay.get(0)==0;
  System.out.println(replay);
 }
}
