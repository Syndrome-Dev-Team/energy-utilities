package ru.tochnyischetchik.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class ManufacturerCatalogsActivity extends Activity {
    private final int BG=Color.rgb(14,21,18),CARD=Color.rgb(23,33,28),TEXT=Color.rgb(237,243,239),MUTED=Color.rgb(155,168,161),GREEN=Color.rgb(19,122,78);
    private EditText barcode;
    private final String[][] catalogs={
        {"IEK", "Автоматы, УЗО, силовое оборудование", "https://www.iek.ru/products/catalog/"},
        {"EKF", "Модульное и силовое оборудование", "https://ekfgroup.com/catalog/"},
        {"TDM Electric", "Низковольтная аппаратура", "https://tdme.ru/"},
        {"DEKraft", "Автоматические выключатели и защита", "https://www.dekraft.com/ru/"},
        {"Schneider Electric", "Каталог низковольтного оборудования", "https://www.se.com/ru/ru/work/products/"},
        {"ABB", "Модульные устройства System pro M", "https://new.abb.com/low-voltage/products/system-pro-m"},
        {"Legrand", "Электроустановочное и модульное оборудование", "https://www.legrand.com/"},
        {"CHINT", "Автоматы и промышленная аппаратура", "https://chint.ru/"},
        {"Энергомера", "Счётчики электрической энергии", "https://www.energomera.ru/ru/products/electricity-meters"},
        {"Инкотекс · Меркурий", "Приборы учёта электроэнергии", "https://www.incotexcom.ru/catalogue/"}
    };
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(CARD);ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(20),dp(16),dp(30));scroll.addView(root);root.addView(text("Каталоги производителей",24,TEXT,true));TextView sub=text("Официальные сайты автоматов и приборов учёта",13,MUTED,false);sub.setPadding(0,dp(4),0,dp(14));root.addView(sub);barcode=new EditText(this);barcode.setHint("Штрихкод или артикул");barcode.setText(getIntent().getStringExtra("barcode"));barcode.setTextColor(TEXT);barcode.setHintTextColor(MUTED);barcode.setSingleLine(true);barcode.setPadding(dp(14),0,dp(14),0);barcode.setBackground(rounded(Color.rgb(30,42,35),12,Color.rgb(57,75,65)));root.addView(barcode,new LinearLayout.LayoutParams(-1,dp(54)));TextView help=text("При открытии сайта код будет скопирован в буфер обмена.",12,MUTED,false);help.setPadding(0,dp(8),0,dp(14));root.addView(help);for(String[] item:catalogs)root.addView(catalogCard(item));setContentView(scroll);}
    private LinearLayout catalogCard(String[] item){LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(15),dp(13),dp(15),dp(13));card.setBackground(rounded(CARD,16,Color.rgb(42,57,49)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,dp(11));card.setLayoutParams(p);card.addView(text(item[0],17,TEXT,true));TextView description=text(item[1],12,MUTED,false);description.setPadding(0,dp(3),0,dp(8));card.addView(description);Button open=new Button(this);open.setText("Открыть официальный каталог");open.setAllCaps(false);open.setTextColor(Color.WHITE);open.setTypeface(Typeface.DEFAULT,Typeface.BOLD);open.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),rounded(GREEN,12,GREEN),null));open.setOnClickListener(v->open(item[2]));card.addView(open,new LinearLayout.LayoutParams(-1,dp(48)));return card;}
    private void open(String url){String code=barcode.getText().toString().trim();if(!code.isEmpty()){ClipboardManager clipboard=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);clipboard.setPrimaryClip(ClipData.newPlainText("Штрихкод",code));Toast.makeText(this,"Код скопирован: "+code,Toast.LENGTH_SHORT).show();}startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private GradientDrawable rounded(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
