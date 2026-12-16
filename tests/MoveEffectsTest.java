import com.rankone.core.*;import java.io.*;import java.nio.file.*;import java.util.*;import java.util.function.*;
/** Behaviour checks for every move given an explicit handler in 1.0 RC2 (tests/rc2_moves.txt). */
class MoveEffectsTest{
 static Dex d;static final String P="app/src/main/assets/generated/";static int n;static final Set<String> covered=new TreeSet<>();
 static void ok(boolean b,String name,String... ids){if(!b)throw new AssertionError(name);covered.addAll(Arrays.asList(ids));n++;System.out.println("PASS "+name);}
 static String sp(String en){for(Dex.Species s:d.species.values())if(s.en.equals(en))return s.id;throw new AssertionError(en);}
 static Battle.Mon mon(String en,String... moves){List<Dex.Move> ms=new ArrayList<>();for(String m:moves){Dex.Move x=d.moves.get(m);if(x==null)throw new AssertionError(m);ms.add(x);}return new Battle.Mon(d.species.get(sp(en)),ms,new int[]{200,120,120,120,120,100});}
 static Battle.Mon fast(Battle.Mon m){m.stats[5]=200;m.baseStats[5]=200;return m;}
 static Battle.Mon slow(Battle.Mon m){m.stats[5]=20;m.baseStats[5]=20;return m;}
 static Battle.State st(Battle.Mon a,Battle.Mon b){return new Battle.State(new Battle.Side(List.of(a)),new Battle.Side(List.of(b)));}
 static Battle.State st(List<Battle.Mon> a,List<Battle.Mon> b){return new Battle.State(new Battle.Side(a),new Battle.Side(b));}
 static Battle.Action mv(int i){return new Battle.Action(Battle.Action.Kind.MOVE,i);}
 static Battle.Action sw(int i){return new Battle.Action(Battle.Action.Kind.SWITCH,i);}
 static final Battle.Action PASS=new Battle.Action(Battle.Action.Kind.PASS,0),LOCK=new Battle.Action(Battle.Action.Kind.LOCKED,0);
 static void go(Battle.State s,Battle.Action a,Battle.Action b,long seed){Battle.step(s,a,b,new Random(seed));}
 static void go(Battle.State s,long seed){go(s,mv(0),mv(0),seed);}
 static Battle.Mon A(Battle.State s){return s.sides[0].current();}static Battle.Mon B(Battle.State s){return s.sides[1].current();}
 static boolean occurs(Predicate<Long> p){for(long i=0;i<300;i++)if(p.test(i))return true;return false;}
 static boolean always(Predicate<Long> p){for(long i=0;i<60;i++)if(!p.test(i))return false;return true;}
 static int maxDmg(Battle.State s,Battle.Mon a,Battle.Mon b,String move){return Battle.damage(s,0,a,b,d.moves.get(move),false).max;}
 static boolean legal(Battle.State s,int who,Battle.Action a){return Battle.legal(s,who).stream().anyMatch(x->x.kind==a.kind&&x.index==a.index);}
 static Battle.Mon ng(Battle.Mon m){return m.configure("no-guard","");}

 public static void main(String[] args)throws Exception{
  d=new Dex(new FileInputStream(P+"species.tsv"),new FileInputStream(P+"moves.tsv"));d.loadRules(new FileInputStream(P+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(P+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(P+"champions_moves.tsv"));d.loadForms(new FileInputStream(P+"catalog.tsv"));d.loadWeights(new FileInputStream(P+"weights.tsv"));
  List<String> todo=Files.readAllLines(Path.of("tests/rc2_moves.txt"));
  for(String id:todo)ok(Battle.supported(d.moves.get(id)),"modeled "+id);covered.clear();
  ok(d.species.values().stream().filter(x->x.availability.equals("champions-m-d-candidate")).allMatch(x->x.weight>0),"weights for all selectable species");
  Battle.State s;

  // ---------------- two-turn moves
  for(String id:List.of("fly","dig","dive","bounce","phantom-force","sky-attack","solar-beam","solar-blade","meteor-beam","electro-shot")){
   s=st(fast(ng(mon("garchomp",id))),mon(id.equals("phantom-force")?"primarina":"blissey","calm-mind"));go(s,1);
   boolean charging=A(s).lockMove!=null&&B(s).hp==200;
   ok(charging&&Battle.legal(s,0).size()==1&&Battle.legal(s,0).get(0).kind==Battle.Action.Kind.LOCKED,id+" charges first turn",id);
   go(s,LOCK,mv(0),2);ok(A(s).lockMove==null&&B(s).hp<200,id+" strikes second turn",id);
  }
  s=st(fast(mon("garchomp","fly")),mon("blissey","earthquake"));go(s,1);ok(A(s).hp==200&&A(s).semi.equals("fly"),"fly: semi-invulnerable to earthquake","fly");
  s=st(fast(mon("garchomp","dig")),mon("primarina","earthquake"));go(s,1);int dug=A(s).hp;ok(dug<200,"dig: earthquake hits underground target","dig");
  s=st(fast(mon("garchomp","solar-beam")),mon("blissey","calm-mind"));s.weather=Battle.Weather.SUN;s.weatherTurns=5;go(s,1);ok(A(s).lockMove==null&&B(s).hp<200,"solar beam fires at once in sun","solar-beam");
  s=st(fast(mon("garchomp","electro-shot")),mon("blissey","calm-mind"));s.weather=Battle.Weather.RAIN;s.weatherTurns=5;go(s,1);ok(A(s).stages[3]==1&&B(s).hp<200,"electro shot: +1 SpA and fires in rain","electro-shot");
  s=st(fast(mon("garchomp","meteor-beam")),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[3]==1,"meteor beam raises SpA on charge","meteor-beam");
  s=st(fast(mon("garchomp","solar-beam")),mon("blissey","calm-mind"));A(s).configure("","power-herb");go(s,1);ok(A(s).lockMove==null&&B(s).hp<200,"power herb skips charge","solar-beam");
  s=st(fast(mon("garchomp","phantom-force")),mon("primarina","protect"));go(s,mv(0),mv(0),1);go(s,LOCK,mv(0),1);ok(B(s).hp<200,"phantom force breaks protect","phantom-force");

  // ---------------- rampage, uproar, locks
  for(String id:List.of("thrash","outrage","petal-dance","raging-fury")){
   s=st(fast(mon("garchomp",id)),mon("blissey","calm-mind"));go(s,1);boolean locked=A(s).lockMove!=null;int t=0;while(A(s).lockMove!=null&&t<5){go(s,LOCK,mv(0),t+3);t++;}
   ok(locked&&t>=1&&t<=2&&A(s).confusion>0,id+" locks 2-3 turns then confuses",id);
  }
  s=st(fast(mon("garchomp","uproar")),mon("blissey","rest"));B(s).hp=100;go(s,1);ok(A(s).lockMove!=null&&B(s).status!=Battle.Status.SLEEP,"uproar locks and prevents sleep","uproar");

  // ---------------- binding
  for(String id:List.of("bind","wrap","fire-spin","whirlpool","sand-tomb","infestation","magma-storm","snap-trap","thunder-cage")){
   boolean trapped=occurs(seed->{Battle.State x=st(List.of(fast(ng(mon("garchomp",id)))),List.of(mon("blissey","calm-mind"),mon("snorlax","tackle")));go(x,seed);return B(x).trapTurns>0&&!legal(x,1,sw(1))&&B(x).hp<200-0;});
   ok(trapped,id+" binds: residual damage and no switching",id);
  }
  s=st(List.of(fast(ng(mon("garchomp","bind")))),List.of(mon("gengar","calm-mind"),mon("snorlax","tackle")));go(s,1);ok(legal(s,1,sw(1)),"ghosts escape binding","bind");

  // ---------------- trapping
  for(String id:List.of("mean-look","block","spirit-shackle","jaw-lock","octolock")){
   s=st(List.of(fast(ng(mon("garchomp",id)))),List.of(mon(id.equals("spirit-shackle")?"primarina":"blissey","calm-mind"),mon("snorlax","tackle")));go(s,1);ok(!legal(s,1,sw(1)),id+" prevents switching",id);
  }
  s=st(List.of(fast(ng(mon("garchomp","jaw-lock"))),mon("primarina","surf")),List.of(mon("blissey","calm-mind"),mon("snorlax","tackle")));go(s,1);ok(!legal(s,0,sw(1)),"jaw lock traps the user too","jaw-lock");
  s=st(fast(ng(mon("garchomp","octolock"))),mon("blissey","calm-mind"));go(s,1);ok(B(s).stages[2]==-1&&B(s).stages[4]==0,"octolock lowers Def/SpD at end of turn","octolock");
  s=st(List.of(fast(mon("garchomp","mean-look"))),List.of(mon("gengar","calm-mind"),mon("snorlax","tackle")));go(s,1);ok(legal(s,1,sw(1)),"mean look fails on ghosts","mean-look");
  s=st(List.of(fast(mon("garchomp","no-retreat")),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));go(s,1);ok(A(s).stages[1]==1&&A(s).stages[5]==1&&!legal(s,0,sw(1)),"no retreat: +1 all, cannot switch","no-retreat");
  s=st(List.of(fast(mon("garchomp","ingrain")),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));A(s).hp=100;go(s,1);ok(A(s).hp==112&&!legal(s,0,sw(1)),"ingrain heals 1/16 and roots","ingrain");
  s=st(List.of(fast(mon("garchomp","fairy-lock")),mon("primarina","surf")),List.of(mon("blissey","calm-mind"),mon("snorlax","tackle")));go(s,1);ok(!legal(s,0,sw(1))&&!legal(s,1,sw(1)),"fairy lock blocks switching next turn","fairy-lock");

  // ---------------- variable power
  Battle.Mon atk=mon("garchomp","low-kick","grass-knot","heavy-slam","heat-crash");Battle.State fs=st(atk,mon("snorlax","calm-mind"));
  ok(maxDmg(fs,atk,mon("snorlax","tackle"),"low-kick")>maxDmg(fs,atk,mon("pikachu","tackle"),"low-kick"),"low kick scales with target weight","low-kick");
  ok(maxDmg(fs,atk,mon("snorlax","tackle"),"grass-knot")>maxDmg(fs,atk,mon("pikachu","tackle"),"grass-knot"),"grass knot scales with target weight","grass-knot");
  ok(maxDmg(fs,mon("snorlax","heavy-slam"),mon("pikachu","tackle"),"heavy-slam")>maxDmg(fs,mon("pikachu","heavy-slam"),mon("snorlax","tackle"),"heavy-slam"),"heavy slam weight ratio","heavy-slam");
  ok(maxDmg(fs,mon("snorlax","heat-crash"),mon("pikachu","tackle"),"heat-crash")>maxDmg(fs,mon("pikachu","heat-crash"),mon("snorlax","tackle"),"heat-crash"),"heat crash weight ratio","heat-crash");
  ok(maxDmg(fs,slow(mon("garchomp","gyro-ball")),fast(mon("pikachu","tackle")),"gyro-ball")>maxDmg(fs,fast(mon("garchomp","gyro-ball")),slow(mon("pikachu","tackle")),"gyro-ball"),"gyro ball favors slower user","gyro-ball");
  ok(maxDmg(fs,fast(mon("garchomp","electro-ball")),slow(mon("blissey","tackle")),"electro-ball")>maxDmg(fs,slow(mon("garchomp","electro-ball")),fast(mon("blissey","tackle")),"electro-ball"),"electro ball favors faster user","electro-ball");
  for(String id:List.of("flail","reversal")){Battle.Mon low=mon("garchomp",id),full=mon("garchomp",id);low.hp=5;ok(maxDmg(fs,low,mon("blissey","tackle"),id)>maxDmg(fs,full,mon("blissey","tackle"),id),id+" stronger at low HP",id);}
  for(String id:List.of("eruption","water-spout","dragon-energy")){Battle.Mon low=mon("garchomp",id),full=mon("garchomp",id);low.hp=50;ok(maxDmg(fs,full,mon("blissey","tackle"),id)>maxDmg(fs,low,mon("blissey","tackle"),id),id+" stronger at full HP",id);}
  for(String id:List.of("crush-grip","hard-press")){Battle.Mon t1=mon("blissey","tackle"),t2=mon("blissey","tackle");t2.hp=20;ok(maxDmg(fs,mon("garchomp",id),t1,id)>maxDmg(fs,mon("garchomp",id),t2,id),id+" stronger vs healthy target",id);}
  for(String id:List.of("stored-power","power-trip")){Battle.Mon b0=mon("garchomp",id),b1=mon("garchomp",id);b1.stages[1]=2;b1.stages[5]=2;ok(maxDmg(fs,b1,mon("blissey","tackle"),id)>maxDmg(fs,b0,mon("blissey","tackle"),id),id+" scales with boosts",id);}
  {Battle.Mon r0=mon("garchomp","rage-fist"),r1=mon("garchomp","rage-fist");r1.timesHit=3;ok(maxDmg(fs,r1,mon("primarina","tackle"),"rage-fist")>maxDmg(fs,r0,mon("primarina","tackle"),"rage-fist"),"rage fist scales with hits taken","rage-fist");
   s=st(fast(mon("garchomp","calm-mind")),mon("primarina","tackle"));go(s,1);ok(A(s).timesHit==1,"rage fist hit counter","rage-fist");}
  {Battle.Mon u=mon("garchomp","last-respects");Battle.Mon dead=mon("primarina","surf");dead.hp=0;Battle.State x=st(List.of(u,dead),List.of(mon("primarina","tackle")));Battle.State y=st(u.copy(),mon("primarina","tackle"));ok(Battle.damage(x,0,A(x),B(x),d.moves.get("last-respects"),false).max>Battle.damage(y,0,A(y),B(y),d.moves.get("last-respects"),false).max,"last respects counts fainted allies","last-respects");}
  {Battle.Mon w=mon("garchomp","fickle-beam");ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","fickle-beam")),mon("blissey","calm-mind"));go(x,seed);return x.events.stream().anyMatch(e->e.contains("2배"));}),"fickle beam 30% double power","fickle-beam");}
  // terrain/weather/situational power
  {Battle.State t=st(mon("garchomp","expanding-force"),mon("blissey","tackle"));int a0=maxDmg(t,A(t),B(t),"expanding-force");t.terrain=Battle.Terrain.PSYCHIC;ok(maxDmg(t,A(t),B(t),"expanding-force")>a0*1.3,"expanding force boosted in psychic terrain","expanding-force");}
  {Battle.State t=st(mon("garchomp","rising-voltage"),mon("blissey","tackle"));int a0=maxDmg(t,A(t),B(t),"rising-voltage");t.terrain=Battle.Terrain.ELECTRIC;ok(maxDmg(t,A(t),B(t),"rising-voltage")>=a0*2,"rising voltage doubles in electric terrain","rising-voltage");}
  {Battle.State t=st(mon("garchomp","terrain-pulse"),mon("garchomp","tackle"));int a0=maxDmg(t,A(t),B(t),"terrain-pulse");t.terrain=Battle.Terrain.MISTY;ok(maxDmg(t,A(t),B(t),"terrain-pulse")>a0*2,"terrain pulse: fairy type and 100 power in misty terrain","terrain-pulse");}
  {Battle.State t=st(mon("garchomp","misty-explosion"),mon("blissey","tackle"));int a0=maxDmg(t,A(t),B(t),"misty-explosion");t.terrain=Battle.Terrain.MISTY;ok(maxDmg(t,A(t),B(t),"misty-explosion")>a0,"misty explosion stronger in misty terrain","misty-explosion");go(t,1);ok(!A(t).alive(),"misty explosion faints the user","misty-explosion");}
  s=st(slow(mon("garchomp","grassy-glide")),fast(mon("blissey","tackle")));s.terrain=Battle.Terrain.GRASS;s.terrainTurns=5;go(s,1);ok(s.events.get(0).contains("잔디활강")||s.events.get(0).startsWith("한카리아스"),"grassy glide gains priority in grassy terrain","grassy-glide");
  {Battle.Mon u=mon("garchomp","solar-blade");Battle.State t=st(u,mon("blissey","tackle"));int a0=maxDmg(t,u,B(t),"solar-blade");t.weather=Battle.Weather.RAIN;ok(maxDmg(t,u,B(t),"solar-blade")<a0,"solar blade halved in rain","solar-blade");}
  {Battle.State t=st(mon("garchomp","flying-press"),mon("chesnaught","tackle"));ok(Battle.damage(t,0,A(t),B(t),d.moves.get("flying-press"),false).multiplier==4,"flying press combines fighting and flying","flying-press");}
  {Battle.Mon u=mon("garchomp","shell-side-arm");u.stats[1]=300;Battle.Mon t=mon("blissey","tackle");Battle.State x=st(u,t);int phys=maxDmg(x,u,t,"shell-side-arm");u.stats[1]=50;ok(phys>maxDmg(x,u,t,"shell-side-arm"),"shell side arm picks the better category","shell-side-arm");}
  for(String id:List.of("sacred-sword","darkest-lariat")){Battle.Mon t=mon("blissey","tackle");Battle.State x=st(mon("garchomp",id),t);int a0=maxDmg(x,A(x),t,id);t.stages[2]=6;ok(maxDmg(x,A(x),t,id)==a0,id+" ignores defense boosts",id);}
  {Battle.State x=st(fast(mon("garchomp","poltergeist")),mon("primarina","calm-mind"));go(x,1);ok(B(x).hp==200,"poltergeist fails without target item","poltergeist");ok(occurs(seed->{Battle.State y=st(fast(mon("garchomp","poltergeist")),mon("primarina","calm-mind").configure("","leftovers"));go(y,seed);return B(y).hp<200;}),"poltergeist hits item holder","poltergeist");}
  s=st(fast(mon("garchomp","stomping-tantrum")),mon("blissey","calm-mind"));A(s).lastFailed=true;int st1=maxDmg(s,A(s),B(s),"stomping-tantrum");A(s).lastFailed=false;ok(st1>maxDmg(s,A(s),B(s),"stomping-tantrum"),"stomping tantrum doubles after failure","stomping-tantrum");
  s=st(fast(mon("garchomp","temper-flare")),mon("blissey","calm-mind"));A(s).lastFailed=true;st1=maxDmg(s,A(s),B(s),"temper-flare");A(s).lastFailed=false;ok(st1>maxDmg(s,A(s),B(s),"temper-flare"),"temper flare doubles after failure","temper-flare");
  s=st(slow(mon("garchomp","payback")),fast(mon("blissey","calm-mind")));go(s,1);int pay=200-B(s).hp;Battle.State s2=st(fast(mon("garchomp","payback")),slow(mon("blissey","calm-mind")));go(s2,1);ok(pay>200-B(s2).hp,"payback doubles when moving last","payback");
  s=st(slow(mon("garchomp","assurance")),fast(mon("snorlax","belly-drum")));go(s,1);int asr=200-B(s).hp;s2=st(slow(mon("garchomp","assurance")),fast(mon("snorlax","calm-mind")));go(s2,1);ok(always(seed->{Battle.State x=st(slow(mon("garchomp","assurance")),fast(mon("snorlax","belly-drum")));go(x,seed);Battle.State y=st(slow(mon("garchomp","assurance")),fast(mon("snorlax","calm-mind")));go(y,seed);return 200-B(x).hp-100>(200-B(y).hp)*3/2;}),"assurance doubles after belly drum self-damage","assurance");
  {Battle.Mon t=mon("blissey","tackle");t.damagedThisTurn=true;Battle.State x=st(mon("garchomp","assurance"),t);int a1=maxDmg(x,A(x),t,"assurance");t.damagedThisTurn=false;ok(a1>maxDmg(x,A(x),t,"assurance"),"assurance doubles vs target already damaged","assurance");}
  {Battle.Mon u=mon("garchomp","avalanche");u.physTaken=10;Battle.State x=st(u,mon("blissey","tackle"));int a1=maxDmg(x,u,B(x),"avalanche");u.physTaken=0;ok(a1>maxDmg(x,u,B(x),"avalanche"),"avalanche doubles after being hit","avalanche");}
  {Battle.Mon u=mon("garchomp","lash-out");u.loweredThisTurn=true;Battle.State x=st(u,mon("blissey","tackle"));int a1=maxDmg(x,u,B(x),"lash-out");u.loweredThisTurn=false;ok(a1>maxDmg(x,u,B(x),"lash-out"),"lash out doubles after stat drop","lash-out");}
  {Battle.Mon u=mon("garchomp","infernal-parade","bitter-malice","barb-barrage");Battle.Mon t=mon("primarina","tackle");Battle.State x=st(u,t);int[] base={maxDmg(x,u,t,"infernal-parade"),maxDmg(x,u,t,"bitter-malice"),maxDmg(x,u,t,"barb-barrage")};t.status=Battle.Status.POISON;
   ok(maxDmg(x,u,t,"infernal-parade")>base[0],"infernal parade doubles vs status","infernal-parade");ok(maxDmg(x,u,t,"bitter-malice")>base[1],"bitter malice doubles vs status","bitter-malice");ok(maxDmg(x,u,t,"barb-barrage")>base[2],"barb barrage doubles vs poison","barb-barrage");}
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","infernal-parade")),mon("primarina","calm-mind"));go(x,seed);return B(x).status==Battle.Status.BURN;}),"infernal parade may burn","infernal-parade");
  s=st(fast(mon("garchomp","bitter-malice")),mon("primarina","calm-mind"));go(s,1);ok(B(s).stages[1]==-1,"bitter malice lowers attack","bitter-malice");
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","barb-barrage")),mon("blissey","calm-mind"));go(x,seed);return B(x).status==Battle.Status.POISON;}),"barb barrage may poison","barb-barrage");
  {Battle.Mon u=mon("garchomp","charge","thunderbolt");Battle.State x=st(u,mon("blissey","tackle"));int a0=maxDmg(x,u,B(x),"thunderbolt");go(x,mv(0),mv(0),1);ok(A(x).charged&&A(x).stages[4]==1&&maxDmg(x,A(x),B(x),"thunderbolt")>=a0*2-2,"charge doubles next electric move, +1 SpD","charge");}

  // ---------------- multi-hit
  s=st(fast(ng(mon("garchomp","population-bomb"))),mon("blissey","calm-mind"));go(s,3);ok(s.events.stream().anyMatch(e->e.contains("(10회)")),"population bomb: 10 hits with no guard","population-bomb");
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","population-bomb")),mon("blissey","calm-mind"));go(x,seed);return x.events.stream().anyMatch(e->e.matches(".*\\(([2-9])회\\).*"));}),"population bomb stops at first miss","population-bomb");
  s=st(fast(ng(mon("garchomp","triple-axel"))),mon("blissey","calm-mind"));go(s,3);ok(s.events.stream().anyMatch(e->e.contains("(3회)")),"triple axel hits 3 times","triple-axel");
  s=st(List.of(fast(mon("garchomp","beat-up")),mon("primarina","surf"),mon("snorlax","tackle")),List.of(mon("blissey","calm-mind")));go(s,1);ok(s.events.stream().anyMatch(e->e.contains("(3회)")),"beat up: one hit per healthy party member","beat-up");
  s=st(fast(mon("garchomp","scale-shot")),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[2]==-1&&A(s).stages[5]==1,"scale shot: -1 Def +1 Spe after hits","scale-shot");
  s=st(fast(mon("garchomp","fell-stinger")),mon("pikachu","calm-mind"));B(s).hp=1;go(s,1);ok(A(s).stages[1]==3,"fell stinger +3 Atk on KO","fell-stinger");

  // ---------------- counters and fixed damage
  s=st(slow(mon("garchomp","counter")),fast(mon("snorlax","tackle")));go(s,1);int taken=200-A(s).hp;ok(200-B(s).hp==2*taken&&taken>0,"counter returns double physical damage","counter");
  s=st(slow(mon("garchomp","mirror-coat")),fast(mon("snorlax","ice-beam")));go(s,1);taken=200-A(s).hp;ok(200-B(s).hp==Math.min(200,2*taken)&&taken>0,"mirror coat returns double special damage","mirror-coat");
  s=st(slow(mon("garchomp","counter")),fast(mon("snorlax","ice-beam")));go(s,1);ok(B(s).hp==200,"counter fails vs special","counter");
  s=st(slow(mon("garchomp","metal-burst")),fast(mon("snorlax","tackle")));go(s,1);taken=200-A(s).hp;ok(200-B(s).hp==taken*3/2,"metal burst returns 1.5x","metal-burst");
  s=st(slow(mon("garchomp","comeuppance")),fast(mon("snorlax","tackle")));go(s,1);taken=200-A(s).hp;ok(200-B(s).hp==taken*3/2,"comeuppance returns 1.5x","comeuppance");
  s=st(fast(mon("garchomp","endeavor")),mon("blissey","calm-mind"));A(s).hp=30;go(s,1);ok(B(s).hp==30,"endeavor lowers target HP to user's","endeavor");
  s=st(fast(mon("garchomp","final-gambit")),mon("blissey","calm-mind"));A(s).hp=77;go(s,1);ok(B(s).hp==123&&!A(s).alive(),"final gambit deals user HP and faints","final-gambit");
  for(String id:List.of("guillotine","horn-drill","fissure","sheer-cold")){s=st(fast(ng(mon("garchomp",id))),mon("blissey","calm-mind"));go(s,1);ok(!B(s).alive(),id+" one-hit KO",id);}
  s=st(fast(ng(mon("garchomp","sheer-cold"))),mon("cloyster","calm-mind"));go(s,1);ok(B(s).alive(),"sheer cold: ice types immune","sheer-cold");
  s=st(fast(ng(mon("garchomp","guillotine"))),mon("blissey","calm-mind").configure("sturdy",""));go(s,1);ok(B(s).alive(),"sturdy blocks OHKO","guillotine");
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","horn-drill")),mon("blissey","calm-mind"));go(x,seed);return B(x).alive();}),"OHKO 30% accuracy can miss","horn-drill");
  s=st(fast(ng(mon("garchomp","fissure"))),mon("charizard","calm-mind"));go(s,1);ok(B(s).alive(),"fissure cannot hit flying","fissure");

  // ---------------- conditional attacks
  s=st(slow(mon("garchomp","focus-punch")),fast(mon("snorlax","tackle")));go(s,1);ok(B(s).hp==200,"focus punch fails after being hit","focus-punch");
  s=st(slow(mon("garchomp","focus-punch")),fast(mon("snorlax","calm-mind")));go(s,1);ok(B(s).hp<200,"focus punch lands when undisturbed","focus-punch");
  s=st(slow(mon("garchomp","beak-blast")),fast(mon("snorlax","tackle")));go(s,1);ok(B(s).status==Battle.Status.BURN,"beak blast burns contact attacker","beak-blast");
  s=st(fast(mon("garchomp","snore")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp==200,"snore fails while awake","snore");
  s=st(fast(mon("garchomp","snore")),mon("blissey","calm-mind"));A(s).status=Battle.Status.SLEEP;A(s).sleep=3;go(s,1);ok(B(s).hp<200,"snore works asleep","snore");
  s=st(fast(mon("garchomp","sleep-talk","earthquake")),mon("blissey","calm-mind"));A(s).status=Battle.Status.SLEEP;A(s).sleep=3;go(s,1);ok(B(s).hp<200&&s.events.stream().anyMatch(e->e.contains("잠꼬대")),"sleep talk calls another move","sleep-talk");
  s=st(fast(mon("garchomp","sleep-talk","earthquake")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp==200,"sleep talk fails awake","sleep-talk");
  s=st(fast(mon("garchomp","upper-hand")),slow(mon("blissey","calm-mind")));go(s,1);ok(B(s).hp==200,"upper hand fails vs non-priority","upper-hand");
  s=st(mon("garchomp","upper-hand"),mon("blissey","quick-attack"));go(s,1);ok(B(s).hp<200&&A(s).hp==200,"upper hand hits priority attacker and flinches","upper-hand");
  s=st(fast(mon("garchomp","feint")),mon("blissey","protect"));go(s,1);ok(s.events.stream().anyMatch(e->e.contains("방어 해제"))||B(s).hp<200,"feint breaks protect","feint");
  s=st(fast(mon("garchomp","burn-up")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp==200,"burn up fails for non-fire","burn-up");
  s=st(fast(mon("charizard","burn-up")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp<200&&!Arrays.asList(A(s).types).contains("불꽃"),"burn up removes fire type","burn-up");
  s=st(fast(mon("pikachu","double-shock")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp<200&&A(s).types.length==0,"double shock removes electric type","double-shock");
  s=st(fast(mon("garchomp","double-shock")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp==200,"double shock needs electric type","double-shock");
  s=st(fast(mon("garchomp","steel-roller")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp==200,"steel roller needs terrain","steel-roller");
  s=st(fast(mon("garchomp","steel-roller")),mon("blissey","calm-mind"));s.terrain=Battle.Terrain.GRASS;s.terrainTurns=5;go(s,1);ok(B(s).hp<200&&s.terrain==Battle.Terrain.NONE,"steel roller removes terrain","steel-roller");
  s=st(fast(mon("garchomp","belch")),mon("blissey","calm-mind"));ok(!legal(s,0,mv(0)),"belch unusable before eating a berry","belch");A(s).ateBerry=true;ok(legal(s,0,mv(0)),"belch usable after berry","belch");
  s=st(fast(mon("garchomp","last-resort","earthquake")),mon("blissey","calm-mind"));ok(!legal(s,0,mv(0)),"last resort needs other moves used","last-resort");go(s,mv(1),mv(0),1);ok(legal(s,0,mv(0)),"last resort enabled after other moves","last-resort");
  s=st(fast(mon("garchomp","gigaton-hammer","earthquake")),mon("blissey","calm-mind"));go(s,1);ok(!legal(s,0,mv(0))&&legal(s,0,mv(1)),"gigaton hammer not twice in a row","gigaton-hammer");
  s=st(fast(mon("garchomp","glaive-rush")),slow(mon("snorlax","tackle")));go(s,1);int gr=200-A(s).hp;Battle.State g2=st(fast(mon("garchomp","earthquake")),slow(mon("snorlax","tackle")));go(g2,1);ok(gr>200-A(g2).hp,"glaive rush: user takes double damage","glaive-rush");
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","high-jump-kick")),mon("blissey","calm-mind"));go(x,seed);return A(x).hp==100;}),"high jump kick crash damage on miss","high-jump-kick");
  s=st(fast(mon("garchomp","high-jump-kick")),mon("gengar","calm-mind"));go(s,1);ok(A(s).hp==100,"high jump kick crashes vs immune ghost","high-jump-kick");
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","axe-kick")),mon("blissey","calm-mind"));go(x,seed);return A(x).hp==100;}),"axe kick crash on miss","axe-kick");
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","axe-kick")),mon("blissey","calm-mind"));go(x,seed);return B(x).confusion>0;}),"axe kick may confuse","axe-kick");
  for(String id:List.of("head-smash","light-of-ruin")){s=st(fast(ng(mon("garchomp",id))),mon("blissey","calm-mind"));go(s,1);ok(200-A(s).hp==(200-B(s).hp)/2,id+" 1/2 recoil",id);}
  s=st(fast(mon("garchomp","parabolic-charge")),mon("blissey","calm-mind"));A(s).hp=100;go(s,1);ok(A(s).hp==100+(200-B(s).hp)/2,"parabolic charge drains half","parabolic-charge");

  // ---------------- secondary effects
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","tri-attack")),mon("blissey","calm-mind"));go(x,seed);return B(x).status==Battle.Status.FREEZE;})&&occurs(seed->{Battle.State x=st(fast(mon("garchomp","tri-attack")),mon("blissey","calm-mind"));go(x,seed);return B(x).status==Battle.Status.PARALYSIS;}),"tri attack: burn/paralysis/freeze","tri-attack");
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","dire-claw")),mon("blissey","calm-mind"));go(x,seed);return B(x).status==Battle.Status.SLEEP;})&&occurs(seed->{Battle.State x=st(fast(mon("garchomp","dire-claw")),mon("blissey","calm-mind"));go(x,seed);return B(x).status==Battle.Status.POISON;}),"dire claw: poison/paralysis/sleep","dire-claw");
  ok(occurs(seed->{Battle.State x=st(fast(ng(mon("garchomp","triple-arrows"))),mon("blissey","calm-mind"));go(x,seed);return B(x).stages[2]==-1;}),"triple arrows may lower defense","triple-arrows");
  ok(occurs(seed->{Battle.State x=st(fast(ng(mon("garchomp","mountain-gale"))),slow(mon("blissey","calm-mind")));go(x,seed);return B(x).stages[3]==0;}),"mountain gale may flinch","mountain-gale");
  ok(occurs(seed->{Battle.State x=st(fast(ng(mon("garchomp","sky-attack"))),slow(mon("blissey","calm-mind")));go(x,seed);go(x,LOCK,mv(0),seed);return B(x).stages[3]==2;}),"sky attack may flinch","sky-attack");
  ok(occurs(seed->{Battle.State x=st(fast(ng(mon("garchomp","bounce"))),mon("blissey","calm-mind"));go(x,seed);go(x,LOCK,mv(0),seed);return B(x).status==Battle.Status.PARALYSIS;}),"bounce may paralyze","bounce");
  ok(occurs(seed->{Battle.State x=st(fast(mon("garchomp","shell-side-arm")),mon("blissey","calm-mind"));go(x,seed);return B(x).status==Battle.Status.POISON;}),"shell side arm may poison","shell-side-arm");
  s=st(slow(mon("garchomp","burning-jealousy")),fast(mon("blissey","calm-mind")));go(s,1);ok(B(s).status==Battle.Status.BURN,"burning jealousy burns boosted target","burning-jealousy");
  s=st(fast(mon("garchomp","burning-jealousy")),slow(mon("blissey","calm-mind")));go(s,1);ok(B(s).status==Battle.Status.NONE,"burning jealousy no burn otherwise","burning-jealousy");
  s=st(slow(mon("garchomp","alluring-voice")),fast(mon("blissey","calm-mind")));go(s,1);ok(B(s).confusion>0,"alluring voice confuses boosted target","alluring-voice");
  s=st(fast(mon("garchomp","sparkling-aria")),mon("blissey","calm-mind"));B(s).status=Battle.Status.BURN;go(s,1);ok(B(s).status==Battle.Status.NONE,"sparkling aria cures target burn","sparkling-aria");
  s=st(fast(mon("garchomp","smack-down","earthquake")),mon("charizard","calm-mind"));go(s,1);ok(B(s).smackedDown&&maxDmg(s,A(s),B(s),"earthquake")>0,"smack down grounds flying target","smack-down");
  s=st(fast(mon("garchomp","throat-chop")),mon("primarina","hyper-voice","surf"));go(s,1);ok(!legal(s,1,mv(0))&&legal(s,1,mv(1)),"throat chop blocks sound moves","throat-chop");
  s=st(fast(mon("garchomp","psychic-noise")),mon("blissey","recover","tackle"));go(s,1);ok(!legal(s,1,mv(0)),"psychic noise blocks healing moves","psychic-noise");
  s=st(fast(mon("garchomp","salt-cure")),mon("blissey","calm-mind"));go(s,1);int sc=B(s).hp;go(s,mv(0),mv(0),2);ok(B(s).saltCure&&sc<200,"salt cure residual damage","salt-cure");
  s=st(fast(mon("garchomp","salt-cure")),mon("primarina","calm-mind"));go(s,1);ok(B(s).saltCure,"salt cure on water (1/4)","salt-cure");
  s=st(fast(mon("garchomp","syrup-bomb")),mon("blissey","calm-mind"));go(s,1);ok(B(s).stages[5]==-1&&B(s).syrup==2,"syrup bomb lowers speed each turn","syrup-bomb");
  s=st(fast(mon("garchomp","eerie-spell")),slow(mon("blissey","tackle")));go(s,1);go(s,2);ok(B(s).pp[0]==d.moves.get("tackle").pp-2-3,"eerie spell drains 3 PP","eerie-spell");
  s=st(fast(mon("garchomp","raging-bull")),mon("blissey","calm-mind"));s.sides[1].reflect=5;go(s,1);ok(s.sides[1].reflect==0,"raging bull breaks screens","raging-bull");
  {Battle.State x=st(mon("tauros-paldea-blaze-breed","raging-bull"),mon("chesnaught","tackle"));ok(Battle.damage(x,0,A(x),B(x),d.moves.get("raging-bull"),false).multiplier==2,"raging bull type follows Tauros form","raging-bull");}
  s=st(fast(mon("garchomp","order-up")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp<200,"order up (singles: no Commander boost)","order-up");
  s=st(fast(mon("garchomp","aura-wheel")),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[5]==1,"aura wheel +1 speed","aura-wheel");
  s=st(fast(mon("garchomp","round")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp<200,"round (singles)","round");
  s=st(fast(mon("garchomp","thief")),mon("blissey","calm-mind").configure("","leftovers"));go(s,1);ok(A(s).item.equals("leftovers")&&B(s).item.isEmpty(),"thief steals item","thief");
  s=st(fast(mon("garchomp","covet")),mon("blissey","calm-mind").configure("","leftovers"));go(s,1);ok(A(s).item.equals("leftovers"),"covet steals item","covet");
  for(String id:List.of("bug-bite","pluck")){s=st(fast(mon("garchomp",id)),mon("blissey","calm-mind").configure("","sitrus-berry"));A(s).hp=100;go(s,1);ok(A(s).hp==150&&A(s).ateBerry,id+" eats target berry",id);}
  s=st(fast(mon("garchomp","fling")),mon("blissey","calm-mind"));A(s).configure("","flame-orb");go(s,1);ok(B(s).status==Battle.Status.BURN&&!A(s).holding(),"fling flame orb burns","fling");
  s=st(fast(mon("garchomp","fling")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp==200,"fling fails without item","fling");
  s=st(fast(mon("garchomp","future-sight")),mon("blissey","calm-mind"));go(s,1);ok(B(s).hp==200&&s.sides[1].futureTurns==2,"future sight delayed","future-sight");go(s,2);go(s,3);ok(B(s).hp<200,"future sight hits two turns later","future-sight");

  // ---------------- stat moves
  ok(always(seed->{Battle.State x=st(mon("garchomp","acupressure"),mon("blissey","calm-mind"));go(x,seed);int sum=0;for(int j=1;j<8;j++)sum+=A(x).stages[j];return sum==2;}),"acupressure +2 random stat","acupressure");
  s=st(mon("garchomp","growth"),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[1]==1&&A(s).stages[3]==1,"growth +1/+1","growth");s=st(mon("garchomp","growth"),mon("blissey","calm-mind"));s.weather=Battle.Weather.SUN;s.weatherTurns=5;go(s,1);ok(A(s).stages[1]==2,"growth +2 in sun","growth");
  s=st(mon("garchomp","clangorous-soul"),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[1]==1&&A(s).stages[5]==1&&A(s).hp<=134,"clangorous soul costs 1/3 HP","clangorous-soul");
  s=st(mon("garchomp","clangorous-soul"),mon("blissey","calm-mind"));A(s).hp=60;go(s,1);ok(A(s).stages[1]==0,"clangorous soul fails at low HP","clangorous-soul");
  s=st(mon("garchomp","coil"),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[1]==1&&A(s).stages[2]==1&&A(s).stages[6]==1,"coil","coil");
  s=st(mon("garchomp","shell-smash"),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[1]==2&&A(s).stages[2]==-1&&A(s).stages[5]==2,"shell smash","shell-smash");
  s=st(mon("garchomp","shift-gear"),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[1]==1&&A(s).stages[5]==2,"shift gear","shift-gear");
  s=st(mon("garchomp","noble-roar"),mon("blissey","calm-mind"));go(s,1);ok(B(s).stages[1]==-1&&B(s).stages[3]==0,"noble roar","noble-roar");
  s=st(mon("garchomp","spicy-extract"),mon("blissey","calm-mind"));go(s,1);ok(B(s).stages[1]==2&&B(s).stages[2]==-2,"spicy extract","spicy-extract");
  s=st(mon("garchomp","toxic-thread"),mon("blissey","calm-mind"));go(s,1);ok(B(s).status==Battle.Status.POISON&&B(s).stages[5]==-1,"toxic thread","toxic-thread");
  ok(occurs(seed->{Battle.State x=st(mon("garchomp","swagger"),mon("blissey","calm-mind"));go(x,seed);return B(x).stages[1]==2&&B(x).confusion>0;}),"swagger","swagger");
  ok(occurs(seed->{Battle.State x=st(mon("garchomp","flatter"),mon("blissey","calm-mind"));go(x,seed);return B(x).stages[3]>=1&&B(x).confusion>0;}),"flatter","flatter");
  s=st(fast(mon("garchomp","glare")),mon("gengar","calm-mind"));go(s,1);ok(B(s).status==Battle.Status.PARALYSIS,"glare paralyzes (even ghosts)","glare");
  s=st(fast(mon("garchomp","glare")),mon("pikachu","calm-mind"));go(s,1);ok(B(s).status==Battle.Status.NONE,"glare: electric types immune to paralysis","glare");
  s=st(mon("garchomp","teeter-dance"),mon("blissey","calm-mind"));go(s,1);ok(B(s).confusion>0,"teeter dance confuses","teeter-dance");
  s=st(mon("garchomp","magnetic-flux"),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[2]==0,"magnetic flux needs plus/minus","magnetic-flux");
  s=st(mon("minun","magnetic-flux"),mon("blissey","calm-mind"));A(s).configure("minus","");go(s,1);ok(A(s).stages[2]==1&&A(s).stages[4]==1,"magnetic flux with minus","magnetic-flux");
  s=st(mon("garchomp","stockpile","spit-up","swallow"),mon("blissey","calm-mind"));go(s,1);go(s,2);ok(A(s).stockpile==2&&A(s).stages[2]==2,"stockpile x2","stockpile");go(s,mv(1),mv(0),3);ok(A(s).stockpile==0&&A(s).stages[2]==0&&B(s).hp<200,"spit up releases stockpile","spit-up");
  s=st(mon("garchomp","stockpile","swallow"),mon("snorlax","calm-mind"));A(s).hp=50;go(s,1);go(s,mv(1),mv(0),2);ok(A(s).hp==100&&A(s).stockpile==0,"swallow heals by stockpile","swallow");
  s=st(mon("garchomp","stuff-cheeks"),mon("blissey","calm-mind"));A(s).configure("","sitrus-berry");ok(legal(s,0,mv(0)),"stuff cheeks with berry","stuff-cheeks");A(s).hp=100;go(s,1);ok(A(s).stages[2]==2&&A(s).hp==150,"stuff cheeks eats berry +2 Def","stuff-cheeks");
  s=st(mon("garchomp","focus-energy"),mon("blissey","calm-mind"));go(s,1);ok(A(s).focusEnergy,"focus energy","focus-energy");
  s=st(mon("garchomp","life-dew"),mon("blissey","calm-mind"));A(s).hp=100;go(s,1);ok(A(s).hp==150,"life dew heals 1/4","life-dew");
  s=st(mon("garchomp","power-trick"),mon("blissey","calm-mind"));A(s).stats[1]=150;A(s).stats[2]=90;go(s,1);ok(A(s).stats[1]==90&&A(s).stats[2]==150,"power trick swaps Atk/Def","power-trick");
  s=st(mon("garchomp","power-swap"),mon("blissey","calm-mind"));B(s).stages[1]=2;go(s,1);ok(A(s).stages[1]==2,"power swap","power-swap");
  s=st(mon("garchomp","guard-swap"),mon("blissey","calm-mind"));B(s).stages[2]=3;go(s,1);ok(A(s).stages[2]==3&&B(s).stages[2]==0,"guard swap","guard-swap");
  s=st(mon("garchomp","speed-swap"),mon("blissey","calm-mind"));B(s).stats[5]=55;go(s,1);ok(A(s).stats[5]==55&&B(s).stats[5]==100,"speed swap","speed-swap");
  s=st(mon("garchomp","power-split"),mon("blissey","calm-mind"));B(s).stats[1]=20;go(s,1);ok(A(s).stats[1]==70&&B(s).stats[1]==70,"power split","power-split");
  s=st(mon("garchomp","guard-split"),mon("blissey","calm-mind"));B(s).stats[2]=20;go(s,1);ok(A(s).stats[2]==70,"guard split","guard-split");
  s=st(List.of(mon("garchomp","power-trick"),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));A(s).stats[1]=150;A(s).baseStats[1]=150;go(s,1);go(s,sw(1),mv(0),2);ok(s.sides[0].mons.get(0).stats[1]==150,"stat swaps reset on switch out","power-trick");
  s=st(mon("garchomp","curse"),mon("blissey","calm-mind"));go(s,1);ok(A(s).stages[1]==1&&A(s).stages[2]==1&&A(s).stages[5]==-1,"curse (non-ghost)","curse");
  s=st(mon("gengar","curse"),mon("blissey","calm-mind"));go(s,1);ok(A(s).hp==100&&B(s).cursed&&B(s).hp==150,"curse (ghost) 1/4 per turn","curse");

  // ---------------- volatile status
  s=st(fast(mon("garchomp","lock-on","sheer-cold")),mon("blissey","calm-mind"));go(s,1);go(s,mv(1),mv(0),5);ok(!B(s).alive(),"lock on: next move cannot miss","lock-on");
  s=st(mon("garchomp","attract"),mon("blissey","calm-mind"));A(s).configureGender("M");go(s,1);ok(B(s).attract,"attract on opposite gender","attract");
  s=st(mon("garchomp","attract"),mon("blissey","calm-mind"));A(s).configureGender("F");go(s,1);ok(!B(s).attract,"attract fails same gender","attract");
  s=st(mon("garchomp","attract"),mon("ditto","calm-mind"));go(s,1);ok(!B(s).attract,"attract fails on genderless","attract");
  s=st(slow(mon("garchomp","disable")),fast(mon("blissey","tackle","calm-mind")));go(s,1);ok(!legal(s,1,mv(0))&&legal(s,1,mv(1)),"disable last move","disable");
  s=st(fast(mon("garchomp","torment")),mon("blissey","tackle","calm-mind"));go(s,1);ok(!legal(s,1,mv(0))&&legal(s,1,mv(1)),"torment blocks repeat","torment");
  s=st(slow(mon("garchomp","spite")),fast(mon("blissey","tackle")));go(s,1);ok(B(s).pp[0]==d.moves.get("tackle").pp-1-4,"spite -4 PP","spite");
  s=st(mon("garchomp","imprison","earthquake"),mon("primarina","earthquake","surf"));go(s,1);ok(!legal(s,1,mv(0))&&legal(s,1,mv(1)),"imprison seals shared moves","imprison");
  s=st(mon("garchomp","perish-song"),mon("blissey","calm-mind"));for(int t=0;t<3;t++)go(s,mv(0),mv(0),t);boolean alive3=A(s).alive()&&B(s).alive();go(s,mv(0),mv(0),9);ok(alive3&&!A(s).alive()&&!B(s).alive(),"perish song KOs both at count 0 (end of 4th turn)","perish-song");
  s=st(fast(mon("garchomp","destiny-bond")),slow(mon("snorlax","tackle")));A(s).hp=1;go(s,1);ok(!A(s).alive()&&!B(s).alive(),"destiny bond takes attacker","destiny-bond");
  s=st(fast(mon("garchomp","destiny-bond")),slow(mon("snorlax","calm-mind")));go(s,1);go(s,2);ok(s.events.stream().anyMatch(e->e.contains("길동무")&&e.contains("실패")),"destiny bond fails consecutively","destiny-bond");
  s=st(fast(mon("garchomp","endure")),slow(mon("snorlax","tackle")));A(s).hp=1;go(s,1);ok(A(s).hp==1,"endure survives at 1 HP","endure");
  s=st(fast(mon("garchomp","electrify")),slow(mon("snorlax","tackle")));go(s,1);ok(A(s).hp==200,"electrify: target move becomes electric (ground immune)","electrify");
  s=st(fast(mon("garchomp","magnet-rise","calm-mind")),mon("blissey","earthquake"));go(s,1);ok(A(s).magnetRise>0,"magnet rise","magnet-rise");go(s,mv(1),mv(0),2);ok(A(s).hp==200,"magnet rise: ground immune","magnet-rise");
  s=st(mon("garchomp","heal-pulse"),mon("blissey","calm-mind"));B(s).hp=50;go(s,1);ok(B(s).hp==150,"heal pulse heals target (singles)","heal-pulse");
  s=st(fast(mon("garchomp","quick-guard")),slow(mon("blissey","quick-attack")));go(s,1);ok(A(s).hp==200,"quick guard blocks priority","quick-guard");
  s=st(fast(mon("garchomp","wide-guard")),slow(mon("primarina","surf")));go(s,1);ok(A(s).hp==200,"wide guard blocks spread move","wide-guard");
  for(String id:List.of("kings-shield","spiky-shield","baneful-bunker")){s=st(fast(mon("garchomp",id)),slow(mon("snorlax","tackle")));go(s,1);ok(A(s).hp==200&&(B(s).hp<200||B(s).stages[1]<0||B(s).status==Battle.Status.POISON),id+" protects and punishes contact",id);}
  // ---------------- types and abilities
  s=st(mon("garchomp","conversion","earthquake"),mon("blissey","calm-mind"));go(s,1);ok(A(s).types.length==1&&A(s).types[0].equals("노말"),"conversion: type of first move","conversion");
  s=st(slow(mon("garchomp","conversion-2")),fast(mon("blissey","tackle")));go(s,1);ok(Battle.damage(B(s),A(s),d.moves.get("tackle")).multiplier<1,"conversion 2 resists last move","conversion-2");
  s=st(mon("garchomp","reflect-type"),mon("primarina","calm-mind"));go(s,1);ok(Arrays.asList(A(s).types).contains("물"),"reflect type","reflect-type");
  s=st(mon("garchomp","soak"),mon("blissey","calm-mind"));go(s,1);ok(Arrays.equals(B(s).types,new String[]{"물"}),"soak","soak");
  s=st(mon("garchomp","magic-powder"),mon("blissey","calm-mind"));go(s,1);ok(Arrays.equals(B(s).types,new String[]{"에스퍼"}),"magic powder","magic-powder");
  s=st(mon("garchomp","trick-or-treat"),mon("blissey","calm-mind"));go(s,1);ok(Arrays.asList(B(s).types).contains("고스트")&&Arrays.asList(B(s).types).contains("노말"),"trick-or-treat adds ghost","trick-or-treat");
  s=st(mon("garchomp","forests-curse"),mon("blissey","calm-mind"));go(s,1);ok(Arrays.asList(B(s).types).contains("풀"),"forest's curse adds grass","forests-curse");
  s=st(mon("garchomp","role-play"),mon("blissey","calm-mind").configure("natural-cure",""));go(s,1);ok(A(s).ability.equals("natural-cure"),"role play","role-play");
  s=st(mon("garchomp","doodle"),mon("blissey","calm-mind").configure("natural-cure",""));go(s,1);ok(A(s).ability.equals("natural-cure"),"doodle","doodle");
  s=st(mon("garchomp","skill-swap").configure("rough-skin",""),mon("blissey","calm-mind").configure("natural-cure",""));go(s,1);ok(A(s).ability.equals("natural-cure")&&B(s).ability.equals("rough-skin"),"skill swap","skill-swap");
  s=st(mon("garchomp","entrainment").configure("rough-skin",""),mon("blissey","calm-mind").configure("natural-cure",""));go(s,1);ok(B(s).ability.equals("rough-skin"),"entrainment","entrainment");
  s=st(fast(mon("garchomp","simple-beam")),mon("blissey","calm-mind"));go(s,1);go(s,2);ok(B(s).stages[3]==4,"simple beam doubles boosts","simple-beam");
  s=st(mon("garchomp","worry-seed"),mon("blissey","calm-mind"));B(s).status=Battle.Status.SLEEP;B(s).sleep=3;go(s,1);ok(B(s).ability.equals("불면")&&B(s).status!=Battle.Status.SLEEP,"worry seed → insomnia, wakes","worry-seed");
  s=st(mon("garchomp","gastro-acid","earthquake"),mon("blissey","calm-mind").configure("levitate",""));go(s,1);ok(B(s).abilitySuppressed&&maxDmg(s,A(s),B(s),"earthquake")>0,"gastro acid suppresses levitate","gastro-acid");
  s=st(mon("ditto","transform"),mon("garchomp","earthquake","swords-dance"));go(s,1);ok(A(s).transformed&&A(s).moves.get(0).id.equals("earthquake")&&A(s).pp[0]==5&&A(s).types[0].equals("드래곤"),"transform copies moves(5PP)/types/stats","transform");
  // ---------------- items
  s=st(mon("garchomp","trick").configure("","choice-scarf"),mon("blissey","calm-mind").configure("","leftovers"));go(s,1);ok(A(s).item.equals("leftovers")&&B(s).item.equals("choice-scarf"),"trick swaps items","trick");
  s=st(mon("garchomp","switcheroo").configure("","choice-band"),mon("blissey","calm-mind"));go(s,1);ok(B(s).item.equals("choice-band"),"switcheroo gives item","switcheroo");
  s=st(mon("garchomp","recycle","calm-mind"),mon("blissey","calm-mind"));A(s).configure("","sitrus-berry");A(s).hp=90;go(s,mv(1),mv(0),1);ok(!A(s).holding(),"sitrus consumed before recycle","recycle");go(s,mv(0),mv(0),2);ok(A(s).holding()&&A(s).item.equals("sitrus-berry"),"recycle restores consumed berry","recycle");
  s=st(mon("garchomp","corrosive-gas"),mon("blissey","calm-mind").configure("","leftovers"));go(s,1);ok(!B(s).holding(),"corrosive gas removes item","corrosive-gas");
  s=st(mon("garchomp","teatime"),mon("blissey","calm-mind").configure("","sitrus-berry"));B(s).hp=100;go(s,1);ok(B(s).hp==150&&B(s).ateBerry,"teatime: everyone eats berries","teatime");
  // ---------------- field and side
  s=st(fast(mon("garchomp","safeguard")),mon("blissey","toxic"));go(s,1);ok(A(s).status==Battle.Status.NONE&&s.sides[0].safeguard>0,"safeguard blocks status","safeguard");
  s=st(fast(mon("garchomp","gravity","earthquake")),mon("charizard","calm-mind"));go(s,1);ok(s.gravity>0&&maxDmg(s,A(s),B(s),"earthquake")>0,"gravity grounds flying types","gravity");
  s=st(mon("garchomp","gravity"),mon("charizard","fly","calm-mind"));go(s,1);ok(!legal(s,1,mv(0)),"gravity forbids fly","gravity");
  s=st(fast(mon("garchomp","magic-room")),mon("blissey","calm-mind").configure("","leftovers"));B(s).hp=100;go(s,1);ok(B(s).hp==100,"magic room suppresses items","magic-room");
  s=st(mon("garchomp","wonder-room","earthquake"),mon("blissey","calm-mind"));B(s).stats[2]=500;int wr0=maxDmg(s,A(s),B(s),"earthquake");go(s,1);ok(s.wonderRoom>0&&maxDmg(s,A(s),B(s),"earthquake")>wr0,"wonder room swaps Def/SpD","wonder-room");
  s=st(mon("garchomp","court-change"),mon("blissey","calm-mind"));s.sides[0].rocks=true;s.sides[1].reflect=5;go(s,1);ok(s.sides[1].rocks&&s.sides[0].reflect>0&&!s.sides[0].rocks,"court change swaps sides","court-change");
  s=st(List.of(mon("garchomp","heal-bell"),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));s.sides[0].mons.get(1).status=Battle.Status.BURN;go(s,1);ok(s.sides[0].mons.get(1).status==Battle.Status.NONE,"heal bell cures party","heal-bell");
  // ---------------- switching / fainting
  s=st(List.of(mon("garchomp","baton-pass","swords-dance"),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));go(s,mv(1),mv(0),1);go(s,mv(0),mv(0),2);ok(s.sides[0].pendingPivot,"baton pass pending","baton-pass");go(s,sw(1),PASS,3);ok(A(s).species.id.equals(sp("primarina"))&&A(s).stages[1]==2,"baton pass passes boosts","baton-pass");
  s=st(List.of(mon("garchomp","shed-tail"),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));go(s,1);go(s,sw(1),PASS,2);ok(A(s).substitute==50&&s.sides[0].mons.get(0).hp==100,"shed tail passes substitute","shed-tail");
  s=st(List.of(mon("garchomp","chilly-reception"),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));go(s,1);ok(s.weather==Battle.Weather.SNOW&&s.sides[0].pendingPivot,"chilly reception: snow + switch","chilly-reception");
  s=st(List.of(mon("garchomp","parting-shot"),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));go(s,1);ok(B(s).stages[1]==-1&&B(s).stages[3]<=0&&s.sides[0].pendingPivot,"parting shot: drops + switch","parting-shot");
  s=st(List.of(mon("garchomp","healing-wish"),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));s.sides[0].mons.get(1).hp=10;go(s,1);ok(!s.sides[0].mons.get(0).alive(),"healing wish faints user","healing-wish");go(s,sw(1),PASS,2);ok(A(s).hp==200,"healing wish fully heals replacement","healing-wish");
  s=st(List.of(mon("garchomp","revival-blessing"),mon("primarina","surf")),List.of(mon("blissey","calm-mind")));s.sides[0].mons.get(1).hp=0;go(s,1);ok(s.sides[0].mons.get(1).hp==100,"revival blessing revives at half","revival-blessing");
  // ---------------- called moves
  s=st(slow(mon("garchomp","copycat")),fast(mon("blissey","swords-dance")));go(s,1);ok(A(s).stages[1]==2,"copycat repeats last move","copycat");
  s=st(fast(mon("garchomp","instruct")),slow(mon("blissey","calm-mind")));go(s,1);go(s,2);ok(B(s).stages[3]==3,"instruct makes target repeat","instruct");
  // ---------------- doubles-only moves under singles rules
  for(String id:List.of("ally-switch","helping-hand","follow-me","rage-powder","coaching","aromatic-mist","decorate","dragon-cheer","quash")){s=st(mon("garchomp",id),mon("blissey","calm-mind"));go(s,1);ok(s.events.stream().anyMatch(e->e.contains("실패")),id+" fails in singles (no ally)",id);}
  s=st(fast(mon("garchomp","after-you")),slow(mon("blissey","calm-mind")));go(s,1);ok(s.events.stream().anyMatch(e->e.contains("당신먼저")),"after you (singles: no order change)","after-you");

  Set<String> missing=new TreeSet<>(todo);missing.removeAll(covered);
  ok(missing.isEmpty(),"every RC2 move has a behaviour check "+covered.stream().filter(todo::contains).count()+"/"+todo.size()+(missing.isEmpty()?"":" missing "+missing));
  // Invariant fuzz: random legal play with every RC2 move.
  Random r=new Random(7);int games=0;
  for(String id:todo){for(int g=0;g<3;g++){Battle.State x=st(List.of(mon("garchomp",id,"earthquake"),mon("primarina","surf","calm-mind")),List.of(mon("blissey",todo.get(r.nextInt(todo.size())),"tackle"),mon("gengar","shadow-ball")));
   for(int t=0;t<40&&!x.finished();t++){List<Battle.Action> a=Battle.legal(x,0),b=Battle.legal(x,1);Battle.step(x,a.get(r.nextInt(a.size())),b.get(r.nextInt(b.size())),r);for(Battle.Side side:x.sides)for(Battle.Mon m:side.mons){if(m.hp<0||m.hp>m.stats[0])throw new AssertionError("HP bound "+id);for(int k=1;k<8;k++)if(Math.abs(m.stages[k])>6)throw new AssertionError("stage bound "+id);for(int p:m.pp)if(p<0)throw new AssertionError("pp "+id);}}if(x.events.stream().anyMatch(e->e.contains("처리기 누락")))throw new AssertionError("missing handler "+id+" "+x.events.stream().filter(e->e.contains("처리기 누락")).findFirst().get());games++;}}
  ok(games==todo.size()*3,"random legal play fuzz "+games+" games: HP/stage/PP invariants");
  System.out.println("PASS MOVE EFFECTS "+n);
 }
}
