import com.rankone.core.*;
import java.io.*;
import java.util.*;
class FoldVisionNextTest {
 static int checks=0;static void ok(boolean c,String s){if(!c)throw new AssertionError(s);checks++;System.out.println("PASS "+s);}
 static byte[] v(int n){byte[] a=new byte[SpeciesVision.LENGTH];Arrays.fill(a,(byte)n);return a;}
 public static void main(String[] args)throws Exception {
  // Independent six-row bands shifted by half of a row: intersection alone cannot work.
  int w=208,h=420;int[] pixels=new int[w*h];Arrays.fill(pixels,0xff211824);
  for(int i=0;i<6;i++){for(int y=140+i*19;y<149+i*19;y++)for(int x=12;x<69;x++)pixels[y*w+x]=0xff5752c8;
   for(int y=149+i*19;y<158+i*19;y++)for(int x=167;x<202;x++)pixels[y*w+x]=0xffb01650;}
  var rows=PreviewGeometry.fromBands(pixels,w,h);
  ok(rows!=null,"offset Fold six-card detection");
  ok(Math.abs(rows.center(0,true)-rows.center(0,false)-9.0/h)<.005,"independent opponent row center");
  ok(Math.abs(rows.pitch(true)-19.0/h)<.004,"independent pitch");
  Arrays.fill(pixels,0xff211824);for(int i=0;i<6;i++)for(int y=140+i*19;y<149+i*19;y++)for(int x=12;x<69;x++)pixels[y*w+x]=0xff5752c8;
  ok(PreviewGeometry.fromBands(pixels,w,h)==null,"single-sided color is not preview");
  var vision=new SpeciesVision(List.of(new SpeciesVision.Ref("a","icon",v(0)),new SpeciesVision.Ref("b","icon",v(255))),Map.of());
  var a=vision.search(v(0),Set.of());var b=vision.search(v(255),Set.of());
  ok("a".equals(PreviewConsensus.decide(vision,List.of(a,a)).id()),"two agreeing crops");
  var conflict=PreviewConsensus.decide(vision,List.of(a,b));ok(conflict.id()==null&&conflict.candidates().size()==2,"competing crop stays unconfirmed");
  ok(PreviewConsensus.decide(vision,List.of(vision.search(null,Set.of()))).id()==null,"no crop no identity");
  String path="app/src/main/assets/generated/";Dex dex=new Dex(new FileInputStream(path+"species.tsv"),new FileInputStream(path+"moves.tsv"));
  BattleTracker t=new BattleTracker(dex);t.phase=Observation.Phase.MOVE_MENU;
  t.buttons.put("문포스",new BattleTracker.Line("문포스 0/15",.1,.7,.12,.035));String disabled=ActionMenuEvidence.signature(t);
  ok(!ActionMenuEvidence.available(t,"문포스"),"same-line PP zero excluded");
  t.buttons.put("문포스",new BattleTracker.Line("문포스 1/15",.1,.7,.12,.035));
  ok(ActionMenuEvidence.available(t,"문포스")&&!disabled.equals(ActionMenuEvidence.signature(t)),"PP cache invalidates");
  t.buttons.put("문포스",new BattleTracker.Line("문포스",.1,.7,.12,.035));
  t.buttons.put("열탕",new BattleTracker.Line("열탕",.1,.82,.12,.035));t.lastLines=List.of(new BattleTracker.Line("PP 0/15",.25,.7,.08,.03));
  ok(!ActionMenuEvidence.available(t,"문포스")&&ActionMenuEvidence.available(t,"열탕"),"separate PP line assigned to nearest move");
  String key=ActionMenuEvidence.signature(t);t.controls.put("메가진화",new BattleTracker.Line("메가진화",.3,.6,.1,.04));
  ok(!key.equals(ActionMenuEvidence.signature(t)),"mega availability invalidates cached advice");
  System.out.println("FoldVisionNextTest "+checks+" checks passed");
 }
}
