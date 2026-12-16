package com.rankone.mobile;
import android.app.Activity;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.app.AlertDialog;
import java.text.Normalizer;
import java.util.*;
import java.util.function.Consumer;

/** Public launcher intents only: never inject input, resize another task, or spoof its UI. */
final class GameLauncher {
 private GameLauncher(){}
 private static String normalized(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 static boolean championsLabel(String label){String n=normalized(label);return n.contains("포켓몬챔피언스")||n.contains("pokémonchampions")||n.contains("pokemonchampions")||n.contains("ポケモンチャンピオンズ");}
 static void choose(Activity activity,Consumer<Intent> selected){
  Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
  Map<String,ResolveInfo> candidates=new LinkedHashMap<>();
  try{for(ResolveInfo r:activity.getPackageManager().queryIntentActivities(query,0)){
   if(r.activityInfo==null||r.activityInfo.packageName.equals(activity.getPackageName()))continue;
   if(championsLabel(r.loadLabel(activity.getPackageManager()).toString()))candidates.putIfAbsent(r.activityInfo.packageName,r);
  }}catch(Exception ignored){}
  if(candidates.isEmpty()){new AlertDialog.Builder(activity).setTitle("포켓몬 챔피언스 앱을 찾을 수 없음").setMessage("공식 게임 앱이 설치되어 있는지 확인하세요. 게임이 없는 기기에서는 오프라인 예시와 전략 기능을 사용할 수 있습니다.").setPositiveButton("확인",null).show();return;}
  var items=new ArrayList<>(candidates.values());
  Consumer<ResolveInfo> open=r->selected.accept(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(r.activityInfo.packageName,r.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT));
  if(items.size()==1){open.accept(items.get(0));return;}
  String[] labels=items.stream().map(r->r.loadLabel(activity.getPackageManager()).toString()).toArray(String[]::new);
  new AlertDialog.Builder(activity).setTitle("실행할 게임 선택").setItems(labels,(d,i)->open.accept(items.get(i))).setNegativeButton("취소",null).show();
 }
}
