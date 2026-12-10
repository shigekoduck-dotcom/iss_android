package ro.cobrabm.fexdroid;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * In-app updates. Every push build of the fork's main branch is published as the GitHub release
 * build-N with the signed APK (fork-android-apk.yml); its versionCode is 100 + N. The app reads
 * the latest release, offers it when N is newer, downloads the APK and hands it to Android's
 * package installer, which asks the player to confirm. The signing key is the same, so it
 * installs over this one and keeps saves and settings.
 */
final class BionicUpdater {
 private static final String REPO="shigekoduck-dotcom/iss_android";
 private static final String ACTION="com.shigeko.iss.UPDATE_STATUS";
 private BionicUpdater(){}

 static int currentBuild(Context c){
  try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode-100;}catch(Exception e){return -1;}
 }

 /** quiet: only speak up when an update exists (the automatic check on start). */
 static void check(Activity a,boolean quiet){
  new Thread(()->{
   try{
    HttpURLConnection http=(HttpURLConnection)new URL("https://api.github.com/repos/"+REPO+"/releases/latest").openConnection();
    http.setRequestProperty("Accept","application/vnd.github+json");
    http.setConnectTimeout(8000);http.setReadTimeout(8000);
    if(http.getResponseCode()!=200)throw new IOException("GitHub answered "+http.getResponseCode());
    String body;try(InputStream in=http.getInputStream()){body=readAll(in);}
    JSONObject release=new JSONObject(body);
    String tag=release.optString("tag_name","");
    if(!tag.startsWith("build-"))throw new IOException("no build release yet");
    int latest=Integer.parseInt(tag.substring(6));
    String apk=null;long size=0;
    JSONArray assets=release.optJSONArray("assets");
    for(int i=0;assets!=null&&i<assets.length();i++){
     JSONObject asset=assets.getJSONObject(i);
     if(asset.optString("name").endsWith(".apk")){apk=asset.getString("browser_download_url");size=asset.optLong("size");break;}
    }
    int current=currentBuild(a);
    final String url=apk;final long bytes=size;
    a.runOnUiThread(()->{
     if(a.isFinishing())return;
     if(latest<=current||url==null){
      if(!quiet)Toast.makeText(a,AppLanguage.text("You have the newest build (","Você tem a versão mais nova (")+current+").",Toast.LENGTH_LONG).show();
      return;
     }
     new AlertDialog.Builder(a)
      .setTitle(AppLanguage.text("Update available","Atualização disponível"))
      .setMessage(AppLanguage.text("Build ","Build ")+latest+AppLanguage.text(" is out (you have build "," saiu (você tem a build ")+current+"). "
        +String.format(java.util.Locale.US,"%.0f MB. ",bytes/1048576.0)
        +AppLanguage.text("It installs over this one and keeps your saves and settings.","Ela instala por cima desta e mantém seus salvamentos e configurações."))
      .setPositiveButton(AppLanguage.text("Update","Atualizar"),(d,w)->download(a,url,latest))
      .setNegativeButton(AppLanguage.text("Later","Depois"),null).show();
    });
   }catch(Exception e){
    if(!quiet)a.runOnUiThread(()->Toast.makeText(a,AppLanguage.text("Update check failed: ","Falha ao verificar: ")+e.getMessage(),Toast.LENGTH_LONG).show());
   }
  },"iss-update-check").start();
 }

 private static void download(Activity a,String url,int build){
  if(Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
   Toast.makeText(a,AppLanguage.text("Allow Shigeko to install updates, then tap Update again.","Permita que o Shigeko instale atualizações e toque em Atualizar de novo."),Toast.LENGTH_LONG).show();
   try{a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}catch(Exception ignored){}
   return;
  }
  AlertDialog progress=new AlertDialog.Builder(a).setTitle(AppLanguage.text("Downloading build ","Baixando build ")+build).setMessage("0%").setCancelable(false).show();
  new Thread(()->{
   try{
    HttpURLConnection http=(HttpURLConnection)new URL(url).openConnection();
    http.setInstanceFollowRedirects(true);http.setConnectTimeout(15000);http.setReadTimeout(30000);
    if(http.getResponseCode()!=200)throw new IOException("download answered "+http.getResponseCode());
    long total=http.getContentLengthLong();
    PackageInstaller installer=a.getPackageManager().getPackageInstaller();
    PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
    params.setAppPackageName(a.getPackageName());
    int id=installer.createSession(params);
    try(PackageInstaller.Session session=installer.openSession(id)){
     try(InputStream in=http.getInputStream();OutputStream out=session.openWrite("update.apk",0,total>0?total:-1)){
      byte[] b=new byte[1<<16];long done=0;int n,shown=-1;
      while((n=in.read(b))>0){
       out.write(b,0,n);done+=n;
       int pct=total>0?(int)(done*100/total):-1;
       if(pct!=shown){shown=pct;final int p=pct;a.runOnUiThread(()->progress.setMessage(p>=0?p+"%":"…"));}
      }
      session.fsync(out);
     }
     registerStatus(a);
     Intent status=new Intent(ACTION).setPackage(a.getPackageName());
     int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?0x02000000/*FLAG_MUTABLE*/:0);
     session.commit(PendingIntent.getBroadcast(a,id,status,flags).getIntentSender());
    }
    a.runOnUiThread(progress::dismiss);
   }catch(Exception e){
    a.runOnUiThread(()->{progress.dismiss();Toast.makeText(a,AppLanguage.text("Update failed: ","Falha na atualização: ")+e.getMessage(),Toast.LENGTH_LONG).show();});
   }
  },"iss-update-download").start();
 }

 private static boolean registered;
 /** The installer's answers: it needs the player's confirmation (shown here), or it failed. */
 private static synchronized void registerStatus(Activity a){
  if(registered)return;registered=true;
  BroadcastReceiver receiver=new BroadcastReceiver(){
   @Override public void onReceive(Context c,Intent i){
    int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
    if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
     Intent confirm=i.getParcelableExtra(Intent.EXTRA_INTENT);
     if(confirm!=null){confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);try{c.startActivity(confirm);}catch(Exception ignored){}}
    }else if(status!=PackageInstaller.STATUS_SUCCESS){
     Toast.makeText(c,AppLanguage.text("Update not installed: ","Atualização não instalada: ")+i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),Toast.LENGTH_LONG).show();
    }
   }
  };
  a.getApplicationContext().registerReceiver(receiver,new IntentFilter(ACTION));
 }

 private static String readAll(InputStream in)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))>0)out.write(b,0,n);return out.toString("UTF-8");
 }
}
