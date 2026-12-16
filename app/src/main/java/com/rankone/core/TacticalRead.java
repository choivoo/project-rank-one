package com.rankone.core;
import java.util.*;
/** Bounded simultaneous-action matrix. Hidden opponent builds and selected reserves remain hypotheses. */
public final class TacticalRead {
 public static final class Prediction {
  public final String label;public final double probability;
  Prediction(String l,double p){label=l;probability=p;}
 }
 public static final class Result {
  public final List<Strategy.Choice> choices;public final List<Prediction> predictions;public final int scenarios,minSpeed,maxSpeed;
  Result(List<Strategy.Choice> c,List<Prediction> p,int n,int lo,int hi){choices=List.copyOf(c);predictions=List.copyOf(p);scenarios=n;minSpeed=lo;maxSpeed=hi;}
  public String summary(){return predictions.isEmpty()?"상대 행동 정보 부족":predictions.stream().limit(3).map(x->String.format(Locale.ROOT,"%s %.0f%%",x.label,100*x.probability)).collect(java.util.stream.Collectors.joining(" / "));}
 }
 private static List<String> reserves(BattleTracker t,Dex.Species foe){
  String base=t.dex.baseId(foe);Set<String> certain=new LinkedHashSet<>(t.opp.entered);certain.addAll(t.opp.fainted);certain.add(base);
  List<String> out=new ArrayList<>();for(String id:certain)if(!id.equals(base)&&!t.opp.fainted.contains(id)&&t.dex.species.containsKey(id))out.add(id);
  if(certain.size()<3)for(String id:t.opp.party)if(!certain.contains(id)&&!t.opp.fainted.contains(id)&&t.dex.species.containsKey(id))out.add(id);
  return out;
 }
 private static double prior(BattleTracker t,Battle.Side foe,Battle.Action a){
  var s=t.opp;if(a.kind==Battle.Action.Kind.SWITCH){double frac=(1.0+s.switchCount)/(5+s.switchCount+s.attackCount+s.statusCount);return .6+1.8*frac;}
  if(a.kind==Battle.Action.Kind.MOVE||a.kind==Battle.Action.Kind.MEGA_MOVE){Dex.Move move=foe.current().moves.get(a.index);
   double behavior=move.category.equals("X")?(1.0+s.statusCount)/(3+s.statusCount+s.attackCount):(2.0+s.attackCount)/(3+s.statusCount+s.attackCount);
   return (.65+behavior)*Math.min(1.75,1+.12*s.moveCounts.getOrDefault(move.id,0));}
  return 1;
 }
 public static Result assess(Dex d,BattleTracker t,Battle.Side own,OpponentModel.Profile profile,Map<String,LiveAdvisor.OwnSet> saved,long budgetMs){
  long deadline=System.nanoTime()+Math.max(50,budgetMs)*1000000L;
  List<OpponentModel.Scenario> ordered=OpponentModel.top(profile,profile.scenarios.size()),scenarios=new ArrayList<>();Set<String> roles=new HashSet<>();
  for(var s:ordered)if(roles.add(s.role)&&scenarios.size()<4)scenarios.add(s);
  for(var s:ordered)if(!scenarios.contains(s)&&scenarios.size()<5)scenarios.add(s);
  List<Battle.Action> actions=Battle.legal(own);Map<String,double[]> totals=new LinkedHashMap<>();Map<String,Double> predicted=new LinkedHashMap<>();double totalWeight=0;int num=0,lo=Integer.MAX_VALUE,hi=0;
  if(scenarios.isEmpty())return new Result(List.of(),List.of(),0,0,0);
  String foeBase=d.baseId(scenarios.get(0).mon.species);List<String> reserve=reserves(t,scenarios.get(0).mon.species);
  // Make models once per candidate; retain confirmed bench and vary only unconfirmed reserves.
  Map<String,Battle.Mon> bench=new LinkedHashMap<>();
  for(String id:reserve){Dex.Species sp=d.species.get(t.form(t.opp,id));var p=OpponentModel.profile(d,sp,t.opp.lastHp.getOrDefault(id,100),OpponentModel.Evidence.from(t.opp,id),saved);if(!p.scenarios.isEmpty())bench.put(id,OpponentModel.top(p,1).get(0).mon);}
  Set<String> observed=new LinkedHashSet<>(t.opp.entered);observed.addAll(t.opp.fainted);observed.add(foeBase);
  for(var model:scenarios){
   if(num>0&&(Thread.currentThread().isInterrupted()||System.nanoTime()>deadline))break;
   List<Battle.Mon> foeMons=new ArrayList<>();foeMons.add(model.mon.copy());Set<String> used=new HashSet<>();
   for(String id:reserve)if(observed.contains(id)&&bench.containsKey(id)&&foeMons.size()<3){foeMons.add(bench.get(id).copy());used.add(id);}
   // Fainted members still occupy a selected slot. Unknown members never become confirmed facts.
   int unknownSlots=Math.max(0,3-observed.size());
   for(int j=0;j<reserve.size()&&unknownSlots>0&&foeMons.size()<3;j++){String id=reserve.get((j+num)%reserve.size());if(!observed.contains(id)&&!used.contains(id)&&bench.containsKey(id)){foeMons.add(bench.get(id).copy());used.add(id);unknownSlots--;}}
   Battle.Side foe=new Battle.Side(foeMons);foe.megaUsed=t.opp.megaUsed;Battle.State state=new Battle.State(own.copy(),foe);List<Battle.Action> enemies=Battle.legal(state,1);if(enemies.isEmpty())continue;
   double[][] matrix=new double[actions.size()][enemies.size()];double[] enemyUtility=new double[enemies.size()];
   double baseline=Battle.value(state,0);
   for(int i=0;i<actions.size();i++)for(int j=0;j<enemies.size();j++){
    Battle.State x=state.copy();double val=baseline;try{Battle.step(x,actions.get(i),enemies.get(j),new Random(9217L+num*31));val=Battle.value(x,0);}catch(RuntimeException ex){val=baseline-20;}
    double delta=val-baseline;if(actions.get(i).kind==Battle.Action.Kind.SWITCH&&!state.replacement())delta-=2;
    matrix[i][j]=delta;enemyUtility[j]-=delta/actions.size();
   }
   double max=Arrays.stream(enemyUtility).max().orElse(0),sum=0;double[] w=new double[enemies.size()];
   for(int j=0;j<w.length;j++){w[j]=Math.exp(Math.max(-8,(enemyUtility[j]-max)/65.0))*prior(t,foe,enemies.get(j));sum+=w[j];}
   double scenarioWeight=model.weight;totalWeight+=scenarioWeight;num++;lo=Math.min(lo,model.mon.effective(5));hi=Math.max(hi,model.mon.effective(5));
   for(int j=0;j<w.length;j++){w[j]/=sum;String label=enemies.get(j).label(foe);predicted.merge(label,scenarioWeight*w[j],Double::sum);}
   for(int i=0;i<actions.size();i++){double avg=0,worst=Double.POSITIVE_INFINITY;for(int j=0;j<w.length;j++){avg+=w[j]*matrix[i][j];worst=Math.min(worst,matrix[i][j]);}
    double[] aggregate=totals.computeIfAbsent(actions.get(i).toString(),k->new double[]{0,Double.POSITIVE_INFINITY,0});aggregate[0]+=scenarioWeight*avg;aggregate[1]=Math.min(aggregate[1],worst);aggregate[2]+=scenarioWeight;}
  }
  List<Strategy.Choice> ranked=new ArrayList<>();double risk=own.current().hp>own.current().stats[0]*.6?.35:.23;
  for(Battle.Action a:actions){double[] v=totals.get(a.toString());if(v!=null&&v[2]>0)ranked.add(new Strategy.Choice(a,(1-risk)*v[0]/v[2]+risk*v[1],v[1],num));}
  ranked.sort(Comparator.comparingDouble((Strategy.Choice x)->x.score).reversed());
  List<Prediction> guesses=new ArrayList<>();for(var e:predicted.entrySet())guesses.add(new Prediction(e.getKey(),e.getValue()/Math.max(.001,totalWeight)));guesses.sort(Comparator.comparingDouble((Prediction a)->a.probability).reversed());
  return new Result(ranked,guesses,num,lo==Integer.MAX_VALUE?0:lo,hi);
 }
}

