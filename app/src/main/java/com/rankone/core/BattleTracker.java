package com.rankone.core;

import java.util.*;
import java.util.regex.*;

/**
 * Frame-to-frame battle state tracker built from positioned OCR lines.
 * Side membership uses message cues first ("상대의 X", "상대는 X를 내보냈다", "가랏! X"),
 * then screen position (opponent HUD above hudSplitY, own party left of previewSplitX on team preview).
 * Positions are normalized 0..1. Layout splits are user-adjustable because real Champions
 * screenshots have not been validated.
 */
public final class BattleTracker {
 public static final class Line {
  public final String text;public final double x,y,w,h;
  public Line(String text,double x,double y,double w,double h){this.text=text==null?"":text;this.x=x;this.y=y;this.w=w;this.h=h;}
  double cx(){return x+w/2;}double cy(){return y+h/2;}
 }
 public static final class Layout {
  public final double hudSplitY,previewSplitX,hpRadius;public final boolean opponentTop,ownLeft;
  public Layout(double hudSplitY,double previewSplitX,double hpRadius,boolean opponentTop,boolean ownLeft){this.hudSplitY=hudSplitY;this.previewSplitX=previewSplitX;this.hpRadius=hpRadius;this.opponentTop=opponentTop;this.ownLeft=ownLeft;}
  public static Layout standard(){return new Layout(.5,.5,.22,true,true);}
 }
 public static final class SideState {
  public final Set<String> party=new LinkedHashSet<>(),fainted=new LinkedHashSet<>(),eligibleBench=new LinkedHashSet<>(),entered=new LinkedHashSet<>();
  public String active;public int hpPercent=-1,hpCurrent=-1,hpMax=-1;public double hpX=-1,hpY=-1;
  public boolean megaUsed;public String megaSpecies;
  public final Map<String,Integer> lastHp=new LinkedHashMap<>();
  public final Map<String,Set<String>> confirmedMoves=new LinkedHashMap<>();
 }
 public final Dex dex;private final Identity identity;public Layout layout;
 public final SideState own=new SideState(),opp=new SideState();
 public int turn;public Observation.Phase phase=Observation.Phase.UNKNOWN;public String result="";public boolean turnFromScreen;
 public final List<String> events=new ArrayList<>();
 private boolean awaitingNextTurn;
 /** Screen size in pixels (set by the capture service) so button centers can be reported in px. */
 public int screenW,screenH;
 /** Buttons found on the current screen: label -> normalized box. Move buttons on the move menu, Pokémon on the switch menu. */
 public final Map<String,Line> buttons=new LinkedHashMap<>();
 /** Control buttons (결정/확인/메가진화 …) and the raw lines of the latest frame. */
 public final Map<String,Line> controls=new LinkedHashMap<>();public List<Line> lastLines=Collections.emptyList();
 /** Confirm-type words in priority order: when several are on screen (e.g. 결정 and 선택) the first wins. */
 public static final String[] CONFIRM={"결정","확정","선택완료","완료","확인","배틀시작","시작","다음","예","ok","선택"};
 /** Words that must never be pressed by the autopilot. */
 static final String[] NEGATIVE={"취소","아니오","아니요","돌아가기","뒤로","그만","종료","포기","항복","도망","나가기","삭제"};
 /** Edit distance for short OCR strings (tolerates one misread character). */
 static int edits(String a,String b){int[] p=new int[b.length()+1],c=new int[b.length()+1];for(int j=0;j<=b.length();j++)p[j]=j;for(int i=1;i<=a.length();i++){c[0]=i;for(int j=1;j<=b.length();j++)c[j]=Math.min(Math.min(c[j-1],p[j])+1,p[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));int[] t=p;p=c;c=t;}return p[b.length()];}
 static boolean like(String text,String word){if(text.equals(word)||text.contains(word))return true;return word.length()>=3&&Math.abs(text.length()-word.length())<=1&&edits(text,word)<=1;}
 /** Classify a short on-screen label as a control button by meaning, not exact text. */
 static String control(String n){if(n.isEmpty()||n.length()>10)return null;for(String w:NEGATIVE)if(n.contains(w))return null;if(like(n,"메가진화")||n.equals("메가"))return "메가진화";for(String w:CONFIRM)if(like(n,w))return w;return null;}
 /** Move label with OCR noise: strips PP counters, then exact name or one-character misread. */
 Dex.Move fuzzyMove(String text){String t=text.replaceAll("(?i)pp","").replaceAll("[0-9]+\\s*/\\s*[0-9]+","").trim();if(t.isEmpty())return null;Dex.Move m=dex.move(t);String n=Dex.normalize(t);if(m!=null&&Dex.normalize(m.name).equals(n))return m;if(n.length()<3||n.length()>12)return null;Dex.Move found=null;for(Dex.Move c:dex.moves.values()){String k=Dex.normalize(c.name);if(Math.abs(k.length()-n.length())<=1&&edits(k,n)<=1){if(found!=null&&!found.id.equals(c.id))return null;found=c;}}return found;}
 /** Learned HUD centers (no fixed coordinates): updated whenever a side is identified without position. */
 private double ownHudY=-1,oppHudY=-1;
 private boolean previewOwnLeft=true;

 public BattleTracker(Dex dex){this(dex,new Identity(dex),Layout.standard());}
 public BattleTracker(Dex dex,Identity identity,Layout layout){this.dex=dex;this.identity=identity;this.layout=layout;}

 private static final Pattern TURN=Pattern.compile("(?:턴|turn|TURN|Turn)\\s*([0-9]{1,3})|([0-9]{1,3})\\s*턴");
 private static final Pattern PCT=Pattern.compile("(?<![0-9])([0-9]{1,3})\\s*%");
 private static final Pattern FRACTION=Pattern.compile("(?<![0-9])([0-9]{1,3})\\s*/\\s*([0-9]{1,3})(?![0-9])");

 public static String joined(List<Line> lines){StringBuilder b=new StringBuilder();for(Line l:lines)b.append(l.text).append('\n');return b.toString();}

 /** Feed one recognized frame. Returns the frame-level observation. */
 public Observation update(List<Line> lines){
  Observation obs=Observation.parse(dex,identity,joined(lines));
  Observation.Phase previous=phase;phase=obs.phase;
  if(phase==Observation.Phase.UNKNOWN||phase==Observation.Phase.RESOLVING){int k=0;for(Line l:lines)if(fuzzyMove(l.text)!=null)k++;if(k>=2)phase=Observation.Phase.MOVE_MENU;}
  if(!obs.result.isEmpty()&&result.isEmpty()){result=obs.result;events.add("결과 "+result);}
  // 1) turn counter
  Integer shown=null;for(Line l:lines){Matcher m=TURN.matcher(l.text);if(m.find()){shown=Integer.parseInt(m.group(1)!=null?m.group(1):m.group(2));break;}}
  if(shown!=null&&shown>0&&shown<1000){if(shown!=turn)events.add("턴 "+shown+" (화면)");turn=shown;turnFromScreen=true;awaitingNextTurn=false;}
  else if(phase==Observation.Phase.MOVE_MENU&&(turn==0||awaitingNextTurn)){turn++;awaitingNextTurn=false;events.add("턴 "+turn+" (추정)");}
  // a battle-message frame (resolution text ends with '!') between two move menus closes the turn; blank OCR flicker does not
  if(turn>0&&(phase==Observation.Phase.RESOLVING||phase==Observation.Phase.SWITCH_MENU||(phase==Observation.Phase.UNKNOWN&&joined(lines).contains("!"))))awaitingNextTurn=true;
  // 2) buttons: OCR boxes whose text is exactly a move (move menu) or a Pokémon (switch menu)
  buttons.clear();controls.clear();lastLines=lines;
  for(Line l:lines){String c=control(Dex.normalize(l.text));if(c!=null&&!controls.containsKey(c))controls.put(c,l);}
  for(Line l:lines){String n=Dex.normalize(l.text);if(n.isEmpty())continue;
   if(phase==Observation.Phase.MOVE_MENU){Dex.Move m=fuzzyMove(l.text);if(m!=null)buttons.put(m.name,l);}
   if(phase==Observation.Phase.SWITCH_MENU||phase==Observation.Phase.PREVIEW)for(String id:speciesIn(l.text))if(Dex.normalize(name(id)).equals(n)||identity.candidates(l.text).equals(Set.of(id)))buttons.put(name(id),l);}
  if(phase==Observation.Phase.SWITCH_MENU){own.eligibleBench.clear();for(String label:buttons.keySet()){Dex.Species sp=dex.exact(label);if(sp!=null&&own.party.contains(base(sp.id))&&!own.fainted.contains(base(sp.id)))own.eligibleBench.add(base(sp.id));}}
  // 3) species lines with side + position
  List<Line> hpLines=new ArrayList<>();for(Line l:lines)if(PCT.matcher(l.text).find()||FRACTION.matcher(l.text).find())hpLines.add(l);
  for(Line l:lines){
   String text=l.text;String n=Dex.normalize(text);
   boolean megaMsg=n.contains("메가진화");
   List<String> species=speciesIn(text);
   if(species.isEmpty()&&!megaMsg)continue;
   Boolean opponent=cueSide(n);
   if(opponent!=null&&!species.isEmpty())learnFromCue(species.get(0),opponent);
   if(opponent==null&&phase==Observation.Phase.SWITCH_MENU&&species.size()==1&&buttons.containsKey(name(species.get(0))))continue;
   if(opponent==null&&phase==Observation.Phase.PREVIEW){boolean left=l.cx()<previewSplit(lines);opponent=left!=previewOwnLeft;}
   if(opponent==null&&isHud(l,species))opponent=inferHudSide(l,species.get(0),hpLines);
   // battle messages name the opponent's Pokémon with a "상대" prefix; unprefixed messages are the player's
   if(opponent==null&&!isHud(l,species)&&phase!=Observation.Phase.PREVIEW&&Dex.normalize(text).length()>6)opponent=false;
   if(opponent==null)continue;
   SideState side=opponent?opp:own;
   for(String id:species){
    String sp=resolveMega(text,id,side,megaMsg);
    if(phase==Observation.Phase.PREVIEW){if(side.party.size()<6)side.party.add(dex.baseSpecies.getOrDefault(sp,sp));continue;}
    if(side.party.size()<6||side.party.contains(base(sp)))side.party.add(base(sp));
    if(n.contains("사용했다")&&cueSide(n)!=null){Dex.Move seen=null;int longest=0;for(Dex.Move m:dex.moves.values()){String k=Dex.normalize(m.name);if(k.length()>longest&&n.contains(k)){seen=m;longest=k.length();}}if(seen!=null)side.confirmedMoves.computeIfAbsent(base(sp),k->new LinkedHashSet<>()).add(seen.id);}
    if(n.contains("기절")){side.entered.add(base(sp));if(side.fainted.add(base(sp)))events.add((opponent?"상대 ":"내 ")+name(sp)+" 기절");if(sp.equals(side.active))side.hpPercent=0;continue;}
    if(n.contains("돌아와")||n.contains("돌아왔다"))continue;
    side.entered.add(base(sp));
    if(side.megaSpecies!=null&&base(side.megaSpecies).equals(base(sp)))sp=side.megaSpecies;
    if(side.active==null||!base(side.active).equals(base(sp))){side.active=sp;side.hpPercent=side.lastHp.getOrDefault(base(sp),-1);side.hpCurrent=side.hpMax=-1;events.add((opponent?"상대 ":"내 ")+name(sp)+" 등장");}
    else side.active=sp;
    if(isHud(l,species))attachHp(side,l,hpLines);
   }
   if(megaMsg&&species.isEmpty()&&!side.megaUsed){side.megaUsed=true;events.add((opponent?"상대 ":"내 ")+"메가진화");}
  }
  return obs;
 }

 /** Conservative visual evidence from a configured own/opponent slot. The caller must
  * reject ambiguous forms and require repeated matches. OCR facts take priority. */
 public boolean applyVisual(String id,boolean opponent,boolean preview,boolean ocrConflict){
  if(ocrConflict||!dex.species.containsKey(id))return false;
  SideState side=opponent?opp:own;String b=base(id);
  if(preview){if(phase!=Observation.Phase.PREVIEW||side.party.size()>=6&&!side.party.contains(b))return false;side.party.add(b);return true;}
  if(phase!=Observation.Phase.MOVE_MENU&&phase!=Observation.Phase.SWITCH_MENU&&phase!=Observation.Phase.RESOLVING)return false;
  if(side.active!=null&&!base(side.active).equals(b))return false;
  if(side.fainted.contains(b)||side.party.size()>=6&&!side.party.contains(b))return false;
  if(side.active==null){side.entered.add(b);side.active=id;side.hpPercent=side.lastHp.getOrDefault(b,-1);side.hpCurrent=side.hpMax=-1;side.party.add(b);events.add((opponent?"상대 ":"내 ")+name(id)+" · 시각 추정");}
  return true;
 }
 /** Preview columns: split at the largest horizontal gap between species boxes. */
 private double previewSplit(List<Line> lines){List<Double> xs=new ArrayList<>();for(Line l:lines)if(!speciesIn(l.text).isEmpty())xs.add(l.cx());Collections.sort(xs);double best=.5,gap=0;for(int i=1;i<xs.size();i++){double g=xs.get(i)-xs.get(i-1);if(g>gap){gap=g;best=(xs.get(i)+xs.get(i-1))/2;}}return gap>.15?best:layout.previewSplitX;}
 /** HUD side from screen content, in order: known party, HP format (own shows a/b, opponent shows %), learned HUD position, default. */
 private boolean inferHudSide(Line l,String id,List<Line> hpLines){
  String b=base(id);boolean inOwn=own.party.contains(b),inOpp=opp.party.contains(b);Boolean side=null;
  if(inOwn!=inOpp)side=inOpp;
  if(side==null){Line h=nearest(l,hpLines);if(h!=null){if(FRACTION.matcher(h.text).find())side=false;else if(PCT.matcher(h.text).find())side=true;}}
  if(side!=null){if(side)oppHudY=l.cy();else ownHudY=l.cy();return side;}
  if(ownHudY>=0||oppHudY>=0){double dOwn=ownHudY<0?9:Math.abs(l.cy()-ownHudY),dOpp=oppHudY<0?9:Math.abs(l.cy()-oppHudY);if(ownHudY<0)dOwn=Math.abs(l.cy()-(1-oppHudY));if(oppHudY<0)dOpp=Math.abs(l.cy()-(1-ownHudY));return dOpp<dOwn;}
  return layout.opponentTop?l.cy()<layout.hudSplitY:l.cy()>=layout.hudSplitY;
 }
 /** A "상대" message about a Pokémon that preview placed on our side means the preview columns were swapped. */
 private void learnFromCue(String id,boolean opponent){String b=base(id);
  if(opponent&&own.party.contains(b)&&!opp.party.contains(b)||!opponent&&opp.party.contains(b)&&!own.party.contains(b)){
   Set<String> t=new LinkedHashSet<>(own.party);own.party.clear();own.party.addAll(opp.party);opp.party.clear();opp.party.addAll(t);previewOwnLeft=!previewOwnLeft;events.add("선출 화면 좌우 자동 보정");}}
 private Line nearest(Line name,List<Line> hpLines){Line best=null;double bd=layout.hpRadius;for(Line h:hpLines){double d=Math.hypot(h.cx()-name.cx(),(h.cy()-name.cy())*1.5);if(d<bd){bd=d;best=h;}}return best;}
 public String buttonSummary(){if(buttons.isEmpty())return "";List<String> out=new ArrayList<>();for(var e:buttons.entrySet()){Line l=e.getValue();out.add(screenW>0?e.getKey()+"("+Math.round(l.cx()*screenW)+","+Math.round(l.cy()*screenH)+")":String.format(Locale.ROOT,"%s(%.0f%%,%.0f%%)",e.getKey(),l.cx()*100,l.cy()*100));}return "버튼 좌표: "+String.join(" ",out)+"\n";}
 private boolean isHud(Line l,List<String> species){String n=Dex.normalize(l.text);if(n.length()>24)return false;for(String s:species)if(n.length()<=Dex.normalize(name(s)).length()+8)return true;return false;}

 private static Boolean cueSide(String n){
  if(n.startsWith("상대의")||n.startsWith("상대")||n.contains("상대는")||n.contains("상대의"))return true;
  if(n.startsWith("가랏")||n.startsWith("가라")||n.startsWith("부탁해")||n.startsWith("힘내")||n.contains("돌아와"))return false;
  return null;
 }

 private void attachHp(SideState side,Line name,List<Line> hpLines){
  Line best=nearest(name,hpLines);
  if(best==null)return;
  Matcher f=FRACTION.matcher(best.text);Matcher p=PCT.matcher(best.text);
  int pct;
  if(f.find()){int cur=Integer.parseInt(f.group(1)),max=Integer.parseInt(f.group(2));if(max==0||cur>max)return;side.hpCurrent=cur;side.hpMax=max;pct=(int)Math.round(cur*100.0/max);}
  else if(p.find()){pct=Integer.parseInt(p.group(1));if(pct>100)return;side.hpCurrent=side.hpMax=-1;}else return;
  if(pct!=side.hpPercent&&side.active!=null)events.add(name(side.active)+" HP "+pct+"%");
  side.hpPercent=pct;side.hpX=best.cx();side.hpY=best.cy();if(side.active!=null)side.lastHp.put(base(side.active),pct);
 }

 private String resolveMega(String text,String id,SideState side,boolean megaMsg){
  String n=Dex.normalize(text);Dex.Species s=dex.species.get(id);
  boolean megaName=n.contains("메가"+Dex.normalize(s.name))||s.en.contains("-mega");
  if(!(megaMsg||megaName))return id;
  List<Dex.Species> options=dex.megaOptions(s);
  String chosen=s.en.contains("-mega")?id:null;
  if(chosen==null&&!options.isEmpty()){
   chosen=options.get(0).id;
   for(Dex.Species o:options){if(o.en.endsWith("-x")&&(n.contains("메가"+Dex.normalize(s.name)+"x")))chosen=o.id;if(o.en.endsWith("-y")&&(n.contains("메가"+Dex.normalize(s.name)+"y")))chosen=o.id;}
  }
  if(chosen==null)return id;
  if(!side.megaUsed||side.megaSpecies==null){side.megaUsed=true;side.megaSpecies=chosen;events.add((side==opp?"상대 ":"내 ")+name(id)+" 메가진화 → "+chosen);}
  return chosen;
 }

 private List<String> speciesIn(String text){
  String n=Dex.normalize(text);List<String> out=new ArrayList<>();int bestLen=0;
  Set<String> direct=identity.candidates(text);if(direct.size()==1)return new ArrayList<>(direct);if(direct.size()>1)return out;
  // longest-name match first so "메가니움" beats "메가", "리자몽" form names don't collide
  List<Dex.Species> hits=new ArrayList<>();
  for(Dex.Species s:dex.list()){String k=Dex.normalize(s.name);if(k.length()>=2&&n.contains(k)&&!s.name.contains("("))hits.add(s);}
  hits.sort((a,b)->Dex.normalize(b.name).length()-Dex.normalize(a.name).length());
  for(Dex.Species s:hits){String k=Dex.normalize(s.name);boolean inside=false;for(String o:out)if(Dex.normalize(dex.species.get(o).name).contains(k))inside=true;
   // "메가X" where X is a species: the "메가" prefix is not a separate species
   if(!inside)out.add(s.id);bestLen=Math.max(bestLen,k.length());}
  return out;
 }
 private String base(String id){return dex.baseSpecies.getOrDefault(id,id);}
 private String name(String id){Dex.Species s=dex.species.get(id);return s==null?id:s.name;}

 public String compactStatus(){String stage=switch(phase){case PREVIEW->"선출";case MOVE_MENU->"기술 선택";case SWITCH_MENU->"교체 선택";case BATTLE_RESULT->"배틀 결과";case RESOLVING->"배틀 진행";default->"화면 확인";};return "턴 "+(turn==0?"–":turn)+(turnFromScreen?"":" (추정)")+" · "+stage;}
 public String summary(){
  StringBuilder b=new StringBuilder();
  b.append("턴 ").append(turn==0?"-":String.valueOf(turn)).append(turnFromScreen?" (화면)":" (추정)").append(" · 단계 ").append(phase);if(!result.isEmpty())b.append(" · ").append(result);b.append('\n');
  side(b,"내",own);side(b,"상대",opp);b.append(buttonSummary());
  return b.toString();
 }
 private void side(StringBuilder b,String label,SideState s){
  b.append(label).append(": ").append(s.active==null?"미확인":name(s.active));
  if(s.hpPercent>=0)b.append(" HP ").append(s.hpPercent).append('%').append(s.hpMax>0?" ("+s.hpCurrent+"/"+s.hpMax+")":"");
  if(s.megaUsed)b.append(" · 메가 사용").append(s.megaSpecies!=null?"("+name(s.megaSpecies)+")":"");
  List<String> p=new ArrayList<>();for(String id:s.party)p.add(name(id)+(s.fainted.contains(id)?"✕":""));
  b.append(" · 파티 ").append(p.isEmpty()?"-":String.join("/",p)).append('\n');
 }
}
