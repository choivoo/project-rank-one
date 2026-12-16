package com.rankone.core;
import java.io.*;
import java.util.*;
/** Validates an optional locally packaged, private six-slot profile before any write. */
public final class PartyPreset {
 public record Slot(String species,String stats,String moves,String ability,String item,String mega){}
 public static List<Slot> read(Dex dex,InputStream stream)throws IOException{
  List<String[]> rows=Dex.rows(stream);
  if(rows.size()!=6)throw new IOException("개인 파티는 6마리여야 합니다");
  List<Slot> slots=new ArrayList<>();Set<String> seen=new HashSet<>();
  for(String[] f:rows){
   if(f.length!=6)throw new IOException("개인 파티 필드 오류");
   Dex.Species sp=dex.species.get(f[0]);
   if(sp==null||!dex.battleList().contains(sp)||!seen.add(dex.baseId(sp)))throw new IOException("포켓몬 종류 또는 중복 확인");
   int[] stats;
   try{stats=Arrays.stream(f[1].split(",")).map(String::trim).mapToInt(Integer::parseInt).toArray();}
   catch(RuntimeException e){throw new IOException("능력치 형식",e);}
   if(stats.length!=6||Arrays.stream(stats).anyMatch(n->n<1||n>999))throw new IOException("능력치 범위");
   List<Dex.Move> moves=new ArrayList<>();Set<String> used=new HashSet<>();
   for(String token:f[2].split(",")){Dex.Move m=dex.move(token.trim());if(m==null||!used.add(m.id)||!Battle.supported(m)||!dex.moveKnownFor(sp,m))throw new IOException("기술 확인: "+token);moves.add(m);}
   if(moves.size()!=4)throw new IOException("기술 4개 필요");
   if(!Arrays.asList(sp.abilities).contains(dex.abilities.getOrDefault(f[3],f[3])))throw new IOException("특성 연결 확인");
   if(!f[4].isEmpty()&&!dex.items.containsKey(f[4])&&!dex.items.containsValue(f[4]))throw new IOException("도구 연결 확인");
   Battle.Mon mon=new Battle.Mon(sp,moves,stats);mon.configure(f[3],f[4]);
   if(!f[5].isEmpty()){Dex.Species form=dex.species.get(f[5]);if(form==null||dex.megaOptions(sp).stream().noneMatch(x->x.id.equals(form.id)))throw new IOException("메가 형태 확인");mon.configureMega(dex,form);}
   slots.add(new Slot(f[0],f[1],f[2],f[3],f[4],f[5]));
  }
  return List.copyOf(slots);
 }
}
