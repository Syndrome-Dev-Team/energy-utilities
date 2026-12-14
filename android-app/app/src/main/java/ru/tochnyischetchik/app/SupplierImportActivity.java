package ru.tochnyischetchik.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;
import org.json.JSONObject;

public class SupplierImportActivity extends Activity {
    private static final int PICK=801;
    private TextView status;
    @Override public void onCreate(Bundle state){super.onCreate(state);status=new TextView(this);status.setText("Выберите файл поставщика CSV или XLSX");status.setTextSize(18);status.setTextColor(Color.WHITE);status.setBackgroundColor(Color.rgb(14,21,18));status.setPadding(40,80,40,40);setContentView(status);Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/csv","text/comma-separated-values","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","text/tab-separated-values"});startActivityForResult(i,PICK);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode!=PICK||resultCode!=RESULT_OK||data==null||data.getData()==null){finish();return;}status.setText("Импортирую записи…");new Thread(()->runImport(data)).start();}
    private void runImport(Intent data){try{JSONObject devices=SupplierImport.read(this,data.getData());SharedPreferences prefs=AppPreferences.get(this);SharedPreferences.Editor editor=prefs.edit();java.util.Iterator<String> keys=devices.keys();while(keys.hasNext()){String code=keys.next();editor.putString("device_"+code,devices.getJSONObject(code).put("source","supplier_import").toString()).remove("hidden_remote_"+code);}editor.apply();int count=devices.length();runOnUiThread(()->new AlertDialog.Builder(this).setTitle("Импорт завершён").setMessage("Добавлено или обновлено записей: "+count+"\n\nЗаписи сохранены только на телефоне. Каталог GitHub доступен для чтения.").setPositiveButton("Готово",(d,w)->finish()).setCancelable(false).show());}catch(Exception e){runOnUiThread(()->new AlertDialog.Builder(this).setTitle("Ошибка импорта").setMessage(e.getMessage()).setPositiveButton("Закрыть",(d,w)->finish()).setCancelable(false).show());}}
}
