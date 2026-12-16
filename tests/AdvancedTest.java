import com.rankone.core.*;import java.io.*;import java.util.*;
class AdvancedTest{
 static int n;static void check(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("PASS "+name);n++;}
 static Dex d;static final String P="app/src/main/assets/generated/";
 static Battle.Mon mon(String id,String... moves){List<Dex.Move> ms=new ArrayList<>();for(String m:moves){if(!d.moves.containsKey(m))throw new AssertionError(m);ms.add(d.moves.get(m));}return new Battle.Mon(d.species.get(id),ms,new int[]{180,120,120,120,120,120});}
 static Battle.State state(Battle.Mon a,Battle.Mon b){return new Battle.State(new Battle.Side(List.of(a)),new Battle.Side(List.of(b)));}
 static Battle.Action move(int i){return new Battle.Action(Battle.Action.Kind.MOVE,i);}
 static void turn(Battle.State s,int a,int b){Battle.step(s,move(a),move(b),new Random(8));}
 public static void main(String[] args)throws Exception{
  d=new Dex(new FileInputStream(P+"species.tsv"),new FileInputStream(P+"moves.tsv"));d.loadRules(new FileInputStream(P+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(P+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(P+"champions_moves.tsv"));d.loadForms(new FileInputStream(P+"catalog.tsv"));d.loadNames(new FileInputStream(P+"abilities.tsv"),d.abilities);d.loadNames(new FileInputStream(P+"items.tsv"),d.items);d.loadWeights(new FileInputStream(P+"weights.tsv"));
  long count=d.championsMoves.stream().map(d.moves::get).filter(Objects::nonNull).filter(Battle::supported).count();
  check(d.championsMoves.size()==520&&count>=280,"Champions rules loaded "+count+"/520");
  check(d.moves.values().stream().allMatch(m->m.rule!=null),"all engine moves tagged with coverage");
  check(d.abilities.size()>300&&d.items.size()>1000,"ability and item names loaded");
  check(d.megaOptions(d.species.get("6")).size()>=1,"mega base species linkage");
  var a=mon("445","earthquake");var b=mon("730","moonblast");b.configure("levitate","");check(Battle.damage(a,b,a.moves.get(0)).max==0,"known ability immunity");
  var m=mon("445","earthquake");var target=mon("730","moonblast");int old=Battle.damage(m,target,m.moves.get(0)).max;m.configure("","choice-band");check(Battle.damage(m,target,m.moves.get(0)).max>old,"choice band modifier");
  var s=state(mon("730","rain-dance"),mon("445","swords-dance"));turn(s,0,0);check(s.weather==Battle.Weather.RAIN&&s.weatherTurns==4,"weather turns");
  s=state(mon("730","protect"),mon("445","earthquake"));turn(s,0,0);check(s.sides[0].current().hp==180,"protect execution");
  s=state(mon("445","swords-dance"),mon("730","protect"));turn(s,0,0);check(s.sides[0].current().stages[1]==2,"stat raise");
  s=state(mon("445","stealth-rock"),mon("730","protect"));turn(s,0,0);check(s.sides[1].rocks,"stealth rock");
  s=new Battle.State(new Battle.Side(List.of(mon("445","u-turn"),mon("730","moonblast"))),new Battle.Side(List.of(mon("94","shadow-ball"))));turn(s,0,0);check(s.sides[0].pendingPivot,"pivot pending");long rev=s.turn;Battle.step(s,new Battle.Action(Battle.Action.Kind.SWITCH,1),new Battle.Action(Battle.Action.Kind.PASS,0),new Random(1));check(s.sides[0].current().species.id.equals("730")&&s.turn==rev,"pivot switch without extra turn");
  var megaMon=mon("6","flamethrower");megaMon.configureMega(d,d.megaOptions(megaMon.species).get(0));s=state(megaMon,mon("730","protect"));Battle.step(s,new Battle.Action(Battle.Action.Kind.MEGA_MOVE,0),move(0),new Random(3));check(s.sides[0].megaUsed&&s.sides[0].current().hasMega,"mega once training");
  Identity id=new Identity(d);id.remember("세일렌","730");Observation ob=Observation.parse(d,id,"포켓몬 선출\n세일렌\n누리레느\nHP 90%\n문포스");check(ob.phase==Observation.Phase.PREVIEW&&ob.knownSpecies.contains("730")&&ob.hpPercents.contains(90)&&ob.knownMoves.contains("moonblast"),"OCR evidence parser");
  var h=OpponentInference.hypotheses(d,d.species.get("445"),100,List.of(d.moves.get("earthquake")));check(h.size()>=3&&h.stream().allMatch(x->x.moves.stream().anyMatch(y->y.id.equals("earthquake"))),"unknown opponent scenarios retain observed move");
  var rs=OpponentInference.assess(mon("730","moonblast","surf"),h,50);check(rs.scenarios>=3&&!rs.choices.isEmpty(),"robust scenario evaluation");
  OfflineSession sess=new OfflineSession(List.of(mon("445","earthquake")),List.of(mon("730","moonblast")),true,123);sess.start();long token=sess.revision;check(sess.tick(token,null,30),"offline instance tick");check(!sess.tick(token,null,30),"stale revision rejected");if(sess.phase==OfflineSession.Phase.RUNNING){sess.pause();check(!sess.tick(sess.revision,null,30),"paused instance rejects action");sess.start();}
  sess.stop();check(!sess.tick(sess.revision,null,30),"emergency stop");
  int[] red=new int[256],blue=new int[256];Arrays.fill(red,0xffff0000);Arrays.fill(blue,0xff0000ff);
  var redFp=VisualIdentity.fromArgb(red);var blueFp=VisualIdentity.fromArgb(blue);check(VisualIdentity.Fingerprint.decode(redFp.encode()).hash==redFp.hash,"visual fingerprint serialization");check(VisualIdentity.match(redFp,Map.of("730",List.of(redFp),"445",List.of(blueFp)),Collections.emptySet()).species.equals("730"),"visual multi-feature match");check(VisualIdentity.match(redFp,Map.of("730",List.of(redFp),"445",List.of(redFp)),Collections.emptySet())==null,"visual ambiguity refuses match");check(VisualIdentity.Region.parse("10,20,30,40").w==.3f,"normalized ROI");
  int tested=0;for(String mid:d.championsMoves){Dex.Move mv=d.moves.get(mid);if(mv==null||!Battle.supported(mv))continue;Battle.Mon user=mon("445",mid),enemy=mon("730","protect");Battle.State trial=state(user,enemy);try{for(int k=0;k<4&&!trial.finished();k++)Battle.step(trial,Battle.legal(trial,0).get(0),Battle.legal(trial,1).get(0),new Random(8+k));}catch(Exception e){throw new AssertionError("move "+mid,e);}for(Battle.Side side:trial.sides)for(Battle.Mon mm:side.mons)if(mm.hp<0||mm.hp>mm.stats[0])throw new AssertionError("HP invariant "+mid);tested++;}
  check(tested==count,"all "+tested+" modeled Champions moves execute without exception/HP bounds (not fidelity test)");
  System.out.println("PASS ADVANCED "+n);
 }
}
