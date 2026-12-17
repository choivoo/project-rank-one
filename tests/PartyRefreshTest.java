import com.rankone.core.*;import java.io.*;import java.util.*;
class PartyRefreshTest{
 static int n;static void ok(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("PASS "+name);n++;}
 static final String P="app/src/main/assets/generated/";
 static BattleTracker.Line L(String t,double x,double y){return new BattleTracker.Line(t,x,y,.14,.04);}
 static List<BattleTracker.Line> preview(String... names){List<BattleTracker.Line> l=new ArrayList<>();l.add(L("참가할 포켓몬을 선택",.35,.02));for(int i=0;i<names.length;i++)l.add(L(names[i],i<names.length/2?.08:.80,.15+.1*(i%(names.length/2))));return l;}
 public static void main(String[] a)throws Exception{
  Dex d=new Dex(new FileInputStream(P+"species.tsv"),new FileInputStream(P+"moves.tsv"));d.loadForms(new FileInputStream(P+"catalog.tsv"));
  BattleTracker t=new BattleTracker(d);
  // registered preset (example deck)
  List<String> preset=new ArrayList<>();for(String nm:List.of("리자몽","한카리아스","누리레느"))preset.add(d.exact(nm).id);
  t.seedOwn(preset);ok(t.own.party.size()==3,"preset seeds own party before any screen");
  // this battle the player brought a different deck: the preview screen wins
  t.update(preview("갸라도스","엠페르트","한카리아스","메타그로스","보만다","개굴닌자"));
  Set<String> own=new HashSet<>();for(String id:t.own.party)own.add(d.species.get(id).name);
  ok(t.ownFromScreen(),"own deck read from preview screen");
  ok(own.containsAll(List.of("갸라도스","엠페르트","한카리아스"))&&!own.contains("리자몽")&&!own.contains("누리레느"),"preset-only slots replaced by screen deck "+own);
  Set<String> opp=new HashSet<>();for(String id:t.opp.party)opp.add(d.species.get(id).name);
  ok(opp.containsAll(List.of("메타그로스","보만다","개굴닌자"))&&Collections.disjoint(opp,own),"opponent column separate "+opp);
  // battle ends; the next preview starts a new battle with yet another deck
  ok(!t.nextBattlePreview(preview("리자몽","망나뇽","팬텀","이상해꽃","잠만보","루카리오")),"no reset while battle has no result");
  t.update(List.of(L("배틀에서 이겼다!",.3,.4)));
  List<BattleTracker.Line> next=preview("리자몽","망나뇽","팬텀","이상해꽃","잠만보","루카리오");
  ok(t.nextBattlePreview(next),"next battle preview detected after result");
  BattleTracker t2=new BattleTracker(d);t2.seedOwn(preset);t2.update(next);
  Set<String> own2=new HashSet<>();for(String id:t2.own.party)own2.add(d.species.get(id).name);
  ok(own2.containsAll(List.of("리자몽","망나뇽","팬텀"))&&!own2.contains("한카리아스"),"fresh session reads new deck "+own2);
  // no screen read (OCR failed): preset stays as fallback
  BattleTracker t3=new BattleTracker(d);t3.seedOwn(preset);t3.update(List.of(L("참가할 포켓몬을 선택",.35,.02)));
  ok(!t3.ownFromScreen()&&t3.own.party.size()==3,"preset kept as fallback when screen unread");
  System.out.println("PASS PARTY REFRESH "+n);
 }
}
