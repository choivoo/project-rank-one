package com.rankone.core;
import java.util.*;
/** Lightweight matching of user-provided comparable cropped views, not a trained species classifier. */
public final class VisualIdentity {
 public static final class Fingerprint {
  public final long hash;public final int[] colors;
  Fingerprint(long hash,int[] c){this.hash=hash;colors=c;}
  public String encode(){StringBuilder b=new StringBuilder(Long.toUnsignedString(hash,16));for(int v:colors)b.append(',').append(v);return b.toString();}
  public static Fingerprint decode(String s){String[] x=s.split(",");if(x.length!=13)throw new IllegalArgumentException("참조 형식");int[] c=new int[12];for(int i=0;i<12;i++)c[i]=Integer.parseInt(x[i+1]);return new Fingerprint(Long.parseUnsignedLong(x[0],16),c);}
 }
 public static Fingerprint fromArgb(int[] a){
  if(a.length!=256)throw new IllegalArgumentException("16x16");int[] gray=new int[72],hist=new int[12];for(int y=0;y<8;y++)for(int x=0;x<9;x++){int p=a[(y*15/7)*16+x*15/8];gray[y*9+x]=((p>>16&255)*3+(p>>8&255)*6+(p&255))/10;}
  for(int p:a){int r=p>>16&255,g=p>>8&255,b=p&255;int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));int band;if(max<45)band=0;else if(max-min<30)band=max<120?1:max<200?2:3;else if(r==max)band=g>b?(g>max*.7?4:5):6;else if(g==max)band=b>r?(b>max*.7?7:8):9;else band=r>g?10:11;hist[band]++;}
  return new Fingerprint(Identity.dhash(gray),hist);
 }
 public static double distance(Fingerprint a,Fingerprint b){int total=0;for(int i=0;i<12;i++)total+=Math.abs(a.colors[i]-b.colors[i]);return .62*Long.bitCount(a.hash^b.hash)/64.0+.38*total/512.0;}
 public static final class Match {public final String species;public final double distance,margin;Match(String id,double d,double m){species=id;distance=d;margin=m;}}
 public static Match match(Fingerprint query,Map<String,List<Fingerprint>> refs,Set<String> restricted){
  String best=null;double d=1.01,second=1.01;
  for(var e:refs.entrySet()){if(!restricted.isEmpty()&&!restricted.contains(e.getKey()))continue;double x=1.01;for(Fingerprint f:e.getValue())x=Math.min(x,distance(query,f));
   if(x<d){second=d;d=x;best=e.getKey();}else second=Math.min(second,x);}
  return best!=null&&d<=.105&&second-d>=.055?new Match(best,d,second-d):null;
 }
 public static final class Region {
  public final float x,y,w,h;Region(float x,float y,float w,float h){this.x=x;this.y=y;this.w=w;this.h=h;}
  public static Region parse(String s){String[] p=s.split(",");if(p.length!=4)throw new IllegalArgumentException("x,y,w,h");float[] v=new float[4];for(int i=0;i<4;i++)v[i]=Float.parseFloat(p[i])/100f;
   for(float f:v)if(!Float.isFinite(f)||f<0||f>1)throw new IllegalArgumentException("범위 0~100");
   if(v[2]<.02||v[3]<.02||v[0]+v[2]>1.001||v[1]+v[3]>1.001)throw new IllegalArgumentException("화면 범위를 확인하세요");return new Region(v[0],v[1],v[2],v[3]);}
 }
}
