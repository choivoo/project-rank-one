package com.rankone.core;
import java.util.*;
import java.util.stream.Collectors;
/** Read-only Korean decision support. Never produces coordinates or performs input. */
public final class LiveAdvisor {
 public static final class OwnSet {
  public final int[] stats;public final String ability,item;
  public OwnSet(int[] stats,String ability,String item){this.stats=stats==null?null:stats.clone();this.ability=ability;this.item=item;}
 }
 public static final class Advice {
  public final String headline,body;public final long elapsedMs;public final boolean actionable;
  Advice(String h,String body,boolean actionable,long start){headline=h;this.body=body;this.actionable=actionable;elapsedMs=(System.nanoTime()-start)/1000000;}
  public String display(){return headline+"\n"+body+"\n분석 "+elapsedMs+"ms · 직접 선택";}
 }
 private final Dex dex;private final Map<String,OwnSet> ownSets;private final long budget;
 public LiveAdvisor(Dex d,Map<String,OwnSet> sets,long budget){dex=d;ownSets=new HashMap<>(sets);this.budget=Math.max(50,budget);}
 private Advice waitFor(String body,long t){return new Advice("판단 보류",body,false,t);}
 public Advice advise(BattleTracker t){
  long start=System.nanoTime();
  if(!t.result.isEmpty())return new Advice("배틀 종료 · "+t.result,"다음 매칭에서 분석 시작을 누르세요.",false,start);
  switch(t.phase){
   case PREVIEW:return preview(t,start);
   case MOVE_MENU:return move(t,start);
   case SWITCH_MENU:return replacement(t,start);
   case RESOLVING:return waitFor("배틀 처리 중 · 다음 기술/교체 화면 대기",start);
   default:return waitFor("선출 또는 행동 선택 화면을 기다리는 중",start);
  }
 }
 private List<Dex.Species> species(Collection<String> ids){return ids.stream().map(dex.species::get).filter(Objects::nonNull).collect(Collectors.toList());}
 private String names(Collection<Dex.Species> ss){return ss.stream().map(x->x.name).collect(Collectors.joining(" · "));}
 private Advice preview(BattleTracker t,long start){
  List<Dex.Species> a=species(t.own.party),b=species(t.opp.party);
  if(a.size()<3||b.size()<3)return waitFor("파티 식별 내 "+a.size()+"/6 · 상대 "+b.size()+"/6\n양쪽 포켓몬을 추가로 확인할 필요가 있습니다.",start);
  List<Dex.Species> pick=Strategy.select(dex,a,b,3);
  return new Advice("추천 선봉 · "+pick.get(0).name,"후속 "+names(pick.subList(1,3))+"\n내 "+a.size()+"/6 · 상대 "+b.size()+"/6 식별\n상대: "+names(b)+"\n"+(a.size()==6&&b.size()==6?"대면·커버리지 기준 조합 평가":"일부 파티만 확인 · 잠정 추천")+"\n선출 순서대로 직접 선택",true,start);
 }
 private boolean available(BattleTracker.Line l){String s=l.text.replaceAll("\\s+","");return !s.matches(".*(?<![0-9])0/[0-9]+.*")&&!s.contains("사용불가")&&!s.contains("사용할수없");}
 private Advice move(BattleTracker t,long start){
  Dex.Species own=dex.species.get(t.own.active),foe=dex.species.get(t.opp.active);
  if(own==null||foe==null)return waitFor("현재 내·상대 포켓몬 이름을 확인하세요.",start);
  List<Dex.Move> moves=new ArrayList<>();
  for(var e:t.buttons.entrySet()){Dex.Move m=dex.move(e.getKey());if(m!=null&&Battle.supported(m)&&available(e.getValue())&&dex.moveKnownFor(own,m)&&moves.stream().noneMatch(x->x.id.equals(m.id)))moves.add(m);}
  if(moves.isEmpty()||moves.size()>4)return waitFor("현재 사용 가능한 기술 이름 확인 필요",start);
  OwnSet saved=ownSets.get(dex.baseId(own));
  int[] stats=saved!=null&&saved.stats!=null&&saved.stats.length==6&&Arrays.stream(saved.stats).allMatch(x->x>0)?saved.stats:Battle.Mon.sample(dex,own).stats;
  // A changed battle form must not reuse the base form's stat line.
  if(!own.id.equals(dex.baseId(own)))stats=Battle.Mon.sample(dex,own).stats;
  Battle.Mon me=new Battle.Mon(own,moves,stats);
  if(saved!=null)me.configure(saved.ability,saved.item);
  if(t.own.hpMax>0){me.stats[0]=t.own.hpMax;me.hp=Math.max(1,t.own.hpCurrent);}
  else if(t.own.hpPercent>=0)me.hp=Math.max(1,me.stats[0]*t.own.hpPercent/100);
  List<Dex.Move> revealed=new ArrayList<>();for(String id:t.opp.confirmedMoves.getOrDefault(dex.baseId(foe),Collections.emptySet())){Dex.Move m=dex.moves.get(id);if(m!=null&&Battle.supported(m))revealed.add(m);}
  List<Battle.Mon> hypotheses=OpponentInference.hypotheses(dex,foe,t.opp.hpPercent<0?100:t.opp.hpPercent,revealed);
  if(hypotheses.isEmpty())return waitFor("상대 기술·육성 후보 부족",start);
  List<Battle.Mon> team=new ArrayList<>();team.add(me);
  for(String id:t.own.eligibleBench){Dex.Species sp=dex.species.get(id);if(sp==null||dex.baseId(own).equals(id)||t.own.fainted.contains(id)||team.size()>=3)continue;Battle.Mon m=Battle.Mon.sample(dex,sp);if(m.moves.isEmpty())continue;Integer pct=t.own.lastHp.get(id);if(pct!=null)m.hp=Math.max(1,m.stats[0]*pct/100);team.add(m);}
  if(!t.own.megaUsed&&t.controls.containsKey("메가진화")){List<Dex.Species> options=dex.megaOptions(own);if(options.size()==1)me.mega=options.get(0);}
  Battle.Side side=new Battle.Side(team);side.megaUsed=t.own.megaUsed;
  OpponentInference.Result result=OpponentInference.assess(side,hypotheses,budget);
  List<Strategy.Choice> ranked=result.choices.stream().filter(c->c.action.kind==Battle.Action.Kind.SWITCH||((c.action.kind==Battle.Action.Kind.MOVE||c.action.kind==Battle.Action.Kind.MEGA_MOVE)&&c.action.index<moves.size())).collect(Collectors.toList());
  if(ranked.isEmpty())return waitFor("사용 가능한 기술 계산 불가",start);
  Battle.Action action=ranked.get(0).action;
  if(action.kind==Battle.Action.Kind.SWITCH)return new Advice("추천 교체 · "+team.get(action.index).species.name,"교체 메뉴에서 생존 및 교체 가능 여부 확인 후 직접 선택\n상대 "+foe.name+" · "+result.scenarios+"개 시나리오 평가 (승률 아님)",true,start);
  Dex.Move best=moves.get(action.index);
  int lo=Integer.MAX_VALUE,hi=0;for(Battle.Mon h:hypotheses){Battle.Range r=Battle.damage(me,h,best);lo=Math.min(lo,(int)Math.floor(100.0*r.min/h.stats[0]));hi=Math.max(hi,(int)Math.ceil(100.0*r.max/h.stats[0]));}
  String speed=me.stats[5]>result.maxSpeed?"선공 유력 (추정)":me.stats[5]<result.minSpeed?"후공 유력 (추정)":"동속/선공 불확실";
  String hp="내 "+(t.own.hpPercent<0?"HP 미확인":t.own.hpPercent+"%")+" · 상대 "+(t.opp.hpPercent<0?"HP 미확인":t.opp.hpPercent+"%");
  String alternative=ranked.size()>1?"\n대안 · "+ranked.get(1).action.label(side):"";
  String dmg=best.category.equals("X")?"변화 기술 · 효과/위험 평가":"예상 피해 "+lo+"~"+hi+"% (상대 최대 HP 기준·근사)";
  String seen=revealed.isEmpty()?"아직 확인된 상대 기술 없음":"확인 기술: "+revealed.stream().map(x->x.name).collect(Collectors.joining(" · "));
  String info=foe.name+" ["+String.join("/",foe.types)+"] · "+hp+"\n"+dmg+"\n"+speed+" · 스피드 후보 "+result.minSpeed+"~"+result.maxSpeed+alternative+"\n"+seen+"\n특성 후보 "+String.join("/",foe.abilities)+"\n도구·육성 미확인 · "+result.scenarios+"개 시나리오 평가 (승률 아님)";
  return new Advice((action.kind==Battle.Action.Kind.MEGA_MOVE?"추천 · 메가진화 + ":"추천 기술 · ")+best.name,info,true,start);
 }
 private Advice replacement(BattleTracker t,long start){
  Dex.Species foe=dex.species.get(t.opp.active);
  if(foe==null)return waitFor("상대 포켓몬 확인 필요",start);
  List<Dex.Species> options=new ArrayList<>();
  Set<String> seen=new HashSet<>();
  for(String label:t.buttons.keySet()){Dex.Species s=dex.exact(label);if(s!=null&&t.own.party.contains(dex.baseId(s))&&!t.own.fainted.contains(dex.baseId(s))&&(t.own.active==null||!dex.baseId(s).equals(dex.baseSpecies.getOrDefault(t.own.active,t.own.active)))&&seen.add(s.id))options.add(s);}
  if(options.isEmpty())return waitFor("교체 가능한 내 포켓몬 확인 필요",start);
  List<Dex.Species> best=Strategy.select(dex,options,List.of(foe),1);
  return new Advice("추천 교체 · "+best.get(0).name,"상대 "+foe.name+" ["+String.join("/",foe.types)+"]\n교체 후보 "+names(options)+"\n대면 평가 기준 · 설치기/미확인 효과는 별도 확인",true,start);
 }
}
