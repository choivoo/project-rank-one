package com.rankone.core;
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
public final class Dex {
 public static final class Species {
  public final String id,name,en,availability; public final String[] types,abilities; public final int[] stats; public final List<String> moveIds;
  public Species(String id,String name,String en,String[] types,int[] stats,String[] abilities,List<String> moves,String availability){this.availability=availability;this.id=id;this.name=name;this.en=en;this.types=types.clone();this.stats=stats.clone();this.abilities=abilities.clone();this.moveIds=Collections.unmodifiableList(new ArrayList<>(moves));}
  public String toString(){return name;}
 }
 public static final class Move {
  public final String id,name,type,category,effect;public final int power,accuracy,priority,pp;
  public Move(String id,String name,String type,String category,int power,int accuracy,int priority,int pp,String effect){this.id=id;this.name=name;this.type=type;this.category=category;this.power=power;this.accuracy=accuracy;this.priority=priority;this.pp=pp;this.effect=effect;}
 }
 public final Map<String,Species> species=new LinkedHashMap<>();public final Map<String,Move> moves=new LinkedHashMap<>();
 public Dex(InputStream speciesStream,InputStream moveStream)throws IOException{
  for(String[] p:rows(moveStream)){if(p.length!=9)throw new IOException("기술 행 형식 오류");Move m=new Move(p[0],p[1],p[2],p[3],Integer.parseInt(p[4]),Integer.parseInt(p[5]),Integer.parseInt(p[6]),Integer.parseInt(p[7]),p[8]);TypeChart.index(m.type);if(moves.put(m.id,m)!=null)throw new IOException("중복 기술 "+m.id);}
  for(String[] p:rows(speciesStream)){if(p.length!=8)throw new IOException("포켓몬 행 형식 오류");int[] stats=Arrays.stream(p[4].split(",")).mapToInt(Integer::parseInt).toArray();if(stats.length!=6)throw new IOException("종족값 오류 "+p[0]);for(String t:p[3].split(","))TypeChart.index(t);List<String> ids=p[6].isEmpty()?Collections.emptyList():Arrays.asList(p[6].split(","));for(String id:ids)if(!moves.containsKey(id))throw new IOException("기술 연결 누락 "+id);Species s=new Species(p[0],p[1],p[2],p[3].split(","),stats,p[5].split(","),ids,p[7]);if(species.put(s.id,s)!=null)throw new IOException("중복 종 "+s.id);}
 }
 static List<String[]> rows(InputStream in)throws IOException{List<String[]> out=new ArrayList<>();try(BufferedReader r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null)if(!line.trim().isEmpty()&&!line.startsWith("#"))out.add(line.split("\t",-1));}return out;}
 public final Map<String,Set<String>> learnsets=new HashMap<>();
 public final Set<String> championsMoves=new HashSet<>();
 public void loadChampionMoves(InputStream in)throws IOException{for(String[] r:rows(in)){if(r.length==1)championsMoves.add(r[0]);}}
 public void loadLearnsets(InputStream in)throws IOException{for(String[] r:rows(in)){if(r.length!=2)throw new IOException("기술습득 형식 오류");learnsets.put(r[0],new HashSet<>(Arrays.asList(r[1].split(","))));}}
 public boolean championsData(){return species.values().stream().anyMatch(s->s.availability.startsWith("champions-"));}
 public List<Species> battleList(){boolean has=championsData();List<Species> out=new ArrayList<>();for(Species s:species.values())if(!has||s.availability.equals("champions-m-d-candidate"))out.add(s);return out;}
 public boolean moveKnownFor(Species s,Move m){return !championsData()||learnsets.getOrDefault(s.id,Collections.emptySet()).contains(m.id);}
 public List<Species> list(){return new ArrayList<>(species.values());}
 public List<Move> knownMoves(Species s){List<Move> out=new ArrayList<>();for(String id:s.moveIds){Move m=moves.get(id);if(m!=null)out.add(m);}return out;}
 public Species exact(String text){String n=normalize(text);for(Species s:species.values())if(normalize(s.name).equals(n)||normalize(s.en).equals(n))return s;return null;}
 public static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{Punct}]","");}
}
