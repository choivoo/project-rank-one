package com.rankone.core;
import java.util.*;
public final class TypeChart {
 public static final String[] TYPES={"노말","불꽃","물","전기","풀","얼음","격투","독","땅","비행","에스퍼","벌레","바위","고스트","드래곤","악","강철","페어리"};
 private static final double[][] MATRIX=new double[18][18];
 static {
  for(double[] row:MATRIX) Arrays.fill(row,1);
  set(0,"", "바위 강철","고스트");
  set(1,"풀 얼음 벌레 강철","불꽃 물 바위 드래곤","");
  set(2,"불꽃 땅 바위","물 풀 드래곤","");
  set(3,"물 비행","전기 풀 드래곤","땅");
  set(4,"물 땅 바위","불꽃 풀 독 비행 벌레 드래곤 강철","");
  set(5,"풀 땅 비행 드래곤","불꽃 물 얼음 강철","");
  set(6,"노말 얼음 바위 악 강철","독 비행 에스퍼 벌레 페어리","고스트");
  set(7,"풀 페어리","독 땅 바위 고스트","강철");
  set(8,"불꽃 전기 독 바위 강철","풀 벌레","비행");
  set(9,"풀 격투 벌레","전기 바위 강철","");
  set(10,"격투 독","에스퍼 강철","악");
  set(11,"풀 에스퍼 악","불꽃 격투 독 비행 고스트 강철 페어리","");
  set(12,"불꽃 얼음 비행 벌레","격투 땅 강철","");
  set(13,"에스퍼 고스트","악","노말");
  set(14,"드래곤","강철","페어리");
  set(15,"에스퍼 고스트","격투 악 페어리","");
  set(16,"얼음 바위 페어리","불꽃 물 전기 강철","");
  set(17,"격투 드래곤 악","불꽃 독 강철","");
 }
 private static void set(int a,String strong,String weak,String immune){ assign(a,strong,2);assign(a,weak,.5);assign(a,immune,0); }
 private static void assign(int a,String s,double value){if(!s.isEmpty())for(String t:s.split(" "))MATRIX[a][index(t)]=value;}
 public static int index(String t){for(int i=0;i<TYPES.length;i++)if(TYPES[i].equals(t))return i;throw new IllegalArgumentException("알 수 없는 타입: "+t);}
 public static double against(String attack,String... defense){double result=1;for(String d:defense)if(d!=null&&!d.isEmpty())result*=MATRIX[index(attack)][index(d)];return result;}
}
