package com.rankone.core;
import java.util.*;
public final class Battle {
 public enum Status { NONE,BURN,PARALYSIS }
 public static final class Mon {
  public final Dex.Species species;public final List<Dex.Move> moves;public final int[] stats,pp,stages=new int[6];public int hp;public Status status=Status.NONE;
  public Mon(Dex.Species s,List<Dex.Move> moves,int[] stats){this.species=s;this.moves=new ArrayList<>(moves.subList(0,Math.min(4,moves.size())));this.stats=stats.clone();if(stats.length!=6||Arrays.stream(stats).anyMatch(x->x<1))throw new IllegalArgumentException("능력치");hp=stats[0];pp=new int[this.moves.size()];for(int i=0;i<pp.length;i++)pp[i]=this.moves.get(i).pp;}
  public Mon copy(){Mon m=new Mon(species,moves,stats);m.hp=hp;m.status=status;System.arraycopy(pp,0,m.pp,0,pp.length);System.arraycopy(stages,0,m.stages,0,6);return m;}
  public static Mon sample(Dex d,Dex.Species s){int[] a=new int[6];for(int i=0;i<6;i++)a[i]=i==0?s.stats[i]+75:s.stats[i]+20;return new Mon(s,d.knownMoves(s),a);}
  public boolean alive(){return hp>0;} public int effective(int i){double f=stages[i]>=0?(2.0+stages[i])/2:2.0/(2-stages[i]);if(i==5&&status==Status.PARALYSIS)f*=.5;return Math.max(1,(int)(stats[i]*f));}
  void boost(int i,int n){stages[i]=Math.max(-6,Math.min(6,stages[i]+n));}
 }
 public static final class Side {
  public final List<Mon> mons;public int active=0;
  public Side(List<Mon> mons){if(mons.isEmpty())throw new IllegalArgumentException("파티 없음");this.mons=new ArrayList<>(mons);}
  public Mon current(){return mons.get(active);}
  public boolean alive(){return mons.stream().anyMatch(Mon::alive);}
  Side copy(){List<Mon> c=new ArrayList<>();for(Mon m:mons)c.add(m.copy());Side s=new Side(c);s.active=active;return s;}
 }
 public static final class State {
  public final Side[] sides;public int turn=1;public final List<String> events=new ArrayList<>();
  public State(Side a,Side b){sides=new Side[]{a,b};}
  public State copy(){State s=new State(sides[0].copy(),sides[1].copy());s.turn=turn;return s;}
  public boolean finished(){return !sides[0].alive()||!sides[1].alive();}
  public String result(){return sides[0].alive()?(sides[1].alive()?"진행 중":"승리"):(sides[1].alive()?"패배":"무승부");}
 }
 public static final class Action {
  public enum Kind { MOVE,SWITCH,PASS }
  public final Kind kind;public final int index;
  public Action(Kind k,int i){kind=k;index=i;}
  public String label(Side s){return kind==Kind.MOVE?s.current().moves.get(index).name:kind==Kind.SWITCH?s.mons.get(index).species.name+" 교체":"대기";}
  public String toString(){return kind+":"+index;}
 }
 public static boolean supported(Dex.Move m){return !m.effect.equals("unsupported")&&(m.power>0||Arrays.asList("heal","dance","atk+2","spa+2","burn","paralysis").contains(m.effect));}
 public static List<Action> legal(Side s){List<Action> a=new ArrayList<>();if(s.current().alive())for(int i=0;i<s.current().moves.size();i++)if(s.current().pp[i]>0&&supported(s.current().moves.get(i)))a.add(new Action(Action.Kind.MOVE,i));for(int i=0;i<s.mons.size();i++)if(i!=s.active&&s.mons.get(i).alive())a.add(new Action(Action.Kind.SWITCH,i));if(a.isEmpty())a.add(new Action(Action.Kind.PASS,0));return a;}
 public static final class Range {public final int min,max;public final double multiplier;Range(int a,int b,double t){min=a;max=b;multiplier=t;}}
 public static Range damage(Mon a,Mon b,Dex.Move m){double t=TypeChart.against(m.type,b.species.types);if(m.power<=0||t==0)return new Range(0,0,t);int offense=a.effective(m.category.equals("P")?1:3),defense=b.effective(m.category.equals("P")?2:4);double base=Math.floor(Math.floor(22.0*m.power*offense/defense)/50)+2;double mod=t*(Arrays.asList(a.species.types).contains(m.type)?1.5:1)*(a.status==Status.BURN&&m.category.equals("P")?.5:1);return new Range(Math.max(1,(int)(base*mod*.85)),Math.max(1,(int)(base*mod)),t);}
 static int priority(Side s,Action a){return a.kind==Action.Kind.SWITCH?6:a.kind==Action.Kind.MOVE?s.current().moves.get(a.index).priority:-10;}
 static boolean valid(Side s,Action a){return legal(s).stream().anyMatch(x->x.kind==a.kind&&x.index==a.index);}
 public static void step(State s,Action a,Action b,Random rng){if(s.finished())return;boolean replacement=!s.sides[0].current().alive()||!s.sides[1].current().alive();if(replacement){Action[] acts={a,b};for(int i=0;i<2;i++){Side side=s.sides[i];if(!side.current().alive()){Action sw=acts[i];if(sw.kind==Action.Kind.SWITCH&&valid(side,sw))execute(s,i,sw,new Action(Action.Kind.PASS,0),false,rng);}}return;}if(!valid(s.sides[0],a)||!valid(s.sides[1],b))throw new IllegalArgumentException("불가능한 행동");int p0=priority(s.sides[0],a),p1=priority(s.sides[1],b);int first=p0!=p1?(p0>p1?0:1):s.sides[0].current().effective(5)!=s.sides[1].current().effective(5)?(s.sides[0].current().effective(5)>s.sides[1].current().effective(5)?0:1):rng.nextInt(2);Action[] actions={a,b};execute(s,first,actions[first],actions[1-first],false,rng);execute(s,1-first,actions[1-first],actions[first],true,rng);for(Side side:s.sides){Mon m=side.current();if(m.alive()&&m.status==Status.BURN)m.hp=Math.max(0,m.hp-Math.max(1,m.stats[0]/16));}s.turn++;}
 private static void execute(State s,int who,Action a,Action other,boolean otherActed,Random rng){Side own=s.sides[who],opp=s.sides[1-who];Mon m=own.current(),target=opp.current();if(a.kind==Action.Kind.SWITCH){if(a.index>=0&&a.index<own.mons.size()&&a.index!=own.active&&own.mons.get(a.index).alive()){Arrays.fill(m.stages,0);own.active=a.index;s.events.add(own.current().species.name+" 교체");}return;}if(!m.alive()||!target.alive()||a.kind!=Action.Kind.MOVE)return;Dex.Move move=m.moves.get(a.index);if(m.pp[a.index]<=0)return;if(m.status==Status.PARALYSIS&&rng.nextInt(4)==0){s.events.add(m.species.name+" 마비");return;}m.pp[a.index]--;if(move.effect.equals("conditional")&&(otherActed||other.kind!=Action.Kind.MOVE||opp.current().moves.size()<=other.index||opp.current().moves.get(other.index).power==0)){s.events.add(move.name+" 조건 실패(간이)");return;}if(rng.nextInt(100)>=move.accuracy){s.events.add(move.name+" 빗나감");return;}
  if(move.power>0){Range r=damage(m,target,move);int dealt=r.min+rng.nextInt(r.max-r.min+1);target.hp=Math.max(0,target.hp-dealt);s.events.add(m.species.name+" / "+move.name+" → "+dealt+" 피해");}
  switch(move.effect){case "heal":m.hp=Math.min(m.stats[0],m.hp+m.stats[0]/2);break;case "dance":m.boost(1,1);m.boost(5,1);break;case "atk+2":m.boost(1,2);break;case "spa+2":m.boost(3,2);break;case "spa-1":m.boost(3,-1);break;case "spa-2":m.boost(3,-2);break;case "defs-1":m.boost(2,-1);m.boost(4,-1);break;case "burn":if(target.status==Status.NONE&&!Arrays.asList(target.species.types).contains("불꽃"))target.status=Status.BURN;break;case "paralysis":if(target.status==Status.NONE&&!Arrays.asList(target.species.types).contains("전기")&&TypeChart.against("전기",target.species.types)>0)target.status=Status.PARALYSIS;break;}
  if(!target.alive())s.events.add(target.species.name+" 기절");
 }
 public static double value(State s,int side){if(s.finished())return s.sides[side].alive()?1000:s.sides[1-side].alive()?-1000:0;return sideValue(s.sides[side])-sideValue(s.sides[1-side]);}
 private static double sideValue(Side s){double v=0;for(Mon m:s.mons)if(m.alive())v+=35+65.0*m.hp/m.stats[0]-(m.status==Status.NONE?0:8);Mon cur=s.current();if(cur.alive())v+=4*(cur.stages[1]+cur.stages[3]+cur.stages[5]);return v;}
}
