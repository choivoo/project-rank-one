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
 private HandlerThread worker;private Handler handler;private MediaProjection projection;private VirtualDisplay display;private ImageReader reader;private TextRecognizer recognizer;private Dex dex;private Identity identity;private volatile boolean busy;private volatile boolean stopped;private long lastAt;private long lastHash=Long.MIN_VALUE;
 private WindowManager wm;private View overlay;private TextView overlayText;
 private int density,width,height;private Map<String,List<VisualIdentity.Fingerprint>> visualRefs=Collections.emptyMap();private VisualIdentity.Region ownRegion,enemyRegion;private BattleTracker tracker;private AutoPilot pilot;private volatile boolean auto;private long lastTapAt;private String lastTap="";private Button autoButton;
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(intent==null||"stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
  if("auto".equals(intent.getAction())){if(projection!=null&&handler!=null)handler.post(this::toggleAuto);return START_NOT_STICKY;}
  if(projection!=null)return START_NOT_STICKY;
  NotificationManager manager=getSystemService(NotificationManager.class);
  manager.createNotificationChannel(new NotificationChannel("capture","화면 인식",NotificationManager.IMPORTANCE_LOW));
  PendingIntent stop=PendingIntent.getService(this,3,new Intent(this,CaptureService.class).setAction("stop"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification notification=new Notification.Builder(this,"capture").setContentTitle("RANK ONE 화면 인식").setContentText("사용자 승인 세션 · 자동 탭은 오프라인 연습 전용").setSmallIcon(android.R.drawable.ic_menu_camera).addAction(new Notification.Action.Builder(null,"자동 플레이 시작/정지",PendingIntent.getService(this,4,new Intent(this,CaptureService.class).setAction("auto"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).build()).addAction(new Notification.Action.Builder(null,"정지",stop).build()).setOngoing(true).build();
  startForeground(100,notification);
  try{
   dex=CatalogLoader.load(getAssets());identity=new Identity(dex);MainActivity.loadAliases(getSharedPreferences("rankone",0),identity);tracker=new BattleTracker(dex,identity,BattleTracker.Layout.standard());
   recognizer=TextRecognition.getClient(new KoreanTextRecognizerOptions.Builder().build());
   var prefs=getSharedPreferences("rankone",0);visualRefs=VisualStore.load(prefs);
   try{ownRegion=VisualIdentity.Region.parse(prefs.getString("roi-own",""));}catch(Exception ignored){}
   try{enemyRegion=VisualIdentity.Region.parse(prefs.getString("roi-enemy",""));}catch(Exception ignored){}
   worker=new HandlerThread("capture-worker");worker.start();handler=new Handler(worker.getLooper());
   Intent token=Build.VERSION.SDK_INT>=33?intent.getParcelableExtra("token",Intent.class):intent.getParcelableExtra("token");
   if(token==null)throw new IllegalArgumentException("권한 토큰 없음");
   projection=getSystemService(MediaProjectionManager.class).getMediaProjection(intent.getIntExtra("code",Activity.RESULT_CANCELED),token);
   if(projection==null)throw new IllegalStateException("사용자 승인 없음");
   projection.registerCallback(new MediaProjection.Callback(){
    @Override public void onStop(){stopSelf();}
    @Override public void onCapturedContentResize(int w,int h){ if(!stopped&&w>0&&h>0&&display!=null)resize(w,h);}
   },handler);
   var metrics=getResources().getDisplayMetrics();density=metrics.densityDpi;
   setReader(metrics.widthPixels,metrics.heightPixels);
   display=projection.createVirtualDisplay("rankone",width,height,density,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
   setStatus("화면 인식 준비 · 이름 후보만 표시");showOverlay();
  }catch(Exception e){setStatus("화면 인식 실패: "+e.getClass().getSimpleName());stopSelf();}
  return START_NOT_STICKY;
 }
 private void setReader(int w,int h){float scale=Math.min(1f,1280f/Math.max(w,h));width=Math.max(2,Math.round(w*scale));height=Math.max(2,Math.round(h*scale));reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2);reader.setOnImageAvailableListener(this::frame,handler);}
 private void resize(int w,int h){try{ImageReader old=reader;setReader(w,h);display.resize(width,height,density);display.setSurface(reader.getSurface());if(old!=null)old.close();lastHash=Long.MIN_VALUE;}catch(Exception e){setStatus("크기 변경 실패 · 다시 시작 필요");stopSelf();}}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);if(Build.VERSION.SDK_INT<34&&handler!=null){var dm=getResources().getDisplayMetrics();handler.post(()->{if(!stopped&&display!=null)resize(dm.widthPixels,dm.heightPixels);});}}
 private void frame(ImageReader source){try(Image img=source.acquireLatestImage()){if(img==null||stopped||busy)return;long now=SystemClock.elapsedRealtime();if(now-lastAt<950)return;lastAt=now;var p=img.getPlanes()[0];int padded=p.getRowStride()/p.getPixelStride();Bitmap row=Bitmap.createBitmap(padded,img.getHeight(),Bitmap.Config.ARGB_8888);row.copyPixelsFromBuffer(p.getBuffer());Bitmap bmp=Bitmap.createBitmap(row,0,0,img.getWidth(),img.getHeight());if(bmp!=row)row.recycle();Bitmap small=Bitmap.createScaledBitmap(bmp,16,16,true);long hash=1;for(int y=0;y<16;y++)for(int x=0;x<16;x++)hash=31*hash+small.getPixel(x,y);if(small!=bmp)small.recycle();if(hash==lastHash){bmp.recycle();return;}lastHash=hash;busy=true;recognizer.process(InputImage.fromBitmap(bmp,0)).addOnSuccessListener(handler::post,result->{if(!stopped){List<BattleTracker.Line> lines=new ArrayList<>();float bw=bmp.getWidth(),bh=bmp.getHeight();for(Text.TextBlock block:result.getTextBlocks())for(Text.Line line:block.getLines()){Rect r=line.getBoundingBox();if(r==null)continue;lines.add(new BattleTracker.Line(line.getText(),r.left/bw,r.top/bh,r.width()/bw,r.height()/bh));}var dm=getResources().getDisplayMetrics();tracker.screenW=dm.widthPixels;tracker.screenH=dm.heightPixels;tracker.update(lines);String act=autoStep(dm.widthPixels,dm.heightPixels);setStatus(act+tracker.summary()+visualCandidates(bmp));}}).addOnFailureListener(e->{if(!stopped)setStatus("OCR 오류 · 다음 화면 대기");}).addOnCompleteListener(task->{bmp.recycle();busy=false;});}catch(Exception e){if(!stopped)setStatus("프레임 처리 오류 · 재시도");}}
 private String visualCandidates(Bitmap bmp){if(visualRefs.isEmpty())return "";StringBuilder b=new StringBuilder();VisualIdentity.Region[] regions={ownRegion,enemyRegion};String[] labels={"내 설정 영역","상대 설정 영역"};for(int i=0;i<2;i++)if(regions[i]!=null){try{VisualIdentity.Match m=VisualIdentity.match(VisualStore.crop(bmp,regions[i]),visualRefs,Collections.emptySet());b.append("\n").append(labels[i]).append(": ").append(m==null?"판별 보류":dex.species.get(m.species).name+" 후보");}catch(Exception ignored){}}return b.toString();}
 private String autoStep(int w,int h){
  if(!auto)return "";
  AutoPilot.Tap t=pilot.decide(tracker);
  if(t==null)return "[자동] 대기\n";
  if(t.stop){setAuto(false);return "[자동 정지] "+t.label+"\n";}
  long now=SystemClock.elapsedRealtime();String key=t.label+tracker.turn;
  if(key.equals(lastTap)&&now-lastTapAt<2500)return "[자동] 반영 대기: "+t.label+"\n";
  if(!TapService.tap((float)(t.x*w),(float)(t.y*h))){setAuto(false);return "[자동 정지] 접근성 서비스 꺼짐\n";}
  lastTap=key;lastTapAt=now;lastHash=Long.MIN_VALUE;
  return "[자동] "+t.label+" ("+Math.round(t.x*w)+","+Math.round(t.y*h)+")\n";
 }
 private void setAuto(boolean on){auto=on;new Handler(Looper.getMainLooper()).post(()->{if(autoButton!=null)autoButton.setText(on?"■ 정지":"▶ 자동");});}
 private void setStatus(String text){status=text;new Handler(Looper.getMainLooper()).post(()->{if(overlayText!=null)overlayText.setText(text);});}
 private View toggle;
 private void toggleAuto(){if(auto){setAuto(false);setStatus("[자동] 정지");return;}if(!TapService.ready()){setStatus("설정 > 접근성 > 'RANK ONE 오프라인 연습 자동 플레이'를 켜주세요");startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return;}pilot=new AutoPilot(dex,250);lastTap="";lastHash=Long.MIN_VALUE;setAuto(true);setStatus("[자동] 시작 · 선출 화면 인식 중");}
 // Info panel: semi-transparent and click-through (FLAG_NOT_TOUCHABLE, alpha below Android's 0.8 obscuring limit) so the game stays visible and tappable.
 // Only a small draggable toggle button receives touches. FLAG_SECURE keeps both out of the screen capture, so OCR never reads the HUD.
 private void showOverlay(){if(!Settings.canDrawOverlays(this))return;try{wm=getSystemService(WindowManager.class);int type=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(14,8,14,8);panel.setBackgroundColor(Color.argb(110,16,24,39));overlayText=new TextView(this);overlayText.setTextColor(Color.WHITE);overlayText.setShadowLayer(3,1,1,Color.BLACK);overlayText.setTextSize(11);overlayText.setText(status);panel.addView(overlayText);
  WindowManager.LayoutParams pp=new WindowManager.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels,440),-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_SECURE|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,PixelFormat.TRANSLUCENT);pp.alpha=0.6f;pp.gravity=Gravity.TOP|Gravity.END;pp.y=60;wm.addView(panel,pp);overlay=panel;
  Button b=new Button(this);autoButton=b;b.setText("▶ 자동");b.setTextSize(11);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(16,6,16,6);b.setTextColor(Color.WHITE);b.setBackgroundColor(Color.argb(150,30,90,200));
  WindowManager.LayoutParams tp=new WindowManager.LayoutParams(-2,-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_SECURE,PixelFormat.TRANSLUCENT);tp.alpha=0.75f;tp.gravity=Gravity.TOP|Gravity.START;tp.x=0;tp.y=getResources().getDisplayMetrics().heightPixels/3;
  float[] down=new float[4];boolean[] moved=new boolean[1];
  b.setOnTouchListener((v,e)->{switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:down[0]=e.getRawX();down[1]=e.getRawY();down[2]=tp.x;down[3]=tp.y;moved[0]=false;return true;case MotionEvent.ACTION_MOVE:float dx=e.getRawX()-down[0],dy=e.getRawY()-down[1];if(Math.abs(dx)+Math.abs(dy)>12)moved[0]=true;if(moved[0]){tp.x=(int)(down[2]+dx);tp.y=(int)(down[3]+dy);wm.updateViewLayout(v,tp);}return true;case MotionEvent.ACTION_UP:if(!moved[0])toggleAuto();return true;}return false;});
  wm.addView(b,tp);toggle=b;
 }catch(Exception e){setStatus("HUD 표시 실패 · 앱 화면에서 확인");}}
 @Override public void onDestroy(){stopped=true;if(overlay!=null&&wm!=null)try{wm.removeView(overlay);}catch(Exception ignored){}if(toggle!=null&&wm!=null)try{wm.removeView(toggle);}catch(Exception ignored){}toggle=null;overlay=null;overlayText=null;if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)projection.stop();projection=null;if(recognizer!=null)recognizer.close();if(worker!=null)worker.quitSafely();status="화면 인식 정지";stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
