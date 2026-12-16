package local.ts18.desk;
import java.io.*;
import java.nio.file.*;
final class MapSwap{
 static void recover(File active,File backup)throws IOException{
  if(!active.exists()&&backup.exists())Files.move(backup.toPath(),active.toPath(),StandardCopyOption.ATOMIC_MOVE);
 }
 static void verify(File incoming)throws IOException{
  try{
   Roads test=new Roads(incoming.getPath());
   try{
    if(test.area(-34.9285,138.6007).length()<1000)throw new IOException("empty Adelaide");
    if(incoming.length()>=100000000L){
     double[][] samples={{-33.8688,151.2093},{-37.8136,144.9631},{-35.2809,149.13},{-27.4698,153.0251},
                         {-31.9523,115.8613},{-42.8821,147.3272},{-12.4634,130.8456}};
     for(double[] point:samples)if(test.area(point[0],point[1]).length()<1000)throw new IOException("incomplete map");
    }
   }
   finally{test.close();}
  }catch(RuntimeException e){throw new IOException("invalid map",e);}
 }
 static void install(File incoming,File active,File backup)throws IOException{
  verify(incoming);
  recover(active,backup);
  if(active.exists())Files.move(active.toPath(),backup.toPath(),StandardCopyOption.REPLACE_EXISTING);
  try{
   Files.move(incoming.toPath(),active.toPath(),StandardCopyOption.ATOMIC_MOVE);
   Roads check=new Roads(active.getPath());check.close();
  }catch(IOException|RuntimeException e){
   if(backup.exists())Files.move(backup.toPath(),active.toPath(),StandardCopyOption.REPLACE_EXISTING);
   else if(active.exists())Files.move(active.toPath(),incoming.toPath(),StandardCopyOption.REPLACE_EXISTING);
   throw new IOException("install failed",e);
  }
 }
}
