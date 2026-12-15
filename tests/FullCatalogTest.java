import com.rankone.core.*;
import java.io.*;import java.util.*;
class FullCatalogTest {
 public static void main(String[] args)throws Exception {
  String p="app/src/main/assets/generated/";
  Dex d=new Dex(new FileInputStream(p+"species.tsv"),new FileInputStream(p+"moves.tsv"));d.loadLearnsets(new FileInputStream(p+"learnsets.tsv"));
  for(int n=1;n<=1025;n++)if(!d.species.containsKey(String.valueOf(n)))throw new AssertionError("missing national #"+n);
  for(var x:d.battleList())if(!x.availability.equals("champions-m-d-candidate"))throw new AssertionError("reference eligible");
  for(var x:d.learnsets.entrySet())for(String m:x.getValue())if(!m.isEmpty()&&!d.moves.containsKey(m))throw new AssertionError("unresolved move:"+m);
  if(!d.championsData()||d.battleList().size()<200||d.learnsets.size()<200)throw new AssertionError("incomplete");
  System.out.println("PASS 1025 national species; all identifiers 1..1025 present");
  System.out.println("PASS "+d.species.size()+" battle/reference species-form rows; "+d.moves.size()+" move metadata rows");
  System.out.println("PASS "+d.battleList().size()+" selectable community candidates; "+d.learnsets.size()+" learnset records");
  System.out.println("PASS no unresolved learnset move references");
 }
}
