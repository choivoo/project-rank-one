package com.rankone.core;

import java.util.Arrays;

/** Remove connected, coloured card background before comparing sprites.
 * Do not erase isolated similarly coloured parts of a creature. */
public final class PreviewSprite {
 private PreviewSprite(){}
 public static byte[] describe(int[] input,int w,int h,boolean opponent){
  if(w<8||h<8||input.length!=w*h)return null;
  int[] px=input.clone(),queue=new int[px.length];boolean[] bg=new boolean[px.length];
  // A card is often a vertical gradient. Estimate a reference for each row
  // using both edge pixels; prefer actual party colours, not dark stage art.
  int[] ref=new int[h];boolean[] valid=new boolean[h];
  for(int y=0;y<h;y++){
   int l=px[y*w],r=px[y*w+w-1];boolean a=card(l,opponent),b=card(r,opponent);
   if(a||b){ref[y]=a?l:r;valid[y]=true;}
  }
  int count=0;for(boolean v:valid)if(v)count++;if(count<h*.30)return null;
  for(int y=0;y<h;y++)if(!valid[y]){int k=1;while(k<h){if(y-k>=0&&valid[y-k]){ref[y]=ref[y-k];break;}if(y+k<h&&valid[y+k]){ref[y]=ref[y+k];break;}k++;}}
  int end=0,at=0;
  for(int i=0;i<px.length;i++)if((i<w||i>=w*(h-1)||i%w==0||i%w==w-1)&&similar(px[i],ref[i/w],opponent)){bg[i]=true;queue[end++]=i;}
  while(at<end){int i=queue[at++];int[] next={i%w>0?i-1:-1,i%w<w-1?i+1:-1,i>=w?i-w:-1,i+w<px.length?i+w:-1};
   for(int j:next)if(j>=0&&!bg[j]&&similar(px[j],ref[j/w],opponent)){bg[j]=true;queue[end++]=j;}}
  if(end<px.length*.15)return null;
  // Remove single-pixel islands and very small detached compression noise.
  for(int i=0;i<px.length;i++)if(bg[i])px[i]=0;
  return SpeciesVision.describe(px,w,h,false);
 }
 private static boolean card(int p,boolean opponent){return opponent?PreviewGeometry.rightColor(p):PreviewGeometry.leftColor(p);}
 private static boolean similar(int p,int q,boolean opponent){
  int d=Math.max(Math.abs((p>>16&255)-(q>>16&255)),Math.max(Math.abs((p>>8&255)-(q>>8&255)),Math.abs((p&255)-(q&255))));
  return d<=34||(d<=60&&card(p,opponent));
 }
}
