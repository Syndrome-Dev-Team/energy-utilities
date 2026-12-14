package ru.tochnyischetchik.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class SyncWorker extends Worker {
    public SyncWorker(@NonNull Context context,@NonNull WorkerParameters params){super(context,params);}

    @NonNull @Override public Result doWork(){
        try{
            GitHubCatalog.manifest();
            SharedPreferences prefs=AppPreferences.get(getApplicationContext());
            processLookupQueue(prefs);
            processUpdate();
            return Result.success();
        }catch(Exception ex){return Result.retry();}
    }

    private void processLookupQueue(SharedPreferences prefs){
        int processed=0;
        for(String key:prefs.getAll().keySet()){
            if(!key.startsWith("pending_lookup_")||processed++>=10)continue;
            String code=key.substring("pending_lookup_".length());
            try{
                JSONObject device=GitHubCatalog.lookup(getApplicationContext(),code);
                if(device!=null)prefs.edit().putString("device_"+code,device.toString()).remove(key).remove("lookup_attempts_"+code).remove("hidden_remote_"+code).apply();
            }catch(Exception ignored){}
        }
    }

    private void processUpdate(){
        try{
            JSONObject release=GitHubReleases.latest(getApplicationContext());
            int code=release.optInt("versionCode");
            String apkUrl=release.optString("apkUrl");
            if(code<=50||!release.optBoolean("available")||apkUrl.isEmpty())return;
            File dir=getApplicationContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if(dir==null)return;
            File apk=new File(dir,"utilities-electrician-v"+code+".apk");
            if(apk.exists()&&apk.length()>1000000)return;
            File part=new File(apk.getAbsolutePath()+".part");
            HttpURLConnection download=(HttpURLConnection)new URL(apkUrl).openConnection();
            download.setConnectTimeout(10000);download.setReadTimeout(120000);
            if(download.getResponseCode()!=200)return;
            try(InputStream in=download.getInputStream();FileOutputStream out=new FileOutputStream(part)){
                byte[] buffer=new byte[65536];int count;while((count=in.read(buffer))>0)out.write(buffer,0,count);
            }finally{download.disconnect();}
            if(apk.exists())apk.delete();
            if(!part.renameTo(apk))part.delete();
        }catch(Exception ignored){}
    }
}
