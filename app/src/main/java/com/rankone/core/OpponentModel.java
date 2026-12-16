package com.rankone.core;
import java.util.*;
/** Representative builds and explicit observed evidence. Model scores are not ladder usage rates. */
public final class OpponentModel {
 public static final class Scenario {
  public final Battle.Mon mon;public final String role;public final double weight;
  Scenario(Battle.Mon m,String r,double w){mon=m;role=r;weight=w;}
 }
 public static final class Profile {
  public final List<Scenario> scenarios;public final String role,item,ability,stats;public final List<String> possibleMoves,possibleMoveTypes;public final int evidenceCount;
  Profile(List<Scenario> s,String r,String i,String a,String st,List<String> moves,List<String> types,int evidence){scenarios=List.copyOf(s);role=r;item=i;ability=a;stats=st;possibleMoves=List.copyOf(moves);possibleMoveTypes=List.copyOf(types);evidenceCount=evidence;}
 }
 public static final class Evidence {
  public final Set<String> moves;public final String item,ability;public final boolean spent;public final List<BattleTracker.DamageEvidence> damage;public final Battle.Status status;private final int[] ranks;
  public Evidence(Set<String> m,String i,String a,boolean s,List<BattleTracker.DamageEvidence> d){this(m,i,a,s,d,null,null);}
  public Evidence(Set<String> m,String i,String a,boolean s,List<BattleTracker.DamageEvidence> d,Battle.Status status,int[] ranks){moves=Set.copyOf(m);item=i==null?"":i;ability=a==null?"":a;spent=s;damage=List.copyOf(d);this.status=status;this.ranks=ranks==null?new int[8]:ranks.clone();}
  public int[] ranks(){return ranks.clone();}
  public void apply(Battle.Mon m){if(status!=null)m.status=status;m.stages=ranks.clone();m.itemConsumed=spent;}
  public static Evidence empty(){return new Evidence(Set.of(),"","",false,List.of());}
  public static Evidence from(BattleTracker.SideState s,String id){return new Evidence(s.confirmedMoves.getOrDefault(id,Set.of()),s.confirmedItems.get(id),s.confirmedAbilities.get(id),s.itemSpent.contains(id),s.damageEvidence.stream().filter(x->x.attacker.equals(id)).toList(),s.conditions.get(id),s.ranks.get(id));}
  public String toString(){return new TreeSet<>(moves)+"|"+item+"|"+ability+"|"+spent+"|"+damage+"|"+status+"|"+Arrays.toString(ranks);}
 }
 private static final String[] ROLES={"물리 속공형","특수 속공형","물리 내구형","특수 내구형","받이·보조형","혼합 견제형"};
 private static final int[][] SP={{2,32,0,0,0,32},{2,0,0,32,0,32},{32,32,2,0,0,0},{32,0,0,32,2,0},{32,0,17,0,17,0},{2,16,0,16,0,32}};
 private static final String[][] ITEMS={{"life-orb","choice-band","focus-sash","choice-scarf"},{"choice-specs","life-orb","focus-sash","choice-scarf"},{"sitrus-berry","leftovers","assault-vest","lum-berry"},{"sitrus-berry","leftovers","assault-vest","lum-berry"},{"leftovers","sitrus-berry","rocky-helmet","lum-berry"},{"focus-sash","life-orb","choice-scarf","sitrus-berry"}};
 private static final String[] ST={"HP","공","방","특공","특방","스피드"};
 static int[] stats(Dex.Species s,int role,boolean fast){
  int[] a=new int[6];for(int i=0;i<6;i++)a[i]=Math.max(1,s.stats[i]+(i==0?75:20)+SP[role][i]);
  int plus=role==0||role==2?1:role==1||role==3?3:role==4?2:5,minus=plus==1?3:1;if(fast&&role<2)plus=5;
  a[plus]=(a[plus]*11)/10;if(minus!=plus)a[minus]=Math.max(1,a[minus]*9/10);return a;
 }
 private static double desirability(Dex.Move m,Dex.Species sp,int role){
  boolean phys=role==0||role==2,spec=role==1||role==3,def=role==4;
  if(m.category.equals("X")){
   if(m.rule==null)return 0;
   String tag=m.rule.tag;double score=0;
   if(m.rule.healing>0||Set.of("recover","roost","wish","protect","substitute").contains(m.id))score=def?105:42;
   if(Set.of("stealth-rock","spikes","toxic-spikes","sticky-web","will-o-wisp","thunder-wave","taunt","encore","toxic","trick-room").contains(m.id))score=Math.max(score,def?100:46);
   if(Set.of("swords-dance","dragon-dance","calm-mind","nasty-plot","bulk-up","iron-defense","quiver-dance").contains(m.id))score=Math.max(score,def?53:82);
   return score;
  }
  double base=m.power*(m.accuracy==0?1:m.accuracy/100.0)*(Arrays.asList(sp.types).contains(m.type)?1.5:1);
  if(phys&&m.category.equals("P")||spec&&m.category.equals("S"))base+=30;
  if(phys&&m.category.equals("S")||spec&&m.category.equals("P"))base*=.6;
  if(def)base*=.65;return base+Math.max(0,m.priority)*18+(Set.of("u-turn","volt-switch","flip-turn","knock-off","rapid-spin").contains(m.id)?22:0);
 }
 private static double rolePrior(Dex.Species s,int role,int physical,int special,int change){
  double ratio=(s.stats[1]+20.0)/(s.stats[3]+20);
  double p=role==0||role==2?Math.max(.25,Math.min(2.2,ratio)):role==1||role==3?Math.max(.25,Math.min(2.2,1/ratio)):role==4?.75:1;
  if(role==0||role==2)p*=Math.pow(1.4,physical)*Math.pow(.65,special);
  if(role==1||role==3)p*=Math.pow(1.4,special)*Math.pow(.65,physical);
  if(role==4)p*=Math.pow(1.45,change)*Math.pow(.85,physical+special);
  if((role==0||role==1)&&s.stats[5]<55)p*=.6;
  if((role==2||role==3||role==4)&&s.stats[0]+s.stats[2]+s.stats[4]<190)p*=.75;
  return Math.max(.06,p);
 }
 private static List<Dex.Move> candidates(Dex d,Dex.Species s){
  List<Dex.Move> all=new ArrayList<>();for(String id:d.learnsets.getOrDefault(s.id,Set.of())){Dex.Move m=d.moves.get(id);if(m!=null&&Battle.supported(m))all.add(m);}
  if(all.isEmpty())all.addAll(d.knownMoves(s));return all;
 }
 private static List<Dex.Move> setMoves(Dex.Species sp,List<Dex.Move> all,List<Dex.Move> known,int role){
  List<Dex.Move> result=new ArrayList<>(known);List<Dex.Move> types=new ArrayList<>(all);types.sort(Comparator.comparingDouble((Dex.Move m)->desirability(m,sp,role)).reversed().thenComparing(m->m.id));
  // Prefer useful coverage rather than four attacks of one type.
  Set<String> used=new HashSet<>();for(Dex.Move m:result)if(!m.category.equals("X"))used.add(m.type);
  for(int pass=0;pass<2&&result.size()<4;pass++)for(Dex.Move m:types){
   if(result.size()>=4)break;if(result.stream().anyMatch(x->x.id.equals(m.id)))continue;
   if(pass==0&&(m.category.equals("X")?result.stream().anyMatch(x->x.category.equals("X")):used.contains(m.type)))continue;
   result.add(m);if(!m.category.equals("X"))used.add(m.type);
  }return result;
 }
 private static String display(Map<String,String> names,String id){return names.getOrDefault(id,id);}
 private static String joinedTop(Map<String,Double> scores,int n){return scores.entrySet().stream().sorted(Map.Entry.<String,Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).limit(n).map(Map.Entry::getKey).collect(java.util.stream.Collectors.joining(" / "));}
 private static double damageWeight(Dex d,Battle.Mon model,Evidence ev,Map<String,LiveAdvisor.OwnSet> own){
  double w=1;
  for(var x:ev.damage){LiveAdvisor.OwnSet set=own.get(x.defender);Dex.Species target=d.species.get(x.defender);Dex.Move move=d.moves.get(x.move);
   if(set==null||set.stats==null||target==null||move==null||set.stats[0]!=x.maxHp||move.power<=0)continue;
   Battle.Mon b=new Battle.Mon(target,List.of(move),set.stats);b.configure(set.ability,set.item);
   Battle.Range r=Battle.damage(model,b,move);double tol=Math.max(10,r.max*.4);
   // A mismatch is soft evidence only: unseen field, critical hit or multi-hit may explain it.
   if(x.loss<r.min-tol||x.loss>r.max+tol)w*=.65;else w*=1.15;
  }return Math.max(.15,Math.min(3,w));
 }
 public static Profile profile(Dex d,Dex.Species sp,int hp,Evidence e,Map<String,LiveAdvisor.OwnSet> own){
  List<Dex.Move> all=candidates(d,sp),known=new ArrayList<>();int p=0,s=0,x=0;
  for(String id:new TreeSet<>(e.moves)){Dex.Move m=d.moves.get(id);if(m==null||!Battle.supported(m))continue;known.add(m);switch(m.category){case "P":p++;break;case "S":s++;break;default:x++;}}
  if(known.size()>4)known=new ArrayList<>(known.subList(0,4));
  List<Scenario> models=new ArrayList<>();Map<String,Double> roleScores=new LinkedHashMap<>(),itemScores=new LinkedHashMap<>(),moveScores=new LinkedHashMap<>();
  for(int role=0;role<6;role++){
   List<Dex.Move> moves=setMoves(sp,all,known,role);if(moves.isEmpty())continue;
   double weight=rolePrior(sp,role,p,s,x);for(int v=0;v<2;v++){
    int[] stat=stats(sp,role,v==1);Battle.Mon m=new Battle.Mon(sp,moves,stat);
    String item=e.item.isEmpty()?ITEMS[role][(role+v)%ITEMS[role].length]:e.item;if(e.item.isEmpty()&&v==1&&role==5)item=""; // unobserved/no-item baseline
    if(!item.isEmpty()&&!d.items.isEmpty()&&!d.items.containsKey(item))item="";
    String ability=!e.ability.isEmpty()?e.ability:sp.abilities.length==0?"":sp.abilities[(role+v)%sp.abilities.length];
    m.configure(ability,item);e.apply(m);m.hp=Math.max(0,Math.min(m.stats[0],(int)Math.ceil(m.stats[0]*Math.max(0,Math.min(100,hp))/100.0)));
    double w=weight*damageWeight(d,m,e,own);models.add(new Scenario(m,ROLES[role],w));roleScores.merge(ROLES[role],w,Double::sum);
    if(!item.isEmpty())itemScores.merge(display(d.items,item),w,Double::sum);
    for(Dex.Move mv:m.moves)if(!e.moves.contains(mv.id))moveScores.merge(mv.name,w,Double::sum);
   }
  }
  int[] low=new int[6],high=new int[6];Arrays.fill(low,Integer.MAX_VALUE);
  for(Scenario sc:models)for(int i=0;i<6;i++){int value=sc.mon.stats[i];low[i]=Math.min(low[i],value);high[i]=Math.max(high[i],value);}
  List<String> ranges=new ArrayList<>();for(int i=0;i<6&& !models.isEmpty();i++)ranges.add(ST[i]+" "+low[i]+"~"+high[i]);
  String roles=joinedTop(roleScores,2);String item=e.item.isEmpty()?("도구 후보 "+(itemScores.isEmpty()?"미확인":joinedTop(itemScores,3))):("도구 확인 "+display(d.items,e.item)+(e.spent?" · 소모/제거":""));
  String ability=e.ability.isEmpty()?"특성 후보 "+String.join("/",sp.abilities):"특성 확인 "+e.ability;
  List<String> guesses=moveScores.entrySet().stream().sorted(Map.Entry.<String,Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).limit(Math.max(0,4-known.size())).map(Map.Entry::getKey).toList();
  List<String> types=new ArrayList<>();for(String guess:guesses){Dex.Move m=d.move(guess);types.add(m==null?"":m.type);}
  return new Profile(models,roles.isEmpty()?"유형 미확인":roles,item,ability,String.join(" · ",ranges),guesses,types,e.damage.size());
 }
 public static List<Scenario> top(Profile p,int n){List<Scenario> r=new ArrayList<>(p.scenarios);r.sort(Comparator.comparingDouble((Scenario a)->a.weight).reversed());return r.subList(0,Math.min(n,r.size()));}
 public static Battle.Mon configured(Dex d,Dex.Species sp,LiveAdvisor.OwnSet set,int hp){
  List<Dex.Move> moves=new ArrayList<>();if(set!=null)for(String id:set.moves){Dex.Move m=d.move(id);if(m!=null&&Battle.supported(m)&&!moves.contains(m))moves.add(m);}
  if(moves.isEmpty())moves=d.knownMoves(sp);int[] stats=set!=null&&set.stats!=null&&sp.id.equals(d.baseId(sp))?set.stats:Battle.Mon.sample(d,sp).stats;
  Battle.Mon m=new Battle.Mon(sp,moves,stats);if(set!=null){m.configure(set.ability,set.item);if(!set.mega.isEmpty()){Dex.Species mega=d.species.get(set.mega);if(mega!=null&&d.megaOptions(sp).contains(mega))m.mega=mega;}}
  m.hp=Math.max(0,Math.min(m.stats[0],(int)Math.ceil(m.stats[0]*hp/100.0)));return m;
 }
}
