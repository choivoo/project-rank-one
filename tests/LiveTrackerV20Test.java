import com.rankone.core.*;
import java.io.*;
import java.util.*;
class LiveTrackerV20Test {
 static int n;
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);n++;}
 static BattleTracker.Line l(String s,double x,double y){return new BattleTracker.Line(s,x,y,.10,.03);}
 static byte[] v(int n){byte[] x=new byte[SpeciesVision.LENGTH];Arrays.fill(x,(byte)n);return x;}
 public static void main(String[] args)throws Exception {
  String p="app/src/main/assets/generated/";Dex d=new Dex(new FileInputStream(p+"species.tsv"),new FileInputStream(p+"moves.tsv"));d.loadForms(new FileInputStream(p+"catalog.tsv"));d.loadRules(new FileInputStream(p+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(p+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(p+"champions_moves.tsv"));
  BattleTracker t=new BattleTracker(d);t.seedOwn(List.of("303","445","730","908","6","778"));t.phase=Observation.Phase.PREVIEW;
  t.update(List.of(l("선출",.48,.02),l("입치트",.05,.30),l("한카리아스",.20,.40),l("누리레느",.30,.50),l("갸라도스",.73,.30),l("팬텀",.73,.40),l("망나뇽",.73,.50)));
  ok(t.opp.party.equals(Set.of("130","94","149")),"own names never split into opponent roster");
  String regional=d.species.values().stream().filter(x->x.en.equals("raichu-alola")).findFirst().orElseThrow().id;
  ok(t.applyVisual(regional,true,true,false),"regional icon accepted");ok(t.opp.forms.get("26").equals(regional),"regional form independent from base family");
  ok(HudSnapshot.from(t).opponent.stream().anyMatch(x->x.formId.equals(regional)&&x.types.contains("에스퍼")),"HUD preserves regional form and types");
  SpeciesVision vision=new SpeciesVision(List.of(new SpeciesVision.Ref("26","icon",v(50)),new SpeciesVision.Ref(regional,"icon",v(0)),new SpeciesVision.Ref("94","icon",v(255))),d.baseSpecies);
  var r=vision.search(v(0),Set.of());ok(regional.equals(PreviewConsensus.decide(vision,List.of(r,r)).id()),"two exact form observations retain regional identifier");
  BattleForecast.Input input=new BattleForecast.Input(t,Map.of());ok(input.ready(),"partial known opponent roster can be simulated");
  var f=BattleForecast.estimate(d,input,20,1000);ok(f.notice.contains("미확인 슬롯")&&f.selection.keySet().stream().allMatch(t.opp.party::contains),"hypothetical identities excluded from roster and marginal display");
  t.update(List.of(l("가랏! 한카리아스!",.15,.75),l("상대는 갸라도스를 내보냈다!",.2,.75)),true);
  ok(t.battleStarted()&&!t.previewAllowed()&&t.phase!=Observation.Phase.PREVIEW,"battle entrance supersedes stale preview flag");
  t.update(List.of(l("갸라도스",.72,.10),l("100%",.84,.10),l("한카리아스",.10,.6),l("211/211",.23,.60),l("지진",.6,.75),l("스케일샷",.8,.75)),true);
  ok(t.phase==Observation.Phase.MOVE_MENU&&t.turn==1,"first action menu enters turn 1");
  String firstKey=new BattleForecast.Input(t,Map.of()).key;
  t.update(List.of());ok(firstKey.equals(new BattleForecast.Input(t,Map.of()).key),"animation OCR blanks do not invalidate board forecast");
  t.update(List.of(l("상대의 갸라도스는 폭포오르기를 썼다!",.15,.7)),true);
  ok(t.opp.confirmedMoves.get("130").contains("waterfall"),"Korean alternate move wording");
  t.update(List.of(l("상대의 갸라도스는 폭포오르기를 썼다!",.15,.7)));
  ok(t.opp.attackCount==1,"duplicate video frames do not duplicate action");
  t.update(List.of(l("한카리아스는 데미지를 입었다!",.15,.7),l("상대의 팬텀",.15,.6)));
  ok("130".equals(t.opp.active),"unrelated opponent mention cannot switch active");
  t.update(List.of(l("갸라도스",.72,.10),l("60%",.84,.10),l("한카리아스",.10,.6),l("151/211",.23,.60),l("지진",.6,.75),l("스케일샷",.8,.75)));
  ok(t.turn==2&&t.own.hpPercent==72&&t.opp.hpPercent==60,"turn and HP refresh");
  ok(!firstKey.equals(new BattleForecast.Input(t,Map.of()).key),"new evidence invalidates forecast");
  t.update(List.of(l("상대는 팬텀을 내보냈다!",.15,.7)));
  ok("94".equals(t.opp.active)&&t.opp.entered.equals(Set.of("130","94")),"switch updates selected evidence");
  t.update(List.of(l("선출",.48,.02),l("입치트",.73,.3)),true);
  ok(t.phase!=Observation.Phase.PREVIEW&&!t.opp.party.contains("303"),"no return to preview or cross-side injection");
  System.out.println("LiveTrackerV20Test "+n+" checks passed");
 }
}
