"""Run the actual RadioFeed against deterministic Android and vendor API doubles."""
from pathlib import Path
from tempfile import TemporaryDirectory
from subprocess import run
files={
'android/os/Message':"public class Message{public int what,arg1,arg2; public Message(int w,int a,int b){what=w;arg1=a;arg2=b;}}",
'android/os/Looper':"public class Looper{public static Looper getMainLooper(){return new Looper();}public static Looper myLooper(){return getMainLooper();}}",
'android/os/HandlerThread':"""public class HandlerThread extends Thread{
 public HandlerThread(String s){} protected void onLooperPrepared(){}
 public void run(){onLooperPrepared();} public boolean quitSafely(){return true;}
 public void start(){onLooperPrepared();}
}""",
'android/os/Handler':"""public class Handler{
 public interface Callback{boolean handleMessage(Message m);}
 public Callback cb; public Handler(Looper l,Callback c){cb=c;}
 public void post(Runnable r){r.run();}public void removeMessages(int n){}
 public boolean sendEmptyMessage(int n){return cb.handleMessage(new Message(n,0,0));}
}""",
'android/util/SparseIntArray':"""public class SparseIntArray extends java.util.TreeMap<Integer,Integer>{
 public int get(int k){return getOrDefault(k,0);}
 public int valueAt(int i){return (Integer)values().toArray()[i];}
 public int indexOfValue(int n){return containsValue(n)?0:-1;}public void delete(int k){remove(k);}
}""",
'org/json/JSONArray':"public class JSONArray extends java.util.ArrayList<Integer>{public void put(int n){add(n);}}",
'android/tw/john/TWUtil':"""import android.os.*;
public class TWUtil{
 public static Handler listener;public static int writes,fail;
 boolean started;
 public TWUtil(int i){assert i==1;}
 public int open(short[] ids){assert java.util.Arrays.equals(ids,new short[]{1025,1026});return fail;}
 public void addHandler(String name,Handler h){listener=h;}
 public void start(){started=true;}
 public void write(int op,int arg){assert started&&listener!=null&&op==1025&&arg==255;writes++;}
 public static void emit(int w,int a,int b){listener.cb.handleMessage(new Message(w,a,b));}
}""",
'local/ts18/desk/RadioTest':"""import android.os.*;import static android.tw.john.TWUtil.*;
class Vehicle{
 Vehicle h=this; boolean live=true,ready=true;int source=1;Handler handler=new Handler(null,null);
 Object[] last;void push(String fn,Object... args){assert fn.equals("radioData");last=args;}
}
public class RadioTest{
 public static void main(String[] args){
  Vehicle v=new Vehicle();RadioFeed f=new RadioFeed(v);
  f.enable(true);f.enable(true);assert writes==1;
  emit(1026,17,10790);assert f.hasStation(10790)&&v.last[2].toString().equals("[10790]");
  emit(1025,2,8800);emit(1025,1,0);assert f.hasStation(10790)&&(int)v.last[1]==8800;
  f.retry();assert writes==2&&f.hasStation(10790);
  emit(1025,1,2);assert !f.hasStation(10790);
  emit(1025,2,891);emit(1026,0,891);assert f.hasStation(891);
  emit(1026,0,0);assert !f.hasStation(891);
  Object[] last=v.last;f.enable(false);emit(1025,2,999);assert v.last==last;
  fail=-1;f.enable(true);assert f.status.contains("-1")&&writes==2;
  fail=0;f.retry();assert writes==3;
  System.out.println("PASS radio request, retry, out-of-order FM, AM, stale callbacks, open failure");
 }
}"""
}
with TemporaryDirectory() as folder:
 root=Path(folder)
 for name,body in files.items():
  path=root/(name+'.java')
  path.parent.mkdir(parents=True,exist_ok=True)
  path.write_text('package '+name.rsplit('/',1)[0].replace('/','.')+';\n'+body,'utf8')
 run(['javac','-encoding','UTF-8','--release','11','-d',folder,'work/desk/RadioFeed.java',*map(str,root.rglob('*.java'))],check=True)
 run(['java','-ea','-cp',folder,'local.ts18.desk.RadioTest'],check=True)
