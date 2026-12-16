package com.rankone.mobile;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/** Performs single taps for the offline-practice autopilot. Enabled by the user in Android accessibility settings. */
public class TapService extends AccessibilityService {
 static volatile TapService instance;
 @Override protected void onServiceConnected(){instance=this;}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){}
 @Override public void onInterrupt(){}
 @Override public void onDestroy(){instance=null;super.onDestroy();}
 static boolean ready(){return instance!=null;}
 static boolean tap(float x,float y){TapService s=instance;if(s==null)return false;Path p=new Path();p.moveTo(x,y);return s.dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,60)).build(),null,null);}
}
