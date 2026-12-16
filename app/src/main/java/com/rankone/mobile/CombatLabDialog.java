package com.rankone.mobile;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.rankone.core.*;
import java.util.*;
import java.util.concurrent.*;

/** Mobile-native workbench. The live data is read-only and edited hypotheses
 * stay inside the workbench. The real game is always controlled by the player. */
final class CombatLabDialog {
 private final Activity host;private final Dex dex;private final Dialog dialog;
 private final android.content.SharedPreferences prefs;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final Map<String,LiveAdvisor.OwnSet> saved=new LinkedHashMap<>();
 private final Map<String,CombatLab.Setup> overrides=new HashMap<>();
 private final List<CombatLab.Slot> manualOwn=new ArrayList<>(),manualFoe=new ArrayList<>();
 private List<CombatLab.Slot> own=List.of(),foe=List.of();
 private String selectedOwn="",selectedFoe="",signature="",tab="대면 위력";
 private boolean follow=true,closed;private int revision;private boolean busy;
 private LinearLayout content,picks;private TextView state;private ScrollView scroll;
 private List<CombatLab.Model> modelsOwn=List.of(),modelsFoe=List.of();private CombatLab.Pair[][] pairs=new CombatLab.Pair[0][0];
 private static final int BG=0xff0b1525,CARD=0xff182838,INK=0xffedf4fc,MUTED=0xffacbacd,GREEN=0xff79e2b7,RED=0xffff9b9b,BLUE=0xff9ec9ff,AMBER=0xffffc888;
 static void show(Activity a){try{new CombatLabDialog(a).open();}catch(Exception e){Toast.makeText(a,"위력 분석을 열 수 없습니다: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
 private CombatLabDialog(Activity a)throws Exception{host=a;dex=CatalogLoader.load(a.getAssets());prefs=a.getSharedPreferences("rankone",0);dialog=new Dialog(a);loadOwn();}
 private int dp(int n){return TacticalPanels.dp(host,n);}
 private LinearLayout col(){return TacticalPanels.col(host);}
 private LinearLayout row(){return TacticalPanels.row(host);}
 private TextView text(String s,int size,int color,boolean b){return TacticalPanels.txt(host,s,size,color,b);}
 private Button btn(String title,Runnable action){Button b=new Button(host);b.setAllCaps(false);b.setText(title);b.setTextSize(12);b.setTextColor(INK);b.setBackground(TacticalPanels.shape(host,0xff263e54,7));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(9),dp(6),dp(9),dp(6));b.setOnClickListener(v->action.run());return b;}
 private void addButton(LinearLayout r,String title,Runnable action){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(40));p.rightMargin=dp(5);r.addView(btn(title,action),p);}
 private LinearLayout card(String name){LinearLayout l=col();l.setPadding(dp(10),dp(8),dp(10),dp(8));l.setBackground(TacticalPanels.shape(host,CARD,10));l.addView(text(name,14,BLUE,true));return l;}
 private void addCard(LinearLayout l){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);content.addView(l,p);}
 private void loadOwn(){
  for(int i=0;i<6;i++){Dex.Species sp=dex.species.get(prefs.getString("own"+i,""));if(sp==null)continue;
   int[] stats=null;try{int[] a=Arrays.stream(prefs.getString("stats"+i,"").split(",")).map(String::trim).mapToInt(Integer::parseInt).toArray();if(a.length==6&&Arrays.stream(a).allMatch(x->x>0&&x<=999))stats=a;}catch(Exception ignored){}
   List<String> moves=Arrays.stream(prefs.getString("moves"+i,"").split(",")).map(String::trim).filter(x->!x.isBlank()).toList();
   LiveAdvisor.OwnSet set=new LiveAdvisor.OwnSet(stats,prefs.getString("ability"+i,""),prefs.getString("item"+i,""),moves,prefs.getString("mega"+i,""));
   saved.put(dex.baseId(sp),set);manualOwn.add(CombatLab.Slot.manual(sp,true,set));
  }
  for(int i=0;i<6;i++){Dex.Species sp=dex.species.get(prefs.getString("opp"+i,""));if(sp!=null)manualFoe.add(CombatLab.Slot.manual(sp,false,null));}
 }
 private void open(){
  dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout root=col();root.setPadding(dp(10),dp(8),dp(10),dp(8));root.setBackgroundColor(BG);
  LinearLayout head=row();LinearLayout titles=col();titles.addView(text("전술 분석실",22,INK,true));state=text("데이터 준비",11,MUTED,false);titles.addView(state);head.addView(titles,new LinearLayout.LayoutParams(0,-2,1));addButton(head,"닫기",dialog::dismiss);root.addView(head);
  HorizontalScrollView actions=new HorizontalScrollView(host);actions.setHorizontalScrollBarEnabled(false);LinearLayout buttons=row();
  for(String t:List.of("대면 위력","6×6 비교","스피드"))addButton(buttons,t,()->{tab=t;render();});
  addButton(buttons,"현재 대면",()->{follow=true;selectedOwn="";selectedFoe="";tick(true);});
  addButton(buttons,"내 후보 추가",()->chooseSpecies(true));addButton(buttons,"상대 후보 추가",()->chooseSpecies(false));
  addButton(buttons,"가정 초기화",()->{overrides.clear();tick(true);});actions.addView(buttons);root.addView(actions);
  picks=col();root.addView(picks);scroll=new ScrollView(host);content=col();scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  dialog.setContentView(root);dialog.setOnDismissListener(v->{closed=true;ui.removeCallbacksAndMessages(null);worker.shutdownNow();});dialog.show();if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setLayout(-1,-1);}tick(true);ui.postDelayed(refresh,500);
 }
 private final Runnable refresh=new Runnable(){public void run(){if(closed)return;tick(false);ui.postDelayed(this,500);}};
 private String key(CombatLab.Slot s){return (s.own()?"A:":"B:")+s.id();}
 private List<CombatLab.Slot> slots(boolean mine,HudSnapshot snap,boolean live){
  List<CombatLab.Slot> list=new ArrayList<>();Set<String> ids=new HashSet<>();
  if(live)for(var m:mine?snap.own:snap.opponent){list.add(CombatLab.Slot.observed(m,mine,mine?saved.get(m.id):null));ids.add(m.id);}
  if(!live||mine)for(var m:mine?manualOwn:manualFoe){if(list.size()>=6)break;if(ids.add(m.id()))list.add(m);}
  if(live&&!mine)for(var m:manualFoe)if(m.evidence().moves.isEmpty()&&addedLive.contains(m.id())&&list.size()<6&&ids.add(m.id()))list.add(m);
  return List.copyOf(list);
 }
 private final Set<String> addedLive=new HashSet<>();
 private void tick(boolean force){
  if(closed)return;HudSnapshot snap=CaptureService.snapshot;boolean live=CaptureService.sharing||CaptureService.analysing;
  List<CombatLab.Slot> a=slots(true,snap,live),b=slots(false,snap,live);
  StringBuilder k=new StringBuilder(live?"live:":"offline:");for(var list:List.of(a,b))for(var s:list)k.append(key(s)).append(s.form()).append(s.hp()).append(s.active()).append(s.fainted()).append(s.evidence()).append(';');
  if(follow){for(var s:a)if(s.active())selectedOwn=s.id();for(var s:b)if(s.active())selectedFoe=s.id();}
  if(a.stream().noneMatch(s->s.id().equals(selectedOwn)))selectedOwn=a.isEmpty()?"":a.get(0).id();
  if(b.stream().noneMatch(s->s.id().equals(selectedFoe)))selectedFoe=b.isEmpty()?"":b.get(0).id();
  k.append(selectedOwn).append(selectedFoe);
  if(!force&&k.toString().equals(signature))return;if(busy&&!force)return;signature=k.toString();own=a;foe=b;
  state.setText((live?"실시간 관측 + 가정":"오프라인 시나리오")+" · 내 "+a.size()+"/6 · 상대 "+b.size()+"/6");renderPicks();
  if(a.isEmpty()||b.isEmpty()){revision++;busy=false;modelsOwn=List.of();modelsFoe=List.of();pairs=new CombatLab.Pair[0][0];render();return;}
  busy=true;int token=++revision;modelsOwn=List.of();modelsFoe=List.of();pairs=new CombatLab.Pair[0][0];render();Map<String,CombatLab.Setup> edits=Map.copyOf(overrides);
  worker.execute(()->{try{
   List<CombatLab.Model> am=new ArrayList<>(),bm=new ArrayList<>();for(var s:a)am.add(CombatLab.model(dex,s,edits.get(key(s)),saved));for(var s:b)bm.add(CombatLab.model(dex,s,edits.get(key(s)),saved));
   CombatLab.Pair[][] result=new CombatLab.Pair[am.size()][bm.size()];for(int i=0;i<am.size();i++)for(int j=0;j<bm.size();j++)result[i][j]=CombatLab.pair(am.get(i),bm.get(j));
   ui.post(()->{if(closed||token!=revision)return;busy=false;modelsOwn=List.copyOf(am);modelsFoe=List.copyOf(bm);pairs=result;render();});
  }catch(Exception e){ui.post(()->{if(!closed&&token==revision){busy=false;state.setText("계산 실패 · "+e.getClass().getSimpleName());}});}});
 }
 private void renderPicks(){picks.removeAllViews();pickRow(own,true);pickRow(foe,false);}
 private void pickRow(List<CombatLab.Slot> slots,boolean mine){
  HorizontalScrollView h=new HorizontalScrollView(host);h.setHorizontalScrollBarEnabled(false);LinearLayout r=row();r.addView(text(mine?"내":"상대",12,BLUE,true));
  for(var s:slots){boolean selected=s.id().equals(mine?selectedOwn:selectedFoe);LinearLayout tile=row();tile.setPadding(dp(5),dp(3),dp(7),dp(3));tile.setBackground(TacticalPanels.shape(host,selected?0xff31618b:CARD,8));AtlasIcons.addImage(tile,AtlasIcons.pokemon(host.getAssets(),s.form()),s.name(),26);tile.addView(text(s.name()+(s.fainted()?" 기절":""),11,INK,true));
   tile.setContentDescription(s.name()+" 선택");tile.setOnClickListener(v->{follow=false;if(mine)selectedOwn=s.id();else selectedFoe=s.id();renderPicks();render();});tile.setOnLongClickListener(v->{edit(s);return true;});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(35));p.rightMargin=dp(4);r.addView(tile,p);}
  if(slots.isEmpty())r.addView(text("미확인",11,MUTED,false));h.addView(r);picks.addView(h);
 }
 private int index(List<CombatLab.Model> a,String id){for(int i=0;i<a.size();i++)if(a.get(i).slot().id().equals(id))return i;return -1;}
 private void render(){
  content.removeAllViews();if(modelsOwn.isEmpty()||modelsFoe.isEmpty()){content.addView(text(busy?"계산 중":"상대 파티 인식 또는 후보 추가가 필요합니다.",14,MUTED,false));return;}
  switch(tab){case "6×6 비교"->matrix();case "스피드"->speeds();default->detail();}
 }
 private void detail(){
  int i=index(modelsOwn,selectedOwn),j=index(modelsFoe,selectedFoe);if(i<0||j<0||i>=pairs.length||j>=pairs[i].length)return;CombatLab.Pair p=pairs[i][j];
  LinearLayout summary=card("현재 비교");LinearLayout r=row();AtlasIcons.addImage(r,AtlasIcons.pokemon(host.getAssets(),p.own().slot().form()),p.own().slot().name(),44);r.addView(text(p.own().slot().name()+"  vs  "+p.foe().slot().name(),15,INK,true),new LinearLayout.LayoutParams(0,-2,1));AtlasIcons.addImage(r,AtlasIcons.pokemon(host.getAssets(),p.foe().slot().form()),p.foe().slot().name(),44);summary.addView(r);summary.addView(text(CombatLab.speedRelation(p.own(),p.foe()),14,GREEN,true));
  summary.addView(text("일반 우선도 기준 · 선제기, 트릭룸 등 별도 판단",10,MUTED,false));for(var m:List.of(p.own(),p.foe())){
   summary.addView(text(m.slot().name()+" · "+m.stats(),11,MUTED,false));summary.addView(text("HP "+(m.assumedHp()?"미확인 → 100% 가정":overrides.containsKey(key(m.slot()))&&overrides.get(key(m.slot())).hp()!=null?overrides.get(key(m.slot())).hp()+"% (가정)":m.slot().hp()+"%")+" · "+(m.hypothetical()?"모델/가정":"등록 수치"),11,AMBER,false));
  }
  LinearLayout edit=row();addButton(edit,"내 조건 수정",()->edit(p.own().slot()));addButton(edit,"상대 조건 수정",()->edit(p.foe().slot()));summary.addView(edit);addCard(summary);
  damageCard("내 기술 → 상대",p.outgoing());damageCard("상대 기술 → 내 포켓몬",p.incoming());
  content.addView(text("조건부 단발 피해량 · 명중 실패, 연속 공격, 미관측 필드, 기합의띠 등은 별도 고려. HP 이상은 기절 보장이 아닙니다.",10,MUTED,false));
 }
 private void damageCard(String name,List<CombatLab.Damage> rows){
  LinearLayout c=card(name);if(rows.isEmpty())c.addView(text("지원 기술 없음",11,MUTED,false));
  for(var m:rows){LinearLayout tile=col();LinearLayout line=row();AtlasIcons.addType(line,m.type(),18);line.addView(text(m.name()+" · "+(m.confirmed()?"등록/관측":"후보"),13,INK,true),new LinearLayout.LayoutParams(0,-2,1));line.addView(text(m.category().equals("X")?"변화":m.minPct()<0?"—":m.minPct()+"~"+m.maxPct()+"%",15,m.maxPct()>=100?GREEN:AMBER,true));tile.addView(line);
   if(m.minPct()>=0&&!m.category().equals("X")){ProgressBar bar=new ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setProgress(Math.min(100,m.maxPct()));bar.setSecondaryProgress(Math.min(100,m.maxPct()));tile.addView(bar,new LinearLayout.LayoutParams(-1,dp(5)));}
   tile.addView(text((m.minHp()>=0&&!m.category().equals("X")?m.minHp()+"~"+m.maxHp()+" HP · ":"")+m.note()+" · 명중 "+(m.accuracy()==0?"조건형":m.accuracy()+"%")+" · 우선도 "+m.priority(),10,MUTED,false));c.addView(tile);android.view.View sep=new android.view.View(host);sep.setBackgroundColor(0xff314963);c.addView(sep,new LinearLayout.LayoutParams(-1,dp(1)));}
  addCard(c);
 }
 private void matrix(){
  LinearLayout c=card("팀별 공격 커버리지");c.addView(text("각 칸: 내 후보 최대 피해율 / 상대 후보 최대 피해율. 모든 기술·가정 중 상한값이며 승률이 아닙니다.",11,MUTED,false));
  HorizontalScrollView h=new HorizontalScrollView(host);LinearLayout grid=col();LinearLayout top=row();top.addView(text("내 ↓ / 상대 →",10,BLUE,true),new LinearLayout.LayoutParams(dp(89),dp(46)));for(var m:modelsFoe){TextView v=text(m.slot().name(),11,INK,true);v.setGravity(Gravity.CENTER);top.addView(v,new LinearLayout.LayoutParams(dp(81),dp(46)));}grid.addView(top);
  for(int i=0;i<modelsOwn.size();i++){LinearLayout r=row();TextView name=text(modelsOwn.get(i).slot().name(),11,INK,true);name.setGravity(Gravity.CENTER_VERTICAL);r.addView(name,new LinearLayout.LayoutParams(dp(89),dp(52)));for(int j=0;j<modelsFoe.size();j++){var p=pairs[i][j];int a=p.maxOut(),b=p.maxIn();TextView t=text((a<0?"—":a+"%")+"\n"+(b<0?"—":b+"%"),12,INK,true);t.setGravity(Gravity.CENTER);t.setBackground(TacticalPanels.shape(host,a<0||b<0?CARD:a>b?0xff204d45:a<b?0xff583a43:0xff2a3c53,5));int x=i,y=j;t.setOnClickListener(v->{follow=false;selectedOwn=modelsOwn.get(x).slot().id();selectedFoe=modelsFoe.get(y).slot().id();tab="대면 위력";renderPicks();render();});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(80),dp(51));lp.rightMargin=dp(1);r.addView(t,lp);}grid.addView(r);}h.addView(grid);c.addView(h);addCard(c);
 }
 private void speeds(){LinearLayout c=card("스피드 후보 비교");List<CombatLab.Model> all=new ArrayList<>(modelsOwn);all.addAll(modelsFoe);for(var m:CombatLab.speedOrder(all)){LinearLayout r=row();AtlasIcons.addImage(r,AtlasIcons.pokemon(host.getAssets(),m.slot().form()),m.slot().name(),30);r.addView(text((m.slot().own()?"내 · ":"상대 · ")+m.slot().name(),13,INK,true),new LinearLayout.LayoutParams(0,-2,1));r.addView(text(m.minSpeed()==m.maxSpeed()?""+m.minSpeed():m.minSpeed()+"~"+m.maxSpeed(),15,m.slot().own()?GREEN:AMBER,true));c.addView(r);}c.addView(text("중간값 순서 · 범위가 겹치면 선공 불확실 · 우선도/트릭룸 별도",10,MUTED,false));addCard(c);}
 private EditText field(LinearLayout l,String title,String val){l.addView(text(title,11,BLUE,true));EditText e=new EditText(host);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setSingleLine(true);e.setText(val);l.addView(e);return e;}
 private void chooseSpecies(boolean mine){LinearLayout l=col();AutoCompleteTextView e=new AutoCompleteTextView(host);e.setHint("포켓몬 한국어/영어 이름");e.setThreshold(1);List<String> names=dex.battleList().stream().map(s->s.name).distinct().sorted().toList();e.setAdapter(new ArrayAdapter<>(host,android.R.layout.simple_dropdown_item_1line,names));l.addView(e);new AlertDialog.Builder(host).setTitle(mine?"내 시나리오 후보 추가":"상대 시나리오 후보 추가").setMessage("실제 인식 결과를 수정하지 않는 연습용 가정입니다.").setView(l).setNegativeButton("취소",null).setPositiveButton("추가",(d,w)->{Dex.Species s=dex.exact(e.getText().toString().trim());if(s==null){Toast.makeText(host,"포켓몬 이름 확인",Toast.LENGTH_SHORT).show();return;}List<CombatLab.Slot> list=mine?manualOwn:manualFoe;if(list.stream().noneMatch(x->x.id().equals(s.id))){if(list.size()>=6)list.remove(list.size()-1);list.add(CombatLab.Slot.manual(s,mine,mine?saved.get(dex.baseId(s)):null));}if(!mine)addedLive.add(s.id);follow=false;if(mine)selectedOwn=s.id;else selectedFoe=s.id;tick(true);}).show();}
 private void edit(CombatLab.Slot s){
  CombatLab.Setup old=overrides.get(key(s));LinearLayout l=col();l.setPadding(dp(12),dp(8),dp(12),dp(8));
  EditText stats=field(l,"실능력치 HP,공,방,특공,특방,스피드 (빈칸: 자동)",old!=null&&old.stats()!=null?join(old.stats()):"");
  EditText hp=field(l,"HP % (빈칸: 관측/가정)",old!=null&&old.hp()!=null?old.hp().toString():"");
  EditText ability=field(l,"특성 한국어/ID (빈칸: 자동)",old!=null&&old.ability()!=null?old.ability():"");
  EditText item=field(l,"도구 한국어/ID (없음 입력 가능)",old!=null&&old.item()!=null?old.item().isEmpty()?"없음":old.item():"");
  l.addView(text("상태이상",11,BLUE,true));Spinner condition=new Spinner(host);List<String> labels=new ArrayList<>();labels.add("관측/자동");for(var st:Battle.Status.values())labels.add(CombatLab.statusLabel(st));condition.setAdapter(new ArrayAdapter<>(host,android.R.layout.simple_spinner_dropdown_item,labels));if(old!=null&&old.status()!=null)condition.setSelection(old.status().ordinal()+1);l.addView(condition);
  EditText ranks=field(l,"랭크 공,방,특공,특방,스피드 (빈칸: 관측)",old!=null&&old.stages()!=null?join(Arrays.copyOfRange(old.stages(),1,6)):"");
  ScrollView sc=new ScrollView(host);sc.addView(l);AlertDialog dlg=new AlertDialog.Builder(host).setTitle(s.name()+" · 계산 가정").setView(sc).setNeutralButton("초기화",(d,w)->{overrides.remove(key(s));tick(true);}).setNegativeButton("취소",null).setPositiveButton("적용",null).create();dlg.setOnShowListener(d->dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{
   int[] st=read(stats.getText().toString(),6),rank=read(ranks.getText().toString(),5),stages=null;if(rank!=null){stages=new int[8];System.arraycopy(rank,0,stages,1,5);}
   String h=hp.getText().toString().trim();Integer hpp=h.isEmpty()?null:Integer.valueOf(h);String ab=ability.getText().toString().trim(),it=item.getText().toString().trim();
   if(!ab.isEmpty()&&!dex.abilities.containsKey(ab)&&!dex.abilities.containsValue(ab))throw new IllegalArgumentException("특성 이름 확인");
   if(!it.isEmpty()&&!it.equals("없음")&&!dex.items.containsKey(it)&&!dex.items.containsValue(it))throw new IllegalArgumentException("도구 이름 확인");
   Battle.Status status=condition.getSelectedItemPosition()==0?null:Battle.Status.values()[condition.getSelectedItemPosition()-1];
   overrides.put(key(s),new CombatLab.Setup(st,ab.isEmpty()?null:ab,it.isEmpty()?null:it.equals("없음")?"":it,hpp,status,stages));dlg.dismiss();tick(true);
  }catch(Exception ex){Toast.makeText(host,"입력 확인: "+ex.getMessage(),Toast.LENGTH_LONG).show();}}));dlg.show();
 }
 private static int[] read(String s,int n){if(s.isBlank())return null;int[] v=Arrays.stream(s.split(",")).map(String::trim).mapToInt(Integer::parseInt).toArray();if(v.length!=n)throw new IllegalArgumentException("수치 "+n+"개 필요");return v;}
 private static String join(int[] v){return Arrays.stream(v).mapToObj(Integer::toString).collect(java.util.stream.Collectors.joining(","));}
}
