import com.rankone.core.*;import java.io.*;import java.util.*;
public class HudSnapshotTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);}
 public static void main(String[] args)throws Exception{
  String a="app/src/main/assets/generated/";
  Dex d=new Dex(new FileInputStream(a+"species.tsv"),new FileInputStream(a+"moves.tsv"));d.loadForms(new FileInputStream(a+"catalog.tsv"));
  BattleTracker t=new BattleTracker(d);t.opp.party.add("730");t.own.party.add("445");
  HudSnapshot s=HudSnapshot.from(t);check(s.opponent.size()==1&&s.opponent.get(0).hp==-1,"unknown HP remains unknown");
  t.opp.active="730";t.opp.hpPercent=32;t.opp.lastHp.put("730",60);t.opp.confirmedMoves.put("730",Set.of("moonblast"));
  s=HudSnapshot.from(t);check(s.opponent.get(0).hp==32&&s.opponent.get(0).active,"latest observed HP takes priority");
  check(s.opponent.get(0).moves.contains("문포스"),"observed technique shown in Korean");
  t.opp.fainted.add("730");HudSnapshot after=HudSnapshot.from(t);
  check(after.opponent.get(0).hp==0&&after.opponent.get(0).fainted,"fainted overrides stale HP");
  check(s.opponent.get(0).hp==32,"old snapshot immutable");
  t.opp.party.clear();t.opp.active=null;check(HudSnapshot.from(t).opponent.isEmpty(),"unobserved slots not invented");
  System.out.println("PASS HUD SNAPSHOT 6");
 }
}
