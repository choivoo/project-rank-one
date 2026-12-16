package com.rankone.core;

import java.io.*;
import java.util.*;

/** Compact reference retrieval, not a neural detector. All features represent binned statistics,
 * not an image. Unknown/ambiguous queries are explicitly rejected. */
public final class SpeciesVision {
 public static final int N=32, CELLS=16, BINS=13, LENGTH=CELLS*BINS+16+12;
 private static final int MAGIC=0x524f5631; // ROV1
 public static final class Ref {
  public final String id,view; public final byte[] vector;
  public Ref(String id,String view,byte[] vector){if(vector.length!=LENGTH)throw new IllegalArgumentException("feature length");this.id=id;this.view=view;this.vector=vector.clone();}
 }
 public static final class Candidate {
  public final String id,view;public final double distance;
  Candidate(Ref r,double d){id=r.id;view=r.view;distance=d;}
 }
 public static final class Result {
  public final List<Candidate> candidates;public final boolean confident;public final boolean formAmbiguous;
  Result(List<Candidate> c,boolean ok,boolean amb){candidates=Collections.unmodifiableList(c);confident=ok;formAmbiguous=amb;}
  public String id(){return confident&&!candidates.isEmpty()?candidates.get(0).id:null;}
 }
 public final List<Ref> refs; public final Set<String> ids;
 private final Map<String,String> bases;
 public SpeciesVision(List<Ref> references,Map<String,String> bases){refs=List.copyOf(references);Set<String> all=new HashSet<>();for(Ref r:refs)all.add(r.id);ids=Collections.unmodifiableSet(all);this.bases=new HashMap<>(bases);}
 public String base(String id){return bases.getOrDefault(id,id);}
 public static SpeciesVision read(InputStream input,Map<String,String> bases,Set<String> allowed)throws IOException{
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(input))){if(in.readInt()!=MAGIC)throw new IOException("인식 데이터 버전 오류");int count=in.readInt();if(count<1||count>30000)throw new IOException("인식 데이터 범위 오류");List<Ref> refs=new ArrayList<>();
   for(int i=0;i<count;i++){String id=in.readUTF(),view=in.readUTF();byte[] v=new byte[LENGTH];in.readFully(v);if(!allowed.contains(id))throw new IOException("미등록 종 "+id);refs.add(new Ref(id,view,v));}
   if(in.read()!=-1)throw new IOException("잘못된 인식 데이터");return new SpeciesVision(refs,bases);}
 }
 public static void write(OutputStream output,List<Ref> refs)throws IOException{
  try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(output))){out.writeInt(MAGIC);out.writeInt(refs.size());for(Ref r:refs){out.writeUTF(r.id);out.writeUTF(r.view);out.write(r.vector);}}
 }
 private static int rgbDistance(int p,int q){return Math.max(Math.abs((p>>16&255)-(q>>16&255)),Math.max(Math.abs((p>>8&255)-(q>>8&255)),Math.abs((p&255)-(q&255))));}
 private static int color(int p){int r=p>>16&255,g=p>>8&255,b=p&255;int hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b));if(hi<52)return 0;if(hi-lo<34)return hi<128?1:hi<205?2:3;
  double h;if(hi==r)h=(g-b)/(double)(hi-lo);else if(hi==g)h=2+(b-r)/(double)(hi-lo);else h=4+(r-g)/(double)(hi-lo);if(h<0)h+=6;return 4+Math.min(7,(int)(h*8/6));}
 /** Segments transparent images and uniform edge backgrounds; rejects blank/uncropped noise. */
 public static byte[] describe(int[] rgba,int w,int h,boolean flip){
  if(w<4||h<4||w>2048||h>2048||rgba.length!=w*h)return null;
  int size=w*h;boolean[] bg=new boolean[size];int transparent=0;for(int p:rgba)if((p>>>24)<80)transparent++;
  if(transparent>size/100){for(int i=0;i<size;i++)bg[i]=(rgba[i]>>>24)<80;}
  else {
   int[] corners={rgba[0],rgba[w-1],rgba[size-w],rgba[size-1]};int reference=corners[0],agreement=0;
   for(int c:corners)if(rgbDistance(reference,c)<=24)agreement++;
   if(agreement>=3){
    int[] queue=new int[size];int first=0,last=0;
    for(int i=0;i<size;i++)if((i<w||i>=size-w||i%w==0||i%w==w-1)&&rgbDistance(rgba[i],reference)<=27){bg[i]=true;queue[last++]=i;}
    while(first<last){int i=queue[first++],x=i%w;int[] next={x>0?i-1:-1,x<w-1?i+1:-1,i>=w?i-w:-1,i<size-w?i+w:-1};
     for(int j:next)if(j>=0&&!bg[j]&&rgbDistance(rgba[j],reference)<=27){bg[j]=true;queue[last++]=j;}}
   }
  }
  int left=w,right=-1,top=h,bottom=-1,area=0;
  for(int i=0;i<size;i++)if(!bg[i]){int x=i%w,y=i/w;left=Math.min(left,x);right=Math.max(right,x);top=Math.min(top,y);bottom=Math.max(bottom,y);area++;}
  if(area<12||right-left<2||bottom-top<2)return null;
  int bw=right-left+1,bh=bottom-top+1;
  if(transparent<=size/100&&area>size*.98)return null; // no separable foreground
  double scale=28.0/Math.max(bw,bh),ox=(N-bw*scale)/2,oy=(N-bh*scale)/2;
  int[] hist=new int[LENGTH];int occupied=0;
  for(int y=0;y<N;y++)for(int x=0;x<N;x++){
   int px=(int)Math.floor((x+.5-ox)/scale),py=(int)Math.floor((y+.5-oy)/scale);
   int cell=(y/8)*4+(x/8),off=cell*BINS;
   if(px<0||py<0||px>=bw||py>=bh)continue;
   if(flip)px=bw-1-px;int i=(py+top)*w+px+left;if(bg[i])continue;
   int c=color(rgba[i]);hist[off]++;hist[off+1+c]++;hist[CELLS*BINS+y/4]++;hist[CELLS*BINS+8+x/4]++;hist[CELLS*BINS+16+c]++;occupied++;
  }
  if(occupied<15)return null;byte[] v=new byte[LENGTH];
  for(int i=0;i<CELLS*BINS;i++)v[i]=(byte)Math.round(255*hist[i]/64.0);
  for(int i=CELLS*BINS;i<CELLS*BINS+16;i++)v[i]=(byte)Math.round(255*hist[i]/128.0);
  for(int i=CELLS*BINS+16;i<LENGTH;i++)v[i]=(byte)Math.round(255*hist[i]/(double)occupied);return v;
 }
 public static double distance(byte[] a,byte[] b){
  int local=0,shape=0,global=0;for(int i=0;i<CELLS*BINS;i++)local+=Math.abs((a[i]&255)-(b[i]&255));for(int i=CELLS*BINS;i<CELLS*BINS+16;i++)shape+=Math.abs((a[i]&255)-(b[i]&255));for(int i=CELLS*BINS+16;i<LENGTH;i++)global+=Math.abs((a[i]&255)-(b[i]&255));
  return .58*local/(255.0*16*3)+.22*shape/(255.0*16)+.20*global/510.0;
 }
 public Result search(byte[] vector,Set<String> restricted){return searchInternal(vector,restricted,false);}
 public Result searchExact(byte[] vector,Set<String> restricted){return searchInternal(vector,restricted,true);}
 private Result searchInternal(byte[] vector,Set<String> restricted,boolean exact){
  if(vector==null)return new Result(List.of(),false,false);
  Map<String,Candidate> best=new HashMap<>();
  for(Ref r:refs){if(!restricted.isEmpty()&&!restricted.contains(r.id)&&(exact||!restricted.contains(base(r.id))))continue;double d=distance(vector,r.vector);Candidate prev=best.get(r.id);if(prev==null||d<prev.distance)best.put(r.id,new Candidate(r,d));}
  List<Candidate> ranked=new ArrayList<>(best.values());ranked.sort(Comparator.comparingDouble((Candidate c)->c.distance).thenComparing(c->c.id));if(ranked.isEmpty())return new Result(List.of(),false,false);
  Candidate top=ranked.get(0);double next=1;for(Candidate c:ranked)if(!base(c.id).equals(base(top.id))){next=c.distance;break;}
  boolean form=ranked.size()>1&&base(ranked.get(1).id).equals(base(top.id))&&ranked.get(1).distance-top.distance<.014;
  boolean ok=top.distance<=.095&&next-top.distance>=.018;
  return new Result(new ArrayList<>(ranked.subList(0,Math.min(5,ranked.size()))),ok,form);
 }
}

