import com.rankone.core.*;import java.util.*;import java.io.*;
class TacticalReadTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);}
 static BattleTracker.Line l(String s,double x,double y){return new BattleTracker.Line(s,x,y,.13,.04);}
 public static void main(String[] args)throws Exception{
 String p="app/src/main/assets/generated/";Dex d=new Dex(new FileInputStream(p+"species.tsv"),new FileInputStream(p+"moves.tsv"));d.loadLearnsets(new FileInputStream(p+"learnsets.tsv"));d.loadRules(new FileInputStream(p+"move_rules.tsv"));d.loadForms(new FileInputStream(p+"catalog.tsv"));d.loadChampionMoves(new FileInputStream(p+"champions_moves.tsv"));d.loadNames(new FileInputStream(p+"abilities.tsv"),d.abilities);d.loadNames(new FileInputStream(p+"items.tsv"),d.items);d.loadWeights(new FileInputStream(p+"weights.tsv"));
 BattleTracker t=new BattleTracker(d);t.own.party.addAll(List.of("445","730","303","908","6","778"));t.opp.party.addAll(List.of("130","94","149","248","479","3"));
 var empty=OpponentModel.profile(d,d.species.get("130"),100,OpponentModel.Evidence.empty(),Map.of());check(empty.item.startsWith("도구 후보")&&empty.ability.startsWith("특성 후보")&&empty.scenarios.size()==12,"hidden data remains modeled, six roles and two variants");
 List<BattleTracker.Line> hud=List.of(l("턴 1",.1,.02),l("갸라도스",.72,.08),l("100%",.84,.08),l("한카리아스",.12,.65),l("211/211",.25,.65),l("지진",.65,.8),l("스케일샷",.82,.8),l("기술 선택",.4,.95));
 t.update(hud);check(t.opp.entered.contains("130")&&"130".equals(t.opp.firstLead),"observed actual first opponent");
 t.update(List.of(l("상대의 갸라도스의 특성 위협 발동!",.1,.55)));check("위협".equals(t.opp.confirmedAbilities.get("130")),"explicit ability evidence");
 t.update(List.of(l("상대의 갸라도스는 폭포오르기를 사용했다!",.1,.6)));
 t.update(List.of(l("상대의 갸라도스는 폭포오르기를 사용했다!",.1,.6)));check(t.opp.confirmedMoves.get("130").contains("waterfall")&&t.opp.attackCount==1,"same OCR event deduplicated");
 t.update(List.of(l("턴 2",.1,.02),l("갸라도스",.72,.08),l("58%",.84,.08),l("한카리아스",.12,.65),l("141/211",.25,.65),l("지진",.65,.8),l("스케일샷",.82,.8),l("기술 선택",.4,.95)));
 check(t.opp.damageEvidence.size()==1&&t.opp.damageEvidence.get(0).loss==70,"actual own HP damage observation");
 t.update(List.of(l("상대의 갸라도스는 자뭉열매를 먹었다!",.1,.6)));check("sitrus-berry".equals(t.opp.confirmedItems.get("130"))&&t.opp.itemSpent.contains("130"),"berry observed and consumed");
 t.update(List.of(l("상대의 갸라도스는 자뭉열매를 먹었다!",.1,.6)));check(t.opp.itemSpent.size()==1,"repeated berry remains spent");
 var saved=Map.of("445",new LiveAdvisor.OwnSet(new int[]{211,177,115,90,115,139},"까칠한피부","하반열매",List.of("지진","스케일샷","암석봉인","스텔스록"),""));
 var inferred=OpponentModel.profile(d,d.species.get("130"),58,OpponentModel.Evidence.from(t.opp,"130"),saved);
 check(inferred.scenarios.stream().allMatch(s->s.mon.item.equals("sitrus-berry")&&s.mon.itemConsumed&&s.mon.ability.equals("위협")&&s.mon.moves.stream().anyMatch(m->m.id.equals("waterfall"))),"confirmed evidence is used by every simulated opponent");
 check(inferred.item.contains("소모")&&inferred.stats.contains("스피드")&&inferred.evidenceCount==1,"range and spent status exposed");
 var snap=HudSnapshot.from(t,saved);check(snap.opponent.size()==6&&snap.opponent.stream().allMatch(m->!m.role.isEmpty()&&!m.itemInfo.isEmpty()),"full six opponent dossiers");
 t.update(List.of(l("상대는 팬텀을 내보냈다!",.1,.6)));t.update(List.of(l("상대는 팬텀을 내보냈다!",.1,.6)));t.update(List.of(l("상대는 망나뇽을 내보냈다!",.1,.6)));
 check(t.opp.entered.size()==3&&t.opp.switchCount==2,"three observed selections and switch event count");
 t.update(List.of(l("턴 3",.1,.02),l("망나뇽",.72,.08),l("100%",.84,.08),l("한카리아스",.12,.65),l("141/211",.25,.65),l("지진",.65,.8),l("스케일샷",.82,.8),l("기술 선택",.4,.95)));
 var profile=OpponentModel.profile(d,d.species.get("149"),100,OpponentModel.Evidence.from(t.opp,"149"),saved);
 var mine=OpponentModel.configured(d,d.species.get("445"),saved.get("445"),67);
 var r=TacticalRead.assess(d,t,new Battle.Side(List.of(mine)),profile,saved,200);
 check(!r.choices.isEmpty()&&!r.predictions.isEmpty()&&Math.abs(r.predictions.stream().mapToDouble(x->x.probability).sum()-1)<1e-8,"weighted opponent action distribution sums to 100%");
 check(r.predictions.stream().filter(x->x.label.contains("교체")).allMatch(x->x.label.contains("팬텀")||x.label.contains("갸라도스"))&&r.predictions.stream().anyMatch(x->x.label.contains("교체")),"only actually selected bench switch candidates");
 var advise=new LiveAdvisor(d,saved,200).advise(t);check(advise.actionable&&advise.body.contains("상대 예상 행동")&&advise.body.contains("추천도")&&advise.body.contains("승률 아님"),"live recommendations include matchup prediction and relative score");
 System.out.println("PASS OPPONENT TACTICAL INTELLIGENCE");
 }
}
