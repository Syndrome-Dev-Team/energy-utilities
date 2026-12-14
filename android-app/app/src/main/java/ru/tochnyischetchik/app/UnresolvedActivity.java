package ru.tochnyischetchik.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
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

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;

public class UnresolvedActivity extends Activity {
    private final int BG=Color.rgb(14,21,18),CARD=Color.rgb(23,33,28),TEXT=Color.rgb(237,243,239),MUTED=Color.rgb(155,168,161),GREEN=Color.rgb(19,122,78);
    private LinearLayout list;
    private TextView count;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=AppPreferences.get(this);
        getWindow().setStatusBarColor(CARD);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(22),dp(16),dp(32));scroll.addView(root);
        root.addView(text("Неизвестные штрихкоды",24,TEXT,true));
        TextView subtitle=text("Очередь хранится на этом телефоне и сверяется с GitHub",13,MUTED,false);subtitle.setPadding(0,dp(4),0,dp(12));root.addView(subtitle);
        Button refresh=button("⟳ ОБНОВИТЬ СПИСОК",GREEN);refresh.setOnClickListener(v->load());root.addView(refresh);
        count=text("Загрузка…",12,MUTED,true);count.setPadding(0,dp(8),0,dp(8));root.addView(count);
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);root.addView(list);setContentView(scroll);load();
    }

    @Override protected void onResume(){super.onResume();if(list!=null)load();}

    private void load(){
        ArrayList<JSONObject> rows=new ArrayList<>();
        for(String key:prefs.getAll().keySet()){
            if(!key.startsWith("pending_lookup_"))continue;
            String code=key.substring("pending_lookup_".length());
            try{rows.add(new JSONObject().put("barcode",code).put("attempts",prefs.getInt("lookup_attempts_"+code,1)).put("googleElectricalSearchUrl","https://www.google.com/search?q="+Uri.encode(code+" электрооборудование автоматический выключатель")));}catch(Exception ignored){}
        }
        Collections.sort(rows,(a,b)->Integer.compare(b.optInt("attempts"),a.optInt("attempts")));
        render(rows);
    }

    private void render(ArrayList<JSONObject> rows){
        list.removeAllViews();count.setText("В очереди на этом телефоне: "+rows.size());
        if(rows.isEmpty()){TextView empty=text("Все коды либо найдены, либо ещё не сканировались.",14,MUTED,false);empty.setPadding(0,dp(20),0,0);list.addView(empty);return;}
        for(JSONObject row:rows){
            String code=row.optString("barcode");
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(15),dp(14),dp(15),dp(14));card.setBackground(rounded(CARD,16,Color.rgb(42,57,49)));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.setMargins(0,0,0,dp(12));card.setLayoutParams(cp);
            card.addView(text(code,19,TEXT,true));card.addView(text("Попыток поиска: "+row.optInt("attempts"),12,Color.rgb(238,174,64),true));
            Button google=button("ИСКАТЬ В GOOGLE",GREEN);google.setOnClickListener(v->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(row.optString("googleElectricalSearchUrl")))));card.addView(google);
            LinearLayout actions=new LinearLayout(this);Button manual=button("ЗАПОЛНИТЬ",Color.rgb(45,78,64));Button retry=button("ПРОВЕРИТЬ GITHUB",Color.rgb(56,68,61));
            actions.addView(manual,new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(retry,new LinearLayout.LayoutParams(0,dp(48),1));card.addView(actions);
            manual.setOnClickListener(v->openEditor(code,false));retry.setOnClickListener(v->retry(code));list.addView(card);
        }
    }

    private void openEditor(String code,boolean scanFront){Intent i=new Intent(this,DatabaseActivity.class);i.putExtra("editCode",code);i.putExtra("scanFront",scanFront);startActivity(i);}

    private void retry(String code){
        Toast.makeText(this,"Проверяю каталог GitHub…",Toast.LENGTH_SHORT).show();
        new Thread(()->{try{
            JSONObject device=GitHubCatalog.lookup(this,code);
            if(device!=null){prefs.edit().putString("device_"+code,device.toString()).remove("pending_lookup_"+code).remove("lookup_attempts_"+code).remove("hidden_remote_"+code).apply();runOnUiThread(()->{Toast.makeText(this,"Найдено в каталоге GitHub",Toast.LENGTH_LONG).show();load();});}
            else{prefs.edit().putInt("lookup_attempts_"+code,prefs.getInt("lookup_attempts_"+code,0)+1).apply();runOnUiThread(()->Toast.makeText(this,"Код пока отсутствует в каталоге GitHub",Toast.LENGTH_LONG).show());}
        }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Каталог GitHub временно недоступен",Toast.LENGTH_LONG).show());}}).start();
    }

    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setPadding(0,dp(3),0,dp(5));return v;}
    private Button button(String s,int color){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setTextSize(12);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setGravity(Gravity.CENTER);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),rounded(color,12,color),null));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(50));p.setMargins(dp(2),dp(5),dp(2),0);b.setLayoutParams(p);return b;}
    private GradientDrawable rounded(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+.5f);}
}
