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
  public final Map<String,String> forms=new LinkedHashMap<>();
  public final Set<String> trustedEntered=new LinkedHashSet<>();
  private long hudFrame=-100;private long hudTime;
  public String active;public int hpPercent=-1,hpCurrent=-1,hpMax=-1;public double hpX=-1,hpY=-1;
  public boolean megaUsed;public String megaSpecies;
  public final Map<String,Integer> lastHp=new LinkedHashMap<>();
  public final Map<String,Set<String>> confirmedMoves=new LinkedHashMap<>();
  public final Map<String,String> confirmedItems=new LinkedHashMap<>(),confirmedAbilities=new LinkedHashMap<>(),lastMove=new LinkedHashMap<>();
  public final Set<String> itemSpent=new LinkedHashSet<>(),visualOnly=new LinkedHashSet<>(),visualIdentities=new LinkedHashSet<>(),registeredOnly=new LinkedHashSet<>();
  public final Map<String,Battle.Status> conditions=new LinkedHashMap<>();
  public final Map<String,int[]> ranks=new LinkedHashMap<>();
  public final Map<String,Integer> moveCounts=new LinkedHashMap<>();
  public final List<DamageEvidence> damageEvidence=new ArrayList<>();
  public String firstLead;public int attackCount,statusCount,switchCount;
 }
 public static final class DamageEvidence {
  public final String attacker,defender,move;public final int loss,maxHp;
  DamageEvidence(String a,String d,String m,int loss,int maxHp){this.attacker=a;this.defender=d;this.move=m;this.loss=loss;this.maxHp=maxHp;}
  public String toString(){return attacker+":"+defender+":"+move+":"+loss+"/"+maxHp; }
 }
 private String pendingAttacker,pendingDefender,pendingMove;private int pendingHp=-1,pendingMax=-1,pendingTurn;
 private final Set<String> eventKeys=new HashSet<>();
 private boolean once(String kind,String species,String value){String key=turn+"|"+kind+"|"+species+"|"+value;return eventKeys.add(key);}
 private String observedItem(String n){
  String best=null;int len=0;for(var e:dex.items.entrySet()){String k=Dex.normalize(e.getValue());if(k.length()>=2&&k.length()>len&&n.contains(k)){best=e.getKey();len=k.length();}}return best;
 }
 private void evidence(SideState side,String id,String n,boolean explicit){
  if(!explicit||phase==Observation.Phase.PREVIEW)return;
  String b=base(id);Dex.Species sp=dex.species.get(id);
  recordCondition(side,b,n);
  boolean itemEvent=n.contains("열매")||n.contains("도구")||n.contains("발동")||n.contains("회복")||n.contains("버텼")||n.contains("떨어뜨")||n.contains("풍선")||n.contains("반동")||n.contains("소모")||n.contains("먹었")||n.contains("장착")||n.contains("지니");
  // Do not attribute an item mentioned in a move name or a second subject's sentence.
  if(itemEvent&&!n.contains("사용했다")&&!n.contains("사용할")&&!n.contains("기술선택")){
   String item=observedItem(n);
   if(item!=null&&once("item",b,item+"|"+n)){
    side.confirmedItems.put(b,item);
    if(n.contains("먹었")||n.contains("소모")||n.contains("떨어뜨")||n.contains("터졌")||n.contains("버텼")&&item.equals("focus-sash")||item.endsWith("berry")&&n.contains("회복"))side.itemSpent.add(b);
    else if(n.contains("얻었")||n.contains("지니")||n.contains("장착"))side.itemSpent.remove(b);
    events.add((side==opp?"상대 ":"내 ")+name(id)+" 도구 관측 "+dex.items.get(item));
   }
  }
  if(sp!=null&&!n.contains("사용했다"))for(String ability:sp.abilities){String k=Dex.normalize(ability);if(k.length()>=1&&n.contains(k)&&(n.contains("특성")||n.contains("발동")||n.equals("상대의"+Dex.normalize(name(id))+"의"+k)||n.equals(Dex.normalize(name(id))+"의"+k))&&once("ability",b,ability)){side.confirmedAbilities.put(b,ability);events.add((side==opp?"상대 ":"내 ")+name(id)+" 특성 관측 "+ability);break;}}
 }
 /** Only explicit battle messages create persistent status/rank evidence. */
 private void recordCondition(SideState side,String id,String n){
  if(n.contains("사용했다")||n.contains("썼다")||n.contains("기술선택"))return;
  Battle.Status status=null;
  if(n.contains("화상을입")||n.contains("화상에걸"))status=Battle.Status.BURN;
  else if(n.contains("마비되")||n.contains("마비에걸"))status=Battle.Status.PARALYSIS;
  else if(n.contains("맹독에걸")||n.contains("맹독에중독"))status=Battle.Status.TOXIC;
  else if(n.contains("독에걸")||n.contains("중독되"))status=Battle.Status.POISON;
  else if(n.contains("잠들었")||n.contains("잠들어버"))status=Battle.Status.SLEEP;
  else if(n.contains("얼어붙었"))status=Battle.Status.FREEZE;
  else if(n.contains("잠에서깼")||n.contains("얼음이녹")||n.contains("화상이치료")||n.contains("마비가풀")||n.contains("독이치료")||n.contains("상태이상이회복"))status=Battle.Status.NONE;
  String actor=(side==opp?"opp:":"own:")+id;
  if(status!=null&&once("status",actor,status+"|"+n)){side.conditions.put(id,status);events.add(name(id)+" 상태 관측 "+status);}
  if(n.contains("랭크변화가원래")||n.contains("능력변화가원래")){if(once("rank-reset",actor,n))side.ranks.remove(id);return;}
  int delta=n.contains("올랐다")||n.contains("상승했다")?1:n.contains("떨어졌다")||n.contains("하락했다")?-1:0;
  if(delta==0||n.contains("오르지않")||n.contains("떨어지지않"))return;
  if(n.contains("매우크게")||n.contains("대폭"))delta*=3;else if(n.contains("크게")||n.contains("급격히"))delta*=2;
  String[] stat={"특수공격","특수방어","스피드","공격","방어","명중률","회피율"};int[] indexes={3,4,5,1,2,6,7};
  for(int j=0;j<stat.length;j++)if(n.contains(stat[j]+"이")||n.contains(stat[j]+"가")||n.contains(stat[j]+"률이")){
   if(once("rank",actor,n)){int[] a=side.ranks.computeIfAbsent(id,k->new int[8]);a[indexes[j]]=Math.min(6,Math.max(-6,a[indexes[j]]+delta));events.add(name(id)+" "+stat[j]+" 랭크 "+a[indexes[j]]);}break;
  }
 }
 public static void applyCondition(Battle.Mon m,SideState side,String id){
  if(side.conditions.containsKey(id))m.status=side.conditions.get(id);
  int[] a=side.ranks.get(id);if(a!=null)m.stages=a.clone();
 }
 private Dex.Move revealedMove(String n,String species){
  if(!(n.contains("사용했다")||n.contains("썼다")||n.startsWith("상대의"+Dex.normalize(name(species))+"의")||n.startsWith(Dex.normalize(name(species))+"의")))return null;
  Dex.Move seen=null;int longest=0;for(Dex.Move m:dex.moves.values()){String k=Dex.normalize(m.name);if(k.length()>longest&&n.contains(k)){seen=m;longest=k.length();}}return seen;
 }
 private void observeMove(SideState side,String id,Dex.Move move){
  String b=base(id);side.confirmedMoves.computeIfAbsent(b,k->new LinkedHashSet<>()).add(move.id);
  if(!once("move",(side==opp?"opp:":"own:")+b,move.id))return;
  events.add((side==opp?"상대 ":"내 ")+name(id)+" · "+move.name+" 사용");
  side.lastMove.put(b,move.id);side.moveCounts.merge(move.id,1,Integer::sum);if(move.category.equals("X"))side.statusCount++;else side.attackCount++;
  if(side==opp&&!move.category.equals("X")&&own.active!=null&&own.hpCurrent>0&&own.hpMax>0&&move.power>0){pendingAttacker=b;pendingDefender=base(own.active);pendingMove=move.id;pendingHp=own.hpCurrent;pendingMax=own.hpMax;pendingTurn=turn;}
 }
 private void cancelImpact(){pendingHp=-1;pendingAttacker=pendingDefender=pendingMove=null;}
 private void noteEnter(SideState side,String id){
  String b=base(id);if(side.firstLead==null)side.firstLead=b;
  if(side.active!=null&&!base(side.active).equals(b)){side.switchCount++;side.ranks.remove(base(side.active));}
  side.entered.add(b);
 
 }
 public final Dex dex;private final Identity identity;public Layout layout;
 public final SideState own=new SideState(),opp=new SideState();
 public int turn;public Observation.Phase phase=Observation.Phase.UNKNOWN;public String result="";public boolean turnFromScreen;
 public final List<String> events=new ArrayList<>();
 private boolean awaitingNextTurn,battleStarted,strictLive;
 private long frameSerial;
 /** Capture mode requires an independently paired name/HP on each side. Offline fixtures may use the flexible parser. */
 public void requireLiveHud(){strictLive=true;}
 public boolean strictLive(){return strictLive;}
 public boolean currentHud(SideState side){return !strictLive||side.active!=null&&side.hpPercent>=0&&frameSerial-side.hudFrame<=3&&System.nanoTime()-side.hudTime<3_000_000_000L;}
 public boolean livePairReady(){return currentHud(own)&&currentHud(opp);}
 public String liveHudStatus(){return "실제 대면 · 내 "+(currentHud(own)&&own.active!=null?name(own.active)+" "+(own.hpPercent<0?"HP 미확인":own.hpPercent+"%"):"확인 대기")+" / 상대 "+(currentHud(opp)&&opp.active!=null?name(opp.active)+" "+(opp.hpPercent<0?"HP 미확인":opp.hpPercent+"%"):"확인 대기");}
 public void invalidateLiveHud(){if(strictLive){own.hudFrame=opp.hudFrame=-100;}}
 private record HudPair(String id,Line name,Line hp,double cost){}
 private static boolean edge(Line l){return l.cy()<.31||l.cy()>.57;}
 private static boolean sameEdge(Line a,Line b){return a.cy()<.34&&b.cy()<.34||a.cy()>.55&&b.cy()>.55;}
 /** One HP observation can belong to only one name. A name must be an exact species/alias in the HUD, not a roster or dialogue mention. */
 private HudPair findPair(List<Line> lines,boolean opponent){
  List<HudPair> possible=new ArrayList<>();
  for(Line h:lines){
   String raw=h.text.trim();String c=raw.replaceAll("\\s+","").toLowerCase(Locale.ROOT);
   if(!edge(h)||c.contains("pp")||c.contains("기술")||c.length()>28)continue;
   Matcher f=FRACTION.matcher(raw),pct=PCT.matcher(raw);
   if(opponent){if(!pct.find()||Integer.parseInt(pct.group(1))>100||f.find())continue;}
   else {if(!f.find())continue;int cur=Integer.parseInt(f.group(1)),max=Integer.parseInt(f.group(2));if(cur>max||max==0)continue;}
   for(Line n:lines){
    if(!edge(n)||!sameEdge(n,h)||Math.abs(n.cx()-h.cx())>.23||Math.abs(n.cy()-h.cy())>.13)continue;
    String txt=n.text.replaceAll("(?i)lv[. ]*[0-9]+","").replaceAll("[0-9]+\\s*/\\s*[0-9]+","").replaceAll("[0-9]+\\s*%","").replace("♂","").replace("♀","").replace("상대의","").replaceFirst("^상대\\s+","").trim();
    Set<String> ids=identity.candidates(txt);if(ids.size()!=1)continue;
    String id=ids.iterator().next();if(!opponent&&!registeredOwn.isEmpty()&&!registeredOwn.contains(base(id)))continue;
    // The Korean Champions HUD uses a narrow name strip and an adjacent health figure.
    if(n.cx()>.43&&n.cx()<.57||h.cx()>.43&&h.cx()<.57)continue;
    if((n.cx()<.5)!=(h.cx()<.5))continue;
    double cost=Math.hypot((n.cx()-h.cx())*.80,(n.cy()-h.cy())*1.5);
    if(n==h)cost=0;else if(Math.hypot(n.cx()-h.cx(),(n.cy()-h.cy())*1.5)>=layout.hpRadius)continue;
    possible.add(new HudPair(id,n,h,cost));
   }
  }
  possible.sort(Comparator.comparingDouble(HudPair::cost));
  if(possible.isEmpty())return null;
  HudPair first=possible.get(0);
  for(int j=1;j<possible.size();j++){HudPair other=possible.get(j);if(!base(first.id).equals(base(other.id))&&other.cost-first.cost<.025)return null;}
  return first;
 }
 private void acceptHud(SideState side,HudPair pair){
  if(pair==null)return;
  String id=form(side,pair.id),b=base(id);
  String former=side.active==null?null:base(side.active);
  // A false appearance or earlier weak selection cannot block a verified HUD.
  if(former!=null&&!former.equals(b)&&!side.trustedEntered.contains(former)){side.entered.remove(former);side.lastHp.remove(former);side.visualOnly.remove(former);if(Objects.equals(side.firstLead,former))side.firstLead=null;}
  if(side.entered.size()>=3&&!side.entered.contains(b)){String weak=side.entered.stream().filter(x->!side.trustedEntered.contains(x)).findFirst().orElse(null);if(weak!=null){side.entered.remove(weak);side.lastHp.remove(weak);}else{side.hudFrame=-100;events.add("출전 기록 충돌 · 보정 필요");return;}}
  if(side.party.size()>=6&&!side.party.contains(b)){
   String weak=side.party.stream().filter(x->!side.trustedEntered.contains(x)&&!side.entered.contains(x)&&side.visualIdentities.contains(x)).findFirst().orElse(null);
   if(weak==null)weak=side.party.stream().filter(x->!side.trustedEntered.contains(x)&&!side.entered.contains(x)).findFirst().orElse(null);
   if(weak==null){side.hudFrame=-100;return;}side.party.remove(weak);side.visualIdentities.remove(weak);side.forms.remove(weak);if(side==opp)manualOpp.remove(weak);
  }
  if(side.fainted.contains(b)){Matcher f=FRACTION.matcher(pair.hp.text),p=PCT.matcher(pair.hp.text);boolean alive=f.find()?Integer.parseInt(f.group(1))>0:p.find()&&Integer.parseInt(p.group(1))>0;if(!alive)return;side.fainted.remove(b);}
  side.party.add(b);rememberForm(side,id);side.visualOnly.remove(b);side.visualIdentities.remove(b);side.registeredOnly.remove(b);
  noteEnter(side,id);side.trustedEntered.add(b);
  if(side.megaSpecies!=null&&base(side.megaSpecies).equals(b))id=side.megaSpecies;
  if(former==null||!former.equals(b)){cancelImpact();side.hpPercent=-1;side.hpCurrent=side.hpMax=-1;events.add((side==opp?"상대 ":"내 ")+name(id)+" · HUD 직접 확인");}
  side.active=id;attachHp(side,pair.name,List.of(pair.hp));side.hudFrame=frameSerial;side.hudTime=System.nanoTime();
  if(side==own)ownHudY=pair.name.cy();else oppHudY=pair.name.cy();
 }
 /** Re-read only the enlarged HUD strips without erasing the current menu. */
 public boolean refreshHudOnly(List<Line> lines){
  if(!strictLive||!battleStarted||!result.isEmpty())return false;
  HudPair a=findPair(lines,false),b=findPair(lines,true);
  if(a!=null&&b!=null&&a.name==b.name)return false;
  acceptHud(own,a);acceptHud(opp,b);return a!=null||b!=null;
 }
 public boolean previewAllowed(){return !battleStarted&&result.isEmpty();}
 public boolean battleStarted(){return battleStarted;}
 public String form(SideState side,String id){return side.forms.getOrDefault(base(id),id);}
 private void rememberForm(SideState side,String id){Dex.Species sp=dex.species.get(id);if(sp!=null&&!sp.en.contains("-mega")&&!base(id).equals(id))side.forms.put(base(id),id);}
 public void removeVisualPreview(String id){String b=base(id);if(opp.visualIdentities.remove(b)){opp.party.remove(b);opp.forms.remove(b);}}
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
 Dex.Move fuzzyMove(String text){String t=text.replaceAll("(?i)pp","").replaceAll("[0-9]+\\s*/\\s*[0-9]+","").trim();if(t.isEmpty())return null;Dex.Move m=dex.move(t);String n=Dex.normalize(t);if(m!=null&&Dex.normalize(m.name).equals(n))return m;if(n.length()<3||n.length()>12)return null;Dex.Move found=null;for(var entry:moveKeys.entrySet()){Dex.Move c=entry.getKey();String k=entry.getValue();if(Math.abs(k.length()-n.length())<=1&&edits(k,n)<=1){if(found!=null&&!found.id.equals(c.id))return null;found=c;}}return found;}
 /** Learned HUD centers (no fixed coordinates): updated whenever a side is identified without position. */
 private double ownHudY=-1,oppHudY=-1;
 private boolean previewOwnLeft=true;
 private final Map<String,List<String>> speciesCache=new HashMap<>();
 private final List<Map.Entry<String,String>> speciesKeys=new ArrayList<>();
 private final Map<Dex.Move,String> moveKeys=new LinkedHashMap<>();
 private final Set<String> registeredOwn=new LinkedHashSet<>(),manualOpp=new LinkedHashSet<>();
 public Set<String> manualOpponentIds(){return Collections.unmodifiableSet(manualOpp);}
 public void seedOwn(Collection<String> ids){for(String id:ids)if(dex.species.containsKey(id)&&own.party.size()<6){registeredOwn.add(base(id));rememberForm(own,id);if(own.party.add(base(id)))own.registeredOnly.add(base(id));}}
 public boolean manualOpponent(Collection<String> ids){Set<String> next=new LinkedHashSet<>();for(String id:ids)if(dex.species.containsKey(id)&&next.size()<6)next.add(base(id));Set<String> verified=strictLive?opp.trustedEntered:opp.entered;next.addAll(verified);if(next.size()>6){events.add("상대 보정 충돌 · 실제 출전 포켓몬을 포함하세요");return false;}opp.party.clear();opp.party.addAll(next);opp.entered.retainAll(next);opp.lastHp.keySet().retainAll(next);opp.forms.keySet().retainAll(next);for(String id:ids)rememberForm(opp,id);manualOpp.clear();manualOpp.addAll(next);opp.visualIdentities.clear();if(previewAllowed()&&own.active==null&&opp.active==null)phase=Observation.Phase.PREVIEW;events.add("상대 파티 사용자 확인 "+next.size());return true;}
 public boolean beforeActive(){return !battleStarted&&turn==0&&own.active==null&&opp.active==null&&result.isEmpty();}
 private boolean ownFromScreen;
 /** Own deck came from the screen alone (no preset): its columns may still be corrected by a later "상대" message. */
 private boolean screenOnlyOwn;
 /** The deck shown on this battle's preview screen replaces the registered preset (the preset is only a starting example).
  *  The first own-column species read from the screen drops preset-only slots; the screen deck then becomes the
  *  registered own party, so later battle frames keep rejecting names that are not in the real deck. */
 private boolean adoptScreenOwn(String b){
  if(!ownFromScreen){ownFromScreen=true;screenOnlyOwn=registeredOwn.isEmpty();own.party.removeAll(own.registeredOnly);own.registeredOnly.clear();registeredOwn.clear();events.add("내 파티: 선출 화면 기준으로 갱신");}
  if(registeredOwn.size()>=6&&!registeredOwn.contains(b))return false;
  registeredOwn.add(b);return true;
 }
 /** True when the previous battle has ended and this frame is a new team-preview screen: start a fresh session. */
 public boolean nextBattlePreview(List<Line> lines){
  if(result.isEmpty())return false;
  return Observation.parse(dex,identity,joined(lines)).phase==Observation.Phase.PREVIEW;
 }
 public boolean ownFromScreen(){return ownFromScreen;}
 public Set<String> ownRegistered(){return Collections.unmodifiableSet(registeredOwn);}


 public BattleTracker(Dex dex){this(dex,new Identity(dex),Layout.standard());}
 public BattleTracker(Dex dex,Identity identity,Layout layout){this.dex=dex;this.identity=identity;this.layout=layout;for(Dex.Species sp:dex.species.values()){String k=Dex.normalize(sp.name);if(k.length()>=2&&!sp.name.contains("("))speciesKeys.add(Map.entry(k,sp.id));}speciesKeys.sort((a,b)->Integer.compare(b.getKey().length(),a.getKey().length()));for(Dex.Move m:dex.moves.values())moveKeys.put(m,Dex.normalize(m.name));}

 private static final Pattern TURN=Pattern.compile("(?:턴|turn|TURN|Turn)\\s*([0-9]{1,3})|([0-9]{1,3})\\s*턴");
 private static final Pattern PCT=Pattern.compile("(?<![0-9])([0-9]{1,3})\\s*%");
 private static final Pattern FRACTION=Pattern.compile("(?<![0-9])([0-9]{1,3})\\s*/\\s*([0-9]{1,3})(?![0-9])");

 public static String joined(List<Line> lines){StringBuilder b=new StringBuilder();for(Line l:lines)b.append(l.text).append('\n');return b.toString();}

 /** Feed one recognized frame. Returns the frame-level observation. */
 public Observation update(List<Line> lines){return update(lines,false);}
 public Observation update(List<Line> lines,boolean visualPreview){
  String raw=joined(lines);String normalized=Dex.normalize(raw);frameSerial++;
  if(turn>0||own.active!=null||opp.active!=null)battleStarted=true;
  if(normalized.contains("급소")||normalized.contains("반동")||normalized.contains("날씨")||normalized.contains("독데미지")||normalized.contains("화상데미지")||normalized.contains("회복")||normalized.contains("열매")||normalized.contains("스텔스록")||normalized.contains("압정"))cancelImpact();
  Observation obs=Observation.parse(dex,identity,raw);
  speciesCache.clear();Observation.Phase previous=phase;Observation.Phase detected=obs.phase;
  int moveLabels=0;boolean explicitAction=false;for(Line l:lines){if(fuzzyMove(l.text)!=null)moveLabels++;String n=Dex.normalize(l.text);List<String> named=speciesIn(l.text);if(named.size()==1&&actionLine(l.text,n,named.get(0)))explicitAction=true;if(!battleStarted&&n.equals("선출"))detected=Observation.Phase.PREVIEW;}
  boolean command=lines.stream().anyMatch(l->Dex.normalize(l.text).equals("싸운다")||Dex.normalize(l.text).equals("싸우기")||Dex.normalize(l.text).equals("fight")||Dex.normalize(l.text).equals("command"));
  HudPair ownPair=strictLive?findPair(lines,false):null,oppPair=strictLive?findPair(lines,true):null;
  if(strictLive&&ownPair!=null&&oppPair!=null&&ownPair.name==oppPair.name){ownPair=null;oppPair=null;}
  if(strictLive&&(ownPair!=null&&oppPair!=null||command&&!visualPreview&&detected!=Observation.Phase.PREVIEW)){battleStarted=true;if(command&&detected!=Observation.Phase.SWITCH_MENU&&detected!=Observation.Phase.BATTLE_RESULT)detected=Observation.Phase.MOVE_MENU;}
  if(explicitAction&&detected!=Observation.Phase.BATTLE_RESULT)detected=Observation.Phase.RESOLVING;
  if(moveLabels>=2&&!(visualPreview&&!battleStarted)&&detected!=Observation.Phase.BATTLE_RESULT&&detected!=Observation.Phase.SWITCH_MENU&&detected!=Observation.Phase.RESOLVING)detected=Observation.Phase.MOVE_MENU;
  if(detected==Observation.Phase.BATTLE_RESULT){if(result.isEmpty()){result=obs.result;events.add("결과 "+result);}battleStarted=true;}
  else if(detected==Observation.Phase.RESOLVING||detected==Observation.Phase.MOVE_MENU||detected==Observation.Phase.SWITCH_MENU)battleStarted=true;
  if(!result.isEmpty())phase=Observation.Phase.BATTLE_RESULT;
  else if(!battleStarted&&(visualPreview||detected==Observation.Phase.PREVIEW||detected==Observation.Phase.UNKNOWN&&previous==Observation.Phase.PREVIEW))phase=Observation.Phase.PREVIEW;
  else if(battleStarted&&(detected==Observation.Phase.PREVIEW||detected==Observation.Phase.UNKNOWN))phase=Observation.Phase.UNKNOWN;
  else phase=detected;
  Integer shown=null;for(Line l:lines){Matcher m=TURN.matcher(l.text);if(m.find()){shown=Integer.parseInt(m.group(1)!=null?m.group(1):m.group(2));break;}}
  if(shown!=null&&shown>0&&shown<1000&&phase!=Observation.Phase.PREVIEW){battleStarted=true;if(shown!=turn)events.add("턴 "+shown+" (화면)");turn=shown;turnFromScreen=true;awaitingNextTurn=false;}
  else if(battleStarted&&turn==0&&phase!=Observation.Phase.BATTLE_RESULT){turn=1;events.add("턴 1 (추정)");}
  else if(phase==Observation.Phase.MOVE_MENU&&awaitingNextTurn){turn++;turnFromScreen=false;awaitingNextTurn=false;events.add("턴 "+turn+" (추정)");}
  if(turn>0&&phase==Observation.Phase.RESOLVING&&(explicitAction||moveMessage(normalized)||normalized.contains("기절")||normalized.contains("데미지")))awaitingNextTurn=true;
  // 2) buttons: OCR boxes whose text is exactly a move (move menu) or a Pokémon (switch menu)
  buttons.clear();controls.clear();lastLines=lines;
  for(Line l:lines){String c=control(Dex.normalize(l.text));if(c!=null&&!controls.containsKey(c))controls.put(c,l);}
  for(Line l:lines){String n=Dex.normalize(l.text);if(n.isEmpty())continue;
   if(phase==Observation.Phase.MOVE_MENU){Dex.Move m=fuzzyMove(l.text);if(m!=null)buttons.put(m.name,l);}
   if(phase==Observation.Phase.SWITCH_MENU||phase==Observation.Phase.PREVIEW)for(String id:speciesIn(l.text))if(Dex.normalize(name(id)).equals(n)||identity.candidates(l.text).equals(Set.of(id)))buttons.put(name(id),l);}
  if(phase==Observation.Phase.SWITCH_MENU){own.eligibleBench.clear();for(String label:buttons.keySet()){Dex.Species sp=dex.exact(label);if(sp!=null&&own.party.contains(base(sp.id))&&!own.fainted.contains(base(sp.id)))own.eligibleBench.add(base(sp.id));}}
  // 3) species lines with side + position
  double split=layout.previewSplitX;
  List<Line> hpLines=new ArrayList<>();for(Line l:lines){String n=Dex.normalize(l.text);if(!n.contains("pp")&&!n.contains("기술")&&fuzzyMove(l.text)==null&&(PCT.matcher(l.text).find()||FRACTION.matcher(l.text).find()))hpLines.add(l);}
  if(strictLive&&battleStarted&&phase!=Observation.Phase.BATTLE_RESULT){acceptHud(own,ownPair);acceptHud(opp,oppPair);}
  // Only preview-column evidence can populate the unselected roster.
  for(Line l:lines){
   String text=l.text,n=Dex.normalize(text);List<String> species=speciesIn(text);if(species.isEmpty())continue;
   if(phase==Observation.Phase.PREVIEW){
    if(species.size()!=1||!identity.candidates(text).equals(Set.of(species.get(0)))&&!n.equals(Dex.normalize(name(species.get(0)))))continue;
    String id=species.get(0);boolean opponent=l.cx()>Math.max(.64,split+.12);
    if(!opponent&&l.cx()>=Math.min(.36,split-.12))continue;
    SideState side=opponent?opp:own;
    if(side==own){adoptScreenOwn(base(id));}
    if(side==opp&&!manualOpp.isEmpty()&&!manualOpp.contains(base(id)))continue;
    if(side==opp&&registeredOwn.contains(base(id))&&!visualPreview&&!opp.visualIdentities.contains(base(id))&&!manualOpp.contains(base(id)))continue;
    // Opponent name OCR is only accepted in the right column of the game.
    if(side.party.size()<6||side.party.contains(base(id))){side.party.add(base(id));rememberForm(side,id);side.registeredOnly.remove(base(id));side.visualIdentities.remove(base(id));}
    continue;
   }
   if(!battleStarted||phase==Observation.Phase.BATTLE_RESULT)continue;
   String id=species.get(0);Boolean opponent=cueSide(n);
   boolean enter=entryMessage(n)&&!n.contains("선택");
   boolean actor=actionLine(text,n,id)||n.contains("먹었다")||n.contains("열매")||n.contains("잠들")||n.contains("화상")||n.contains("마비")||n.contains("독에")||n.contains("녹았다")||n.contains("기절")||n.contains("메가진화")||n.contains("특성")||n.contains("발동")||n.contains("올랐다")||n.contains("떨어졌다")||n.contains("걸렸다")||n.contains("회복")||n.contains("버텼");
   boolean hud=species.size()==1&&isHud(l,species)&&!actor&&!enter&&phase!=Observation.Phase.SWITCH_MENU&&(nearest(l,hpLines)!=null||n.contains("lv")||n.contains("레벨")||phase==Observation.Phase.MOVE_MENU&&(ownHudY>=0&&Math.abs(l.cy()-ownHudY)<.045||oppHudY>=0&&Math.abs(l.cy()-oppHudY)<.045));
   if(strictLive)hud=false;
   if(opponent==null&&hud)opponent=inferHudSide(l,id,hpLines);
   if(opponent==null&&(enter||actor)){
    // Unprefixed text is own only when it names the known own active or an explicit own entrance.
    if(enter||own.active!=null&&base(own.active).equals(base(id)))opponent=false;
    else if(opp.active!=null&&base(opp.active).equals(base(id))&&!own.party.contains(base(id)))opponent=true;
   }
   if(opponent==null)continue;
   if(opponent&&actor&&own.active==null&&opp.active==null&&(registeredOwn.isEmpty()||screenOnlyOwn)&&manualOpp.isEmpty()&&opp.visualIdentities.isEmpty())learnFromCue(id,true);
   SideState side=opponent?opp:own;
   if(!enter&&!hud&&(!actor||species.size()!=1))continue;
   if(side==own&&!registeredOwn.isEmpty()&&!registeredOwn.contains(base(id)))continue;
   String sp=resolveMega(text,form(side,id),side,n.contains("메가진화"));
   String b=base(sp);
   if(side==opp&&!manualOpp.isEmpty()&&!side.party.contains(b)&&!enter)continue;
   if(actor&&species.size()==1){
    evidence(side,sp,n,true);Dex.Move seen=revealedMove(n,sp);if(seen!=null&&actionLine(text,n,id)){
     if(!strictLive&&side.active==null&&side.party.contains(b)&&!side.fainted.contains(b)&&side.entered.size()<3){noteEnter(side,sp);side.active=sp;side.hpPercent=side.lastHp.getOrDefault(b,-1);events.add((opponent?"상대 ":"내 ")+name(sp)+" 출전 확인");}
     observeMove(side,sp,seen);
    }
    if(n.contains("기절")){side.entered.add(b);if(side.fainted.add(b))events.add((opponent?"상대 ":"내 ")+name(sp)+" 기절");if(side.active!=null&&base(side.active).equals(b)){side.hpPercent=0;side.lastHp.put(b,0);}continue;}
   }
   // Damage, move, ability and status messages do not change the active Pokémon.
   if(!enter&&!hud&&!(n.contains("메가진화")&&side.active!=null&&base(side.active).equals(b)))continue;
   if(strictLive&&enter){
    HudPair anchor=side==own?ownPair:oppPair;
    if(anchor!=null&&!base(anchor.id).equals(b))continue;
    if(anchor==null&&side.active!=null&&!base(side.active).equals(b))side.hudFrame=-100;
   }
   if(side.fainted.contains(b)||side.entered.size()>=3&&!side.entered.contains(b))continue;
   if(side.party.size()>=6&&!side.party.contains(b)){String weak=side.visualIdentities.stream().filter(x->!side.entered.contains(x)).findFirst().orElse(null);if(weak==null)continue;side.party.remove(weak);side.visualIdentities.remove(weak);side.forms.remove(weak);}
   side.party.add(b);rememberForm(side,sp);
   noteEnter(side,sp);side.registeredOnly.remove(b);side.visualOnly.remove(b);side.visualIdentities.remove(b);
   if(side.megaSpecies!=null&&base(side.megaSpecies).equals(b))sp=side.megaSpecies;
   if(side.active==null||!base(side.active).equals(b)){cancelImpact();side.active=sp;side.hpPercent=side.lastHp.getOrDefault(b,-1);side.hpCurrent=side.hpMax=-1;events.add((opponent?"상대 ":"내 ")+name(sp)+" 등장");}else side.active=sp;
   if(hud)attachHp(side,l,hpLines);
   if(strictLive&&enter)side.trustedEntered.add(b);
  }
  return obs;
 }

 /** Conservative visual evidence from a configured own/opponent slot. The caller must
  * reject ambiguous forms and require repeated matches. OCR facts take priority. */
 public boolean applyVisual(String id,boolean opponent,boolean preview,boolean ocrConflict){
  if(ocrConflict||!dex.species.containsKey(id))return false;
  SideState side=opponent?opp:own;String b=base(id);
  if(preview){if(!previewAllowed()||phase!=Observation.Phase.PREVIEW||side==own&&!adoptScreenOwn(b)||side.party.size()>=6&&!side.party.contains(b)||side==opp&&!manualOpp.isEmpty()&&!manualOpp.contains(b))return false;if(side.party.add(b))side.visualIdentities.add(b);rememberForm(side,id);side.registeredOnly.remove(b);return true;}
  if(strictLive)return false; // Visual candidates cannot replace a current battle HUD identity.
  if(phase!=Observation.Phase.MOVE_MENU&&phase!=Observation.Phase.SWITCH_MENU&&phase!=Observation.Phase.RESOLVING)return false;
  if(side.fainted.contains(b)||side.entered.size()>=3&&!side.entered.contains(b)||side.party.size()>=6&&!side.party.contains(b)||side==own&&!registeredOwn.isEmpty()&&!registeredOwn.contains(b))return false;
  if(side.active!=null&&!base(side.active).equals(b)){
   // Only accept a new visual active in a stable action menu, from the known party,
   // and never overrule a current frame that identifies the existing active by name.
   if(phase!=Observation.Phase.MOVE_MENU||!side.party.contains(b))return false;
   for(Line line:lastLines){List<String> named=speciesIn(line.text);if(named.size()==1&&base(named.get(0)).equals(base(side.active))&&isHud(line,named))return false;}
   noteEnter(side,id);side.visualOnly.add(b);side.active=id;side.hpPercent=side.lastHp.getOrDefault(b,-1);side.hpCurrent=side.hpMax=-1;events.add((opponent?"상대 ":"내 ")+name(id)+" 교체 · 시각 추정");
  }
  if(side.fainted.contains(b)||side.entered.size()>=3&&!side.entered.contains(b)||side.party.size()>=6&&!side.party.contains(b)||side==own&&!registeredOwn.isEmpty()&&!registeredOwn.contains(b))return false;
  if(side.active==null){battleStarted=true;rememberForm(side,id);noteEnter(side,id);side.visualOnly.add(b);side.active=id;side.hpPercent=side.lastHp.getOrDefault(b,-1);side.hpCurrent=side.hpMax=-1;side.party.add(b);events.add((opponent?"상대 ":"내 ")+name(id)+" · 시각 추정");}
  return true;
 }
 /** Preview columns: split at the largest horizontal gap between species boxes. */
 private double previewSplit(List<Line> lines){List<Double> xs=new ArrayList<>();for(Line l:lines)if(!speciesIn(l.text).isEmpty())xs.add(l.cx());Collections.sort(xs);double best=.5,gap=0;for(int i=1;i<xs.size();i++){double g=xs.get(i)-xs.get(i-1);if(g>gap){gap=g;best=(xs.get(i)+xs.get(i-1))/2;}}return gap>.15?best:layout.previewSplitX;}
 /** HUD side from screen content, in order: known party, HP format (own shows a/b, opponent shows %), learned HUD position, default. */
 private boolean inferHudSide(Line l,String id,List<Line> hpLines){
  String b=base(id);boolean inOwn=own.party.contains(b),inOpp=opp.party.contains(b);Boolean side=null;
  if(side==null){Line h=nearest(l,hpLines);if(h!=null){if(FRACTION.matcher(h.text).find())side=false;else if(PCT.matcher(h.text).find())side=true;}}
  if(side!=null){if(side)oppHudY=l.cy();else ownHudY=l.cy();return side;}
  if(ownHudY>=0||oppHudY>=0){double dOwn=ownHudY<0?9:Math.abs(l.cy()-ownHudY),dOpp=oppHudY<0?9:Math.abs(l.cy()-oppHudY);if(ownHudY<0)dOwn=Math.abs(l.cy()-(1-oppHudY));if(oppHudY<0)dOpp=Math.abs(l.cy()-(1-ownHudY));return dOpp<dOwn;}
  return layout.opponentTop?l.cy()<layout.hudSplitY:l.cy()>=layout.hudSplitY;
 }
 /** A "상대" message about a Pokémon that preview placed on our side means the preview columns were swapped. */
 private void learnFromCue(String id,boolean opponent){String b=base(id);
  if(!registeredOwn.isEmpty()&&!screenOnlyOwn)return;
  if(opponent&&own.party.contains(b)&&!opp.party.contains(b)||!opponent&&opp.party.contains(b)&&!own.party.contains(b)){
   Set<String> t=new LinkedHashSet<>(own.party);own.party.clear();own.party.addAll(opp.party);opp.party.clear();opp.party.addAll(t);previewOwnLeft=!previewOwnLeft;if(screenOnlyOwn){registeredOwn.clear();registeredOwn.addAll(own.party);}events.add("선출 화면 좌우 자동 보정");}}
 private Line nearest(Line name,List<Line> hpLines){Line best=null;double bd=layout.hpRadius;for(Line h:hpLines){double d=Math.hypot(h.cx()-name.cx(),(h.cy()-name.cy())*1.5);if(d<bd){bd=d;best=h;}}return best;}
 public String buttonSummary(){if(buttons.isEmpty())return "";List<String> out=new ArrayList<>();for(var e:buttons.entrySet()){Line l=e.getValue();out.add(screenW>0?e.getKey()+"("+Math.round(l.cx()*screenW)+","+Math.round(l.cy()*screenH)+")":String.format(Locale.ROOT,"%s(%.0f%%,%.0f%%)",e.getKey(),l.cx()*100,l.cy()*100));}return "버튼 좌표: "+String.join(" ",out)+"\n";}
 private boolean isHud(Line l,List<String> species){String n=Dex.normalize(l.text);if(n.length()>24)return false;for(String s:species)if(n.length()<=Dex.normalize(name(s)).length()+8)return true;return false;}

 private boolean actionLine(String text,String n,String id){if(moveMessage(n))return true;return text.contains("!")&&n.startsWith("상대의"+Dex.normalize(name(id))+"의")&&revealedMove(n,id)!=null||text.contains("!")&&n.startsWith(Dex.normalize(name(id))+"의")&&revealedMove(n,id)!=null;}
 private static boolean moveMessage(String n){return n.contains("사용했다")||n.contains("썼다")||n.contains("사용했");}
 private static boolean entryMessage(String n){return n.contains("내보냈")||n.contains("내보내")||n.startsWith("가랏")||n.startsWith("가라")||n.startsWith("부탁해")||n.startsWith("나와라")||n.contains("교체되어나왔");}
 private static Boolean cueSide(String n){
  if(n.startsWith("상대의")||n.startsWith("상대"))return true;
  if(n.startsWith("가랏")||n.startsWith("가라")||n.startsWith("부탁해")||n.startsWith("힘내")||n.contains("돌아와"))return false;
  return null;
 }

 private void attachHp(SideState side,Line name,List<Line> hpLines){
  List<Line> permitted=new ArrayList<>();for(Line h:hpLines){if(side==opp&&FRACTION.matcher(h.text).find())continue;permitted.add(h);}Line best=nearest(name,permitted);
  if(best==null)return;
  Matcher f=FRACTION.matcher(best.text);Matcher p=PCT.matcher(best.text);
  int pct;
  if(f.find()){int cur=Integer.parseInt(f.group(1)),max=Integer.parseInt(f.group(2));if(max==0||cur>max)return;if(side==own&&pendingHp>0&&pendingMax==max&&side.active!=null&&base(side.active).equals(pendingDefender)&&turn-pendingTurn>=0&&turn-pendingTurn<=1&&cur<pendingHp){
   if(opp.damageEvidence.size()<24&&once("damage",pendingAttacker,pendingMove+"|"+pendingHp+"|"+cur))opp.damageEvidence.add(new DamageEvidence(pendingAttacker,pendingDefender,pendingMove,pendingHp-cur,max));cancelImpact();
  }
  side.hpCurrent=cur;side.hpMax=max;pct=(int)Math.round(cur*100.0/max);}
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
   chosen=options.size()==1?options.get(0).id:null;
   for(Dex.Species o:options){if(o.en.endsWith("-x")&&(n.contains("메가"+Dex.normalize(s.name)+"x")))chosen=o.id;if(o.en.endsWith("-y")&&(n.contains("메가"+Dex.normalize(s.name)+"y")))chosen=o.id;}
  }
  if(chosen==null)return id;
  if(!side.megaUsed||side.megaSpecies==null){side.megaUsed=true;side.megaSpecies=chosen;events.add((side==opp?"상대 ":"내 ")+name(id)+" 메가진화 → "+chosen);}
  return chosen;
 }

 private List<String> speciesIn(String text){
  List<String> cached=speciesCache.get(text);if(cached!=null)return cached;
  String n=Dex.normalize(text);List<String> out=new ArrayList<>();Set<String> direct=identity.candidates(text);
  if(direct.size()==1)out.addAll(direct);else if(direct.isEmpty())for(var key:speciesKeys){if(!n.contains(key.getKey()))continue;boolean inside=false;for(String id:out)if(Dex.normalize(dex.species.get(id).name).contains(key.getKey()))inside=true;if(!inside)out.add(key.getValue());}
  if(speciesCache.size()<500)speciesCache.put(text,out);return out;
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

