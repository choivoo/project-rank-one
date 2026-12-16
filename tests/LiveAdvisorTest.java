import java.io.*;import java.util.*;import com.rankone.core.*;
class LiveAdvisorTest {
 static BattleTracker.Line l(String s,double x,double y){return new BattleTracker.Line(s,x,y,.13,.04);}
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);System.out.println("PASS "+msg);}
 public static void main(String[] args)throws Exception{
  String a="app/src/main/assets/generated/";
  Dex d=new Dex(new FileInputStream(a+"species.tsv"),new FileInputStream(a+"moves.tsv"));d.loadForms(new FileInputStream(a+"catalog.tsv"));d.loadRules(new FileInputStream(a+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(a+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(a+"champions_moves.tsv"));d.loadWeights(new FileInputStream(a+"weights.tsv"));
  Identity id=new Identity(d);id.remember("세일렌","730");
  BattleTracker t=new BattleTracker(d,id,BattleTracker.Layout.standard());LiveAdvisor advisor=new LiveAdvisor(d,Map.of(),100);
  check(!advisor.advise(t).actionable,"unknown frame waits");
  t.update(List.of(l("선출",.45,.03),l("한카리아스",.1,.2),l("세일렌",.1,.3),l("대도각참",.1,.4),l("리자몽",.7,.2),l("갸라도스",.7,.3),l("팬텀",.7,.4)));
  var p=advisor.advise(t);check(p.actionable&&p.headline.contains("추천 선봉")&&p.body.contains("후속"),"한국어 선출 · 별명 매핑 · 후속");
  check(t.own.party.contains("730"),"nickname maps to species");
  check(advisor.advise(t).headline.equals(p.headline),"repeated preview does not advance selection");
  t.update(List.of(l("기술 선택",.5,.05),l("상대 리자몽",.7,.1),l("100%",.85,.1),l("한카리아스",.1,.6),l("170/170",.24,.6),l("스톤에지",.6,.75),l("지진 0/10",.6,.85),l("드래곤클로",.8,.75)));
  var move=advisor.advise(t);check(move.actionable&&move.headline.contains("추천 기술"),"move recommendation");
  check(!move.headline.contains("지진")&&!move.body.contains("대안 · 지진"),"zero PP excluded");
  check(move.body.contains("시나리오 평가 (승률 아님)"),"uncertainty label, no fabricated win rate");
  t.update(List.of(l("상대 리자몽은 화염방사를 사용했다!",.1,.65)));
  check(t.opp.confirmedMoves.values().stream().anyMatch(x->x.contains("flamethrower")),"observed move recorded");
  t.update(List.of(l("교체할 포켓몬",.3,.05),l("누리레느",.1,.6),l("대도각참",.1,.75)));
  var sw=advisor.advise(t);check(sw.actionable&&sw.headline.contains("추천 교체"),"switch recommendation");
  t.update(List.of(l("배틀에서이겼",.2,.3)));check(!advisor.advise(t).actionable,"result stops advice");
  System.out.println("PASS LIVE ADVISOR 10");
 }
}
