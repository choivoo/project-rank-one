package com.rankone.mobile;
import android.content.Context;import android.graphics.Color;import android.graphics.Typeface;import android.graphics.drawable.GradientDrawable;import android.view.Gravity;import android.widget.*;import com.rankone.core.*;import java.util.*;

final class TacticalPanels {
 static final int BG=0xff101d2e,EDGE=0xff314963,TEXT=0xffedf4fc,MUTED=0xffa3b6ca,BLUE=0xff92c6ff,GREEN=0xff79e2b7,AMBER=0xffffca81;
 static int dp(Context c,int n){return AtlasIcons.dp(c,n);}
 static LinearLayout row(Context c){LinearLayout a=new LinearLayout(c);a.setGravity(Gravity.CENTER_VERTICAL);return a;}
 static LinearLayout col(Context c){LinearLayout a=new LinearLayout(c);a.setOrientation(LinearLayout.VERTICAL);return a;}
 static TextView txt(Context c,String s,int size,int color,boolean bold){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(dp(c,1),dp(c,1),dp(c,1),dp(c,1));return t;}
 static GradientDrawable shape(Context c,int fill,int radius){GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(c,radius));g.setColor(fill);g.setStroke(dp(c,1),EDGE);return g;}
 static void weighted(LinearLayout r,android.view.View v){r.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
 static String names(HudSnapshot s,List<String> ids){List<String> out=new ArrayList<>();for(String id:ids){String name=id;for(var m:s.own)if(m.id.equals(id)){name=m.name;break;}for(var m:s.opponent)if(m.id.equals(id)){name=m.name;break;}out.add(name);}return String.join(" · ",out);}
 static String percent(Double n){return n==null?"—":String.format(Locale.ROOT,"%.0f%%",100*Math.max(0,Math.min(1,n)));}
 static void roster(LinearLayout target,HudSnapshot snap,boolean dense){
  Context c=target.getContext();target.removeAllViews();side(target,snap.opponent,snap.forecast,true,dense);side(target,snap.own,snap.forecast,false,dense);
 }
 static void side(LinearLayout target,List<HudSnapshot.Member> members,BattleForecast.Result f,boolean opponent,boolean dense){
  Context c=target.getContext();LinearLayout heading=row(c);weighted(heading,txt(c,opponent?"상대 파티":"내 파티",13,BLUE,true));heading.addView(txt(c,members.size()+"/6 · 선출 확인 "+members.stream().filter(x->x.selected&&!x.visual).count()+"/3",11,MUTED,false));target.addView(heading);
  for(int i=0;i<6;i++){
   HudSnapshot.Member m=i<members.size()?members.get(i):null;LinearLayout tile=col(c);tile.setPadding(dp(c,6),dp(c,3),dp(c,6),dp(c,3));tile.setBackground(shape(c,m!=null&&m.active?0xff224763:BG,8));LinearLayout top=row(c);
   if(m!=null){var sprite=AtlasIcons.pokemon(c.getAssets(),m.formId);if(sprite==null)sprite=AtlasIcons.pokemon(c.getAssets(),m.id);AtlasIcons.addImage(top,sprite,m.name+" 스프라이트",dense?27:34);}
   else top.addView(txt(c,String.format(Locale.ROOT,"%02d",i+1),10,MUTED,false));
   LinearLayout identity=col(c);LinearLayout name=row(c);weighted(name,txt(c,m==null?"미확인":m.name,dense?11:13,m!=null&&m.fainted?MUTED:TEXT,true));if(m!=null&&(m.active||m.fainted||m.selected||m.visual||m.registered))name.addView(txt(c,m.fainted?"기절":m.visual?"외형 추정":m.active?"출전":m.first?"첫 관측":m.registered?"등록 파티":"선출 확인",10,m.fainted?AMBER:GREEN,true));identity.addView(name);
   if(m!=null){LinearLayout kinds=row(c);for(String type:m.types){AtlasIcons.addType(kinds,type,14);kinds.addView(txt(c,type,10,MUTED,false));}
    weighted(top,identity);identity.addView(kinds);
    if(opponent&&(m.selected||f.selection.containsKey(m.id))){LinearLayout pr=col(c);pr.addView(txt(c,m.selected&&!m.visual?"확인":percent(f.selection.get(m.id)),13,m.selected&&!m.visual?GREEN:AMBER,true));pr.addView(txt(c,m.selected&&!m.visual?"실제 출전":"선출 추정",9,MUTED,false));top.addView(pr);}
   }else weighted(top,identity);
   tile.addView(top);
   if(m!=null){LinearLayout health=row(c);FrameLayout bar=new FrameLayout(c);bar.setBackgroundColor(0xff334354);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(c,4),1);bp.rightMargin=dp(c,5);health.addView(bar,bp);health.addView(txt(c,m.hp<0?"HP —":m.hp+"%",10,MUTED,false));tile.addView(health);
    StringJoiner cond=new StringJoiner(" · ");if(m.evidence.status!=null)cond.add(CombatLab.statusLabel(m.evidence.status));int[] stages=m.evidence.ranks();String[] ranks={"","공","방","특공","특방","스피드","명중","회피"};for(int k=1;k<8;k++)if(stages[k]!=0)cond.add(ranks[k]+(stages[k]>0?"+":"")+stages[k]);if(cond.length()>0)tile.addView(txt(c,"관측 · "+cond,10,AMBER,true));
    if(m.hp>=0){android.view.View fill=new android.view.View(c);fill.setBackgroundColor(m.hp<25?0xffef7d86:m.hp<50?AMBER:GREEN);bar.addView(fill,new FrameLayout.LayoutParams(0,-1));bar.post(()->{FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)fill.getLayoutParams();p.width=bar.getWidth()*m.hp/100;fill.setLayoutParams(p);});}
    if(opponent){tile.addView(txt(c,"유형 추정 · "+(dense?m.role.split(" / ")[0]:m.role),10,BLUE,false));TextView item=txt(c,m.itemInfo,10,m.itemInfo.startsWith("도구 확인")?GREEN:AMBER,false);if(dense){item.setMaxLines(1);item.setEllipsize(android.text.TextUtils.TruncateAt.END);}tile.addView(item);
     if(!dense||m.active){tile.addView(txt(c,m.abilityInfo,10,m.abilityInfo.startsWith("특성 확인")?GREEN:MUTED,false));tile.addView(txt(c,"능력치 가정 · "+m.statRange,10,MUTED,false));if(m.damageEvidence>0)tile.addView(txt(c,"피해 관측 "+m.damageEvidence+"건 (보정 가정)",10,MUTED,false));}}
    if(!dense||m.active){for(int j=0;j<m.moves.size();j++){LinearLayout move=row(c);if(j<m.moveTypes.size())AtlasIcons.addType(move,m.moveTypes.get(j),13);move.addView(txt(c,m.moves.get(j)+" · 확인",10,GREEN,false));tile.addView(move);}if(m.moves.isEmpty()&&m.active)tile.addView(txt(c,"확인 기술 없음",10,MUTED,false));
     if(opponent)for(int j=0;j<m.predictedMoves.size();j++){LinearLayout move=row(c);if(j<m.predictedTypes.size())AtlasIcons.addType(move,m.predictedTypes.get(j),13);move.addView(txt(c,m.predictedMoves.get(j)+" · 후보",10,MUTED,false));tile.addView(move);}
    }
   }
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(c,3);target.addView(tile,p);
  }
 }
 /** Compact overlay: current simulation outlook and two most likely opponent choices.
  * Values are from the live forecast, not prefilled. */
 static void miniForecast(LinearLayout target,HudSnapshot snap){
  Context c=target.getContext();target.removeAllViews();BattleForecast.Result f=snap.forecast;
  LinearLayout summary=row(c);weighted(summary,txt(c,"모의 예상 승률",11,BLUE,true));summary.addView(txt(c,f.winText(),19,f.hasWinEstimate()&&f.win()>=50?GREEN:AMBER,true));target.addView(summary);
  if(f.samples()>0){target.addView(txt(c,"완료 "+f.resolved()+" / "+f.samples()+"회 · 상대 정보 추정",10,MUTED,false));target.addView(txt(c,f.notice,9,MUTED,false));}else target.addView(txt(c,f.notice,10,MUTED,false));
  if(!f.recommendation.isEmpty()){LinearLayout pick=row(c);pick.addView(txt(c,"내 선출",10,BLUE,true));for(String id:f.recommendation)AtlasIcons.addImage(pick,AtlasIcons.pokemon(c.getAssets(),id),names(snap,List.of(id))+" 스프라이트",20);weighted(pick,txt(c,names(snap,f.recommendation),10,TEXT,true));target.addView(pick);}
  if(!f.opposition.isEmpty()){LinearLayout opp=row(c);opp.addView(txt(c,"상대 추정",10,BLUE,true));for(int i=0;i<Math.min(2,f.opposition.size());i++){BattleForecast.Combo combo=f.opposition.get(i);LinearLayout cbox=row(c);for(String id:combo.order)AtlasIcons.addImage(cbox,AtlasIcons.pokemon(c.getAssets(),id),names(snap,List.of(id))+" 스프라이트",17);cbox.addView(txt(c,percent(combo.probability),10,AMBER,true));weighted(opp,cbox);}target.addView(opp);}
 }
 static void forecast(LinearLayout target,HudSnapshot snap){
  Context c=target.getContext();target.removeAllViews();BattleForecast.Result f=snap.forecast;
  target.addView(txt(c,"예상 승률 · 모의 배틀",13,BLUE,true));
  LinearLayout outcome=row(c);weighted(outcome,txt(c,f.winText(),30,f.hasWinEstimate()&&f.win()>=50?GREEN:AMBER,true));
  if(f.samples()>0)outcome.addView(txt(c,f.wins+"승 "+f.losses+"패 "+f.draws+"무\n미해결 "+f.unresolved+" / "+f.samples()+"회",11,MUTED,false));target.addView(outcome);
  if(f.samples()>0)target.addView(txt(c,String.format(Locale.ROOT,"미해결 포함 범위 %.0f~%.0f%% · 완료 결과 기준",f.minWin(),f.maxWin()),10,MUTED,false));
  else target.addView(txt(c,f.notice,11,MUTED,false));
  if(!f.recommendation.isEmpty()){target.addView(txt(c,"내 추천 선출",12,BLUE,true));LinearLayout pick=row(c);for(String id:f.recommendation)AtlasIcons.addImage(pick,AtlasIcons.pokemon(c.getAssets(),id),names(snap,List.of(id))+" 스프라이트",29);weighted(pick,txt(c,names(snap,f.recommendation),11,TEXT,true));target.addView(pick);}
  target.addView(txt(c,"상대 선출 조합 · 모델 추정",12,BLUE,true));
  if(f.opposition.isEmpty())target.addView(txt(c,"조합 추정 대기",11,MUTED,false));else {
   for(int i=0;i<Math.min(5,f.opposition.size());i++){BattleForecast.Combo combo=f.opposition.get(i);LinearLayout line=row(c);for(String id:combo.order)AtlasIcons.addImage(line,AtlasIcons.pokemon(c.getAssets(),id),names(snap,List.of(id))+" 스프라이트",24);weighted(line,txt(c,names(snap,combo.order),10,TEXT,false));line.addView(txt(c,percent(combo.probability),12,AMBER,true));target.addView(line);}
   if(!f.lead.isEmpty()){List<Map.Entry<String,Double>> ranked=new ArrayList<>(f.lead.entrySet());ranked.sort(Map.Entry.<String,Double>comparingByValue().reversed());if(!ranked.isEmpty())target.addView(txt(c,"상대 예상 선봉 "+names(snap,List.of(ranked.get(0).getKey()))+" "+percent(ranked.get(0).getValue()),11,MUTED,false));}
  }
  target.addView(txt(c,f.notice,10,MUTED,false));
 }
}

