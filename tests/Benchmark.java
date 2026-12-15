import com.rankone.core.*;
import java.io.*;import java.util.*;
class Benchmark{
 public static void main(String[] args)throws Exception{
  Dex d=new Dex(new FileInputStream("app/src/main/assets/species.tsv"),new FileInputStream("app/src/main/assets/moves.tsv"));
  Battle.State s=new Battle.State(new Battle.Side(Arrays.asList(Battle.Mon.sample(d,d.species.get("445")),Battle.Mon.sample(d,d.species.get("730")),Battle.Mon.sample(d,d.species.get("983")))),new Battle.Side(Arrays.asList(Battle.Mon.sample(d,d.species.get("94")),Battle.Mon.sample(d,d.species.get("149")),Battle.Mon.sample(d,d.species.get("184")))));
  for(int i=0;i<30;i++)Strategy.rank(s,0,3,500);
  long[] data=new long[300];for(int i=0;i<data.length;i++){long t=System.nanoTime();Strategy.rank(s,0,3,500);data[i]=System.nanoTime()-t;}
  Arrays.sort(data);System.out.printf(Locale.ROOT,"Desktop Java only, n=%d, median=%.3fms, p95=%.3fms, max=%.3fms%n",data.length,data[150]/1e6,data[284]/1e6,data[299]/1e6);
 }
}
