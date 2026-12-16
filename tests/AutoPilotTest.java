import com.rankone.core.*;import java.io.*;import java.util.*;
class AutoPilotTest{
 static int n;static void check(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("PASS "+name);n++;}
 static final String P="app/src/main/assets/generated/";
 static BattleTracker.Line L(String t,double x,double y){return new BattleTracker.Line(t,x,y,.18,.04);}
 public static void main(String[] a)throws Exception{
  Dex d=new Dex(new FileInputStream(P+"species.tsv"),new FileInputStream(P+"moves.tsv"));d.loadRules(new FileInputStream(P+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(P+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(P+"champions_moves.tsv"));d.loadForms(new FileInputStream(P+"catalog.tsv"));d.loadWeights(new FileInputStream(P+"weights.tsv"));
  BattleTracker t=new BattleTracker(d);AutoPilot ap=new AutoPilot(d,150);
  List<BattleTracker.Line> pv=List.of(L("참가할 포켓몬을 선택",.35,.02),L("리자몽",.05,.2),L("한카리아스",.05,.3),L("갸라도스",.05,.4),L("엠페르트",.05,.5),L("누리레느",.7,.2),L("이상해꽃",.7,.3),L("결정",.45,.9));
  Set<String> taps=new LinkedHashSet<>();
  for(int i=0;i<4;i++){t.update(pv);AutoPilot.Tap x=ap.decide(t);check(x!=null&&!x.stop,"preview tap "+i+" "+(x==null?"":x.label));taps.add(x.label);}
  check(taps.stream().filter(s->s.startsWith("선출")&&!s.contains("확정")).count()==3,"3 distinct picks "+taps);
  check(taps.contains("선출 확정"),"confirm tapped");
  t.update(List.of(L("이상해꽃",.65,.08),L("100%",.78,.12),L("리자몽",.05,.78),L("153/153",.2,.82),L("화염방사",.6,.7),L("에어슬래시",.6,.8),L("용의파동",.8,.7),L("기술 선택",.4,.9)));
  AutoPilot.Tap m=ap.decide(t);
  check(m!=null&&m.label.startsWith("기술")&&m.x>.6&&m.y>.7,"move tap "+m.label+" @"+m.x+","+m.y);
  check(!m.label.contains("용의파동"),"does not pick the weak option vs grass/poison");
  t.update(List.of(L("교체할 포켓몬을 선택",.3,.02),L("한카리아스",.1,.3),L("갸라도스",.1,.4)));
  AutoPilot.Tap s=ap.decide(t);check(s!=null&&s.label.startsWith("교체"),"switch tap "+(s==null?"":s.label));
  t.update(List.of(L("랭크배틀",.4,.05),L("화염방사",.6,.7),L("에어슬래시",.6,.8)));
  check(ap.decide(t).stop,"ranked screen stops autopilot");
  BattleTracker r=new BattleTracker(d);r.update(List.of(L("배틀에서 이겼다!",.3,.4)));check(ap.decide(r).stop,"result stops");
  System.out.println("AutoPilotTest "+n+" checks passed");
 }
}
