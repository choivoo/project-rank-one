import com.rankone.core.*;import java.io.*;import java.util.*;
public class SpeciesVisionTest {
 static void check(boolean x,String msg){if(!x)throw new AssertionError(msg);System.out.println("PASS "+msg);}
 static int[] image(int w,int h,int c,boolean circle,boolean solid){int[] p=new int[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++){boolean inside=circle?Math.hypot((x-w/2.)/(w*.3),(y-h/2.)/(h*.35))<1:x>w*.25&&x<w*.75&&y>h*.15&&y<h*.85;p[y*w+x]=inside?c:solid?0xfff0f2f5:0;}return p;}
 public static void main(String[] a)throws Exception{
  var one=SpeciesVision.describe(image(80,70,0xffcf3434,true,false),80,70,false);
  var two=SpeciesVision.describe(image(80,70,0xff296bdb,false,false),80,70,false);
  check(one!=null&&two!=null,"foreground features");
  var refs=List.of(new SpeciesVision.Ref("1","front",one),new SpeciesVision.Ref("2","front",two));
  var i=new SpeciesVision(refs,Map.of());
  check("1".equals(i.search(one,Set.of()).id()),"exact identity");check("2".equals(i.search(two,Set.of()).id()),"second identity");
  var q=SpeciesVision.describe(image(130,110,0xffcf3434,true,true),130,110,false);
  check("1".equals(i.search(q,Set.of()).id()),"resized background normalization");
  check(i.search(SpeciesVision.describe(new int[64],8,8,false),Set.of()).id()==null,"blank rejected");
  var collision=new SpeciesVision(List.of(refs.get(0),new SpeciesVision.Ref("3","front",one)),Map.of());
  check(collision.search(one,Set.of()).id()==null,"ambiguous species rejected");
  var form=new SpeciesVision(List.of(refs.get(0),new SpeciesVision.Ref("10001","form",one),refs.get(1)),Map.of("10001","1"));
  check(form.search(one,Set.of()).formAmbiguous,"ambiguous form flagged");
  ByteArrayOutputStream out=new ByteArrayOutputStream();SpeciesVision.write(out,refs);
  var restored=SpeciesVision.read(new ByteArrayInputStream(out.toByteArray()),Map.of(),Set.of("1","2"));
  check(restored.refs.size()==2&&"2".equals(restored.search(two,Set.of()).id()),"binary index roundtrip");
  check(i.search(two,Set.of("1")).id()==null,"restricted wrong species rejected");
 }
}
