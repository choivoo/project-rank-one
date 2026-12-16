package com.rankone.core;
import java.util.*;

/** Independent crop agreement for a single slot. A candidate list is not a
 * confirmed identity; caller must still apply repeated frame validation. */
public final class PreviewConsensus {
 public record Decision(String id,List<String> candidates){}
 private static final class Vote {int support,strong,moderate;double best=1;}
 private PreviewConsensus(){}
 public static Decision decide(SpeciesVision vision,List<SpeciesVision.Result> results){
  Map<String,Vote> votes=new HashMap<>();
  for(var result:results){
   if(result.candidates.isEmpty())continue;
   var top=result.candidates.get(0);String id=vision.base(top.id);double second=Double.POSITIVE_INFINITY;
   Set<String> seen=new HashSet<>();
   for(var c:result.candidates){String base=vision.base(c.id);
    if(!base.equals(id))second=Math.min(second,c.distance);
    if(c.distance<.23&&seen.add(base)){Vote v=votes.computeIfAbsent(base,k->new Vote());v.best=Math.min(v.best,c.distance);}
   }
   double margin=second-top.distance;
   if(top.distance<.18){Vote v=votes.computeIfAbsent(id,k->new Vote());v.support++;
    if(result.confident&&margin>=.018)v.strong++;
    if(Double.isFinite(second)&&margin>=.021&&top.distance<.125)v.moderate++;
   }
  }
  List<String> ids=new ArrayList<>(votes.keySet());ids.sort(Comparator.<String>comparingInt(id->votes.get(id).support).reversed().thenComparingDouble(id->votes.get(id).best).thenComparing(id->id));
  if(ids.isEmpty())return new Decision(null,List.of());
  String leader=ids.get(0);Vote lead=votes.get(leader);
  boolean competing=ids.stream().skip(1).anyMatch(id->votes.get(id).strong>0||votes.get(id).moderate>=2);
  boolean strong=lead.strong>0&&(lead.support>=2||lead.best<=.070);
  boolean moderate=lead.moderate>=2;
  String confirmed=!competing&&(strong||moderate)?leader:null;
  if(confirmed!=null){
   Map<String,Integer> exact=new HashMap<>();
   for(var r:results)if(!r.candidates.isEmpty()&&!r.formAmbiguous&&r.confident&&vision.base(r.candidates.get(0).id).equals(leader))exact.merge(r.candidates.get(0).id,1,Integer::sum);
   var forms=exact.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).toList();
   if(!forms.isEmpty()&&forms.get(0).getValue()>=2&&(forms.size()==1||forms.get(0).getValue()>forms.get(1).getValue()))confirmed=forms.get(0).getKey();
  }
  List<String> candidates=new ArrayList<>();if(confirmed!=null)candidates.add(confirmed);for(String id:ids)if(candidates.size()<3&&!candidates.contains(id)&&!(confirmed!=null&&vision.base(confirmed).equals(id)))candidates.add(id);
  return new Decision(confirmed,List.copyOf(candidates));
 }
}
