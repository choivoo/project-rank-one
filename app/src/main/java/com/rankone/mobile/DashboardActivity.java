package com.rankone.mobile;
import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.rankone.core.HudSnapshot;
import java.util.*;
/** Original responsive Korean companion interface; preview is display-only. */
public final class DashboardActivity extends Activity {
 private static final int BG=0xff0c1524,CARD=0xff182538,EDGE=0xff2b3c52,TEXT=0xffedf4fc,MUTED=0xff9fb1c5,BLUE=0xff8cbaff,GREEN=0xff77dfb4,AMBER=0xffffc376;
 private final Handler handler=new Handler(Looper.getMainLooper());private TextView state,recommend,reason,help,stage;private LinearLayout team;private ImageView preview;private Button analysisButton;private HudSnapshot rendered;private Bitmap shown;private String renderedStatus="";
 private void setText(TextView view,String value){if(view!=null&&!value.contentEquals(view.getText()))view.setText(value);}
 private final Runnable refresh=new Runnable(){public void run(){
  if(state!=null){boolean sharing=CaptureService.sharing,analysing=CaptureService.analysing;
   setText(state,sharing?(analysing?"● 전술 분석 중":"● 화면 공유 중 · 분석 대기"):"○ 화면 공유 대기");
   setText(analysisButton,analysing?"분석 정지":"분석 시작");
   String status=CaptureService.status==null?"분석 대기":CaptureService.status;
   if(!status.equals(renderedStatus)){renderedStatus=status;int at=status.indexOf('\n');setText(recommend,at<0?status:status.substring(0,at));setText(reason,at<0?"":status.substring(at+1));recommend.setTextColor(status.startsWith("추천")?GREEN:status.startsWith("판단 보류")?AMBER:TEXT);}
   HudSnapshot snap=CaptureService.snapshot;if(rendered!=snap){rendered=snap;setText(stage,snap.phase);renderTeams(snap);}
   Bitmap frame=CaptureService.previewFrame;if(frame!=shown){shown=frame;if(frame!=null)preview.setImageBitmap(frame);else preview.setImageDrawable(null);}
   setText(help,frame==null?"게임 화면 공유를 시작하면 미리보기가 표시됩니다.":"게임 캡처 · 직접 입력은 실제 게임 화면에서");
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
 private int typeColor(String type){return switch(type){case "불꽃"->0xffa84b36;case "물"->0xff3769a7;case "전기"->0xff92782f;case "풀"->0xff3c8152;case "얼음"->0xff397b87;case "격투"->0xffa64a37;case "독"->0xff87539b;case "땅"->0xff997341;case "비행"->0xff656fa8;case "에스퍼"->0xffb54e7f;case "벌레"->0xff647c38;case "바위"->0xff806f47;case "고스트"->0xff66538e;case "드래곤"->0xff574fa0;case "악"->0xff66574f;case "강철"->0xff52677a;case "페어리"->0xff9e527c;default->0xff526173;};}
 private void renderTeams(HudSnapshot snap){if(team==null)return;team.removeAllViews();renderSide("상대 파티",snap.opponent);renderSide("내 파티",snap.own);}
 private void renderSide(String name,List<HudSnapshot.Member> members){
  LinearLayout group=row();TextView title=text(name,13,TEXT,true);group.addView(title,new LinearLayout.LayoutParams(0,-2,1));group.addView(text(members.size()+"/6",12,MUTED,false));team.addView(group);
  for(int i=0;i<6;i++){
   HudSnapshot.Member m=i<members.size()?members.get(i):null;LinearLayout tile=col();
   tile.setPadding(dp(9),dp(6),dp(9),dp(6));tile.setBackground(shape(m!=null&&m.active?0xff23435b:0xff121f30,8));
   LinearLayout line=row();TextView index=text(String.format(Locale.ROOT,"%02d",i+1),11,MUTED,true);line.addView(index,new LinearLayout.LayoutParams(dp(26),-2));
   TextView who=text(m==null?"미확인":m.name,13,m==null?MUTED:m.fainted?0xffb2b2b2:TEXT,true);line.addView(who,new LinearLayout.LayoutParams(0,-2,1));
   if(m!=null&&m.active)line.addView(text("출전",11,GREEN,true));else if(m!=null&&m.fainted)line.addView(text("기절",11,AMBER,true));
   tile.addView(line);
   if(m!=null){LinearLayout types=row();for(String type:m.types){TextView chip=text(type,10,Color.WHITE,false);chip.setPadding(dp(7),dp(2),dp(7),dp(2));chip.setBackground(flat(typeColor(type),5));LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-2,-2);tp.rightMargin=dp(5);types.addView(chip,tp);}tile.addView(types);
    LinearLayout hpRow=row();FrameLayout track=new FrameLayout(this);track.setBackground(flat(0xff334254,3));LinearLayout.LayoutParams trackP=new LinearLayout.LayoutParams(0,dp(5),1);trackP.rightMargin=dp(6);hpRow.addView(track,trackP);TextView hp=text(m.hp<0?"HP 미확인":m.hp+"%",10,MUTED,false);hpRow.addView(hp);tile.addView(hpRow);
    if(m.hp>=0){View fill=new View(this);fill.setBackground(flat(m.hp<=20?0xfff07178:m.hp<=50?AMBER:GREEN,3));track.addView(fill,new FrameLayout.LayoutParams(0,-1));track.post(()->{FrameLayout.LayoutParams fp=(FrameLayout.LayoutParams)fill.getLayoutParams();fp.width=track.getWidth()*m.hp/100;fill.setLayoutParams(fp);});}
    if(m.active){tile.addView(text(m.moves.isEmpty()?"확인 기술 · 미확인":"확인 기술 · "+String.join(" · ",m.moves),11,MUTED,false));if(!m.abilities.isEmpty())tile.addView(text("특성 후보 · "+String.join(" / ",m.abilities),10,MUTED,false));}
   }
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(5);team.addView(tile,p);
  }
 }
 @Override protected void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);render();}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);render();}
 @Override protected void onResume(){super.onResume();CaptureService.dashboardVisible=true;if(CaptureService.sharing)startService(new Intent(this,CaptureService.class).setAction("hud"));handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onPause(){CaptureService.dashboardVisible=false;CaptureService.previewFrame=null;shown=null;if(preview!=null)preview.setImageDrawable(null);if(CaptureService.sharing)startService(new Intent(this,CaptureService.class).setAction("hud"));handler.removeCallbacks(refresh);super.onPause();}
 private void render(){
  boolean wide=getResources().getConfiguration().screenWidthDp>=600;rendered=null;shown=null;renderedStatus="";
  LinearLayout root=col();root.setBackgroundColor(BG);root.setPadding(dp(12),dp(8),dp(12),dp(8));
  if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());root.setPadding(dp(12)+bars.left,dp(8)+bars.top,dp(12)+bars.right,dp(8)+bars.bottom);return i;});
  LinearLayout top=row();LinearLayout heading=col();heading.addView(text("RANK ONE",23,TEXT,true));heading.addView(text("실시간 싱글 전술 대시보드",11,BLUE,false));top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));top.addView(action("홈",this::finish));root.addView(top);
  LinearLayout health=row();state=text("○ 화면 공유 대기",12,GREEN,true);health.addView(state,new LinearLayout.LayoutParams(0,-2,1));stage=text("인식 대기",11,MUTED,false);health.addView(stage);root.addView(health);
  HorizontalScrollView actionsScroll=new HorizontalScrollView(this);actionsScroll.setHorizontalScrollBarEnabled(false);LinearLayout controls=row();
  addButton(controls,action("화면 공유",()->{if(CaptureService.sharing){Toast.makeText(this,"현재 공유가 진행 중입니다",Toast.LENGTH_SHORT).show();return;}startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),301);}));
  analysisButton=action("분석 시작",()->{if(CaptureService.sharing)startService(new Intent(this,CaptureService.class).setAction("auto"));else Toast.makeText(this,"화면 공유를 먼저 시작하세요",Toast.LENGTH_SHORT).show();});addButton(controls,analysisButton);
  addButton(controls,action("공유 종료",()->stopService(new Intent(this,CaptureService.class))));actionsScroll.addView(controls);root.addView(actionsScroll);
  ScrollView scroll=new ScrollView(this);LinearLayout content=col();
  LinearLayout view=card("게임 화면 · 미리보기");preview=new ImageView(this);preview.setBackgroundColor(0xff080f19);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
  int h=wide?Math.min(310,Math.max(170,getResources().getConfiguration().screenHeightDp/2)):210;
  view.addView(preview,new LinearLayout.LayoutParams(-1,dp(h)));help=text("게임 화면 공유를 시작하세요.",11,MUTED,false);view.addView(help);
  LinearLayout roster=card("상대 / 내 파티 · 확인 정보");team=col();ScrollView rosterScroll=new ScrollView(this);rosterScroll.addView(team);roster.addView(rosterScroll,new LinearLayout.LayoutParams(-1,wide?dp(h+18):-2));
  LinearLayout command=card("추천 행동 · 직접 클릭");recommend=text("분석 대기",20,GREEN,true);reason=text("매칭 후 분석 시작을 눌러주세요.",13,MUTED,false);command.addView(recommend);command.addView(reason);
  if(wide){LinearLayout upper=row();upper.setGravity(Gravity.TOP);upper.addView(view,new LinearLayout.LayoutParams(0,-2,2.2f));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-2,1.2f);rp.leftMargin=dp(8);upper.addView(roster,rp);content.addView(upper);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(8);content.addView(command,cp);}
  else{content.addView(view);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(8);content.addView(command,cp);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(8);content.addView(roster,rp);}
  content.addView(text("실제 조작: Android 분할화면 또는 게임 위 추천 HUD · 승인된 화면만 분석",11,MUTED,false));
  scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
  renderTeams(CaptureService.snapshot);
 }
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==301&&result==RESULT_OK&&data!=null){startForegroundService(new Intent(this,CaptureService.class).putExtra("code",result).putExtra("token",data));}}
}
