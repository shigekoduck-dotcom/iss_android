package ro.cobrabm.fexdroid;
import android.app.*;
import android.content.SharedPreferences;
import android.widget.*;
import java.util.Map;

/** Graphics quality sliders. They map onto the game's own detail controls (tlg_view.cpp) and the
 *  renderer's texture LOD bias; all apply when the game next starts. */
final class BionicGraphicsSettings {
 private static final String[] QUALITY={"Ultra","High","Medium","Low","Very low"};
 private static final String[] QUALITY_PT={"Ultra","Alta","Média","Baixa","Muito baixa"};
 // Texture: sampler LOD bias (higher picks smaller mip levels: less memory bandwidth, blurrier).
 private static final String[] TEXTURE_BIAS={"0","0.5","1","1.5","2"};
 // Shadows: each quality level uses the shadow cascades of a level this many steps lighter.
 private static final int[] SHADOW_STEPS={0,3,6,9,12};
 // Draw distance: multiplier on every LOD distance.
 private static final String[] DRAW_SCALE={"1.0","0.85","0.7","0.55","0.4"};
 // World detail: the lowest dynamic quality level the game may use (the game's default is 1).
 private static final int[] DETAIL_FLOOR={1,3,5,8,12};

 private static int get(SharedPreferences p,String key){int v=p.getInt(key,0);return v<0||v>4?0:v;}
 static String summary(Activity a){
  SharedPreferences p=a.getSharedPreferences("iss",0);
  int changed=0;for(String k:new String[]{"gfx_texture","gfx_shadow","gfx_distance","gfx_detail"})if(get(p,k)!=0)changed++;
  if(changed==0&&!p.getBoolean("gfx_fewer_effects",false))return AppLanguage.text("game defaults","padrão do jogo");
  return AppLanguage.text("custom","personalizado");
 }
 static void environment(SharedPreferences p,Map<String,String> env){
  env.put("TLG_MIP_LOD_BIAS",TEXTURE_BIAS[get(p,"gfx_texture")]);
  env.put("TLG_SHADOW_LEVEL",Integer.toString(SHADOW_STEPS[get(p,"gfx_shadow")]));
  env.put("TLG_LOD_SCALE",DRAW_SCALE[get(p,"gfx_distance")]);
  env.put("TLG_QUALITY_FLOOR",Integer.toString(DETAIL_FLOOR[get(p,"gfx_detail")]));
  env.put("TLG_DYN_CULL",p.getBoolean("gfx_fewer_effects",false)?"2":"0");
 }
 private static String level(int i){return AppLanguage.text(QUALITY[i],QUALITY_PT[i]);}
 private static SeekBar slider(Activity a,LinearLayout content,int pad,String title,String note,SharedPreferences p,String key){
  TextView label=new TextView(a);label.setTextSize(17);label.setPadding(0,pad,0,4);content.addView(label);
  SeekBar bar=new SeekBar(a);bar.setMax(4);bar.setProgress(get(p,key));content.addView(bar);
  TextView help=new TextView(a);help.setText(note);content.addView(help);
  Runnable update=()->label.setText(title+": "+level(bar.getProgress()));update.run();
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int v,boolean user){update.run();}
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){}
  });
  return bar;
 }
 static void show(Activity a,Runnable updated){
  SharedPreferences p=a.getSharedPreferences("iss",0);
  LinearLayout content=new LinearLayout(a);content.setOrientation(1);int pad=Math.round(16*a.getResources().getDisplayMetrics().density);content.setPadding(pad,pad/2,pad,pad);
  TextView intro=new TextView(a);intro.setText(AppLanguage.text("Lower settings give more FPS. Changes apply the next time the game starts.","Configurações menores dão mais FPS. As mudanças valem no próximo início do jogo."));content.addView(intro);
  SeekBar texture=slider(a,content,pad,AppLanguage.text("Texture quality","Qualidade das texturas"),
   AppLanguage.text("Lower samples smaller texture levels: less memory bandwidth, the biggest win on phones. Textures look softer.","Menor usa níveis menores das texturas: menos banda de memória, o maior ganho em celulares. Texturas ficam mais suaves."),p,"gfx_texture");
  // World detail needs a code hook (the quality floor stub, view_hook.h) that the ahead-of-time
  // game code cannot take, so it stays out of sight. Shadow, draw distance and fewer effects are
  // data the probe finds and writes (TLG_VIEW_DATA); the log says "Draw distance (data only)".
  LinearLayout gow3Only=new LinearLayout(a);gow3Only.setOrientation(1);
  SeekBar shadow=slider(a,content,pad,AppLanguage.text("Shadow quality","Qualidade das sombras"),
   AppLanguage.text("Lower uses fewer shadow cascades, so distant shadows fade out sooner and shadow passes cost less.","Menor usa menos cascatas de sombra: sombras distantes somem antes e custam menos."),p,"gfx_shadow");
  SeekBar distance=slider(a,content,pad,AppLanguage.text("Draw distance","Distância de visão"),
   AppLanguage.text("Lower switches buildings and objects to simpler models closer to you.","Menor troca prédios e objetos por modelos mais simples mais perto de você."),p,"gfx_distance");
  SeekBar detail=slider(a,gow3Only,pad,AppLanguage.text("World detail","Detalhe do mundo"),
   AppLanguage.text("Keeps the game on its lighter detail levels (fewer objects and lights). Very low can make textures stream back in slowly.","Mantém o jogo nos níveis de detalhe mais leves (menos objetos e luzes). Muito baixa pode fazer texturas demorarem a voltar."),p,"gfx_detail");
  Switch effects=new Switch(a);effects.setText(AppLanguage.text("Fewer crowds and particles in heavy scenes","Menos multidão e partículas em cenas pesadas"));effects.setChecked(p.getBoolean("gfx_fewer_effects",false));effects.setPadding(0,pad,0,0);content.addView(effects);
  ScrollView scroll=new ScrollView(a);scroll.addView(content);
  new AlertDialog.Builder(a).setTitle(AppLanguage.text("Graphics quality","Qualidade gráfica")).setView(scroll)
   .setNeutralButton(AppLanguage.text("Defaults","Padrão"),(d,w)->{p.edit().putInt("gfx_texture",0).putInt("gfx_shadow",0).putInt("gfx_distance",0).putInt("gfx_detail",0).putBoolean("gfx_fewer_effects",false).commit();if(updated!=null)updated.run();})
   .setNegativeButton(AppLanguage.text("Cancel","Cancelar"),null)
   .setPositiveButton(AppLanguage.text("Apply","Aplicar"),(d,w)->{p.edit().putInt("gfx_texture",texture.getProgress()).putInt("gfx_shadow",shadow.getProgress()).putInt("gfx_distance",distance.getProgress()).putInt("gfx_detail",detail.getProgress()).putBoolean("gfx_fewer_effects",effects.isChecked()).commit();if(updated!=null)updated.run();})
   .show();
 }
}
