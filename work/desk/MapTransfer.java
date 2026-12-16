package local.ts18.desk;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.Locale;

/** Pin a partial download to one strong ETag. Never append a full or a different response. */
final class MapTransfer {
 interface Network {
  HttpURLConnection open(String url,String method)throws IOException;
  void progress(long received,long total)throws IOException;
 }
 final Network net;
 final String url,etag,md5;
 final long size;
 MapTransfer(Network n,String source,boolean limits)throws IOException{
  net=n;
  HttpURLConnection c=n.open(source,"HEAD");
  try{
   int code=c.getResponseCode();
   if(limits&&(code==307||code==302||code==301)){
    String next=c.getHeaderField("Location");
    String prefix=source.substring(0,source.length()-"latest.osm.pbf".length());
    if(next==null||!next.startsWith(prefix)||!next.substring(prefix.length()).matches("[0-9]{6,8}\\.osm\\.pbf"))throw new IOException("redirect");
    c.disconnect();source=next;c=n.open(source,"HEAD");code=c.getResponseCode();
   }
   if(code!=200)throw new IOException("HEAD "+code);
   url=source;size=c.getContentLengthLong();etag=c.getHeaderField("ETag");
   if(size<(limits?1000000:100000000)||size>(limits?800000000:5000000000L)||etag==null||!etag.startsWith("\"")||!etag.endsWith("\""))throw new IOException("metadata");
  }finally{c.disconnect();}
  if(limits){
   c=n.open(url+".md5","GET");
   try{
    if(c.getResponseCode()!=200)throw new IOException("checksum");
    byte[] b=new byte[32];
    try(DataInputStream in=new DataInputStream(c.getInputStream())){in.readFully(b);}
    md5=new String(b,"US-ASCII").toLowerCase(Locale.ROOT);
    if(!md5.matches("[a-f0-9]{32}"))throw new IOException("digest");
   }finally{c.disconnect();}
  }else md5=null;
 }
 void fetch(File part)throws IOException{
  try(RandomAccessFile out=new RandomAccessFile(part,"rw")){
   long offset=out.length();
   if(offset>size)throw new IOException("offset");
   if(offset<size){
    out.seek(offset);
    HttpURLConnection c=net.open(url,"GET");
    try{
     String range=offset+"-"+(size-1);
     c.setRequestProperty("Range","bytes="+range);c.setRequestProperty("If-Match",etag);
     if(c.getResponseCode()!=206||!etag.equals(c.getHeaderField("ETag"))||
        !("bytes "+range+"/"+size).equals(c.getHeaderField("Content-Range")))throw new IOException("range");
     try(InputStream in=c.getInputStream()){
      byte[] buf=new byte[65536];long next=offset;
      while(offset<size){
       if(offset>=next){net.progress(offset,size);next=offset+1048576;}
       int k=in.read(buf,0,(int)Math.min(size-offset,buf.length));
       if(k<=0)throw new EOFException();
       out.write(buf,0,k);offset+=k;
      }
     }
    }finally{c.disconnect();}
   }
   out.getFD().sync();
  }
  if(md5!=null&&!md5.equals(digest(part,"MD5"))){
   part.delete();throw new IOException("MD5");
  }
 }
 static String digest(File f,String algo)throws IOException{
  MessageDigest digest;
  try{digest=MessageDigest.getInstance(algo);}catch(NoSuchAlgorithmException e){throw new IOException(e);}
  try(InputStream in=new FileInputStream(f)){
   byte[] buf=new byte[131072];int n;
   while((n=in.read(buf))>0){
    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    digest.update(buf,0,n);
   }
  }
  StringBuilder result=new StringBuilder();
  for(byte b:digest.digest())result.append(Integer.toHexString(256+(b&255)).substring(1));
  return result.toString();
 }
}
