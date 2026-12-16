import com.rankone.core.*;import java.io.*;import java.util.*;
public class BattleForecastTest {
 static void check(boolean x,String msg){if(!x)throw new AssertionError(msg);System.out.println("PASS "+msg);}
 public static void main(String[] args)throws Exception{
  String a="app/src/main/assets/generated/";Dex d=new Dex(new FileInputStream(a+"species.tsv"),new FileInputStream(a+"moves.tsv"));d.loadForms(new FileInputStream(a+"catalog.tsv"));d.loadRules(new FileInputStream(a+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(a+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(a+"champions_moves.tsv"));d.loadWeights(new FileInputStream(a+"weights.tsv"));
  BattleTracker t=new BattleTracker(d);t.phase=Observation.Phase.PREVIEW;check(!new BattleForecast.Input(t,Map.of()).ready(),"incomplete preview no fabricated forecast");
  t.own.party.addAll(List.of("445","730","1000","778","983","373"));t.opp.party.addAll(List.of("6","130","94","248","149","479"));
  var input=new BattleForecast.Input(t,Map.of());check(input.ready(),"full preview ready");
  var result=BattleForecast.estimate(d,input,80,2200);System.out.println("INFO preview samples "+result.samples()+" resolved "+result.resolved()+" win "+result.winText()+" selection "+result.selection+" time "+result.millis);
  check(result.recommendation.size()==3,"recommended three");
  check(result.opposition.size()==20,"all 20 opponent combinations");
  check(Math.abs(result.opposition.stream().mapToDouble(c->c.probability).sum()-1)<1e-9,"combination weights sum one");
  check(Math.abs(result.selection.values().stream().mapToDouble(x->x).sum()-3)<1e-9,"individual selection probabilities sum three");
  check(Math.abs(result.lead.values().stream().mapToDouble(x->x).sum()-1)<1e-9,"lead probabilities sum one");
  check(result.hasWinEstimate()&&result.wins+result.losses+result.draws+result.unresolved==result.samples()&&result.samples()<=80,"actual rollout outcome accounting");
  check(result.minWin()<=result.maxWin()&&result.win()>=0&&result.win()<=100,"bounded win percentage");
  t.phase=Observation.Phase.MOVE_MENU;t.own.active="445";t.opp.active="6";t.own.entered.addAll(List.of("445","730"));t.opp.entered.addAll(List.of("6","130"));t.opp.fainted.add("130");t.own.hpPercent=45;t.opp.hpPercent=80;
  var live=BattleForecast.estimate(d,new BattleForecast.Input(t,Map.of()),35,1500);
  check(live.selection.get("6")>.999999&&live.selection.get("130")>.999999,"observed selected species conditional 100 percent");
  check(live.opposition.stream().allMatch(c->c.order.contains("6")&&c.order.contains("130"))&&live.lead.isEmpty(),"live selection evidence respected, not fake lead");
  check(input.opp.entered.isEmpty(),"input immutable after screen update");
  check(HudSnapshot.from(t).withForecast(live).forecast==live,"forecast snapshot propagation");
  System.out.println("PASS COMBINATION AND ROLLOUT FORECAST");
 }
}
