package ru.tochnyischetchik.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;

import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends Activity {
    private static final int CAMERA_PERMISSION_REQUEST = 501;
    private static final int INSTALL_PERMISSION_REQUEST = 502;
    private static final int VOICE_PHONE_REQUEST = 503;
    private static final int CALL_PHONE_PERMISSION_REQUEST = 504;
    private String SERVER;
    private static final String SYNC_TOKEN="241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5";
    private final int GREEN = Color.rgb(19, 122, 78);
    private final int INK = Color.rgb(23, 33, 28);
    private final int TEXT = Color.rgb(237, 243, 239);
    private final int MUTED = Color.rgb(155, 168, 161);
    private EditText meter, pulses, seconds, constant, voltage, current, tolerance, ratedPower, ratedVoltage, ratedCos;
    private TextView deviceInfo;
    private Button saveDevice;
    private TextView syncStatus;
    private TextView breakerResult;
    private EditText phoneNumber;
    private boolean ratedThreePhase=false;
    private long timerStartedAt=0;
    private final Handler timerHandler=new Handler();
    private TextView timerDisplay;
    private Button timerStartStop;
    private File pendingApk;
    private String pendingCallNumber;
    private LinearLayout updateBanner;
    private TextView updateBannerText;
    private Button updateInstallButton;
    private boolean updateCheckRunning=false,updateDownloading=false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        SERVER=ServerConfig.base(this);
        getWindow().setStatusBarColor(INK);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(14,21,18));
        LinearLayout root = column(16);
        root.setPadding(dp(16), dp(22), dp(16), dp(36));
        ViewCompat.setOnApplyWindowInsetsListener(root,(view,insets)->{
            Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(dp(16),dp(22)+bars.top,dp(16),dp(36)+bars.bottom);
            return insets;
        });
        scroll.addView(root);

        TextView badge = text("⚡  УТИЛИТЫ ЭЛЕКТРИКА  ·  v3.25", 12, GREEN, true);
        badge.setPadding(0,0,0,dp(12));
        root.addView(badge);
        updateBanner=card();updateBanner.setBackground(rounded(Color.rgb(63,48,19),16,Color.rgb(225,158,40)));updateBannerText=text("Доступно обновление",15,Color.rgb(255,224,151),true);updateBanner.addView(updateBannerText);updateInstallButton=button("ПОДГОТОВКА ОБНОВЛЕНИЯ…",Color.rgb(177,112,24));updateInstallButton.setEnabled(false);updateBanner.addView(updateInstallButton);updateBanner.setVisibility(View.GONE);root.addView(updateBanner);
        LinearLayout tabs=new LinearLayout(this);tabs.setOrientation(LinearLayout.HORIZONTAL);tabs.setPadding(dp(4),dp(4),dp(4),dp(4));tabs.setBackground(rounded(Color.rgb(23,33,28),16,Color.rgb(42,57,49)));Button tabCalc=navButton("Расчёт"),tabScan=navButton("Сканер"),tabOrders=navButton("Заявки"),tabMap=navButton("Карта"),tabCall=navButton("Звонок"),tabGuide=navButton("Справка"),tabService=navButton("Сервис");tabs.addView(tabCalc);tabs.addView(tabScan);tabs.addView(tabOrders);tabs.addView(tabMap);tabs.addView(tabCall);tabs.addView(tabGuide);tabs.addView(tabService);root.addView(tabs);
        LinearLayout calcSection=column(0),scanSection=column(0),callSection=column(0),guideSection=column(0),serviceSection=column(0);root.addView(calcSection);root.addView(scanSection);root.addView(callSection);root.addView(guideSection);root.addView(serviceSection);scanSection.setVisibility(View.GONE);callSection.setVisibility(View.GONE);guideSection.setVisibility(View.GONE);serviceSection.setVisibility(View.GONE);tabCalc.setBackground(ripple(GREEN));
        LinearLayout[] mainSections=new LinearLayout[]{calcSection,scanSection,callSection,guideSection,serviceSection};Button[] mainTabs=new Button[]{tabCalc,tabScan,tabCall,tabGuide,tabService};tabCalc.setOnClickListener(v->selectSection(calcSection,mainSections,mainTabs,tabCalc));tabScan.setOnClickListener(v->selectSection(scanSection,mainSections,mainTabs,tabScan));tabOrders.setOnClickListener(v->startActivity(new Intent(this,WorkOrdersActivity.class)));tabMap.setOnClickListener(v->startActivity(new Intent(this,OfflineMapActivity.class)));tabCall.setOnClickListener(v->selectSection(callSection,mainSections,mainTabs,tabCall));tabGuide.setOnClickListener(v->selectSection(guideSection,mainSections,mainTabs,tabGuide));tabService.setOnClickListener(v->selectSection(serviceSection,mainSections,mainTabs,tabService));

        guideSection.addView(sectionHeader("Справочник", "Нажмите на раздел, чтобы раскрыть памятку"));
        guideSection.addView(guideTopic("Как провести измерение","Пошаговая проверка счётчика в приложении","ПОДГОТОВКА\nПонадобятся проверочная нагрузка с постоянной мощностью, мультиметр или токовые клещи и доступ к светодиоду импульсов. На лицевой панели счётчика найдите постоянную K — например 2000 imp/kWh — и внесите её в приложение.\n\n1. ПОЛНОСТЬЮ УБЕРИТЕ НАГРУЗКУ\nОтключите все потребители после проверяемого счётчика. Убедитесь, что случайно не остались включены холодильник, бойлер, зарядные устройства, освещение и другие линии. Светодиод счётчика должен перестать часто мигать.\n\n2. ВКЛЮЧИТЕ ТОЛЬКО ПРОВЕРОЧНУЮ НАГРУЗКУ\nПодключите один стабильный потребитель, лучше активную нагрузку без регулятора мощности. Дождитесь устойчивой работы. Во время всех последующих измерений другие приборы не включайте.\n\n3. ИЗМЕРЬТЕ ИМПУЛЬСЫ И ВРЕМЯ\nВ поле «Количество импульсов» укажите, например, 10. Нажмите «Старт» на опорном мигании — это отметка 0. Отсчитайте 10 следующих миганий и на десятом нажмите «Стоп». Приложение автоматически перенесёт секунды в поле «Время замера».\n\n4. ИЗМЕРЬТЕ ТОК НАГРУЗКИ\nТоковыми клещами измерьте ток только одного проводника проверочной нагрузки. Если клещи обхватят одновременно фазу и нейтраль, показание будет неправильным. Запишите значение в амперах в поле «Ток нагрузки».\n\n5. ИЗМЕРЬТЕ НАПРЯЖЕНИЕ\nМультиметром измерьте фактическое напряжение во время работы той же нагрузки и внесите его в поле «Напряжение». Не подставляйте условные 220 В, если доступно реальное измерение.\n\n6. УКАЖИТЕ ДОПУСК\nВведите класс точности или допустимую погрешность из паспорта счётчика. Если значение неизвестно, результат используйте только как ориентировочный.\n\n7. ПРОВЕДИТЕ РАСЧЁТ\nПроверьте введённые значения и нажмите «Проверить счётчик». Приложение сравнит мощность по импульсам с мощностью U × I и покажет погрешность во всплывающем окне.\n\n8. ПОВТОРИТЕ ПРОВЕРКУ\nСделайте 2–3 замера. Если результаты сильно отличаются, увеличьте число импульсов и проверьте стабильность нагрузки.\n\nВажно: не вскрывайте пломбы и крышки счётчика, не касайтесь токоведущих частей. Для официального заключения требуется аккредитованная поверка.",true));
        guideSection.addView(guideTopic("Автоматы","Номиналы и характеристики расцепления","Стандартный ряд:\n6 · 10 · 16 · 20 · 25 · 32 · 40 · 50 · 63 · 80 · 100 · 125 · 160 А\n\nB: магнитное срабатывание примерно 3–5 × In\nC: примерно 5–10 × In — распространённый бытовой вариант\nD: примерно 10–20 × In — большие пусковые токи\n\nНоминал автомата выбирают по допустимому току кабеля, а не только по мощности нагрузки.",false));
        guideSection.addView(guideTopic("УЗО и АВДТ","Ток утечки и тип устройства","10 мА — отдельные особо чувствительные линии\n30 мА — защита человека\n100/300 мА — противопожарная защита, не заменяет 30 мА\n\nAC — переменный синусоидальный ток утечки\nA — переменный и пульсирующий постоянный\nF/B — нагрузки с преобразователями частоты и сложной электроникой\n\nУЗО не защищает от перегрузки: перед ним нужен автомат. АВДТ объединяет обе защиты.",false));
        guideSection.addView(guideTopic("Цвета проводов","PE, N, PEN и фазные жилы","PE — жёлто-зелёный, защитный проводник\nN — синий или голубой, нейтраль\nPEN — жёлто-зелёный с синей маркировкой на концах\nL1/L2/L3 — обычно коричневый, чёрный и серый\n\nЦвет — только подсказка. Перед работой обязательно проверить назначение жил измерительным прибором.",false));
        guideSection.addView(guideTopic("Степень защиты IP","Первая цифра — пыль, вторая — вода","IP20 — защита от прикосновения пальцем, без защиты от воды\nIP44 — от частиц более 1 мм и брызг\nIP54 — ограниченное проникновение пыли и брызги\nIP65 — пыленепроницаемость и струи воды\nIP67 — пыль и временное погружение\n\nУсловия монтажа и требования производителя важнее краткой расшифровки.",false));
        guideSection.addView(guideTopic("Основные формулы","Ток, мощность, энергия и счётчик","1 фаза:  I = P ÷ (U × cosφ)\n3 фазы:  I = P ÷ (√3 × U × cosφ)\nАктивная нагрузка:  P = U × I\nЭнергия:  W = P × t\nСопротивление:  R = U ÷ I\nПадение напряжения:  ΔU = I × Rлинии\nПо импульсам:  P = 3600 × n ÷ (K × t), кВт\nПогрешность:  (Pсч − Pнагр) ÷ Pнагр × 100%\n\nP — Вт, U — В, I — А, t — с, K — имп/кВт·ч.",false));
        guideSection.addView(guideTopic("Безопасная проверка","Короткая последовательность перед работой","1. Определить цепь и возможные обратные питания.\n2. Отключить питание штатным аппаратом.\n3. Исключить случайное повторное включение.\n4. Проверить указатель напряжения на заведомо рабочем источнике.\n5. Проверить отсутствие напряжения на всех проводниках.\n6. Повторно проверить указатель.\n\nНе работайте под напряжением без допуска, средств защиты и утверждённой процедуры.",false));
        serviceSection.addView(sectionHeader("Сервис", "Синхронизация, обновления и состояние сервера"));
        Button sync=button("⟳  Синхронизация и обновления",GREEN);sync.setOnClickListener(v->syncNow(true));serviceSection.addView(sync);
        syncStatus=text("База доступна автономно",12,MUTED,false);syncStatus.setGravity(Gravity.CENTER);syncStatus.setPadding(0,0,0,dp(8));serviceSection.addView(syncStatus);
        Button database=button("☰  Полный доступ к базе",Color.rgb(45,78,64));database.setOnClickListener(v->startActivity(new Intent(this,DatabaseActivity.class)));serviceSection.addView(database);
        Button catalogs=button("Официальные каталоги производителей",Color.rgb(45,78,64));catalogs.setOnClickListener(v->{Intent i=new Intent(this,ManufacturerCatalogsActivity.class);i.putExtra("barcode",meter==null?"":meter.getText().toString().trim());startActivity(i);});serviceSection.addView(catalogs);
        Button unresolved=button("⚠  Неизвестные штрихкоды",Color.rgb(135,83,34));unresolved.setOnClickListener(v->startActivity(new Intent(this,UnresolvedActivity.class)));serviceSection.addView(unresolved);
        callSection.addView(sectionHeader("Быстрый звонок","Прямой вызов с кодом +7 949"));LinearLayout callCard=card();callCard.addView(sectionTitle("☎","Номер телефона","Код +7 949 подставляется автоматически"));phoneNumber=input("Номер телефона",false,"+7 949 ");phoneNumber.setInputType(InputType.TYPE_CLASS_PHONE);callCard.addView(phoneNumber);LinearLayout callActions=new LinearLayout(this);Button voicePhone=button("🎙  ГОЛОСОМ",Color.rgb(45,78,64)),dialPhone=button("☎  ПОЗВОНИТЬ",GREEN);callActions.addView(voicePhone,new LinearLayout.LayoutParams(0,dp(54),1));callActions.addView(dialPhone,new LinearLayout.LayoutParams(0,dp(54),1));callCard.addView(callActions);callCard.addView(hint("Кнопка «Позвонить» сразу начинает вызов. При первом запуске Android запросит разрешение на звонки."));voicePhone.setOnClickListener(v->startPhoneVoiceInput());dialPhone.setOnClickListener(v->openDialer());callSection.addView(callCard);
        PeriodicWorkRequest work=new PeriodicWorkRequest.Builder(SyncWorker.class,15,TimeUnit.MINUTES).build();
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("electrician-sync",ExistingPeriodicWorkPolicy.UPDATE,work);
        syncNow(false);
        migrateState();

        scanSection.addView(sectionHeader("Сканер", "Штрихкоды, интернет-поиск и история"));LinearLayout meterCard = card();
        meterCard.addView(label("Номер счётчика"));
        meter = input("Введите или отсканируйте", false, ""); meterCard.addView(meter);
        Button scan = button("▣  УМНЫЙ СКАНЕР", GREEN); scan.setOnClickListener(v -> scanBarcode()); meterCard.addView(scan);
        Button search = button("НАЙТИ В БАЗЕ", GREEN); search.setOnClickListener(v -> lookupBarcode(meter.getText().toString().trim())); meterCard.addView(search);
        Button recent = button("ИСТОРИЯ СКАНИРОВАНИЯ", Color.rgb(45,78,64)); recent.setOnClickListener(v -> showRecentCodes()); meterCard.addView(recent);
        deviceInfo = text("", 13, TEXT, false); deviceInfo.setPadding(dp(10),dp(8),dp(10),dp(8)); deviceInfo.setVisibility(View.GONE); meterCard.addView(deviceInfo);
        saveDevice = button("ДОБАВИТЬ / ИЗМЕНИТЬ В БАЗЕ", Color.rgb(78,89,82)); saveDevice.setVisibility(View.GONE); saveDevice.setOnClickListener(v -> showDeviceEditor()); meterCard.addView(saveDevice);
        scanSection.addView(meterCard);

        calcSection.addView(sectionHeader("Расчёт", "Проверка правильности работы электросчётчика"));LinearLayout pulseCard = card();
        pulseCard.addView(sectionTitle("1", "Импульсы счётчика", "Посчитайте мигания светодиода"));
        pulses = addField(pulseCard, "Количество импульсов", "10", "имп");
        seconds = addField(pulseCard, "Время замера", "93", "сек");
        timerDisplay=text("00,0 сек",28,TEXT,true);timerDisplay.setGravity(Gravity.CENTER);timerDisplay.setPadding(0,dp(12),0,0);pulseCard.addView(timerDisplay);
        timerStartStop=button("▶  СТАРТ НА ОПОРНОМ ИМПУЛЬСЕ",GREEN);timerStartStop.setOnClickListener(v->togglePulseTimer());pulseCard.addView(timerStartStop);
        Button timerReset=button("СБРОСИТЬ ТАЙМЕР",Color.rgb(45,78,64));timerReset.setOnClickListener(v->resetPulseTimer());pulseCard.addView(timerReset);
        pulseCard.addView(hint("Стартуйте на отметке 0, затем отсчитайте указанное число следующих импульсов и остановите таймер. Время подставится автоматически."));
        constant = addField(pulseCard, "Постоянная счётчика", "2000", "имп/кВт·ч");
        pulseCard.addView(hint("Значение, например 2000 imp/kWh, указано на лицевой панели счётчика."));
        calcSection.addView(pulseCard);

        LinearLayout loadCard = card();
        loadCard.addView(sectionTitle("2", "Контрольная нагрузка", "Измеренные напряжение и ток"));
        voltage = addField(loadCard, "Напряжение", "200", "В");
        current = addField(loadCard, "Ток нагрузки", "0,96", "А");
        loadCard.addView(hint("Отключите остальные приборы. Для активной нагрузки мощность равна напряжению × току."));
        calcSection.addView(loadCard);

        LinearLayout toleranceCard = card();
        toleranceCard.addView(sectionTitle("3", "Допустимая погрешность", "Класс точности счётчика"));
        tolerance = addField(toleranceCard, "Допуск", "2", "%"); calcSection.addView(toleranceCard);

        Button calculate = button("Проверить счётчик", GREEN); calculate.setOnClickListener(v -> calculate()); calcSection.addView(calculate);

        LinearLayout breakerCard=card();breakerCard.addView(sectionTitle("4","Автомат по мощности","Выберите напряжение сети"));LinearLayout phaseButtons=new LinearLayout(this);Button onePhase=button("220 В",GREEN),threePhase=button("380 В",Color.rgb(45,78,64));phaseButtons.addView(onePhase,new LinearLayout.LayoutParams(0,dp(54),1));phaseButtons.addView(threePhase,new LinearLayout.LayoutParams(0,dp(54),1));breakerCard.addView(phaseButtons);breakerCard.addView(hint("220 В — одна фаза · 380 В — три фазы"));ratedPower=addField(breakerCard,"Мощность","5","кВт");ratedVoltage=new EditText(this);ratedVoltage.setText("220");ratedCos=addField(breakerCard,"Коэффициент мощности cosφ","0,92","");onePhase.setOnClickListener(v->{ratedThreePhase=false;ratedVoltage.setText("220");onePhase.setBackground(ripple(GREEN));threePhase.setBackground(ripple(Color.rgb(45,78,64)));breakerResult.setText("");});threePhase.setOnClickListener(v->{ratedThreePhase=true;ratedVoltage.setText("380");threePhase.setBackground(ripple(GREEN));onePhase.setBackground(ripple(Color.rgb(45,78,64)));breakerResult.setText("");});Button rate=button("РАССЧИТАТЬ НОМИНАЛ",GREEN);rate.setOnClickListener(v->calculateBreaker());breakerCard.addView(rate);breakerResult=text("",15,TEXT,true);breakerResult.setPadding(dp(12),dp(10),dp(12),dp(10));breakerCard.addView(breakerResult);breakerCard.addView(hint("Автомат защищает кабель. Проверьте допустимый ток сечения, способ прокладки и пусковые токи нагрузки."));calcSection.addView(breakerCard);

        TextView warning = text("Расчёт носит справочный характер. Для официальной поверки обратитесь в аккредитованную организацию.", 11, MUTED, false);
        warning.setGravity(Gravity.CENTER); warning.setPadding(dp(8), dp(16), dp(8), 0); calcSection.addView(warning);
        setContentView(scroll);
        checkUpdate();
    }

    @Override protected void onResume(){super.onResume();if(updateBanner!=null)checkUpdate();}

    private final Runnable timerTick=new Runnable(){@Override public void run(){if(timerStartedAt==0)return;double elapsed=(SystemClock.elapsedRealtime()-timerStartedAt)/1000d;timerDisplay.setText(format(elapsed)+" сек");timerHandler.postDelayed(this,100);}};

    private void togglePulseTimer(){
        if(timerStartedAt==0){timerStartedAt=SystemClock.elapsedRealtime();timerDisplay.setText("0,0 сек");timerStartStop.setText("■  СТОП ПОСЛЕ "+pulses.getText().toString().trim()+" ИМПУЛЬСОВ");timerStartStop.setBackground(ripple(Color.rgb(177,67,51)));timerHandler.post(timerTick);}
        else{double elapsed=(SystemClock.elapsedRealtime()-timerStartedAt)/1000d;timerHandler.removeCallbacks(timerTick);timerStartedAt=0;seconds.setText(format(elapsed));timerDisplay.setText(format(elapsed)+" сек");timerStartStop.setText("▶  СТАРТ НА ОПОРНОМ ИМПУЛЬСЕ");timerStartStop.setBackground(ripple(GREEN));validateMeasurementFields(false);}
    }

    private void resetPulseTimer(){timerHandler.removeCallbacks(timerTick);timerStartedAt=0;timerDisplay.setText("00,0 сек");timerStartStop.setText("▶  СТАРТ НА ОПОРНОМ ИМПУЛЬСЕ");timerStartStop.setBackground(ripple(GREEN));}

    @Override protected void onDestroy(){timerHandler.removeCallbacks(timerTick);super.onDestroy();}

    private void calculate() {
        try {
            if(!validateMeasurementFields(true))return;
            double count=num(pulses), time=num(seconds), k=num(constant), u=num(voltage), i=num(current), allowed=num(tolerance);
            double meterWatts=3600000d*count/(k*time);
            double loadWatts=u*i;
            double error=(meterWatts-loadWatts)/loadWatts*100d;
            boolean ok=Math.abs(error)<=allowed;
            boolean suspicious=Math.abs(error)>50||meterWatts>100000||loadWatts>100000;
            String resultTitle=suspicious ? "⚠  Проверьте исходные данные" : ok ? "✓  В пределах нормы" : "!  Погрешность выше нормы";
            String resultText="Погрешность:  "+(error>0?"+":"")+format(error)+" %\n\nПо нагрузке U × I:  "+format(loadWatts)+" Вт\nПо импульсам:  "+format(meterWatts)+" Вт\n\nФормула:\n(3600 × "+format(count)+") ÷ ("+format(k)+" × "+format(time)+") = "+format(meterWatts/1000d)+" кВт\n"+format(u)+" В × "+format(i)+" А = "+format(loadWatts)+" Вт";
            int resultColor=suspicious?Color.rgb(201,139,42):ok?GREEN:Color.rgb(183,64,50);
            showMeterResult(resultTitle,resultText,resultColor);
        } catch(Exception ex) { Toast.makeText(this,"Проверьте введённые значения",Toast.LENGTH_SHORT).show(); }
    }

    private void showMeterResult(String title,String details,int accent){
        LinearLayout content=column(0);content.setPadding(dp(20),dp(8),dp(20),dp(6));
        TextView heading=text(title,18,accent,true);heading.setPadding(0,dp(6),0,dp(16));content.addView(heading);
        TextView body=text(details,15,TEXT,false);body.setLineSpacing(dp(5),1f);body.setPadding(dp(14),dp(14),dp(14),dp(14));body.setBackground(rounded(Color.rgb(30,42,35),12,accent));content.addView(body);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Результат проверки счётчика").setView(content).setPositiveButton("Закрыть",null).create();
        dialog.setOnShowListener(ignored->{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(accent);if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(rounded(Color.rgb(23,33,28),20,Color.rgb(57,75,65)));});
        dialog.show();
    }

    private boolean validateMeasurementFields(boolean notify){
        EditText[] fields=new EditText[]{pulses,seconds,constant,voltage,current,tolerance};for(EditText field:fields)normalField(field);
        boolean valid=true;
        valid&=checkRange(pulses,1,10000,"Количество импульсов должно быть от 1 до 10 000");
        valid&=checkRange(seconds,0.1,86400,"Время должно быть от 0,1 сек до 24 часов");
        valid&=checkRange(constant,1,100000,"Проверьте постоянную счётчика");
        valid&=checkRange(voltage,80,500,"Подозрительное напряжение: допустимо 80–500 В");
        valid&=checkRange(current,0.001,1000,"Проверьте ток нагрузки");
        valid&=checkRange(tolerance,0.01,100,"Допуск должен быть от 0,01 до 100 %");
        if(valid){double u=num(voltage),time=num(seconds);if((u<180||u>260)||(time<1||time>3600)){if(u<180||u>260)warningField(voltage,"Значение необычно для сети 220 В");if(time<1||time>3600)warningField(seconds,"Проверьте время замера");if(notify)Toast.makeText(this,"Жёлтые поля содержат необычные значения — проверьте их",Toast.LENGTH_LONG).show();}}
        else if(notify)Toast.makeText(this,"Исправьте поля, выделенные красным",Toast.LENGTH_LONG).show();
        return valid;
    }

    private boolean checkRange(EditText field,double min,double max,String message){try{double value=num(field);if(value<min||value>max)throw new Exception();return true;}catch(Exception ex){field.setError(message);field.setBackground(rounded(Color.rgb(67,31,29),12,Color.rgb(206,74,59)));return false;}}
    private void warningField(EditText field,String message){field.setError(message);field.setBackground(rounded(Color.rgb(61,51,24),12,Color.rgb(201,139,42)));}
    private void normalField(EditText field){field.setError(null);field.setBackground(rounded(Color.rgb(30,42,35),12,Color.rgb(57,75,65)));}

    private void calculateBreaker() {
        try {
            double power=num(ratedPower), u=num(ratedVoltage), cos=num(ratedCos);
            if(power<=0||power>30||u<=0||cos<=0||cos>1) throw new IllegalArgumentException();
            double watts=power*1000d;
            double amps=ratedThreePhase ? watts/(Math.sqrt(3d)*u*cos) : watts/(u*cos);
            String breaker=recommendedBreaker(power,ratedThreePhase);
            String formula=ratedThreePhase
                    ? format(watts)+" ÷ (√3 × "+format(u)+" × "+format(cos)+")"
                    : format(watts)+" ÷ ("+format(u)+" × "+format(cos)+")";
            breakerResult.setText("Расчётный ток:  "+format(amps)+" А\nРекомендуемый автомат:  "+breaker+"\nФормула:  "+formula);
            breakerResult.setBackground(rounded(Color.rgb(17,63,42),14,GREEN));
        } catch(Exception ex) {
            Toast.makeText(this,"Введите мощность от 0 до 30 кВт, напряжение и cosφ от 0 до 1",Toast.LENGTH_LONG).show();
        }
    }

    private String recommendedBreaker(double power, boolean threePhase) {
        double[] limits=threePhase
                ? new double[]{3,5.5,8.5,11,15,18,24,30}
                : new double[]{1,2,3,4,5,6,8,10,12,15,20,25,30};
        int[] ratings=threePhase
                ? new int[]{6,10,16,20,25,32,40,50}
                : new int[]{6,10,16,20,25,32,40,50,63,80,100,125,160};
        for(int index=0;index<limits.length;index++) if(power<=limits[index]) return "C"+ratings[index];
        throw new IllegalArgumentException();
    }

    private void scanBarcode() {
        if (android.os.Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST);
            return;
        }
        launchScanner();
    }

    private void launchScanner() {
        try {
            IntentIntegrator integrator=new IntentIntegrator(this);
            integrator.setCaptureActivity(BarcodeCaptureActivity.class);
            integrator.setPrompt("Наведите камеру на штрих-код счётчика");
            integrator.setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES);
            integrator.setBeepEnabled(true);
            integrator.setOrientationLocked(true);
            integrator.initiateScan();
        } catch (Exception error) {
            Toast.makeText(this,"Не удалось открыть камеру. Проверьте разрешение.",Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==CAMERA_PERMISSION_REQUEST) {
            if(grantResults.length>0 && grantResults[0]==PackageManager.PERMISSION_GRANTED) launchScanner();
            else Toast.makeText(this,"Для сканирования разрешите доступ к камере",Toast.LENGTH_LONG).show();
        }
        if(requestCode==CALL_PHONE_PERMISSION_REQUEST){
            if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED&&pendingCallNumber!=null)performDirectCall(pendingCallNumber);
            else Toast.makeText(this,"Для прямого вызова разрешите приложению совершать звонки",Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,android.content.Intent data){
        if(requestCode==INSTALL_PERMISSION_REQUEST){if(pendingApk!=null&&getPackageManager().canRequestPackageInstalls())installApk(pendingApk);else Toast.makeText(this,"Разрешите установку обновлений для приложения",Toast.LENGTH_LONG).show();return;}
        if(requestCode==VOICE_PHONE_REQUEST){if(resultCode==RESULT_OK&&data!=null){java.util.ArrayList<String> variants=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(variants!=null&&!variants.isEmpty())phoneNumber.setText(formatPhoneNumber(variants.get(0)));}return;}
        IntentResult result=IntentIntegrator.parseActivityResult(requestCode,resultCode,data);
        if(result!=null){if(result.getContents()!=null){String code=result.getContents().trim();saveRecentCode(code);meter.setText(code);lookupBarcode(code);}return;}
        super.onActivityResult(requestCode,resultCode,data);
    }

    private void startPhoneVoiceInput(){try{Intent voice=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);voice.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);voice.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU");voice.putExtra(RecognizerIntent.EXTRA_PROMPT,"Назовите номер телефона");startActivityForResult(voice,VOICE_PHONE_REQUEST);}catch(Exception ex){Toast.makeText(this,"Голосовой ввод недоступен на этом устройстве",Toast.LENGTH_LONG).show();}}
    private String formatPhoneNumber(String raw){String spoken=raw.toLowerCase(Locale.ROOT).replace("ноль","0").replace("один","1").replace("два","2").replace("три","3").replace("четыре","4").replace("пять","5").replace("шесть","6").replace("семь","7").replace("восемь","8").replace("девять","9");String digits=spoken.replaceAll("\\D","");if(digits.startsWith("8")&&digits.length()==11)digits="7"+digits.substring(1);if(digits.startsWith("7949"))return "+"+digits;if(digits.startsWith("949"))return "+7"+digits;if(digits.startsWith("7")&&digits.length()>=10)return "+"+digits;return "+7949"+digits;}
    private void openDialer(){String formatted=formatPhoneNumber(phoneNumber.getText().toString());String digits=formatted.replaceAll("\\D","");if(digits.length()<11){phoneNumber.setError("Введите полный номер телефона");Toast.makeText(this,"Не хватает цифр номера",Toast.LENGTH_SHORT).show();return;}phoneNumber.setText(formatted);pendingCallNumber=formatted;if(android.os.Build.VERSION.SDK_INT>=23&&checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CALL_PHONE},CALL_PHONE_PERMISSION_REQUEST);return;}performDirectCall(formatted);}
    private void performDirectCall(String number){try{startActivity(new Intent(Intent.ACTION_CALL,Uri.parse("tel:"+number)));pendingCallNumber=null;}catch(Exception ex){Toast.makeText(this,"Не удалось начать вызов",Toast.LENGTH_LONG).show();}}

    private void lookupBarcode(String code) {
        if(code.isEmpty()){Toast.makeText(this,"Введите или отсканируйте штрих-код",Toast.LENGTH_SHORT).show();return;}
        String data=getPreferences(MODE_PRIVATE).getString("device_"+code,null);
        if(data==null) data=builtInDevice(code);
        deviceInfo.setVisibility(View.VISIBLE); saveDevice.setVisibility(View.VISIBLE);
        if(data==null){deviceInfo.setText("Код: "+code+"\nИщу информацию в интернете…");deviceInfo.setBackground(rounded(Color.rgb(67,58,28),12,Color.rgb(130,108,45)));lookupInternet(code);return;}
        try {
            JSONObject o=new JSONObject(data);
            StringBuilder info=new StringBuilder("Код: ").append(code);
            appendInfo(info,"Тип",o.optString("type")); appendInfo(info,"Производитель",o.optString("maker"));
            appendInfo(info,"Модель",o.optString("model")); appendInfo(info,"Номинал",o.optString("nominal")); appendInfo(info,"Параметры",o.optString("details"));appendInfo(info,"Достоверность",confidenceLabel(o));
            deviceInfo.setText(info.toString()); deviceInfo.setBackground(rounded(Color.rgb(17,63,42),12,GREEN));
        } catch(Exception e){deviceInfo.setText("Запись повреждена. Сохраните устройство заново.");}
    }

    private void appendInfo(StringBuilder text,String label,String value){if(value!=null&&!value.isEmpty())text.append("\n").append(label).append(": ").append(value);}
    private String confidenceLabel(JSONObject o){String source=o.optString("source").toLowerCase(Locale.ROOT),confidence=o.optString("confidence");if(source.contains("official"))return "Официальный каталог";if(source.contains("supplier")||"supplier".equals(confidence))return "Файл поставщика";if(source.contains("upc")||source.contains("internet"))return "Интернет — требует проверки";if(source.contains("manual")||"manual".equals(confidence))return "Ручной ввод";return "Источник не указан";}

    private void lookupInternet(String code){new Thread(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(SERVER+"/api/lookup/"+java.net.URLEncoder.encode(code,"UTF-8")).openConnection();c.setRequestProperty("Authorization","Bearer "+SYNC_TOKEN);c.setConnectTimeout(5000);c.setReadTimeout(15000);BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));StringBuilder s=new StringBuilder();String line;while((line=r.readLine())!=null)s.append(line);JSONObject result=new JSONObject(s.toString());if(result.optBoolean("found")){JSONObject device=result.getJSONObject("device");getPreferences(MODE_PRIVATE).edit().putString("device_"+code,device.toString()).remove("pending_lookup_"+code).apply();runOnUiThread(()->{Toast.makeText(this,"Информация найдена и сохранена",Toast.LENGTH_SHORT).show();lookupBarcode(code);});}else{queueLookup(code,"В каталогах информация не найдена",true);}}catch(Exception e){queueLookup(code,"Нет интернета. Код поставлен в очередь",false);}}).start();}
    private void queueLookup(String code,String message,boolean openGoogle){getPreferences(MODE_PRIVATE).edit().putLong("pending_lookup_"+code,System.currentTimeMillis()).apply();runOnUiThread(()->{deviceInfo.setText("Код: "+code+"\n"+message+". Код сохранён в очереди для повторной проверки.");deviceInfo.setBackground(rounded(Color.rgb(67,58,28),12,Color.rgb(201,139,42)));Toast.makeText(this,openGoogle?"Открываю поиск Google":message,Toast.LENGTH_LONG).show();if(openGoogle)openGoogleSearch(code);});}
    private void openGoogleSearch(String code){try{String query=code+" автоматический выключатель номинал характеристики";Intent browser=new Intent(this,GoogleSearchActivity.class);browser.putExtra("barcode",code);browser.putExtra("url","https://www.google.com/search?q="+Uri.encode(query));startActivity(browser);}catch(Exception ex){Toast.makeText(this,"Не удалось открыть поиск",Toast.LENGTH_LONG).show();}}

    private String builtInDevice(String code) {
        try {
            JSONObject o=new JSONObject();
            if(code.equals("4606056026108")) return o.put("type","Автоматический выключатель").put("maker","IEK").put("model","ВА88-32, 3P").put("nominal","25 А").put("details","25 кА; артикул SVA10-3-0025").toString();
            if(code.equals("4690216206745")) return o.put("type","Автоматический выключатель").put("maker","EKF").put("model","ВА-99М, 3P+N").put("nominal","20 А").put("details","25 кА").toString();
            if(code.equals("2700000007297")) return o.put("type","Автоматический выключатель").put("maker","EKF").put("model","ВА-99, 4P").put("nominal","63 А").put("details","25 кА").toString();
        } catch(Exception ignored){}
        return null;
    }

    private void syncNow(boolean notify) {
        syncStatus.setText("Проверка сервера…");new Thread(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(SERVER+"/api/devices/stats").openConnection();c.setRequestProperty("Authorization","Bearer "+SYNC_TOKEN);c.setConnectTimeout(4000);c.setReadTimeout(10000);BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));JSONObject stats=new JSONObject(r.readLine());final int total=stats.optInt("count");runOnUiThread(()->{syncStatus.setText("✓ Онлайн-каталог: "+total+" записей");if(notify){Toast.makeText(this,"Каталог доступен. Данные загружаются по штрихкоду.",Toast.LENGTH_LONG).show();checkUpdate();}});}catch(Exception ex){runOnUiThread(()->{syncStatus.setText("Офлайн · используется локальная база");if(notify)Toast.makeText(this,"Сервер недоступен. Локальная база работает.",Toast.LENGTH_LONG).show();});}}).start();
    }
    private void checkUpdate(){if(updateCheckRunning)return;updateCheckRunning=true;new Thread(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(SERVER+"/api/version").openConnection();c.setRequestProperty("Authorization","Bearer "+SYNC_TOKEN);c.setConnectTimeout(5000);c.setReadTimeout(10000);BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));JSONObject o=new JSONObject(r.readLine());int remoteCode=o.optInt("versionCode");String remoteName=o.optString("versionName");if(remoteCode>50&&o.optBoolean("available"))runOnUiThread(()->showUpdateBanner(remoteCode,remoteName,SERVER+"/apk"));else runOnUiThread(()->updateBanner.setVisibility(View.GONE));}catch(Exception ignored){}finally{updateCheckRunning=false;}}).start();}

    private void showUpdateBanner(int versionCode,String versionName,String apkUrl){updateBanner.setVisibility(View.VISIBLE);File dir=getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);File apk=dir==null?null:new File(dir,"utilities-electrician-v"+versionCode+".apk");if(apk!=null&&apk.exists()&&apk.length()>1000000){pendingApk=apk;updateBannerText.setText("Версия "+versionName+" скачана и готова к установке");updateInstallButton.setText("УСТАНОВИТЬ ОБНОВЛЕНИЕ");updateInstallButton.setEnabled(true);updateInstallButton.setOnClickListener(v->requestInstall(apk));}else if(!updateDownloading)downloadUpdateInBackground(apkUrl,apk,versionName);}

    private void downloadUpdateInBackground(String apkUrl,File apk,String versionName){if(apk==null){updateBannerText.setText("Нет доступной папки для обновления");return;}updateDownloading=true;updateBannerText.setText("Найдена версия "+versionName+" · скачивание в фоне…");updateInstallButton.setText("СКАЧИВАНИЕ…");updateInstallButton.setEnabled(false);new Thread(()->{File partial=new File(apk.getAbsolutePath()+".part");try{HttpURLConnection c=(HttpURLConnection)new URL(apkUrl).openConnection();c.setRequestProperty("Authorization","Bearer "+SYNC_TOKEN);c.setConnectTimeout(10000);c.setReadTimeout(120000);if(c.getResponseCode()!=200)throw new Exception("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(partial)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))>0)out.write(buf,0,n);}if(apk.exists())apk.delete();if(!partial.renameTo(apk))throw new Exception("Не удалось сохранить APK");pendingApk=apk;runOnUiThread(()->{updateBannerText.setText("Версия "+versionName+" скачана и готова к установке");updateInstallButton.setText("УСТАНОВИТЬ ОБНОВЛЕНИЕ");updateInstallButton.setEnabled(true);updateInstallButton.setOnClickListener(v->requestInstall(apk));});}catch(Exception ex){partial.delete();runOnUiThread(()->{updateBannerText.setText("Версия "+versionName+" доступна · ошибка скачивания");updateInstallButton.setText("ПОВТОРИТЬ СКАЧИВАНИЕ");updateInstallButton.setEnabled(true);updateInstallButton.setOnClickListener(v->downloadUpdateInBackground(apkUrl,apk,versionName));});}finally{updateDownloading=false;}}).start();}

    private void migrateState(){new Thread(()->{try{android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);HttpURLConnection get=(HttpURLConnection)new URL(SERVER+"/api/migration").openConnection();get.setRequestProperty("Authorization","Bearer "+SYNC_TOKEN);get.setConnectTimeout(5000);get.setReadTimeout(10000);BufferedReader reader=new BufferedReader(new InputStreamReader(get.getInputStream()));JSONObject remote=new JSONObject(reader.readLine());if(prefs.getAll().isEmpty()&&remote.length()>0){android.content.SharedPreferences.Editor editor=prefs.edit();java.util.Iterator<String> keys=remote.keys();while(keys.hasNext()){String key=keys.next();Object value=remote.get(key);if(value instanceof Number)editor.putLong(key,((Number)value).longValue());else if(value instanceof Boolean)editor.putBoolean(key,(Boolean)value);else editor.putString(key,String.valueOf(value));}editor.apply();}JSONObject local=new JSONObject(prefs.getAll());HttpURLConnection post=(HttpURLConnection)new URL(SERVER+"/api/migration").openConnection();post.setRequestMethod("POST");post.setDoOutput(true);post.setRequestProperty("Authorization","Bearer "+SYNC_TOKEN);post.setRequestProperty("Content-Type","application/json");post.getOutputStream().write(local.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));post.getInputStream().close();}catch(Exception ignored){}}).start();}

    private void saveRecentCode(String code){String old=getPreferences(MODE_PRIVATE).getString("recent_codes","");java.util.LinkedHashSet<String> set=new java.util.LinkedHashSet<>();set.add(code);for(String item:old.split("\\n"))if(!item.trim().isEmpty()&&!item.equals(code))set.add(item);StringBuilder out=new StringBuilder();int n=0;for(String item:set){if(n++>=10)break;if(out.length()>0)out.append("\n");out.append(item);}getPreferences(MODE_PRIVATE).edit().putString("recent_codes",out.toString()).apply();}
    private void showRecentCodes(){String raw=getPreferences(MODE_PRIVATE).getString("recent_codes","");if(raw.isEmpty()){Toast.makeText(this,"История пока пуста",Toast.LENGTH_SHORT).show();return;}String[] items=raw.split("\\n");new AlertDialog.Builder(this).setTitle("Последние коды").setItems(items,(d,which)->{meter.setText(items[which]);lookupBarcode(items[which]);}).setNegativeButton("Закрыть",null).show();}

    private void requestInstall(File apk){if(android.os.Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){pendingApk=apk;Intent settings=new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()));startActivityForResult(settings,INSTALL_PERMISSION_REQUEST);return;}installApk(apk);}
    private void installApk(File apk){Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",apk);Intent intent=new Intent(Intent.ACTION_VIEW);intent.setDataAndType(uri,"application/vnd.android.package-archive");intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(intent);}

    private void showDeviceEditor() {
        String code=meter.getText().toString().trim(); if(code.isEmpty()){Toast.makeText(this,"Сначала укажите штрих-код",Toast.LENGTH_SHORT).show();return;}
        LinearLayout form=column(0); form.setPadding(dp(18),0,dp(18),0);
        EditText type=input("Тип: автомат или счётчик",false,""); EditText maker=input("Производитель",false,"");
        EditText model=input("Модель / серия",false,""); EditText nominal=input("Номинал: C16, 25 А и т. п.",false,""); EditText details=input("Полюса, кА, имп/кВт·ч, класс точности",false,"");
        form.addView(type);form.addView(maker);form.addView(model);form.addView(nominal);form.addView(details);
        String currentData=getPreferences(MODE_PRIVATE).getString("device_"+code,builtInDevice(code));
        if(currentData!=null)try{JSONObject o=new JSONObject(currentData);type.setText(o.optString("type"));maker.setText(o.optString("maker"));model.setText(o.optString("model"));nominal.setText(o.optString("nominal"));details.setText(o.optString("details"));}catch(Exception ignored){}
        new AlertDialog.Builder(this).setTitle("Карточка устройства\n"+code).setView(form).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,w)->{
            try{JSONObject o=new JSONObject().put("type",type.getText().toString().trim()).put("maker",maker.getText().toString().trim()).put("model",model.getText().toString().trim()).put("nominal",nominal.getText().toString().trim()).put("details",details.getText().toString().trim());getPreferences(MODE_PRIVATE).edit().putString("device_"+code,o.toString()).apply();pushDevice(code,o);lookupBarcode(code);Toast.makeText(this,"Сохранено локально и поставлено на синхронизацию",Toast.LENGTH_SHORT).show();}catch(Exception ignored){}
        }).show();
    }
    private void pushDevice(String code,JSONObject data){new Thread(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(SERVER+"/api/devices/"+code).openConnection();c.setRequestMethod("PUT");c.setDoOutput(true);c.setRequestProperty("Authorization","Bearer "+SYNC_TOKEN);c.setRequestProperty("Content-Type","application/json");c.getOutputStream().write(data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));c.getInputStream().close();}catch(Exception ignored){}}).start();}

    private EditText addField(LinearLayout parent,String name,String value,String unit){ parent.addView(label(name+"  ·  "+unit));EditText e=input(name,true,value);parent.addView(e);return e; }
    private LinearLayout column(int gap){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);l.setDividerPadding(dp(gap));return l;}
    private LinearLayout card(){LinearLayout c=column(0);c.setPadding(dp(18),dp(16),dp(18),dp(17));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,dp(14));c.setLayoutParams(p);c.setBackground(rounded(Color.rgb(23,33,28),18,Color.rgb(42,57,49)));c.setElevation(dp(5));return c;}
    private TextView sectionTitle(String number,String title,String sub){TextView t=text(number+"   "+title+"\n     "+sub,16,TEXT,true);t.setLineSpacing(0,1.1f);t.setPadding(0,0,0,dp(12));return t;}
    private TextView sectionHeader(String title,String sub){TextView t=text(title+"\n"+sub,18,TEXT,true);t.setLineSpacing(dp(3),1f);t.setPadding(dp(2),dp(18),dp(2),dp(14));return t;}
    private TextView label(String s){TextView v=text(s,12,MUTED,true);v.setPadding(0,dp(7),0,dp(5));return v;}
    private TextView hint(String s){TextView v=text(s,12,Color.rgb(235,211,139),false);v.setBackground(rounded(Color.rgb(57,50,27),12,Color.rgb(103,87,40)));v.setPadding(dp(13),dp(11),dp(13),dp(11));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(11),0,0);v.setLayoutParams(p);return v;}
    private TextView referenceText(String s){TextView v=text(s,14,TEXT,false);v.setLineSpacing(dp(5),1f);v.setPadding(dp(13),dp(12),dp(13),dp(12));v.setBackground(rounded(Color.rgb(30,42,35),12,Color.rgb(57,75,65)));return v;}
    private TextView colorReference(String s,int color){TextView v=text(s,15,color,true);v.setPadding(dp(8),dp(8),dp(8),dp(8));return v;}
    private LinearLayout guideTopic(String title,String subtitle,String body,boolean initiallyOpen){LinearLayout topic=card();Button header=button((initiallyOpen?"▼  ":"▶  ")+title+"\n"+subtitle,Color.rgb(35,61,48));header.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);header.setTextSize(14);header.setPadding(dp(16),0,dp(12),0);TextView content=referenceText(body);content.setVisibility(initiallyOpen?View.VISIBLE:View.GONE);topic.addView(header);topic.addView(content);final boolean[] open={initiallyOpen};header.setOnClickListener(v->{open[0]=!open[0];content.setVisibility(open[0]?View.VISIBLE:View.GONE);header.setText((open[0]?"▼  ":"▶  ")+title+"\n"+subtitle);});return topic;}
    private EditText input(String hint,boolean decimal,String value){EditText e=new EditText(this);e.setText(value);e.setHint(hint);e.setTextColor(TEXT);e.setHintTextColor(Color.rgb(122,139,129));e.setTextSize(17);e.setSingleLine(true);e.setPadding(dp(14),0,dp(14),0);e.setInputType(decimal?InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL:InputType.TYPE_CLASS_TEXT);e.setBackground(rounded(Color.rgb(30,42,35),12,Color.rgb(57,75,65)));e.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(54)));return e;}
    private Button button(String title,int color){Button b=new Button(this);b.setText(title);b.setTextColor(Color.WHITE);b.setTextSize(13);b.setAllCaps(false);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setBackground(ripple(color));b.setElevation(dp(2));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(54));p.setMargins(0,dp(10),0,dp(12));b.setLayoutParams(p);return b;}
    private Button navButton(String title){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(TEXT);b.setTextSize(11);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setPadding(dp(2),0,dp(2),0);b.setBackground(ripple(Color.rgb(35,49,41)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(2),0,dp(2),0);b.setLayoutParams(p);return b;}
    private void selectSection(LinearLayout selected,LinearLayout[] sections,Button[] tabs,Button selectedTab){for(LinearLayout section:sections)section.setVisibility(section==selected?View.VISIBLE:View.GONE);for(Button tab:tabs)tab.setBackground(ripple(tab==selectedTab?GREEN:Color.rgb(35,49,41)));}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private double num(EditText e){return Double.parseDouble(e.getText().toString().trim().replace(',','.'));}
    private String format(double v){DecimalFormatSymbols s=new DecimalFormatSymbols(new Locale("ru","RU"));s.setDecimalSeparator(',');return new DecimalFormat("0.##",s).format(v);}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable rounded(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private RippleDrawable ripple(int color){return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),rounded(color,14,color),null);}
}
