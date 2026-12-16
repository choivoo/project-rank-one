package com.rankone.mobile;
import android.graphics.Bitmap;
import com.rankone.core.*;
import java.util.*;
/** Finds symmetric preview icon layouts using registered own-team anchors.
 * It never treats a weak match or the fallback geometry as a real opponent. */
final class AutoPreviewScanner {
 private static final class Grid {final List<VisualIdentity.Region> own,opp;final boolean leftCrop;Grid(List<VisualIdentity.Region>a,List<VisualIdentity.Region>b,boolean c){own=a;opp=b;leftCrop=c;}}
 private final SpeciesVision icons;
 private final Set<String> eligible=new HashSet<>();
 private final List<Grid> candidates=new ArrayList<>();
 private final Map<Integer,String> last=new HashMap<>();private final Map<Integer,Integer> streak=new HashMap<>();
 private int cursor,slotCursor;private final int[] misses=new int[6];private final String[] confirmed=new String[6];private final String[] hints=new String[6];private final Map<Integer,List<String>> alternatives=new HashMap<>();
 record SlotChoices(int index,String confirmed,List<String> ids){}private Grid locked;private int anchorCount;private PreviewGeometry.Rows actual;
 AutoPreviewScanner(SpeciesVision source,Dex d){
  for(Dex.Species p:d.battleList())eligible.add(d.baseId(p));
  List<SpeciesVision.Ref> refs=new ArrayList<>();
  for(var r:source.refs)if(r.view.startsWith("champions-icon")){refs.add(r);eligible.add(source.base(r.id));}
  if(refs.isEmpty())for(var r:source.refs)if(r.view.startsWith("sv-icon")&&eligible.contains(source.base(r.id)))refs.add(r);
  icons=new SpeciesVision(refs,d.baseSpecies);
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
 private VisualIdentity.Region iconRegion(Bitmap bmp,PreviewGeometry.Rows rows,int slot,boolean opponent){
  double h=rows.pitch()*.96,w=Math.min(.15,h*bmp.getHeight()/bmp.getWidth()*1.12);
  double y=rows.center(slot)+(opponent?.05:.08)*rows.pitch();double x=opponent?rows.rightIcon():rows.leftIcon();
  return VisualIdentity.Region.parse(100*(x-w/2)+","+100*(y-h/2)+","+100*w+","+100*h);
 }
 private String actualId(Bitmap bmp,PreviewGeometry.Rows rows,int slot,boolean opponent,Set<String> allowed){
  try{
   var r=iconRegion(bmp,rows,slot,opponent);
   var result=icons.search(VisualStore.previewIcon(bmp,r,opponent),allowed);
   if(opponent)rememberChoices(slot,result);
   if(result.id()==null){
    // Recheck a smaller central crop without the adjacent gender/type badges.
    float w=r.w*.84f,h=r.h*.91f;
    var inner=VisualIdentity.Region.parse((100*(r.x+(r.w-w)/2))+","+(100*(r.y+(r.h-h)/2))+","+(100*w)+","+(100*h));
    var alt=icons.search(VisualStore.previewIcon(bmp,inner,opponent),allowed);
    if(opponent)rememberChoices(slot,alt);
    if(alt.id()!=null)result=alt;
    else if(!result.candidates.isEmpty()&&!alt.candidates.isEmpty()){
     var top=result.candidates.get(0);var also=alt.candidates.get(0);
     // Only promote a moderately distorted sprite with independent crop agreement
     // and a clear species separation. Otherwise leave it as a candidate.
     if(icons.base(top.id).equals(icons.base(also.id))&&top.distance<.125&&also.distance<.125&&gap(result)>.021&&gap(alt)>.021){
      if(opponent)hints[slot]=icons.base(top.id);return icons.base(top.id);
     }
    }
   }
   if(opponent)hints[slot]=result.candidates.isEmpty()?null:icons.base(result.candidates.get(0).id);
   return result.id()==null?null:icons.base(result.id());
  }catch(RuntimeException e){return null;}
 }
 private void rememberChoices(int slot,SpeciesVision.Result result){
  if(result.candidates.isEmpty())return;
  LinkedHashSet<String> ids=new LinkedHashSet<>();for(var c:result.candidates)if(c.distance<.23&&ids.size()<3)ids.add(icons.base(c.id));for(String id:alternatives.getOrDefault(slot,List.of()))if(ids.size()<3)ids.add(id);
  alternatives.put(slot,List.copyOf(ids));
 }
 List<SlotChoices> choices(){List<SlotChoices> out=new ArrayList<>();for(int i=0;i<6;i++)out.add(new SlotChoices(i,confirmed[i],alternatives.getOrDefault(i,List.of())));return List.copyOf(out);}
 private double gap(SpeciesVision.Result r){
  if(r.candidates.isEmpty())return 0;var best=r.candidates.get(0);
  for(var c:r.candidates)if(!icons.base(c.id).equals(icons.base(best.id)))return c.distance-best.distance;
  return 0; // no meaningful runner-up
 }
 private void observe(String id,int slot,BattleTracker t){
  if(id==null){if(++misses[slot]>=4){last.remove(slot);streak.remove(slot);}return;}
  misses[slot]=0;
  int n=id.equals(last.get(slot))?streak.getOrDefault(slot,0)+1:1;last.put(slot,id);streak.put(slot,n);
  if(n>=2){
   for(int i=0;i<6;i++)if(i!=slot&&id.equals(confirmed[i]))return;
   String old=confirmed[slot];if(old!=null&&!old.equals(id)&&t.opp.visualIdentities.contains(old)){
    t.opp.party.remove(old);t.opp.visualIdentities.remove(old);
   }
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
  if(!t.manualOpponentIds().isEmpty()||icons.refs.isEmpty()||t.opp.party.size()==6)return "";
  if(rows==null)return "선출 카드 탐색 · 상대 "+t.opp.party.size()+"/6";
  actual=rows;t.phase=Observation.Phase.PREVIEW;
  return scanActual(bmp,t,System.nanoTime()+Math.max(10,budgetMs)*1000000L);
 }
 private String scanActual(Bitmap bmp,BattleTracker t,long deadline){
  int checked=0;while(checked<6&&(checked==0||System.nanoTime()<deadline)){
   int slot=slotCursor++%6;checked++;
   String id=actualId(bmp,actual,slot,true,eligible);observe(id,slot,t);
   if(System.nanoTime()<deadline){String own=actualId(bmp,actual,slot,false,t.ownRegistered());if(own!=null)t.applyVisual(own,false,true,false);}
  }
  return "선출 카드 6슬롯 발견 · 상대 "+t.opp.party.size()+"/6 · 미확정 슬롯 재검증";
 }
 String scan(Bitmap bmp,BattleTracker t,long budgetMs){
  if(icons.refs.isEmpty()||t.ownRegistered().size()<3||!t.manualOpponentIds().isEmpty())return "자동 외형 위치 탐색: 등록 파티/참조 필요";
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
  for(int j=0;j<6&&(j==0||System.nanoTime()<deadline);j++){int i=slotCursor++%6;observe(detect(bmp,locked.opp.get(i),locked.leftCrop,eligible),i,t);}
  return "자동 외형 위치 후보 · 상대 "+t.opp.party.size()+"/6 (시각 추정)";
 }
 String candidatesText(Dex dex){StringJoiner j=new StringJoiner(" / ");for(int i=0;i<6;i++)if(confirmed[i]==null&&hints[i]!=null&&dex.species.containsKey(hints[i]))j.add((i+1)+"번 "+dex.species.get(hints[i]).name+"?");return j.toString();}
 void reset(){cursor=0;slotCursor=0;actual=null;locked=null;anchorCount=0;last.clear();streak.clear();Arrays.fill(misses,0);Arrays.fill(confirmed,null);Arrays.fill(hints,null);alternatives.clear();}
}
