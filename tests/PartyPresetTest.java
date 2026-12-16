import com.rankone.core.*;import java.io.*;import java.nio.charset.*;import java.nio.file.*;import java.util.*;
class PartyPresetTest {
 public static void main(String[] args)throws Exception{
  String p="app/src/main/assets/generated/";
  Dex d=new Dex(new FileInputStream(p+"species.tsv"),new FileInputStream(p+"moves.tsv"));
  d.loadLearnsets(new FileInputStream(p+"learnsets.tsv"));d.loadChampionMoves(new FileInputStream(p+"champions_moves.tsv"));d.loadRules(new FileInputStream(p+"move_rules.tsv"));d.loadForms(new FileInputStream(p+"catalog.tsv"));d.loadNames(new FileInputStream(p+"abilities.tsv"),d.abilities);d.loadNames(new FileInputStream(p+"items.tsv"),d.items);
  List<String> rows=new ArrayList<>();Set<String> used=new HashSet<>();
  for(var s:d.battleList()){
   if(used.contains(d.baseId(s))||s.abilities.length==0||s.abilities[0].isEmpty())continue;
   List<Dex.Move> m=d.moves.values().stream().filter(x->Battle.supported(x)&&d.moveKnownFor(s,x)).limit(4).toList();
   if(m.size()!=4)continue;
   used.add(d.baseId(s));String moves=String.join(",",m.stream().map(x->x.name).toList());String stats="150,100,100,100,100,100";
   rows.add(String.join("\t",s.id,stats,moves,s.abilities[0],"",""));
   if(rows.size()==6)break;
  }
  String fixture=String.join("\n",rows)+"\n";
  if(PartyPreset.read(d,new ByteArrayInputStream(fixture.getBytes(StandardCharsets.UTF_8))).size()!=6)throw new AssertionError("six fixture profiles");
  boolean rejected=false;try{PartyPreset.read(d,new ByteArrayInputStream((fixture+rows.get(0)).getBytes(StandardCharsets.UTF_8)));}catch(IOException expected){rejected=true;}if(!rejected)throw new AssertionError("malformed profile accepted");
  if(args.length>0)Files.writeString(Path.of(args[0]),fixture,StandardCharsets.UTF_8);
  System.out.println("PASS bundled profile validation and malformed rejection");
 }
}
