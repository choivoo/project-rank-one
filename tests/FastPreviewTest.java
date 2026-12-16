import java.util.*;import java.io.*;import com.rankone.core.*;
class FastPreviewTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);System.out.println("PASS "+why);}
 static BattleTracker.Line l(String s,double x,double y){return new BattleTracker.Line(s,x,y,.09,.022);}
 public static void main(String[] args)throws Exception{
  String a="app/src/main/assets/generated/";
  Dex d=new Dex(new FileInputStream(a+"species.tsv"),new FileInputStream(a+"moves.tsv"));d.loadForms(new FileInputStream(a+"catalog.tsv"));d.loadRules(new FileInputStream(a+"move_rules.tsv"));d.loadLearnsets(new FileInputStream(a+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(a+"champions_moves.tsv"));d.loadWeights(new FileInputStream(a+"weights.tsv"));
  BattleTracker t=new BattleTracker(d);List<String> own=List.of("303","445","730","908","6","778");
  t.seedOwn(own);t.phase=Observation.Phase.PREVIEW;LiveAdvisor advisor=new LiveAdvisor(d,Map.of(),140);
  long start=System.nanoTime();var initial=advisor.advise(t);long ms=(System.nanoTime()-start)/1000000;
  check(initial.actionable&&initial.headline.contains("임시 추천")&&initial.body.contains("후속")&&t.opp.party.isEmpty(),"zero opponent OCR produces explicitly provisional selection, no invented roster");
  check(ms<2000,"cold desktop selection "+ms+" ms (not device timing)");
  List<BattleTracker.Line> lines=new ArrayList<>();lines.add(l("싸울 포켓몬을 3마리 선택해 주십시오.",.36,.31));lines.add(l("01:24",.16,.05));
  for(int i=0;i<6;i++)lines.add(l(d.species.get(own.get(i)).name,.075,.286+i*.073));
  t.update(lines);check(t.phase==Observation.Phase.PREVIEW&&t.own.party.size()==6&&t.opp.party.isEmpty(),"Korean preview cue plus own names, opponent sprites only");
  var rows=PreviewGeometry.fromNames(lines,d,t.ownRegistered());
  check(rows!=null&&Math.abs(rows.pitch()-.073)<.002&&Math.abs(rows.rightIcon()-.873)<.01,"OCR anchor geometry six rows");
  int w=180,h=160;int[] px=new int[w*h];Arrays.fill(px,0xff231a22);
  for(int i=0;i<6;i++)for(int y=44+i*12;y<54+i*12;y++){for(int x=8;x<56;x++)px[y*w+x]=0xff5752c8;for(int x=146;x<174;x++)px[y*w+x]=0xffae174e;}
  var g=PreviewGeometry.fromBands(px,w,h);
  check(g!=null&&Math.abs(g.pitch()-.075)<.003,"colour card extraction without OCR");
  Arrays.fill(px,0xff231a22);check(PreviewGeometry.fromBands(px,w,h)==null,"blank nonpreview no geometry");
  check(t.applyVisual("24",true,true,false)&&advisor.advise(t).actionable,"single confirmed visual candidate updates recommendation");
  t.manualOpponent(List.of("24","983","407","569","904","545"));
  var p=advisor.advise(t);check(t.opp.party.size()==6&&p.actionable&&!p.headline.contains("임시")&&t.manualOpponentIds().size()==6,"complete corrected opponent roster");
  t.update(List.of());check(t.phase==Observation.Phase.PREVIEW&&advisor.advise(t).actionable,"empty OCR preserves recommendation");
  check(HudSnapshot.from(t).own.size()==6,"own roster available in HUD");
  System.out.println("PASS FAST PREVIEW");
 }
}
