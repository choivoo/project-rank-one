package com.rankone.core;
import java.util.*;
/** One battle instance, one revision, no outside-app input. */
public final class OfflineSession {
 public enum Phase { READY,RUNNING,PAUSED,ENDED,STOPPED }
 public final String id=UUID.randomUUID().toString();public final Battle.State state;public final long started=System.currentTimeMillis();
 public final boolean aiVsAi;public volatile long revision=0;public volatile int steps=0;public volatile Phase phase=Phase.READY;private volatile Battle.State published;private final Random rng;
 public OfflineSession(List<Battle.Mon> a,List<Battle.Mon> b,boolean aiVsAi,long seed){
  if(a.isEmpty()||b.isEmpty()||a.size()>3||b.size()>3)throw new IllegalArgumentException("1~3마리 연습 참가자 필요");
  List<Battle.Mon> x=new ArrayList<>(),y=new ArrayList<>();for(Battle.Mon m:a)x.add(m.copy());for(Battle.Mon m:b)y.add(m.copy());state=new Battle.State(new Battle.Side(x),new Battle.Side(y));this.aiVsAi=aiVsAi;rng=new Random(seed);publish();
 }
 public synchronized void start(){if(phase==Phase.READY||phase==Phase.PAUSED){phase=Phase.RUNNING;revision++;}}
 public synchronized void pause(){if(phase==Phase.RUNNING){phase=Phase.PAUSED;revision++;}}
 public synchronized void stop(){if(phase!=Phase.ENDED){phase=Phase.STOPPED;revision++;}}
 private void publish(){Battle.State c=state.copy();c.events.addAll(state.events);published=c;}
 public Battle.State snapshot(){return published;}
 public synchronized List<Battle.Action> actions(){return Battle.legal(state,0);}
 public synchronized List<Strategy.Choice> recommendation(long ms){return Strategy.rank(state,0,3,ms);}
 public synchronized boolean tick(long expected,Battle.Action human,long budget){
  if(expected!=revision||phase!=Phase.RUNNING)return false;Battle.Action a,b;
  if(aiVsAi||human==null)a=Strategy.rank(state,0,3,Math.max(5,budget/2)).get(0).action;else a=human;
  b=Strategy.rank(state,1,3,Math.max(5,budget/2)).get(0).action;
  if(!Battle.valid(Battle.legal(state,0),a))return false;
  state.events.add("T"+state.turn+" | 내 "+a.label(state.sides[0])+" / 상대 "+b.label(state.sides[1]));
  Battle.step(state,a,b,rng);steps++;revision++;
  if(state.finished()||steps>=180)phase=Phase.ENDED;publish();return true;
 }
 public synchronized String result(){return state.finished()?state.result():phase==Phase.ENDED?"상한 도달 · 미결":phase==Phase.STOPPED?"중단":"진행 중";}
}
