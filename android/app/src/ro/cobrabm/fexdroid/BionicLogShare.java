package ro.cobrabm.fexdroid;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.Toast;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * "Send log" in the in-game menu: copies the running session's log (iss.log, the game's output
 * so far) to Download/Shigeko/logs through MediaStore (no storage permission needed) and opens
 * Android's share sheet with it, so it can go to a chat, mail or Drive while the game keeps
 * running.
 */
final class BionicLogShare {
 private BionicLogShare(){}

 static void share(Activity a){
  new Thread(()->{
   String error=null;Uri uri=null;String name="iss-android-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date())+".log";
   try{uri=save(a,name);}catch(Exception e){error=e.getMessage();}
   final Uri saved=uri;final String failure=error;
   a.runOnUiThread(()->{
    if(saved==null){Toast.makeText(a,AppLanguage.text("Could not save the log: ","Não foi possível salvar o log: ")+failure,Toast.LENGTH_LONG).show();return;}
    Toast.makeText(a,AppLanguage.text("Log saved to Download/Shigeko/logs/","Log salvo em Download/Shigeko/logs/")+name,Toast.LENGTH_LONG).show();
    Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM,saved)
     .putExtra(Intent.EXTRA_SUBJECT,"Shigeko 0.1 log "+name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try{a.startActivity(Intent.createChooser(send,AppLanguage.text("Send log","Enviar log")));}catch(Exception ignored){}
   });
  },"iss-log-share").start();
 }

 private static Uri save(Activity a,String name)throws IOException {
  File log=new File(a.getFilesDir(),"iss.log");
  if(!log.isFile()||log.length()==0)throw new IOException(AppLanguage.text("no log yet","ainda não há log"));
  if(Build.VERSION.SDK_INT<29)throw new IOException("Android 10+");
  ContentResolver r=a.getContentResolver();
  ContentValues v=new ContentValues();
  v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
  v.put(MediaStore.MediaColumns.MIME_TYPE,"text/plain");
  v.put(MediaStore.MediaColumns.RELATIVE_PATH,"Download/Shigeko/logs");
  v.put(MediaStore.MediaColumns.IS_PENDING,1);
  Uri uri=r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
  if(uri==null)throw new IOException("MediaStore refused the file");
  try(InputStream in=new FileInputStream(log);OutputStream out=r.openOutputStream(uri)){
   if(out==null)throw new IOException("could not open the file");
   // Device and app details first, so a log says where it came from.
   out.write(("# Shigeko 0.1 · Android "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+") · "+Build.MANUFACTURER+" "+Build.MODEL+" · "+Build.HARDWARE+"\n").getBytes("UTF-8"));
   byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);
  }catch(IOException e){r.delete(uri,null,null);throw e;}
  v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);r.update(uri,v,null,null);
  return uri;
 }
}
