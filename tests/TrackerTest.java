import com.rankone.core.*;import java.io.*;import java.util.*;
class TrackerTest{
 static int n;static void check(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("PASS "+name);n++;}
 static final String P="app/src/main/assets/generated/";
 static BattleTracker.Line L(String t,double x,double y){return new BattleTracker.Line(t,x,y,.18,.04);}
 public static void main(String[] a)throws Exception{
  Dex d=new Dex(new FileInputStream(P+"species.tsv"),new FileInputStream(P+"moves.tsv"));d.loadForms(new FileInputStream(P+"catalog.tsv"));
  BattleTracker t=new BattleTracker(d);
  // team preview: own left column, opponent right column
  t.update(List.of(L("참가할 포켓몬을 선택",.35,.02),L("리자몽",.05,.2),L("한카리아스",.05,.3),L("갸라도스",.05,.4),L("누리레느",.7,.2),L("엠페르트",.7,.3),L("이상해꽃",.7,.4)));
  check(t.phase==Observation.Phase.PREVIEW,"preview phase");
  check(t.own.party.containsAll(List.of("6","445","130"))&&t.own.party.size()==3,"own party by left position "+t.own.party);
  check(t.opp.party.containsAll(List.of("730","395","3"))&&t.opp.party.size()==3,"opponent party by right position "+t.opp.party);
  // battle HUD: opponent top-right, own bottom-left, HP next to names
  t.update(List.of(L("이상해꽃",.65,.08),L("100%",.78,.12),L("리자몽",.05,.78),L("153/153",.2,.82),L("화염방사",.7,.7),L("에어슬래시",.7,.8),L("기술 선택",.4,.9)));
  check(t.turn==1&&!t.turnFromScreen,"first move menu is turn 1");
  check("3".equals(t.opp.active)&&t.opp.hpPercent==100,"opponent active+hp by position");
  check("6".equals(t.own.active)&&t.own.hpCurrent==153&&t.own.hpMax==153&&t.own.hpPercent==100,"own hp fraction near own name");
  check(t.own.hpY>.7&&t.opp.hpY<.2,"hp positions recorded");
  // mega messages
  t.update(List.of(L("리자몽은 메가리자몽Y로 메가진화했다!",.1,.6)));
  check(t.phase==Observation.Phase.UNKNOWN||t.phase==Observation.Phase.RESOLVING,"message frame");
  check(t.own.megaUsed&&t.own.megaSpecies!=null,"own mega detected");
  check(d.species.get(t.own.megaSpecies).name.contains("charizard-mega-y"),"mega Y form chosen "+t.own.megaSpecies);
  check(!t.opp.megaUsed,"opponent mega untouched");
  t.update(List.of(L("상대의 이상해꽃은 메가진화했다!",.1,.6)));
  check(t.opp.megaUsed&&d.species.get(t.opp.megaSpecies).name.contains("venusaur-mega"),"opponent mega by 상대 cue");
  // damage resolution then next move menu => turn 2, HP changes
  t.update(List.of(L("리자몽의 화염방사!",.1,.6),L("효과가 굉장했다!",.1,.65)));
  t.update(List.of(L("이상해꽃",.65,.08),L("12%",.78,.12),L("리자몽",.05,.78),L("90/153",.2,.82),L("화염방사",.7,.7),L("에어슬래시",.7,.8)));
  check(t.turn==2,"turn advanced after resolution");
  check(t.opp.hpPercent==12&&t.own.hpPercent==59,"hp updated "+t.opp.hpPercent+"/"+t.own.hpPercent);
  check(t.own.active.equals(t.own.megaSpecies),"mega form kept on HUD");
  // switching + faint with 상대 cue, explicit turn display
  t.update(List.of(L("상대의 이상해꽃은 쓰러졌다! 기절했다",.1,.6)));
  check(t.opp.fainted.contains("3"),"opponent faint tracked");
  t.update(List.of(L("상대는 누리레느를 내보냈다!",.1,.6)));
  check("730".equals(t.opp.active)&&t.opp.hpPercent==-1,"opponent switch-in by cue");
  t.update(List.of(L("턴 7",.02,.02),L("누리레느",.65,.08),L("80%",.78,.12),L("리자몽",.05,.78),L("90/153",.2,.82),L("기술 선택",.4,.9)));
  check(t.turn==7&&t.turnFromScreen,"on-screen turn counter wins");
  check(t.opp.hpPercent==80,"new active hp");
  // no coordinates: flipped screen (opponent HUD at bottom) is inferred from HP format (own a/b, opponent %)
  BattleTracker f=new BattleTracker(d);
  f.update(List.of(L("누리레느",.05,.78),L("50%",.2,.82),L("리자몽",.65,.08),L("120/153",.78,.12),L("기술 선택",.4,.9)));
  check("730".equals(f.opp.active)&&f.opp.hpPercent==50&&"6".equals(f.own.active)&&f.own.hpPercent==78,"auto side from HP format");
  // learned HUD position is reused when HP text is missing
  f.update(List.of(L("엠페르트",.05,.78),L("리자몽",.65,.08),L("기술 선택",.4,.9)));
  check("395".equals(f.opp.active),"auto side from learned HUD position");
  // preview with own team on the RIGHT: a later "상대" message corrects the columns
  BattleTracker g=new BattleTracker(d);
  g.update(List.of(L("참가할 포켓몬을 선택",.35,.02),L("누리레느",.05,.2),L("엠페르트",.05,.3),L("리자몽",.7,.2),L("한카리아스",.7,.3)));
  g.update(List.of(L("상대의 누리레느의 하이드로펌프!",.1,.6)));
  check(g.opp.party.contains("730")&&g.own.party.contains("6")&&!g.own.party.contains("730"),"preview columns auto-corrected "+g.own.party);
  // buttons: move names on the move menu become buttons with screen coordinates
  g.screenW=1000;g.screenH=500;
  g.update(List.of(L("화염방사",.6,.7),L("에어슬래시",.6,.8),L("용의파동",.8,.7),L("기술 선택",.4,.9)));
  check(g.buttons.size()==3&&g.buttonSummary().contains("화염방사(690,360)"),"move buttons located "+g.buttonSummary());
  // result
  t.update(List.of(L("배틀에서 이겼다!",.3,.4)));
  check("승리".equals(t.result),"result tracked");
  check(t.summary().contains("턴 7")&&t.summary().contains("메가"),"summary\n"+t.summary());
  System.out.println(t.summary());
  System.out.println("TrackerTest "+n+" checks passed");
 }
}
