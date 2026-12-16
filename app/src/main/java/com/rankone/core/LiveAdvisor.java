package com.rankone.core;
import java.util.*;
import java.util.stream.Collectors;
/** Read-only Korean decision support. Never produces coordinates or performs input. */
public final class LiveAdvisor {
 public static final class OwnSet {
  public final int[] stats;public final String ability,item,mega;public final List<String> moves;
  public OwnSet(int[] stats,String ability,String item){this(stats,ability,item,List.of(),"");}
  public OwnSet(int[] stats,String ability,String item,List<String> moves,String mega){this.stats=stats==null?null:stats.clone();this.ability=ability==null?"":ability;this.item=item==null?"":item;this.moves=List.copyOf(moves);this.mega=mega==null?"":mega;}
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
   default:return t.beforeActive()&&t.own.party.size()>=3?preview(t,start):waitFor("현재 포켓몬/행동 화면 확인 대기 · 추천 보류",start);
  }
 }
 private List<Dex.Species> species(Collection<String> ids){return ids.stream().map(dex.species::get).filter(Objects::nonNull).collect(Collectors.toList());}
 private String names(Collection<Dex.Species> ss){return ss.stream().map(x->x.name).collect(Collectors.joining(" · "));}
 private Advice preview(BattleTracker t,long start){
  List<Dex.Species> a=species(t.own.party.stream().map(id->t.form(t.own,id)).toList()),b=species(t.opp.party.stream().map(id->t.form(t.opp,id)).toList());
  if(a.size()<3)return waitFor("등록한 내 파티 3마리 이상 필요 · 홈에서 선출 등록",start);
  List<Dex.Species> targets=new ArrayList<>(b);
  if(b.size()<3){Set<String> types=new HashSet<>();for(Dex.Species sp:b)types.add(sp.types[0]);for(Dex.Species sp:dex.battleList()){if(targets.size()>=12)break;if(types.add(sp.types[0]))targets.add(sp);}}
  List<Dex.Species> pick=Strategy.selectConfigured(dex,a,targets,3,ownSets);
  return new Advice((b.size()<6?"임시 추천 선봉 · ":"추천 선봉 · ")+pick.get(0).name,"후속 "+names(pick.subList(1,3))+"\n내 "+a.size()+"/6 · 상대 "+b.size()+"/6 식별\n상대: "+(b.isEmpty()?"아직 미인식":names(b))+"\n"+(a.size()==6&&b.size()==6?"대면·커버리지 기준 조합 평가":"등록 파티 기반 임시 추천 · 상대 추가 인식/보정 시 갱신")+"\n선출 순서대로 직접 선택",true,start);
 }
 private Advice move(BattleTracker t,long start){
  if(!t.livePairReady())return waitFor(t.liveHudStatus()+"\n현재 양쪽 이름과 HP 직접 확인 중",start);
  Dex.Species own=dex.species.get(t.own.active),foe=dex.species.get(t.opp.active);
  if(own==null||foe==null)return waitFor("현재 내·상대 포켓몬 이름을 확인하세요.",start);
  List<Dex.Move> moves=new ArrayList<>();
  for(var e:t.buttons.entrySet()){Dex.Move m=dex.move(e.getKey());if(m!=null&&Battle.supported(m)&&ActionMenuEvidence.available(t,e.getKey())&&moves.stream().noneMatch(x->x.id.equals(m.id)))moves.add(m);}
  OwnSet saved=ownSets.get(dex.baseId(own));
  if(t.strictLive()&&saved!=null&&!saved.moves.isEmpty()){Set<String> permitted=new HashSet<>();for(String v:saved.moves){Dex.Move m=dex.moves.get(v);if(m==null)m=dex.move(v);if(m!=null)permitted.add(m.id);}if(!permitted.isEmpty())moves.removeIf(m->!permitted.contains(m.id));}
  boolean provisional=false;
  if(moves.isEmpty()&&saved!=null&&t.phase==Observation.Phase.MOVE_MENU){for(String id:saved.moves){Dex.Move m=dex.moves.get(id);if(m==null)m=dex.move(id);if(m!=null&&Battle.supported(m)&&!moves.contains(m))moves.add(m);}provisional=true;}
  if(moves.isEmpty()||moves.size()>4)return waitFor("현재 사용 가능한 기술 이름 확인 필요",start);
  int[] stats=saved!=null&&saved.stats!=null&&saved.stats.length==6&&Arrays.stream(saved.stats).allMatch(x->x>0)?saved.stats:Battle.Mon.sample(dex,own).stats;
  // A changed battle form must not reuse the base form's stat line.
  if(!own.id.equals(dex.baseId(own)))stats=Battle.Mon.sample(dex,own).stats;
  Battle.Mon me=new Battle.Mon(own,moves,stats);
  if(saved!=null)me.configure(saved.ability,saved.item);
  BattleTracker.applyCondition(me,t.own,dex.baseId(own));
  if(t.own.hpMax>0){me.stats[0]=t.own.hpMax;me.hp=Math.max(1,t.own.hpCurrent);}
  else if(t.own.hpPercent>=0)me.hp=Math.max(1,me.stats[0]*t.own.hpPercent/100);
  List<Dex.Move> revealed=new ArrayList<>();for(String id:t.opp.confirmedMoves.getOrDefault(dex.baseId(foe),Collections.emptySet())){Dex.Move m=dex.moves.get(id);if(m!=null&&Battle.supported(m))revealed.add(m);}
  OpponentModel.Profile profile=OpponentModel.profile(dex,foe,t.opp.hpPercent<0?100:t.opp.hpPercent,OpponentModel.Evidence.from(t.opp,dex.baseId(foe)),ownSets);
  List<Battle.Mon> hypotheses=profile.scenarios.stream().map(x->x.mon).collect(Collectors.toList());
  if(hypotheses.isEmpty())return waitFor("상대 기술·육성 후보 부족",start);
  List<Battle.Mon> team=new ArrayList<>();team.add(me);
  Set<String> confirmedBench=new LinkedHashSet<>(t.own.eligibleBench);confirmedBench.addAll(t.own.entered);
  for(String id:confirmedBench){Dex.Species sp=dex.species.get(id);if(sp==null||dex.baseId(own).equals(id)||t.own.fainted.contains(id)||team.size()>=3)continue;Battle.Mon m=OpponentModel.configured(dex,sp,ownSets.get(id),t.own.lastHp.getOrDefault(id,100));if(m.moves.isEmpty())continue;BattleTracker.applyCondition(m,t.own,id);team.add(m);}
  if(!t.own.megaUsed&&t.controls.containsKey("메가진화")){List<Dex.Species> options=dex.megaOptions(own);if(saved!=null&&!saved.mega.isEmpty())me.mega=options.stream().filter(x->x.id.equals(saved.mega)).findFirst().orElse(null);else if(options.size()==1)me.mega=options.get(0);}
  Battle.Side side=new Battle.Side(team);side.megaUsed=t.own.megaUsed;
  TacticalRead.Result result=TacticalRead.assess(dex,t,side,profile,ownSets,budget);
  List<Strategy.Choice> ranked=result.choices.stream().filter(c->c.action.kind==Battle.Action.Kind.SWITCH||((c.action.kind==Battle.Action.Kind.MOVE||c.action.kind==Battle.Action.Kind.MEGA_MOVE)&&c.action.index<moves.size())).collect(Collectors.toList());
  if(ranked.isEmpty())return waitFor("사용 가능한 기술 계산 불가",start);
  Battle.Action action=ranked.get(0).action;
  if(action.kind==Battle.Action.Kind.SWITCH)return new Advice("추천 교체 · "+team.get(action.index).species.name,"교체 가능 여부 확인 후 직접 선택\n상대 "+foe.name+" · "+profile.role+" (추정)\n"+profile.item+"\n상대 예상 행동 · 모델: "+result.summary()+"\n"+result.scenarios+"개 시나리오 평가 (승률 아님)"+recommendations(ranked,side),true,start);
  Dex.Move best=moves.get(action.index);
  int lo=Integer.MAX_VALUE,hi=0;for(Battle.Mon h:hypotheses){Battle.Range r=Battle.damage(me,h,best);lo=Math.min(lo,(int)Math.floor(100.0*r.min/h.stats[0]));hi=Math.max(hi,(int)Math.ceil(100.0*r.max/h.stats[0]));}
  String speed=me.stats[5]>result.maxSpeed?"선공 유력 (추정)":me.stats[5]<result.minSpeed?"후공 유력 (추정)":"동속/선공 불확실";
  String hp="내 "+(t.own.hpPercent<0?"HP 미확인":t.own.hpPercent+"%")+" · 상대 "+(t.opp.hpPercent<0?"HP 미확인":t.opp.hpPercent+"%");
  String alternative=ranked.size()>1?"\n대안 · "+ranked.get(1).action.label(side):"";
  String dmg=action.kind==Battle.Action.Kind.MEGA_MOVE?"메가진화 후 위력 · 전술 모델 평가 (상세 위력 별도 확인)":best.category.equals("X")?"변화 기술 · 효과/위험 평가":"예상 피해 "+lo+"~"+hi+"% (상대 최대 HP 기준·근사)";
  String seen=revealed.isEmpty()?"아직 확인된 상대 기술 없음":"확인 기술: "+revealed.stream().map(x->x.name).collect(Collectors.joining(" · "));
  String info=(t.strictLive()?t.liveHudStatus()+"\n":"")+(provisional?"등록 기술 기준 임시 추천 · 남은 PP/사용 제한 직접 확인\n":"")+(moves.size()<4?"현재 확인된 사용 가능 기술 "+moves.size()+"개 기준 · 일부 버튼 미확인 가능\n":"")+foe.name+" ["+String.join("/",foe.types)+"] · "+hp+"\n"+dmg+"\n"+speed+" · 스피드 후보 "+result.minSpeed+"~"+result.maxSpeed+alternative+"\n"+seen+"\n"+profile.role+" (추정) · "+profile.ability+"\n"+profile.item+"\n예상 능력치 범위 (가정): "+profile.stats+"\n상대 예상 행동 · 모델: "+result.summary()+recommendations(ranked,side)+"\n"+result.scenarios+"개 시나리오 평가 (승률 아님)";
  return new Advice((provisional?"임시 ":"")+(action.kind==Battle.Action.Kind.MEGA_MOVE?"추천 · 메가진화 + ":"추천 기술 · ")+best.name,info,true,start);
 }
 private String recommendations(List<Strategy.Choice> choices,Battle.Side side){StringBuilder b=new StringBuilder("\n상대 행동 대비 추천도 · 상대평가");double best=choices.get(0).score;for(var c:choices.subList(0,Math.min(4,choices.size()))){int score=(int)Math.round(100*Math.exp(Math.min(0,(c.score-best)/100.0)));b.append("\n").append(c.action.label(side)).append(" ").append(score).append("/100");}return b.toString();}
 private Advice replacement(BattleTracker t,long start){
  if(t.strictLive()&&!t.currentHud(t.opp))return waitFor("상대 현재 포켓몬 HUD 확인 필요",start);
  Dex.Species foe=dex.species.get(t.opp.active);
  if(foe==null)return waitFor("상대 포켓몬 확인 필요",start);
  List<Dex.Species> options=new ArrayList<>();
  Set<String> seen=new HashSet<>();
  for(String label:t.buttons.keySet()){Dex.Species s=dex.exact(label);if(s!=null&&t.own.party.contains(dex.baseId(s))&&!t.own.fainted.contains(dex.baseId(s))&&(t.own.active==null||!dex.baseId(s).equals(dex.baseSpecies.getOrDefault(t.own.active,t.own.active)))&&seen.add(s.id))options.add(s);}
  if(options.isEmpty())return waitFor("교체 가능한 내 포켓몬 확인 필요",start);
  List<Dex.Species> best=Strategy.selectConfigured(dex,options,List.of(foe),1,ownSets);
  return new Advice("추천 교체 · "+best.get(0).name,"상대 "+foe.name+" ["+String.join("/",foe.types)+"]\n교체 후보 "+names(options)+"\n대면 평가 기준 · 설치기/미확인 효과는 별도 확인",true,start);
 }
}

