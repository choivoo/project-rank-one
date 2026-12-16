package com.rankone.core;
import java.util.*;
/** Scenario analysis without invented opponent frequency statistics. */
public final class OpponentInference {
 public static final class Result {
  public final List<Strategy.Choice> choices;public final int scenarios;public final int minSpeed,maxSpeed;
  Result(List<Strategy.Choice> c,int n,int lo,int hi){choices=c;scenarios=n;minSpeed=lo;maxSpeed=hi;}
 }
 public static List<Battle.Mon> hypotheses(Dex d,Dex.Species species,int hpPercent,List<Dex.Move> revealed){
  List<Battle.Mon> out=new ArrayList<>();Set<String> seen=new HashSet<>();
  List<Dex.Move> all=new ArrayList<>();for(String id:d.learnsets.getOrDefault(species.id,Collections.emptySet())){Dex.Move m=d.moves.get(id);if(m!=null&&Battle.supported(m))all.add(m);}
  if(all.isEmpty())all.addAll(d.knownMoves(species));
  for(int strategy=0;strategy<4;strategy++){final int type=strategy;List<Dex.Move> choices=new ArrayList<>(revealed);List<Dex.Move> ordered=new ArrayList<>(all);ordered.sort(Comparator.comparingDouble((Dex.Move m)->desirability(m,species,type)).reversed().thenComparing(m->m.id));
   for(Dex.Move m:ordered)if(choices.size()<4&&choices.stream().noneMatch(x->x.id.equals(m.id)))choices.add(m);if(choices.isEmpty())continue;
   int[] stats=Battle.Mon.sample(d,species).stats.clone();if(strategy==0){stats[1]+=32;stats[5]+=25;}if(strategy==1){stats[3]+=32;stats[5]+=25;}if(strategy==2){stats[0]+=32;stats[2]+=25;stats[4]+=15;}if(strategy==3){stats[5]+=40;stats[1]+=15;stats[3]+=15;}
   Battle.Mon mon=new Battle.Mon(species,choices,stats);mon.hp=Math.max(1,stats[0]*Math.max(1,Math.min(100,hpPercent))/100);
   String key=Arrays.toString(stats)+choices.stream().map(m->m.id).collect(java.util.stream.Collectors.toList());if(seen.add(key))out.add(mon);
  }return out;
 }
 private static double desirability(Dex.Move m,Dex.Species s,int kind){double score=m.power*(m.accuracy==0?1:m.accuracy/100.0)*(Arrays.asList(s.types).contains(m.type)?1.4:1);if(kind==0&&m.category.equals("P")||kind==1&&m.category.equals("S"))score+=30;if(kind==2&&m.category.equals("X")&&m.rule!=null&&(m.rule.healing>0||m.rule.tag.equals("rocks")||m.rule.tag.equals("protect")))score+=130;if(kind==3)score+=m.priority*35;return score;}
 public static Result assess(Battle.Mon own,List<Battle.Mon> scenarios,long budget){return assess(new Battle.Side(Collections.singletonList(own)),scenarios,budget);}
 public static Result assess(Battle.Side own,List<Battle.Mon> scenarios,long budget){if(scenarios.isEmpty())throw new IllegalArgumentException("상대 시나리오 없음");Map<String,double[]> scores=new LinkedHashMap<>();Map<String,Battle.Action> actions=new LinkedHashMap<>();int lo=Integer.MAX_VALUE,hi=0;
  for(Battle.Mon scenario:scenarios){lo=Math.min(lo,scenario.effective(5));hi=Math.max(hi,scenario.effective(5));Battle.State s=new Battle.State(own.copy(),new Battle.Side(Collections.singletonList(scenario.copy())));for(Strategy.Choice c:Strategy.rank(s,0,3,Math.max(10,budget/scenarios.size()))){String key=c.action.toString();double[] x=scores.computeIfAbsent(key,k->new double[]{0,Double.POSITIVE_INFINITY,0});x[0]+=c.score;x[1]=Math.min(x[1],c.worst);x[2]++;actions.put(key,c.action);}}
  List<Strategy.Choice> out=new ArrayList<>();for(var e:scores.entrySet()){double[] v=e.getValue();out.add(new Strategy.Choice(actions.get(e.getKey()),.65*v[0]/v[2]+.35*v[1],v[1],(int)v[2]));}out.sort(Comparator.comparingDouble((Strategy.Choice c)->c.score).reversed());return new Result(out,scenarios.size(),lo,hi);
 }
}
