package com.rankone.core;
import java.util.*;
/** Six horizontal party cards. Geometry inferred from game-coloured card bands or
 * registered name positions; supports rescaling and letterboxing. */
public final class PreviewGeometry {
 public record Rows(double first,double pitch,double leftIcon,double rightIcon,double rightFirst,double rightPitch) {
  public Rows(double first,double pitch,double leftIcon,double rightIcon){this(first,pitch,leftIcon,rightIcon,first,pitch);}
  public double center(int slot){return first+pitch*slot;}
  public double center(int slot,boolean opponent){return opponent?rightFirst+rightPitch*slot:center(slot);}
  public double pitch(boolean opponent){return opponent?rightPitch:pitch;}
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
 /** Find the actual six paired cards. Coordinates may be offset by black bars,
  * split windows or a resized video surface. No fixed opponent x coordinate. */
 public static Rows fromBands(int[] pixels,int w,int h){
  if(w<60||h<50||pixels.length!=w*h)return null;
  int[] blue=new int[h],red=new int[h];
  // Each card must be supported by a substantial horizontal coloured region.
  for(int y=0;y<h;y++){
   for(int x=0;x<w/2;x++)if(leftColor(pixels[y*w+x]))blue[y]++;
   for(int x=w/2;x<w;x++)if(rightColor(pixels[y*w+x]))red[y]++;
  }
  Rows result=null;double best=Double.POSITIVE_INFINITY;
  for(double threshold:new double[]{.055,.045,.035,.075})for(boolean bridge:new boolean[]{false,true}){
   boolean[] band=new boolean[h];
   for(int y=1;y<h-1;y++)band[y]=blue[y]>=w*threshold&&red[y]>=w*threshold*.75;
   // Bridge a single poorly coloured row, never the usual inter-card gap.
   if(bridge)for(int y=1;y<h-1;y++)if(!band[y]&&band[y-1]&&band[y+1])band[y]=true;
   List<int[]> runs=new ArrayList<>();int start=-1;
   for(int y=0;y<=h;y++){if(y<h&&band[y]){if(start<0)start=y;}else if(start>=0){if(y-start>=Math.max(2,h*.012))runs.add(new int[]{start,y});start=-1;}}
   for(int i=0;i+5<runs.size();i++){
    double[] c=new double[6];for(int j=0;j<6;j++){int[] a=runs.get(i+j);c[j]=(a[0]+a[1])*.5;}
    double pitch=(c[5]-c[0])/5;if(pitch<h*.026||pitch>h*.18)continue;
    double err=0;boolean valid=true;
    for(int j=0;j<6;j++){int[] a=runs.get(i+j);double duty=(a[1]-a[0])/pitch;if(duty<.32||duty>1.12){valid=false;break;}err+=Math.abs(c[j]-c[0]-j*pitch)/pitch;}
    if(!valid||err/6>.135)continue;
    int[] lc=columnSpan(pixels,w,h,runs,i,false),rc=columnSpan(pixels,w,h,runs,i,true);
    if(lc==null||rc==null)continue;
    double lx=(lc[0]+.895*(lc[1]-lc[0]))/w,rx=(rc[0]+.41*(rc[1]-rc[0]))/w;
    double score=err/6+threshold*.16+(bridge?.005:0);
    if(score<best){best=score;result=new Rows(c[0]/h,pitch/h,lx,rx);}
   }
  }
  // Some narrow/letterboxed layouts offset the two card columns vertically.
  // Recover each column independently, but only accept matching six-card cadence.
  if(result==null)result=independentBands(pixels,w,h,blue,red);
  return result;
 }
 private record Sequence(List<int[]> runs,int offset,double center,double pitch,double error){}
 private static List<Sequence> sequences(int[] counts,int w,int h,double threshold){
  List<int[]> runs=new ArrayList<>();int start=-1;
  for(int y=0;y<=h;y++){boolean on=y<h&&counts[y]>=w*threshold;
   if(on){if(start<0)start=y;}else if(start>=0){if(y-start>=Math.max(2,h*.009))runs.add(new int[]{start,y});start=-1;}
  }
  List<Sequence> out=new ArrayList<>();
  for(int i=0;i+5<runs.size();i++){double a=(runs.get(i)[0]+runs.get(i)[1])*.5,b=(runs.get(i+5)[0]+runs.get(i+5)[1])*.5,p=(b-a)/5;
   if(p<h*.025||p>h*.18)continue;double error=0;boolean ok=true;
   for(int j=0;j<6;j++){int[] r=runs.get(i+j);double d=(r[1]-r[0])/p,mid=(r[0]+r[1])*.5;
    if(d<.26||d>1.04){ok=false;break;}error+=Math.abs(mid-a-j*p)/p;
   }
   if(ok&&error/6<.12)out.add(new Sequence(runs,i,a,p,error/6));
  }
  return out;
 }
 private static Rows independentBands(int[] pixels,int w,int h,int[] blue,int[] red){
  Rows best=null;double score=Double.POSITIVE_INFINITY;
  for(double threshold:new double[]{.055,.045,.035,.065}){
   List<Sequence> left=sequences(blue,w,h,threshold),right=sequences(red,w,h,threshold*.75);
   for(Sequence l:left)for(Sequence r:right){
    double rate=Math.abs(l.pitch-r.pitch)/Math.max(l.pitch,r.pitch),offset=Math.abs(l.center-r.center)/Math.max(l.pitch,r.pitch);
    if(rate>.09||offset>.60)continue;
    double k=l.error+r.error+rate+offset*.12+threshold*.15;if(k>=score)continue;
    int[] lc=columnSpan(pixels,w,h,l.runs,l.offset,false),rc=columnSpan(pixels,w,h,r.runs,r.offset,true);
    if(lc==null||rc==null)continue;
    double lx=(lc[0]+.895*(lc[1]-lc[0]))/w,rx=(rc[0]+.41*(rc[1]-rc[0]))/w;
    score=k;best=new Rows(l.center/h,l.pitch/h,lx,rx,r.center/h,r.pitch/h);
   }
  }
  return best;
 }
 private static int[] columnSpan(int[] px,int w,int h,List<int[]> rows,int offset,boolean right){
  int lo=right?w/2:0,hi=right?w:w/2;int[] votes=new int[w];
  for(int j=0;j<6;j++){int[] r=rows.get(offset+j);for(int x=lo;x<hi;x++){int n=0;
   for(int y=r[0];y<r[1];y++)if(right?rightColor(px[y*w+x]):leftColor(px[y*w+x]))n++;
   if(n>=Math.max(1,(r[1]-r[0])*.25))votes[x]++;
  }}
  int a=-1,b=-1;
  for(int x=lo;x<hi;x++)if(votes[x]>=3){if(a<0)a=x;b=x+1;}
  if(a<0||b-a<w*.055)return null;
  return new int[]{a,b};
 }
}

