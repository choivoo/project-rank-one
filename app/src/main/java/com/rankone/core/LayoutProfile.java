package com.rankone.core;
public enum LayoutProfile {
 AUTO("자동",14,680), PHONE("일반 스마트폰",14,560), FOLD("Fold",18,860),
 FOLD_WIDE("Fold Wide / 태블릿",24,1080), FLIP("Flip / 좁은 화면",10,480);
 public final String label; public final int margin,maxContentDp;
 LayoutProfile(String label,int margin,int max){this.label=label;this.margin=margin;this.maxContentDp=max;}
 public static LayoutProfile resolve(String selected,int widthDp,int heightDp){
  try{LayoutProfile p=valueOf(selected);if(p!=AUTO)return p;}catch(Exception ignored){}
  if(widthDp>=840)return FOLD_WIDE;
  if(widthDp>=600)return FOLD;
  if(widthDp<380||(heightDp>0&&heightDp/(double)Math.max(1,widthDp)>2.25))return FLIP;
  return PHONE;
 }
 public String toString(){return label;}
}
