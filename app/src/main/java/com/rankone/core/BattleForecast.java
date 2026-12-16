package com.rankone.core;

import java.util.*;

/** Explicit model-based selection distribution and bounded independent rollout estimate.
 * Not calibrated player usage data. Each sample solves a simulated 3-v-3 using
 * representative legal moves/sets; hidden effects are not invented as observed facts. */
public final class BattleForecast {
 public static final class SideInput {
  public final Map<String,String> forms;public final List<String> party;public final Set<String> entered,fainted;public final String active;
  public final Map<String,Integer> hp;public final Map<String,Set<String>> observed;public final List<String> currentMoves;public final boolean megaUsed;public final Map<String,OpponentModel.Evidence> evidence;
  SideInput(BattleTracker.SideState side,Dex dex,List<String> currentMoves){
   party=List.copyOf(side.party);forms=Map.copyOf(side.forms);Set<String> e=new LinkedHashSet<>(side.entered);e.addAll(side.fainted);e.addAll(side.eligibleBench);
   active=side.active;if(active!=null)e.add(dex.baseSpecies.getOrDefault(active,active));entered=Set.copyOf(e);fainted=Set.copyOf(side.fainted);
   Map<String,Integer> h=new HashMap<>(side.lastHp);if(active!=null&&side.hpPercent>=0)h.put(dex.baseSpecies.getOrDefault(active,active),side.hpPercent);hp=Map.copyOf(h);
   Map<String,Set<String>> m=new HashMap<>();side.confirmedMoves.forEach((k,v)->m.put(k,Set.copyOf(v)));observed=Map.copyOf(m);
   this.currentMoves=List.copyOf(currentMoves);megaUsed=side.megaUsed;Map<String,OpponentModel.Evidence> ev=new LinkedHashMap<>();for(String id:party)ev.put(id,OpponentModel.Evidence.from(side,id));evidence=Map.copyOf(ev);
  }
  String key(){return party+"|"+new TreeMap<>(forms)+"|"+new TreeSet<>(entered)+"|"+new TreeSet<>(fainted)+"|"+active+"|"+new TreeMap<>(hp)+"|"+new TreeMap<>(observed)+"|"+megaUsed+"|"+new TreeMap<>(evidence);}
 }
 public static final class Input {
  public final SideInput own,opp;public final Observation.Phase phase;public final Map<String,LiveAdvisor.OwnSet> saved;public final String key;public final boolean freshHud;public final int visualOpponent;
  public Input(BattleTracker tracker,Map<String,LiveAdvisor.OwnSet> sets){
   List<String> moves=new ArrayList<>();if(tracker.phase==Observation.Phase.MOVE_MENU)for(var entry:tracker.buttons.entrySet()){Dex.Move m=tracker.dex.move(entry.getKey());String label=entry.getValue().text.replaceAll("\\s+","");if(m!=null&&Battle.supported(m)&&!label.matches(".*(?<![0-9])0/[0-9]+.*")&&!label.contains("사용불가")&&!label.contains("사용할수없"))moves.add(m.id);}
   own=new SideInput(tracker.own,tracker.dex,List.of());opp=new SideInput(tracker.opp,tracker.dex,List.of());phase=tracker.battleStarted()&&tracker.phase!=Observation.Phase.BATTLE_RESULT?Observation.Phase.RESOLVING:tracker.phase;saved=Map.copyOf(sets);freshHud=tracker.livePairReady();visualOpponent=tracker.opp.visualIdentities.size();
   key=phase+"|"+freshHud+"|"+visualOpponent+"|"+own.key()+"|"+opp.key()+"|"+tracker.turn;
  }
  public boolean ready(){if(phase==Observation.Phase.PREVIEW)return own.party.size()>=3&&opp.party.size()>=3;
   return freshHud&&(phase==Observation.Phase.MOVE_MENU||phase==Observation.Phase.SWITCH_MENU||phase==Observation.Phase.RESOLVING)&&own.active!=null&&opp.active!=null&&own.party.size()>=3&&opp.party.size()>=3&&!own.fainted.stream().anyMatch(x->own.active.equals(x)||own.active.equals(own.forms.get(x)))&&!opp.fainted.stream().anyMatch(x->opp.active.equals(x)||opp.active.equals(opp.forms.get(x)));}
 }
 public static final class Combo {
  public final List<String> order;public final double probability;
  Combo(List<String> order,double p){this.order=List.copyOf(order);probability=p;}
 }
 public static final class Result {
  public final List<String> recommendation;public final List<Combo> opposition;public final Map<String,Double> selection,lead;
  public final int wins,losses,draws,unresolved;public final String notice;public final long millis;
  Result(List<String> own,List<Combo> combos,Map<String,Double> selection,Map<String,Double> lead,int w,int l,int d,int u,String note,long ms){
   recommendation=List.copyOf(own);opposition=List.copyOf(combos);this.selection=Map.copyOf(selection);this.lead=Map.copyOf(lead);wins=w;losses=l;draws=d;unresolved=u;notice=note;millis=ms;
  }
  public static Result waiting(String note){return new Result(List.of(),List.of(),Map.of(),Map.of(),0,0,0,0,note,0);}
  public int samples(){return wins+losses+draws+unresolved;}
  public int resolved(){return wins+losses+draws;}
  public boolean hasWinEstimate(){return resolved()>=8;}
  public double win(){return hasWinEstimate()?100.0*wins/resolved():Double.NaN;}
  public double minWin(){return samples()==0?Double.NaN:100.0*wins/samples();}
  public double maxWin(){return samples()==0?Double.NaN:100.0*(wins+unresolved)/samples();}
  public String winText(){return hasWinEstimate()?String.format(Locale.ROOT,"%.0f%%",win()):"—";}
 }
 private static List<Dex.Species> species(Dex d,SideInput s){Set<String> keys=new LinkedHashSet<>(s.party);keys.addAll(s.entered);List<Dex.Species> out=new ArrayList<>();for(String id:keys){Dex.Species sp=d.species.get(id);if(sp!=null&&out.size()<6)out.add(sp);}return out;}
 private static double match(Dex d,Dex.Species a,Dex.Species b){Battle.Mon x=Battle.Mon.sample(d,a),y=Battle.Mon.sample(d,b);return coverage(x,y)-coverage(y,x)+(a.stats[5]>b.stats[5]?.05:0);}
 private static double coverage(Battle.Mon x,Battle.Mon y){double score=0;for(Dex.Move m:x.moves)if(Battle.supported(m)&&!m.category.equals("X")){Battle.Range r=Battle.damage(x,y,m);score=Math.max(score,Math.min(2,(r.min+r.max)*.5/Math.max(1,y.hp))*(m.accuracy==0?1:m.accuracy/100.0));}return score;}
 /** Distribution over 3-member combinations, with a lead within each combination.
  * Marginals sum to three selected Pokémon; lead marginals sum to one. */
 static List<Combo> distribution(Dex d,List<Dex.Species> mine,List<Dex.Species> foe,SideInput observed,SideInput opposite,boolean preview){
  if(mine.size()<3||foe.size()<3||observed.entered.size()>3)return List.of();
  double[][] a=new double[mine.size()][foe.size()];for(int i=0;i<mine.size();i++)for(int j=0;j<foe.size();j++)a[i][j]=match(d,d.species.getOrDefault(observed.forms.get(mine.get(i).id),mine.get(i)),d.species.getOrDefault(opposite.forms.get(foe.get(j).id),foe.get(j)));
  List<List<String>> orders=new ArrayList<>();List<Double> scores=new ArrayList<>();String active=observed.active==null?null:d.baseSpecies.getOrDefault(observed.active,observed.active);
  for(int i=0;i<mine.size()-2;i++)for(int j=i+1;j<mine.size()-1;j++)for(int k=j+1;k<mine.size();k++){
   int[] trio={i,j,k};Set<String> ids=new HashSet<>();for(int q:trio)ids.add(mine.get(q).id);if(!ids.containsAll(observed.entered))continue;
   double total=0,worst=2;for(int h=0;h<foe.size();h++){double best=-2;for(int q:trio)best=Math.max(best,a[q][h]);total+=best;worst=Math.min(worst,best);}
   for(int lead:trio){if(!preview&&active!=null&&!mine.get(lead).id.equals(active))continue;
    double sum=0,low=2;for(double m:a[lead]){sum+=m;low=Math.min(low,m);}
    double score=.65*total/foe.size()+.25*worst+.08*sum/foe.size()+.02*low;
    List<String> idsOrder=new ArrayList<>();idsOrder.add(mine.get(lead).id);for(int q:trio)if(q!=lead)idsOrder.add(mine.get(q).id);orders.add(idsOrder);scores.add(score);}
  }
  if(orders.isEmpty())return List.of();
  double max=Collections.max(scores),sum=0;double[] weights=new double[scores.size()];for(int i=0;i<weights.length;i++){weights[i]=Math.exp((scores.get(i)-max)/.30);sum+=weights[i];}
  List<Combo> result=new ArrayList<>();for(int i=0;i<weights.length;i++)result.add(new Combo(orders.get(i),weights[i]/sum));result.sort(Comparator.comparingDouble((Combo c)->c.probability).reversed());return result;
 }
 private static List<Combo> grouped(List<Combo> orders){
  Map<String,Double> p=new LinkedHashMap<>();Map<String,List<String>> best=new HashMap<>();for(Combo c:orders){List<String> s=new ArrayList<>(c.order);Collections.sort(s);String key=String.join(",",s);p.merge(key,c.probability,Double::sum);best.putIfAbsent(key,c.order);}
  List<Combo> out=new ArrayList<>();p.forEach((k,v)->out.add(new Combo(best.get(k),v)));out.sort(Comparator.comparingDouble((Combo c)->c.probability).reversed());return out;
 }
 private static Combo draw(List<Combo> c,Random rng){double x=rng.nextDouble();for(Combo v:c){x-=v.probability;if(x<=0)return v;}return c.get(c.size()-1);}
 private static Map<String,List<Battle.Mon>> models(Dex d,List<Dex.Species> team,SideInput side,Map<String,LiveAdvisor.OwnSet> ownSets,boolean own){
  Map<String,List<Battle.Mon>> result=new HashMap<>();for(Dex.Species base:team){
   Dex.Species sp=side.active!=null&&d.baseSpecies.getOrDefault(side.active,side.active).equals(base.id)?d.species.getOrDefault(side.active,base):d.species.getOrDefault(side.forms.get(base.id),base);
   List<Dex.Move> known=new ArrayList<>();for(String id:side.observed.getOrDefault(base.id,Set.of())){Dex.Move m=d.moves.get(id);if(m!=null&&Battle.supported(m))known.add(m);}
   if(own&&sp.id.equals(side.active)&&!side.currentMoves.isEmpty()){known.clear();for(String id:side.currentMoves){Dex.Move m=d.moves.get(id);if(m!=null&&Battle.supported(m))known.add(m);}}
   int pct=side.fainted.contains(base.id)?0:side.hp.getOrDefault(base.id,100);
   if(!own){var profile=OpponentModel.profile(d,sp,pct,side.evidence.getOrDefault(base.id,OpponentModel.Evidence.empty()),ownSets);List<Battle.Mon> hidden=new ArrayList<>();for(var scenario:OpponentModel.top(profile,8)){Battle.Mon m=scenario.mon.copy();if(!side.megaUsed){var options=d.megaOptions(sp);if(options.size()==1)m.mega=options.get(0);}hidden.add(m);}if(hidden.isEmpty())hidden.add(Battle.Mon.sample(d,sp));result.put(base.id,hidden);continue;}
   LiveAdvisor.OwnSet registered=ownSets.get(base.id);
   if(registered!=null){Battle.Mon m=OpponentModel.configured(d,sp,registered,pct);if(!side.currentMoves.isEmpty()&&sp.id.equals(side.active)&&!known.isEmpty()){Battle.Mon current=new Battle.Mon(sp,known,m.stats);current.hp=m.hp;current.configure(m.ability,m.item);current.mega=m.mega;m=current;}if(side.megaUsed)m.mega=null;side.evidence.getOrDefault(base.id,OpponentModel.Evidence.empty()).apply(m);result.put(base.id,List.of(m));continue;}
   List<Battle.Mon> hypotheses=OpponentInference.hypotheses(d,sp,pct,known);
   if(hypotheses.isEmpty())hypotheses=List.of(Battle.Mon.sample(d,sp));List<Battle.Mon> copy=new ArrayList<>();int variant=0;
   for(Battle.Mon h:hypotheses){Battle.Mon m=h.copy();LiveAdvisor.OwnSet saved=own?ownSets.get(base.id):null;
    if(saved!=null&&saved.stats!=null&&saved.stats.length==6&&sp.id.equals(base.id)&&Arrays.stream(saved.stats).allMatch(x->x>0))m=new Battle.Mon(sp,m.moves,saved.stats);
    String ability=saved!=null&&!saved.ability.isBlank()?saved.ability:sp.abilities.length==0?"":sp.abilities[variant%sp.abilities.length];
    m.configure(ability,saved!=null?saved.item:"");m.hp=Math.max(0,Math.min(m.stats[0],(int)Math.ceil(m.stats[0]*pct/100.0)));
    if(own&&sp.id.equals(side.active)&&!side.currentMoves.isEmpty()&&!known.isEmpty()){Battle.Mon a=new Battle.Mon(sp,known,m.stats);a.hp=m.hp;a.configure(ability,m.item);m=a;}
    if(!side.megaUsed){List<Dex.Species> options=d.megaOptions(sp);if(options.size()==1)m.mega=options.get(0);}
    side.evidence.getOrDefault(base.id,OpponentModel.Evidence.empty()).apply(m);copy.add(m);variant++;
   }result.put(base.id,copy);
  }return result;
 }
 private static Battle.Side makeSide(List<String> order,Map<String,List<Battle.Mon>> models,SideInput observed,Random rng){List<Battle.Mon> ms=new ArrayList<>();for(String id:order){List<Battle.Mon> c=models.get(id);if(c==null||c.isEmpty())return null;ms.add(c.get(rng.nextInt(c.size())).copy());}Battle.Side side=new Battle.Side(ms);side.megaUsed=observed.megaUsed;return side;}
 private static double threat(Battle.Mon a,Battle.Mon b){return coverage(a,b)-coverage(b,a);}
 private static Battle.Action policy(Battle.State s,int i,Random rng){
  List<Battle.Action> legal=Battle.legal(s,i);Battle.Side side=s.sides[i];Battle.Mon a=side.current(),b=s.sides[1-i].current();Battle.Action best=legal.get(0);double max=-Double.MAX_VALUE;
  for(Battle.Action action:legal){double value=-1;
   switch(action.kind){
    case MOVE:case MEGA_MOVE:{Dex.Move m=a.moves.get(action.index);if(m.category.equals("X")){value=.015;if(m.rule!=null&&m.rule.healing>0&&a.hp<a.stats[0]*.5)value=.48;if(m.rule!=null&&m.rule.tag.contains("boost")&&s.turn<=3)value=.18;}
     else{Battle.Range r=Battle.damage(s,i,a,b,m,false);value=Math.min(1.8,(r.min+r.max)*.5/Math.max(1,b.hp))*(m.accuracy==0?1:m.accuracy/100.0)+.025*m.priority;if(r.min>=b.hp)value+=.4;}if(action.kind==Battle.Action.Kind.MEGA_MOVE)value+=.08;break;}
    case SWITCH:{Battle.Mon next=side.mons.get(action.index);value=s.replacement()?threat(next,b)+.05*next.hp/next.stats[0]:.25*(threat(next,b)-threat(a,b))-.20;break;}
    case STRUGGLE:value=.06;break;case LOCKED:value=.1;break;case PASS:value=0;break;
   }value+=rng.nextDouble()*.045;if(value>max){max=value;best=action;}
  }return best;
 }
 public static Result estimate(Dex d,Input input,int maxSamples,long budgetMs){
  long start=System.nanoTime(),deadline=start+Math.max(100,budgetMs)*1000000L;
  if(!input.ready())return Result.waiting("양쪽 3마리 이상 및 현재 대면 확인 필요");
  boolean preview=input.phase==Observation.Phase.PREVIEW;List<Dex.Species> own=species(d,input.own),opp=species(d,input.opp);
  int knownOpp=opp.size();boolean partial=knownOpp<6&&input.opp.entered.size()<3;
  // Unknown slots use a small, diverse legal reference pool, never committed as observed identities.
  if(partial){Set<String> excluded=new HashSet<>(input.opp.party);excluded.addAll(input.opp.entered);Set<String> types=new HashSet<>();for(Dex.Species v:opp)types.add(v.types[0]);
   List<Dex.Species> pool=new ArrayList<>(d.battleList());Collections.shuffle(pool,new Random(7289L+input.opp.party.hashCode()));
   for(int pass=0;pass<2&&opp.size()<6;pass++)for(Dex.Species sp:pool){if(opp.size()>=6)break;if(!sp.id.equals(d.baseId(sp))||excluded.contains(sp.id)||sp.moveIds.isEmpty()||pass==0&&types.contains(sp.types[0]))continue;opp.add(sp);excluded.add(sp.id);types.add(sp.types[0]);}
  }
  List<Combo> ours=distribution(d,own,opp,input.own,input.opp,preview),theirs=distribution(d,opp,own,input.opp,input.own,preview);
  if(ours.isEmpty()||theirs.isEmpty())return Result.waiting("선출 후보 충돌 · 추가 인식 필요");
  List<String> recommended=preview?Strategy.selectConfigured(d,own.stream().map(v->d.species.getOrDefault(input.own.forms.get(v.id),v)).toList(),opp.stream().map(v->d.species.getOrDefault(input.opp.forms.get(v.id),v)).toList(),3,input.saved).stream().map(d::baseId).collect(java.util.stream.Collectors.toList()):ours.get(0).order;
  Map<String,Double> selection=new LinkedHashMap<>(),lead=new LinkedHashMap<>();for(Dex.Species sp:opp){selection.put(sp.id,0.0);lead.put(sp.id,0.0);}for(Combo c:theirs){for(String id:c.order)selection.merge(id,c.probability,Double::sum);lead.merge(c.order.get(0),c.probability,Double::sum);}
  List<Combo> grouped=grouped(theirs);
  Map<String,List<Battle.Mon>> ownModels=models(d,own,input.own,input.saved,true),oppModels=models(d,opp,input.opp,input.saved,false);
  Random rng=new Random(input.key.hashCode()*991L+17331);int wins=0,losses=0,draws=0,unknown=0;
  for(int round=0;round<Math.max(1,Math.min(320,maxSamples));round++){
   if(round>0&&(System.nanoTime()>=deadline||Thread.currentThread().isInterrupted()))break;
   Combo oc=preview?new Combo(recommended,1):draw(ours,rng),ec=draw(theirs,rng);
   Battle.Side left=makeSide(oc.order,ownModels,input.own,rng),right=makeSide(ec.order,oppModels,input.opp,rng);if(left==null||right==null){unknown++;continue;}
   Battle.State state=new Battle.State(left,right);
   try{for(int step=0;step<36&&!state.finished();step++){if(System.nanoTime()>=deadline||Thread.currentThread().isInterrupted())break;Battle.step(state,policy(state,0,rng),policy(state,1,rng),rng);if(state.events.size()>60)state.events.clear();}
    if(!state.finished())unknown++;else switch(state.result()){case "승리":wins++;break;case "패배":losses++;break;default:draws++;}
   }catch(RuntimeException e){unknown++;}
  }
  if(partial){selection.keySet().retainAll(input.opp.party);lead.keySet().retainAll(input.opp.party);grouped=grouped.stream().filter(c->input.opp.party.containsAll(c.order)).toList();}
  return new Result(recommended,grouped,selection,preview?lead:Map.of(),wins,losses,draws,unknown,(partial?"상대 "+knownOpp+"/6 · 미확인 슬롯은 대표 가정 / 해당 조합 확률만 표시 · ":"")+(input.visualOpponent>0?"외형 추정 "+input.visualOpponent+"마리 포함 · ":"")+"가정 기반 모의 배틀 · 확인 기술·HP·도구 반영 / 공식 승률 아님",(System.nanoTime()-start)/1000000);
 }
}

