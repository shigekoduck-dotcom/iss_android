package ro.cobrabm.fexdroid;
import android.app.*;
import android.content.SharedPreferences;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** One persisted setting for launcher and in-game UI; atomic publication to the presenter. */
final class BionicPerformanceSettings {
 static final int[] LIMITS={30,40,45,60,120,240};
 static int chosen(SharedPreferences p){int n=p.getInt("fps_limit",60);for(int v:LIMITS)if(n==v)return n;return 60;}
 /** Heat guard: 30 while the phone reports severe thermal status (BionicGameActivity), 0 otherwise. */
 static volatile int heatCap=0;
 static boolean heatGuard(SharedPreferences p){return p.getBoolean("heat_guard",true);}
 static int limit(SharedPreferences p){int n=chosen(p);return heatCap>0&&n>heatCap?heatCap:n;}
 static String summary(Activity a){SharedPreferences p=a.getSharedPreferences("iss",0);return limit(p)+" FPS · VSync "+(p.getBoolean("vsync",true)?AppLanguage.text("on", "ligado"):AppLanguage.text("off", "desligado"))+(p.getBoolean("ram_saver",false)?" · "+AppLanguage.text("RAM saver","Economia de RAM"):"")+(p.getBoolean("fast_cores",false)?" · "+AppLanguage.text("Fast cores","Núcleos rápidos"):"");}
 /** Launch-time options ("RAM saver", "Fast cores"): they apply when the game next starts. */
 /** Shigeko: stronger AOT code generation (iss_aot.py OPTIMIZED); on unless turned off. */
 static boolean aotOptimized(SharedPreferences p){return p.getBoolean("aot_optimized",true);}
 static boolean idleSubmit(SharedPreferences p){return p.getBoolean("idle_submit",true);}
 static boolean perfLog(SharedPreferences p){return p.getBoolean("perf_log",false);}
 static boolean bindHelper(SharedPreferences p){return p.getBoolean("bind_helper",false);}
 static void environment(SharedPreferences p,java.util.Map<String,String> env){
  env.put("ISS_AOT_OPTIMIZED",aotOptimized(p)?"1":"0");
  env.put("TLG_SUBMIT_WHEN_IDLE_US",idleSubmit(p)?"250":"0");
  if(perfLog(p))env.put("TLG_FRAME_STATS","1");
  env.put("TLG_TEXTURE_HELPER",bindHelper(p)?"1":"0");
  if(p.getBoolean("ram_saver",false)){
   // Fewer idle staging blocks kept (512 MB -> 128 MB), one background shader compile at a
   // time, a smaller saved driver pipeline cache, and smaller GPU memory blocks.
   env.put("TLG_STAGING_KEEP_MB","128");
   env.put("TLG_GPU_COMPILER_WORKERS","1");
   env.put("TLG_DRIVER_CACHE_MAX_MB","256");
   // Smaller GPU stream and constant rings, the sizes Bloodborne Android ships by default.
   env.put("TLG_STREAM_BUFFER_MB","32");
   env.put("TLG_CONSTANT_RING_MB","16");
   if(!"0".equals(env.get("ISS_VMA_BLOCK_MB")))env.put("ISS_VMA_BLOCK_MB","32");
  }
  boolean cool=p.getBoolean("cooler_running",false);
  env.put("ISS_FAST_CORES",!cool&&p.getBoolean("fast_cores",false)?"1":"0");
  if(cool){
   // Sleep instead of spinning while the GPU threads wait for work, and keep Android's
   // normal timer slack so short game sleeps are batched instead of waking a core each time.
   env.put("TLG_PIPE_SPIN_US","0");
   env.put("TLG_PIPE_RING_SLEEP","1");
   env.put("TLG_SHORT_SLEEP_SLACK","0");
   // Android 15+: the performance hint session prefers power efficiency to boosting.
   env.put("TLG_ADPF_EFFICIENT","1");
  }
  if(p.getBoolean("shader_prebuild",false)){
   // Build every pipeline saved by earlier sessions behind a loading screen, in parallel,
   // before the first frame, instead of while playing.
   env.put("TLG_BACKGROUND_WARMUP","0");
   env.put("TLG_PARALLEL_WARMUP","1");
  }
  env.put("TLG_ASYNC_SHADERS",p.getBoolean("async_shaders",false)?"1":"0");
  // Writable hot pages (TLG_HOT_PAGES) were removed from the menu: on the Odin 3 (Adreno 830)
  // they crashed the game or dropped it to a very low frame rate. Old installs: forced off.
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
  Switch cool=new Switch(a);cool.setText(AppLanguage.text("Cooler running","Funcionamento mais frio"));cool.setChecked(p.getBoolean("cooler_running",false));content.addView(cool);
  TextView coolNote=new TextView(a);coolNote.setText(AppLanguage.text("Lets the game's GPU threads sleep instead of spinning while they wait, turns off Fast cores and asks Android for sustained performance (steady clocks instead of bursts). Runs cooler and longer before throttling; peak FPS may drop a little. A lower FPS limit (30, 40 or 45) helps the most.","Deixa as threads de GPU dormirem em vez de girar enquanto esperam, desliga Núcleos rápidos e pede ao Android desempenho sustentado (clocks estáveis em vez de picos). Esquenta menos e demora mais para reduzir o clock; o FPS máximo pode cair um pouco. Um limite de FPS menor (30, 40 ou 45) ajuda mais."));content.addView(coolNote);
  TextView shaderTitle=new TextView(a);shaderTitle.setText(AppLanguage.text("Shaders","Shaders"));shaderTitle.setTextSize(18);shaderTitle.setPadding(0,pad,0,8);content.addView(shaderTitle);
  Switch prebuild=new Switch(a);prebuild.setText(AppLanguage.text("Build saved shaders before starting","Compilar shaders salvos antes de iniciar"));prebuild.setChecked(p.getBoolean("shader_prebuild",false));content.addView(prebuild);
  TextView prebuildNote=new TextView(a);prebuildNote.setText(AppLanguage.text("Every shader the game used in earlier sessions is built behind a loading screen before the first frame, so areas you have visited do not stutter. Starting takes longer. Shaders the game has never used still build while playing.","Todo shader usado em sessões anteriores é compilado numa tela de carregamento antes do primeiro quadro, então áreas já visitadas não travam. O início demora mais. Shaders nunca usados ainda compilam durante o jogo."));content.addView(prebuildNote);
  Switch optimized=new Switch(a);optimized.setText(AppLanguage.text("Optimized CPU code (compiled again once)","Código de CPU otimizado (compila de novo uma vez)"));optimized.setChecked(aotOptimized(p));content.addView(optimized);
  TextView optimizedNote=new TextView(a);optimizedNote.setText(AppLanguage.text("The game's code is compiled for your phone with stronger optimization (LLVM -O2, ARMv8.4). Can make busy scenes smoother. The first start after turning it on or off compiles again (both versions are kept, so switching back is instant later). Turn it off if the game crashes or behaves oddly.","O código do jogo é compilado com otimização mais forte (LLVM -O2, ARMv8.4). Pode suavizar cenas pesadas. O primeiro início depois de mudar compila de novo (as duas versões ficam guardadas). Desligue se o jogo travar ou agir estranho."));content.addView(optimizedNote);
  Switch idle=new Switch(a);idle.setText(AppLanguage.text("Feed the GPU when it is idle","Alimentar a GPU quando ociosa"));idle.setChecked(idleSubmit(p));content.addView(idle);
  TextView idleNote=new TextView(a);idleNote.setText(AppLanguage.text("Sends finished drawing work to the GPU as soon as it runs out of work, instead of waiting for a bigger batch (from the PC renderer V2). Can help in heavy fights. Turn it off if you see flicker or lower FPS.","Envia o trabalho pronto para a GPU assim que ela fica sem trabalho, sem esperar um lote maior (do renderer V2 do PC). Pode ajudar em lutas pesadas. Desligue se houver tremulação ou FPS menor."));content.addView(idleNote);
  Switch perfLog=new Switch(a);perfLog.setText(AppLanguage.text("Detailed performance log","Log de desempenho detalhado"));perfLog.setChecked(perfLog(p));content.addView(perfLog);
  TextView perfLogNote=new TextView(a);perfLogNote.setText(AppLanguage.text("Adds where each frame's time goes (GPU waits, shader builds, uploads) to the log you send. Costs a little speed: turn it on only to send a log of a slow scene.","Adiciona ao log para onde vai o tempo de cada quadro (esperas da GPU, shaders, envios). Custa um pouco de desempenho: ligue só para enviar o log de uma cena lenta."));content.addView(perfLogNote);
  Switch heat=new Switch(a);heat.setText(AppLanguage.text("Drop to 30 FPS when the phone gets hot","Cair para 30 FPS quando o aparelho esquentar"));heat.setChecked(heatGuard(p));content.addView(heat);
  TextView heatNote=new TextView(a);heatNote.setText(AppLanguage.text("When Android reports severe heat, the FPS limit drops to 30 until the phone cools down, then goes back to your choice. Less heat and less throttling stutter.","Quando o Android indica calor severo, o limite cai para 30 FPS até o aparelho esfriar, depois volta ao escolhido. Menos calor e menos travadas por estrangulamento."));content.addView(heatNote);
  Switch helper=new Switch(a);helper.setText(AppLanguage.text("Parallel texture binding (experimental)","Texturas em paralelo (experimental)"));helper.setChecked(bindHelper(p));content.addView(helper);
  TextView helperNote=new TextView(a);helperNote.setText(AppLanguage.text("Looks up each draw's textures on a second CPU core while the main GPU thread works, which can raise FPS in busy streets where that thread is the limit. Uses a bit more power. Turn it off if you see wrong textures or crashes.","Procura as texturas de cada desenho em um segundo núcleo enquanto a thread principal da GPU trabalha; pode subir o FPS em ruas cheias. Gasta um pouco mais de energia. Desligue se houver texturas erradas ou travamentos."));content.addView(helperNote);
  Switch async=new Switch(a);async.setText(AppLanguage.text("Compile new shaders in the background","Compilar shaders novos em segundo plano"));async.setChecked(p.getBoolean("async_shaders",false));content.addView(async);
  TextView asyncNote=new TextView(a);asyncNote.setText(AppLanguage.text("A new shader no longer freezes the frame: what uses it appears a moment later instead. Removes most remaining hitches.","Um shader novo não congela mais o quadro: o que o usa aparece um instante depois. Remove a maioria das travadas restantes."));content.addView(asyncNote);
  TextView title=new TextView(a);title.setText(AppLanguage.text("FPS limit", "Limite de FPS"));title.setTextSize(18);title.setPadding(0,pad,0,8);content.addView(title);
  RadioGroup rates=new RadioGroup(a);for(int n:LIMITS){RadioButton b=new RadioButton(a);b.setId(android.view.View.generateViewId());b.setTag(n);b.setText(n+" FPS");rates.addView(b);if(n==chosen(p))rates.check(b.getId());}content.addView(rates);
  TextView note=new TextView(a);note.setText(AppLanguage.text("This limits real game frames. Bloodframe multiplies the output. With VSync off, output does not throttle the game to the display refresh rate; visible frames still depend on the screen.", "O limite vale para quadros reais. Bloodframe multiplica a saída. Com VSync desligado, a saída não limita o jogo à frequência da tela; os quadros visíveis ainda dependem da tela."));content.addView(note);
  ScrollView scroll=new ScrollView(a);scroll.addView(content);
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle(AppLanguage.text("Performance", "Desempenho")).setView(scroll).setNegativeButton(AppLanguage.text("Cancel", "Cancelar"),null).setPositiveButton(AppLanguage.text("Apply", "Aplicar"),null).create();
  dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{int value=(Integer)rates.findViewById(rates.getCheckedRadioButtonId()).getTag();int old=chosen(p);boolean oldQuality=p.getBoolean("auto_quality",false);boolean oldSync=p.getBoolean("vsync",true);p.edit().remove("hot_pages").putBoolean("aot_optimized",optimized.isChecked()).putBoolean("idle_submit",idle.isChecked()).putBoolean("perf_log",perfLog.isChecked()).putBoolean("heat_guard",heat.isChecked()).putBoolean("bind_helper",helper.isChecked()).putBoolean("cooler_running",cool.isChecked()).putBoolean("shader_prebuild",prebuild.isChecked()).putBoolean("async_shaders",async.isChecked()).putBoolean("ram_saver",ramSaver.isChecked()).putBoolean("fast_cores",fastCores.isChecked()).putBoolean("auto_quality",quality.isChecked()).putInt("fps_limit",value).putBoolean("vsync",sync.isChecked()).commit();try{write(a);if(a instanceof BionicGameActivity)((BionicGameActivity)a).updateDisplayRate();if(updated!=null)updated.run();dialog.dismiss();}catch(IOException e){p.edit().putBoolean("auto_quality",oldQuality).putInt("fps_limit",old).putBoolean("vsync",oldSync).commit();note.setText(e.getMessage());}}));dialog.show();
 }
}
