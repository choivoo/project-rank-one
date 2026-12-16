package com.rankone.mobile;
import android.graphics.Bitmap;
import com.rankone.core.*;
import java.util.*;
/** Finds symmetric preview icon layouts using registered own-team anchors.
 * It never treats a weak match or the fallback geometry as a real opponent. */
final class AutoPreviewScanner {
 private static final class Grid {final List<VisualIdentity.Region> own,opp;final boolean leftCrop;Grid(List<VisualIdentity.Region>a,List<VisualIdentity.Region>b,boolean c){own=a;opp=b;leftCrop=c;}}
 private final SpeciesVision icons;private final SpeciesVision broadIcons;
 private final Set<String> eligible=new HashSet<>();
 private final List<Grid> candidates=new ArrayList<>();
 private final Map<Integer,String> last=new HashMap<>();private final Map<Integer,Integer> streak=new HashMap<>();
 private int cursor,slotCursor;private final int[] misses=new int[6];private final String[] confirmed=new String[6];private final String[] hints=new String[6];private final Map<Integer,List<String>> alternatives=new HashMap<>();
 record SlotChoices(int index,String confirmed,List<String> ids){}private Grid locked;private int anchorCount;private PreviewGeometry.Rows actual;
 AutoPreviewScanner(SpeciesVision source,Dex d){
  for(Dex.Species p:d.battleList())eligible.add(d.baseId(p));
  List<SpeciesVision.Ref> refs=new ArrayList<>();
  for(var r:source.refs)if(r.view.startsWith("champions-icon")){refs.add(r);eligible.add(source.base(r.id));}
  Set<String> have=new HashSet<>();for(var r:refs)have.add(r.id);
  for(var r:source.refs){Dex.Species sp=d.species.get(r.id);if(r.view.startsWith("sv-icon")&&sp!=null&&eligible.contains(source.base(r.id))&&(!have.contains(r.id)||sp.en.contains("-alola")||sp.en.contains("-galar")||sp.en.contains("-hisui")||sp.en.contains("-paldea")))refs.add(r);}
  icons=new SpeciesVision(refs,d.baseSpecies);
  List<SpeciesVision.Ref> broad=new ArrayList<>(refs);for(var r:source.refs)if((r.view.equals("front")||r.view.equals("home"))&&eligible.contains(source.base(r.id))&&!have.contains(r.id))broad.add(r);
  broadIcons=new SpeciesVision(broad,d.baseSpecies);
  addPair("4,12,40,76","56,12,40,76",2);addPair("4,12,40,76","56,12,40,76",3);
  addPair("2,18,28,72","70,18,28,72",1);addPair("6,20,38,65","56,20,38,65",1);
  addPair("8,17,38,65","54,17,38,65",2);addPair("2,10,46,78","52,10,46,78",3);
  addPair("5,12,90,30","5,57,90,30",6);addPair("5,12,90,30","5,57,90,30",3);
  addPair("10,17,80,27","10,53,80,27",6);addPair("8,5,84,40","8,55,84,40",3);
 }
 private void addPair(String left,String right,int cols){var a=VisualStore.grid(left,""+cols);var b=VisualStore.grid(right,""+cols);for(boolean leftCrop:new boolean[]{false,true}){candidates.add(new Grid(a,b,leftCrop));candidates.add(new Grid(b,a,leftCrop));}}
 private static VisualIdentity.Region crop(Bitmap b,VisualIdentity.Region cell,boolean left){
  float ratio=b.getWidth()/(float)b.getHeight();float side=Math.min(cell.w*ratio,cell.h)*.90f;
  float w=side/ratio,h=side,x=cell.x+(cell.w-w)*(left?.12f:.5f),y=cell.y+(cell.h-h)*.5f;
  return VisualIdentity.Region.parse((100*x)+","+(100*y)+","+(100*w)+","+(100*h));
 }
 private String detect(Bitmap bmp,VisualIdentity.Region cell,boolean left,Set<String> allowed){
  try{var r=icons.search(VisualStore.catalogCrop(bmp,crop(bmp,cell,left)),allowed);String id=r.id();return id==null?null:icons.base(id);}catch(RuntimeException e){return null;}
 }
 private VisualIdentity.Region iconRegion(Bitmap bmp,PreviewGeometry.Rows rows,int slot,boolean opponent,double scale,double xShift){
  double p=rows.pitch(opponent),h=p*.96*scale,w=Math.min(.15,h*bmp.getHeight()/bmp.getWidth()*1.12);
  double y=rows.center(slot,opponent)+(opponent?.05:.08)*p;double x=(opponent?rows.rightIcon():rows.leftIcon())+xShift*w;
  double left=Math.max(0,x-w/2),top=Math.max(0,y-h/2);w=Math.min(w,1-left);h=Math.min(h,1-top);
  return VisualIdentity.Region.parse(100*left+","+100*top+","+100*w+","+100*h);
 }
 private String actualId(Bitmap bmp,PreviewGeometry.Rows rows,int slot,boolean opponent,Set<String> allowed,long deadline){
  try{
   List<SpeciesVision.Result> variants=new ArrayList<>();
   // Distinct tight/shifted crops exclude adjacent type and sex badges.
   double[][] crops={{1,0},{.84,0},{.86,-.13},{.86,.13}};
   int phase=variantCursor[slot]++%3;
   variants.add(icons.search(VisualStore.previewIcon(bmp,iconRegion(bmp,rows,slot,opponent,1,0),opponent),allowed));
   for(int j=0;j<2&&System.nanoTime()<deadline;j++){double[] v=crops[1+(phase+j)%3];variants.add(icons.search(VisualStore.previewIcon(bmp,iconRegion(bmp,rows,slot,opponent,v[0],v[1]),opponent),allowed));}
   var decision=PreviewConsensus.decide(icons,variants);
   if(opponent&&decision.id()==null&&System.nanoTime()<deadline){
    // Retry unresolved slots against the alternate sprite family, without relaxing confidence.
    for(double shift:new double[]{-.20,.20}){if(System.nanoTime()>=deadline)break;variants.add(broadIcons.search(VisualStore.previewIcon(bmp,iconRegion(bmp,rows,slot,true,.98,shift),true),allowed));}
    decision=PreviewConsensus.decide(icons,variants);
   }
   if(opponent){alternatives.put(slot,decision.candidates());hints[slot]=decision.candidates().isEmpty()?null:decision.candidates().get(0);}
   return decision.id();
  }catch(RuntimeException e){if(opponent){alternatives.remove(slot);hints[slot]=null;}return null;}
 }
 private final int[] variantCursor=new int[6];
 List<SlotChoices> choices(){List<SlotChoices> out=new ArrayList<>();for(int i=0;i<6;i++)out.add(new SlotChoices(i,confirmed[i],alternatives.getOrDefault(i,List.of())));return List.copyOf(out);}
 private void observe(String id,int slot,BattleTracker t){
  if(id==null){if(++misses[slot]>=4){last.remove(slot);streak.remove(slot);}return;}
  misses[slot]=0;
  int n=id.equals(last.get(slot))?streak.getOrDefault(slot,0)+1:1;last.put(slot,id);streak.put(slot,n);
  if(n>=2){
   for(int i=0;i<6;i++)if(i!=slot&&confirmed[i]!=null&&icons.base(id).equals(icons.base(confirmed[i])))return;
   String old=confirmed[slot];if(old!=null&&!icons.base(old).equals(icons.base(id)))t.removeVisualPreview(old);
   if(t.applyVisual(id,true,true,false))confirmed[slot]=id;
  }
 }
 static PreviewGeometry.Rows coloredRows(Bitmap bmp){
  int sw=Math.min(360,bmp.getWidth()),sh=Math.max(1,Math.round(sw*(float)bmp.getHeight()/bmp.getWidth()));
  if(sh>420){sw=Math.max(1,sw*420/sh);sh=420;}
  Bitmap small=Bitmap.createScaledBitmap(bmp,sw,sh,true);
  try{int w=small.getWidth(),h=small.getHeight();int[] px=new int[w*h];small.getPixels(px,0,w,0,0,w,h);return PreviewGeometry.fromBands(px,w,h);}finally{if(small!=bmp)small.recycle();}
 }
 String scanEarly(Bitmap bmp,BattleTracker t,PreviewGeometry.Rows rows,long budgetMs){
  if(!t.previewAllowed()||t.manualOpponentIds().size()>=6||icons.refs.isEmpty())return "";
  if(rows==null)return "선출 카드 탐색 · 상대 "+t.opp.party.size()+"/6";
  actual=rows;t.phase=Observation.Phase.PREVIEW;
  return scanActual(bmp,t,System.nanoTime()+Math.max(10,budgetMs)*1000000L);
 }
 private String scanActual(Bitmap bmp,BattleTracker t,long deadline){
  int checked=0;while(checked<6&&(checked==0||System.nanoTime()<deadline)){
   int slot=slotCursor++%6;checked++;
   String id=actualId(bmp,actual,slot,true,eligible,deadline);observe(id,slot,t);
   if(System.nanoTime()<deadline){String own=actualId(bmp,actual,slot,false,t.ownRegistered(),deadline);if(own!=null)t.applyVisual(own,false,true,false);}
  }
  return "선출 카드 6슬롯 발견 · 상대 "+t.opp.party.size()+"/6 · 미확정 슬롯 재검증";
 }
 String scan(Bitmap bmp,BattleTracker t,long budgetMs){
  if(!t.previewAllowed()||icons.refs.isEmpty()||t.ownRegistered().size()<3||t.manualOpponentIds().size()>=6)return "자동 외형 위치 탐색: 등록 파티/참조 필요";
  long deadline=System.nanoTime()+Math.max(10,budgetMs)*1000000L;
  actual=coloredRows(bmp);
  if(actual!=null)return scanActual(bmp,t,deadline);
  if(locked==null){
   int checks=0;while(checks<5&&System.nanoTime()<deadline){Grid g=candidates.get(cursor++%candidates.size());checks++;Set<String> found=new HashSet<>();
    for(var cell:g.own){if(System.nanoTime()>deadline&&found.size()<3)break;String id=detect(bmp,cell,g.leftCrop,t.ownRegistered());if(id!=null)found.add(id);}
    anchorCount=Math.max(anchorCount,found.size());if(found.size()>=3){locked=g;break;}
   }
  }
  if(locked==null)return "외형 위치 자동 탐색 · 내 기준 "+anchorCount+"/6 · 상대 수동 보정 가능";
  for(int j=0;j<6&&(j==0||System.nanoTime()<deadline);j++){int i=slotCursor++%6;
   try{var r=icons.search(VisualStore.catalogCrop(bmp,crop(bmp,locked.opp.get(i),locked.leftCrop)),eligible);var d=PreviewConsensus.decide(icons,List.of(r));alternatives.put(i,d.candidates());hints[i]=d.candidates().isEmpty()?null:d.candidates().get(0);observe(d.id(),i,t);}catch(RuntimeException ignored){}
  }
  return "자동 외형 위치 후보 · 상대 "+t.opp.party.size()+"/6 (시각 추정)";
 }
 String candidatesText(Dex dex){StringJoiner j=new StringJoiner(" / ");for(int i=0;i<6;i++)if(confirmed[i]==null&&hints[i]!=null&&dex.species.containsKey(hints[i]))j.add((i+1)+"번 "+dex.species.get(hints[i]).name+"?");return j.toString();}
 void reset(){cursor=0;slotCursor=0;actual=null;locked=null;anchorCount=0;last.clear();streak.clear();Arrays.fill(misses,0);Arrays.fill(variantCursor,0);Arrays.fill(confirmed,null);Arrays.fill(hints,null);alternatives.clear();}
}

