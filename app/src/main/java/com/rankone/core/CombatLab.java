package com.rankone.core;

import java.util.*;

/** Independent, read-only estimates for the damage workbench. No simulated
 * assumptions are written into the live tracker. All intervals are model ranges,
 * not usage percentages, guaranteed KOs or exact live damage. */
public final class CombatLab {
 private CombatLab(){}
 public record Setup(int[] stats,String ability,String item,Integer hp,Battle.Status status,int[] stages){
  public Setup{
   if(stats!=null&&(stats.length!=6||Arrays.stream(stats).anyMatch(x->x<1||x>999)))throw new IllegalArgumentException("실능력치 6개, 각 1~999");
   if(hp!=null&&(hp<0||hp>100))throw new IllegalArgumentException("HP 0~100");
   if(stages!=null&&(stages.length!=8||Arrays.stream(stages).anyMatch(x->x< -6||x>6)))throw new IllegalArgumentException("랭크 -6~+6");
   stats=stats==null?null:stats.clone();stages=stages==null?null:stages.clone();
  }
  @Override public int[] stats(){return stats==null?null:stats.clone();}
  @Override public int[] stages(){return stages==null?null:stages.clone();}
 }
 public record Slot(String id,String form,String name,boolean own,int hp,boolean fainted,boolean active,OpponentModel.Evidence evidence,LiveAdvisor.OwnSet saved){
  public static Slot observed(HudSnapshot.Member m,boolean own,LiveAdvisor.OwnSet saved){return new Slot(m.id,m.formId,m.name,own,m.hp,m.fainted,m.active,m.evidence,saved);}
  public static Slot manual(Dex.Species s,boolean own,LiveAdvisor.OwnSet saved){return new Slot(s.id,s.id,s.name,own,-1,false,false,OpponentModel.Evidence.empty(),saved);}
 }
 public record Model(Slot slot,List<Battle.Mon> cases,boolean hypothetical,boolean assumedHp,int minSpeed,int maxSpeed,String stats){}
 public record Damage(String name,String type,String category,boolean confirmed,int minHp,int maxHp,int minPct,int maxPct,int accuracy,int priority,String note){}
 public record Pair(Model own,Model foe,List<Damage> outgoing,List<Damage> incoming){
  public int maxOut(){return outgoing.stream().filter(m->!m.category.equals("X")).mapToInt(Damage::maxPct).max().orElse(-1);}
  public int maxIn(){return incoming.stream().filter(m->!m.category.equals("X")).mapToInt(Damage::maxPct).max().orElse(-1);}
 }
 public static Model model(Dex dex,Slot slot,Setup setup,Map<String,LiveAdvisor.OwnSet> ownSets){
  Dex.Species sp=dex.species.get(slot.form);if(sp==null)sp=dex.species.get(slot.id);if(sp==null)throw new IllegalArgumentException("미등록 포켓몬");
  int hp=slot.hp<0?100:slot.hp;if(setup!=null&&setup.hp!=null)hp=setup.hp;
  List<Battle.Mon> models=new ArrayList<>();
  if(slot.own&&slot.saved!=null){
   Battle.Mon m=OpponentModel.configured(dex,sp,slot.saved,hp);slot.evidence.apply(m);
   if(!slot.evidence.ability.isBlank())m.configure(slot.evidence.ability,m.item);
   if(!slot.evidence.item.isBlank())m.configure(m.ability,slot.evidence.item);
   models.add(m);
  }else{
   for(var sc:OpponentModel.profile(dex,sp,hp,slot.evidence,ownSets).scenarios)models.add(sc.mon.copy());
   if(models.isEmpty()){Battle.Mon m=Battle.Mon.sample(dex,sp);slot.evidence.apply(m);models.add(m);}
  }
  int minSpeed=Integer.MAX_VALUE,maxSpeed=0;int[] lo=new int[6],hi=new int[6];Arrays.fill(lo,Integer.MAX_VALUE);
  List<Battle.Mon> cases=new ArrayList<>();
  for(Battle.Mon original:models){Battle.Mon m=original.copy();
   if(setup!=null){
    if(setup.stats!=null){m.stats=setup.stats();m.baseStats=m.stats.clone();}
    if(setup.ability!=null)m.configure(setup.ability,m.item);
    if(setup.item!=null){m.configure(m.ability,setup.item);m.itemConsumed=false;}
    if(setup.status!=null)m.status=setup.status;
    if(setup.stages!=null)m.stages=setup.stages();
   }
   m.hp=(int)Math.ceil(m.stats[0]*hp/100.0);
   minSpeed=Math.min(minSpeed,m.effective(5));maxSpeed=Math.max(maxSpeed,m.effective(5));
   for(int j=0;j<6;j++){lo[j]=Math.min(lo[j],m.stats[j]);hi[j]=Math.max(hi[j],m.stats[j]);}
   cases.add(m);
  }
  String[] names={"HP","공격","방어","특공","특방","스피드"};StringJoiner sj=new StringJoiner(" · ");for(int j=0;j<6;j++)sj.add(names[j]+" "+lo[j]+(lo[j]==hi[j]?"":"~"+hi[j]));
  boolean est=!slot.own||slot.saved==null||slot.saved.stats==null||!slot.id.equals(slot.form)||setup!=null;
  return new Model(slot,List.copyOf(cases),est,slot.hp<0&&(setup==null||setup.hp==null),minSpeed,maxSpeed,sj.toString());
 }
 public static Pair pair(Model a,Model b){return new Pair(a,b,damage(a,b),damage(b,a));}
 private static List<Damage> damage(Model a,Model b){
  Map<String,Dex.Move> moves=new LinkedHashMap<>();for(Battle.Mon m:a.cases)for(Dex.Move move:m.moves)if(Battle.supported(move))moves.putIfAbsent(move.id,move);
  List<Damage> out=new ArrayList<>();
  for(Dex.Move move:moves.values()){
   boolean known=a.slot.evidence.moves.contains(move.id)||a.slot.own&&a.slot.saved!=null&&a.slot.saved.moves.stream().anyMatch(s->Dex.normalize(s).equals(Dex.normalize(move.id))||Dex.normalize(s).equals(Dex.normalize(move.name)));
   if(move.category.equals("X")){out.add(new Damage(move.name,move.type,move.category,known,0,0,0,0,move.accuracy,move.priority,"변화 기술 · 효과 별도 판단"));continue;}
   int low=Integer.MAX_VALUE,high=0,lp=Integer.MAX_VALUE,hp=0,cases=0;boolean allLethal=true,anyLethal=false;
   for(Battle.Mon x:a.cases){if(x.moves.stream().noneMatch(m->m.id.equals(move.id)))continue;
    for(Battle.Mon y:b.cases){if(x.hp<=0||y.hp<=0)continue;Battle.Range range=Battle.damage(x,y,move);cases++;
     low=Math.min(low,range.min);high=Math.max(high,range.max);lp=Math.min(lp,(int)Math.floor(100.0*range.min/y.stats[0]));hp=Math.max(hp,(int)Math.ceil(100.0*range.max/y.stats[0]));
     allLethal&=range.min>=y.hp;anyLethal|=range.max>=y.hp;
    }
   }
   if(cases==0){out.add(new Damage(move.name,move.type,move.category,known,-1,-1,-1,-1,move.accuracy,move.priority,"기절/계산 불가"));continue;}
   String note=high==0?"피해 0 가정":allLethal?"HP 이상 피해 범위":anyLethal?"HP 이상 가능":"HP 미만 피해 범위";
   out.add(new Damage(move.name,move.type,move.category,known,low,high,lp,hp,move.accuracy,move.priority,note));
  }
  out.sort(Comparator.comparingInt(Damage::maxPct).reversed().thenComparing(Damage::name));return List.copyOf(out);
 }
 public static List<Model> speedOrder(Collection<Model> all){
  List<Model> result=new ArrayList<>(all);result.sort(Comparator.<Model>comparingInt(x->x.minSpeed+x.maxSpeed).reversed().thenComparing(x->x.slot.name));return List.copyOf(result);
 }
 public static String statusLabel(Battle.Status s){if(s==null)return "미확인";return switch(s){case NONE->"정상";case BURN->"화상";case PARALYSIS->"마비";case POISON->"독";case TOXIC->"맹독";case SLEEP->"잠듦";case FREEZE->"얼음";};}
 public static String speedRelation(Model a,Model b){return a.minSpeed>b.maxSpeed?"내 스피드 후보 우세":a.maxSpeed<b.minSpeed?"상대 스피드 후보 우세":"스피드 후보 중첩";}
}
