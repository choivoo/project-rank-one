package com.rankone.core;
import java.util.*;
/** Independent approximate tactical training simulator. Never claims official patch fidelity. */
public final class Battle {
 public enum Status { NONE,BURN,PARALYSIS,POISON,TOXIC,SLEEP,FREEZE }
 public enum Weather { NONE,RAIN,SUN,SAND,SNOW }
 public enum Terrain { NONE,ELECTRIC,GRASS,PSYCHIC,MISTY }
 public static final class Mon {
  public Dex.Species species;public final Dex.Species original;public Dex.Species mega;
  public final List<Dex.Move> moves;public final int[] stats,pp,stages=new int[8];public int hp;
  public Status status=Status.NONE;public String ability="",item="";
  public int sleep,toxic,confusion,recharge,protectChain,taunt,encore,lastMove=-1,choice=-1,substitute,yawn;
  public boolean flinch,guard,seeded,aquaRing,firstTurn=true,itemConsumed=false,hasMega=false;
  public Mon(Dex.Species s,List<Dex.Move> moves,int[] stats){if(s==null||stats.length!=6||Arrays.stream(stats).anyMatch(x->x<1))throw new IllegalArgumentException("능력치/포켓몬");species=original=s;this.moves=new ArrayList<>(moves.subList(0,Math.min(4,moves.size())));this.stats=stats.clone();hp=stats[0];pp=new int[this.moves.size()];for(int i=0;i<pp.length;i++)pp[i]=this.moves.get(i).pp;}
  public Mon configure(String ability,String item){this.ability=ability==null?"":ability;this.item=item==null?"":item;return this;}
  public Mon configureMega(Dex dex,Dex.Species form){if(!dex.megaOptions(original).stream().anyMatch(x->x.id.equals(form.id)))throw new IllegalArgumentException("메가 후보 불일치");mega=form;return this;}
  public Mon copy(){Mon m=new Mon(original,moves,stats);m.species=species;m.mega=mega;m.hp=hp;m.status=status;m.ability=ability;m.item=item;m.sleep=sleep;m.toxic=toxic;m.confusion=confusion;m.recharge=recharge;m.protectChain=protectChain;m.taunt=taunt;m.encore=encore;m.lastMove=lastMove;m.choice=choice;m.substitute=substitute;m.yawn=yawn;m.flinch=flinch;m.guard=guard;m.seeded=seeded;m.aquaRing=aquaRing;m.firstTurn=firstTurn;m.hasMega=hasMega;m.itemConsumed=itemConsumed;System.arraycopy(pp,0,m.pp,0,pp.length);System.arraycopy(stages,0,m.stages,0,8);return m;}
  public static Mon sample(Dex d,Dex.Species s){int[] a=new int[6];for(int i=0;i<6;i++)a[i]=i==0?s.stats[i]+75:s.stats[i]+20;return new Mon(s,d.knownMoves(s),a);}
  public boolean alive(){return hp>0;} public int effective(int i){double f=stage(stages[i]);if(i==5&&status==Status.PARALYSIS)f*=.5;if(i==5&&held("choice-scarf","구애스카프"))f*=1.5;return Math.max(1,(int)(stats[i]*f));}
  boolean ability(String... a){for(String x:a)if(Dex.normalize(x).equals(Dex.normalize(ability)))return true;return false;}
  boolean held(String... a){if(itemConsumed)return false;for(String x:a)if(Dex.normalize(x).equals(Dex.normalize(item)))return true;return false;}
  boolean hasType(String t){return Arrays.asList(species.types).contains(t);}
  boolean grounded(){return !hasType("비행")&&!ability("levitate","부유")&&!held("air-balloon","풍선");}
  void boost(int i,int n){if(i>0&&i<8)stages[i]=Math.max(-6,Math.min(6,stages[i]+n));}
  boolean choiceItem(){return held("choice-scarf","구애스카프","choice-band","구애머리띠","choice-specs","구애안경");}
  void resetSwitch(){Arrays.fill(stages,0);choice=-1;lastMove=-1;confusion=0;taunt=0;encore=0;protectChain=0;guard=false;seeded=false;aquaRing=false;substitute=0;firstTurn=true;toxic=0;recharge=0;yawn=0;}
 }
 public static final class Side {
  public final List<Mon> mons;public int active=0,spikes,toxicSpikes,reflect,screen,tailwind,wish;public boolean rocks,web,pendingPivot,megaUsed;
  public Side(List<Mon> mons){if(mons.isEmpty())throw new IllegalArgumentException("파티 없음");this.mons=new ArrayList<>(mons);}
  public Mon current(){return mons.get(active);}
  public boolean alive(){return mons.stream().anyMatch(Mon::alive);}
  public boolean hasBench(){for(int i=0;i<mons.size();i++)if(i!=active&&mons.get(i).alive())return true;return false;}
  Side copy(){List<Mon> c=new ArrayList<>();for(Mon m:mons)c.add(m.copy());Side s=new Side(c);s.active=active;s.spikes=spikes;s.toxicSpikes=toxicSpikes;s.reflect=reflect;s.screen=screen;s.tailwind=tailwind;s.wish=wish;s.rocks=rocks;s.web=web;s.pendingPivot=pendingPivot;s.megaUsed=megaUsed;return s;}
  void clearHazards(){spikes=toxicSpikes=0;rocks=web=false;}
 }
 public static final class State {
  public final Side[] sides;public int turn=1,weatherTurns,terrainTurns,trickRoom;public Weather weather=Weather.NONE;public Terrain terrain=Terrain.NONE;public final List<String> events=new ArrayList<>();
  public State(Side a,Side b){sides=new Side[]{a,b};}
  public State copy(){State s=new State(sides[0].copy(),sides[1].copy());s.turn=turn;s.weather=weather;s.weatherTurns=weatherTurns;s.terrain=terrain;s.terrainTurns=terrainTurns;s.trickRoom=trickRoom;return s;}
  public boolean finished(){return !sides[0].alive()||!sides[1].alive();}
  public boolean replacement(){return !sides[0].current().alive()||!sides[1].current().alive()||sides[0].pendingPivot||sides[1].pendingPivot;}
  public String result(){return sides[0].alive()?(sides[1].alive()?"진행 중":"승리"):(sides[1].alive()?"패배":"무승부");}
 }
 public static final class Action {
  public enum Kind { MOVE,MEGA_MOVE,SWITCH,STRUGGLE,PASS }
  public final Kind kind;public final int index;
  public Action(Kind k,int i){kind=k;index=i;}
  public String label(Side s){return kind==Kind.MOVE?s.current().moves.get(index).name:kind==Kind.MEGA_MOVE?"메가진화 + "+s.current().moves.get(index).name:kind==Kind.SWITCH?s.mons.get(index).species.name+" 교체":kind==Kind.STRUGGLE?"기술 소진 공격":"대기";}
  public String toString(){return kind+":"+index;}
 }
 private static double stage(int v){return v>=0?(2.0+v)/2:2.0/(2-v);}
 private static double accuracyStage(int v){return v>=0?(3.0+v)/3:3.0/(3-v);}
 private static int ceilDamage(double d){return Math.max(1,(int)Math.floor(d));}
 private static String tag(Dex.Move m){return m.rule==null?"legacy":m.rule.tag;}
 static boolean actionMove(Action a){return a.kind==Action.Kind.MOVE||a.kind==Action.Kind.MEGA_MOVE;}
 public static boolean supported(Dex.Move m){return m.rule!=null?m.rule.modeled():!m.effect.equals("unsupported")&&(m.power>0||Arrays.asList("heal","dance","atk+2","spa+2","burn","paralysis").contains(m.effect));}
 public static List<Action> legal(Side s){
  List<Action> a=new ArrayList<>();Mon cur=s.current();
  if(cur.alive()&&!s.pendingPivot){
   if(cur.recharge>0)return Collections.singletonList(new Action(Action.Kind.PASS,0));
   for(int i=0;i<cur.moves.size();i++)if(cur.pp[i]>0&&supported(cur.moves.get(i))&&(cur.choice<0||i==cur.choice)&&(cur.encore<=0||i==cur.lastMove)&&(cur.taunt==0||!cur.moves.get(i).category.equals("X"))){a.add(new Action(Action.Kind.MOVE,i));if(!s.megaUsed&&cur.mega!=null&&!cur.hasMega)a.add(new Action(Action.Kind.MEGA_MOVE,i));}
   if(a.isEmpty()&&!cur.moves.isEmpty()&&cur.moves.stream().allMatch(Battle::supported))a.add(new Action(Action.Kind.STRUGGLE,0));
  }
  for(int i=0;i<s.mons.size();i++)if(i!=s.active&&s.mons.get(i).alive())a.add(new Action(Action.Kind.SWITCH,i));
  if(a.isEmpty())a.add(new Action(Action.Kind.PASS,0));return a;
 }
 public static List<Action> legal(State s,int who){if(s.replacement()&&s.sides[who].current().alive()&&!s.sides[who].pendingPivot)return Collections.singletonList(new Action(Action.Kind.PASS,0));return legal(s.sides[who]);}
 public static final class Range {public final int min,max;public final double multiplier;Range(int a,int b,double t){min=a;max=b;multiplier=t;}}
 public static Range damage(Mon a,Mon b,Dex.Move m){return damage(null,0,a,b,m,false);}
 public static Range damage(State s,int who,Mon a,Mon b,Dex.Move m,boolean critical){
  String type=m.type;int power=m.power;String tag=tag(m);
  if(tag.equals("weather-ball")&&s!=null&&s.weather!=Weather.NONE){power=100;type=s.weather==Weather.SUN?"불꽃":s.weather==Weather.RAIN?"물":s.weather==Weather.SAND?"바위":"얼음";}
  double t=TypeChart.against(type,b.species.types);
  if(tag.equals("freeze-dry")&&b.hasType("물"))t*=4;
  if(type.equals("땅")&&(!b.grounded()))t=0;
  if(type.equals("전기")&&b.ability("volt-absorb","축전","lightning-rod","피뢰침","motor-drive","전기엔진"))t=0;
  if(type.equals("물")&&b.ability("water-absorb","저수","storm-drain","마중물","dry-skin","건조피부"))t=0;
  if(type.equals("불꽃")&&b.ability("flash-fire","타오르는불꽃","well-baked-body","노릇노릇바디"))t=0;
  if(type.equals("풀")&&b.ability("sap-sipper","초식"))t=0;
  if(t==0)return new Range(0,0,t);
  if(tag.equals("fixed-level"))return new Range(50,50,t);
  if(tag.equals("half-hp"))return new Range(Math.max(1,b.hp/2),Math.max(1,b.hp/2),t);
  if(power<=0||m.category.equals("X"))return new Range(0,0,t);
  boolean physical=m.category.equals("P");int oi=physical?1:3,di=physical||tag.equals("psyshock")?2:4;
  int offense=tag.equals("body-press")?a.effective(2):tag.equals("foul-play")?b.effective(1):a.effective(oi),defense=b.effective(di);
  if(critical){if(a.stages[oi]<0)offense=a.stats[oi];if(b.stages[di]>0)defense=b.stats[di];}
  if(physical&&a.ability("huge-power","천하장사","pure-power","요가파워"))offense*=2;
  if(physical&&a.held("choice-band","구애머리띠")||!physical&&a.held("choice-specs","구애안경"))offense=(int)(offense*1.5);
  if(b.held("assault-vest","돌격조끼")&&di==4)defense=(int)(defense*1.5);
  if(tag.equals("facade")&&(a.status==Status.BURN||a.status==Status.PARALYSIS||a.status==Status.POISON||a.status==Status.TOXIC))power*=2;
  if(tag.equals("hex")&&b.status!=Status.NONE||tag.equals("venoshock")&&(b.status==Status.POISON||b.status==Status.TOXIC))power*=2;
  if(tag.equals("acrobatics")&&(a.item.isEmpty()||a.itemConsumed))power*=2;
  if(tag.equals("knock-off")&&!b.item.isEmpty()&&!b.itemConsumed&&!b.hasMega)power=(int)(power*1.5);
  if(s!=null&&s.weather==Weather.SAND&&b.hasType("바위")&&di==4)defense=(int)(defense*1.5);
  if(s!=null&&s.weather==Weather.SNOW&&b.hasType("얼음")&&di==2)defense=(int)(defense*1.5);
  double base=Math.floor(Math.floor(22.0*power*offense/Math.max(1,defense))/50)+2;
  double mod=t*(a.hasType(type)?a.ability("adaptability","적응력")?2:1.5:1);
  if(a.status==Status.BURN&&physical&&!tag.equals("facade")&&!a.ability("guts","근성"))mod*=.5;
  if(a.status!=Status.NONE&&physical&&a.ability("guts","근성"))mod*=1.5;
  if(a.held("life-orb","생명의구슬"))mod*=1.3;
  if(a.hp*3<=a.stats[0]&&(type.equals("불꽃")&&a.ability("blaze","맹화")||type.equals("물")&&a.ability("torrent","급류")||type.equals("풀")&&a.ability("overgrow","심록")))mod*=1.5;
  if(b.ability("thick-fat","두꺼운지방")&&(type.equals("불꽃")||type.equals("얼음")))mod*=.5;
  if(b.hp==b.stats[0]&&b.ability("multiscale","멀티스케일"))mod*=.5;
  if(t>1&&b.ability("filter","필터","solid-rock","하드록"))mod*=.75;
  if(critical)mod*=1.5;
  if(s!=null){if(s.weather==Weather.RAIN)mod*=type.equals("물")?1.5:type.equals("불꽃")?.5:1;if(s.weather==Weather.SUN)mod*=type.equals("불꽃")?1.5:type.equals("물")?.5:1;
   if(a.grounded()&&(s.terrain==Terrain.ELECTRIC&&type.equals("전기")||s.terrain==Terrain.GRASS&&type.equals("풀")||s.terrain==Terrain.PSYCHIC&&type.equals("에스퍼")))mod*=1.3;
   if(b.grounded()&&s.terrain==Terrain.MISTY&&type.equals("드래곤"))mod*=.5;
   if(s.terrain==Terrain.GRASS&&b.grounded()&&m.id.equals("earthquake"))mod*=.5;
   if(!critical&&(physical?s.sides[1-who].reflect:s.sides[1-who].screen)>0)mod*=.5;}
  return new Range(ceilDamage(base*mod*.85),ceilDamage(base*mod),t);
 }
 static int priority(Side s,Action a){if(a.kind==Action.Kind.SWITCH)return 6;if(actionMove(a)){Dex.Move m=s.current().moves.get(a.index);return m.priority+(m.category.equals("X")&&s.current().ability("prankster","짓궂은마음")?1:0);}return a.kind==Action.Kind.STRUGGLE?0:-10;}
 static int speed(Side s){return s.current().effective(5)*(s.tailwind>0?2:1);}
 static boolean valid(List<Action> legal,Action a){return legal.stream().anyMatch(x->x.kind==a.kind&&x.index==a.index);}
 private static void mega(State s,int i,Action a){Side side=s.sides[i];Mon m=side.current();if(a.kind!=Action.Kind.MEGA_MOVE||m.mega==null||side.megaUsed||m.hasMega)return;Dex.Species old=m.species;m.species=m.mega;for(int j=1;j<6;j++)m.stats[j]=Math.max(1,m.stats[j]+m.species.stats[j]-old.stats[j]);m.ability=m.species.abilities.length==1?m.species.abilities[0]:"";m.hasMega=true;side.megaUsed=true;s.events.add(m.species.name+" 메가진화 (훈련 모델)");}
 public static void step(State s,Action a,Action b,Random rng){
  if(s.finished())return;if(!valid(legal(s,0),a)||!valid(legal(s,1),b))throw new IllegalArgumentException("불가능한 행동");
  Action[] acts={a,b};
  if(s.replacement()){for(int i=0;i<2;i++)if(acts[i].kind==Action.Kind.SWITCH)swap(s,i,acts[i].index);return;}
  for(Side side:s.sides){side.current().guard=false;side.current().flinch=false;}
  mega(s,0,a);mega(s,1,b);
  int p0=priority(s.sides[0],a),p1=priority(s.sides[1],b);int v0=speed(s.sides[0]),v1=speed(s.sides[1]);int first=p0!=p1?(p0>p1?0:1):v0!=v1?((s.trickRoom>0?v0<v1:v0>v1)?0:1):rng.nextInt(2);
  Mon secondActor=s.sides[1-first].current();execute(s,first,acts[first],acts[1-first],false,rng);if(s.sides[1-first].current()==secondActor)execute(s,1-first,acts[1-first],acts[first],true,rng);
  endTurn(s,rng);s.turn++;
 }
 private static void swap(State s,int who,int idx){
  Side side=s.sides[who];Mon old=side.current();if(old.ability("regenerator","재생력")&&old.alive())heal(old,old.stats[0]/3);if(old.ability("natural-cure","자연회복"))old.status=Status.NONE;old.resetSwitch();side.active=idx;side.pendingPivot=false;Mon m=side.current();m.firstTurn=true;s.events.add(m.species.name+" 교체");
  if(!m.held("heavy-duty-boots","통굽부츠")){
   if(side.rocks)hurt(m,ceilDamage(m.stats[0]*TypeChart.against("바위",m.species.types)/8));
   if(m.grounded()){if(side.spikes>0)hurt(m,Math.max(1,m.stats[0]/(side.spikes==1?8:side.spikes==2?6:4)));if(side.web)m.boost(5,-1);if(side.toxicSpikes>0){if(m.hasType("독"))side.toxicSpikes=0;else status(s,m,side.toxicSpikes==2?"toxic":"poison",new Random(0));}}
  }
  if(m.ability("intimidate","위협"))s.sides[1-who].current().boost(1,-1);
  if(m.ability("drizzle","잔비"))weather(s,Weather.RAIN);if(m.ability("drought","가뭄"))weather(s,Weather.SUN);if(m.ability("sand-stream","모래날림"))weather(s,Weather.SAND);if(m.ability("snow-warning","눈퍼뜨리기"))weather(s,Weather.SNOW);
 }
 private static void weather(State s,Weather w){s.weather=w;s.weatherTurns=5;}
 private static void terrain(State s,Terrain t){s.terrain=t;s.terrainTurns=5;}
 private static void hurt(Mon m,int n){if(n>0)m.hp=Math.max(0,m.hp-n);}
 private static void heal(Mon m,int n){if(m.alive()&&n>0)m.hp=Math.min(m.stats[0],m.hp+n);}
 private static boolean roll(Random r,int n){return n>=100||n>0&&r.nextInt(100)<n;}
 private static void status(State s,Mon m,String kind,Random rng){
  if(!m.alive())return;
  if(kind.equals("confusion")){if(m.confusion==0)m.confusion=2+rng.nextInt(3);return;}
  if(m.status!=Status.NONE||m.substitute>0)return;
  if(m.grounded()&&s.terrain==Terrain.MISTY||m.grounded()&&s.terrain==Terrain.ELECTRIC&&kind.equals("sleep"))return;
  switch(kind){case "burn":if(!m.hasType("불꽃")&&!m.ability("water-veil","수의베일"))m.status=Status.BURN;break;
   case "paralysis":if(!m.hasType("전기")&&!m.ability("limber","유연"))m.status=Status.PARALYSIS;break;
   case "sleep":if(!m.ability("insomnia","불면","vital-spirit","의기양양")){m.status=Status.SLEEP;m.sleep=1+rng.nextInt(3);}break;
   case "freeze":if(!m.hasType("얼음")&&s.weather!=Weather.SUN)m.status=Status.FREEZE;break;
   case "poison":case "toxic":if(!m.hasType("독")&&!m.hasType("강철")&&!m.ability("immunity","면역")){m.status=kind.equals("toxic")?Status.TOXIC:Status.POISON;m.toxic=0;}break;}
 }
 private static boolean able(Mon m,Random rng){
  if(m.flinch)return false;
  if(m.status==Status.SLEEP){if(--m.sleep<=0)m.status=Status.NONE;else return false;}
  if(m.status==Status.FREEZE){if(roll(rng,20))m.status=Status.NONE;else return false;}
  if(m.status==Status.PARALYSIS&&roll(rng,25))return false;
  if(m.confusion>0&&--m.confusion>0&&rng.nextInt(3)==0){hurt(m,Math.max(1,(int)(22*40.0*m.effective(1)/m.effective(2)/50)+2));return false;}
  return true;
 }
 private static void execute(State s,int who,Action a,Action other,boolean otherActed,Random rng){
  Side own=s.sides[who],opp=s.sides[1-who];Mon m=own.current(),target=opp.current();
  if(a.kind==Action.Kind.SWITCH){swap(s,who,a.index);return;}
  if(!m.alive()||!target.alive())return;
  if(a.kind==Action.Kind.PASS){if(m.recharge>0)m.recharge--;return;}
  if(!able(m,rng)){s.events.add(m.species.name+" 행동 불가");m.firstTurn=false;return;}
  if(a.kind==Action.Kind.STRUGGLE){int damage=Math.max(1,(int)(22*50.0*m.effective(1)/target.effective(2)/50)+2);hurt(target,damage);hurt(m,Math.max(1,m.stats[0]/4));m.firstTurn=false;return;}
  if(!actionMove(a)||m.pp[a.index]<=0)return;
  Dex.Move move=m.moves.get(a.index);MoveRule rule=move.rule;String tag=tag(move);
  boolean first=m.firstTurn;m.firstTurn=false;
  m.pp[a.index]--;if(m.choiceItem())m.choice=a.index;m.lastMove=a.index;
  if(!tag.equals("protect"))m.protectChain=0;
  if((tag.equals("fakeout")||tag.equals("first-only"))&&!first){s.events.add(move.name+" 조건 불충족");return;}
  if((tag.equals("sucker")||move.effect.equals("conditional"))&&(otherActed||!actionMove(other)||other.index>=target.moves.size()||target.moves.get(other.index).category.equals("X"))){s.events.add(move.name+" 조건 실패");return;}
  int acc=move.accuracy==0?100:move.accuracy;if(move.id.equals("thunder")||move.id.equals("hurricane")){if(s.weather==Weather.RAIN)acc=100;else if(s.weather==Weather.SUN)acc=50;}
  acc=(int)(acc*accuracyStage(m.stages[6]-target.stages[7]));
  if(move.id.equals("aerial-ace")||move.id.equals("aura-sphere")||move.id.equals("shadow-punch")||move.id.equals("smart-strike"))acc=100;
  if(!roll(rng,acc)){s.events.add(move.name+" 빗나감");if(tag.equals("crash"))hurt(m,m.stats[0]/2);return;}
  boolean hostile=!move.category.equals("X")||rule==null||(!rule.self&&(!rule.ailment.equals("none")||rule.stages[1]!=0||rule.stages[2]!=0||rule.stages[3]!=0||rule.stages[4]!=0||rule.stages[5]!=0||rule.stages[6]!=0||rule.stages[7]!=0))||Arrays.asList("force-switch","yawn","taunt","encore","leech-seed").contains(tag);
  if(hostile&&target.guard){s.events.add(move.name+" 방어에 막힘");return;}
  if(hostile&&priority(own,a)>0&&target.grounded()&&s.terrain==Terrain.PSYCHIC){s.events.add("사이코필드 선제기 차단");return;}
  if(hostile&&move.category.equals("X")&&target.hasType("악")&&m.ability("prankster","짓궂은마음"))return;
  if(hostile&&move.category.equals("X")&&target.substitute>0)return;
  if(tag.equals("break-screens")){opp.reflect=opp.screen=0;}
  int dealt=0;
  if(!move.category.equals("X")){Range normal=damage(s,who,m,target,move,false);if(normal.max==0){s.events.add(move.name+" 무효");if(move.type.equals("물")&&target.ability("water-absorb","저수")||move.type.equals("전기")&&target.ability("volt-absorb","축전"))heal(target,target.stats[0]/4);return;}
   int hits=rule==null?1:rule.minHits==rule.maxHits?rule.minHits:rule.minHits+rng.nextInt(rule.maxHits-rule.minHits+1);
   for(int h=0;h<hits&&target.alive();h++){
    boolean critical=tag.equals("always-crit")||rng.nextInt(rule!=null&&rule.crit>0?8:24)==0;
    Range r=critical?damage(s,who,m,target,move,true):normal;
    int damage=r.min+rng.nextInt(Math.max(1,r.max-r.min+1));
    if(target.substitute>0){int x=Math.min(damage,target.substitute);target.substitute-=x;dealt+=x;continue;}
    if(damage>=target.hp&&target.hp==target.stats[0]&&(target.ability("sturdy","옹골참")||target.held("focus-sash","기합의띠"))){damage=target.hp-1;if(target.held("focus-sash","기합의띠"))target.itemConsumed=true;}
    int x=Math.min(target.hp,damage);hurt(target,x);dealt+=x;
   }
   s.events.add(m.species.name+" / "+move.name+" → "+dealt+" 피해 ("+hits+"회 후보)");
   if(m.held("life-orb","생명의구슬")&&dealt>0)hurt(m,m.stats[0]/10);
   if(target.held("air-balloon","풍선")&&dealt>0)target.itemConsumed=true;
  }
  if(rule==null){legacy(s,m,target,move,rng);return;}
  if(rule.drain>0&&dealt>0)heal(m,dealt*rule.drain/100);if(rule.drain<0&&dealt>0)hurt(m,Math.max(1,dealt*(-rule.drain)/100));
  if(rule.healing>0&&!tag.equals("weather-heal"))heal(m,m.stats[0]*rule.healing/100);
  if(roll(rng,rule.statChance))for(int j=1;j<8;j++)if(rule.stages[j]!=0)(rule.self?m:target).boost(j,rule.stages[j]);
  if(!rule.ailment.equals("none")&&roll(rng,rule.ailmentChance)&&(move.category.equals("X")||dealt>0)){
   if(!(move.id.equals("thunder-wave")&&TypeChart.against("전기",target.species.types)==0))status(s,target,rule.ailment,rng);}
  if(!otherActed&&dealt>0&&roll(rng,rule.flinch)&&!target.ability("inner-focus","정신력"))target.flinch=true;
  switch(tag){
   case "protect":if(roll(rng,(int)(100/Math.pow(3,m.protectChain)))){m.guard=true;m.protectChain++;}else m.protectChain=0;break;
   case "weather-rain":weather(s,Weather.RAIN);break;case "weather-sun":weather(s,Weather.SUN);break;case "weather-sand":weather(s,Weather.SAND);break;case "weather-snow":weather(s,Weather.SNOW);break;
   case "terrain-electric":terrain(s,Terrain.ELECTRIC);break;case "terrain-grass":terrain(s,Terrain.GRASS);break;case "terrain-misty":terrain(s,Terrain.MISTY);break;case "terrain-psychic":terrain(s,Terrain.PSYCHIC);break;
   case "aurora-veil":if(s.weather==Weather.SNOW){own.reflect=5;own.screen=5;}break;case "reflect":own.reflect=5;break;case "screen":own.screen=5;break;case "tailwind":own.tailwind=4;break;case "trick-room":s.trickRoom=s.trickRoom>0?0:5;break;
   case "rocks":opp.rocks=true;break;case "spikes":opp.spikes=Math.min(3,opp.spikes+1);break;case "toxic-spikes":opp.toxicSpikes=Math.min(2,opp.toxicSpikes+1);break;case "web":opp.web=true;break;
   case "clear-hazards":own.clearHazards();break;case "defog":own.clearHazards();opp.clearHazards();opp.reflect=opp.screen=0;break;
   case "haze":Arrays.fill(m.stages,0);Arrays.fill(target.stages,0);break;case "clear-smog":Arrays.fill(target.stages,0);break;
   case "pivot":if(own.hasBench()&&m.alive())own.pendingPivot=true;break;
   case "force-switch":if(opp.hasBench()&&target.alive()){List<Integer> bench=new ArrayList<>();for(int i=0;i<opp.mons.size();i++)if(i!=opp.active&&opp.mons.get(i).alive())bench.add(i);swap(s,1-who,bench.get(rng.nextInt(bench.size())));}break;
   case "rest":if(m.alive()){m.hp=m.stats[0];m.status=Status.SLEEP;m.sleep=3;}break;
   case "weather-heal":heal(m,(int)(m.stats[0]*(s.weather==Weather.SUN?2.0/3:s.weather==Weather.NONE?.5:.25)));break;
   case "leech-seed":if(!target.hasType("풀"))target.seeded=true;break;
   case "self-ko":m.hp=0;break;case "maxhp-recoil":hurt(m,m.stats[0]/2);break;
   case "recharge":m.recharge=1;break;
   case "knock-off":if(!target.hasMega)target.itemConsumed=true;break;
   case "clear-terrain":s.terrain=Terrain.NONE;s.terrainTurns=0;break;
   case "yawn":if(target.status==Status.NONE)target.yawn=2;break;
   case "taunt":target.taunt=3;break;
   case "encore":if(target.lastMove>=0)target.encore=3;break;
   case "substitute":if(m.substitute==0&&m.hp>m.stats[0]/4){m.substitute=Math.max(1,m.stats[0]/4);hurt(m,m.substitute);}break;
   case "wish":own.wish=2;break;
   case "aqua-ring":m.aquaRing=true;break;
   case "belly-drum":if(m.hp>m.stats[0]/2){hurt(m,m.stats[0]/2);m.stages[1]=6;}break;
   case "pain-split":int average=(m.hp+target.hp)/2;m.hp=Math.min(m.stats[0],average);target.hp=Math.min(target.stats[0],average);break;
   case "psych-up":System.arraycopy(target.stages,0,m.stages,0,8);break;
   case "strength-sap":heal(m,target.effective(1));target.boost(1,-1);break;
   case "topsy-turvy":for(int j=1;j<8;j++)target.stages[j]=-target.stages[j];break;
   case "memento":m.hp=0;break;
  }
  if(!target.alive())s.events.add(target.species.name+" 기절");
 }
 private static void legacy(State s,Mon m,Mon target,Dex.Move move,Random rng){switch(move.effect){case "heal":heal(m,m.stats[0]/2);break;case "dance":m.boost(1,1);m.boost(5,1);break;case "atk+2":m.boost(1,2);break;case "spa+2":m.boost(3,2);break;case "spa-1":m.boost(3,-1);break;case "spa-2":m.boost(3,-2);break;case "defs-1":m.boost(2,-1);m.boost(4,-1);break;case "burn":status(s,target,"burn",rng);break;case "paralysis":if(TypeChart.against("전기",target.species.types)>0)status(s,target,"paralysis",rng);break;}}
 private static void endTurn(State s,Random rng){
  for(int i=0;i<2;i++){Side side=s.sides[i];Mon m=side.current();Mon opp=s.sides[1-i].current();if(m.alive()){
   if(m.status==Status.BURN)hurt(m,Math.max(1,m.stats[0]/16));
   if(m.status==Status.POISON)hurt(m,Math.max(1,m.stats[0]/8));
   if(m.status==Status.TOXIC)hurt(m,Math.max(1,m.stats[0]*Math.min(15,++m.toxic)/16));
   if(s.weather==Weather.SAND&&!m.hasType("바위")&&!m.hasType("땅")&&!m.hasType("강철"))hurt(m,Math.max(1,m.stats[0]/16));
   if(m.seeded){int x=Math.min(m.hp,Math.max(1,m.stats[0]/8));hurt(m,x);heal(opp,x);}
   if(m.aquaRing)heal(m,Math.max(1,m.stats[0]/16));if(m.held("leftovers","먹다남은음식"))heal(m,Math.max(1,m.stats[0]/16));
   if(m.held("sitrus-berry","자뭉열매")&&m.hp*2<=m.stats[0]&&m.alive()){heal(m,m.stats[0]/4);m.itemConsumed=true;}
   if(s.terrain==Terrain.GRASS&&m.grounded())heal(m,Math.max(1,m.stats[0]/16));
   if(m.yawn>0&&--m.yawn==0)status(s,m,"sleep",rng);
   if(m.taunt>0)m.taunt--;if(m.encore>0)m.encore--;
   if(side.wish>0&&--side.wish==0)heal(m,m.stats[0]/2);
  }if(side.reflect>0)side.reflect--;if(side.screen>0)side.screen--;if(side.tailwind>0)side.tailwind--;}
  if(s.weatherTurns>0&&--s.weatherTurns==0)s.weather=Weather.NONE;if(s.terrainTurns>0&&--s.terrainTurns==0)s.terrain=Terrain.NONE;if(s.trickRoom>0)s.trickRoom--;
 }
 public static double value(State s,int side){if(s.finished())return s.sides[side].alive()?1000:s.sides[1-side].alive()?-1000:0;return sideValue(s.sides[side])-sideValue(s.sides[1-side]);}
 private static double sideValue(Side s){double v=0;for(Mon m:s.mons)if(m.alive())v+=35+65.0*m.hp/m.stats[0]-(m.status==Status.NONE?0:m.status==Status.SLEEP||m.status==Status.FREEZE?18:9)+m.moves.stream().filter(Battle::supported).count();Mon cur=s.current();if(cur.alive())v+=5*(cur.stages[1]+cur.stages[3]+cur.stages[5])+2*(cur.stages[2]+cur.stages[4])+cur.substitute*15.0/cur.stats[0];v+=s.reflect+s.screen+s.tailwind*2;v-=s.rocks?5:0;v-=s.spikes*3+s.toxicSpikes*3+(s.web?4:0);return v;}
}
