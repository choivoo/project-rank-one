package com.rankone.mobile;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions;
import com.rankone.core.*;
import java.util.*;

public class CaptureService extends Service {
 public static volatile String status="화면 인식 정지";
 public static volatile String diagnostic="화면 공유 대기";
 public static volatile String teamInfo="파티 인식 대기";
 public static volatile List<AutoPreviewScanner.SlotChoices> slotChoices=List.of();
 public static volatile HudSnapshot snapshot=HudSnapshot.empty();
 public static volatile Bitmap previewFrame;
 public static volatile long previewFrameAt;
 public static volatile boolean capturedVisible=true;
 public static volatile String previewNotice="챔피언스 앱 화면을 공유하세요.";
 public static volatile boolean sharing,analysing;
 public static volatile boolean dashboardVisible;
 private HandlerThread worker;private Handler handler;private MediaProjection projection;private VirtualDisplay display;private ImageReader reader;private TextRecognizer recognizer;private Dex dex;private Identity identity;private volatile boolean busy,hudBusy;private volatile boolean stopped;private long lastAt;private long lastHash=Long.MIN_VALUE;
 private WindowManager wm;private View overlay,teamOverlay;private TextView overlayTitle,overlayText,teamText;
 private int density,width,height;private volatile int screenW,screenH;private final PreviewViewport viewport=new PreviewViewport();private long framesReceived;private volatile boolean previewCards;private AutoPreviewScanner autoScanner;private long ocrStartedAt,lastTextAt,ocrSerial,lastStatusAt;private String lastAdvice="",lastAdviceKey="";private boolean splitPanel,previewWanted=true;private int gamePaneSide,gamePaneWidth,gamePaneHeight,gamePaneBottom;private LinearLayout overlayForecast;private volatile int lastLineCount;private Map<String,List<VisualIdentity.Fingerprint>> visualRefs=Collections.emptyMap();private VisualIdentity.Region ownRegion,enemyRegion;private BattleTracker tracker;private LiveAdvisor advisor;private volatile boolean auto;private Button autoButton;private LinearLayout overlayRoster;private final java.util.concurrent.ExecutorService forecastWorker=java.util.concurrent.Executors.newSingleThreadExecutor();private boolean forecastBusy;private String forecastKey="",forecastCachedKey="";private BattleForecast.Result forecastCache=BattleForecast.Result.waiting("파티 식별 대기");private Map<String,LiveAdvisor.OwnSet> savedForecastSets=Map.of();private long lastOcrAt,lastScanAt;private int generation;private long lastPreviewAt;private SpeciesVision visualCatalog;private List<VisualIdentity.Region> ownPreview=Collections.emptyList(),enemyPreview=Collections.emptyList();private final Map<String,String> visualLast=new HashMap<>();private final Map<String,Integer> visualStreak=new HashMap<>();
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(intent==null||"stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
  if("rescan".equals(intent.getAction())){readPane(intent);if(handler!=null)handler.post(()->{if(auto)setAuto(false);toggleAuto();});return START_NOT_STICKY;}
  if("hud".equals(intent.getAction())){splitPanel=intent.getBooleanExtra("split",false);previewWanted=intent.getBooleanExtra("preview",true);readPane(intent);reflowHud();refreshOverlayVisibility();return START_NOT_STICKY;}
  if("manual-opponent".equals(intent.getAction())){ArrayList<String> ids=intent.getStringArrayListExtra("ids");if(handler!=null&&ids!=null)handler.post(()->{if(auto&&tracker!=null){if(tracker.manualOpponent(ids)){if(autoScanner!=null)autoScanner.reset();slotChoices=List.of();lastAdviceKey="";publish("사용자 확인 파티");scheduleForecast();}else publish("상대 보정 충돌 · 실제 출전 포켓몬을 포함하세요");}});return START_NOT_STICKY;}
  if("auto-start".equals(intent.getAction())){if(projection!=null&&handler!=null)handler.post(()->{if(!auto)toggleAuto();});return START_NOT_STICKY;}
  if("auto".equals(intent.getAction())){if(projection!=null&&handler!=null)handler.post(this::toggleAuto);return START_NOT_STICKY;}
  if(projection!=null)return START_NOT_STICKY;
  splitPanel=intent.getBooleanExtra("split",false);previewWanted=intent.getBooleanExtra("preview",true);readPane(intent);
  NotificationManager manager=getSystemService(NotificationManager.class);
  manager.createNotificationChannel(new NotificationChannel("capture","화면 인식",NotificationManager.IMPORTANCE_LOW));
  PendingIntent stop=PendingIntent.getService(this,3,new Intent(this,CaptureService.class).setAction("stop"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification notification=new Notification.Builder(this,"capture").setContentTitle("RANK ONE 화면 인식").setContentText("사용자 승인 세션 · 외부 화면 추천 전용").setSmallIcon(android.R.drawable.ic_menu_camera).addAction(new Notification.Action.Builder(null,"전술 분석 시작/정지",PendingIntent.getService(this,4,new Intent(this,CaptureService.class).setAction("auto"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).build()).addAction(new Notification.Action.Builder(null,"정지",stop).build()).setOngoing(true).build();
  startForeground(100,notification);
  try{
   dex=CatalogLoader.load(getAssets());identity=new Identity(dex);MainActivity.loadAliases(getSharedPreferences("rankone",0),identity);tracker=new BattleTracker(dex,identity,BattleTracker.Layout.standard());tracker.requireLiveHud();
   recognizer=TextRecognition.getClient(new KoreanTextRecognizerOptions.Builder().build());
   var prefs=getSharedPreferences("rankone",0);visualRefs=VisualStore.load(prefs);visualCatalog=VisualStore.catalog(getAssets(),dex);autoScanner=new AutoPreviewScanner(visualCatalog,dex,getAssets());
   try{ownPreview=VisualStore.grid(prefs.getString("roi-preview-own",""),prefs.getString("roi-preview-own-cols","1"));enemyPreview=VisualStore.grid(prefs.getString("roi-preview-enemy",""),prefs.getString("roi-preview-enemy-cols","1"));}catch(Exception ignored){}

   try{ownRegion=VisualIdentity.Region.parse(prefs.getString("roi-own",""));}catch(Exception ignored){}
   try{enemyRegion=VisualIdentity.Region.parse(prefs.getString("roi-enemy",""));}catch(Exception ignored){}
   worker=new HandlerThread("capture-worker");worker.start();handler=new Handler(worker.getLooper());
   Intent token=Build.VERSION.SDK_INT>=33?intent.getParcelableExtra("token",Intent.class):intent.getParcelableExtra("token");
   if(token==null)throw new IllegalArgumentException("권한 토큰 없음");
   projection=getSystemService(MediaProjectionManager.class).getMediaProjection(intent.getIntExtra("code",Activity.RESULT_CANCELED),token);
   if(projection==null)throw new IllegalStateException("사용자 승인 없음");
   projection.registerCallback(new MediaProjection.Callback(){
    @Override public void onStop(){stopSelf();}
    @Override public void onCapturedContentVisibilityChanged(boolean visible){capturedVisible=visible;if(!visible)previewNotice="게임 창이 가려졌습니다 · 실제 게임 창을 유지하세요."; }
    @Override public void onCapturedContentResize(int w,int h){ if(!stopped&&w>0&&h>0&&display!=null)resize(w,h);}
   },handler);
   var metrics=getResources().getDisplayMetrics();density=metrics.densityDpi;
   setReader(metrics.widthPixels,metrics.heightPixels);
   display=projection.createVirtualDisplay("rankone",width,height,density,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
   sharing=true;capturedVisible=true;previewFrameAt=0;previewNotice="게임 창 캡처 대기";setStatus("화면 인식 준비\n매칭 화면을 열면 인식합니다.");showOverlay();if(intent.getBooleanExtra("autoStart",false))handler.post(()->{if(!auto)toggleAuto();});handler.postDelayed(watchdog,1200);
  }catch(Exception e){setStatus("화면 인식 실패: "+e.getClass().getSimpleName());stopSelf();}
  return START_NOT_STICKY;
 }
 private void setReader(int w,int h){float scale=Math.min(1f,1440f/Math.max(w,h));width=Math.max(2,Math.round(w*scale));height=Math.max(2,Math.round(h*scale));reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2);reader.setOnImageAvailableListener(this::frame,handler);}
 private boolean wideHud(){return getResources().getConfiguration().screenWidthDp>=600||getResources().getDisplayMetrics().widthPixels>getResources().getDisplayMetrics().heightPixels;}
 private int teamWidth(){var dm=getResources().getDisplayMetrics();return Math.max(Math.round(145*dm.density),Math.min(Math.round(dm.widthPixels*.30f),Math.round(275*dm.density)));}
 private void readPane(Intent i){screenW=i.getIntExtra("screenW",screenW);screenH=i.getIntExtra("screenH",screenH);gamePaneSide=i.getIntExtra("gamePaneSide",HudPlacement.NONE);gamePaneWidth=i.getIntExtra("gamePaneWidth",0);gamePaneHeight=i.getIntExtra("gamePaneHeight",0);gamePaneBottom=i.getIntExtra("gamePaneBottom",0);}
 private boolean adjacentHud(){return dashboardVisible&&splitPanel&&gamePaneSide!=HudPlacement.NONE&&gamePaneWidth>0;}
 private int hudWidth(){var dm=getResources().getDisplayMetrics();if(adjacentHud())return Math.max(1,Math.min(gamePaneWidth-Math.round(8*dm.density),Math.round(650*dm.density)));return Math.max(Math.round(180*dm.density),Math.min(Math.round(dm.widthPixels*(wideHud()?.68f:.92f)),Math.round(520*dm.density)));}
 private void applyHudPosition(WindowManager.LayoutParams p){var dm=getResources().getDisplayMetrics();p.width=hudWidth();p.gravity=(auto&&tracker!=null&&tracker.phase==Observation.Phase.PREVIEW&&!adjacentHud()?Gravity.TOP:Gravity.BOTTOM)|(adjacentHud()&&gamePaneSide==HudPlacement.RIGHT?Gravity.END:Gravity.START);p.y=Math.round(8*dm.density)+(adjacentHud()?gamePaneBottom:0);p.x=Math.round(4*dm.density);}
 private void refreshOverlayVisibility(){new Handler(Looper.getMainLooper()).post(()->{if(overlay!=null)overlay.setVisibility(!dashboardVisible?View.VISIBLE:View.GONE);if(overlayForecast!=null)overlayForecast.setVisibility(auto&&tracker!=null&&tracker.phase==Observation.Phase.PREVIEW&&!adjacentHud()?View.GONE:View.VISIBLE);if(teamOverlay!=null)teamOverlay.setVisibility(!dashboardVisible&&wideHud()&&!auto?View.VISIBLE:View.GONE);if(toggle!=null)toggle.setVisibility(dashboardVisible?View.GONE:View.VISIBLE);});}
 private void reflowHud(){new Handler(Looper.getMainLooper()).post(()->{if(overlay!=null&&wm!=null){try{WindowManager.LayoutParams p=(WindowManager.LayoutParams)overlay.getLayoutParams();applyHudPosition(p);wm.updateViewLayout(overlay,p);if(teamOverlay!=null){teamOverlay.setVisibility(!dashboardVisible&&wideHud()&&!auto?View.VISIBLE:View.GONE);WindowManager.LayoutParams r=(WindowManager.LayoutParams)teamOverlay.getLayoutParams();r.width=teamWidth();wm.updateViewLayout(teamOverlay,r);}}catch(Exception ignored){}}});}
 private void resize(int w,int h){try{reflowHud();ImageReader old=reader;setReader(w,h);display.resize(width,height,density);display.setSurface(reader.getSurface());if(old!=null)old.close();lastHash=Long.MIN_VALUE;viewport.reset();previewCards=false;visualLast.clear();visualStreak.clear();if(autoScanner!=null)autoScanner.reset();}catch(Exception e){setStatus("크기 변경 실패 · 다시 시작 필요");stopSelf();}}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);reflowHud();if(Build.VERSION.SDK_INT<34&&handler!=null){var dm=getResources().getDisplayMetrics();handler.post(()->{if(!stopped&&display!=null)resize(dm.widthPixels,dm.heightPixels);});}}
 private void frame(ImageReader source){
  Bitmap bmp=null;boolean submitted=false,startedOcr=false;
  try(Image img=source.acquireLatestImage()){
   if(img==null||stopped)return;framesReceived++;
   long now=SystemClock.elapsedRealtime();boolean wantPreview=now-lastPreviewAt>=(dashboardVisible?100:250);
   boolean wantOcr=auto&&!busy&&!hudBusy&&now-lastAt>=100;
   boolean wantEarly=auto&&tracker!=null&&autoScanner!=null&&tracker.previewAllowed()&&now-lastScanAt>=180;
   if(!wantPreview&&!wantOcr&&!wantEarly)return;
   var p=img.getPlanes()[0];int padded=p.getRowStride()/p.getPixelStride();
   Bitmap row=Bitmap.createBitmap(padded,img.getHeight(),Bitmap.Config.ARGB_8888);row.copyPixelsFromBuffer(p.getBuffer());
   bmp=Bitmap.createBitmap(row,0,0,img.getWidth(),img.getHeight());if(bmp!=row)row.recycle();
   // Crop before OCR and visual inference. The game viewport can be a small
   // pane inside a Fold display, rather than the whole MediaProjection frame.
   PreviewViewport.Found found=viewport.locate(bmp,screenW,screenH,new HudPlacement.Pane(gamePaneSide,gamePaneWidth,gamePaneHeight,gamePaneBottom),wantEarly);
   if(found.bitmap()!=bmp){bmp.recycle();bmp=found.bitmap();}
   boolean visibleCards=found.rows()!=null;
   // Prevent a full-screen capture from recursively showing the assistant itself.
   if(!visibleCards){
    Bitmap check=Bitmap.createScaledBitmap(bmp,48,48,true);int[] sample=new int[48*48];check.getPixels(sample,0,48,0,0,48,48);if(check!=bmp)check.recycle();
    String blocked=PreviewFrameSafety.blockedReason(sample);
    if(!blocked.isEmpty()){if(tracker!=null)tracker.invalidateLiveHud();previewNotice=blocked;diagnostic=blocked+" · 수신 "+framesReceived+"프레임";lastPreviewAt=now;if(auto)publish(diagnostic);return;}
   }
   
   if(wantEarly){previewCards=visibleCards;lastScanAt=now;refreshOverlayVisibility();}
   if(tracker!=null&&!tracker.previewAllowed())previewCards=false;
   diagnostic="수신 "+framesReceived+"프레임 · "+img.getWidth()+"×"+img.getHeight()+" · "+found.mode()+" · "+(previewCards?"선출 카드 발견":"카드 탐색")+" · 상대 "+(tracker==null?0:tracker.opp.party.size())+"/6 · OCR "+lastLineCount;
   if(wantPreview){lastPreviewAt=now;int ww=Math.min(720,bmp.getWidth()),hh=Math.max(1,Math.round(bmp.getHeight()*ww/(float)bmp.getWidth()));
    Bitmap frame=Bitmap.createScaledBitmap(bmp,ww,hh,true);previewFrame=frame==bmp?bmp.copy(Bitmap.Config.ARGB_8888,false):frame;previewFrameAt=now;previewNotice=capturedVisible?"게임 캡처 수신 · 미리보기":"가려진 게임 창의 캡처 · 조작은 실제 창에서";
   }
   final boolean verifiedPreview=visibleCards&&tracker!=null&&tracker.previewAllowed();
   final String early=wantEarly&&tracker.manualOpponentIds().size()<6?
      (visibleCards?autoScanner.scanEarly(bmp,tracker,found.rows(),90):
       tracker.beforeActive()&&tracker.phase==Observation.Phase.PREVIEW?autoScanner.scan(bmp,tracker,70):""):"";
   if(!early.isEmpty()){slotChoices=autoScanner.choices();String hints=autoScanner.candidatesText(dex);diagnostic+=" · 현재 "+tracker.opp.party.size()+"/6"+(hints.isEmpty()?"":" · 미확정 "+hints);publish(early);scheduleForecast();}
   if(!wantOcr)return;lastAt=now;
   Bitmap small=Bitmap.createScaledBitmap(bmp,40,40,true);long hash=1;for(int y=0;y<40;y++)for(int x=0;x<40;x++)hash=31*hash+small.getPixel(x,y);if(small!=bmp)small.recycle();
   if(hash==lastHash&&now-lastOcrAt<(tracker.beforeActive()?650:1500))return;lastHash=hash;lastOcrAt=now;
   final Bitmap ocrBitmap=bmp;final int frameGeneration=generation;final long token=++ocrSerial;busy=true;ocrStartedAt=now;startedOcr=true;
   recognizer.process(InputImage.fromBitmap(ocrBitmap,0)).addOnSuccessListener(handler::post,result->{
    if(stopped||frameGeneration!=generation||token!=ocrSerial)return;
    try{List<BattleTracker.Line> lines=new ArrayList<>();float bw=ocrBitmap.getWidth(),bh=ocrBitmap.getHeight();
     for(Text.TextBlock block:result.getTextBlocks())for(Text.Line line:block.getLines()){Rect r=line.getBoundingBox();if(r!=null)lines.add(new BattleTracker.Line(line.getText(),r.left/bw,r.top/bh,r.width()/bw,r.height()/bh));}
     lastLineCount=lines.size();if(!lines.isEmpty())lastTextAt=SystemClock.elapsedRealtime();
     tracker.screenW=ocrBitmap.getWidth();tracker.screenH=ocrBitmap.getHeight();if(tracker.nextBattlePreview(lines)){int keep=generation;resetBattle();generation=keep;setStatus("새 배틀 감지 · 선출 화면에서 내 파티 다시 인식");}tracker.update(lines,verifiedPreview);if(!tracker.previewAllowed())previewCards=false;
     // Publish first; expensive image search and asynchronous win forecast are never gates.
     publish(diagnostic);
     String visual=early.isEmpty()?visualCandidates(ocrBitmap):early;publish(visual.isBlank()?diagnostic:visual);scheduleForecast();
     if(tracker.battleStarted()&&!tracker.livePairReady()&&!hudBusy)scanHudStrips(ocrBitmap,frameGeneration,token);
    }catch(Exception e){if(auto)publish("화면 일부 인식 실패 · 추천 보존 / 보정 가능");}
   }).addOnFailureListener(handler::post,e->{if(!stopped&&frameGeneration==generation&&token==ocrSerial)publish("OCR 재시도 중 · 수동 보정 가능");})
   .addOnCompleteListener(handler::post,task->{ocrBitmap.recycle();if(token==ocrSerial)busy=false;});submitted=true;
  }catch(Exception e){if(!stopped){diagnostic="프레임 처리 오류: "+e.getClass().getSimpleName();setStatus(diagnostic+" · 재시도");}if(startedOcr&&!submitted)busy=false;}
  finally{if(!submitted&&bmp!=null&&!bmp.isRecycled())bmp.recycle();}
 }
 /** Magnify the actual game's two HUD strips, not the strategy dashboard. Translate OCR coordinates back to game coordinates. */
 private void scanHudStrips(Bitmap source,int session,long token){
  int w=source.getWidth(),h=source.getHeight();
  Rect[] regions={new Rect((int)(w*.54),0,w,(int)(h*.32)),new Rect(0,(int)(h*.56),(int)(w*.48),h)};
  int panelW=Math.max(1,(int)(w*.48*1.6)),panelH=Math.max(1,(int)(h*.44*1.6)),gap=24;
  Bitmap enlarged=Bitmap.createBitmap(panelW,panelH*2+gap,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(enlarged);canvas.drawColor(Color.BLACK);Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
  for(int j=0;j<2;j++){Rect r=regions[j];int offset=j*(panelH+gap);int dw=Math.min(panelW,Math.round(r.width()*1.6f)),dh=Math.min(panelH,Math.round(r.height()*1.6f));canvas.drawBitmap(source,r,new Rect(0,offset,dw,offset+dh),paint);}
  hudBusy=true;
  try{recognizer.process(InputImage.fromBitmap(enlarged,0)).addOnSuccessListener(handler::post,result->{
   if(stopped||session!=generation||token!=ocrSerial||!auto)return;
   List<BattleTracker.Line> found=new ArrayList<>();
   for(Text.TextBlock b:result.getTextBlocks())for(Text.Line l:b.getLines()){
    Rect q=l.getBoundingBox();if(q==null)continue;int j=q.centerY()>=panelH+gap?1:0,offset=j*(panelH+gap);Rect r=regions[j];float dw=Math.min(panelW,Math.round(r.width()*1.6f)),dh=Math.min(panelH,Math.round(r.height()*1.6f));
    if(q.centerY()<offset||q.centerY()>offset+dh||q.centerX()>dw)continue;
    found.add(new BattleTracker.Line(l.getText(),(r.left+q.left*r.width()/dw)/w,(r.top+(q.top-offset)*r.height()/dh)/h,q.width()*r.width()/dw/w,q.height()*r.height()/dh/h));
   }
   if(tracker.refreshHudOnly(found)){publish("확대 HUD 재인식 · "+tracker.liveHudStatus());scheduleForecast();}
  }).addOnCompleteListener(handler::post,task->{enlarged.recycle();hudBusy=false;});}catch(RuntimeException e){enlarged.recycle();hudBusy=false;}
 }
 private String visualCandidates(Bitmap bmp){
  if(visualCatalog==null)return "";StringBuilder b=new StringBuilder();
  boolean preview=tracker.phase==Observation.Phase.PREVIEW;
  if(preview){if(autoScanner!=null&&tracker.opp.party.size()<6&&previewCards){b.append("\n선출 슬롯 외형 검증 중");}
   else if(!previewCards&&tracker.opp.party.isEmpty()){for(int i=0;i<ownPreview.size();i++)visualRegion(bmp,ownPreview.get(i),false,true,"내 "+(i+1),b);for(int i=0;i<enemyPreview.size();i++)visualRegion(bmp,enemyPreview.get(i),true,true,"상대 "+(i+1),b);}}
  else if(tracker.phase==Observation.Phase.MOVE_MENU||tracker.phase==Observation.Phase.SWITCH_MENU){if(ownRegion!=null)visualRegion(bmp,ownRegion,false,false,"내 외형",b);if(enemyRegion!=null)visualRegion(bmp,enemyRegion,true,false,"상대 외형",b);}
  return b.toString();
 }
 private void visualRegion(Bitmap bmp,VisualIdentity.Region r,boolean opponent,boolean preview,String key,StringBuilder b){
  try{
   BattleTracker.SideState side=opponent?tracker.opp:tracker.own;
   Set<String> allowed=preview&&!opponent&&!tracker.ownRegistered().isEmpty()?tracker.ownRegistered():!preview&&side.party.size()==6?side.party:Collections.emptySet();
   SpeciesVision.Result result=visualCatalog.search(VisualStore.catalogCrop(bmp,r),allowed);
   String id=result.id();VisualIdentity.Match local=VisualIdentity.match(VisualStore.crop(bmp,r),visualRefs,allowed);
   // Existing user-tagged comparable views can rescue a catalog miss, but never override a conflicting match.
   if(local!=null){if(id!=null&&!visualCatalog.base(id).equals(visualCatalog.base(local.species)))id=null;else if(id==null)id=local.species;}
   if(id==null||result.formAmbiguous&&local==null){visualLast.remove(key);visualStreak.remove(key);if(!result.candidates.isEmpty()){var c=result.candidates.get(0);b.append("\n").append(key).append(": ").append(dex.species.get(c.id).name).append(" 후보 · 판별 보류");}return;}
   boolean conflict=false;
   for(BattleTracker.Line l:tracker.lastLines){double x=l.x+l.w/2,y=l.y+l.h/2;if(x<r.x||x>r.x+r.w||y<r.y||y>r.y+r.h)continue;Set<String> known=identity.candidates(l.text);if(known.size()==1&&!visualCatalog.base(known.iterator().next()).equals(visualCatalog.base(id)))conflict=true;}
   int streak=id.equals(visualLast.get(key))?visualStreak.getOrDefault(key,0)+1:1;visualLast.put(key,id);visualStreak.put(key,streak);
   boolean used=streak>=2&&tracker.applyVisual(id,opponent,preview,conflict);
   b.append("\n").append(key).append(": ").append(dex.species.get(id).name).append(used?" · 시각 추정":" · 후보/확인 대기");
  }catch(Exception ignored){}
 }
 private String partyInfo(){
  StringBuilder b=new StringBuilder();for(BattleTracker.SideState side:List.of(tracker.opp,tracker.own)){
   b.append(side==tracker.opp?"상대 파티 ":"내 파티 ").append(side.party.size()).append("/6\n");
   for(String id:side.party){Dex.Species sp=dex.species.get(tracker.form(side,id));if(sp==null)continue;
    boolean active=side.active!=null&&dex.baseSpecies.getOrDefault(side.active,side.active).equals(id);
    b.append(active?"▶ ":"· ").append(sp.name);
    if(side.fainted.contains(id))b.append(" · 기절");else if(side.lastHp.containsKey(id))b.append(" · HP ").append(side.lastHp.get(id)).append("%");
    b.append("  ").append(String.join("/",sp.types)).append("\n");
    if(side==tracker.opp&&active){Set<String> observed=side.confirmedMoves.getOrDefault(id,Collections.emptySet());b.append("  확인 기술: ");if(observed.isEmpty())b.append("미확인");else for(String m:observed){Dex.Move mm=dex.moves.get(m);if(mm!=null)b.append(mm.name).append(" ");}b.append("\n  특성 후보: ").append(String.join("/",sp.abilities)).append("\n");}
   }
  }return b.toString().trim();
 }
 private Map<String,LiveAdvisor.OwnSet> userSets(){
  Map<String,LiveAdvisor.OwnSet> result=new HashMap<>();var prefs=getSharedPreferences("rankone",0);
  for(int i=0;i<6;i++){String id=prefs.getString("own"+i,"");if(!dex.species.containsKey(id))continue;int[] stats=null;
   try{String raw=prefs.getString("stats"+i,"");if(!raw.isEmpty()){int[] n=Arrays.stream(raw.split(",")).map(String::trim).mapToInt(Integer::parseInt).toArray();if(n.length==6&&Arrays.stream(n).allMatch(x->x>0&&x<=999))stats=n;}}catch(Exception ignored){}
   result.put(dex.baseId(dex.species.get(id)),new LiveAdvisor.OwnSet(stats,prefs.getString("ability"+i,""),prefs.getString("item"+i,""),Arrays.asList(prefs.getString("moves"+i,"").split(",")),prefs.getString("mega"+i,"")));
  }return result;
 }
 private void scheduleForecast(){
  if(!auto||stopped)return;
  BattleForecast.Input input=new BattleForecast.Input(tracker,savedForecastSets);forecastKey=input.key;
  if(input.key.equals(forecastCachedKey)){if(snapshot.forecast!=forecastCache){snapshot=snapshot.withForecast(forecastCache);refreshForecastOverlay();}return;}
  if(!input.ready()){snapshot=snapshot.withForecast(BattleForecast.Result.waiting("실제 대면 이름·HP 및 파티 확인 필요"));return;}
  if(forecastBusy){if(!input.key.equals(forecastCachedKey))snapshot=snapshot.withForecast(BattleForecast.Result.waiting("새 관측 반영 중 · 계산 갱신 대기"));return;}
  snapshot=snapshot.withForecast(BattleForecast.Result.waiting("가상 배틀 계산 중"));forecastBusy=true;final int token=generation;
  forecastWorker.execute(()->{BattleForecast.Result computed;try{computed=BattleForecast.estimate(dex,input,160,950);}catch(Exception e){computed=BattleForecast.Result.waiting("가상 배틀 계산 오류 · 보류");}final BattleForecast.Result result=computed;
   if(handler!=null)handler.post(()->{forecastBusy=false;if(stopped||!auto)return;if(token!=generation||!input.key.equals(forecastKey)||!input.key.equals(new BattleForecast.Input(tracker,savedForecastSets).key)){publish("현재 화면 기준 재계산");scheduleForecast();return;}forecastCache=result;forecastCachedKey=input.key;snapshot=snapshot.withForecast(result);refreshForecastOverlay();});
  });
 }
 private void refreshForecastOverlay(){
  HudSnapshot copy=snapshot;new Handler(Looper.getMainLooper()).post(()->{if(stopped)return;if(overlayRoster!=null&&copy==snapshot)TacticalPanels.roster(overlayRoster,copy,true);if(overlayForecast!=null&&copy==snapshot)TacticalPanels.miniForecast(overlayForecast,copy);if(overlayText!=null&&copy==snapshot){String base=status;int at=base.indexOf('\n');String tail=at<0?"":base.substring(at+1);String p=copy.forecast.hasWinEstimate()?"모의 예상 승률 "+copy.forecast.winText()+" · "+copy.forecast.resolved()+"회 완료\n":"";overlayText.setText(p+tail);}});
 }
 private void publish(String note){
  if(!auto||tracker==null)return;
  String inputKey=new BattleForecast.Input(tracker,savedForecastSets).key;String key=inputKey+"|"+tracker.phase+"|"+ActionMenuEvidence.signature(tracker);
  if(!key.equals(lastAdviceKey)||lastAdvice.isEmpty()){lastAdvice=advice();if(!tracker.events.isEmpty()){List<String> recent=tracker.events.subList(Math.max(0,tracker.events.size()-4),tracker.events.size());lastAdvice+="\n최근 관측: "+String.join(" / ",recent);}lastAdviceKey=key;snapshot=HudSnapshot.from(tracker,savedForecastSets);teamInfo=partyInfo();}
  if(snapshot!=null&&inputKey.equals(forecastCachedKey)&&snapshot.forecast!=forecastCache)snapshot=snapshot.withForecast(forecastCache);
  setStatus(lastAdvice+(note==null||note.isBlank()?"":"\n"+note.trim()));
 }
 private final Runnable watchdog=new Runnable(){public void run(){
  if(stopped)return;long now=SystemClock.elapsedRealtime();try{if(auto){
   if((busy||hudBusy)&&now-ocrStartedAt>6500){ocrSerial++;busy=false;hudBusy=false;try{recognizer.close();}catch(Exception ignored){}recognizer=TextRecognition.getClient(new KoreanTextRecognizerOptions.Builder().build());lastHash=Long.MIN_VALUE;publish("OCR 응답 지연 · 엔진 재시작 / 임시 추천 유지");}
   else if(tracker.battleStarted()&&!tracker.livePairReady()){publish("실제 대면 HUD 재확인 중");scheduleForecast();}
   else if(now-lastTextAt>4000){publish(framesReceived==0?"캡처 프레임 없음 · 챔피언스 앱 공유를 다시 허용하세요":diagnostic+" · 글자 미확인");}
  }}catch(RuntimeException ignored){}if(handler!=null)handler.postDelayed(this,1200);
 }};
 private String advice(){
  if(!auto||advisor==null)return "분석 대기\n매칭 후 HUD의 분석 시작을 누르세요.";
  LiveAdvisor.Advice a=advisor.advise(tracker);if(!tracker.result.isEmpty())setAuto(false);
  return a.display()+"\n"+tracker.compactStatus();
 }
 private void setAuto(boolean on){auto=on;analysing=on;refreshOverlayVisibility();reflowHud();new Handler(Looper.getMainLooper()).post(()->{if(autoButton!=null)autoButton.setText(on?"■ 정지":"▶ 분석 시작");});}
 private HudSnapshot lastOverlaySnapshot;private String lastShownStatus="";
 private void setStatus(String text){status=text;if(text.equals(lastShownStatus)&&lastOverlaySnapshot==snapshot)return;lastShownStatus=text;new Handler(Looper.getMainLooper()).post(()->{if(teamText!=null)teamText.setText(teamInfo);if(lastOverlaySnapshot!=snapshot){boolean phaseChanged=lastOverlaySnapshot==null||!lastOverlaySnapshot.phase.equals(snapshot.phase);lastOverlaySnapshot=snapshot;if(phaseChanged){reflowHud();refreshOverlayVisibility();}if(overlayRoster!=null)TacticalPanels.roster(overlayRoster,snapshot,true);if(overlayForecast!=null)TacticalPanels.miniForecast(overlayForecast,snapshot);}if(overlayText!=null){int at=text.indexOf('\n');if(overlayTitle!=null)overlayTitle.setText(at<0?text:text.substring(0,at));overlayText.setText(at<0?"":text.substring(at+1));}});}
 private View toggle;
 /** Fresh per-battle state. The registered party only seeds the start; the preview screen's deck replaces it. */
 private void resetBattle(){tracker=new BattleTracker(dex,identity,BattleTracker.Layout.standard());tracker.requireLiveHud();snapshot=HudSnapshot.empty();slotChoices=autoScanner==null?List.of():autoScanner.choices();teamInfo="파티 인식 대기";savedForecastSets=userSets();var ownIds=new ArrayList<String>();var prefs=getSharedPreferences("rankone",0);for(int i=0;i<6;i++){String id=prefs.getString("own"+i,"");if(dex.species.containsKey(id))ownIds.add(id);}tracker.seedOwn(ownIds);tracker.phase=Observation.Phase.PREVIEW;advisor=new LiveAdvisor(dex,savedForecastSets,140);lastAdvice="";lastAdviceKey="";lastTextAt=SystemClock.elapsedRealtime();if(autoScanner!=null){autoScanner.reset();slotChoices=autoScanner.choices();}viewport.reset();previewCards=false;framesReceived=0;diagnostic="게임 캡처 대기";forecastKey="";forecastCachedKey="";forecastCache=BattleForecast.Result.waiting("파티 식별 대기");visualLast.clear();visualStreak.clear();lastHash=Long.MIN_VALUE;}
 private void toggleAuto(){generation++;if(auto){setAuto(false);setStatus("추천 분석 정지\n다시 시작하려면 분석 시작을 누르세요.");return;}resetBattle();setAuto(true);try{publish("등록 파티로 즉시 계산 · 상대 화면 인식/보정 시작");}catch(RuntimeException e){setStatus("초기 추천 실패 · "+e.getClass().getSimpleName()+"\n화면 분석 계속 / 상대 보정 가능");}}
 // Info panel: semi-transparent and click-through (FLAG_NOT_TOUCHABLE, alpha below Android's 0.8 obscuring limit) so the game stays visible and tappable.
 // Only a small draggable toggle button receives touches. FLAG_SECURE keeps both out of the screen capture, so OCR never reads the HUD.
 private void showOverlay(){if(!Settings.canDrawOverlays(this))return;try{wm=getSystemService(WindowManager.class);int type=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(14,8,14,8);panel.setBackgroundColor(Color.argb(210,13,25,41));overlayTitle=new TextView(this);overlayTitle.setTextColor(Color.rgb(130,233,190));overlayTitle.setTypeface(null,android.graphics.Typeface.BOLD);overlayTitle.setTextSize(16);overlayTitle.setMaxLines(2);overlayTitle.setText("RANK ONE · 추천");
  overlayText=new TextView(this);overlayText.setTextColor(Color.WHITE);overlayText.setShadowLayer(3,1,1,Color.BLACK);overlayText.setTextSize(12);overlayText.setMaxLines(3);overlayText.setEllipsize(android.text.TextUtils.TruncateAt.END);overlayText.setText(status);panel.addView(overlayTitle);panel.addView(overlayText);overlayForecast=new LinearLayout(this);overlayForecast.setOrientation(LinearLayout.VERTICAL);panel.addView(overlayForecast);TacticalPanels.miniForecast(overlayForecast,snapshot);
  WindowManager.LayoutParams pp=new WindowManager.LayoutParams(hudWidth(),-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_SECURE|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,PixelFormat.TRANSLUCENT);pp.alpha=0.72f;applyHudPosition(pp);wm.addView(panel,pp);overlay=panel;
  LinearLayout roster=new LinearLayout(this);roster.setOrientation(LinearLayout.VERTICAL);roster.setPadding(12,10,12,10);roster.setBackgroundColor(Color.argb(112,15,26,44));TextView rosterTitle=new TextView(this);rosterTitle.setText("파티 현황 · 확인 정보");rosterTitle.setTextSize(13);rosterTitle.setTextColor(Color.rgb(133,184,255));roster.addView(rosterTitle);
  overlayRoster=new LinearLayout(this);overlayRoster.setOrientation(LinearLayout.VERTICAL);ScrollView rosterScroller=new ScrollView(this);rosterScroller.addView(overlayRoster);roster.addView(rosterScroller,new LinearLayout.LayoutParams(-1,Math.min(getResources().getDisplayMetrics().heightPixels/2,Math.round(420*getResources().getDisplayMetrics().density))));TacticalPanels.roster(overlayRoster,snapshot,true);
  WindowManager.LayoutParams rp=new WindowManager.LayoutParams(teamWidth(),-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_SECURE,PixelFormat.TRANSLUCENT);rp.alpha=.60f;rp.gravity=Gravity.TOP|Gravity.END;rp.y=Math.round(28*getResources().getDisplayMetrics().density);wm.addView(roster,rp);teamOverlay=roster;teamOverlay.setVisibility(wideHud()&&!auto?View.VISIBLE:View.GONE);
  Button b=new Button(this);autoButton=b;b.setText("▶ 분석 시작");b.setTextSize(11);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(16,6,16,6);b.setTextColor(Color.WHITE);b.setBackgroundColor(Color.argb(150,30,90,200));
  WindowManager.LayoutParams tp=new WindowManager.LayoutParams(-2,-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_SECURE,PixelFormat.TRANSLUCENT);tp.alpha=0.66f;tp.gravity=Gravity.TOP|Gravity.START;tp.x=0;tp.y=Math.round(96*getResources().getDisplayMetrics().density);
  float[] down=new float[4];boolean[] moved=new boolean[1];
  b.setOnTouchListener((v,e)->{switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:down[0]=e.getRawX();down[1]=e.getRawY();down[2]=tp.x;down[3]=tp.y;moved[0]=false;return true;case MotionEvent.ACTION_MOVE:float dx=e.getRawX()-down[0],dy=e.getRawY()-down[1];if(Math.abs(dx)+Math.abs(dy)>12)moved[0]=true;if(moved[0]){tp.x=(int)(down[2]+dx);tp.y=(int)(down[3]+dy);wm.updateViewLayout(v,tp);}return true;case MotionEvent.ACTION_UP:if(!moved[0]&&handler!=null)handler.post(this::toggleAuto);return true;}return false;});
  wm.addView(b,tp);toggle=b;refreshOverlayVisibility();
 }catch(Exception e){setStatus("HUD 표시 실패 · 앱 화면에서 확인");}}
 @Override public void onDestroy(){sharing=false;analysing=false;previewFrame=null;previewFrameAt=0;previewNotice="화면 공유 종료";slotChoices=List.of();snapshot=HudSnapshot.empty();teamInfo="파티 인식 대기";if(teamOverlay!=null&&wm!=null){try{wm.removeView(teamOverlay);}catch(Exception ignored){}teamOverlay=null;teamText=null;overlayRoster=null;}stopped=true;forecastWorker.shutdownNow();if(overlay!=null&&wm!=null)try{wm.removeView(overlay);}catch(Exception ignored){}if(toggle!=null&&wm!=null)try{wm.removeView(toggle);}catch(Exception ignored){}toggle=null;overlay=null;overlayText=null;overlayForecast=null;if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)projection.stop();projection=null;if(recognizer!=null)recognizer.close();if(worker!=null)worker.quitSafely();status="화면 인식 정지";stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}

