package com.rankone.mobile;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Button;
import org.json.JSONObject;
/** Local-only WebView with no Javascript interface, remote navigation or network. */
public final class PrecisionActivity extends Activity {
 private WebView web;
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff101827);
  Button close=new Button(this);close.setText("← 랭크 원 홈");close.setOnClickListener(v->finish());root.addView(close);
  web=new WebView(this);web.setBackgroundColor(0xff101827);root.addView(web,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));setContentView(root);
  WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setBlockNetworkLoads(true);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !r.getUrl().toString().startsWith("file:///android_asset/precision/");}
   @Override public void onPageFinished(WebView v,String url){String payload=getIntent().getStringExtra("teams");if(payload!=null&&url.equals("file:///android_asset/precision/index.html"))v.evaluateJavascript("if(window.rankOnePrefill)window.rankOnePrefill(JSON.parse("+JSONObject.quote(payload)+"));",null);}
  });
  web.loadUrl("file:///android_asset/precision/index.html");
 }
 @Override protected void onPause(){super.onPause();if(web!=null){web.evaluateJavascript("if(document.getElementById('pause')?.textContent==='일시정지')document.getElementById('pause').click();",null);web.onPause();web.pauseTimers();}}
 @Override protected void onResume(){super.onResume();if(web!=null){web.resumeTimers();web.onResume();}}
 @Override protected void onDestroy(){if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
