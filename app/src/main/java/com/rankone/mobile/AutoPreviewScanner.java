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
 private int cursor,slotCursor;private Grid locked;private int anchorCount;private PreviewGeometry.Rows actual;
 AutoPreviewScanner(SpeciesVision source,Dex d){
  for(Dex.Species p:d.battleList())eligible.add(d.baseId(p));
  List<SpeciesVision.Ref> refs=new ArrayList<>();
  for(var r:source.refs)if(r.view.startsWith("champions-icon")&&eligible.contains(source.base(r.id)))refs.add(r);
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
  double h=rows.pitch()*.91,w=Math.min(.085,h*bmp.getHeight()/bmp.getWidth()*1.06);
  double y=rows.center(slot)+(opponent?0:.10*rows.pitch());double x=opponent?rows.rightIcon():rows.leftIcon();
  return VisualIdentity.Region.parse(100*(x-w/2)+","+100*(y-h/2)+","+100*w+","+100*h);
 }
 private String actualId(Bitmap bmp,PreviewGeometry.Rows rows,int slot,boolean opponent,Set<String> allowed){
  try{
   var r=iconRegion(bmp,rows,slot,opponent);
   var result=icons.search(VisualStore.previewIcon(bmp,r,opponent),allowed);
   if(result.id()==null)result=icons.search(VisualStore.catalogCrop(bmp,r),allowed);
   return result.id()==null?null:icons.base(result.id());
  }catch(RuntimeException e){return null;}
 }
 private void observe(String id,int slot,BattleTracker t){
  if(id==null){last.remove(slot);streak.remove(slot);return;}
  int n=id.equals(last.get(slot))?streak.getOrDefault(slot,0)+1:1;last.put(slot,id);streak.put(slot,n);
  if(n>=2)t.applyVisual(id,true,true,false);
 }
 private PreviewGeometry.Rows coloredRows(Bitmap bmp){
  Bitmap small=Bitmap.createScaledBitmap(bmp,180,Math.max(90,Math.round(180f*bmp.getHeight()/bmp.getWidth())),true);
  try{int w=small.getWidth(),h=small.getHeight();int[] px=new int[w*h];small.getPixels(px,0,w,0,0,w,h);return PreviewGeometry.fromBands(px,w,h);}finally{if(small!=bmp)small.recycle();}
 }
 String scanEarly(Bitmap bmp,BattleTracker t,long budgetMs){
  if(!t.beforeActive()||!t.manualOpponentIds().isEmpty()||icons.refs.isEmpty()||t.opp.party.size()==6)return "";
  if(actual==null)actual=coloredRows(bmp);
  if(actual==null)return "";
  return scanActual(bmp,t,System.nanoTime()+Math.max(10,budgetMs)*1000000L);
 }
 private String scanActual(Bitmap bmp,BattleTracker t,long deadline){
  int checked=0;while(checked<6&&(checked==0||System.nanoTime()<deadline)){
   int slot=slotCursor++%6;checked++;
   String id=actualId(bmp,actual,slot,true,eligible);observe(id,slot,t);
   if(System.nanoTime()<deadline){String own=actualId(bmp,actual,slot,false,t.ownRegistered());if(own!=null)t.applyVisual(own,false,true,false);}
  }
  return "선출 카드 외형 · 상대 "+t.opp.party.size()+"/6 · 반복 일치 검증";
 }
 String scan(Bitmap bmp,BattleTracker t,long budgetMs){
  if(icons.refs.isEmpty()||t.ownRegistered().size()<3||!t.manualOpponentIds().isEmpty())return "자동 외형 위치 탐색: 등록 파티/참조 필요";
  long deadline=System.nanoTime()+Math.max(10,budgetMs)*1000000L;
  if(actual==null){actual=coloredRows(bmp);if(actual==null)actual=PreviewGeometry.fromNames(t.lastLines,t.dex,t.ownRegistered());}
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
 void reset(){cursor=0;slotCursor=0;actual=null;locked=null;anchorCount=0;last.clear();streak.clear();}
}
