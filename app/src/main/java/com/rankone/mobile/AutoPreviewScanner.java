package com.rankone.mobile;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.content.res.AssetManager;
import com.rankone.core.*;
import java.util.*;
/** Finds symmetric preview icon layouts using registered own-team anchors.
 * It never treats a weak match or the fallback geometry as a real opponent. */
final class AutoPreviewScanner {
 private static final class Grid {final List<VisualIdentity.Region> own,opp;final boolean leftCrop;Grid(List<VisualIdentity.Region>a,List<VisualIdentity.Region>b,boolean c){own=a;opp=b;leftCrop=c;}}
 private final SpeciesVision icons;private final SpeciesVision broadIcons;private final Dex dex;private final PreviewTypeHints typeHints;
 private final Set<String> eligible=new HashSet<>();
 private final List<Grid> candidates=new ArrayList<>();
 private final Map<Integer,String> last=new HashMap<>();private final Map<Integer,Integer> streak=new HashMap<>();
 private int cursor,slotCursor;private final int[] misses=new int[6];private final String[] confirmed=new String[6];private final String[] hints=new String[6];private final Map<Integer,List<String>> alternatives=new HashMap<>();
 record SlotChoices(int index,String confirmed,List<String> ids){}private Grid locked;private int anchorCount;private PreviewGeometry.Rows actual;
 AutoPreviewScanner(SpeciesVision source,Dex d,AssetManager assets){
  dex=d;Map<String,int[]> refsByType=new HashMap<>();for(int i=0;i<PreviewTypeHints.API_TYPES.length;i++)try(var in=assets.open("generated/vision/types/"+(i+1)+".png")){Bitmap img=BitmapFactory.decodeStream(in);if(img==null)continue;Bitmap small=Bitmap.createScaledBitmap(img,PreviewTypeHints.SIZE,PreviewTypeHints.SIZE,true);int[] a=new int[PreviewTypeHints.SIZE*PreviewTypeHints.SIZE];small.getPixels(a,0,PreviewTypeHints.SIZE,0,0,PreviewTypeHints.SIZE,PreviewTypeHints.SIZE);refsByType.put(PreviewTypeHints.API_TYPES[i],a);if(small!=img)small.recycle();img.recycle();}catch(Exception ignored){}
  typeHints=new PreviewTypeHints(refsByType);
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
 private Set<String> badgeTypes(Bitmap bmp,PreviewGeometry.Rows rows,int slot,long deadline){
  double pitch=rows.pitch(true),aspect=bmp.getHeight()/(double)bmp.getWidth(),cy=rows.center(slot,true),cx=rows.rightIcon();
  List<PreviewTypeHints.Tile> hits=new ArrayList<>();int size=PreviewTypeHints.SIZE;int[] px=new int[size*size];
  // Search only to the right of the creature, near the upper half of the red card.
  for(double scale:new double[]{.34,.42,.27})for(double dy:new double[]{-.30,-.12,.08})for(double dx=.53;dx<=1.95;dx+=.13){
   if(System.nanoTime()>deadline)return PreviewTypeHints.twoBadges(hits);
   double side=pitch*scale,x=cx+dx*pitch*aspect,y=cy+dy*pitch;double left=x-side*aspect*.5,top=y-side*.5;
   if(left<0||left+side*aspect>1||top<0||top+side>1)continue;
   for(int i=0;i<size;i++)for(int j=0;j<size;j++){int xx=Math.min(bmp.getWidth()-1,(int)((left+(j+.5)*side*aspect/size)*bmp.getWidth()));int yy=Math.min(bmp.getHeight()-1,(int)((top+(i+.5)*side/size)*bmp.getHeight()));px[i*size+j]=bmp.getPixel(xx,yy);}
   var m=typeHints.match(px);if(m!=null)hits.add(new PreviewTypeHints.Tile(m.type(),x/aspect,y,side,m.score()));
  }
  return PreviewTypeHints.twoBadges(hits);
 }
 private SpeciesVision.Result search(SpeciesVision v,byte[] image,Set<String> allowed,boolean exact){return exact?v.searchExact(image,allowed):v.search(image,allowed);}
 private String actualId(Bitmap bmp,PreviewGeometry.Rows rows,int slot,boolean opponent,Set<String> allowed,long deadline){
  try{
   List<SpeciesVision.Result> variants=new ArrayList<>();
   Set<String> badges=opponent?badgeTypes(bmp,rows,slot,Math.min(deadline,System.nanoTime()+10_000_000L)):Set.of();
   Set<String> pool=allowed;boolean exact=false;
   if(badges.size()==2){Set<String> filtered=new HashSet<>();for(String id:icons.ids){Dex.Species sp=dex.species.get(id);if(sp!=null&&(allowed.contains(id)||allowed.contains(icons.base(id)))&&PreviewTypeHints.compatible(sp,badges))filtered.add(id);}if(!filtered.isEmpty()){pool=filtered;exact=true;}}
   // Distinct tight/shifted crops exclude adjacent type and sex badges.
   double[][] crops={{1,0},{.84,0},{.86,-.13},{.86,.13}};
   int phase=variantCursor[slot]++%3;
   variants.add(search(icons,VisualStore.previewIcon(bmp,iconRegion(bmp,rows,slot,opponent,1,0),opponent),pool,exact));
   for(int j=0;j<2&&System.nanoTime()<deadline;j++){double[] v=crops[1+(phase+j)%3];variants.add(search(icons,VisualStore.previewIcon(bmp,iconRegion(bmp,rows,slot,opponent,v[0],v[1]),opponent),pool,exact));}
   var decision=PreviewConsensus.decide(icons,variants);
   List<SpeciesVision.Result> primary=List.copyOf(variants);
   if(opponent&&decision.id()==null&&System.nanoTime()<deadline){
    // Retry unresolved slots against the alternate sprite family, without relaxing confidence.
    for(double shift:new double[]{-.20,.20}){if(System.nanoTime()>=deadline)break;variants.add(search(broadIcons,VisualStore.previewIcon(bmp,iconRegion(bmp,rows,slot,true,.98,shift),true),pool,exact));}
    decision=PreviewConsensus.decide(icons,variants);
   }
   if(opponent){alternatives.put(slot,decision.candidates());hints[slot]=decision.candidates().isEmpty()?null:decision.candidates().get(0);}
   String chosen=decision.id();
   if(opponent&&chosen!=null){String family=icons.base(chosen);long strong=primary.stream().filter(v->v.confident&&!v.candidates.isEmpty()&&icons.base(v.candidates.get(0).id).equals(family)).count();
    Dex.Species sp=dex.species.get(chosen);
    if(strong<2&&!(badges.size()==2&&strong>=1&&PreviewTypeHints.compatible(sp,badges)))return null;
    if(badges.size()==2&&!PreviewTypeHints.compatible(sp,badges))return null;
   }
   return chosen;
  }catch(RuntimeException e){if(opponent){alternatives.remove(slot);hints[slot]=null;}return null;}
 }
 private final int[] variantCursor=new int[6];
 List<SlotChoices> choices(){List<SlotChoices> out=new ArrayList<>();for(int i=0;i<6;i++)out.add(new SlotChoices(i,confirmed[i],alternatives.getOrDefault(i,List.of())));return List.copyOf(out);}
 private void observe(String id,int slot,BattleTracker t){
  if(id==null){if(++misses[slot]>=4){last.remove(slot);streak.remove(slot);if(confirmed[slot]!=null&&!t.opp.trustedEntered.contains(icons.base(confirmed[slot]))){t.removeVisualPreview(confirmed[slot]);confirmed[slot]=null;}}return;}
  misses[slot]=0;
  int n=id.equals(last.get(slot))?streak.getOrDefault(slot,0)+1:1;last.put(slot,id);streak.put(slot,n);
  if(n>=3){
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
   try{var r=icons.search(VisualStore.catalogCrop(bmp,crop(bmp,locked.opp.get(i),locked.leftCrop)),eligible);var d=PreviewConsensus.decide(icons,List.of(r));alternatives.put(i,d.candidates());hints[i]=d.candidates().isEmpty()?null:d.candidates().get(0);/* Fallback grid is a candidate only; do not promote unverified coordinates. */}catch(RuntimeException ignored){}
  }
  return "자동 외형 위치 후보 · 상대 "+t.opp.party.size()+"/6 (시각 추정)";
 }
 String candidatesText(Dex dex){StringJoiner j=new StringJoiner(" / ");for(int i=0;i<6;i++)if(confirmed[i]==null&&hints[i]!=null&&dex.species.containsKey(hints[i]))j.add((i+1)+"번 "+dex.species.get(hints[i]).name+"?");return j.toString();}
 void reset(){cursor=0;slotCursor=0;actual=null;locked=null;anchorCount=0;last.clear();streak.clear();Arrays.fill(misses,0);Arrays.fill(variantCursor,0);Arrays.fill(confirmed,null);Arrays.fill(hints,null);alternatives.clear();}
}

