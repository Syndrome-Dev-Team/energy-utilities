package ru.tochnyischetchik.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class SupplierImportActivity extends Activity {
    private static final int PICK=801;
    private static final String TOKEN="241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5";
    private TextView status;
    @Override public void onCreate(Bundle state){super.onCreate(state);status=new TextView(this);status.setText("Выберите файл поставщика CSV или XLSX");status.setTextSize(18);status.setTextColor(Color.WHITE);status.setBackgroundColor(Color.rgb(14,21,18));status.setPadding(40,80,40,40);setContentView(status);Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/csv","text/comma-separated-values","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","text/tab-separated-values"});startActivityForResult(i,PICK);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode!=PICK||resultCode!=RESULT_OK||data==null||data.getData()==null){finish();return;}status.setText("Импортирую записи…");new Thread(()->runImport(data)).start();}
    private void runImport(Intent data){try{JSONObject devices=SupplierImport.read(this,data.getData());SharedPreferences prefs=getSharedPreferences("ru.tochnyischetchik.app.MainActivity",0);SharedPreferences.Editor editor=prefs.edit();java.util.Iterator<String> keys=devices.keys();while(keys.hasNext()){String code=keys.next();editor.putString("device_"+code,devices.getJSONObject(code).toString());}editor.apply();HttpURLConnection c=(HttpURLConnection)new URL(ServerConfig.base(this)+"/api/devices/import").openConnection();c.setRequestMethod("POST");c.setDoOutput(true);c.setConnectTimeout(8000);c.setReadTimeout(30000);c.setRequestProperty("Authorization","Bearer "+TOKEN);c.setRequestProperty("Content-Type","application/json");c.getOutputStream().write(new JSONObject().put("devices",devices).toString().getBytes(StandardCharsets.UTF_8));BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));while(r.readLine()!=null){}int count=devices.length();runOnUiThread(()->new AlertDialog.Builder(this).setTitle("Импорт завершён").setMessage("Добавлено или обновлено записей: "+count+"\n\nЗаписи сохранены на телефоне и сервере.").setPositiveButton("Готово",(d,w)->finish()).setCancelable(false).show());}catch(Exception e){runOnUiThread(()->new AlertDialog.Builder(this).setTitle("Ошибка импорта").setMessage(e.getMessage()).setPositiveButton("Закрыть",(d,w)->finish()).setCancelable(false).show());}}
}
