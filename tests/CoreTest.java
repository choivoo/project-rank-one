import com.rankone.core.*;
import java.io.*;import java.util.*;
public class CoreTest {
 static int passed=0;
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);passed++;System.out.println("PASS "+label);}
 public static void main(String[] args)throws Exception{
  Dex d=new Dex(new FileInputStream("app/src/main/assets/species.tsv"),new FileInputStream("app/src/main/assets/moves.tsv"));
  check(d.species.size()==19,"19 seed species");check(d.moves.size()==48,"48 seed moves");
  for(String a:TypeChart.TYPES)for(String b:TypeChart.TYPES){double v=TypeChart.against(a,b);if(v!=0&&v!=.5&&v!=1&&v!=2)throw new AssertionError("type");}check(true,"324 base matchups valid");
  check(TypeChart.against("얼음","드래곤","땅")==4,"4x");
  check(TypeChart.against("전기","땅")==0,"immunity");
  check(TypeChart.against("불꽃","물","드래곤")==.25,"quarter");
  Identity id=new Identity(d);id.remember("세일렌","730");check(id.candidates("세일렌").contains("730"),"alias");
  id.remember("세일렌","445");check(id.candidates("세일렌").size()==2,"ambiguous alias");
  check(id.observations("상대 누리레느가 나왔다").contains("730"),"OCR observation");
  check(Identity.uniqueVisual(0L,Map.of("730",0L,"445",-1L)).equals("730"),"visual reference");
  check(Identity.uniqueVisual(0L,Map.of("730",0L,"445",0L))==null,"ambiguous visual");
  var a=Battle.Mon.sample(d,d.species.get("445"));var b=Battle.Mon.sample(d,d.species.get("730"));
  var r=Battle.damage(b,a,d.moves.get("ice-beam"));check(r.multiplier==4&&r.min>0&&r.max>=r.min,"damage range");
  check(Battle.damage(a,Battle.Mon.sample(d,d.species.get("130")),d.moves.get("earthquake")).max==0,"damage immunity");
  Battle.State battle=new Battle.State(new Battle.Side(List.of(a,Battle.Mon.sample(d,d.species.get("983")))),new Battle.Side(List.of(b,Battle.Mon.sample(d,d.species.get("94")))));
  var choices=Strategy.rank(battle,0,3,1000);check(!choices.isEmpty(),"strategy ranks legal actions");
  check(battle.sides[0].current().hp==a.stats[0],"search no mutation");
  int t=0;Random random=new Random(42);while(!battle.finished()&&t++<100){var x=Strategy.rank(battle,0,2,100).get(0).action;var y=Strategy.rank(battle,1,2,100).get(0).action;Battle.step(battle,x,y,random);}
  check(battle.turn>1,"simulation progressed");check(t<=101,"bounded simulation");
  System.out.println("INFO outcome="+battle.result()+" steps="+t+" turns="+battle.turn);
  check(Strategy.select(d,List.of(d.species.get("445"),d.species.get("730"),d.species.get("983")),List.of(d.species.get("94")),2).size()==2,"selection");
  check(LayoutProfile.resolve("AUTO",360,800)==LayoutProfile.FLIP,"narrow phone / flip");
  check(LayoutProfile.resolve("AUTO",412,890)==LayoutProfile.PHONE,"phone");
  check(LayoutProfile.resolve("AUTO",720,900)==LayoutProfile.FOLD,"fold");
  check(LayoutProfile.resolve("AUTO",1000,800)==LayoutProfile.FOLD_WIDE,"wide fold");
  check(LayoutProfile.resolve("PHONE",900,900)==LayoutProfile.PHONE,"manual preset");
  System.out.println("PASS TOTAL "+passed);
 }
}
