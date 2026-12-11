package ru.tochnyischetchik.app;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

public class GoogleSearchActivity extends Activity {
    private final int BG=Color.rgb(14,21,18),GREEN=Color.rgb(19,122,78);
    private WebView web;private ProgressBar progress;private String barcode;
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(BG);barcode=getIntent().getStringExtra("barcode");if(barcode==null)barcode="";FrameLayout root=new FrameLayout(this);root.setBackgroundColor(BG);web=new WebView(this);WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setBuiltInZoomControls(true);settings.setDisplayZoomControls(false);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);if(android.os.Build.VERSION.SDK_INT>=26)settings.setSafeBrowsingEnabled(true);web.setWebViewClient(new WebViewClient(){@Override public void onPageFinished(WebView view,String url){progress.setVisibility(View.GONE);}});root.addView(web,new FrameLayout.LayoutParams(-1,-1));progress=new ProgressBar(this);FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.TOP|Gravity.CENTER_HORIZONTAL);pp.topMargin=dp(12);root.addView(progress,pp);Button close=floating("×",Color.rgb(58,70,63));FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(dp(52),dp(52),Gravity.TOP|Gravity.START);cp.setMargins(dp(14),dp(12),0,0);root.addView(close,cp);close.setOnClickListener(v->finish());Button capture=floating("▣  РАСПОЗНАТЬ ЭКРАН",GREEN);FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(dp(210),dp(58),Gravity.BOTTOM|Gravity.END);fp.setMargins(0,0,dp(18),dp(24));root.addView(capture,fp);capture.setOnClickListener(v->captureAndRecognize(capture));setContentView(root);String url=getIntent().getStringExtra("url");if(url==null||!url.startsWith("https://www.google.com/"))url="https://www.google.com/search?q="+android.net.Uri.encode(barcode);web.loadUrl(url);}
    private void captureAndRecognize(Button button){if(web.getWidth()<1||web.getHeight()<1)return;button.setEnabled(false);button.setText("Распознаю…");Bitmap bitmap=Bitmap.createBitmap(web.getWidth(),web.getHeight(),Bitmap.Config.ARGB_8888);web.draw(new Canvas(bitmap));TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener(result->{button.setEnabled(true);button.setText("▣  РАСПОЗНАТЬ ЭКРАН");String raw=result.getText().trim();if(raw.isEmpty()){Toast.makeText(this,"Текст на экране не распознан",Toast.LENGTH_LONG).show();return;}Intent editor=new Intent(this,DatabaseActivity.class);editor.putExtra("editCode",barcode);editor.putExtra("ocrText",raw);startActivity(editor);}).addOnFailureListener(error->{button.setEnabled(true);button.setText("▣  РАСПОЗНАТЬ ЭКРАН");Toast.makeText(this,"Не удалось распознать экран",Toast.LENGTH_LONG).show();});}
    @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){if(web!=null){web.stopLoading();web.destroy();}super.onDestroy();}
    private Button floating(String title,int color){Button b=new Button(this);b.setText(title);b.setTextColor(Color.WHITE);b.setTextSize(13);b.setAllCaps(false);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setElevation(dp(10));b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),rounded(color,18,color),null));return b;}
    private GradientDrawable rounded(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}
