import com.rankone.core.*;
import java.io.*;
import java.util.*;
class LiveHudV21Test {
 static int checks=0;
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);checks++;}
 static BattleTracker.Line l(String s,double x,double y,double w){return new BattleTracker.Line(s,x,y,w,.028);}
 public static void main(String[] args)throws Exception{
  String p="app/src/main/assets/generated/";Dex d=new Dex(new FileInputStream(p+"species.tsv"),new FileInputStream(p+"moves.tsv"));d.loadForms(new FileInputStream(p+"catalog.tsv"));d.loadRules(new FileInputStream(p+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(p+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(p+"champions_moves.tsv"));
  BattleTracker t=new BattleTracker(d);t.requireLiveHud();t.seedOwn(List.of("303","445","730","908","6","778"));t.phase=Observation.Phase.MOVE_MENU;
  t.opp.party.addAll(List.of("6","376","658","94","149","130"));t.opp.visualIdentities.addAll(t.opp.party);
  t.opp.active="6";t.opp.entered.add("6");t.opp.hpPercent=100;t.own.active="6";t.own.entered.add("6");t.own.hpPercent=100;
  var menu=List.of(l("메타그로스",.83,.06,.10),l("10%",.91,.11,.04),l("한카리아스",.07,.83,.13),l("109/211",.14,.88,.07),l("COMMAND",.83,.30,.10),l("싸운다",.92,.58,.057),l("리자몽",.74,.49,.09),l("개굴닌자",.70,.42,.09));
  t.update(menu);
  ok(t.livePairReady()&&"376".equals(t.opp.active)&&"445".equals(t.own.active),"screenshot: current Metagross vs Garchomp, stale Charizard corrected");
  ok(t.opp.hpPercent==10&&t.own.hpCurrent==109&&t.own.hpMax==211&&t.own.hpPercent==52,"actual HP 10% and 109/211");
  ok(!t.opp.entered.contains("6")&&!t.own.entered.contains("6"),"weak old active removed from confirmed selections");
  ok(!t.opp.lastHp.containsKey("6")&&t.opp.lastHp.get("376")==10,"HP not duplicated across roster");
  ok(t.phase==Observation.Phase.MOVE_MENU,"main command recognized");
  Map<String,LiveAdvisor.OwnSet> sets=Map.of("445",new LiveAdvisor.OwnSet(new int[]{211,177,115,90,115,139},"까칠한피부","",List.of("earthquake","scale-shot","rock-tomb","stealth-rock"),""),"6",new LiveAdvisor.OwnSet(null,"","",List.of("dragon-pulse"),""));
  var advice=new LiveAdvisor(d,sets,150).advise(t);ok(!advice.headline.contains("용의파동")&&advice.body.contains("한카리아스")&&advice.body.contains("메타그로스"),"own move pool from actual Garchomp, not Charizard");
  ok(new BattleForecast.Input(t,sets).ready(),"forecast reacts to verified paired HUD");
  ok(!t.applyVisual("6",true,false,false)&&"376".equals(t.opp.active),"visual match cannot override direct HUD");
  t.update(List.of(l("상대는 보만다를 내보냈다!",.2,.6,.21)));ok(!t.livePairReady(),"switch invalidates previous HUD");
  ok(!new BattleForecast.Input(t,sets).ready(),"no stale forecast after switch");
  t.update(List.of(l("보만다",.83,.06,.09),l("84%",.91,.11,.04),l("한카리아스",.07,.83,.13),l("109/211",.14,.88,.07),l("싸운다",.92,.58,.057)));
  ok("373".equals(t.opp.active)&&t.opp.hpPercent==84&&t.livePairReady()&&t.opp.party.contains("373"),"new verified Salamence replaces weak roster slot");
  t.invalidateLiveHud();ok(!t.livePairReady(),"blocked frame cannot leave stale probability");
  ok(t.refreshHudOnly(List.of(l("보만다",.83,.06,.09),l("84%",.91,.11,.04),l("한카리아스",.07,.83,.13),l("109/211",.14,.88,.07)))&&t.livePairReady(),"enlarged direct HUD re-read");
  ok(PreviewTypeHints.compatible(d.species.get("373"),Set.of("드래곤","비행"))&&!PreviewTypeHints.compatible(d.species.get("658"),Set.of("드래곤","비행")),"dragon/flying badges exclude water/dark Greninja");
  System.out.println("LiveHudV21Test "+checks+" checks passed");
 }
}
