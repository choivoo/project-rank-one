package com.rankone.core;
import java.util.*;
public final class Identity {
 private final Dex dex;private final Map<String,Set<String>> aliases=new HashMap<>();private final Map<String,String> normalizedSpecies=new LinkedHashMap<>();
 public Identity(Dex dex){this.dex=dex;for(Dex.Species sp:dex.species.values()){String n=Dex.normalize(sp.name);if(n.length()>=3)normalizedSpecies.putIfAbsent(n,sp.id);}}
 public void remember(String alias,String id){if(!dex.species.containsKey(id)||Dex.normalize(alias).isEmpty())throw new IllegalArgumentException("알 수 없는 종/별명");aliases.computeIfAbsent(Dex.normalize(alias),k->new LinkedHashSet<>()).add(id);}
 public Set<String> candidates(String text){Set<String> result=new LinkedHashSet<>();Dex.Species s=dex.exact(text);if(s!=null)result.add(s.id);result.addAll(aliases.getOrDefault(Dex.normalize(text),Collections.emptySet()));return result;}
 public Set<String> observations(String text){Set<String> result=new LinkedHashSet<>();for(String line:text.split("\\R")){result.addAll(candidates(line));}String normalized=Dex.normalize(text);for(var entry:normalizedSpecies.entrySet())if(normalized.contains(entry.getKey()))result.add(entry.getValue());return result;}
 // 64-bit difference hash. Only for user-tagged crops with comparable views.
 public static long dhash(int[] luminance){if(luminance.length!=72)throw new IllegalArgumentException("9x8");long result=0;for(int y=0;y<8;y++)for(int x=0;x<8;x++){result<<=1;if(luminance[y*9+x]>luminance[y*9+x+1])result|=1;}return result;}
 public static int distance(long a,long b){return Long.bitCount(a^b);}
 public static String uniqueVisual(long candidate,Map<String,Long> refs){String best=null;int min=65,second=65;for(Map.Entry<String,Long> e:refs.entrySet()){int d=distance(candidate,e.getValue());if(d<min){second=min;min=d;best=e.getKey();}else if(d<second)second=d;}return min<=8&&second-min>=5?best:null;}
}
