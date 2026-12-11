package ru.tochnyischetchik.app;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;

public final class ServerConfig {
    private static final String EXTERNAL="https://utilities-electrician.duckdns.org";
    private static final String LOCAL="http://192.168.1.106:8787";
    private ServerConfig(){}
    public static String base(Context context){
        try{
            ConnectivityManager manager=(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
            for(Network network:manager.getAllNetworks()){
                LinkProperties properties=manager.getLinkProperties(network);
                if(properties==null)continue;
                for(LinkAddress address:properties.getLinkAddresses()){
                    String ip=address.getAddress().getHostAddress();
                    if(ip!=null&&ip.startsWith("192.168.1."))return LOCAL;
                }
            }
        }catch(Exception ignored){}
        return EXTERNAL;
    }
}
