package com.rankone.core;
import java.util.*;
/** Six horizontal party cards. Geometry inferred from game-coloured card bands or
 * registered name positions; supports rescaling and letterboxing. */
public final class PreviewGeometry {
 public record Rows(double first,double pitch,double leftIcon,double rightIcon) {
  public double center(int slot){return first+pitch*slot;}
 }
 private PreviewGeometry(){}
 public static Rows fromNames(List<BattleTracker.Line> lines,Dex dex,Collection<String> registered){
  // Independent of registered ordering: name lines are equally spaced on this preview.
  List<Double> y=new ArrayList<>();Set<String> seen=new HashSet<>();
  for(var l:lines){if(l.x+l.w*.5>.36||l.y<.08||l.y>.85)continue;var sp=dex.exact(l.text.trim());if(sp==null||!registered.contains(dex.baseId(sp))||!seen.add(dex.baseId(sp)))continue;y.add(l.y+l.h*.5);}
  Collections.sort(y);if(y.size()<3)return null;
  double bestErr=1,bestPitch=0,first=0;
  for(int a=0;a<y.size();a++)for(int b=a+1;b<y.size();b++)for(int delta=1;delta<=5;delta++){
   double p=(y.get(b)-y.get(a))/delta;if(p<.045||p>.17)continue;
   for(int slot=0;slot<6;slot++){double start=y.get(a)-slot*p;if(start<.08||start+5*p>.90)continue;
    double err=0;Set<Integer> hit=new HashSet<>();for(double v:y){int i=(int)Math.round((v-start)/p);if(i<0||i>5){err+=1;continue;}hit.add(i);err+=Math.abs(v-start-i*p)/p;}
    if(hit.size()!=y.size()||err/y.size()>.15)continue;
    // Prefer full visible first row and the observed 6-card span.
    err=err/y.size()+.02*Math.abs(p-.073)+.01*Math.abs(start-.296);
    if(err<bestErr){bestErr=err;bestPitch=p;first=start;}
   }
  }
  return bestPitch==0?null:new Rows(first+.27*bestPitch,bestPitch,.285,.873);
 }
 public static boolean leftColor(int p){int r=p>>16&255,g=p>>8&255,b=p&255;return b>95&&b>r*1.16&&b>g*1.16&&g>30;}
 public static boolean rightColor(int p){int r=p>>16&255,g=p>>8&255,b=p&255;return r>76&&r>g*1.7&&b>g*1.15&&b>20&&b<r*1.25;}
 public static Rows fromBands(int[] pixels,int w,int h){
  if(w<40||h<40)return null;boolean[] band=new boolean[h];double leftX=0,rightX=0;int n=0;
  for(int y=(int)(h*.10);y<(int)(h*.90);y++){
   int blue=0,red=0;for(int x=(int)(w*.06);x<(int)(w*.30);x++)if(leftColor(pixels[y*w+x]))blue++;
   for(int x=(int)(w*.81);x<(int)(w*.96);x++)if(rightColor(pixels[y*w+x]))red++;
   band[y]=blue>w*.075&&red>w*.058;
  }
  List<double[]> runs=new ArrayList<>();int a=-1;
  for(int y=0;y<=h;y++){if(y<h&&band[y]){if(a<0)a=y;}else if(a>=0){if(y-a>=h*.022)runs.add(new double[]{a/(double)h,y/(double)h});a=-1;}}
  if(runs.size()<6)return null;
  double best=.13;Rows found=null;for(int i=0;i+5<runs.size();i++){
   double[] c=new double[6];for(int k=0;k<6;k++)c[k]=(runs.get(i+k)[0]+runs.get(i+k)[1])*.5;
   double p=(c[5]-c[0])/5;if(p<.045||p>.17)continue;double err=0;for(int k=0;k<6;k++)err+=Math.abs(c[k]-c[0]-k*p)/p;
   if(err/6<best){best=err/6;found=new Rows(c[0],p,.285,.873);}
  }return found;
 }
}
