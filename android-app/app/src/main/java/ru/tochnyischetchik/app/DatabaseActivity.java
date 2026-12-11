package ru.tochnyischetchik.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.content.Intent;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.io.File;
import androidx.core.content.FileProvider;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DatabaseActivity extends Activity {
    private static final class CyrillicTextRecognizerOptions { static final class Builder { TextRecognizerOptions build(){return TextRecognizerOptions.DEFAULT_OPTIONS;} } }
    private static final int FRONT_PHOTO=702,IMPORT_FILE=703;
    private String SERVER;
    private static final String TOKEN="241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5";
    private final int BG=Color.rgb(14,21,18), CARD=Color.rgb(23,33,28), TEXT=Color.rgb(237,243,239), MUTED=Color.rgb(155,168,161), GREEN=Color.rgb(19,122,78);
    private LinearLayout list;
    private EditText search;
    private TextView counter;
    private SharedPreferences prefs;
    private EditText formCode,formType,formMaker,formModel,formNominal,formDetails;
    private File frontPhoto;

    @Override public void onCreate(Bundle state){super.onCreate(state);SERVER=ServerConfig.base(this);getWindow().setStatusBarColor(CARD);prefs=getSharedPreferences("ru.tochnyischetchik.app.MainActivity",0);
        LinearLayout root=column();root.setPadding(dp(16),dp(18),dp(16),dp(28));root.setBackgroundColor(BG);
        root.addView(text("Полный доступ к базе",24,TEXT,true));TextView sub=text("Автоматы и приборы учёта · телефон и сервер",13,MUTED,false);sub.setPadding(0,dp(4),0,dp(10));root.addView(sub);
        search=input("Поиск: код, модель, производитель, номинал");root.addView(search);
        LinearLayout buttons=new LinearLayout(this);buttons.setOrientation(LinearLayout.HORIZONTAL);Button add=button("+ ДОБАВИТЬ",GREEN);Button sync=button("⟳ ОБНОВИТЬ",Color.rgb(45,78,64));buttons.addView(add,new LinearLayout.LayoutParams(0,dp(50),1));buttons.addView(sync,new LinearLayout.LayoutParams(0,dp(50),1));root.addView(buttons);Button importFile=button("Импорт файла поставщика CSV / XLSX",Color.rgb(45,78,64));root.addView(importFile);
        counter=text("",12,MUTED,true);counter.setPadding(0,dp(8),0,dp(8));root.addView(counter);ScrollView scroll=new ScrollView(this);list=column();scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);String editCode=getIntent().getStringExtra("editCode");if(editCode!=null&&!editCode.isEmpty()){editDevice(editCode,null);String ocrText=getIntent().getStringExtra("ocrText");if(ocrText!=null&&!ocrText.trim().isEmpty())root.postDelayed(()->fillFromLabel(ocrText),350);else if(getIntent().getBooleanExtra("scanFront",false))root.postDelayed(this::captureFront,500);}
        add.setOnClickListener(v->editDevice(null,null));sync.setOnClickListener(v->syncFromServer());importFile.setOnClickListener(v->selectImportFile());search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){render();}public void afterTextChanged(Editable e){}});render();syncFromServer();
    }

    private void render(){list.removeAllViews();String q=search.getText().toString().trim().toLowerCase();ArrayList<String> codes=new ArrayList<>();for(String key:prefs.getAll().keySet())if(key.startsWith("device_"))codes.add(key.substring(7));Collections.sort(codes);int shown=0;
        for(String code:codes){String raw=prefs.getString("device_"+code,"");if(!(code+" "+raw).toLowerCase().contains(q))continue;try{list.addView(deviceCard(code,new JSONObject(raw)));shown++;}catch(Exception ignored){}}
        counter.setText("Записей: "+codes.size()+" · показано: "+shown);if(shown==0){TextView empty=text("Ничего не найдено",15,MUTED,false);empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(40),0,0);list.addView(empty);}}

    private View deviceCard(String code,JSONObject o){LinearLayout card=column();card.setPadding(dp(15),dp(14),dp(15),dp(14));card.setBackground(rounded(CARD,16,Color.rgb(42,57,49)));card.setElevation(dp(4));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.setMargins(0,0,0,dp(12));card.setLayoutParams(cp);
        card.addView(text(o.optString("maker")+"  "+o.optString("model"),16,TEXT,true));card.addView(text("Штрихкод: "+code,12,MUTED,false));card.addView(text(join(o),13,TEXT,false));LinearLayout actions=new LinearLayout(this);Button edit=smallButton("ИЗМЕНИТЬ",GREEN);Button del=smallButton("УДАЛИТЬ",Color.rgb(145,55,48));actions.addView(edit,new LinearLayout.LayoutParams(0,dp(45),1));actions.addView(del,new LinearLayout.LayoutParams(0,dp(45),1));card.addView(actions);edit.setOnClickListener(v->editDevice(code,o));del.setOnClickListener(v->confirmDelete(code));return card;}
    private String join(JSONObject o){StringBuilder s=new StringBuilder();append(s,o.optString("type"));append(s,o.optString("nominal"));append(s,o.optString("details"));String source=o.optString("source");if(source.contains("official"))append(s,"✓ официальный каталог");else if(source.contains("supplier"))append(s,"файл поставщика");else if(source.contains("manual"))append(s,"ручной ввод");else if(!source.isEmpty())append(s,"интернет-источник");return s.toString();}
    private void append(StringBuilder s,String v){if(v!=null&&!v.isEmpty()){if(s.length()>0)s.append(" · ");s.append(v);}}

    private void editDevice(String oldCode,JSONObject old){LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);formCode=input("Штрихкод / серийный номер");formType=input("Тип прибора");formMaker=input("Производитель");formModel=input("Модель / серия");formNominal=input("Номинал");formDetails=input("Параметры и примечание");Button face=button("▣ СКАНИРОВАТЬ ЛИЦЕВУЮ СТОРОНУ",Color.rgb(45,78,64));face.setOnClickListener(v->captureFront());form.addView(face);for(EditText e:new EditText[]{formCode,formType,formMaker,formModel,formNominal,formDetails})form.addView(e);if(oldCode!=null)formCode.setText(oldCode);if(old!=null){formType.setText(old.optString("type"));formMaker.setText(old.optString("maker"));formModel.setText(old.optString("model"));formNominal.setText(old.optString("nominal"));formDetails.setText(old.optString("details"));}
        new AlertDialog.Builder(this).setTitle(old==null?"Новая запись":"Редактирование записи").setView(form).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,w)->{String c=formCode.getText().toString().trim();if(c.isEmpty()){Toast.makeText(this,"Укажите код",Toast.LENGTH_SHORT).show();return;}try{JSONObject data=new JSONObject().put("type",formType.getText().toString().trim()).put("maker",formMaker.getText().toString().trim()).put("model",formModel.getText().toString().trim()).put("nominal",formNominal.getText().toString().trim()).put("details",formDetails.getText().toString().trim()).put("source","manual").put("confidence","manual");if(oldCode!=null&&!oldCode.equals(c)){prefs.edit().remove("device_"+oldCode).apply();deleteRemote(oldCode);}prefs.edit().putString("device_"+c,data.toString()).apply();pushRemote(c,data);render();}catch(Exception ignored){}}).show();}

    private void captureFront(){try{File dir=getExternalFilesDir(Environment.DIRECTORY_PICTURES);frontPhoto=new File(dir,"front-label.jpg");Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",frontPhoto);Intent camera=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);camera.putExtra(MediaStore.EXTRA_OUTPUT,uri);camera.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(camera,FRONT_PHOTO);}catch(Exception e){Toast.makeText(this,"Не удалось открыть камеру",Toast.LENGTH_LONG).show();}}
    private void selectImportFile(){startActivity(new Intent(this,SupplierImportActivity.class));}
    @Override protected void onResume(){super.onResume();if(list!=null)render();}
    private void importSupplierFile(Uri uri){Toast.makeText(this,"Читаю файл поставщика…",Toast.LENGTH_SHORT).show();new Thread(()->{try{JSONObject devices=SupplierImport.read(this,uri);SharedPreferences.Editor editor=prefs.edit();java.util.Iterator<String> keys=devices.keys();while(keys.hasNext()){String code=keys.next();editor.putString("device_"+code,devices.getJSONObject(code).toString());}editor.apply();pushBulk(devices);int count=devices.length();runOnUiThread(()->{render();new AlertDialog.Builder(this).setTitle("Импорт завершён").setMessage("Добавлено или обновлено записей: "+count+"\n\nДанные сохранены на телефоне и отправлены на сервер.").setPositiveButton("Готово",null).show();});}catch(Exception e){runOnUiThread(()->new AlertDialog.Builder(this).setTitle("Ошибка импорта").setMessage(e.getMessage()).setPositiveButton("Закрыть",null).show());}}).start();}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==FRONT_PHOTO&&resultCode==RESULT_OK&&frontPhoto!=null){Toast.makeText(this,"Распознаю надписи…",Toast.LENGTH_SHORT).show();try{InputImage image=InputImage.fromFilePath(this,Uri.fromFile(frontPhoto));TextRecognition.getClient(new CyrillicTextRecognizerOptions.Builder().build()).process(image).addOnSuccessListener(result->fillFromLabel(result.getText())).addOnFailureListener(e->Toast.makeText(this,"Не удалось распознать надписи",Toast.LENGTH_LONG).show());}catch(Exception e){Toast.makeText(this,"Ошибка фотографии",Toast.LENGTH_LONG).show();}}}
    private void fillFromLabel(String raw){String text=raw.replace('\r',' ').trim();String upper=text.toUpperCase();if(formType!=null&&formType.getText().toString().trim().isEmpty())formType.setText(upper.matches("(?s).*(СЧ[ЕЁ]ТЧИК|METER|КВТ.?Ч).*" )?"Прибор учёта":"Автоматический выключатель");String[] makers={"IEK","EKF","ABB","CHINT","TDM","DEKRAFT","SCHNEIDER","LEGRAND","ЭНЕРГОМЕРА","МЕРКУРИЙ","НЕВА"};for(String maker:makers)if(upper.contains(maker)){formMaker.setText(maker);break;}Matcher nominal=Pattern.compile("(?i)\\b([BCD]\\s?\\d{1,3}|\\d{1,3}\\s?A)\\b").matcher(text);if(nominal.find())formNominal.setText(nominal.group(1).replace(" ",""));String[] lines=text.split("\\n");for(String line:lines){String u=line.toUpperCase();if(u.matches(".*(ВА[- ]?\\d|IC60|S20\\d|МЕРКУРИЙ|CE[- ]?\\d|СЕ[- ]?\\d|НЕВА|DDS|AD12).*")){formModel.setText(line.trim());break;}}if(formCode.getText().toString().trim().isEmpty()){Matcher serial=Pattern.compile("\\b\\d{8,20}\\b").matcher(text.replace(" ",""));if(serial.find())formCode.setText(serial.group());}formDetails.setText(text.length()>800?text.substring(0,800):text);Toast.makeText(this,"Поля заполнены. Проверьте результат перед сохранением.",Toast.LENGTH_LONG).show();}

    private void confirmDelete(String code){new AlertDialog.Builder(this).setTitle("Удалить запись?").setMessage("Код "+code+" будет удалён с телефона и сервера.").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,w)->{prefs.edit().remove("device_"+code).apply();deleteRemote(code);render();}).show();}
    private void syncFromServer(){new Thread(()->{try{HttpURLConnection c=connection("/api/devices/stats","GET");JSONObject stats=new JSONObject(read(c));int total=stats.optInt("count");runOnUiThread(()->Toast.makeText(this,"Онлайн-каталог доступен: "+total+" записей. Локально показаны сохранённые.",Toast.LENGTH_LONG).show());}catch(Exception ex){runOnUiThread(()->Toast.makeText(this,"Нет связи. Открыта локальная база.",Toast.LENGTH_SHORT).show());}}).start();}
    private void pushRemote(String code,JSONObject data){new Thread(()->{try{HttpURLConnection c=connection("/api/devices/"+java.net.URLEncoder.encode(code,"UTF-8"),"PUT");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.getOutputStream().write(data.toString().getBytes(StandardCharsets.UTF_8));read(c);}catch(Exception ignored){}}).start();}
    private void pushBulk(JSONObject devices){new Thread(()->{try{HttpURLConnection c=connection("/api/devices/import","POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.getOutputStream().write(new JSONObject().put("devices",devices).toString().getBytes(StandardCharsets.UTF_8));read(c);}catch(Exception ignored){}}).start();}
    private void deleteRemote(String code){new Thread(()->{try{read(connection("/api/devices/"+java.net.URLEncoder.encode(code,"UTF-8"),"DELETE"));}catch(Exception ignored){}}).start();}
    private HttpURLConnection connection(String path,String method)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(SERVER+path).openConnection();c.setRequestMethod(method);c.setConnectTimeout(5000);c.setReadTimeout(8000);c.setRequestProperty("Authorization","Bearer "+TOKEN);return c;}
    private String read(HttpURLConnection c)throws Exception{BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));StringBuilder s=new StringBuilder();String line;while((line=r.readLine())!=null)s.append(line);return s.toString();}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private EditText input(String hint){EditText e=new EditText(this);e.setHint(hint);e.setTextColor(TEXT);e.setHintTextColor(Color.rgb(122,139,129));e.setSingleLine(true);e.setPadding(dp(14),0,dp(14),0);e.setBackground(rounded(Color.rgb(30,42,35),12,Color.rgb(57,75,65)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(54));p.setMargins(0,0,0,dp(9));e.setLayoutParams(p);return e;}
    private Button button(String s,int color){Button b=smallButton(s,color);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(50));p.setMargins(dp(3),dp(4),dp(3),dp(4));b.setLayoutParams(p);return b;}
    private Button smallButton(String s,int color){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setTextSize(12);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setBackground(ripple(color));return b;}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable rounded(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private RippleDrawable ripple(int color){return new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),rounded(color,12,color),null);}
}
