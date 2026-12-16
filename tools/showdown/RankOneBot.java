import com.rankone.core.*;
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
/**
 * Bridge process: the Showdown driver (driver.js) sends one decision block on stdin, this process
 * answers one Showdown choice line using the app's own engine (Battle + Strategy).
 * It only receives what a player can know: its own request and the public battle log.
 * Opponent stats are estimated (level 50, base stats, IV 31, no stat points) and unrevealed
 * moves are filled from the app's training kit for that species.
 */
class RankOneBot{
 static Dex d;static final Map<String,Dex.Species> BY_KEY=new HashMap<>();static final Map<String,Dex.Move> MOVE_KEY=new HashMap<>();
 static String key(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");}
 static Dex.Species species(String showdownName){
  String k=key(showdownName);Dex.Species s=BY_KEY.get(k);if(s!=null)return s;
  Dex.Species best=null;for(Map.Entry<String,Dex.Species> e:BY_KEY.entrySet())if(e.getKey().startsWith(k)&&(best==null||e.getKey().length()<key(best.en).length()))best=e.getValue();
  if(best!=null)return best;
  String[] parts=showdownName.split("-");for(int n=parts.length-1;n>=1;n--){s=BY_KEY.get(key(String.join("-",Arrays.copyOf(parts,n))));if(s!=null)return s;}
  return null;
 }
 static int[] estimate(Dex.Species s){int[] a=new int[6];for(int i=0;i<6;i++)a[i]=i==0?(2*s.stats[0]+31)*50/100+60:(2*s.stats[i]+31)*50/100+5;return a;}
 public static void main(String[] args)throws Exception{
  String P=(args.length>0?args[0]:".")+"/app/src/main/assets/generated/";long budget=args.length>1?Long.parseLong(args[1]):250;
  d=new Dex(new FileInputStream(P+"species.tsv"),new FileInputStream(P+"moves.tsv"));d.loadRules(new FileInputStream(P+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(P+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(P+"champions_moves.tsv"));d.loadForms(new FileInputStream(P+"catalog.tsv"));d.loadWeights(new FileInputStream(P+"weights.tsv"));
  for(Dex.Species s:d.species.values())BY_KEY.putIfAbsent(key(s.en),s);for(Dex.Move m:d.moves.values())MOVE_KEY.put(key(m.id),m);
  BufferedReader in=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));PrintStream out=new PrintStream(System.out,true,"UTF-8");
  List<String> block=new ArrayList<>();String line;
  while((line=in.readLine())!=null){
   if(!line.equals("END")){block.add(line);continue;}
   String answer;try{answer=decide(block,budget);}catch(Exception e){answer="default";System.err.println("RankOneBot error: "+e);e.printStackTrace();}
   out.println(answer);block.clear();
  }
 }
 static Map<String,String> kv(List<String> b){Map<String,String> m=new HashMap<>();for(String l:b){int i=l.indexOf(' ');if(i>0&&!l.startsWith("MON")&&!l.startsWith("SIDE"))m.put(l.substring(0,i),l.substring(i+1));}return m;}
 static String decide(List<String> block,long budget){
  Map<String,String> m=kv(block);
  if(m.get("TYPE").equals("preview")){
   List<Dex.Species> mine=new ArrayList<>(),enemy=new ArrayList<>();List<Integer> slot=new ArrayList<>();
   String[] my=m.get("MYTEAM").split("\\|");for(int i=0;i<my.length;i++){Dex.Species s=species(my[i]);if(s!=null){mine.add(s);slot.add(i+1);}}
   for(String e:m.get("OPPTEAM").split("\\|")){Dex.Species s=species(e);if(s!=null)enemy.add(s);}
   int n=Integer.parseInt(m.getOrDefault("PICK","3"));
   if(mine.size()<n||enemy.isEmpty())return "default";
   List<Dex.Species> team=Strategy.select(d,mine,enemy,n);StringBuilder sb=new StringBuilder("team ");
   for(Dex.Species s:team)sb.append(slot.get(mine.indexOf(s)));
   for(int i=1;i<=my.length;i++)if(sb.indexOf(String.valueOf(i),5)<0)sb.append(i);
   return sb.toString();
  }
  // ---- build both sides
  List<List<Battle.Mon>> mons=List.of(new ArrayList<>(),new ArrayList<>());List<List<Integer>> slots=List.of(new ArrayList<>(),new ArrayList<>());int[] active={-1,-1};
  boolean[] pivot=new boolean[2];
  for(String l:block)if(l.startsWith("MON ")){
   String[] f=l.substring(4).split("\\|",-1);int side=Integer.parseInt(f[0]);Dex.Species s=species(f[1]);if(s==null)continue;
   int hp=Integer.parseInt(f[2]),max=Integer.parseInt(f[3]);int[] stats=side==0&&!f[5].equals("-")?parse(f[5]):estimate(s);if(side==0)stats[0]=max;
   List<Dex.Move> mv=new ArrayList<>();if(!f[9].isEmpty())for(String id:f[9].split(",")){Dex.Move x=MOVE_KEY.get(key(id.split(":")[0]));if(x!=null&&!mv.contains(x))mv.add(x);}
   if(side==1)for(Dex.Move x:d.knownMoves(s))if(mv.size()<4&&!mv.contains(x))mv.add(x);
   if(mv.isEmpty())mv.addAll(d.knownMoves(s));if(mv.isEmpty())continue;
   Battle.Mon mon=new Battle.Mon(s,mv,stats);
   if(side==0){for(int i=0;i<mv.size()&&i<mon.pp.length;i++){String[] p=f[9].split(",");for(String q:p){String[] x=q.split(":");if(x.length>1&&MOVE_KEY.get(key(x[0]))==mv.get(i))mon.pp[i]=Integer.parseInt(x[1]);}}}
   mon.hp=side==0?hp:Math.max(0,(int)Math.round(hp/100.0*stats[0]));if(hp>0&&mon.hp==0)mon.hp=1;
   mon.status=status(f[4]);int[] b=parse(f[6]);for(int j=0;j<7&&j<b.length;j++)mon.stages[j+1]=b[j];
   mon.configure(f[8],f[7]);
   if(!f[11].isEmpty()){Dex.Species meg=species(f[11]);if(meg!=null&&d.megaOptions(s).stream().anyMatch(x->x.id.equals(meg.id)))mon.configureMega(d,meg);}
   if(f[12].equals("1"))mon.hasMega=true;
   if(f[10].equals("1"))active[side]=mons.get(side).size();
   mons.get(side).add(mon);slots.get(side).add(Integer.parseInt(f[13]));
  }
  for(int i=0;i<2;i++)if(mons.get(i).isEmpty())return "default";
  Battle.Side a=new Battle.Side(mons.get(0)),b=new Battle.Side(mons.get(1));a.active=Math.max(0,active[0]);b.active=Math.max(0,active[1]);
  Battle.State st=new Battle.State(a,b);
  for(String l:block)if(l.startsWith("SIDE ")){String[] f=l.substring(5).split(" ");Battle.Side sd=st.sides[Integer.parseInt(f[0])];sd.rocks=f[1].equals("1");sd.spikes=Integer.parseInt(f[2]);sd.toxicSpikes=Integer.parseInt(f[3]);sd.web=f[4].equals("1");sd.reflect=Integer.parseInt(f[5]);sd.screen=Integer.parseInt(f[6]);sd.tailwind=Integer.parseInt(f[7]);sd.megaUsed=f[8].equals("1");}
  String[] field=m.getOrDefault("FIELD","NONE 0 NONE 0").split(" ");st.weather=Battle.Weather.valueOf(field[0]);st.weatherTurns=st.weather==Battle.Weather.NONE?0:5;st.trickRoom=Integer.parseInt(field[1]);st.terrain=terrain(field[2]);st.terrainTurns=st.terrain==Battle.Terrain.NONE?0:5;st.gravity=Integer.parseInt(field[3]);
  String[] opt=m.get("OPT").split("\\|",-1);boolean force=opt[0].equals("1"),trapped=opt[1].equals("1"),canMega=opt[4].equals("1");
  List<String> moveIds=new ArrayList<>();List<Boolean> disabled=new ArrayList<>();if(!opt[2].isEmpty())for(String q:opt[2].split(",")){String[] x=q.split(":");moveIds.add(key(x[0]));disabled.add(x[1].equals("1"));}
  Set<Integer> switches=new HashSet<>();if(!opt[3].isEmpty())for(String q:opt[3].split(","))switches.add(Integer.parseInt(q));
  Battle.Mon cur=a.current();
  if(force){if(cur.alive())a.pendingPivot=true;}
  if(!canMega){a.megaUsed=true;}
  List<Strategy.Choice> ranked=Strategy.rank(st,0,3,budget);
  for(Strategy.Choice c:ranked){
   Battle.Action act=c.action;
   if(act.kind==Battle.Action.Kind.SWITCH){int slot=slots.get(0).get(act.index);if(switches.contains(slot))return "switch "+slot;continue;}
   if(force)continue;
   if(act.kind==Battle.Action.Kind.MOVE||act.kind==Battle.Action.Kind.MEGA_MOVE){String id=key(cur.moves.get(act.index).id);int k=moveIds.indexOf(id);if(k>=0&&!disabled.get(k))return "move "+(k+1)+(act.kind==Battle.Action.Kind.MEGA_MOVE&&canMega?" mega":"");continue;}
   if(act.kind==Battle.Action.Kind.LOCKED||act.kind==Battle.Action.Kind.STRUGGLE||act.kind==Battle.Action.Kind.PASS)return "default";
  }
  return "default";
 }
 static int[] parse(String s){if(s.isEmpty()||s.equals("-"))return new int[0];return Arrays.stream(s.split(",")).mapToInt(Integer::parseInt).toArray();}
 static Battle.Terrain terrain(String s){switch(s){case "GRASSY":case "GRASS":return Battle.Terrain.GRASS;case "ELECTRIC":return Battle.Terrain.ELECTRIC;case "PSYCHIC":return Battle.Terrain.PSYCHIC;case "MISTY":return Battle.Terrain.MISTY;}return Battle.Terrain.NONE;}
 static Battle.Status status(String s){switch(s){case "brn":return Battle.Status.BURN;case "par":return Battle.Status.PARALYSIS;case "psn":return Battle.Status.POISON;case "tox":return Battle.Status.TOXIC;case "slp":return Battle.Status.SLEEP;case "frz":return Battle.Status.FREEZE;}return Battle.Status.NONE;}
}
