package com.rankone.core;
import java.util.*;
public final class MoveRule {
 public final String mode,tag,ailment;public final int ailmentChance,statChance,drain,healing,crit,flinch,minHits,maxHits;
 public final boolean self;public final int[] stages=new int[8];
 MoveRule(String[] r){
  if(r.length!=14)throw new IllegalArgumentException("기술 효과 행 형식");
  mode=r[1];tag=r[2];ailment=r[3];ailmentChance=i(r[4]);self=r[6].equals("1");statChance=i(r[7]);drain=i(r[8]);healing=i(r[9]);crit=i(r[10]);flinch=i(r[11]);minHits=Math.max(1,i(r[12]));maxHits=Math.max(minHits,i(r[13]));
  if(!r[5].isEmpty())for(String pair:r[5].split(",")){String[] x=pair.split(":");int j=i(x[0]);if(j>=1&&j<8)stages[j]=i(x[1]);}
 }
 private static int i(String s){return Integer.parseInt(s);}
 public boolean modeled(){return mode.equals("modeled");}
 public String label(){return modeled()?"훈련 효과 계산":mode.equals("estimate")?"기본 피해만 추정 · 실행 제외":"효과 미지원";}
}
