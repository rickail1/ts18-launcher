import local.ts18.mediacheck.CloudCaption;
import java.util.Arrays;
public class MediaTest {
 static CloudCaption c=new CloudCaption();
 static void packet(String title,String artist,int pos,int len,long now,boolean play,String... expected){
  String[] actual=c.update(title,artist,pos,len,now);
  assert Arrays.equals(actual,expected):Arrays.toString(actual);
  assert c.playing(now)==play:now;
 }
 public static void main(String[] args){
  packet("Song","Singer",0,200000,0,false,"Song","Singer","");
  packet("verse","Song - Singer",1000,200000,1000,true,"Song","Singer","verse");
  packet("next","Song - Singer",1000,200000,1200,true,"Song","Singer","next");
  packet("next","Song - Singer",1000,200000,2700,false,"Song","Singer","next");
  packet("next","Song - Singer",2000,200000,3000,true,"Song","Singer","next");
  packet("next","Song - Singer",91000,200000,3100,false,"Song","Singer","");
  packet("next","Song - Singer",91000,200000,3200,false,"Song","Singer","");
  packet("new","Song - Singer",92000,200000,4100,true,"Song","Singer","new");
  packet("new","Song - Singer",0,190000,4500,false,"","","");
  packet("new","Song - Singer",0,190000,4600,false,"","","");
  packet("B","Artist",0,190000,4700,false,"B","Artist","");
  packet("text","B - Artist",1000,190000,5700,true,"B","Artist","text");
  packet("C","Other",0,190000,5800,false,"C","Other","");
  c.reset();
  packet("middle","Track - A - B",57000,180000,6200,false,"Track","A - B","middle");
  packet("last","Track - A - B",58000,180000,7200,true,"Track","A - B","last");
  packet("dash","Track \u2013 A - B",59000,180000,7300,true,"Track","A - B","dash");
  assert !c.playing(9000);
  packet("X","Y",900000,180000,9200,false,"X","Y","");
  assert c.position()==-1;
  System.out.println("PASS media transitions");
 }
}
