package ro.cobrabm.fexdroid;
import android.app.*;
import android.content.SharedPreferences;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** One persisted setting for launcher and in-game UI; atomic publication to the presenter. */
final class BionicPerformanceSettings {
 static final int[] LIMITS={30,40,45,60,120,240};
 static int limit(SharedPreferences p){int n=p.getInt("fps_limit",60);for(int v:LIMITS)if(n==v)return n;return 60;}
 static String summary(Activity a){SharedPreferences p=a.getSharedPreferences("iss",0);return limit(p)+" FPS · VSync "+(p.getBoolean("vsync",true)?AppLanguage.text("on", "ligado"):AppLanguage.text("off", "desligado"))+(p.getBoolean("ram_saver",false)?" · "+AppLanguage.text("RAM saver","Economia de RAM"):"")+(p.getBoolean("fast_cores",false)?" · "+AppLanguage.text("Fast cores","Núcleos rápidos"):"");}
 /** Launch-time options ("RAM saver", "Fast cores"): they apply when the game next starts. */
 static void environment(SharedPreferences p,java.util.Map<String,String> env){
  if(p.getBoolean("ram_saver",false)){
   // Fewer idle staging blocks kept (512 MB -> 128 MB), one background shader compile at a
   // time, a smaller saved driver pipeline cache, and smaller GPU memory blocks.
   env.put("TLG_STAGING_KEEP_MB","128");
   env.put("TLG_GPU_COMPILER_WORKERS","1");
   env.put("TLG_DRIVER_CACHE_MAX_MB","256");
   if(!"0".equals(env.get("ISS_VMA_BLOCK_MB")))env.put("ISS_VMA_BLOCK_MB","32");
  }
  env.put("ISS_FAST_CORES",p.getBoolean("fast_cores",false)?"1":"0");
 }
 static synchronized void write(Activity a)throws IOException{
  SharedPreferences p=a.getSharedPreferences("iss",0);File dir=new File(a.getFilesDir(),"issport");dir.mkdirs();File tmp=new File(dir,"performance.state.tmp");
  String data="fps_limit="+limit(p)+"\nvsync="+(p.getBoolean("vsync",true)?1:0)+"\nauto_quality="+(p.getBoolean("auto_quality",false)?1:0)+"\ncomplete=1\n";
  try(FileOutputStream out=new FileOutputStream(tmp)){out.write(data.getBytes(StandardCharsets.US_ASCII));out.getFD().sync();}
  if(!tmp.renameTo(new File(dir,"performance.state")))throw new IOException(AppLanguage.text("Could not apply FPS and VSync.", "Não foi possível aplicar FPS e VSync."));
 }
 static void show(Activity a,Runnable updated){
  SharedPreferences p=a.getSharedPreferences("iss",0);LinearLayout content=new LinearLayout(a);content.setOrientation(1);int pad=Math.round(20*a.getResources().getDisplayMetrics().density);content.setPadding(pad,pad,pad,pad);
  Switch sync=new Switch(a);sync.setText("VSync");sync.setChecked(p.getBoolean("vsync",true));content.addView(sync);
  Switch quality=new Switch(a);
  quality.setText(AppLanguage.text("Adaptive game quality", "Qualidade adaptativa do jogo"));
  quality.setChecked(p.getBoolean("auto_quality",false));
  content.addView(quality);
  Switch ramSaver=new Switch(a);ramSaver.setText(AppLanguage.text("RAM saver","Economia de RAM"));ramSaver.setChecked(p.getBoolean("ram_saver",false));content.addView(ramSaver);
  TextView ramNote=new TextView(a);ramNote.setText(AppLanguage.text("Uses less memory for GPU buffers and compiles one shader at a time. Helps phones with 8 to 12 GB of RAM avoid being closed by Android; new areas may stutter a little more while shaders build. Applies on next game start.","Usa menos memória em buffers da GPU e compila um shader por vez. Ajuda celulares com 8 a 12 GB de RAM a não serem fechados pelo Android; áreas novas podem travar um pouco mais enquanto os shaders compilam. Vale no próximo início do jogo."));content.addView(ramNote);
  Switch fastCores=new Switch(a);fastCores.setText(AppLanguage.text("Fast cores","Núcleos rápidos"));fastCores.setChecked(p.getBoolean("fast_cores",false));content.addView(fastCores);
  TextView coreNote=new TextView(a);coreNote.setText(AppLanguage.text("Keeps the game off the phone's slow efficiency cores so the main threads always run on performance cores. Smoother frame pacing on most phones, but more heat and battery use. Applies on next game start.","Mantém o jogo fora dos núcleos lentos de eficiência, para as threads principais rodarem sempre nos núcleos de desempenho. Ritmo de quadros mais estável na maioria dos celulares, mas mais calor e consumo de bateria. Vale no próximo início do jogo."));content.addView(coreNote);
  TextView title=new TextView(a);title.setText(AppLanguage.text("FPS limit", "Limite de FPS"));title.setTextSize(18);title.setPadding(0,pad,0,8);content.addView(title);
  RadioGroup rates=new RadioGroup(a);for(int n:LIMITS){RadioButton b=new RadioButton(a);b.setId(android.view.View.generateViewId());b.setTag(n);b.setText(n+" FPS");rates.addView(b);if(n==limit(p))rates.check(b.getId());}content.addView(rates);
  TextView note=new TextView(a);note.setText(AppLanguage.text("This limits real game frames. Bloodframe multiplies the output. With VSync off, output does not throttle the game to the display refresh rate; visible frames still depend on the screen.", "O limite vale para quadros reais. Bloodframe multiplica a saída. Com VSync desligado, a saída não limita o jogo à frequência da tela; os quadros visíveis ainda dependem da tela."));content.addView(note);
  ScrollView scroll=new ScrollView(a);scroll.addView(content);
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle(AppLanguage.text("Performance", "Desempenho")).setView(scroll).setNegativeButton(AppLanguage.text("Cancel", "Cancelar"),null).setPositiveButton(AppLanguage.text("Apply", "Aplicar"),null).create();
  dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{int value=(Integer)rates.findViewById(rates.getCheckedRadioButtonId()).getTag();int old=limit(p);boolean oldQuality=p.getBoolean("auto_quality",false);boolean oldSync=p.getBoolean("vsync",true);p.edit().putBoolean("ram_saver",ramSaver.isChecked()).putBoolean("fast_cores",fastCores.isChecked()).putBoolean("auto_quality",quality.isChecked()).putInt("fps_limit",value).putBoolean("vsync",sync.isChecked()).commit();try{write(a);if(a instanceof BionicGameActivity)((BionicGameActivity)a).updateDisplayRate();if(updated!=null)updated.run();dialog.dismiss();}catch(IOException e){p.edit().putBoolean("auto_quality",oldQuality).putInt("fps_limit",old).putBoolean("vsync",oldSync).commit();note.setText(e.getMessage());}}));dialog.show();
 }
}
