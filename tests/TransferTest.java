package local.ts18.desk;
import java.io.*;
import java.net.*;
import java.util.*;
import java.nio.file.*;

public class TransferTest implements MapTransfer.Network {
 final byte[] bytes=new byte[1000000];
 long advertised=bytes.length;
 String digest;
 int offset,available;
 String tag="\"a\"";
 public void progress(long received,long total){}
 public HttpURLConnection open(String link,String verb)throws IOException{
  return new HttpURLConnection(new URL(link)){
   public void connect(){}
   public void disconnect(){}
   public boolean usingProxy(){return false;}
   public int getResponseCode(){return link.contains("latest")?307:verb.equals("HEAD")||link.endsWith("md5")?200:206;}
   public String getHeaderField(String key){
    if(key.equals("Location"))return link.replace("latest","261214");
    if(key.equals("ETag"))return tag;
    if(key.equals("Content-Range"))return "bytes "+offset+"-999999/1000000";
    return null;
   }
   public long getContentLengthLong(){return advertised;}
   public InputStream getInputStream()throws IOException{
    if(link.endsWith("md5"))return new ByteArrayInputStream(digest.getBytes("US-ASCII"));
    assert ("bytes="+offset+"-999999").equals(getRequestProperty("Range"));
    assert "\"a\"".equals(getRequestProperty("If-Match"));
    return new ByteArrayInputStream(bytes,offset,available);
   }
  };
 }
 void run()throws Exception{
  File part=File.createTempFile("TS18-", ".part");
  try{
   new Random(4).nextBytes(bytes);Files.write(part.toPath(),bytes);
   digest=MapTransfer.digest(part,"MD5");Files.delete(part.toPath());
   advertised=5000000001L;
   assert new MapTransfer(this,"https://test.invalid/sample.map",false).size==advertised;
   advertised=800000001L;
   assert new MapTransfer(this,"https://test.invalid/region-latest.osm.pbf",true).size==advertised;
   advertised=bytes.length;
   MapTransfer t=new MapTransfer(this,"https://test.invalid/region-latest.osm.pbf",true);
   available=456789;
   try{t.fetch(part);throw new AssertionError();}catch(EOFException expected){}
   assert part.length()==available;
   offset=available;available=bytes.length-offset;tag="\"b\"";
   try{t.fetch(part);throw new AssertionError();}catch(IOException expected){}
   assert part.length()==offset;
   tag="\"a\"";t.fetch(part);
   assert Arrays.equals(bytes,Files.readAllBytes(part.toPath()));
   try(RandomAccessFile f=new RandomAccessFile(part,"rw")){f.write(bytes[0]^1);}
   try{t.fetch(part);throw new AssertionError();}catch(IOException expected){}
   assert !part.exists();
   System.out.println("PASS redirect, interrupted resume, changed ETag, corrupt payload");
  }finally{part.delete();}
 }
 public static void main(String[] args)throws Exception{new TransferTest().run();}
}
