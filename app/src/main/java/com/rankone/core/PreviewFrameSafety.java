package com.rankone.core;
/** Reject blank frames and the companion's own dashboard to avoid video feedback.
 * Uses a small sampled image, never sends frame data outside the device. */
public final class PreviewFrameSafety {
 private PreviewFrameSafety(){}
 private static boolean near(int p,int q,int tol){return Math.abs((p>>16&255)-(q>>16&255))<=tol&&Math.abs((p>>8&255)-(q>>8&255))<=tol&&Math.abs((p&255)-(q&255))<=tol;}
 public static String blockedReason(int[] pixels){
  if(pixels.length==0)return "프레임 없음";
  int black=0,theme=0,main=0;
  for(int p:pixels){
   if((p>>16&255)<18&&(p>>8&255)<18&&(p&255)<18)black++;
   if(near(p,0xff0c1524,8)||near(p,0xff182538,8)||near(p,0xff080f19,8)) {theme++;main++;}
   else if(near(p,0xff244565,10)||near(p,0xff2b3c52,10))theme++;
  }
  if(black>=pixels.length*.95)return "검은 캡처 · 게임 창 또는 공유 대상 확인";
  if(theme>=pixels.length*.58&&main>=pixels.length*.48)return "대시보드 자체 화면 제외 · 챔피언스 앱만 공유";
  return "";
 }
}
