package com.rankone.mobile;

import android.graphics.Bitmap;
import android.graphics.Rect;
import com.rankone.core.HudPlacement;
import com.rankone.core.PreviewGeometry;
import java.util.*;

/** Locate the game content within a user-authorized capture. Never inspect any
 * other application's private memory or bypass Android screen sharing. */
final class PreviewViewport {
 record Found(Bitmap bitmap,PreviewGeometry.Rows rows,String mode){}
 private Rect locked;private int width,height;
 void reset(){locked=null;width=height=0;}
 Found locate(Bitmap raw,int screenW,int screenH,HudPlacement.Pane pane,boolean probe){
  int w=raw.getWidth(),h=raw.getHeight();
  if(w!=width||h!=height){reset();width=w;height=h;}
  Rect full=new Rect(0,0,w,h);List<Rect> options=new ArrayList<>();
  // Single-app captures have their own dimensions; only use a split crop
  // when the capture looks like the entire physical display.
  if(screenW>0&&screenH>0&&pane.side()!=HudPlacement.NONE&&Math.abs((w/(double)h)/(screenW/(double)screenH)-1)<.16){
   int pw=Math.max(1,Math.min(w,Math.round(w*pane.width()/(float)screenW)));
   int ph=Math.max(1,Math.min(h,Math.round(h*pane.height()/(float)screenH)));
   switch(pane.side()){
    case HudPlacement.LEFT -> options.add(new Rect(0,0,pw,h));
    case HudPlacement.RIGHT -> options.add(new Rect(w-pw,0,w,h));
    case HudPlacement.TOP -> options.add(new Rect(0,0,w,ph));
    case HudPlacement.BOTTOM -> options.add(new Rect(0,h-ph,w,h));
   }
  }
  if(locked!=null&&!options.contains(locked))options.add(0,new Rect(locked));
  options.add(full);
  if(probe){
   // Also tolerate Samsung multi-window bounds that are unavailable or stale
   // at the exact moment the user enters the preview.
   options.add(new Rect(0,0,w*55/100,h));options.add(new Rect(w*45/100,0,w,h));
   options.add(new Rect(0,0,w,h*55/100));options.add(new Rect(0,h*45/100,w,h));
   Set<Rect> seen=new HashSet<>();
   for(Rect r:options){if(r.width()<60||r.height()<60||!seen.add(r))continue;
    Bitmap b=crop(raw,r);PreviewGeometry.Rows rows=AutoPreviewScanner.coloredRows(b);
    if(rows!=null){locked=new Rect(r);return new Found(b,rows,mode(r,full));}
    if(b!=raw)b.recycle();
   }
  }
  Rect selected=locked!=null?locked:options.get(0);
  return new Found(crop(raw,selected),null,mode(selected,full));
 }
 private static Bitmap crop(Bitmap b,Rect r){if(r.left==0&&r.top==0&&r.width()==b.getWidth()&&r.height()==b.getHeight())return b;return Bitmap.createBitmap(b,r.left,r.top,r.width(),r.height());}
 private static String mode(Rect r,Rect full){return r.equals(full)?"공유 화면":"게임 영역 "+r.width()+"×"+r.height();}
}
