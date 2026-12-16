package local.ts18.desk;
import java.io.*;
public class BuildLimits {
 public static void main(String[] args)throws Exception{
  File src=new File(args[0]),out=new File(args[0]+".grid");
  if(!out.exists())LimitBuilder.build(src,out,new File(args[0]+".tmp"),p->{});
  SpeedLimits db=SpeedLimits.open(out);
  for(int i=1;i<args.length;i+=2){
   double lat=Double.parseDouble(args[i]),lon=Double.parseDouble(args[i+1]);
   int hits=0;
   for(int a=-50;a<50;a++)for(int b=-50;b<50;b++)
    for(int h=0;h<180;h+=30)if(db.match(lat+a*.00051,lon+b*.00051,h,6)>0)hits++;
   System.out.println(src.getName()+" "+out.length()+" "+lat+" "+hits);
   if(hits==0||db.match(-42.88,147.33,90,5)!=0)throw new AssertionError();
  }
 }
}
