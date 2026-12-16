import com.rankone.core.*;import java.io.*;import java.util.*;
public class CombatLabTest {
 static void ok(boolean v,String name){if(!v)throw new AssertionError(name);System.out.println("PASS "+name);}
 static BattleTracker.Line line(String s){return new BattleTracker.Line(s,.4,.8,.3,.1);}
 public static void main(String[] args)throws Exception{
  String a="app/src/main/assets/generated/";Dex d=new Dex(new FileInputStream(a+"species.tsv"),new FileInputStream(a+"moves.tsv"));
  d.loadForms(new FileInputStream(a+"catalog.tsv"));d.loadRules(new FileInputStream(a+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(a+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(a+"champions_moves.tsv"));d.loadNames(new FileInputStream(a+"abilities.tsv"),d.abilities);d.loadNames(new FileInputStream(a+"items.tsv"),d.items);
  var t=new BattleTracker(d);t.own.party.add("445");t.opp.party.add("730");t.opp.active="730";t.own.active="445";t.turn=1;t.phase=Observation.Phase.RESOLVING;
  t.update(List.of(line("상대의 누리레느는 화상을 입었다!")));
  ok(t.opp.conditions.get("730")==Battle.Status.BURN,"observed burn from explicit log");
  t.update(List.of(line("상대의 누리레느의 스피드가 크게 올랐다!")));
  t.update(List.of(line("상대의 누리레느의 스피드가 크게 올랐다!")));
  ok(t.opp.ranks.get("730")[5]==2,"rank increase applied once on duplicate frame");
  var snap=HudSnapshot.from(t);
  ok(snap.opponent.get(0).evidence.status==Battle.Status.BURN,"snapshot carries status evidence");
  ok(snap.opponent.get(0).evidence.ranks()[5]==2,"snapshot carries rank evidence");
  var own=new LiveAdvisor.OwnSet(new int[]{180,180,110,90,90,150},"까칠한피부","",List.of("earthquake","dragon-claw"),"");
  var maps=Map.of("445",own);
  var as=CombatLab.Slot.observed(snap.own.get(0),true,own);var bs=CombatLab.Slot.observed(snap.opponent.get(0),false,null);
  var am=CombatLab.model(d,as,null,maps);var bm=CombatLab.model(d,bs,null,maps);
  ok(am.minSpeed()==150&&am.maxSpeed()==150,"own speed respects registered actual stat");
  ok(bm.cases().stream().allMatch(m->m.status==Battle.Status.BURN&&m.stages[5]==2),"opponent cases reflect persistent observed status/rank");
  var pair=CombatLab.pair(am,bm);
  ok(pair.outgoing().stream().anyMatch(x->x.name().equals("지진")&&x.maxHp()>0&&x.confirmed()),"registered attack has calculated HP range");
  ok(!pair.incoming().isEmpty(),"bidirectional move damage available");
  var edited=CombatLab.model(d,bs,new CombatLab.Setup(new int[]{200,80,100,120,100,100},null,"",75,Battle.Status.PARALYSIS,new int[8]),maps);
  ok(edited.minSpeed()==50&&edited.maxSpeed()==50,"what-if paralysis modifies speed");
  ok(edited.cases().stream().allMatch(m->m.hp==150&&m.status==Battle.Status.PARALYSIS),"what-if HP/status applied");
  ok(t.opp.conditions.get("730")==Battle.Status.BURN&&t.opp.ranks.get("730")[5]==2,"what-if leaves actual battle untouched");
  ok(CombatLab.speedOrder(List.of(am,edited)).get(0)==am,"speed order uses effective speed");
  t.opp.party.add("6");t.update(List.of(line("상대는 리자몽을 내보냈다!")));
  ok(t.opp.conditions.get("730")==Battle.Status.BURN,"status persists after swap");
  ok(!t.opp.ranks.containsKey("730"),"rank resets on swap");
  ok(CombatLab.statusLabel(null).equals("미확인"),"unknown status not asserted normal");
 }
}
