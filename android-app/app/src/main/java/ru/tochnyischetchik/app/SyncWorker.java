package ru.tochnyischetchik.app;
import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.io.File;
import android.os.Environment;

public class SyncWorker extends Worker {
  public SyncWorker(@NonNull Context context,@NonNull WorkerParameters params){super(context,params);}
  @NonNull @Override public Result doWork(){
    try{
      HttpURLConnection c=(HttpURLConnection)new URL(ServerConfig.base(getApplicationContext())+"/api/devices/stats").openConnection();
      c.setRequestProperty("Authorization","Bearer 241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5");c.setConnectTimeout(4000);c.setReadTimeout(10000);c.getInputStream().close();
      android.content.SharedPreferences prefs=getApplicationContext().getSharedPreferences("ru.tochnyischetchik.app.MainActivity",0);processLookupQueue(prefs);processUpdate();return Result.success();
    }catch(Exception ex){return Result.retry();}
  }
  private void processLookupQueue(android.content.SharedPreferences prefs){int processed=0;for(String key:prefs.getAll().keySet()){if(!key.startsWith("pending_lookup_")||processed++>=10)continue;String code=key.substring(15);try{HttpURLConnection c=(HttpURLConnection)new URL(ServerConfig.base(getApplicationContext())+"/api/lookup/"+java.net.URLEncoder.encode(code,"UTF-8")).openConnection();c.setRequestProperty("Authorization","Bearer 241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5");c.setConnectTimeout(5000);c.setReadTimeout(15000);BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()));StringBuilder s=new StringBuilder();String line;while((line=r.readLine())!=null)s.append(line);JSONObject result=new JSONObject(s.toString());if(result.optBoolean("found"))prefs.edit().putString("device_"+code,result.getJSONObject("device").toString()).remove(key).apply();}catch(Exception ignored){}}}
  private void processUpdate(){try{String base=ServerConfig.base(getApplicationContext());HttpURLConnection version=(HttpURLConnection)new URL(base+"/api/version").openConnection();version.setRequestProperty("Authorization","Bearer 241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5");version.setConnectTimeout(5000);version.setReadTimeout(10000);JSONObject info=new JSONObject(new BufferedReader(new InputStreamReader(version.getInputStream())).readLine());int code=info.optInt("versionCode");if(code<=50||!info.optBoolean("available"))return;File dir=getApplicationContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);if(dir==null)return;File apk=new File(dir,"utilities-electrician-v"+code+".apk");if(apk.exists()&&apk.length()>1000000)return;File part=new File(apk.getAbsolutePath()+".part");HttpURLConnection download=(HttpURLConnection)new URL(base+"/apk").openConnection();download.setRequestProperty("Authorization","Bearer 241b203a42427d0a0659e73cd0a723b1fdb16e8516b1e8ee56633e3ade5715c5");download.setConnectTimeout(10000);download.setReadTimeout(120000);try(InputStream in=download.getInputStream();FileOutputStream out=new FileOutputStream(part)){byte[] buffer=new byte[65536];int count;while((count=in.read(buffer))>0)out.write(buffer,0,count);}if(apk.exists())apk.delete();if(!part.renameTo(apk))part.delete();}catch(Exception ignored){}}
}
