package com.rankone.core;
import java.util.*;
/** Optional type-badge evidence. Weak or overlapping badge matches never constrain species. */
public final class PreviewTypeHints {
 public static final int SIZE=9;
 public static final String[] API_TYPES={"노말","격투","비행","독","땅","바위","벌레","고스트","강철","불꽃","물","풀","전기","에스퍼","얼음","드래곤","악","페어리"};
 public record Match(String type,double score,double margin){}
 public record Tile(String type,double x,double y,double side,double score){}
 private final Map<String,int[]> templates;
 public PreviewTypeHints(Map<String,int[]> refs){Map<String,int[]> copy=new HashMap<>();refs.forEach((k,v)->{if(v.length==SIZE*SIZE)copy.put(k,v.clone());});templates=Map.copyOf(copy);}
 public Match match(int[] sample){
  if(sample==null||sample.length!=SIZE*SIZE||templates.isEmpty())return null;
  String best=null;double first=1,second=1;
  for(var it:templates.entrySet()){
   double d=distance(sample,it.getValue());if(d<first){second=first;first=d;best=it.getKey();}else if(d<second)second=d;
  }
  if(best==null||first>.105||second-first<.024)return null;
  return new Match(best,first,second-first);
 }
 private static double distance(int[] sample,int[] ref){
  double error=0;int count=0,bright=0,rb=0;
  for(int i=0;i<sample.length;i++){int a=sample[i],b=ref[i];if((b>>>24)<200)continue;int ar=a>>16&255,ag=a>>8&255,ab=a&255,br=b>>16&255,bg=b>>8&255,bb=b&255;
   if(Math.min(ar,Math.min(ag,ab))>194)bright++;if(Math.min(br,Math.min(bg,bb))>194)rb++;
   error+=(Math.abs(ar-br)+Math.abs(ag-bg)+Math.abs(ab-bb))/765.0;count++;
  }
  if(count<25)return 1;
  return error/count+.25*Math.abs(bright-rb)/(double)count;
 }
 public static Set<String> twoBadges(List<Tile> candidates){
  List<Tile> sorted=new ArrayList<>(candidates);sorted.sort(Comparator.comparingDouble(Tile::score));Tile a=null;
  for(Tile t:sorted){if(a==null){a=t;continue;}if(!a.type.equals(t.type)&&Math.abs(a.y-t.y)<Math.max(a.side,t.side)*.50&&Math.abs(a.x-t.x)>Math.max(a.side,t.side)*.64&&Math.abs(a.x-t.x)<Math.max(a.side,t.side)*2.0)return Set.of(a.type,t.type);}
  return Set.of();
 }
 public static boolean compatible(Dex.Species species,Set<String> types){return species!=null&&(types.size()<2||new HashSet<>(Arrays.asList(species.types)).containsAll(types));}
}
