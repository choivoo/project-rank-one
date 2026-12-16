package com.rankone.core;

/** Derive the adjacent game pane without changing Android task/window bounds. */
public final class HudPlacement {
 public static final int NONE=0, LEFT=1, RIGHT=2, TOP=3, BOTTOM=4;
 public record Pane(int side,int width,int height,int bottomInset){}
 private HudPlacement(){}
 public static Pane adjacent(int screenW,int screenH,int left,int top,int right,int bottom){
  if(screenW<=0||screenH<=0||right<=left||bottom<=top)return new Pane(NONE,0,0,0);
  left=Math.max(0,left);top=Math.max(0,top);right=Math.min(screenW,right);bottom=Math.min(screenH,bottom);
  int l=left,r=screenW-right,t=top,b=screenH-bottom;
  if(bottom-top>=screenH*.65&&(l>=screenW*.24||r>=screenW*.24)){
   if(l>=r)return new Pane(LEFT,l,screenH,0);
   return new Pane(RIGHT,r,screenH,0);
  }
  if(right-left>=screenW*.65&&(t>=screenH*.24||b>=screenH*.24)){
   if(t>=b)return new Pane(TOP,screenW,t,screenH-top);
   return new Pane(BOTTOM,screenW,b,0);
  }
  return new Pane(NONE,0,0,0);
 }
}
