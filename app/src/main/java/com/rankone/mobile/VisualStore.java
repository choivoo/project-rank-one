package com.rankone.mobile;
import android.content.SharedPreferences;import android.content.res.AssetManager;import com.rankone.core.SpeciesVision;import com.rankone.core.Dex;import android.graphics.Bitmap;import com.rankone.core.VisualIdentity;import java.util.*;
final class VisualStore {
 private static volatile SpeciesVision catalog;
 static synchronized SpeciesVision catalog(AssetManager assets,Dex dex){
  if(catalog!=null)return catalog;
  try(var in=assets.open("generated/vision/index.bin")){catalog=SpeciesVision.read(in,dex.baseSpecies,dex.species.keySet());return catalog;}
  catch(Exception e){return new SpeciesVision(Collections.emptyList(),dex.baseSpecies);}
 }
 static Bitmap sprite(AssetManager assets,String id){if(!id.matches("[0-9]+"))return null;for(String view:new String[]{"champions-icon","sv-icon","front","art","home","back"})try(var in=assets.open("generated/vision/sprites/"+view+"/"+id+".png")){return android.graphics.BitmapFactory.decodeStream(in);}catch(Exception ignored){}return null;}
 static byte[] descriptor(Bitmap bmp){
  int max=Math.max(bmp.getWidth(),bmp.getHeight());Bitmap b=bmp;
  if(max>384)b=Bitmap.createScaledBitmap(bmp,Math.max(4,Math.round(bmp.getWidth()*384f/max)),Math.max(4,Math.round(bmp.getHeight()*384f/max)),true);
  try{int w=b.getWidth(),h=b.getHeight();int[] px=new int[w*h];b.getPixels(px,0,w,0,0,w,h);return SpeciesVision.describe(px,w,h,false);}finally{if(b!=bmp)b.recycle();}
 }
 static byte[] catalogCrop(Bitmap bmp,VisualIdentity.Region r){
  int x=Math.min(bmp.getWidth()-1,Math.round(r.x*bmp.getWidth())),y=Math.min(bmp.getHeight()-1,Math.round(r.y*bmp.getHeight()));
  int w=Math.max(1,Math.min(bmp.getWidth()-x,Math.round(r.w*bmp.getWidth()))),h=Math.max(1,Math.min(bmp.getHeight()-y,Math.round(r.h*bmp.getHeight())));
  Bitmap b=Bitmap.createBitmap(bmp,x,y,w,h);try{return descriptor(b);}finally{if(b!=bmp)b.recycle();}
 }
 // Remove the card backdrop connected to the crop edges, not the subject's interior.
 static byte[] previewIcon(Bitmap bmp,VisualIdentity.Region r,boolean opponent){
  int x=Math.min(bmp.getWidth()-1,Math.max(0,Math.round(r.x*bmp.getWidth()))),y=Math.min(bmp.getHeight()-1,Math.max(0,Math.round(r.y*bmp.getHeight())));
  int w=Math.max(1,Math.min(bmp.getWidth()-x,Math.round(r.w*bmp.getWidth()))),h=Math.max(1,Math.min(bmp.getHeight()-y,Math.round(r.h*bmp.getHeight())));
  int[] px=new int[w*h],q=new int[w*h];boolean[] bg=new boolean[w*h];bmp.getPixels(px,0,w,x,y,w,h);int start=0,end=0;
  int[] refs={px[0],px[w-1],px[w*(h-1)],px[px.length-1]};
  for(int i=0;i<px.length;i++)if(i<w||i>=w*(h-1)||i%w==0||i%w==w-1){if(cardColor(px[i],refs,opponent)){bg[i]=true;q[end++]=i;}}
  while(start<end){int i=q[start++];int[] next={i%w>0?i-1:-1,i%w<w-1?i+1:-1,i>=w?i-w:-1,i+w<px.length?i+w:-1};for(int j:next)if(j>=0&&!bg[j]&&cardColor(px[j],refs,opponent)){bg[j]=true;q[end++]=j;}}
  if(end<px.length*.12)return null;for(int i=0;i<px.length;i++)if(bg[i])px[i]=0;
  return SpeciesVision.describe(px,w,h,false);
 }
 private static boolean cardColor(int p,int[] refs,boolean opponent){
  for(int c:refs){if(!(opponent?com.rankone.core.PreviewGeometry.rightColor(c):com.rankone.core.PreviewGeometry.leftColor(c)))continue;int d=Math.max(Math.abs((p>>16&255)-(c>>16&255)),Math.max(Math.abs((p>>8&255)-(c>>8&255)),Math.abs((p&255)-(c&255))));if(d<45)return true;}
  return false;
 }
 static List<VisualIdentity.Region> grid(String region,String columns){
  if(region==null||region.isBlank())return Collections.emptyList();VisualIdentity.Region r=VisualIdentity.Region.parse(region);
  int c=Integer.parseInt(columns);if(c!=1&&c!=2&&c!=3&&c!=6)throw new IllegalArgumentException("열은 1,2,3,6만 가능");int rows=6/c;
  List<VisualIdentity.Region> out=new ArrayList<>();for(int i=0;i<6;i++){float x=r.x+(i%c)*r.w/c,y=r.y+(i/c)*r.h/rows;out.add(VisualIdentity.Region.parse((x*100)+","+(y*100)+","+(r.w/c*100)+","+(r.h/rows*100)));}return out;
 }

 static Map<String,List<VisualIdentity.Fingerprint>> load(SharedPreferences prefs){Map<String,List<VisualIdentity.Fingerprint>> refs=new LinkedHashMap<>();for(var e:prefs.getAll().entrySet())if(e.getKey().startsWith("visual|")&&e.getValue() instanceof String){String[] k=e.getKey().split("\\|");if(k.length==3)try{refs.computeIfAbsent(k[1],x->new ArrayList<>()).add(VisualIdentity.Fingerprint.decode((String)e.getValue()));}catch(Exception ignored){}}return refs;}
 static VisualIdentity.Fingerprint fingerprint(Bitmap bmp){Bitmap tiny=Bitmap.createScaledBitmap(bmp,16,16,true);int[] px=new int[256];tiny.getPixels(px,0,16,0,0,16,16);if(tiny!=bmp)tiny.recycle();return VisualIdentity.fromArgb(px);}
 static VisualIdentity.Fingerprint crop(Bitmap bmp,VisualIdentity.Region r){int x=Math.min(bmp.getWidth()-1,Math.round(r.x*bmp.getWidth())),y=Math.min(bmp.getHeight()-1,Math.round(r.y*bmp.getHeight()));int w=Math.max(1,Math.min(bmp.getWidth()-x,Math.round(r.w*bmp.getWidth()))),h=Math.max(1,Math.min(bmp.getHeight()-y,Math.round(r.h*bmp.getHeight())));Bitmap b=Bitmap.createBitmap(bmp,x,y,w,h);try{return fingerprint(b);}finally{if(b!=bmp)b.recycle();}}
 static void remember(SharedPreferences prefs,String id,VisualIdentity.Fingerprint f){var keys=new ArrayList<String>();for(String k:prefs.getAll().keySet())if(k.startsWith("visual|"+id+"|"))keys.add(k);keys.sort(String::compareTo);var e=prefs.edit();while(keys.size()>=8)e.remove(keys.remove(0));e.putString("visual|"+id+"|"+System.currentTimeMillis(),f.encode()).apply();}
}
