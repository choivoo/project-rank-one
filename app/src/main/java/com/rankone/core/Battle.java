package com.rankone.core;
import java.util.*;
/**
 * Independent tactical training simulator for singles (one active Pokémon per side).
 * Every Champions candidate move has an explicit handler. Doubles-only effects (ally support,
 * redirection, ally switching) follow the singles rule: they fail or have no effect.
 * Never claims official patch fidelity.
 */
public final class Battle {
 public enum Status { NONE,BURN,PARALYSIS,POISON,TOXIC,SLEEP,FREEZE }
 public enum Weather { NONE,RAIN,SUN,SAND,SNOW }
 public enum Terrain { NONE,ELECTRIC,GRASS,PSYCHIC,MISTY }
 static final String FLYING="비행",GROUND="땅",GHOST="고스트",FIRE="불꽃",WATER="물",ELECTRIC="전기",ICE="얼음",STEEL="강철",POISON="독",GRASS="풀",ROCK="바위",PSYCHIC="에스퍼",DARK="악",FIGHTING="격투",DRAGON="드래곤",NORMAL="노말",FAIRY="페어리";

 public static final class Mon implements Cloneable {
  public Dex.Species species;public final Dex.Species original;public Dex.Species mega;
  public List<Dex.Move> moves;public int[] stats,pp,stages=new int[8];public int hp;
  public Status status=Status.NONE;public String ability="",item="";
  /** "M", "F", "N" (genderless) or "" (not entered: resolved from the species gender ratio). */
  public String gender="";
  public String[] types;
  String baseAbility="";public int[] baseStats;List<Dex.Move> savedMoves;int[] savedPp;double weightOverride;
  public int sleep,toxic,confusion,recharge,protectChain,taunt,encore,lastMove=-1,choice=-1,substitute,yawn;
  public boolean flinch,guard,seeded,aquaRing,firstTurn=true,itemConsumed=false,hasMega=false;
  // Multi-turn, volatile and per-turn state.
  public Dex.Move lockMove;public String lockKind="",semi="";public int lockTurns;
  public int trapTurns,disableTurns,throatChop,healBlock,syrup,perish,lockOn,stockpile,stockDef,stockSpd,magnetRise,timesHit,usedMask,hitIndex,beatUpPower;
  public String disabledMove="",lastMoveId="",addedType="",protectKind="",consumedItem="";
  public boolean blocked,jawLocked,noRetreat,ingrain,smackedDown,saltCure,destinyBond,enduring,focusEnergy,charged,attract,cursed,torment,imprison,abilitySuppressed,ateBerry,lastFailed,glaiveRush,electrified,focusing,beakBlast,octolock,transformed,fickle;
  public boolean afterTarget,damagedThisTurn,boostedThisTurn,loweredThisTurn;public int physTaken,specTaken,lastTaken;
  boolean fieldGravity,fieldMagicRoom;
  public Mon(Dex.Species s,List<Dex.Move> moves,int[] stats){if(s==null||stats.length!=6||Arrays.stream(stats).anyMatch(x->x<1))throw new IllegalArgumentException("능력치/포켓몬");species=original=s;this.moves=new ArrayList<>(moves.subList(0,Math.min(4,moves.size())));this.stats=stats.clone();baseStats=stats.clone();types=s.types.clone();hp=stats[0];pp=new int[this.moves.size()];for(int i=0;i<pp.length;i++)pp[i]=this.moves.get(i).pp;gender=s.genderRate<0?"N":s.genderRate==0?"M":s.genderRate==8?"F":"";}
  public Mon configure(String ability,String item){this.ability=ability==null?"":ability;baseAbility=this.ability;this.item=item==null?"":item;return this;}
  public Mon configureGender(String g){if(!Arrays.asList("M","F","N","").contains(g))throw new IllegalArgumentException("성별");gender=g;return this;}
  public Mon configureMega(Dex dex,Dex.Species form){if(!dex.megaOptions(original).stream().anyMatch(x->x.id.equals(form.id)))throw new IllegalArgumentException("메가 후보 불일치");mega=form;return this;}
  public Mon copy(){try{Mon m=(Mon)super.clone();m.moves=new ArrayList<>(moves);m.stats=stats.clone();m.pp=pp.clone();m.stages=stages.clone();m.types=types.clone();m.baseStats=baseStats.clone();if(savedMoves!=null){m.savedMoves=new ArrayList<>(savedMoves);m.savedPp=savedPp.clone();}return m;}catch(CloneNotSupportedException e){throw new AssertionError(e);}}
  public static Mon sample(Dex d,Dex.Species s){int[] a=new int[6];for(int i=0;i<6;i++)a[i]=i==0?s.stats[i]+75:s.stats[i]+20;return new Mon(s,d.knownMoves(s),a);}
  public boolean alive(){return hp>0;}
  public int effective(int i){double f=stage(stages[i]);if(i==5&&status==Status.PARALYSIS)f*=.5;if(i==5&&held("choice-scarf","구애스카프"))f*=1.5;return Math.max(1,(int)(stats[i]*f));}
  boolean ability(String... a){if(abilitySuppressed)return false;for(String x:a)if(norm(x).equals(norm(ability)))return true;return false;}
  public boolean holding(){return !item.isEmpty()&&!itemConsumed;}
  boolean held(String... a){if(itemConsumed||fieldMagicRoom)return false;for(String x:a)if(norm(x).equals(norm(item)))return true;return false;}
  boolean hasType(String t){return Arrays.asList(types).contains(t);}
  boolean grounded(){if(fieldGravity||ingrain||smackedDown)return true;return !hasType(FLYING)&&!ability("levitate","부유")&&!held("air-balloon","풍선")&&magnetRise<=0;}
  double weight(){double w=weightOverride>0?weightOverride:species.weight;if(ability("heavy-metal","헤비메탈"))w*=2;if(ability("light-metal","라이트메탈"))w/=2;if(held("float-stone","가벼운돌"))w/=2;return Math.max(.1,w);}
  /** Applies a stage change, honoring Simple/Contrary; returns the change actually made. */
  int boost(int i,int n){if(i<=0||i>=8||n==0)return 0;if(ability("simple","단순"))n*=2;if(ability("contrary","심술꾸러기"))n=-n;int old=stages[i];stages[i]=Math.max(-6,Math.min(6,old+n));int d=stages[i]-old;if(d>0)boostedThisTurn=true;if(d<0)loweredThisTurn=true;return d;}
  boolean choiceItem(){return held("choice-scarf","구애스카프","choice-band","구애머리띠","choice-specs","구애안경");}
  void clearLock(){lockMove=null;lockKind="";semi="";lockTurns=0;}
  void resetSwitch(){Arrays.fill(stages,0);choice=-1;lastMove=-1;confusion=0;taunt=0;encore=0;protectChain=0;guard=false;seeded=false;aquaRing=false;substitute=0;firstTurn=true;toxic=0;recharge=0;yawn=0;
   clearLock();trapTurns=disableTurns=throatChop=healBlock=syrup=perish=lockOn=stockpile=stockDef=stockSpd=magnetRise=0;disabledMove="";lastMoveId="";addedType="";protectKind="";
   blocked=jawLocked=noRetreat=ingrain=smackedDown=saltCure=destinyBond=enduring=focusEnergy=charged=attract=cursed=torment=imprison=abilitySuppressed=glaiveRush=electrified=focusing=beakBlast=octolock=false;usedMask=0;lastFailed=false;
   if(transformed){moves=savedMoves;pp=savedPp;savedMoves=null;savedPp=null;transformed=false;weightOverride=0;}
   stats=baseStats.clone();types=species.types.clone();ability=baseAbility;}
 }
 public static final class Side implements Cloneable {
  public List<Mon> mons;public int active=0,spikes,toxicSpikes,reflect,screen,tailwind,wish,safeguard,futureTurns,shedSub;public boolean rocks,web,pendingPivot,megaUsed,healingWish,quickGuard,wideGuard;
  public String passMode="";Mon futureUser;Dex.Move futureMove;
  public Side(List<Mon> mons){if(mons.isEmpty())throw new IllegalArgumentException("파티 없음");this.mons=new ArrayList<>(mons);}
  public Mon current(){return mons.get(active);}
  public boolean alive(){return mons.stream().anyMatch(Mon::alive);}
  public boolean hasBench(){for(int i=0;i<mons.size();i++)if(i!=active&&mons.get(i).alive())return true;return false;}
  int fainted(){int n=0;for(Mon m:mons)if(!m.alive())n++;return n;}
  Side copy(){try{Side s=(Side)super.clone();s.mons=new ArrayList<>();for(Mon m:mons)s.mons.add(m.copy());if(futureUser!=null)s.futureUser=futureUser.copy();return s;}catch(CloneNotSupportedException e){throw new AssertionError(e);}}
  void clearHazards(){spikes=toxicSpikes=0;rocks=web=false;}
 }
 public static final class State {
  public final Side[] sides;public int turn=1,weatherTurns,terrainTurns,trickRoom,gravity,magicRoom,wonderRoom,fairyLock;public Weather weather=Weather.NONE;public Terrain terrain=Terrain.NONE;public final List<String> events=new ArrayList<>();
  public Dex.Move lastMoveUsed;
  public State(Side a,Side b){sides=new Side[]{a,b};}
  public State copy(){State s=new State(sides[0].copy(),sides[1].copy());s.turn=turn;s.weather=weather;s.weatherTurns=weatherTurns;s.terrain=terrain;s.terrainTurns=terrainTurns;s.trickRoom=trickRoom;s.gravity=gravity;s.magicRoom=magicRoom;s.wonderRoom=wonderRoom;s.fairyLock=fairyLock;s.lastMoveUsed=lastMoveUsed;return s;}
  public boolean finished(){return !sides[0].alive()||!sides[1].alive();}
  public boolean replacement(){return !sides[0].current().alive()&&sides[0].alive()||!sides[1].current().alive()&&sides[1].alive()||sides[0].pendingPivot||sides[1].pendingPivot;}
  public String result(){return sides[0].alive()?(sides[1].alive()?"진행 중":"승리"):(sides[1].alive()?"패배":"무승부");}
 }
 public static final class Action {
  public enum Kind { MOVE,MEGA_MOVE,SWITCH,STRUGGLE,PASS,LOCKED }
  public final Kind kind;public final int index;
  public Action(Kind k,int i){kind=k;index=i;}
  public String label(Side s){Mon c=s.current();return kind==Kind.MOVE?c.moves.get(index).name:kind==Kind.MEGA_MOVE?"메가진화 + "+c.moves.get(index).name:kind==Kind.SWITCH?s.mons.get(index).species.name+" 교체":kind==Kind.STRUGGLE?"기술 소진 공격":kind==Kind.LOCKED?(c.lockMove==null?"계속":c.lockMove.name+" (계속)"):"대기";}
  public String toString(){return kind+":"+index;}
 }

 // ---------------------------------------------------------------- move metadata helpers
 static final Set<String> CHARGE=set("solar-beam solar-blade sky-attack meteor-beam electro-shot fly dig dive bounce phantom-force");
 static final Set<String> RAMPAGE=set("thrash outrage petal-dance raging-fury");
 static final Set<String> CRASH=set("high-jump-kick axe-kick supercell-slam jump-kick");
 static final Set<String> OHKO=set("guillotine horn-drill fissure sheer-cold");
 static final Set<String> PARTIAL=set("bind wrap fire-spin whirlpool sand-tomb infestation magma-storm snap-trap thunder-cage");
 static final Set<String> NO_SLEEP_TALK=set("sleep-talk copycat focus-punch beak-blast uproar assist metronome mirror-move mimic sketch me-first belch shell-trap bide chatter");
 static final Set<String> NO_COPYCAT=set("assist baneful-bunker beak-blast behemoth-bash behemoth-blade bestow celebrate chatter circle-throw copycat counter covet destiny-bond detect dragon-tail dynamax-cannon endure feint focus-punch follow-me helping-hand hold-hands kings-shield mat-block me-first metronome mimic mirror-coat mirror-move protect rage-powder roar shell-trap sketch sleep-talk snatch spiky-shield spotlight struggle switcheroo thief transform trick whirlwind baneful-bunker obstruct silk-trap burning-bulwark");
 static final Set<String> NO_INSTRUCT=set("assist beak-blast belch bide celebrate copycat dynamax-cannon focus-punch ice-ball instruct kings-shield me-first metronome mimic mirror-move outrage petal-dance rollout shell-trap sketch sleep-talk thrash transform uproar raging-fury solar-beam solar-blade sky-attack meteor-beam electro-shot fly dig dive bounce phantom-force");
 static final Set<String> FIXED_ABILITY=set("multitype stance-change schooling comatose shields-down disguise rks-system battle-bond power-construct ice-face gulp-missile as-one zero-to-hero commander tera-shift 멀티타입 배틀스위치 어군 절대안깸 리밋실드 탈 AR시스템 유대변화 스웜체인지 아이스페이스 그대로꿀꺽미사일 혼연일체 마이티체인지 사령탑 테라체인지");
 static final Set<String> NO_COPY_ABILITY=set("trace receiver power-of-alchemy illusion imposter flower-gift forecast zen-mode hunger-switch wonder-guard protosynthesis quark-drive 트레이스 리시버 과학의힘 일루전 괴짜 플라워기프트 기분파 달마모드 꼬르륵스위치 불가사의부적 고대활성 쿼크차지");
 static final Set<String> HIT_FLY=set("gust twister thunder hurricane sky-uppercut smack-down thousand-arrows"),HIT_DIG=set("earthquake magnitude fissure"),HIT_DIVE=set("surf whirlpool");
 static final Set<String> SINGLES_FAIL=set("ally-switch helping-hand follow-me rage-powder coaching aromatic-mist decorate dragon-cheer quash");
 static final List<String> LEGACY_FOE=Arrays.asList("force-switch","yawn","taunt","encore","leech-seed");
 private static final java.util.concurrent.ConcurrentHashMap<String,String> NORM=new java.util.concurrent.ConcurrentHashMap<>();
 /** Cached Dex.normalize: ability/item checks run inside the search loop. */
 static String norm(String x){String v=NORM.get(x);if(v==null){v=Dex.normalize(x);if(NORM.size()<20000)NORM.put(x,v);}return v;}
 private static Set<String> set(String s){return new HashSet<>(Arrays.asList(s.split(" ")));}
 private static double stage(int v){return v>=0?(2.0+v)/2:2.0/(2-v);}
 private static double accuracyStage(int v){v=Math.max(-6,Math.min(6,v));return v>=0?(3.0+v)/3:3.0/(3-v);}
 private static int ceilDamage(double d){return Math.max(1,(int)Math.floor(d));}
 private static String tag(Dex.Move m){return m.rule==null?"legacy":m.rule.tag;}
 static boolean flag(Dex.Move m,String f){return m.rule!=null&&m.rule.has(f);}
 static boolean status(Dex.Move m){return m.category.equals("X");}
 static boolean contact(Dex.Move m,Mon user,Mon target){return m.id.equals("shell-side-arm")?physicalSideArm(user,target):flag(m,"contact");}
 static boolean actionMove(Action a){return a.kind==Action.Kind.MOVE||a.kind==Action.Kind.MEGA_MOVE;}
 static boolean isBerry(String item){String n=norm(item);return n.endsWith("berry")||item.endsWith("열매");}
 public static boolean supported(Dex.Move m){return m.rule!=null?m.rule.modeled():!m.effect.equals("unsupported")&&(m.power>0||Arrays.asList("heal","dance","atk+2","spa+2","burn","paralysis").contains(m.effect));}
 static Dex.Move actionMoveOf(Side s,Action a){Mon c=s.current();if(a.kind==Action.Kind.LOCKED)return c.lockMove;if(actionMove(a)&&a.index<c.moves.size())return c.moves.get(a.index);return null;}

 // ---------------------------------------------------------------- legality
 static boolean trapped(State s,int who){
  Side side=s==null?null:s.sides[who];if(side==null)return false;Mon m=side.current(),o=s.sides[1-who].current();
  if(m.hasType(GHOST)||m.held("shed-shell","탈출버튼"))return false;
  if(m.trapTurns>0||m.blocked||m.jawLocked||m.noRetreat||m.ingrain||m.octolock||s.fairyLock>0)return true;
  if(o.alive()&&(o.ability("shadow-tag","그림자밟기")&&!m.ability("shadow-tag","그림자밟기")||o.ability("arena-trap","개미지옥")&&m.grounded()||o.ability("magnet-pull","자력")&&m.hasType(STEEL)))return true;
  return false;
 }
 static String usable(State s,int who,Mon m,int i){
  Dex.Move mv=m.moves.get(i);String id=mv.id;
  if(m.pp[i]<=0)return "PP 없음";if(!supported(mv))return "미지원";
  if(m.choice>=0&&i!=m.choice)return "구애 고정";if(m.encore>0&&i!=m.lastMove)return "앵콜";
  if(m.taunt>0&&status(mv))return "도발";if(m.disableTurns>0&&id.equals(m.disabledMove))return "사슬묶기";
  if(m.torment&&id.equals(m.lastMoveId))return "트집";if(m.throatChop>0&&flag(mv,"sound"))return "지옥찌르기";
  if(m.healBlock>0&&flag(mv,"heal"))return "회복봉인";if(s!=null&&s.gravity>0&&flag(mv,"gravity"))return "중력";
  if(s!=null){Mon o=s.sides[1-who].current();if(o.alive()&&o.imprison)for(Dex.Move x:o.moves)if(x.id.equals(id))return "봉인";}
  if(id.equals("belch")&&!m.ateBerry)return "열매 미섭취";
  if(id.equals("stuff-cheeks")&&!(m.holding()&&isBerry(m.item)))return "열매 없음";
  if(id.equals("last-resort")&&!lastResortReady(m,i))return "다른 기술 미사용";
  if(id.equals("gigaton-hammer")&&id.equals(m.lastMoveId))return "연속 사용 불가";
  return null;
 }
 static boolean lastResortReady(Mon m,int self){if(m.moves.size()<2)return false;for(int j=0;j<m.moves.size();j++)if(j!=self&&(m.usedMask&(1<<j))==0)return false;return true;}
 public static List<Action> legal(Side s){return legal(null,s,0);}
 private static List<Action> legal(State st,Side s,int who){
  List<Action> a=new ArrayList<>();Mon cur=s.current();boolean canSwitch=true;
  if(cur.alive()&&!s.pendingPivot){
   if(cur.recharge>0)return Collections.singletonList(new Action(Action.Kind.PASS,0));
   if(cur.lockMove!=null)return Collections.singletonList(new Action(Action.Kind.LOCKED,0));
   for(int i=0;i<cur.moves.size();i++)if(usable(st,who,cur,i)==null){a.add(new Action(Action.Kind.MOVE,i));if(!s.megaUsed&&cur.mega!=null&&!cur.hasMega)a.add(new Action(Action.Kind.MEGA_MOVE,i));}
   if(a.isEmpty()&&!cur.moves.isEmpty()&&cur.moves.stream().allMatch(Battle::supported))a.add(new Action(Action.Kind.STRUGGLE,0));
   canSwitch=!trapped(st,who);
  }
  if(canSwitch)for(int i=0;i<s.mons.size();i++)if(i!=s.active&&s.mons.get(i).alive())a.add(new Action(Action.Kind.SWITCH,i));
  if(a.isEmpty())a.add(new Action(Action.Kind.PASS,0));return a;
 }
 public static List<Action> legal(State s,int who){
  Side side=s.sides[who];
  if(s.replacement()){if(side.current().alive()&&!side.pendingPivot||!side.alive())return Collections.singletonList(new Action(Action.Kind.PASS,0));List<Action> a=new ArrayList<>();for(int i=0;i<side.mons.size();i++)if(i!=side.active&&side.mons.get(i).alive())a.add(new Action(Action.Kind.SWITCH,i));if(a.isEmpty())a.add(new Action(Action.Kind.PASS,0));return a;}
  return legal(s,side,who);
 }

 // ---------------------------------------------------------------- damage
 public static final class Range {public final int min,max;public final double multiplier;Range(int a,int b,double t){min=a;max=b;multiplier=t;}}
 public static Range damage(Mon a,Mon b,Dex.Move m){return damage(null,0,a,b,m,false);}
 static boolean physicalSideArm(Mon a,Mon b){return a.effective(1)*1.0/b.effective(2)>a.effective(3)*1.0/b.effective(4);}
 static String moveType(State s,Mon a,Dex.Move m){
  String type=m.type;String tag=tag(m);
  if(tag.equals("weather-ball")&&s!=null&&s.weather!=Weather.NONE)type=s.weather==Weather.SUN?FIRE:s.weather==Weather.RAIN?WATER:s.weather==Weather.SAND?ROCK:ICE;
  if(m.id.equals("terrain-pulse")&&s!=null&&a.grounded()&&s.terrain!=Terrain.NONE)type=s.terrain==Terrain.ELECTRIC?ELECTRIC:s.terrain==Terrain.GRASS?GRASS:s.terrain==Terrain.PSYCHIC?PSYCHIC:FAIRY;
  if(m.id.equals("raging-bull")){String e=a.species.en.toLowerCase(Locale.ROOT);type=e.contains("combat")?FIGHTING:e.contains("blaze")?FIRE:e.contains("aqua")?WATER:NORMAL;}
  if(a.electrified)type=ELECTRIC;
  return type;
 }
 static double effectiveness(Mon b,String type,Dex.Move m){
  double t=TypeChart.against(type,b.types);
  if(type.equals(GROUND)&&b.grounded()&&b.hasType(FLYING)){t=1;for(String x:b.types)if(!x.equals(FLYING))t*=TypeChart.against(type,x);}
  if(m.id.equals("flying-press"))t*=TypeChart.against(FLYING,b.types);
  if(tag(m).equals("freeze-dry")&&b.hasType(WATER))t*=4;
  return t;
 }
 static int weightPower(double w){return w<10?20:w<25?40:w<50?60:w<100?80:w<200?100:120;}
 static int flingPower(Mon a){String n=norm(a.item);switch(n){case "ironball":return 130;case "hardstone":case "rarebone":return 100;case "assaultvest":case "heavydutyboots":case "poisonbarb":return 70;case "rockyhelmet":case "kingsrock":return 60;case "blackbelt":case "blacksludge":case "quickclaw":case "sharpbeak":return 50;
  case "choiceband":case "choicescarf":case "choicespecs":case "focussash":case "leftovers":case "airballoon":case "whiteherb":case "mentalherb":case "powerherb":case "shedshell":case "lifeorb2":return 10;case "lifeorb":case "flameorb":case "toxicorb":case "lightball":case "razorfang":return 30;}
  return isBerry(a.item)?10:30;}
 static int basePower(State s,int who,Mon a,Mon b,Dex.Move m){
  int p=m.power;String id=m.id;
  switch(id){
   case "low-kick":case "grass-knot":return weightPower(b.weight());
   case "heavy-slam":case "heat-crash":{double r=a.weight()/b.weight();return r>=5?120:r>=4?100:r>=3?80:r>=2?60:40;}
   case "gyro-ball":return Math.max(1,Math.min(150,25*b.effective(5)/Math.max(1,a.effective(5))+1));
   case "electro-ball":{double r=a.effective(5)*1.0/Math.max(1,b.effective(5));return r>=4?150:r>=3?120:r>=2?80:r>=1?60:40;}
   case "flail":case "reversal":{int x=48*a.hp/a.stats[0];return x<=1?200:x<=4?150:x<=9?100:x<=16?80:x<=32?40:20;}
   case "eruption":case "water-spout":case "dragon-energy":return Math.max(1,150*a.hp/a.stats[0]);
   case "crush-grip":return Math.max(1,120*b.hp/b.stats[0]);
   case "hard-press":return Math.max(1,100*b.hp/b.stats[0]);
   case "stored-power":case "power-trip":{int n=0;for(int j=1;j<8;j++)n+=Math.max(0,a.stages[j]);return 20+20*n;}
   case "spit-up":return 100*Math.max(1,a.stockpile);
   case "rage-fist":return Math.min(350,50+50*a.timesHit);
   case "last-respects":return s==null?50:Math.min(5050,50+50*s.sides[who].fainted());
   case "triple-axel":return 20*Math.max(1,a.hitIndex);
   case "beat-up":return a.beatUpPower>0?a.beatUpPower:5+a.original.stats[1]/10;
   case "fling":return flingPower(a);
   case "terrain-pulse":return s!=null&&a.grounded()&&s.terrain!=Terrain.NONE?100:p;
  }
  return p;
 }
 public static Range damage(State s,int who,Mon a,Mon b,Dex.Move m,boolean critical){
  String type=moveType(s,a,m);int power=basePower(s,who,a,b,m);String tag=tag(m);String id=m.id;
  if(tag.equals("weather-ball")&&s!=null&&s.weather!=Weather.NONE)power=100;
  double t=effectiveness(b,type,m);
  if(type.equals(GROUND)&&!b.grounded()&&!id.equals("thousand-arrows"))t=0;
  if(type.equals(ELECTRIC)&&b.ability("volt-absorb","축전","lightning-rod","피뢰침","motor-drive","전기엔진"))t=0;
  if(type.equals(WATER)&&b.ability("water-absorb","저수","storm-drain","마중물","dry-skin","건조피부"))t=0;
  if(type.equals(FIRE)&&b.ability("flash-fire","타오르는불꽃","well-baked-body","노릇노릇바디"))t=0;
  if(type.equals(GRASS)&&b.ability("sap-sipper","초식"))t=0;
  if(flag(m,"sound")&&b.ability("soundproof","방음"))t=0;
  if(flag(m,"ballistics")&&b.ability("bulletproof","방탄"))t=0;
  if(t==0)return new Range(0,0,t);
  if(tag.equals("fixed-level"))return new Range(50,50,t);
  if(tag.equals("half-hp"))return new Range(Math.max(1,b.hp/2),Math.max(1,b.hp/2),t);
  if(power<=0||status(m))return new Range(0,0,t);
  boolean physical=id.equals("shell-side-arm")?physicalSideArm(a,b):m.category.equals("P");int oi=physical?1:3,di=physical||tag.equals("psyshock")?2:4;
  boolean wonder=s!=null&&s.wonderRoom>0;int rawDef=wonder?(di==2?4:2):di;
  int offense=tag.equals("body-press")?a.effective(2):tag.equals("foul-play")?b.effective(1):a.effective(oi);
  boolean ignoreDef=id.equals("sacred-sword")||id.equals("darkest-lariat")||a.ability("unaware","천진");
  int defense=ignoreDef?b.stats[rawDef]:Math.max(1,(int)(b.stats[rawDef]*stage(b.stages[di])));
  if(b.ability("unaware","천진")&&!tag.equals("foul-play"))offense=tag.equals("body-press")?a.stats[2]:a.stats[oi];
  if(critical){if(a.stages[oi]<0)offense=a.stats[oi];if(b.stages[di]>0)defense=b.stats[rawDef];}
  if(physical&&a.ability("huge-power","천하장사","pure-power","요가파워"))offense*=2;
  if(physical&&a.held("choice-band","구애머리띠")||!physical&&a.held("choice-specs","구애안경"))offense=(int)(offense*1.5);
  if(b.held("assault-vest","돌격조끼")&&di==4)defense=(int)(defense*1.5);
  if(tag.equals("facade")&&(a.status==Status.BURN||a.status==Status.PARALYSIS||a.status==Status.POISON||a.status==Status.TOXIC))power*=2;
  if(tag.equals("hex")&&b.status!=Status.NONE||tag.equals("venoshock")&&(b.status==Status.POISON||b.status==Status.TOXIC))power*=2;
  if((id.equals("infernal-parade")||id.equals("bitter-malice"))&&b.status!=Status.NONE)power*=2;
  if(id.equals("barb-barrage")&&(b.status==Status.POISON||b.status==Status.TOXIC))power*=2;
  if(tag.equals("acrobatics")&&!a.holding())power*=2;
  if(tag.equals("knock-off")&&b.holding()&&!b.hasMega&&b.mega==null)power=(int)(power*1.5);
  if(s!=null){
   if(id.equals("expanding-force")&&s.terrain==Terrain.PSYCHIC&&a.grounded())power=power*3/2;
   if(id.equals("rising-voltage")&&s.terrain==Terrain.ELECTRIC&&b.grounded())power*=2;
   if(id.equals("misty-explosion")&&s.terrain==Terrain.MISTY&&a.grounded())power=power*3/2;
   if((id.equals("solar-beam")||id.equals("solar-blade"))&&(s.weather==Weather.RAIN||s.weather==Weather.SAND||s.weather==Weather.SNOW))power/=2;
  }
  if(id.equals("assurance")&&b.damagedThisTurn)power*=2;
  if(id.equals("avalanche")&&(a.physTaken>0||a.specTaken>0))power*=2;
  if((id.equals("stomping-tantrum")||id.equals("temper-flare"))&&a.lastFailed)power*=2;
  if(id.equals("lash-out")&&a.loweredThisTurn)power*=2;
  if(id.equals("fickle-beam")&&a.fickle)power*=2;
  if(a.charged&&type.equals(ELECTRIC))power*=2;
  if(id.equals("payback")&&a.afterTarget)power*=2;
  double base=Math.floor(Math.floor(22.0*power*offense/Math.max(1,defense))/50)+2;
  double mod=t*(a.hasType(type)?a.ability("adaptability","적응력")?2:1.5:1);
  if(a.status==Status.BURN&&physical&&!tag.equals("facade")&&!a.ability("guts","근성"))mod*=.5;
  if(a.status!=Status.NONE&&physical&&a.ability("guts","근성"))mod*=1.5;
  if(a.held("life-orb","생명의구슬"))mod*=1.3;
  if(a.hp*3<=a.stats[0]&&(type.equals(FIRE)&&a.ability("blaze","맹화")||type.equals(WATER)&&a.ability("torrent","급류")||type.equals(GRASS)&&a.ability("overgrow","심록")))mod*=1.5;
  if(b.ability("thick-fat","두꺼운지방")&&(type.equals(FIRE)||type.equals(ICE)))mod*=.5;
  if(b.hp==b.stats[0]&&b.ability("multiscale","멀티스케일"))mod*=.5;
  if(t>1&&b.ability("filter","필터","solid-rock","하드록"))mod*=.75;
  if(critical)mod*=1.5;
  if(b.glaiveRush)mod*=2;
  if(b.semi.equals("dig")&&(id.equals("earthquake")||id.equals("magnitude"))||b.semi.equals("dive")&&(id.equals("surf")||id.equals("whirlpool"))||b.semi.equals("fly")&&(id.equals("gust")||id.equals("twister")))mod*=2;
  if(s!=null){if(s.weather==Weather.RAIN)mod*=type.equals(WATER)?1.5:type.equals(FIRE)?.5:1;if(s.weather==Weather.SUN)mod*=type.equals(FIRE)?1.5:type.equals(WATER)?.5:1;
   if(a.grounded()&&(s.terrain==Terrain.ELECTRIC&&type.equals(ELECTRIC)||s.terrain==Terrain.GRASS&&type.equals(GRASS)||s.terrain==Terrain.PSYCHIC&&type.equals(PSYCHIC)))mod*=1.3;
   if(b.grounded()&&s.terrain==Terrain.MISTY&&type.equals(DRAGON))mod*=.5;
   if(s.terrain==Terrain.GRASS&&b.grounded()&&m.id.equals("earthquake"))mod*=.5;
   if(!critical&&!a.ability("infiltrator","침투")&&(physical?s.sides[1-who].reflect:s.sides[1-who].screen)>0)mod*=.5;}
  return new Range(ceilDamage(base*mod*.85),ceilDamage(base*mod),t);
 }

 // ---------------------------------------------------------------- turn flow
 static int priority(State st,Side s,Action a){
  if(a.kind==Action.Kind.SWITCH)return 6;
  Dex.Move m=actionMoveOf(s,a);
  if(m!=null)return movePriority(st,s.current(),m);
  return a.kind==Action.Kind.STRUGGLE?0:-10;
 }
 static int movePriority(State st,Mon user,Dex.Move m){int p=m.priority+(status(m)&&user.ability("prankster","짓궂은마음")?1:0);if(m.id.equals("grassy-glide")&&st!=null&&st.terrain==Terrain.GRASS&&user.grounded())p++;return p;}
 static int speed(Side s){return s.current().effective(5)*(s.tailwind>0?2:1);}
 static boolean valid(List<Action> legal,Action a){return legal.stream().anyMatch(x->x.kind==a.kind&&x.index==a.index);}
 private static void mega(State s,int i,Action a){Side side=s.sides[i];Mon m=side.current();if(a.kind!=Action.Kind.MEGA_MOVE||m.mega==null||side.megaUsed||m.hasMega)return;Dex.Species old=m.species;m.species=m.mega;for(int j=1;j<6;j++){m.stats[j]=Math.max(1,m.stats[j]+m.species.stats[j]-old.stats[j]);m.baseStats[j]=Math.max(1,m.baseStats[j]+m.species.stats[j]-old.stats[j]);}m.types=m.species.types.clone();m.ability=m.species.abilities.length==1?m.species.abilities[0]:"";m.baseAbility=m.ability;m.hasMega=true;side.megaUsed=true;s.events.add(m.species.name+" 메가진화 (훈련 모델)");}
 static void sync(State s){for(Side side:s.sides)for(Mon m:side.mons){m.fieldGravity=s.gravity>0;m.fieldMagicRoom=s.magicRoom>0;}}
 public static void step(State s,Action a,Action b,Random rng){
  if(s.finished())return;if(!valid(legal(s,0),a)||!valid(legal(s,1),b))throw new IllegalArgumentException("불가능한 행동");
  Action[] acts={a,b};sync(s);
  if(s.replacement()){for(int i=0;i<2;i++)if(acts[i].kind==Action.Kind.SWITCH)swap(s,i,acts[i].index);return;}
  for(int i=0;i<2;i++){Side side=s.sides[i];Mon m=side.current();m.guard=false;m.flinch=false;m.protectKind="";m.enduring=false;m.damagedThisTurn=false;m.boostedThisTurn=false;m.loweredThisTurn=false;m.physTaken=m.specTaken=m.lastTaken=0;m.focusing=false;m.beakBlast=false;side.quickGuard=side.wideGuard=false;
   Dex.Move mv=actionMoveOf(side,acts[i]);if(mv!=null&&acts[i].kind!=Action.Kind.LOCKED){if(mv.id.equals("focus-punch")){m.focusing=true;s.events.add(m.species.name+" 기합을 모으는 중");}if(mv.id.equals("beak-blast")){m.beakBlast=true;s.events.add(m.species.name+" 부리를 가열하는 중");}}}
  mega(s,0,a);mega(s,1,b);
  int p0=priority(s,s.sides[0],a),p1=priority(s,s.sides[1],b);int v0=speed(s.sides[0]),v1=speed(s.sides[1]);int first=p0!=p1?(p0>p1?0:1):v0!=v1?((s.trickRoom>0?v0<v1:v0>v1)?0:1):rng.nextInt(2);
  Mon secondActor=s.sides[1-first].current();execute(s,first,acts[first],acts[1-first],false,rng);
  if(s.sides[1-first].current()==secondActor)execute(s,1-first,acts[1-first],acts[first],true,rng);
  endTurn(s,rng);s.turn++;
 }
 private static void swap(State s,int who,int idx){
  Side side=s.sides[who];Mon old=side.current();Mon opp=s.sides[1-who].current();
  String pass=side.passMode;side.passMode="";Mon carry=old.copy();
  if(old.ability("regenerator","재생력")&&old.alive())heal(old,old.stats[0]/3);if(old.ability("natural-cure","자연회복"))old.status=Status.NONE;
  old.resetSwitch();side.active=idx;side.pendingPivot=false;Mon m=side.current();m.firstTurn=true;s.events.add(m.species.name+" 교체");
  // The trapper/attractor left: release bindings it caused on the opponent.
  opp.blocked=false;opp.jawLocked=false;opp.octolock=false;opp.trapTurns=0;opp.attract=false;
  if(pass.equals("baton")){System.arraycopy(carry.stages,0,m.stages,0,8);m.substitute=carry.substitute;m.confusion=carry.confusion;m.seeded=carry.seeded;m.cursed=carry.cursed;m.perish=carry.perish;m.ingrain=carry.ingrain;m.aquaRing=carry.aquaRing;m.focusEnergy=carry.focusEnergy;m.magnetRise=carry.magnetRise;m.lockOn=carry.lockOn;m.blocked=carry.blocked;m.healBlock=carry.healBlock;m.abilitySuppressed=carry.abilitySuppressed;s.events.add("배턴터치 인계");}
  if(pass.equals("shed")){m.substitute=side.shedSub;side.shedSub=0;s.events.add("꼬리자르기 대타 인계");}
  if(side.healingWish&&m.hp<m.stats[0]||side.healingWish&&m.status!=Status.NONE){m.hp=m.stats[0];m.status=Status.NONE;side.healingWish=false;s.events.add("치유소원 발동");}
  if(!m.held("heavy-duty-boots","통굽부츠")){
   if(side.rocks)hurt(m,ceilDamage(m.stats[0]*TypeChart.against(ROCK,m.types)/8));
   if(m.grounded()){if(side.spikes>0)hurt(m,Math.max(1,m.stats[0]/(side.spikes==1?8:side.spikes==2?6:4)));if(side.web)m.boost(5,-1);if(side.toxicSpikes>0){if(m.hasType(POISON))side.toxicSpikes=0;else status(s,m,side.toxicSpikes==2?"toxic":"poison",new Random(0));}}
  }
  if(m.ability("intimidate","위협")&&opp.alive())opp.boost(1,-1);
  if(m.ability("drizzle","잔비"))weather(s,Weather.RAIN);if(m.ability("drought","가뭄"))weather(s,Weather.SUN);if(m.ability("sand-stream","모래날림"))weather(s,Weather.SAND);if(m.ability("snow-warning","눈퍼뜨리기"))weather(s,Weather.SNOW);
  sync(s);
 }
 private static void weather(State s,Weather w){s.weather=w;s.weatherTurns=5;}
 private static void terrain(State s,Terrain t){s.terrain=t;s.terrainTurns=5;}
 private static void hurt(Mon m,int n){if(n>0){m.hp=Math.max(0,m.hp-n);m.damagedThisTurn=true;}}
 private static int heal(Mon m,int n){if(!m.alive()||n<=0||m.healBlock>0)return 0;int before=m.hp;m.hp=Math.min(m.stats[0],m.hp+n);return m.hp-before;}
 private static boolean roll(Random r,int n){return n>=100||n>0&&r.nextInt(100)<n;}
 static boolean uproar(State s){for(Side side:s.sides){Mon m=side.current();if(m.alive()&&m.lockKind.equals("uproar"))return true;}return false;}
 private static boolean status(State s,Mon m,String kind,Random rng){
  if(!m.alive())return false;
  if(kind.equals("confusion")){if(m.confusion==0&&!m.ability("own-tempo","마이페이스")){m.confusion=2+rng.nextInt(4);return true;}return false;}
  if(m.status!=Status.NONE||m.substitute>0)return false;
  if(m.grounded()&&s.terrain==Terrain.MISTY||m.grounded()&&s.terrain==Terrain.ELECTRIC&&kind.equals("sleep"))return false;
  if(kind.equals("sleep")&&uproar(s))return false;
  Status before=m.status;
  switch(kind){case "burn":if(!m.hasType(FIRE)&&!m.ability("water-veil","수의베일"))m.status=Status.BURN;break;
   case "paralysis":if(!m.hasType(ELECTRIC)&&!m.ability("limber","유연"))m.status=Status.PARALYSIS;break;
   case "sleep":if(!m.ability("insomnia","불면","vital-spirit","의기양양","sweet-veil","스위트베일")){m.status=Status.SLEEP;m.sleep=1+rng.nextInt(3);}break;
   case "freeze":if(!m.hasType(ICE)&&s.weather!=Weather.SUN)m.status=Status.FREEZE;break;
   case "poison":case "toxic":if(!m.hasType(POISON)&&!m.hasType(STEEL)&&!m.ability("immunity","면역")){m.status=kind.equals("toxic")?Status.TOXIC:Status.POISON;m.toxic=0;}break;}
  return m.status!=before;
 }
 /** Status from an opposing move: also respects Safeguard. */
 private static boolean inflict(State s,int targetSide,Mon user,Mon target,String kind,Random rng){
  if(s.sides[targetSide].safeguard>0&&!user.ability("infiltrator","침투"))return false;
  return status(s,target,kind,rng);
 }
 private static boolean able(State s,Mon m,Dex.Move move,Random rng){
  if(m.flinch){s.events.add(m.species.name+" 풀죽음");return false;}
  if(m.status==Status.SLEEP){if(--m.sleep<=0){m.status=Status.NONE;s.events.add(m.species.name+" 깨어남");}else if(!(move!=null&&(move.id.equals("sleep-talk")||move.id.equals("snore")))){s.events.add(m.species.name+" 잠듦");return false;}}
  if(m.status==Status.FREEZE){if(roll(rng,20)||move!=null&&flag(move,"defrost"))m.status=Status.NONE;else{s.events.add(m.species.name+" 얼음");return false;}}
  if(m.attract&&roll(rng,50)){s.events.add(m.species.name+" 헤롱헤롱");return false;}
  if(m.status==Status.PARALYSIS&&roll(rng,25)){s.events.add(m.species.name+" 마비");return false;}
  if(m.confusion>0&&--m.confusion>0&&rng.nextInt(3)==0){hurt(m,Math.max(1,(int)(22*40.0*m.effective(1)/m.effective(2)/50)+2));s.events.add(m.species.name+" 혼란 자해");return false;}
  return true;
 }
 private static void execute(State s,int who,Action a,Action other,boolean otherActed,Random rng){
  Side own=s.sides[who],opp=s.sides[1-who];Mon m=own.current(),target=opp.current();
  if(a.kind==Action.Kind.SWITCH){swap(s,who,a.index);return;}
  if(!m.alive())return;
  if(a.kind==Action.Kind.PASS){if(m.recharge>0)m.recharge--;return;}
  if(a.kind==Action.Kind.STRUGGLE){if(!able(s,m,null,rng))return;int damage=Math.max(1,(int)(22*50.0*m.effective(1)/target.effective(2)/50)+2);if(target.alive()){hurt(target,damage);hurt(m,Math.max(1,m.stats[0]/4));}m.firstTurn=false;return;}
  Dex.Move move;int idx;
  if(a.kind==Action.Kind.LOCKED){move=m.lockMove;if(move==null)return;idx=m.moves.indexOf(move);}
  else{if(!actionMove(a)||a.index>=m.moves.size()||m.pp[a.index]<=0)return;idx=a.index;move=m.moves.get(idx);}
  m.destinyBond=false;m.glaiveRush=false;
  if(!able(s,m,move,rng)){if(!m.lockKind.isEmpty())m.clearLock();m.firstTurn=false;m.lastFailed=true;return;}
  if(a.kind!=Action.Kind.LOCKED){
   String why=usable(s,who,m,idx);if(why!=null&&!why.equals("PP 없음")){s.events.add(move.name+" 사용 불가 ("+why+")");m.firstTurn=false;m.lastFailed=true;return;}
   m.pp[idx]--;if(target.alive()&&target.ability("pressure","프레셔")&&m.pp[idx]>0&&(move.rule==null||move.rule.targetsFoe()))m.pp[idx]--;
   if(m.choiceItem())m.choice=idx;m.lastMove=idx;m.usedMask|=1<<idx;
  }
  boolean first=m.firstTurn;m.firstTurn=false;m.afterTarget=otherActed;
  boolean ok=useMove(s,who,move,other,otherActed,rng,first,0);
  if(!ok&&(m.lockKind.equals("rampage")||m.lockKind.equals("uproar")))m.clearLock();
  m.lastFailed=!ok;m.lastMoveId=move.id;s.lastMoveUsed=move;
  if(m.charged&&moveType(s,m,move).equals(ELECTRIC)&&!status(move))m.charged=false;
  m.fickle=false;m.electrified=false;
 }
 static boolean hitsSemi(String semi,String id){
  switch(semi){case "fly":return HIT_FLY.contains(id);case "dig":return HIT_DIG.contains(id);case "dive":return HIT_DIVE.contains(id);}
  return false;
 }
 static int critStage(Mon m,Dex.Move move){int c=move.rule==null?0:move.rule.crit;if(m.focusEnergy)c+=2;if(m.held("scope-lens","초점렌즈","razor-claw","예리한손톱"))c++;if(m.ability("super-luck","대운"))c++;return c;}
 static boolean critRoll(Random rng,int stage,Mon target){if(target.ability("battle-armor","전투무장","shell-armor","조가비갑옷"))return false;return stage>=3||rng.nextInt(stage==2?2:stage==1?8:24)==0;}
 static int hitCount(Mon m,MoveRule rule,Random rng){
  if(rule==null||rule.maxHits<=1)return 1;if(rule.minHits==rule.maxHits)return rule.minHits;
  if(m.ability("skill-link","스킬링크"))return rule.maxHits;
  if(rule.minHits==2&&rule.maxHits==5){if(m.held("loaded-dice","속임수주사위"))return 4+rng.nextInt(2);int r=rng.nextInt(100);return r<35?2:r<70?3:r<85?4:5;}
  return rule.minHits+rng.nextInt(rule.maxHits-rule.minHits+1);
 }
 static boolean accuracyHit(State s,Mon m,Mon target,Dex.Move move,Random rng){
  if(m.lockOn>0||m.ability("no-guard","노가드")||target.ability("no-guard","노가드")||target.glaiveRush)return true;
  if(OHKO.contains(move.id))return roll(rng,move.id.equals("sheer-cold")&&!m.hasType(ICE)?20:30);
  int acc=move.accuracy;if(acc==0)return true;
  if(move.id.equals("thunder")||move.id.equals("hurricane")){if(s.weather==Weather.RAIN)return true;if(s.weather==Weather.SUN)acc=50;}
  if(move.id.equals("blizzard")&&s.weather==Weather.SNOW)return true;
  if(move.id.equals("toxic")&&m.hasType(POISON))return true;
  if(move.id.equals("aerial-ace")||move.id.equals("aura-sphere")||move.id.equals("shadow-punch")||move.id.equals("smart-strike"))return true;
  double x=acc*accuracyStage(m.stages[6]-target.stages[7]);if(s.gravity>0)x=x*5/3;
  return roll(rng,(int)x);
 }
 private static void punishContact(State s,Mon m,Mon target,Dex.Move move){
  if(!contact(move,m,target))return;
  switch(target.protectKind){case "spiky-shield":hurt(m,Math.max(1,m.stats[0]/8));s.events.add("니들가드 반격");break;
   case "kings-shield":m.boost(1,-1);s.events.add("킹실드 공격 하락");break;
   case "baneful-bunker":status(s,m,"poison",new Random(0));s.events.add("토치카 독");break;}
 }
 private static boolean fail(State s,Dex.Move move,String why){s.events.add(move.name+" 실패"+(why.isEmpty()?"":" ("+why+")"));return false;}
 private static void eatBerry(State s,Mon m,String berry){
  String n=norm(berry);m.ateBerry=true;s.events.add(m.species.name+" 열매 섭취");
  switch(n){case "sitrusberry":case "자뭉열매":heal(m,m.stats[0]/4);break;case "oranberry":heal(m,10);break;
   case "lumberry":m.status=Status.NONE;m.confusion=0;break;case "chestoberry":if(m.status==Status.SLEEP)m.status=Status.NONE;break;
   case "cheriberry":if(m.status==Status.PARALYSIS)m.status=Status.NONE;break;case "pechaberry":if(m.status==Status.POISON||m.status==Status.TOXIC)m.status=Status.NONE;break;
   case "rawstberry":if(m.status==Status.BURN)m.status=Status.NONE;break;case "aspearberry":if(m.status==Status.FREEZE)m.status=Status.NONE;break;case "persimberry":m.confusion=0;break;
   case "liechiberry":m.boost(1,1);break;case "ganlonberry":m.boost(2,1);break;case "salacberry":m.boost(5,1);break;case "petayaberry":m.boost(3,1);break;case "apicotberry":m.boost(4,1);break;
   case "figyberry":case "wikiberry":case "magoberry":case "aguavberry":case "iapapaberry":heal(m,m.stats[0]/3);break;}
 }
 private static boolean consumeOwnBerry(State s,Mon m){if(!m.holding()||!isBerry(m.item))return false;String b=m.item;m.itemConsumed=true;m.consumedItem=b;eatBerry(s,m,b);return true;}
 static boolean pivotOut(Side own,Mon m){if(own.hasBench()&&m.alive()){own.pendingPivot=true;return true;}return false;}

 /** Resolves one use of a move (also for moves called by Sleep Talk, Copycat, Instruct). */
 private static boolean useMove(State s,int who,Dex.Move move,Action other,boolean otherActed,Random rng,boolean first,int depth){
  Side own=s.sides[who],opp=s.sides[1-who];Mon m=own.current(),target=opp.current();
  MoveRule rule=move.rule;String tag=tag(move),id=move.id;
  if(!tag.equals("protect")&&!id.equals("endure")&&!id.equals("quick-guard")&&!id.equals("wide-guard"))m.protectChain=0;
  // ---- moves that call another move
  if(id.equals("sleep-talk")){
   if(m.status!=Status.SLEEP||depth>0)return fail(s,move,"잠들어 있지 않음");
   List<Dex.Move> pool=new ArrayList<>();for(Dex.Move x:m.moves)if(!NO_SLEEP_TALK.contains(x.id)&&!CHARGE.contains(x.id)&&supported(x))pool.add(x);
   if(pool.isEmpty())return fail(s,move,"");Dex.Move c=pool.get(rng.nextInt(pool.size()));s.events.add("잠꼬대 → "+c.name);return useMove(s,who,c,other,otherActed,rng,false,depth+1);
  }
  if(id.equals("copycat")){
   Dex.Move c=s.lastMoveUsed;if(c==null||NO_COPYCAT.contains(c.id)||!supported(c)||depth>0)return fail(s,move,"따라할 기술 없음");
   s.events.add("흉내쟁이 → "+c.name);return useMove(s,who,c,other,otherActed,rng,false,depth+1);
  }
  if(id.equals("instruct")){
   if(!target.alive()||target.lastMoveId.isEmpty()||target.lockMove!=null||depth>0)return fail(s,move,"");
   Dex.Move c=null;int ci=-1;for(int i=0;i<target.moves.size();i++)if(target.moves.get(i).id.equals(target.lastMoveId)){c=target.moves.get(i);ci=i;}
   if(c==null||NO_INSTRUCT.contains(c.id)||target.pp[ci]<=0||!supported(c))return fail(s,move,"");
   target.pp[ci]--;s.events.add(target.species.name+" 지휘로 "+c.name+" 재사용");useMove(s,1-who,c,null,true,rng,false,depth+1);return true;
  }
  if((tag.equals("fakeout")||tag.equals("first-only"))&&!first)return fail(s,move,"첫 턴 아님");
  // ---- two-turn moves
  if(CHARGE.contains(id)){
   if(m.lockMove!=move||!m.lockKind.equals("charge")){
    boolean now=(id.equals("solar-beam")||id.equals("solar-blade"))&&s.weather==Weather.SUN||id.equals("electro-shot")&&s.weather==Weather.RAIN;
    if(id.equals("meteor-beam")||id.equals("electro-shot"))m.boost(3,1);
    if(!now&&m.held("power-herb","파워풀허브")){m.itemConsumed=true;m.consumedItem=m.item;now=true;s.events.add("파워풀허브 발동");}
    if(!now){m.lockMove=move;m.lockKind="charge";m.semi=id.equals("fly")||id.equals("bounce")?"fly":id.equals("dig")?"dig":id.equals("dive")?"dive":id.equals("phantom-force")?"phantom":"";s.events.add(m.species.name+" "+move.name+" 준비");return true;}
   }else m.clearLock();
  }
  // ---- use conditions
  if((tag.equals("sucker")||move.effect.equals("conditional"))){Dex.Move o=other==null?null:actionMoveOf(opp,other);if(otherActed||o==null||status(o))return fail(s,move,"조건 실패");}
  if(id.equals("upper-hand")){Dex.Move o=other==null?null:actionMoveOf(opp,other);if(otherActed||o==null||status(o)||priority(s,opp,other)<=0)return fail(s,move,"선제기 아님");}
  if(id.equals("focus-punch")&&m.physTaken+m.specTaken>0)return fail(s,move,"집중이 흐트러짐");
  if(id.equals("snore")&&m.status!=Status.SLEEP)return fail(s,move,"잠들어 있지 않음");
  if(id.equals("poltergeist")&&!target.holding())return fail(s,move,"도구 없음");
  if(id.equals("burn-up")&&!m.hasType(FIRE))return fail(s,move,"불꽃 타입 아님");
  if(id.equals("double-shock")&&!m.hasType(ELECTRIC))return fail(s,move,"전기 타입 아님");
  if(id.equals("steel-roller")&&s.terrain==Terrain.NONE)return fail(s,move,"필드 없음");
  if(id.equals("belch")&&!m.ateBerry)return fail(s,move,"");
  if(id.equals("fling")&&(!m.holding()||m.mega!=null&&!m.hasMega))return fail(s,move,"던질 도구 없음");
  if((id.equals("counter")||id.equals("mirror-coat")||id.equals("metal-burst")||id.equals("comeuppance"))){int taken=id.equals("counter")?m.physTaken:id.equals("mirror-coat")?m.specTaken:m.lastTaken;if(taken<=0)return fail(s,move,"받은 피해 없음");}
  if(id.equals("future-sight")){if(opp.futureTurns>0)return fail(s,move,"이미 예지됨");opp.futureTurns=3;opp.futureUser=m.copy();opp.futureMove=move;s.events.add(m.species.name+" 미래를 예지");return true;}
  if(id.equals("after-you")){if(otherActed||!target.alive())return fail(s,move,"");s.events.add("당신먼저 (싱글: 순서 변화 없음)");return true;}
  if(SINGLES_FAIL.contains(id))return fail(s,move,"싱글배틀: 대상 동료 없음");
  boolean foe=foe(move);
  if(foe&&!target.alive())return fail(s,move,"대상 없음");
  // ---- accuracy, semi-invulnerability, protection
  if(foe){
   boolean bypass=m.lockOn>0||m.ability("no-guard","노가드")||target.ability("no-guard","노가드");
   if(!target.semi.isEmpty()&&!bypass&&!hitsSemi(target.semi,id)){s.events.add(move.name+" 빗나감 (공격 회피 상태)");if(CRASH.contains(id)||tag.equals("crash"))hurt(m,m.stats[0]/2);return false;}
   if(!accuracyHit(s,m,target,move,rng)){s.events.add(move.name+" 빗나감");if(CRASH.contains(id)||tag.equals("crash"))hurt(m,m.stats[0]/2);return false;}
   if(m.lockOn>0)m.lockOn=0;
   boolean protectable=rule==null||rule.target==0?true:rule.has("protect");
   if(target.guard&&protectable){
    if(id.equals("feint")||id.equals("phantom-force")){target.guard=false;s.events.add("방어 해제");}
    else{s.events.add(move.name+" 방어에 막힘");punishContact(s,m,target,move);if(CRASH.contains(id)||tag.equals("crash"))hurt(m,m.stats[0]/2);return false;}
   }
   if(opp.quickGuard&&protectable&&movePriority(s,m,move)>0){s.events.add("패스트가드에 막힘");return false;}
   if(opp.wideGuard&&rule!=null&&rule.spread()){s.events.add("와이드가드에 막힘");return false;}
   if(movePriority(s,m,move)>0&&target.grounded()&&s.terrain==Terrain.PSYCHIC){s.events.add("사이코필드 선제기 차단");return false;}
   if(status(move)&&target.hasType(DARK)&&m.ability("prankster","짓궂은마음")){s.events.add("악 타입: 짓궂은마음 무효");return false;}
   if(status(move)&&target.substitute>0&&!flag(move,"authentic")&&!flag(move,"sound")&&!id.equals("transform")&&!id.equals("curse")){s.events.add("대타에 막힘");return false;}
  }
  if(tag.equals("break-screens")||id.equals("raging-bull")){opp.reflect=opp.screen=0;}
  if(id.equals("fickle-beam")&&roll(rng,30)){m.fickle=true;s.events.add("변덕빔 위력 2배");}
  int dealt=0;boolean hitSub=false;int hits=0;
  if(!status(move)){
   int r=attack(s,who,m,target,move,rng);
   if(r<0)return false;dealt=r&0x3fffffff;hitSub=(r&0x40000000)!=0;hits=Math.max(1,m.hitIndex);
  }
  m.hitIndex=0;m.beatUpPower=0;
  if(rule==null){legacy(s,m,target,move,rng);return true;}
  boolean secondary=status(move)||dealt>0&&!hitSub&&!target.ability("shield-dust","인분")&&!target.held("covert-cloak","숨겨진망토");
  if(m.ability("sheer-force","우격다짐")&&!status(move))secondary=false;
  if(rule.drain>0&&dealt>0)heal(m,Math.max(1,dealt*rule.drain/100));if(rule.drain<0&&dealt>0&&!m.ability("rock-head","돌머리"))hurt(m,Math.max(1,dealt*(-rule.drain)/100));
  if(rule.healing>0&&!tag.equals("weather-heal")){if(heal(m,m.stats[0]*rule.healing/100)==0&&status(move)&&!id.equals("life-dew"))s.events.add(move.name+" 회복 실패");}
  boolean changed=false;
  if(roll(rng,rule.statChance))for(int j=1;j<8;j++)if(rule.stages[j]!=0){if(rule.self)changed|=m.boost(j,rule.stages[j])!=0;else if(secondary&&target.alive())changed|=target.boost(j,rule.stages[j])!=0;}
  if(!rule.ailment.equals("none")&&roll(rng,rule.ailmentChance)&&secondary&&target.alive()){
   if(!(id.equals("thunder-wave")&&effectiveness(target,ELECTRIC,move)==0))inflict(s,1-who,m,target,rule.ailment,rng);}
  if(!otherActed&&dealt>0&&!hitSub&&roll(rng,rule.flinch)&&!target.ability("inner-focus","정신력"))target.flinch=true;
  switch(tag){
   case "protect":if(roll(rng,(int)(100/Math.pow(3,m.protectChain)))&&!otherActed){m.guard=true;m.protectChain++;m.protectKind=id;}else{m.protectChain=0;return fail(s,move,"연속 사용");}break;
   case "weather-rain":weather(s,Weather.RAIN);break;case "weather-sun":weather(s,Weather.SUN);break;case "weather-sand":weather(s,Weather.SAND);break;case "weather-snow":weather(s,Weather.SNOW);break;
   case "terrain-electric":terrain(s,Terrain.ELECTRIC);break;case "terrain-grass":terrain(s,Terrain.GRASS);break;case "terrain-misty":terrain(s,Terrain.MISTY);break;case "terrain-psychic":terrain(s,Terrain.PSYCHIC);break;
   case "aurora-veil":if(s.weather==Weather.SNOW){own.reflect=5;own.screen=5;}break;case "reflect":own.reflect=5;break;case "screen":own.screen=5;break;case "tailwind":own.tailwind=4;break;case "trick-room":s.trickRoom=s.trickRoom>0?0:5;break;
   case "rocks":opp.rocks=true;break;case "spikes":opp.spikes=Math.min(3,opp.spikes+1);break;case "toxic-spikes":opp.toxicSpikes=Math.min(2,opp.toxicSpikes+1);break;case "web":opp.web=true;break;
   case "clear-hazards":own.clearHazards();break;case "defog":own.clearHazards();opp.clearHazards();opp.reflect=opp.screen=0;break;
   case "haze":Arrays.fill(m.stages,0);Arrays.fill(target.stages,0);break;case "clear-smog":if(secondary)Arrays.fill(target.stages,0);break;
   case "pivot":pivotOut(own,m);break;
   case "force-switch":if(opp.hasBench()&&target.alive()&&!target.ingrain&&!(status(move)&&target.substitute>0&&false)){List<Integer> bench=new ArrayList<>();for(int i=0;i<opp.mons.size();i++)if(i!=opp.active&&opp.mons.get(i).alive())bench.add(i);swap(s,1-who,bench.get(rng.nextInt(bench.size())));}break;
   case "rest":if(m.alive()&&!uproar(s)){m.hp=m.stats[0];m.status=Status.SLEEP;m.sleep=3;}break;
   case "weather-heal":heal(m,(int)(m.stats[0]*(s.weather==Weather.SUN?2.0/3:s.weather==Weather.NONE?.5:.25)));break;
   case "leech-seed":if(!target.hasType(GRASS))target.seeded=true;break;
   case "self-ko":m.hp=0;break;case "maxhp-recoil":hurt(m,m.stats[0]/2);break;
   case "recharge":if(target.alive()||dealt>0)m.recharge=1;break;
   case "knock-off":if(secondary&&target.mega==null&&!target.ability("sticky-hold","점착"))target.itemConsumed=true;break;
   case "clear-terrain":s.terrain=Terrain.NONE;s.terrainTurns=0;break;
   case "yawn":if(target.status==Status.NONE&&opp.safeguard==0&&!uproar(s))target.yawn=2;break;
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
   case "x":if(!special(s,who,move,dealt,secondary,hits,otherActed,rng))return false;break;
  }
  if(tag.equals("protect")&&!id.equals("protect")&&!id.equals("detect"))m.protectKind=id;
  if(!target.alive())s.events.add(target.species.name+" 기절");
  return true;
 }
 /** Whether the move selects the opposing Pokémon (accuracy, Protect, Substitute apply). */
 static boolean foe(Dex.Move m){
  MoveRule r=m.rule;if(!status(m))return true;if(r==null)return true;
  if(r.target!=0)return r.targetsFoe();
  return !r.self&&(!r.ailment.equals("none")||Arrays.stream(r.stages).anyMatch(x->x!=0))||LEGACY_FOE.contains(r.tag);
 }

 /** Damaging part. Returns dealt damage (bit 30 = hit a substitute) or -1 when the move did nothing. */
 private static int attack(State s,int who,Mon m,Mon target,Dex.Move move,Random rng){
  Side own=s.sides[who];MoveRule rule=move.rule;String id=move.id,tag=tag(move);
  boolean bypassSub=flag(move,"sound")||flag(move,"authentic")||m.ability("infiltrator","침투");
  // Fixed damage moves (type immunity still applies).
  int fixed=-1;double imm=effectiveness(target,moveType(s,m,move),move);
  if(moveType(s,m,move).equals(GROUND)&&!target.grounded())imm=0;
  if(OHKO.contains(id)){
   if(imm==0||id.equals("sheer-cold")&&target.hasType(ICE)){s.events.add(move.name+" 무효");return -1;}
   if(target.ability("sturdy","옹골참")){s.events.add("옹골참: 일격기 무효");return -1;}
   fixed=target.hp;
  }
  else if(id.equals("counter"))fixed=2*m.physTaken;else if(id.equals("mirror-coat"))fixed=2*m.specTaken;
  else if(id.equals("metal-burst")||id.equals("comeuppance"))fixed=Math.max(1,m.lastTaken*3/2);
  else if(id.equals("endeavor")){if(target.hp<=m.hp){s.events.add(move.name+" 실패");return -1;}fixed=target.hp-m.hp;}
  else if(id.equals("final-gambit"))fixed=m.hp;
  if(fixed>=0&&imm==0){s.events.add(move.name+" 무효");return -1;}
  Range normal=fixed>=0?new Range(fixed,fixed,imm):damage(s,who,m,target,move,false);
  if(normal.max==0){s.events.add(move.name+" 무효");
   if(moveType(s,m,move).equals(WATER)&&target.ability("water-absorb","저수")||moveType(s,m,move).equals(ELECTRIC)&&target.ability("volt-absorb","축전"))heal(target,target.stats[0]/4);
   if(CRASH.contains(id)||tag.equals("crash"))hurt(m,m.stats[0]/2);return -1;}
  // Hit plan.
  List<Integer> beat=new ArrayList<>();
  int hits;
  if(id.equals("population-bomb"))hits=m.held("loaded-dice","속임수주사위")?4+rng.nextInt(7):10;
  else if(id.equals("triple-axel"))hits=3;
  else if(id.equals("beat-up")){for(Mon x:own.mons)if(x.alive()&&x.status==Status.NONE)beat.add(5+x.original.stats[1]/10);hits=beat.size();if(hits==0){s.events.add(move.name+" 실패");return -1;}}
  else hits=fixed>=0?1:hitCount(m,rule,rng);
  boolean perHitAccuracy=(id.equals("population-bomb")&&!m.held("loaded-dice","속임수주사위")||id.equals("triple-axel"))&&!m.ability("skill-link","스킬링크");
  int dealt=0,landed=0;boolean sub=false;int stageC=critStage(m,move);
  for(int h=0;h<hits&&target.alive()&&m.alive();h++){
   if(h>0&&perHitAccuracy&&!accuracyHit(s,m,target,move,rng))break;
   m.hitIndex=h+1;if(!beat.isEmpty())m.beatUpPower=beat.get(h);
   boolean critical=fixed<0&&(tag.equals("always-crit")||critRoll(rng,stageC,target));
   int damage;
   if(fixed>=0)damage=fixed;else{Range r=damage(s,who,m,target,move,critical);damage=r.min+rng.nextInt(Math.max(1,r.max-r.min+1));}
   landed++;
   if(target.substitute>0&&!bypassSub){int x=Math.min(damage,target.substitute);target.substitute-=x;dealt+=x;sub=true;if(target.substitute==0)s.events.add("대타 소멸");continue;}
   if(damage>=target.hp&&target.hp==target.stats[0]&&(target.ability("sturdy","옹골참")||target.held("focus-sash","기합의띠"))){damage=target.hp-1;if(target.held("focus-sash","기합의띠")){target.itemConsumed=true;target.consumedItem=target.item;}}
   if(damage>=target.hp&&target.enduring){damage=target.hp-1;s.events.add(target.species.name+" 버팀");}
   int x=Math.min(target.hp,damage);hurt(target,x);dealt+=x;
   target.damagedThisTurn=true;target.lastTaken=x;target.timesHit++;
   boolean phys=id.equals("shell-side-arm")?physicalSideArm(m,target):move.category.equals("P");if(phys)target.physTaken+=x;else target.specTaken+=x;
   if(target.beakBlast&&contact(move,m,target))status(s,m,"burn",rng);
   if(target.held("rocky-helmet","울퉁불퉁멧")&&contact(move,m,target))hurt(m,Math.max(1,m.stats[0]/6));
   if(target.held("sitrus-berry","자뭉열매")&&target.alive()&&target.hp*2<=target.stats[0])consumeOwnBerry(s,target);
  }
  m.hitIndex=landed;
  s.events.add(m.species.name+" / "+move.name+" → "+dealt+" 피해"+(landed>1?" ("+landed+"회)":""));
  if(m.held("life-orb","생명의구슬")&&dealt>0&&fixed<0&&!m.ability("sheer-force","우격다짐"))hurt(m,m.stats[0]/10);
  if(target.held("air-balloon","풍선")&&dealt>0&&!sub)target.itemConsumed=true;
  if(!target.alive()&&target.destinyBond){m.hp=0;s.events.add("길동무 발동");}
  if(id.equals("final-gambit"))m.hp=0;
  return dealt|(sub?0x40000000:0);
 }

 /** Effects of the moves that carry the generator tag "x" (explicit handlers). */
 private static boolean special(State s,int who,Dex.Move move,int dealt,boolean secondary,int hits,boolean otherActed,Random rng){
  Side own=s.sides[who],opp=s.sides[1-who];Mon m=own.current(),target=opp.current();String id=move.id;
  boolean hit=dealt>0;
  // Rampage and Uproar locks.
  if(RAMPAGE.contains(id)){if(m.lockMove!=move){m.lockMove=move;m.lockKind="rampage";m.lockTurns=2+rng.nextInt(2);}if(--m.lockTurns<=0){m.clearLock();status(s,m,"confusion",rng);s.events.add(m.species.name+" 지쳐서 혼란");}return true;}
  if(id.equals("uproar")){if(m.lockMove!=move){m.lockMove=move;m.lockKind="uproar";m.lockTurns=3;for(Side x:s.sides){Mon c=x.current();if(c.status==Status.SLEEP)c.status=Status.NONE;}s.events.add("소란피기 시작");}if(--m.lockTurns<=0)m.clearLock();return true;}
  if(PARTIAL.contains(id)){if(secondary&&target.alive()&&target.trapTurns==0)target.trapTurns=m.held("grip-claw","끈기갈고리손톱")?7:4+rng.nextInt(2);return true;}
  switch(id){
   // ---- damaging moves with extra effects
   case "tri-attack":if(secondary&&roll(rng,20))inflict(s,1-who,m,target,new String[]{"burn","paralysis","freeze"}[rng.nextInt(3)],rng);return true;
   case "dire-claw":if(secondary&&roll(rng,50))inflict(s,1-who,m,target,new String[]{"poison","paralysis","sleep"}[rng.nextInt(3)],rng);return true;
   case "burning-jealousy":if(secondary&&target.boostedThisTurn)inflict(s,1-who,m,target,"burn",rng);return true;
   case "alluring-voice":if(secondary&&target.boostedThisTurn)inflict(s,1-who,m,target,"confusion",rng);return true;
   case "sparkling-aria":if(secondary&&target.status==Status.BURN)target.status=Status.NONE;return true;
   case "scale-shot":if(hit){m.boost(2,-1);m.boost(5,1);}return true;
   case "fell-stinger":if(hit&&!target.alive())m.boost(1,3);return true;
   case "smack-down":if(secondary){target.smackedDown=true;target.magnetRise=0;if(target.semi.equals("fly"))target.clearLock();}return true;
   case "spirit-shackle":if(secondary&&!target.hasType(GHOST))target.blocked=true;return true;
   case "jaw-lock":if(secondary&&!target.hasType(GHOST)&&!m.hasType(GHOST)){target.jawLocked=true;m.jawLocked=true;}return true;
   case "throat-chop":if(secondary)target.throatChop=2;return true;
   case "psychic-noise":if(secondary)target.healBlock=2;return true;
   case "salt-cure":if(secondary)target.saltCure=true;return true;
   case "syrup-bomb":if(secondary)target.syrup=3;return true;
   case "eerie-spell":if(secondary&&target.alive())for(int i=0;i<target.moves.size();i++)if(target.moves.get(i).id.equals(target.lastMoveId))target.pp[i]=Math.max(0,target.pp[i]-3);return true;
   case "glaive-rush":m.glaiveRush=true;return true;
   case "burn-up":m.types=Arrays.stream(m.types).filter(t->!t.equals(FIRE)).toArray(String[]::new);return true;
   case "double-shock":m.types=Arrays.stream(m.types).filter(t->!t.equals(ELECTRIC)).toArray(String[]::new);return true;
   case "steel-roller":s.terrain=Terrain.NONE;s.terrainTurns=0;return true;
   case "misty-explosion":m.hp=0;return true;
   case "thief":case "covet":if(secondary&&!m.holding()&&target.holding()&&target.mega==null&&!target.ability("sticky-hold","점착")){m.item=target.item;m.itemConsumed=false;target.item="";target.itemConsumed=false;s.events.add("도구를 빼앗음");}return true;
   case "bug-bite":case "pluck":if(secondary&&target.holding()&&isBerry(target.item)){String b=target.item;target.itemConsumed=true;eatBerry(s,m,b);}return true;
   case "fling":{String it=norm(m.item);m.itemConsumed=true;if(secondary&&target.alive()){switch(it){case "flameorb":inflict(s,1-who,m,target,"burn",rng);break;case "toxicorb":inflict(s,1-who,m,target,"toxic",rng);break;case "lightball":inflict(s,1-who,m,target,"paralysis",rng);break;case "poisonbarb":inflict(s,1-who,m,target,"poison",rng);break;case "kingsrock":case "razorfang":if(!otherActed)target.flinch=true;break;default:if(isBerry(m.item))eatBerry(s,target,m.item);}}return true;}
   case "electro-shot":case "meteor-beam":case "solar-beam":case "solar-blade":case "sky-attack":case "fly":case "dig":case "dive":case "bounce":case "phantom-force":
   case "fickle-beam":case "order-up":case "round":case "flying-press":case "shell-side-arm":case "expanding-force":case "rising-voltage":case "terrain-pulse":case "grassy-glide":
   case "poltergeist":case "lash-out":case "power-trip":case "stored-power":case "payback":case "assurance":case "avalanche":case "last-resort":case "rage-fist":case "last-respects":
   case "population-bomb":case "triple-axel":case "beat-up":case "sacred-sword":case "darkest-lariat":case "gyro-ball":case "electro-ball":case "low-kick":case "grass-knot":case "heavy-slam":case "heat-crash":
   case "flail":case "reversal":case "eruption":case "water-spout":case "dragon-energy":case "crush-grip":case "hard-press":case "stomping-tantrum":case "temper-flare":case "high-jump-kick":case "axe-kick":
   case "head-smash":case "light-of-ruin":case "feint":case "snore":case "focus-punch":case "beak-blast":case "upper-hand":case "gigaton-hammer":case "raging-bull":case "belch":case "infernal-parade":
   case "bitter-malice":case "barb-barrage":case "mountain-gale":case "triple-arrows":case "parabolic-charge":case "aura-wheel":case "counter":case "mirror-coat":case "metal-burst":case "comeuppance":
   case "endeavor":case "final-gambit":case "guillotine":case "horn-drill":case "fissure":case "sheer-cold":case "future-sight":
   case "glare":case "swagger":case "flatter":case "teeter-dance":case "coil":case "shell-smash":case "shift-gear":case "noble-roar":case "toxic-thread":case "life-dew":case "spicy-extract":
    return true; // fully handled by the damage/condition stages
   case "spit-up":m.boost(2,-m.stockDef);m.boost(4,-m.stockSpd);m.stockpile=m.stockDef=m.stockSpd=0;return true;
   // ---- status: stats
   case "acupressure":{List<Integer> c=new ArrayList<>();for(int j=1;j<8;j++)if(m.stages[j]<6)c.add(j);if(c.isEmpty())return fail(s,move,"");m.boost(c.get(rng.nextInt(c.size())),2);return true;}
   case "growth":{int n=s.weather==Weather.SUN?2:1;m.boost(1,n);m.boost(3,n);return true;}
   case "clangorous-soul":if(m.hp<=m.stats[0]/3)return fail(s,move,"HP 부족");hurt(m,m.stats[0]/3);for(int j=1;j<=5;j++)m.boost(j,1);return true;
   case "no-retreat":if(m.noRetreat)return fail(s,move,"");m.noRetreat=true;for(int j=1;j<=5;j++)m.boost(j,1);return true;
   case "stockpile":if(m.stockpile>=3)return fail(s,move,"");m.stockpile++;m.stockDef+=m.boost(2,1);m.stockSpd+=m.boost(4,1);return true;
   case "swallow":{if(m.stockpile==0)return fail(s,move,"");int pct=m.stockpile==1?25:m.stockpile==2?50:100;heal(m,m.stats[0]*pct/100);m.boost(2,-m.stockDef);m.boost(4,-m.stockSpd);m.stockpile=m.stockDef=m.stockSpd=0;return true;}
   case "magnetic-flux":if(!m.ability("plus","플러스","minus","마이너스"))return fail(s,move,"플러스/마이너스 없음");m.boost(2,1);m.boost(4,1);return true;
   case "stuff-cheeks":if(!consumeOwnBerry(s,m))return fail(s,move,"열매 없음");m.boost(2,2);return true;
   case "focus-energy":if(m.focusEnergy)return fail(s,move,"");m.focusEnergy=true;return true;
   case "charge":m.charged=true;return true;
   case "power-trick":{int x=m.stats[1];m.stats[1]=m.stats[2];m.stats[2]=x;return true;}
   case "power-swap":for(int j:new int[]{1,3}){int x=m.stages[j];m.stages[j]=target.stages[j];target.stages[j]=x;}return true;
   case "guard-swap":for(int j:new int[]{2,4}){int x=m.stages[j];m.stages[j]=target.stages[j];target.stages[j]=x;}return true;
   case "speed-swap":{int x=m.stats[5];m.stats[5]=target.stats[5];target.stats[5]=x;return true;}
   case "power-split":for(int j:new int[]{1,3}){int v=(m.stats[j]+target.stats[j])/2;m.stats[j]=target.stats[j]=v;}return true;
   case "guard-split":for(int j:new int[]{2,4}){int v=(m.stats[j]+target.stats[j])/2;m.stats[j]=target.stats[j]=v;}return true;
   case "curse":if(m.hasType(GHOST)){if(target.cursed)return fail(s,move,"");hurt(m,Math.max(1,m.stats[0]/2));target.cursed=true;}else{m.boost(5,-1);m.boost(1,1);m.boost(2,1);}return true;
   case "lock-on":m.lockOn=2;return true;
   // ---- status: volatile effects on the target
   case "attract":{if(target.attract||target.ability("oblivious","둔감"))return fail(s,move,"");if(!opposite(m,target,rng))return fail(s,move,"성별 조건");target.attract=true;return true;}
   case "disable":{if(target.disableTurns>0||target.lastMoveId.isEmpty())return fail(s,move,"");target.disabledMove=target.lastMoveId;target.disableTurns=4;if(target.lockMove!=null&&target.lockMove.id.equals(target.disabledMove))target.clearLock();return true;}
   case "torment":if(target.torment)return fail(s,move,"");target.torment=true;return true;
   case "spite":{for(int i=0;i<target.moves.size();i++)if(target.moves.get(i).id.equals(target.lastMoveId)&&target.pp[i]>0){target.pp[i]=Math.max(0,target.pp[i]-4);return true;}return fail(s,move,"");}
   case "imprison":if(m.imprison)return fail(s,move,"");m.imprison=true;return true;
   case "mean-look":case "block":if(target.blocked||target.hasType(GHOST))return fail(s,move,"");target.blocked=true;return true;
   case "octolock":if(target.octolock||target.hasType(GHOST))return fail(s,move,"");target.octolock=true;return true;
   case "perish-song":{for(Side x:s.sides){Mon c=x.current();if(c.alive()&&c.perish==0&&!c.ability("soundproof","방음"))c.perish=4;}return true;}
   case "destiny-bond":if(m.lastMoveId.equals("destiny-bond")&&!m.lastFailed)return fail(s,move,"연속 사용");m.destinyBond=true;return true;
   case "endure":if(!roll(rng,(int)(100/Math.pow(3,m.protectChain)))||otherActed){m.protectChain=0;return fail(s,move,"연속 사용");}m.enduring=true;m.protectChain++;return true;
   case "quick-guard":case "wide-guard":if(!roll(rng,(int)(100/Math.pow(3,m.protectChain)))||otherActed){m.protectChain=0;return fail(s,move,"");}m.protectChain++;if(id.equals("quick-guard"))own.quickGuard=true;else own.wideGuard=true;return true;
   case "electrify":if(otherActed)return fail(s,move,"상대 행동 완료");target.electrified=true;return true;
   case "ingrain":if(m.ingrain)return fail(s,move,"");m.ingrain=true;m.magnetRise=0;return true;
   case "magnet-rise":if(m.magnetRise>0||m.ingrain||m.smackedDown||s.gravity>0)return fail(s,move,"");m.magnetRise=5;return true;
   case "heal-pulse":if(heal(target,(int)Math.ceil(target.stats[0]*(m.ability("mega-launcher","메가런처")?.75:.5)))==0)return fail(s,move,"회복 불가");return true;
   // ---- types and abilities
   case "conversion":{if(m.moves.isEmpty())return fail(s,move,"");String t=m.moves.get(0).type;if(m.types.length==1&&m.types[0].equals(t))return fail(s,move,"");m.types=new String[]{t};m.addedType="";return true;}
   case "conversion-2":{Dex.Move last=null;for(Dex.Move x:target.moves)if(x.id.equals(target.lastMoveId))last=x;if(last==null)return fail(s,move,"");List<String> c=new ArrayList<>();for(String t:TypeChart.TYPES)if(TypeChart.against(last.type,t)<1&&!m.hasType(t))c.add(t);if(c.isEmpty())return fail(s,move,"");m.types=new String[]{c.get(rng.nextInt(c.size()))};return true;}
   case "reflect-type":if(target.types.length==0)return fail(s,move,"");m.types=target.types.clone();return true;
   case "soak":if(target.types.length==1&&target.types[0].equals(WATER))return fail(s,move,"");target.types=new String[]{WATER};target.addedType="";return true;
   case "magic-powder":if(target.types.length==1&&target.types[0].equals(PSYCHIC))return fail(s,move,"");target.types=new String[]{PSYCHIC};target.addedType="";return true;
   case "trick-or-treat":case "forests-curse":{String t=id.equals("trick-or-treat")?GHOST:GRASS;if(target.hasType(t))return fail(s,move,"");List<String> ts=new ArrayList<>(Arrays.asList(target.types));if(!target.addedType.isEmpty())ts.remove(target.addedType);ts.add(t);target.types=ts.toArray(new String[0]);target.addedType=t;return true;}
   case "role-play":case "doodle":if(fixedAbility(target.ability)||noCopy(target.ability)||norm(m.ability).equals(norm(target.ability))||fixedAbility(m.ability))return fail(s,move,"");m.ability=target.ability;m.abilitySuppressed=false;return true;
   case "skill-swap":{if(fixedAbility(m.ability)||fixedAbility(target.ability)||m.ability("wonder-guard","불가사의부적")||target.ability("wonder-guard","불가사의부적"))return fail(s,move,"");String x=m.ability;m.ability=target.ability;target.ability=x;return true;}
   case "entrainment":if(fixedAbility(target.ability)||noCopy(m.ability)||norm(m.ability).equals(norm(target.ability))||target.ability("truant","게으름"))return fail(s,move,"");target.ability=m.ability;target.abilitySuppressed=false;return true;
   case "simple-beam":if(fixedAbility(target.ability)||target.ability("simple","단순","truant","게으름"))return fail(s,move,"");target.ability="단순";target.abilitySuppressed=false;return true;
   case "worry-seed":if(fixedAbility(target.ability)||target.ability("insomnia","불면","truant","게으름"))return fail(s,move,"");target.ability="불면";target.abilitySuppressed=false;if(target.status==Status.SLEEP)target.status=Status.NONE;return true;
   case "gastro-acid":if(target.abilitySuppressed||fixedAbility(target.ability))return fail(s,move,"");target.abilitySuppressed=true;return true;
   case "transform":{if(m.transformed||target.transformed||target.substitute>0||!target.alive())return fail(s,move,"");m.savedMoves=m.moves;m.savedPp=m.pp;m.moves=new ArrayList<>(target.moves);m.pp=new int[m.moves.size()];for(int i=0;i<m.pp.length;i++)m.pp[i]=Math.min(5,m.moves.get(i).pp);for(int j=1;j<6;j++)m.stats[j]=target.stats[j];System.arraycopy(target.stages,0,m.stages,0,8);m.types=target.types.clone();m.ability=target.ability;m.weightOverride=target.weight();m.transformed=true;m.choice=-1;m.lastMove=-1;m.usedMask=0;s.events.add(m.species.name+" 변신 → "+target.species.name);return true;}
   // ---- items
   case "trick":case "switcheroo":{if(!m.holding()&&!target.holding()||m.mega!=null||target.mega!=null||target.ability("sticky-hold","점착"))return fail(s,move,"");String a=m.holding()?m.item:"",b=target.holding()?target.item:"";m.item=b;m.itemConsumed=false;target.item=a;target.itemConsumed=false;m.choice=-1;target.choice=-1;return true;}
   case "recycle":if(m.holding()||m.consumedItem.isEmpty())return fail(s,move,"");m.item=m.consumedItem;m.itemConsumed=false;m.consumedItem="";return true;
   case "corrosive-gas":if(!target.holding()||target.mega!=null||target.ability("sticky-hold","점착"))return fail(s,move,"");target.itemConsumed=true;return true;
   case "teatime":{boolean any=false;for(Side x:s.sides)any|=consumeOwnBerry(s,x.current());return any||fail(s,move,"열매 없음");}
   // ---- field and side
   case "safeguard":if(own.safeguard>0)return fail(s,move,"");own.safeguard=5;return true;
   case "gravity":{if(s.gravity>0)return fail(s,move,"");s.gravity=5;sync(s);for(Side x:s.sides){Mon c=x.current();c.magnetRise=0;if(c.semi.equals("fly"))c.clearLock();}return true;}
   case "magic-room":s.magicRoom=s.magicRoom>0?0:5;sync(s);return true;
   case "wonder-room":s.wonderRoom=s.wonderRoom>0?0:5;return true;
   case "fairy-lock":if(s.fairyLock>0)return fail(s,move,"");s.fairyLock=2;return true;
   case "court-change":{int t;t=own.reflect;own.reflect=opp.reflect;opp.reflect=t;t=own.screen;own.screen=opp.screen;opp.screen=t;t=own.tailwind;own.tailwind=opp.tailwind;opp.tailwind=t;t=own.safeguard;own.safeguard=opp.safeguard;opp.safeguard=t;t=own.spikes;own.spikes=opp.spikes;opp.spikes=t;t=own.toxicSpikes;own.toxicSpikes=opp.toxicSpikes;opp.toxicSpikes=t;boolean b=own.rocks;own.rocks=opp.rocks;opp.rocks=b;b=own.web;own.web=opp.web;opp.web=b;return true;}
   case "heal-bell":for(Mon x:own.mons)if(x.alive())x.status=Status.NONE;return true;
   // ---- switching and fainting
   case "baton-pass":if(!own.hasBench())return fail(s,move,"교체 대상 없음");own.passMode="baton";own.pendingPivot=true;return true;
   case "shed-tail":{int cost=(m.stats[0]+1)/2;if(!own.hasBench()||m.hp<=cost||m.substitute>0)return fail(s,move,"");hurt(m,cost);own.shedSub=Math.max(1,m.stats[0]/4);own.passMode="shed";own.pendingPivot=true;return true;}
   case "chilly-reception":weather(s,Weather.SNOW);pivotOut(own,m);return true;
   case "parting-shot":{if(!target.alive())return fail(s,move,"");int a=target.boost(1,-1),b=target.boost(3,-1);if(a!=0||b!=0)pivotOut(own,m);return true;}
   case "healing-wish":if(!own.hasBench())return fail(s,move,"교체 대상 없음");own.healingWish=true;m.hp=0;return true;
   case "revival-blessing":{Mon best=null;for(Mon x:own.mons)if(!x.alive()&&(best==null||x.stats[0]>best.stats[0]))best=x;if(best==null)return fail(s,move,"기절한 동료 없음");best.hp=Math.max(1,best.stats[0]/2);best.status=Status.NONE;s.events.add(best.species.name+" 부활 (최대 HP 순 자동 선택)");return true;}
  }
  return fail(s,move,"처리기 누락");
 }
 static boolean fixedAbility(String a){return FIXED_ABILITY.stream().anyMatch(x->norm(x).equals(norm(a)));}
 static boolean noCopy(String a){return a.isEmpty()||NO_COPY_ABILITY.stream().anyMatch(x->norm(x).equals(norm(a)));}
 static double femaleChance(Mon m){if(m.gender.equals("F"))return 1;if(m.gender.equals("M"))return 0;return Math.max(0,m.species.genderRate)/8.0;}
 /** Attract gender check; unentered genders are resolved from species gender ratios. */
 static boolean opposite(Mon a,Mon b,Random rng){
  if(a.gender.equals("N")||b.gender.equals("N")||a.species.genderRate<0&&a.gender.isEmpty()||b.species.genderRate<0&&b.gender.isEmpty())return false;
  double fa=femaleChance(a),fb=femaleChance(b);double p=fa*(1-fb)+(1-fa)*fb;return rng.nextDouble()<p;
 }
 private static void legacy(State s,Mon m,Mon target,Dex.Move move,Random rng){switch(move.effect){case "heal":heal(m,m.stats[0]/2);break;case "dance":m.boost(1,1);m.boost(5,1);break;case "atk+2":m.boost(1,2);break;case "spa+2":m.boost(3,2);break;case "spa-1":m.boost(3,-1);break;case "spa-2":m.boost(3,-2);break;case "defs-1":m.boost(2,-1);m.boost(4,-1);break;case "burn":status(s,target,"burn",rng);break;case "paralysis":if(TypeChart.against(ELECTRIC,target.types)>0)status(s,target,"paralysis",rng);break;}}
 private static void endTurn(State s,Random rng){
  for(int i=0;i<2;i++){Side side=s.sides[i];Mon m=side.current();Mon opp=s.sides[1-i].current();
   if(side.futureTurns>0&&--side.futureTurns==0){if(m.alive()&&side.futureUser!=null){Range r=damage(s,1-i,side.futureUser,m,side.futureMove,false);int d=r.max==0?0:r.min+rng.nextInt(Math.max(1,r.max-r.min+1));if(m.substitute>0){int x=Math.min(d,m.substitute);m.substitute-=x;}else hurt(m,d);s.events.add("미래예지 적중 → "+d);}side.futureUser=null;side.futureMove=null;}
   if(m.alive()){
   if(s.weather==Weather.SAND&&!m.hasType(ROCK)&&!m.hasType(GROUND)&&!m.hasType(STEEL)&&!m.semi.equals("dig")&&!m.semi.equals("dive"))hurt(m,Math.max(1,m.stats[0]/16));
   if(side.wish>0&&--side.wish==0)heal(m,m.stats[0]/2);
   if(s.terrain==Terrain.GRASS&&m.grounded())heal(m,Math.max(1,m.stats[0]/16));
   if(m.aquaRing)heal(m,Math.max(1,m.stats[0]/16));if(m.ingrain)heal(m,Math.max(1,m.stats[0]/16));if(m.held("leftovers","먹다남은음식"))heal(m,Math.max(1,m.stats[0]/16));
   if(m.seeded&&opp.alive()){int x=Math.min(m.hp,Math.max(1,m.stats[0]/8));hurt(m,x);heal(opp,x);}
   if(m.status==Status.BURN)hurt(m,Math.max(1,m.stats[0]/16));
   if(m.status==Status.POISON)hurt(m,Math.max(1,m.stats[0]/8));
   if(m.status==Status.TOXIC)hurt(m,Math.max(1,m.stats[0]*Math.min(15,++m.toxic)/16));
   if(m.cursed)hurt(m,Math.max(1,m.stats[0]/4));
   if(m.trapTurns>0){hurt(m,Math.max(1,m.stats[0]/(opp.held("binding-band","조이는밴드")?6:8)));m.trapTurns--;}
   if(m.saltCure)hurt(m,Math.max(1,m.stats[0]/(m.hasType(WATER)||m.hasType(STEEL)?4:8)));
   if(m.syrup>0&&m.alive()){m.boost(5,-1);m.syrup--;}
   if(m.octolock&&m.alive()){m.boost(2,-1);m.boost(4,-1);}
   if(m.held("sitrus-berry","자뭉열매")&&m.hp*2<=m.stats[0]&&m.alive())consumeOwnBerry(s,m);
   if(m.yawn>0&&--m.yawn==0)status(s,m,"sleep",rng);
   if(m.taunt>0)m.taunt--;if(m.encore>0)m.encore--;
   if(m.disableTurns>0&&--m.disableTurns==0)m.disabledMove="";
   if(m.throatChop>0)m.throatChop--;if(m.healBlock>0)m.healBlock--;if(m.magnetRise>0)m.magnetRise--;if(m.lockOn>0)m.lockOn--;
   if(m.perish>0&&--m.perish==0){m.hp=0;s.events.add(m.species.name+" 멸망의노래로 기절");}
   if(!m.alive())s.events.add(m.species.name+" 기절");
  }if(side.reflect>0)side.reflect--;if(side.screen>0)side.screen--;if(side.tailwind>0)side.tailwind--;if(side.safeguard>0)side.safeguard--;}
  if(uproar(s))for(Side side:s.sides){Mon c=side.current();if(c.status==Status.SLEEP)c.status=Status.NONE;}
  if(s.weatherTurns>0&&--s.weatherTurns==0)s.weather=Weather.NONE;if(s.terrainTurns>0&&--s.terrainTurns==0)s.terrain=Terrain.NONE;if(s.trickRoom>0)s.trickRoom--;
  if(s.gravity>0)s.gravity--;if(s.magicRoom>0)s.magicRoom--;if(s.wonderRoom>0)s.wonderRoom--;if(s.fairyLock>0)s.fairyLock--;sync(s);
 }
 public static double value(State s,int side){if(s.finished())return s.sides[side].alive()?1000:s.sides[1-side].alive()?-1000:0;return sideValue(s.sides[side])-sideValue(s.sides[1-side]);}
 private static double sideValue(Side s){double v=0;for(Mon m:s.mons)if(m.alive())v+=35+65.0*m.hp/m.stats[0]-(m.status==Status.NONE?0:m.status==Status.SLEEP||m.status==Status.FREEZE?18:9)+m.moves.stream().filter(Battle::supported).count();Mon cur=s.current();
  if(cur.alive()){v+=5*(cur.stages[1]+cur.stages[3]+cur.stages[5])+2*(cur.stages[2]+cur.stages[4])+cur.substitute*15.0/cur.stats[0];if(cur.perish>0)v-=40.0/cur.perish;if(cur.cursed)v-=12;if(cur.saltCure)v-=6;if(cur.trapTurns>0)v-=3;if(cur.attract)v-=5;if(cur.confusion>0)v-=4;}
  v+=s.reflect+s.screen+s.tailwind*2+s.safeguard;v-=s.rocks?5:0;v-=s.spikes*3+s.toxicSpikes*3+(s.web?4:0);return v;}
}
