package com.rankone.core;
import java.util.*;import java.util.regex.*;
public final class Observation {
 public enum Phase { PREVIEW,MOVE_MENU,SWITCH_MENU,BATTLE_RESULT,RESOLVING,UNKNOWN }
 public final Phase phase;public final Set<String> knownSpecies,knownMoves;public final List<Integer> hpPercents;public final String result;
 private Observation(Phase p,Set<String> sp,Set<String> mo,List<Integer> hp,String res){phase=p;knownSpecies=sp;knownMoves=mo;hpPercents=hp;result=res;}
 public static Observation parse(Dex d,Identity id,String raw){
  String s=raw==null?"":raw;Set<String> mons=id.observations(s),moves=new LinkedHashSet<>();List<Integer> hp=new ArrayList<>();
  for(String line:s.split("\\R")){Dex.Move m=d.move(line.trim());if(m!=null)moves.add(m.id);}
  Matcher m=Pattern.compile("(?<![0-9])([0-9]{1,3})\\s*%").matcher(s);while(m.find()){int v=Integer.parseInt(m.group(1));if(v<=100)hp.add(v);}
  String n=Dex.normalize(s);String result=n.contains("승리했습니다")||n.contains("배틀에서이겼")?"승리":n.contains("패배했습니다")||n.contains("배틀에서졌")?"패배":"";
  Phase p=!result.isEmpty()?Phase.BATTLE_RESULT:n.contains("교체할포켓몬")||n.contains("다음에내보낼")?Phase.SWITCH_MENU:n.contains("선출할")||n.contains("포켓몬선출")||n.equals("선출")||n.contains("참가할포켓몬")||n.contains("내보낼포켓몬을선택")||n.contains("포켓몬을3마리")||n.contains("3마리의포켓몬")||n.contains("3마리선택")||n.contains("대전에참가할")||n.contains("팀프리뷰")?Phase.PREVIEW:n.contains("기술선택")||moves.size()>=2?Phase.MOVE_MENU:n.contains("사용했다")||n.contains("썼다")||n.contains("기절했다")||n.contains("내보냈")||n.contains("가랏")||n.contains("부탁해")||n.contains("돌아와")||n.contains("메가진화했다")||n.contains("데미지를입")?Phase.RESOLVING:Phase.UNKNOWN;
  return new Observation(p,Collections.unmodifiableSet(mons),Collections.unmodifiableSet(moves),Collections.unmodifiableList(hp),result);
 }
 public String summary(Dex d){List<String> names=new ArrayList<>();for(String i:knownSpecies)if(d.species.containsKey(i))names.add(d.species.get(i).name);List<String> ms=new ArrayList<>();for(String i:knownMoves)ms.add(d.moves.get(i).name);return "화면 후보: "+phase+"\n포켓몬: "+(names.isEmpty()?"미확인":String.join(" / ",names))+"\n기술 후보: "+(ms.isEmpty()?"미확인":String.join(" / ",ms))+"\nHP 표기 후보: "+hpPercents+"\n소속 및 턴 정보 확인 필요";}
}

