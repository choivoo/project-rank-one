package com.rankone.core;
import java.util.*;
/** Immutable observed facts for the presentation layer. An unknown HP is -1, not full health. */
public final class HudSnapshot {
 public static final class Member {
  public final String id,formId,name;public final List<String> types,moves,abilities;public final List<String> moveTypes;public final int hp;public final boolean active,fainted;
  Member(String id,String formId,String name,List<String> types,List<String> moves,List<String> moveTypes,List<String> abilities,int hp,boolean active,boolean fainted){this.id=id;this.formId=formId;this.name=name;this.types=List.copyOf(types);this.moves=List.copyOf(moves);this.moveTypes=List.copyOf(moveTypes);this.abilities=List.copyOf(abilities);this.hp=hp;this.active=active;this.fainted=fainted;}
 }
 public final List<Member> own,opponent;public final String phase,result;public final BattleForecast.Result forecast;
 private HudSnapshot(List<Member> own,List<Member> foe,String phase,String result,BattleForecast.Result forecast){this.own=List.copyOf(own);this.opponent=List.copyOf(foe);this.phase=phase;this.result=result;this.forecast=forecast;}
 public static HudSnapshot empty(){return new HudSnapshot(List.of(),List.of(),"인식 대기","",BattleForecast.Result.waiting("파티 식별 대기"));}
 public static HudSnapshot from(BattleTracker t){return new HudSnapshot(members(t.dex,t.own),members(t.dex,t.opp),t.compactStatus(),t.result,BattleForecast.Result.waiting("파티 식별 대기"));}
 public HudSnapshot withForecast(BattleForecast.Result f){return new HudSnapshot(own,opponent,phase,result,f);}
 private static List<Member> members(Dex d,BattleTracker.SideState s){
  List<Member> out=new ArrayList<>();Set<String> ids=new LinkedHashSet<>(s.party);if(s.active!=null&&d.species.containsKey(s.active))ids.add(d.baseSpecies.getOrDefault(s.active,s.active));
  for(String id:ids){Dex.Species base=d.species.get(id);if(base==null)continue;boolean active=s.active!=null&&d.baseSpecies.getOrDefault(s.active,s.active).equals(id);Dex.Species sp=active?d.species.getOrDefault(s.active,base):base;
   boolean fainted=s.fainted.contains(id);int hp=fainted?0:active&&s.hpPercent>=0?s.hpPercent:s.lastHp.getOrDefault(id,-1);if(hp<0||hp>100)hp=-1;
   List<String> moves=new ArrayList<>(),moveTypes=new ArrayList<>();for(String m:s.confirmedMoves.getOrDefault(id,Collections.emptySet())){Dex.Move move=d.moves.get(m);if(move!=null){moves.add(move.name);moveTypes.add(move.type);}}
   List<String> abilities=new ArrayList<>();for(String ab:sp.abilities)if(ab!=null&&!ab.isBlank())abilities.add(ab);
   out.add(new Member(id,sp.id,sp.name,Arrays.asList(sp.types),moves,moveTypes,abilities,hp,active,fainted));
   if(out.size()==6)break;
  }return out;
 }
}
