package local.ts18.mediacheck;

/** TS18 sends both unsolicited progress and replies to GET_ID3_INFO.
 * NetEase may replace the title with a lyric and move identity to artist. */
public final class CloudCaption {
 private String title="",artist="",line="",lastRaw="",lastArtist="";
 private String blockedTitle="",blockedArtist="";
 private boolean suppressLine;
 private int duration,position=-1;
 private long blockedUntil;
 private long moved=-1,received=-1;
 public int changes,lines,seeks;
 public void reset(){
  title=artist=line=lastRaw=lastArtist="";
  blockedTitle=blockedArtist="";
  suppressLine=false;duration=0;position=-1;moved=received=-1;
 }
 public boolean playing(long now){return moved>=0&&now-moved<1650&&position>=0&&(duration==0||position<duration);}
 public int position(){return position;}
 public int duration(){return duration;}
 private static String clean(String s){return s==null?"":s.trim();}
 public String[] accept(String t,String a,int ms){return update(t,a,-1,ms,0);}
 public String[] update(String t,String a,int pos,int len,long now){
  if(received>=0&&now-received>6500)reset();
  t=clean(t);a=clean(a);
  if(len<0)len=0;
  if(pos<0||len>0&&pos>len)pos=-1;
  boolean changedLength=duration>0&&len>0&&len!=duration;
  boolean sameRaw=t.equals(lastRaw)&&a.equals(lastArtist);
  boolean oldFields=changedLength&&sameRaw;
  if(!sameRaw)suppressLine=false;
  if(changedLength){
   reset();changes++;
   if(oldFields){blockedTitle=t;blockedArtist=a;blockedUntil=now+1800;}
  }
  if(now<blockedUntil&&t.equals(blockedTitle)&&a.equals(blockedArtist)){t="";a="";}
  else if(!t.isEmpty()||!a.isEmpty())blockedTitle=blockedArtist="";
  if(len>0)duration=len;
  String composite=a.replace(" \u2013 "," - ").replace(" \u2014 "," - ");
  int sep=composite.indexOf(" - ");
  boolean wrapped=!title.isEmpty()&&composite.equals(title+" - "+artist);
  boolean plain=t.equals(title)&&a.equals(artist);
  boolean newIdentity=false;
  // If the time packet changes before its matching metadata, never pair
  // the previous track's words with the new clock.
  if(!t.isEmpty()||!a.isEmpty()){
   if(wrapped){
    if(!suppressLine&&!line.equals(t))lines++;
    line=suppressLine||t.equals(title)?"":t;
   }else if(plain){
    line="";
   }else if(sep>0&&sep+3<composite.length()&&duration>0&&!changedLength){
    String name=composite.substring(0,sep).trim(),who=composite.substring(sep+3).trim();
    newIdentity=!name.equals(title)||!who.equals(artist);
    title=name;artist=who;line=t.equals(name)?"":t;
    if(!line.isEmpty()&&!sameRaw)lines++;
   }else{
    newIdentity=true;title=t;artist=a;line="";
   }
   lastRaw=t;lastArtist=a;
  }
  if(newIdentity){
   changes++;moved=-1;position=-1;
   if(len==0)duration=0;
  }
  if(duration>0&&pos>duration)pos=-1;
  if(pos<0)moved=-1;
  if(pos>=0&&position>=0){
   int delta=pos-position;
   if(delta<0||delta>Math.max(3000,now-received+1500)){
    moved=-1;seeks++;
    if(sameRaw){line="";suppressLine=true;}
   }else if(delta>0)moved=now;
  }
  position=pos;received=now;
  return new String[]{title,artist,line};
 }
}
