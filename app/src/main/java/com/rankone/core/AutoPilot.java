package com.rankone.core;

import java.util.*;

/**
 * Turns the tracked screen into one tap for the game's OFFLINE practice battles (vs CPU).
 * Any ranked/online wording on screen stops it: it never plays against other people.
 */
public final class AutoPilot {
 public static final class Tap {
  public final double x,y;public final String label;public final boolean stop;
  Tap(double x,double y,String label,boolean stop){this.x=x;this.y=y;this.label=label;this.stop=stop;}
  static Tap at(BattleTracker.Line l,String label){return new Tap(l.x+l.w/2,l.y+l.h/2,label,false);}
  static Tap halt(String why){return new Tap(-1,-1,why,true);}
 }
 /** Wording that marks battles against other players. */
 static final String[] ONLINE={"랭크","레이팅","랭킹","온라인","인터넷","rank","rating","ranked","online"};
 private final Dex dex;private final long budgetMs;
 private final Set<String> picked=new LinkedHashSet<>();private int megaTappedTurn=-1;
 public AutoPilot(Dex dex,long budgetMs){this.dex=dex;this.budgetMs=budgetMs;}

 public static String onlineWord(List<BattleTracker.Line> lines){for(BattleTracker.Line l:lines){String n=Dex.normalize(l.text);for(String w:ONLINE)if(n.contains(w))return l.text;}return null;}

 /** Next tap, a stop instruction, or null to wait for the next frame. */
 public Tap decide(BattleTracker t){
  String online=onlineWord(t.lastLines);
  if(online!=null)return Tap.halt("온라인/랭크 화면 감지(\""+online+"\") · 자동 플레이 정지");
  if(!t.result.isEmpty())return Tap.halt("배틀 종료: "+t.result);
  switch(t.phase){
   case PREVIEW:return preview(t);
   case MOVE_MENU:return move(t);
   case SWITCH_MENU:return switchIn(t);
   default:{BattleTracker.Line c=confirm(t);return c!=null?Tap.at(c,"진행: "+c.text):null;}
  }
 }

 private Tap preview(BattleTracker t){
  List<Dex.Species> mine=species(t.own.party),enemy=species(t.opp.party);
  if(mine.isEmpty())return null;
  List<Dex.Species> pick=enemy.isEmpty()?mine.subList(0,Math.min(3,mine.size())):Strategy.select(dex,mine,enemy,Math.min(3,mine.size()));
  for(Dex.Species s:pick){if(picked.contains(s.id))continue;BattleTracker.Line b=t.buttons.get(s.name);if(b==null)continue;picked.add(s.id);return Tap.at(b,"선출 "+(picked.size())+": "+s.name);}
  if(picked.size()>=Math.min(3,mine.size())){BattleTracker.Line c=confirm(t);if(c!=null)return Tap.at(c,"선출 확정");}
  return null;
 }

 private Tap move(BattleTracker t){
  if(t.own.active==null)return null;
  List<Dex.Move> moves=new ArrayList<>();List<BattleTracker.Line> boxes=new ArrayList<>();
  for(var e:t.buttons.entrySet()){Dex.Move m=dex.move(e.getKey());if(m!=null){moves.add(m);boxes.add(e.getValue());}}
  if(moves.isEmpty())return null;
  Battle.Mon me=mon(t.own,moves);
  Battle.Mon foe=t.opp.active==null?null:mon(t.opp,null);
  if(foe==null)return Tap.at(boxes.get(0),"기술 "+moves.get(0).name+" (상대 미확인)");
  if(!t.own.megaUsed&&t.own.megaSpecies==null){List<Dex.Species> megas=dex.megaOptions(me.species);if(!megas.isEmpty())me.mega=megas.get(0);}
  Battle.State st=new Battle.State(new Battle.Side(List.of(me)),new Battle.Side(List.of(foe)));
  List<Strategy.Choice> ranked=Strategy.rank(st,0,3,budgetMs);
  for(Strategy.Choice c:ranked){
   Battle.Action a=c.action;
   if((a.kind==Battle.Action.Kind.MOVE||a.kind==Battle.Action.Kind.MEGA_MOVE)&&a.index<boxes.size()){
    BattleTracker.Line mega=t.controls.get("메가진화");
    if(a.kind==Battle.Action.Kind.MEGA_MOVE&&mega!=null&&megaTappedTurn!=t.turn){megaTappedTurn=t.turn;return Tap.at(mega,"메가진화");}
    return Tap.at(boxes.get(a.index),"기술 "+moves.get(a.index).name);
   }
  }
  return Tap.at(boxes.get(0),"기술 "+moves.get(0).name);
 }

 private Tap switchIn(BattleTracker t){
  List<Dex.Species> options=new ArrayList<>();
  for(String label:t.buttons.keySet())for(Dex.Species s:dex.list())if(s.name.equals(label)&&!t.own.fainted.contains(dex.baseId(s))&&(t.own.active==null||!dex.baseId(s).equals(dex.baseId(dex.species.get(t.own.active))))){options.add(s);break;}
  if(options.isEmpty())return null;
  Dex.Species best=options.get(0);
  if(t.opp.active!=null&&options.size()>1)best=Strategy.select(dex,options,List.of(dex.species.get(t.opp.active)),1).get(0);
  return Tap.at(t.buttons.get(best.name),"교체 "+best.name);
 }

 /** Highest-priority confirm button on screen (결정 beats 선택 etc.); never a cancel/back button. */
 public static BattleTracker.Line confirm(BattleTracker t){for(String w:BattleTracker.CONFIRM){BattleTracker.Line l=t.controls.get(w);if(l!=null)return l;}return null;}
 private Battle.Mon mon(BattleTracker.SideState s,List<Dex.Move> moves){
  Dex.Species sp=dex.species.get(s.active);Battle.Mon m=Battle.Mon.sample(dex,sp);
  if(moves!=null){m.moves=moves;m.pp=new int[moves.size()];for(int i=0;i<moves.size();i++)m.pp[i]=Math.max(1,moves.get(i).pp);}
  if(s.hpMax>0){m.stats[0]=s.hpMax;m.hp=Math.max(1,s.hpCurrent);}else if(s.hpPercent>=0)m.hp=Math.max(1,(int)Math.round(m.stats[0]*s.hpPercent/100.0));
  return m;
 }
 private List<Dex.Species> species(Collection<String> ids){List<Dex.Species> out=new ArrayList<>();for(String id:ids){Dex.Species s=dex.species.get(id);if(s!=null)out.add(s);}return out;}
}
