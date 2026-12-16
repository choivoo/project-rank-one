package com.rankone.core;
import java.util.*;
import java.util.regex.Pattern;

/** Read-only current move-button availability. The advice cache uses semantic
 * availability, never screen coordinates or old-turn button text. */
public final class ActionMenuEvidence {
 private static final Pattern ZERO=Pattern.compile("(?<![0-9])0/[0-9]+");
 private static final Pattern COUNT=Pattern.compile("(?i)^(?:PP)?[0-9]+/[0-9]+$");
 private ActionMenuEvidence(){}
 private static String compact(String s){return s.replaceAll("\\s+","");}
 private static boolean explicitlyDisabled(String text){String s=compact(text);return ZERO.matcher(s).find()||s.contains("사용불가")||s.contains("사용할수없");}
 public static boolean available(BattleTracker t,String label){
  BattleTracker.Line button=t.buttons.get(label);if(button==null||explicitlyDisabled(button.text))return false;
  // Some screen OCR separates the PP text into a smaller line. Assign it only
  // when it is spatially close and unambiguously nearest to a move label.
  for(var line:t.lastLines){if(line==button)continue;String pp=compact(line.text);
   if(!COUNT.matcher(pp).matches()||!explicitlyDisabled(pp))continue;
   String best=null;double dBest=1,dNext=1;
   for(var e:t.buttons.entrySet()){var b=e.getValue();double dx=Math.abs((b.x+b.w*.5)-(line.x+line.w*.5)),dy=Math.abs((b.y+b.h*.5)-(line.y+line.h*.5));
    if(dx>.24||dy>Math.max(.035,b.h*1.5))continue;
    double d=dx*.4+dy*2;if(d<dBest){dNext=dBest;dBest=d;best=e.getKey();}else dNext=Math.min(dNext,d);}
   if(label.equals(best)&&dNext-dBest>.017)return false;
  }
  return true;
 }
 public static String signature(BattleTracker t){
  StringJoiner j=new StringJoiner("|");new TreeSet<>(t.buttons.keySet()).forEach(name->j.add(name+":"+available(t,name)));
  j.add("mega:"+t.controls.containsKey("메가진화"));return j.toString();
 }
}
