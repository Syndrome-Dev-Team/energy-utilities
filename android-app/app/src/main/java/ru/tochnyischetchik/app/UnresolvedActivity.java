package ru.tochnyischetchik.app;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;

public class UnresolvedActivity extends Activity {
    private static final String TOKEN="241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5";
    private final int BG=Color.rgb(14,21,18),CARD=Color.rgb(23,33,28),TEXT=Color.rgb(237,243,239),MUTED=Color.rgb(155,168,161),GREEN=Color.rgb(19,122,78);
    private LinearLayout list; private TextView count; private String server;
    @Override public void onCreate(Bundle state){super.onCreate(state);server=ServerConfig.base(this);getWindow().setStatusBarColor(CARD);ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(22),dp(16),dp(32));scroll.addView(root);root.addView(text("Неизвестные штрихкоды",24,TEXT,true));TextView subtitle=text("Сначала показаны коды, которые встречались чаще",13,MUTED,false);subtitle.setPadding(0,dp(4),0,dp(12));root.addView(subtitle);Button refresh=button("⟳ ОБНОВИТЬ СПИСОК",GREEN);refresh.setOnClickListener(v->load());root.addView(refresh);count=text("Загрузка…",12,MUTED,true);count.setPadding(0,dp(8),0,dp(8));root.addView(count);list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);root.addView(list);setContentView(scroll);load();}
    @Override protected void onResume(){super.onResume();if(list!=null)load();}
    private void load(){new Thread(()->{try{JSONObject unresolved=new JSONObject(get("/api/unresolved"));JSONArray conflicts=new JSONArray(get("/api/conflicts"));ArrayList<JSONObject> rows=new ArrayList<>();java.util.Iterator<String> keys=unresolved.keys();while(keys.hasNext()){JSONObject row=unresolved.getJSONObject(keys.next());if("pending".equals(row.optString("status")))rows.add(row);}Collections.sort(rows,(a,b)->Integer.compare(b.optInt("attempts"),a.optInt("attempts")));runOnUiThread(()->render(rows,conflicts));}catch(Exception e){runOnUiThread(()->{count.setText("Сервер недоступен");Toast.makeText(this,"Не удалось загрузить список",Toast.LENGTH_LONG).show();});}}).start();}
    private void render(ArrayList<JSONObject> rows,JSONArray conflicts){list.removeAllViews();count.setText("Ожидают заполнения: "+rows.size());for(JSONObject row:rows){String code=row.optString("barcode");int conflictCount=0;for(int i=0;i<conflicts.length();i++)if(code.equals(conflicts.optJSONObject(i).optString("barcode")))conflictCount++;LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(15),dp(14),dp(15),dp(14));card.setBackground(rounded(CARD,16,Color.rgb(42,57,49)));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.setMargins(0,0,0,dp(12));card.setLayoutParams(cp);card.addView(text(code,19,TEXT,true));card.addView(text("Сканирований: "+row.optInt("attempts")+" · Достоверность: не подтверждено",12,Color.rgb(238,174,64),true));if(conflictCount>0)card.addView(text("⚠ Обнаружено конфликтов: "+conflictCount,12,Color.rgb(235,100,86),true));Button google=button("ИСКАТЬ В GOOGLE",GREEN);google.setOnClickListener(v->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(row.optString("googleElectricalSearchUrl","https://www.google.com/search?q="+code)))));card.addView(google);LinearLayout actions=new LinearLayout(this);Button manual=button("ЗАПОЛНИТЬ",Color.rgb(45,78,64));Button face=button("СКАН ЛИЦА",Color.rgb(45,78,64));actions.addView(manual,new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(face,new LinearLayout.LayoutParams(0,dp(48),1));card.addView(actions);manual.setOnClickListener(v->openEditor(code,false));face.setOnClickListener(v->openEditor(code,true));Button auto=button("АВТОМАТИЧЕСКИ ПРОВЕРИТЬ ЕЩЁ РАЗ",Color.rgb(56,68,61));auto.setOnClickListener(v->retry(code));card.addView(auto);list.addView(card);}}
    private void openEditor(String code,boolean scanFront){Intent i=new Intent(this,DatabaseActivity.class);i.putExtra("editCode",code);i.putExtra("scanFront",scanFront);startActivity(i);}
    private void retry(String code){Toast.makeText(this,"Проверяю каталоги…",Toast.LENGTH_SHORT).show();new Thread(()->{try{JSONObject result=new JSONObject(get("/api/lookup/"+java.net.URLEncoder.encode(code,"UTF-8")));runOnUiThread(()->{if(result.optBoolean("found")){Toast.makeText(this,"Найдено автоматически",Toast.LENGTH_LONG).show();load();}else Toast.makeText(this,"Пока не найдено. Google-поиск готов.",Toast.LENGTH_LONG).show();});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Интернет-каталог временно недоступен",Toast.LENGTH_LONG).show());}}).start();}
    private String get(String path)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(server+path).openConnection();c.setRequestProperty("Authorization","Bearer "+TOKEN);c.setConnectTimeout(6000);c.setReadTimeout(20000);BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));StringBuilder out=new StringBuilder();String line;while((line=r.readLine())!=null)out.append(line);return out.toString();}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setPadding(0,dp(3),0,dp(5));return v;}
    private Button button(String s,int color){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setTextSize(12);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setGravity(Gravity.CENTER);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),rounded(color,12,color),null));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(50));p.setMargins(dp(2),dp(5),dp(2),0);b.setLayoutParams(p);return b;}
    private GradientDrawable rounded(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+.5f);}
}
