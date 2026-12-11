package ro.cobrabm.fexdroid;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Environment;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Save backups (idea from the GoW3 Daedalus 3.0.0 save manager): timestamped ZIP copies of
 * issport/user/savedata, in the same format as "Export saves", so any backup can also be
 * imported by hand. They go to Download/Shigeko/save-backups when the app has all-files access,
 * so they survive uninstalling the app, otherwise to the app's own folder.
 * Automatic backups are taken before each game start and before any restore or import; the
 * newest KEEP_AUTO automatic ones are kept, backups made by hand are never pruned.
 * Callers hold BionicSession, so the game is not writing its saves meanwhile.
 */
final class BionicSaveBackups {
 static final String PREF_AUTO="save_auto_backup";
 private static final int KEEP_AUTO=10;
 private static final String MANUAL="manual", AUTO_PREFIX="auto-";
 private BionicSaveBackups(){}

 static boolean auto(SharedPreferences p){return p.getBoolean(PREF_AUTO,true);}
 static File saves(Context c){return new File(c.getFilesDir(),"issport/user/savedata");}

 /** Download/Shigeko/save-backups when it can be written, else the app's private folder. */
 static File folder(Context c){
  boolean shared=Build.VERSION.SDK_INT>=30&&Environment.isExternalStorageManager();
  if(shared){
   File d=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"Shigeko/save-backups");
   if(d.isDirectory()||d.mkdirs())return d;
  }
  File d=new File(c.getFilesDir(),"issport/user/savedata_backups");d.mkdirs();return d;
 }

 /** Writes one backup ZIP; null when there is nothing to back up. kind: manual or auto-<why>. */
 static File backup(Context c,String kind)throws IOException {
  File root=saves(c);
  BionicSaveArchive.recover(root);
  if(!BionicSaveArchive.hasSaves(root))return null;
  File dir=folder(c);
  String stamp=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());
  File out=new File(dir,"inFAMOUS-Saves-"+stamp+"-"+kind+".zip"),part=new File(dir,out.getName()+".part");
  for(int i=2;out.exists();i++)out=new File(dir,"inFAMOUS-Saves-"+stamp+"-"+kind+"-"+i+".zip");
  try(FileOutputStream stream=new FileOutputStream(part)){BionicSaveArchive.exportSaves(root,stream);stream.getFD().sync();}
  catch(IOException e){part.delete();throw e;}
  if(!part.renameTo(out)){part.delete();throw new IOException("Could not finish "+out.getName());}
  prune(dir);
  return out;
 }

 /** Automatic backup before a game start; never stops the launch. Returns a log line. */
 static String beforeLaunch(Context c){
  if(!auto(c.getSharedPreferences("iss",0)))return null;
  try{
   // Saves unchanged since the newest backup: another copy would only push an older one out.
   List<File> all=list(c);
   if(!all.isEmpty()&&all.get(0).lastModified()>=newest(saves(c)))return "Save backup: unchanged since "+all.get(0).getName();
   File f=backup(c,AUTO_PREFIX+"launch");return f==null?null:"Save backup: "+f.getAbsolutePath();}
  catch(Exception e){return "Save backup failed: "+e.getMessage();}
 }

 /** Newest modification time in the save tree (0: none). */
 private static long newest(File f){
  long t=f.lastModified();
  File[] a=f.isDirectory()?f.listFiles():null;
  if(a!=null)for(File x:a)t=Math.max(t,newest(x));
  return t;
 }

 static List<File> list(Context c){
  List<File> all=new ArrayList<>();
  for(File dir:new File[]{folder(c),new File(c.getFilesDir(),"issport/user/savedata_backups")}){
   File[] a=dir.listFiles((d,n)->n.startsWith("inFAMOUS-Saves-")&&n.endsWith(".zip"));
   if(a!=null)for(File f:a)if(!all.contains(f))all.add(f);
  }
  all.sort((x,y)->y.getName().compareTo(x.getName()));
  return all;
 }

 private static void prune(File dir){
  File[] a=dir.listFiles((d,n)->n.startsWith("inFAMOUS-Saves-")&&n.contains("-"+AUTO_PREFIX)&&n.endsWith(".zip"));
  if(a==null||a.length<=KEEP_AUTO)return;
  Arrays.sort(a,(x,y)->y.getName().compareTo(x.getName()));
  for(int i=KEEP_AUTO;i<a.length;i++)a[i].delete();
 }

 /** Restores one backup: the current saves are backed up first, then the ZIP is imported
  *  with the same validated, all-or-nothing path as "Import saves". */
 static String restore(Context c,File zip,String title)throws IOException {
  File safety=backup(c,AUTO_PREFIX+"before-restore");
  int slots;
  try(InputStream in=new FileInputStream(zip)){slots=BionicSaveArchive.importSaves(saves(c),in,title);}
  return AppLanguage.text("Restored ","Restaurado ")+slots+AppLanguage.text(" save slot(s) from "," salvamento(s) de ")+zip.getName()+"."
   +(safety!=null?AppLanguage.text(" Your previous saves are in "," Seus salvamentos anteriores estão em ")+safety.getName()+".":"");
 }

 static String label(File f){
  String n=f.getName().replace("inFAMOUS-Saves-","").replace(".zip","");
  // yyyyMMdd-HHmmss-kind -> yyyy-MM-dd HH:mm:ss · kind
  if(n.length()>=15&&n.charAt(8)=='-'){
   String kind=n.length()>16?n.substring(16):"";
   kind=kind.replace("auto-launch",AppLanguage.text("auto, before playing","automático, antes de jogar"))
            .replace("auto-before-restore",AppLanguage.text("auto, before a restore","automático, antes de restaurar"))
            .replace("auto-before-import",AppLanguage.text("auto, before an import","automático, antes de importar"))
            .replace(MANUAL,AppLanguage.text("made by you","feito por você"));
   n=n.substring(0,4)+"-"+n.substring(4,6)+"-"+n.substring(6,8)+" "+n.substring(9,11)+":"+n.substring(11,13)+":"+n.substring(13,15)+(kind.isEmpty()?"":" · "+kind);
  }
  return n+" ("+Math.max(1,f.length()/1024)+" KB)";
 }

 /** The "Save backups" dialog: back up now, automatic backups on/off, restore one. */
 static void show(Activity a,Runnable busyOn,java.util.function.Consumer<String> done){
  SharedPreferences p=a.getSharedPreferences("iss",0);
  List<File> backups=list(a);
  List<String> rows=new ArrayList<>();
  rows.add(AppLanguage.text("➕ Back up saves now","➕ Fazer backup agora"));
  rows.add((auto(p)?"☑ ":"☐ ")+AppLanguage.text("Back up automatically before playing (keeps the last 10)","Backup automático antes de jogar (mantém os 10 últimos)"));
  for(File f:backups)rows.add("↩ "+label(f));
  new AlertDialog.Builder(a)
   .setTitle(AppLanguage.text("Save backups","Backups de salvamentos"))
   .setMessage(AppLanguage.text("Stored in ","Guardados em ")+folder(a).getAbsolutePath()+"\n"+AppLanguage.text("Tap a backup to restore it. Your current saves are backed up first.","Toque em um backup para restaurá-lo. Seus salvamentos atuais são guardados antes."))
   .setItems(rows.toArray(new String[0]),(d,which)->{
    if(which==1){p.edit().putBoolean(PREF_AUTO,!auto(p)).apply();show(a,busyOn,done);return;}
    if(which==0){run(a,busyOn,done,()->{File f=backup(a,MANUAL);return f==null?AppLanguage.text("There are no saves to back up yet.","Ainda não há salvamentos para fazer backup."):AppLanguage.text("Backup saved: ","Backup salvo: ")+f.getAbsolutePath();});return;}
    File chosen=backups.get(which-2);
    new AlertDialog.Builder(a)
     .setTitle(AppLanguage.text("Restore this backup?","Restaurar este backup?"))
     .setMessage(label(chosen)+"\n\n"+AppLanguage.text("Save slots in the backup replace the same slots now on the phone. Your current saves are backed up first, so this can be undone.","Os slots do backup substituem os mesmos slots no telefone. Seus salvamentos atuais são guardados antes, então isso pode ser desfeito."))
     .setPositiveButton(AppLanguage.text("Restore","Restaurar"),(d2,w2)->run(a,busyOn,done,()->{
      String title=BionicSaveArchive.readTitle(new File(p.getString("game_dir","")));
      return restore(a,chosen,title);
     }))
     .setNegativeButton(AppLanguage.text("Cancel","Cancelar"),null).show();
   })
   .setNegativeButton(AppLanguage.text("Close","Fechar"),null).show();
 }

 interface Job{String run()throws Exception;}
 private static void run(Activity a,Runnable busyOn,java.util.function.Consumer<String> done,Job job){
  busyOn.run();
  new Thread(()->{
   String message;
   try(BionicSession.Guard ignored=BionicSession.acquire(a.getFilesDir())){message=job.run();}
   catch(Exception e){message=AppLanguage.text("Backup failed: ","Falha no backup: ")+e.getMessage();}
   final String m=message;a.runOnUiThread(()->done.accept(m));
  },"iss-save-backup").start();
 }
}
