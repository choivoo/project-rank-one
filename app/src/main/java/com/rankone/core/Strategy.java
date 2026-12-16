package com.rankone.core;
import java.util.*;
public final class Strategy {
 public static final class Choice {public final Battle.Action action;public final double score,worst;public final int samples;Choice(Battle.Action a,double s,double w,int n){action=a;score=s;worst=w;samples=n;}}
 private static double risk(Battle.State s,int side){double base=Battle.value(s,side);return base>30?.55:base< -30?.15:.35;}
 private static double score(Battle.State before,Battle.State after,int side,Battle.Action a){double v=Battle.value(after,side);if(a.kind==Battle.Action.Kind.SWITCH&&!before.replacement())v-=2;if(a.kind==Battle.Action.Kind.MEGA_MOVE)v-=1.5;return v;}
 private static Battle.State next(Battle.State st,int side,Battle.Action own,Battle.Action opp,long seed){Battle.State s=st.copy();Battle.step(s,side==0?own:opp,side==0?opp:own,new Random(seed));return s;}
 // Fair minimum one evaluation against every response for every legal action, then
 // round-robin samples under a soft mobile time budget, then optional 2-turn beam.
 public static List<Choice> rank(Battle.State state,int side,int samples,long timeBudgetMs){
  long deadline=System.nanoTime()+Math.max(1,timeBudgetMs)*1000000L;List<Battle.Action> own=Battle.legal(state,side),opp=Battle.legal(state,1-side);
  double[] sums=new double[own.size()],worsts=new double[own.size()];Arrays.fill(worsts,Double.POSITIVE_INFINITY);int[] counts=new int[own.size()];
  for(int round=0;round<Math.max(1,samples);round++){
   if(round>0&&System.nanoTime()>=deadline)break;
   for(int j=0;j<own.size();j++)for(Battle.Action b:opp){
    Battle.State s=next(state,side,own.get(j),b,9103L+997*round);double v=score(state,s,side,own.get(j));
    sums[j]+=v;worsts[j]=Math.min(worsts[j],v);counts[j]++;
   }
  }
  double w=risk(state,side);List<Choice> result=new ArrayList<>();
  for(int j=0;j<own.size();j++)result.add(new Choice(own.get(j),(sums[j]/counts[j])*(1-w)+worsts[j]*w,worsts[j],counts[j]));
  result.sort(Comparator.comparingDouble((Choice x)->x.score).reversed());
  // Re-evaluate up to three top candidates using a short sampled follow-up.
  if(timeBudgetMs>=150&&result.size()>1&&System.nanoTime()<deadline){
   List<Choice> revised=new ArrayList<>(result);
   int k=Math.min(3,result.size());for(int i=0;i<k&&System.nanoTime()<deadline;i++){
    Choice c=result.get(i);double total=0;int n=0;
    for(Battle.Action b:opp){if(System.nanoTime()>=deadline)break;Battle.State s=next(state,side,c.action,b,1213L);
     if(s.finished()){total+=Battle.value(s,side);n++;continue;}
     List<Battle.Action> aa=Battle.legal(s,side),bb=Battle.legal(s,1-side);double best=-Double.MAX_VALUE;
     for(Battle.Action x:aa){if(System.nanoTime()>=deadline)break;double sum=0;int count=0;for(Battle.Action y:bb){Battle.State t=next(s,side,x,y,763L);sum+=Battle.value(t,side);count++;}if(count>0)best=Math.max(best,sum/count);}
     if(best!=-Double.MAX_VALUE){total+=best;n++;}
    }
    if(n==opp.size())revised.set(i,new Choice(c.action,.7*c.score+.3*(total/n),Math.min(c.worst,total/n),c.samples+n));
   }
   revised.sort(Comparator.comparingDouble((Choice x)->x.score).reversed());result=revised;
  }
  return result;
 }
 public static final class Selection {public final List<Dex.Species> team;public final double score;Selection(List<Dex.Species> t,double s){team=t;score=s;}}
 public static List<Dex.Species> select(Dex dex,List<Dex.Species> mine,List<Dex.Species> enemy,int n){return bestSelection(dex,mine,enemy,n).team;}
 public static List<Dex.Species> selectConfigured(Dex dex,List<Dex.Species> mine,List<Dex.Species> enemy,int n,Map<String,LiveAdvisor.OwnSet> sets){return bestSelection(dex,mine,enemy,n,sets).team;}
 public static Selection bestSelection(Dex dex,List<Dex.Species> mine,List<Dex.Species> enemy,int n){return bestSelection(dex,mine,enemy,n,Map.of());}
 private static Selection bestSelection(Dex dex,List<Dex.Species> mine,List<Dex.Species> enemy,int n,Map<String,LiveAdvisor.OwnSet> sets){
  if(enemy.isEmpty()||mine.isEmpty()||n<1)throw new IllegalArgumentException("파티 필요");
  n=Math.min(n,mine.size());double[][] matrix=new double[mine.size()][enemy.size()];
  for(int i=0;i<mine.size();i++)for(int j=0;j<enemy.size();j++)matrix[i][j]=match(dex,mine.get(i),enemy.get(j),sets);
  List<int[]> combos=new ArrayList<>();combinations(combos,new int[n],0,0,mine.size());Selection best=null;
  for(int[] ids:combos){double cover=0,worst=1;for(int e=0;e<enemy.size();e++){double v=-2;for(int i:ids)v=Math.max(v,matrix[i][e]);cover+=v;worst=Math.min(worst,v);}
   for(int lead:ids){double avg=0,low=1;for(double v:matrix[lead]){avg+=v;low=Math.min(low,v);}double score=cover/enemy.size()*.65+worst*.25+avg/enemy.size()*.08+low*.02;
    if(best==null||score>best.score){List<Dex.Species> team=new ArrayList<>();team.add(mine.get(lead));for(int i:ids)if(i!=lead)team.add(mine.get(i));best=new Selection(team,score);}}
  }return best;
 }
 private static void combinations(List<int[]> out,int[] chosen,int at,int start,int size){if(at==chosen.length){out.add(chosen.clone());return;}for(int i=start;i<=size-(chosen.length-at);i++){chosen[at]=i;combinations(out,chosen,at+1,i+1,size);}}
 private static double match(Dex d,Dex.Species s,Dex.Species e,Map<String,LiveAdvisor.OwnSet> sets){double offense=0,defense=0;Battle.Mon from=OpponentModel.configured(d,s,sets.get(d.baseId(s)),100),target=Battle.Mon.sample(d,e);for(Dex.Move m:from.moves)if(Battle.supported(m))offense=Math.max(offense,Battle.damage(from,target,m).max/(double)target.hp*(m.accuracy==0?1:m.accuracy/100.0));for(Dex.Move m:target.moves)if(Battle.supported(m))defense=Math.max(defense,Battle.damage(target,from,m).max/(double)from.hp*(m.accuracy==0?1:m.accuracy/100.0));return Math.min(2,offense)-Math.min(2,defense)+(s.stats[5]>e.stats[5]?0.05:0);}
}
