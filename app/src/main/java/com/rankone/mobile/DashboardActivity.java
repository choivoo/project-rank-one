package com.rankone.mobile;
import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.*;
import android.widget.*;
/** Independent Korean companion interface. Preview is display-only; no external inputs. */
public final class DashboardActivity extends Activity {
 private static final int BG=0xff111a29,CARD=0xff1b2a3e,EDGE=0xff31445e,TEXT=0xffeaf1fa,MUTED=0xffadbdce,BLUE=0xff85baff,GREEN=0xff78dfb4;
 private final Handler handler=new Handler(Looper.getMainLooper());private TextView state,recommend,team,help;private ImageView preview;
 private final Runnable refresh=new Runnable(){public void run(){if(state!=null){state.setText(CaptureService.sharing?(CaptureService.analysing?"● 전술 분석 중":"● 화면 공유 중 · 분석 대기"):"● 화면 공유 대기");String status=CaptureService.status;recommend.setText(status==null?"분석 대기":status);team.setText(CaptureService.teamInfo);if(CaptureService.previewFrame!=null){preview.setImageBitmap(CaptureService.previewFrame);help.setText("실시간 캡처 미리보기 · 조작은 실제 게임에서");}else{preview.setImageDrawable(null);help.setText("화면 공유에서 허용된 게임 화면을 선택하세요.");}}handler.postDelayed(this,500);}};
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),EDGE);return d;}
 TextView text(String s,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(dp(2),dp(3),dp(2),dp(3));return t;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout card(String title){LinearLayout l=col();l.setPadding(dp(12),dp(10),dp(12),dp(10));l.setBackground(shape(CARD,13));l.addView(text(title,15,BLUE,true));return l;}
 Button action(String title,Runnable r){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(TEXT);b.setTextSize(13);b.setBackground(shape(0xff294c70,9));b.setOnClickListener(v->r.run());return b;}
 @Override protected void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);render();}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);render();}
 @Override protected void onResume(){super.onResume();CaptureService.dashboardVisible=true;handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onPause(){CaptureService.dashboardVisible=false;CaptureService.previewFrame=null;handler.removeCallbacks(refresh);super.onPause();}
 private void render(){
  boolean wide=getResources().getConfiguration().screenWidthDp>=600;
  LinearLayout root=col();root.setBackgroundColor(BG);root.setPadding(dp(10),dp(8),dp(10),dp(8));
  if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());root.setPadding(dp(10)+bars.left,dp(8)+bars.top,dp(10)+bars.right,dp(8)+bars.bottom);return i;});
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);TextView name=text("RANK ONE  ·  전술 대시보드",21,TEXT,true);top.addView(name,new LinearLayout.LayoutParams(0,-2,1));top.addView(action("홈",this::finish));root.addView(top);
  state=text("● 화면 공유 대기",13,GREEN,true);root.addView(state);
  HorizontalScrollView actionsScroll=new HorizontalScrollView(this);LinearLayout controls=new LinearLayout(this);
  controls.addView(action("화면 공유",()->startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),301)));
  controls.addView(action("분석 시작 / 정지",()->{if(CaptureService.sharing)startService(new Intent(this,CaptureService.class).setAction("auto"));else Toast.makeText(this,"화면 공유를 먼저 시작하세요",Toast.LENGTH_SHORT).show();}));
  controls.addView(action("공유 종료",()->stopService(new Intent(this,CaptureService.class))));
  actionsScroll.addView(controls);root.addView(actionsScroll);
  ScrollView scroll=new ScrollView(this);LinearLayout content=col();
  LinearLayout view=card("게임 화면 · 미리보기");
  preview=new ImageView(this);preview.setBackgroundColor(0xff0b111d);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
  int h=wide?Math.min(300,Math.max(160,getResources().getConfiguration().screenHeightDp/2)):210;
  view.addView(preview,new LinearLayout.LayoutParams(-1,dp(h)));
  help=text("화면 공유를 시작하세요.",11,MUTED,false);view.addView(help);
  LinearLayout roster=card("상대 / 내 파티 · 확인 정보");team=text("파티 인식 대기",13,TEXT,false);roster.addView(team);
  LinearLayout command=card("추천 행동 · 직접 클릭");recommend=text("분석 대기",14,TEXT,false);command.addView(recommend);
  if(wide){LinearLayout upper=new LinearLayout(this);upper.addView(view,new LinearLayout.LayoutParams(0,-2,2.2f));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-2,1f);rp.leftMargin=dp(8);upper.addView(roster,rp);content.addView(upper);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(8);content.addView(command,cp);}
  else {content.addView(view);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(8);content.addView(command,cp);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(8);content.addView(roster,rp);}
  content.addView(text("폴드/일반/Flip: 실제 게임 조작은 Android 분할화면 또는 게임 위 HUD에서 직접 수행합니다. 미리보기의 터치를 전달하지 않습니다.",12,MUTED,false));
  scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
 }
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==301&&result==RESULT_OK&&data!=null){startForegroundService(new Intent(this,CaptureService.class).putExtra("code",result).putExtra("token",data));}}
}
