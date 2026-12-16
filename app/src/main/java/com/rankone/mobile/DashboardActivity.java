package com.rankone.mobile;
import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.rankone.core.*;
import java.util.*;
/** Original responsive Korean companion interface; preview is display-only. */
public final class DashboardActivity extends Activity {
 private static final int BG=0xff0c1524,CARD=0xff182538,EDGE=0xff2b3c52,TEXT=0xffedf4fc,MUTED=0xff9fb1c5,BLUE=0xff8cbaff,GREEN=0xff77dfb4,AMBER=0xffffc376;
 private final Handler handler=new Handler(Looper.getMainLooper());private TextView state,recommend,reason,help,stage;private LinearLayout team,forecastPanel,candidatePanel;private List<AutoPreviewScanner.SlotChoices> lastChoices=List.of();private Dex candidateDex;private boolean detailExpanded;private boolean demoMode;private HudSnapshot demoSnapshot;private final java.util.concurrent.ExecutorService demoWorker=java.util.concurrent.Executors.newSingleThreadExecutor();private ImageView preview;private Button analysisButton;private HudSnapshot rendered;private Bitmap shown;private String renderedStatus="";private Intent pendingGame;private boolean integratedPermission;private boolean launchRequested;
 private void setText(TextView view,String value){if(view!=null&&!value.contentEquals(view.getText()))view.setText(value);}
 private final Runnable refresh=new Runnable(){public void run(){
  if(state!=null){boolean sharing=CaptureService.sharing,analysing=CaptureService.analysing;
   setText(state,demoMode?"● 오프라인 예시 · 실제 게임 아님":sharing?(analysing?"● 전술 분석 중":"● 화면 공유 중 · 분석 대기"):"○ 화면 공유 대기");
   setText(analysisButton,analysing?"분석 정지":"게임 + 분석 시작");
   String status=demoMode?"오프라인 예시\n예시 파티로 실제 모의 계산을 수행합니다.":CaptureService.status==null?"분석 대기":CaptureService.status;
   if(!status.equals(renderedStatus)){renderedStatus=status;int at=status.indexOf('\n');setText(recommend,at<0?status:status.substring(0,at));setText(reason,at<0?"":status.substring(at+1));recommend.setTextColor(status.startsWith("추천")?GREEN:status.startsWith("판단 보류")?AMBER:TEXT);}
   HudSnapshot snap=demoMode&&demoSnapshot!=null?demoSnapshot:CaptureService.snapshot;if(rendered!=snap){rendered=snap;setText(stage,snap.phase);renderTeams(snap);TacticalPanels.forecast(forecastPanel,snap);}
   List<AutoPreviewScanner.SlotChoices> choices=demoMode?List.of():CaptureService.slotChoices;
   if(!choices.equals(lastChoices)){lastChoices=choices;renderCandidates(choices);}
   Bitmap frame=CaptureService.previewFrame;if(frame!=shown){shown=frame;if(frame!=null)preview.setImageBitmap(frame);else preview.setImageDrawable(null);}
   long frameAge=CaptureService.previewFrameAt==0?Long.MAX_VALUE:SystemClock.elapsedRealtime()-CaptureService.previewFrameAt;
   String previewInfo=frame==null?CaptureService.previewNotice:frameAge<=1500?"실시간 캡처 · 실제 게임 창에서 직접 조작":"마지막 게임 화면 · "+Math.min(999,frameAge/1000)+"초 전";
   setText(help,demoMode?"오프라인 예시: 실제 게임 화면은 표시하지 않습니다.":sharing?previewInfo+"\n"+CaptureService.diagnostic:"게임 + 분석 시작 · 챔피언스 앱 화면 공유");
  }handler.postDelayed(this,220);
 }};
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),EDGE);return d;}
 GradientDrawable flat(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 TextView text(String s,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(dp(2),dp(2),dp(2),dp(2));return t;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 LinearLayout card(String title){LinearLayout l=col();l.setPadding(dp(12),dp(10),dp(12),dp(10));l.setBackground(shape(CARD,13));l.addView(text(title,14,BLUE,true));return l;}
 Button action(String title,Runnable r){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setTextColor(TEXT);b.setTextSize(12);b.setPadding(dp(12),dp(5),dp(12),dp(5));b.setBackground(shape(0xff244565,9));b.setOnClickListener(v->r.run());return b;}
 void addButton(LinearLayout row,Button b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(43));p.rightMargin=dp(7);row.addView(b,p);}
 private void renderTeams(HudSnapshot snap){if(team!=null)TacticalPanels.roster(team,snap,getResources().getConfiguration().screenWidthDp<420||isInMultiWindowMode());}
 private void renderCandidates(List<AutoPreviewScanner.SlotChoices> choices){
  if(candidatePanel==null)return;candidatePanel.removeAllViews();
  if(!CaptureService.analysing&&choices.isEmpty()){candidatePanel.setVisibility(View.GONE);return;}
  candidatePanel.setVisibility(View.VISIBLE);
  LinearLayout header=row();header.addView(text("상대 외형 후보 · 6슬롯",12,BLUE,true),new LinearLayout.LayoutParams(0,-2,1));header.addView(action("보정",this::correctOpponent));candidatePanel.addView(header);
  try{if(candidateDex==null)candidateDex=CatalogLoader.load(getAssets());}catch(Exception ignored){return;}
  // Fixed 2×3 grid instead of a horizontally rebuilding scroll container.
  for(int r=0;r<3;r++){LinearLayout slots=row();slots.setGravity(Gravity.TOP);
   for(int c=0;c<2;c++){int index=r*2+c;AutoPreviewScanner.SlotChoices v=index<choices.size()?choices.get(index):new AutoPreviewScanner.SlotChoices(index,null,List.of());
    LinearLayout tile=col();tile.setPadding(dp(5),dp(4),dp(5),dp(4));tile.setBackground(shape(CARD,7));
    tile.addView(text((index+1)+"번 · "+(v.confirmed()!=null?"외형 추정":v.ids().isEmpty()?"미확인":"후보"),10,v.confirmed()!=null?GREEN:AMBER,true));
    String id=v.confirmed()!=null?v.confirmed():v.ids().isEmpty()?null:v.ids().get(0);Dex.Species sp=id==null?null:candidateDex.species.get(id);
    if(sp!=null){LinearLayout info=row();AtlasIcons.addImage(info,AtlasIcons.pokemon(getAssets(),id),sp.name,24);TextView label=text(sp.name+(v.confirmed()==null?"?":""),10,TEXT,true);label.setMaxLines(2);info.addView(label,new LinearLayout.LayoutParams(0,-2,1));tile.addView(info);}else tile.addView(text("미확인",11,MUTED,false));
    tile.setOnClickListener(x->correctOpponent());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(c==0?4:0);lp.bottomMargin=dp(3);slots.addView(tile,lp);
   }candidatePanel.addView(slots,new LinearLayout.LayoutParams(-1,-2));
  }
  candidatePanel.addView(text("외형은 추정입니다 · 실제 파티를 확인하여 보정",10,MUTED,false));
 }
 private void example(){
  if(demoMode){demoMode=false;demoSnapshot=null;rendered=null;return;}
  if(CaptureService.sharing){Toast.makeText(this,"화면 공유 종료 후 예시를 열 수 있습니다.",Toast.LENGTH_SHORT).show();return;}
  demoMode=true;demoSnapshot=HudSnapshot.empty();rendered=null;
  demoWorker.execute(()->{try{Dex d=CatalogLoader.load(getAssets());BattleTracker t=new BattleTracker(d);t.phase=Observation.Phase.PREVIEW;
   t.own.party.addAll(List.of("445","730","1000","778","983","373"));t.opp.party.addAll(List.of("6","130","94","248","149","479"));
   HudSnapshot pending=HudSnapshot.from(t);handler.post(()->{if(demoMode){demoSnapshot=pending;rendered=null;}});
   var f=BattleForecast.estimate(d,new BattleForecast.Input(t,Map.of()),96,2200);
   handler.post(()->{if(demoMode){demoSnapshot=pending.withForecast(f);rendered=null;}});
  }catch(Exception e){handler.post(()->{demoMode=false;Toast.makeText(this,"예시 분석 실패",Toast.LENGTH_SHORT).show();});}});
 }
 @Override protected void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);if(b!=null){pendingGame=b.getParcelable("pendingGame");integratedPermission=b.getBoolean("integratedPermission");launchRequested=b.getBoolean("launchRequested");}render();if(b==null&&getIntent().getBooleanExtra("integrated",false))handler.post(this::beginIntegrated);}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);render();notifyHud();}
 private HudPlacement.Pane adjacentPane(){if(!isInMultiWindowMode()||Build.VERSION.SDK_INT<30)return new HudPlacement.Pane(HudPlacement.NONE,0,0,0);try{var m=getWindowManager();var b=m.getCurrentWindowMetrics().getBounds();var all=m.getMaximumWindowMetrics().getBounds();return HudPlacement.adjacent(all.width(),all.height(),b.left-all.left,b.top-all.top,b.right-all.left,b.bottom-all.top);}catch(Exception e){return new HudPlacement.Pane(HudPlacement.NONE,0,0,0);}}
 private Intent hudIntent(Intent i){var p=adjacentPane();if(Build.VERSION.SDK_INT>=30){var screen=getWindowManager().getMaximumWindowMetrics().getBounds();i.putExtra("screenW",screen.width()).putExtra("screenH",screen.height());}return i.putExtra("split",isInMultiWindowMode()).putExtra("preview",true).putExtra("gamePaneSide",p.side()).putExtra("gamePaneWidth",p.width()).putExtra("gamePaneHeight",p.height()).putExtra("gamePaneBottom",p.bottomInset());}
 private void notifyHud(){if(CaptureService.sharing)startService(hudIntent(new Intent(this,CaptureService.class).setAction("hud")));}
 @Override protected void onStart(){super.onStart();CaptureService.dashboardVisible=true;notifyHud();handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onStop(){CaptureService.dashboardVisible=false;shown=null;if(preview!=null)preview.setImageDrawable(null);notifyHud();handler.removeCallbacks(refresh);super.onStop();}
 @Override public void onMultiWindowModeChanged(boolean multi,Configuration config){super.onMultiWindowModeChanged(multi,config);render();notifyHud();}
 private void launchAdjacent(){GameLauncher.choose(this,this::openGame);}
 // This requests an actual Android game window, not a touch-injected video.
 // The operating system may decline the requested bounds.
 private void launchGameWindow(){GameLauncher.choose(this,this::openPlayableGame);}
 private void openPlayableGame(Intent game){
  if(isInMultiWindowMode()||preview==null||!getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)){openGame(game);return;}
  int[] location=new int[2];preview.getLocationOnScreen(location);
  int w=preview.getWidth(),h=preview.getHeight();
  if(w<dp(160)||h<dp(120)){openGame(game);return;}
  android.graphics.Rect bounds=new android.graphics.Rect(location[0],location[1],location[0]+w,location[1]+h);
  try{
   Intent popup=new Intent(game);popup.setFlags((game.getFlags()&~Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)|Intent.FLAG_ACTIVITY_NEW_TASK);
   android.app.ActivityOptions options=android.app.ActivityOptions.makeBasic().setLaunchBounds(bounds);
   startActivity(popup,options.toBundle());launchRequested=true;
   Toast.makeText(this,"실제 게임 창 실행 · 창 배치는 기기 지원에 따름",Toast.LENGTH_SHORT).show();
  }catch(Exception e){openGame(game);}
 }
 private void openGame(Intent game){
  try{startActivity(game);launchRequested=true;Toast.makeText(this,"챔피언스 실행 · 분할 배치는 Android에서 적용",Toast.LENGTH_SHORT).show();
   handler.postDelayed(()->{if(!isFinishing()&&CaptureService.sharing)notifyHud();},700);
  }catch(Exception ex){Toast.makeText(this,"게임 실행 실패 · 최근 앱에서 게임과 RANK ONE을 분할하세요",Toast.LENGTH_LONG).show();}
 }
 private void beginIntegrated(){
  if(pendingGame!=null)return;
  demoMode=false;demoSnapshot=null;
  GameLauncher.choose(this,game->{
   pendingGame=game;integratedPermission=true;
   if(!android.provider.Settings.canDrawOverlays(this)){
    new AlertDialog.Builder(this).setTitle("추천 HUD 권한").setMessage("게임 위 하단 추천창을 표시하려면 다른 앱 위 표시를 허용하세요. 허용하지 않아도 분할 대시보드는 사용할 수 있습니다.")
    .setPositiveButton("HUD 설정",(d,w)->{try{startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())),303);}catch(Exception ex){requestIntegratedCapture();}})
    .setNegativeButton("분할 화면만 사용",(d,w)->requestIntegratedCapture()).setOnCancelListener(d->{pendingGame=null;integratedPermission=false;}).show();
   }else requestIntegratedCapture();
  });
 }
 private void requestIntegratedCapture(){
  if(!integratedPermission||pendingGame==null)return;
  if(CaptureService.sharing){startService(hudIntent(new Intent(this,CaptureService.class).setAction("auto-start")));Intent game=pendingGame;pendingGame=null;integratedPermission=false;openPlayableGame(game);return;}
  Toast.makeText(this,"화면 공유에서 ‘앱 한 개’ → 포켓몬 챔피언스를 선택하세요. 전체 화면은 대시보드가 캡처될 수 있습니다.",Toast.LENGTH_LONG).show();
  try{startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),302);}catch(Exception e){pendingGame=null;integratedPermission=false;Toast.makeText(this,"화면 공유 요청 실패",Toast.LENGTH_SHORT).show();}
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putParcelable("pendingGame",pendingGame);b.putBoolean("integratedPermission",integratedPermission);b.putBoolean("launchRequested",launchRequested);}
 private void correctOpponent(){
  if(!CaptureService.analysing){Toast.makeText(this,"화면 공유와 분석을 먼저 시작하세요.",Toast.LENGTH_SHORT).show();return;}
  try{
   Dex d=CatalogLoader.load(getAssets());LinearLayout fields=col();fields.setPadding(dp(10),dp(6),dp(10),dp(6));
   List<String> names=d.battleList().stream().map(sp->sp.name).distinct().sorted().toList();
   List<AutoPreviewScanner.SlotChoices> suggestions=CaptureService.slotChoices;Set<String> placed=new HashSet<>();List<AutoCompleteTextView> inputs=new ArrayList<>();
   for(int slot=0;slot<6;slot++){
    fields.addView(text("상대 슬롯 "+(slot+1),12,BLUE,true));AutoCompleteTextView entry=new AutoCompleteTextView(this);entry.setThreshold(1);entry.setSingleLine(true);entry.setHint("이름 검색 또는 아래 후보 선택");
    entry.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_dropdown_item_1line,names));inputs.add(entry);fields.addView(entry);
    String known=slot< suggestions.size()?suggestions.get(slot).confirmed():null;if(known!=null&&d.species.containsKey(known)&&CaptureService.snapshot.opponent.stream().anyMatch(m->m.formId.equals(known)&&!m.visual)){entry.setText(d.species.get(known).name);placed.add(d.baseId(d.species.get(known)));}
    if(slot<suggestions.size()){
     LinearLayout candidates=row();for(String id:suggestions.get(slot).ids()){Dex.Species sp=d.species.get(id);if(sp==null)continue;LinearLayout cp=col();AtlasIcons.addImage(cp,AtlasIcons.pokemon(getAssets(),id),sp.name,29);cp.addView(text(sp.name+"?",10,AMBER,false));cp.setPadding(dp(5),dp(3),dp(5),dp(3));cp.setBackground(shape(CARD,7));cp.setOnClickListener(v->entry.setText(sp.name));candidates.addView(cp);}fields.addView(candidates);
    }
   }
   for(var known:CaptureService.snapshot.opponent)if(!known.visual&&!placed.contains(known.id)){for(var e:inputs)if(e.getText().toString().isBlank()){e.setText(known.name);placed.add(known.id);break;}}
   ScrollView sc=new ScrollView(this);sc.addView(fields);AlertDialog dlg=new AlertDialog.Builder(this).setTitle("상대 파티 슬롯 보정").setMessage("이미지 후보는 미확정입니다. 실제 화면을 보고 확인한 슬롯만 입력하거나 선택하세요.").setView(sc).setNegativeButton("취소",null).setPositiveButton("적용",null).create();
   dlg.setOnShowListener(q->dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{ArrayList<String> ids=new ArrayList<>();Set<String> families=new HashSet<>();for(var e:inputs){String name=e.getText().toString().trim();if(name.isEmpty())continue;Dex.Species sp=d.exact(name);if(sp==null||!families.add(d.baseId(sp))){Toast.makeText(this,"이름 또는 중복 슬롯을 확인하세요.",Toast.LENGTH_LONG).show();return;}ids.add(sp.id);}if(ids.isEmpty())return;startService(new Intent(this,CaptureService.class).setAction("manual-opponent").putStringArrayListExtra("ids",ids));dlg.dismiss();}));dlg.show();
  }catch(Exception ex){Toast.makeText(this,"데이터를 불러올 수 없습니다.",Toast.LENGTH_SHORT).show();}
 }
 private void render(){
  boolean split=isInMultiWindowMode();boolean wide=getResources().getConfiguration().screenWidthDp>=600;boolean sticky=getResources().getConfiguration().screenHeightDp>=420;rendered=null;shown=null;renderedStatus="";
  LinearLayout root=col();root.setBackgroundColor(BG);root.setPadding(dp(12),dp(8),dp(12),dp(8));
  if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());root.setPadding(dp(12)+bars.left,dp(8)+bars.top,dp(12)+bars.right,dp(8)+bars.bottom);return i;});
  LinearLayout top=row();LinearLayout heading=col();heading.addView(text("RANK ONE",23,TEXT,true));heading.addView(text("실시간 싱글 전술 대시보드",11,BLUE,false));top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));top.addView(action("홈",this::finish));root.addView(top);
  LinearLayout health=row();state=text("○ 화면 공유 대기",12,GREEN,true);health.addView(state,new LinearLayout.LayoutParams(0,-2,1));stage=text("인식 대기",11,MUTED,false);health.addView(stage);root.addView(health);
  HorizontalScrollView actionsScroll=new HorizontalScrollView(this);actionsScroll.setHorizontalScrollBarEnabled(false);LinearLayout controls=row();
  analysisButton=action("게임 + 분석 시작",()->{if(CaptureService.analysing)startService(new Intent(this,CaptureService.class).setAction("auto"));else beginIntegrated();});addButton(controls,analysisButton);addButton(controls,action("화면 공유만",()->{demoMode=false;demoSnapshot=null;if(CaptureService.sharing){Toast.makeText(this,"현재 공유가 진행 중입니다",Toast.LENGTH_SHORT).show();return;}startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),301);}));
  addButton(controls,action("게임과 분할",this::launchAdjacent));addButton(controls,action("HUD 권한",()->startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())))));addButton(controls,action("상대 보정",this::correctOpponent));addButton(controls,action("위력 · 스피드",()->CombatLabDialog.show(this)));addButton(controls,action("인식 재탐색",()->{if(CaptureService.sharing)startService(hudIntent(new Intent(this,CaptureService.class).setAction("rescan")));}));addButton(controls,action("공유 종료",()->stopService(new Intent(this,CaptureService.class))));addButton(controls,action("오프라인 예시",this::example));actionsScroll.addView(controls);root.addView(actionsScroll);
  ScrollView scroll=new ScrollView(this);LinearLayout content=col();
  LinearLayout view=card("게임 화면 · 실시간 캡처");preview=new ImageView(this);preview.setBackgroundColor(0xff080f19);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
  int h=wide?Math.max(154,Math.min(288,Math.round(getResources().getConfiguration().screenHeightDp*.44f))):210;
  view.addView(preview,new LinearLayout.LayoutParams(-1,dp(h)));help=text("게임 화면 공유를 시작하세요.",11,MUTED,false);view.addView(help);view.addView(action("실제 게임 창 열기",this::launchGameWindow));preview.setOnClickListener(v->launchGameWindow());preview.setContentDescription("게임 캡처 미리보기 · 누르면 실제 게임 창을 엽니다");
  LinearLayout roster=card("상대 / 내 파티 · 확인 정보");candidatePanel=col();roster.addView(candidatePanel);team=col();ScrollView rosterScroll=new ScrollView(this);rosterScroll.addView(team);roster.addView(rosterScroll,new LinearLayout.LayoutParams(-1,wide?dp(h+18):-2));
  forecastPanel=col();LinearLayout forecasts=card("전술 예측");forecasts.addView(forecastPanel);
  LinearLayout command=card("추천 행동 · 직접 클릭");recommend=text("분석 대기",20,GREEN,true);reason=text("게임 + 분석 시작 → 화면 공유 승인",13,MUTED,false);command.addView(recommend);command.addView(reason);
  if(split||!wide){reason.setMaxLines(detailExpanded?Integer.MAX_VALUE:3);reason.setEllipsize(detailExpanded?null:android.text.TextUtils.TruncateAt.END);reason.setOnClickListener(v->{detailExpanded=!detailExpanded;reason.setMaxLines(detailExpanded?Integer.MAX_VALUE:3);reason.setEllipsize(detailExpanded?null:android.text.TextUtils.TruncateAt.END);});}
  LinearLayout commandActions=row();commandActions.addView(action("위력 · 스피드",()->CombatLabDialog.show(this)),new LinearLayout.LayoutParams(0,dp(40),1));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(40),1);cp.leftMargin=dp(5);commandActions.addView(action("상대 보정",this::correctOpponent),cp);command.addView(commandActions);
  if(split){if(sticky)root.addView(command);else content.addView(command);if(wide){LinearLayout columns=row();columns.setGravity(Gravity.TOP);columns.addView(forecasts,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams rr=new LinearLayout.LayoutParams(0,-2,1.4f);rr.leftMargin=dp(7);columns.addView(roster,rr);content.addView(columns);}else{content.addView(roster);content.addView(forecasts);}rosterScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));content.addView(view);content.addView(text("분할 화면 · 공유 대상은 포켓몬 챔피언스 앱만 선택하세요.",11,MUTED,false));}
  else if(wide){LinearLayout upper=row();upper.setGravity(Gravity.TOP);LinearLayout left=col();left.addView(view);LinearLayout bottom=row();bottom.setGravity(Gravity.TOP);bottom.addView(forecasts,new LinearLayout.LayoutParams(0,-2,1.1f));LinearLayout.LayoutParams cmd=new LinearLayout.LayoutParams(0,-2,1);cmd.leftMargin=dp(7);bottom.addView(command,cmd);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);bp.topMargin=dp(8);left.addView(bottom,bp);upper.addView(left,new LinearLayout.LayoutParams(0,-2,2.2f));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-2,1.2f);rp.leftMargin=dp(8);upper.addView(roster,rp);content.addView(upper);rosterScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(Math.max(250,getResources().getConfiguration().screenHeightDp-115))));}
  else{if(sticky)root.addView(command);else content.addView(command);content.addView(view);content.addView(forecasts);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(8);content.addView(roster,rp);}
  content.addView(text("미리보기는 영상 전용 · 실제 게임 창에서 직접 조작",11,MUTED,false));
  scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
  renderTeams(CaptureService.snapshot);TacticalPanels.forecast(forecastPanel,CaptureService.snapshot);lastChoices=demoMode?List.of():CaptureService.slotChoices;renderCandidates(lastChoices);
 }
 @Override protected void onDestroy(){demoWorker.shutdownNow();handler.removeCallbacks(refresh);super.onDestroy();}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==303){requestIntegratedCapture();return;}
  if(req==302){Intent game=pendingGame;pendingGame=null;integratedPermission=false;if(result!=RESULT_OK||data==null){Toast.makeText(this,"화면 공유 취소 · 분석을 시작하지 않았습니다.",Toast.LENGTH_SHORT).show();return;}if(game==null)return;startForegroundService(hudIntent(new Intent(this,CaptureService.class).putExtra("code",result).putExtra("token",data).putExtra("autoStart",true)));openPlayableGame(game);return;}
  if(req==301&&result==RESULT_OK&&data!=null){startForegroundService(hudIntent(new Intent(this,CaptureService.class).putExtra("code",result).putExtra("token",data)));}}
}

