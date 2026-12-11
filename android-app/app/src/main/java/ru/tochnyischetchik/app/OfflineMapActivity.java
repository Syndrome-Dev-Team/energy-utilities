package ru.tochnyischetchik.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.model.BoundingBox;
import org.mapsforge.core.graphics.Paint;
import org.mapsforge.core.graphics.Style;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.datastore.MapDataStore;
import org.mapsforge.map.layer.cache.TileCache;
import org.mapsforge.map.layer.renderer.TileRendererLayer;
import org.mapsforge.map.layer.overlay.Circle;
import org.mapsforge.map.layer.overlay.Marker;
import org.mapsforge.map.layer.overlay.Polyline;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class OfflineMapActivity extends Activity {
    private static final int LOCATION_PERMISSION=930;
    private final int BG=Color.rgb(14,21,18),CARD=Color.rgb(23,33,28),GREEN=Color.rgb(19,122,78),MUTED=Color.rgb(155,168,161);
    private MapView mapView;private TextView mapStatus;private Circle locationCircle,destinationCircle;private Polyline routeLine;private Button drivingButton;private OfflineRouter.Result activeRoute;private int currentStop;private Location lastLocation;private ArrayList<String> pendingRoute;private final ArrayList<Marker> stopMarkers=new ArrayList<>();

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        AndroidGraphicFactory.createInstance(getApplication());
        getWindow().setStatusBarColor(Color.rgb(23,33,28));
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(14,21,18));
        TextView title=label("Карта",20,Color.WHITE,true);
        title.setPadding(dp(14),dp(10),dp(14),0);
        root.addView(title);
        String address=getIntent().getStringExtra("address");
        String requestedDistrict=getIntent().getStringExtra("district");
        TextView privacy=label("🔒  ОФЛАЙН-КАРТА · данные не отправляются в интернет",12,Color.rgb(110,216,158),true);
        privacy.setPadding(dp(14),dp(4),dp(14),dp(7));
        root.addView(privacy);
        if(address!=null&&!address.trim().isEmpty()){
            TextView requested=label("Адрес из заявки: "+address+(requestedDistrict==null||requestedDistrict.trim().isEmpty()?"":" · "+requestedDistrict),13,Color.WHITE,false);
            requested.setPadding(dp(14),0,dp(14),dp(8));
            root.addView(requested);
        }
        LinearLayout actions=new LinearLayout(this);actions.setPadding(dp(8),0,dp(8),dp(5));
        Button route=control("⌁  МАРШРУТ 2–10"),myLocation=control("◎  МОЁ МЕСТО");
        actions.addView(route,new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(myLocation,new LinearLayout.LayoutParams(0,dp(48),1));root.addView(actions);
        route.setOnClickListener(v->selectRouteAddresses());myLocation.setOnClickListener(v->showMyLocation());
        drivingButton=control("🚗  РЕЖИМ «ЗА РУЛЁМ»");drivingButton.setEnabled(false);drivingButton.setAlpha(.45f);drivingButton.setOnClickListener(v->showDrivingMode());LinearLayout.LayoutParams drivingParams=new LinearLayout.LayoutParams(-1,dp(48));drivingParams.setMargins(dp(10),0,dp(10),dp(5));root.addView(drivingButton,drivingParams);
        HorizontalScrollView placesScroll=new HorizontalScrollView(this);placesScroll.setHorizontalScrollBarEnabled(false);LinearLayout places=new LinearLayout(this);places.setPadding(dp(7),0,dp(7),dp(4));addPlace(places,"Мариуполь",47.0971,37.5434);addPlace(places,"Старый Крым",47.15967,37.48707);addPlace(places,"Сартана",47.1764,37.6886);addPlace(places,"Каменск",47.18512,37.51911);addPlace(places,"Зирка-2",47.175945,37.4397134);placesScroll.addView(places);root.addView(placesScroll,new LinearLayout.LayoutParams(-1,dp(46)));
        mapStatus=label("Карта готова · масштабируйте двумя пальцами",12,MUTED,false);mapStatus.setPadding(dp(14),dp(2),dp(14),dp(6));root.addView(mapStatus);
        mapView=new MapView(this);
        mapView.setClickable(true);
        mapView.setBuiltInZoomControls(true);
        mapView.getMapScaleBar().setVisible(true);
        mapView.setZoomLevelMin((byte)9);
        mapView.setZoomLevelMax((byte)20);
        mapView.getModel().mapViewPosition.setMapLimit(new BoundingBox(46.99,37.42,47.23,37.76));
        root.addView(mapView,new LinearLayout.LayoutParams(-1,0,1));
        TextView attribution=label("© OpenStreetMap · локальная карта · русские названия",11,Color.rgb(155,168,161),false);
        attribution.setGravity(Gravity.CENTER);
        attribution.setPadding(dp(8),dp(4),dp(8),0);
        root.addView(attribution);
        LinearLayout controls=new LinearLayout(this);
        controls.setPadding(dp(8),dp(6),dp(8),dp(8));
        Button minus=control("−"),home=control("⌂  ЦЕНТР"),plus=control("+");
        controls.addView(minus,new LinearLayout.LayoutParams(0,dp(48),1));
        controls.addView(home,new LinearLayout.LayoutParams(0,dp(48),3));
        controls.addView(plus,new LinearLayout.LayoutParams(0,dp(48),1));
        minus.setOnClickListener(v->changeZoom(-1));
        plus.setOnClickListener(v->changeZoom(1));
        home.setOnClickListener(v->show(47.0971,37.5434,(byte)13));
        root.addView(controls);
        setContentView(root);
        loadMap();
        if(address!=null&&!address.trim().isEmpty())showAddress(address.trim(),requestedDistrict==null?"":requestedDistrict.trim());
    }

    private void loadMap(){try{File file=copyMap();TileCache cache=AndroidUtil.createTileCache(this,"mariupol-offline-ru-v2",mapView.getModel().displayModel.getTileSize(),1f,mapView.getModel().frameBufferModel.getOverdrawFactor());MapDataStore store=new MapFile(file,"ru");TileRendererLayer layer=new TileRendererLayer(cache,store,mapView.getModel().mapViewPosition,AndroidGraphicFactory.INSTANCE);layer.setXmlRenderTheme(MapsforgeThemes.MOTORIDER);mapView.getLayerManager().getLayers().add(layer);show(47.0971,37.5434,(byte)12);}catch(Exception ex){Toast.makeText(this,"Офлайн-карта не загрузилась: "+ex.getMessage(),Toast.LENGTH_LONG).show();}}
    private File copyMap()throws Exception{File dir=new File(getFilesDir(),"offline-maps");if(!dir.exists()&&!dir.mkdirs())throw new Exception("нет папки карт");File target=new File(dir,"mariupol-region.map");try(InputStream in=getAssets().open("maps/mariupol-region.map")){int expected=in.available();if(target.exists()&&target.length()==expected)return target;try(FileOutputStream out=new FileOutputStream(target)){byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))>0)out.write(buffer,0,n);}}return target;}
    private void addPlace(LinearLayout row,String name,double lat,double lon){Button button=control(name);button.setTextSize(10);button.setBackground(rounded(Color.rgb(38,59,48),12));button.setOnClickListener(v->{show(lat,lon,(byte)14);mapStatus.setText(name);});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(name.length()>8?112:92),dp(40));p.setMargins(dp(2),dp(1),dp(2),dp(1));row.addView(button,p);}
    private Button control(String name){Button button=new Button(this);button.setText(name);button.setTextSize(11);button.setAllCaps(false);button.setTypeface(Typeface.DEFAULT,Typeface.BOLD);button.setTextColor(Color.WHITE);button.setBackground(rounded(GREEN,13));return button;}
    private void changeZoom(int delta){byte current=mapView.getModel().mapViewPosition.getZoomLevel();mapView.setZoomLevel((byte)Math.max(9,Math.min(20,current+delta)));}
    private void selectRouteAddresses(){try{SharedPreferences prefs=getSharedPreferences("work_orders",MODE_PRIVATE);JSONArray rows=new JSONArray(prefs.getString("rows","[]"));ArrayList<String> addresses=new ArrayList<>(),labels=new ArrayList<>();for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row==null)continue;String address=row.optString("address").trim();if(address.isEmpty())continue;String district=row.optString("district").trim();addresses.add(address+"\u001f"+district);String name=row.optString("name").trim();labels.add((name.isEmpty()?"Без ФИО":name)+" · "+address+(district.isEmpty()?"":" · "+district));}if(addresses.isEmpty()){Toast.makeText(this,"В заявках нет адресов",Toast.LENGTH_LONG).show();return;}boolean[] chosen=new boolean[addresses.size()];for(int i=0;i<Math.min(10,chosen.length);i++)chosen[i]=true;new AlertDialog.Builder(this).setTitle("Выберите от 2 до 10 адресов").setMultiChoiceItems(labels.toArray(new String[0]),chosen,(d,w,value)->chosen[w]=value).setNegativeButton("Отмена",null).setPositiveButton("Построить",(d,w)->{ArrayList<String> selected=new ArrayList<>();for(int i=0;i<chosen.length;i++)if(chosen[i])selected.add(addresses.get(i));if(selected.size()<2||selected.size()>10){Toast.makeText(this,"Выберите 2–10 адресов",Toast.LENGTH_LONG).show();return;}buildRoute(selected);}).show();}catch(Exception ex){Toast.makeText(this,"Не удалось открыть заявки",Toast.LENGTH_LONG).show();}}
    private void buildRoute(List<String> addresses){if(lastLocation==null){pendingRoute=new ArrayList<>(addresses);mapStatus.setText("Для маршрута нужна ваша GPS-точка");Toast.makeText(this,"Сначала определяю ваше местоположение…",Toast.LENGTH_LONG).show();showMyLocation();return;}Toast.makeText(this,"Строю маршрут от вашего местоположения…",Toast.LENGTH_LONG).show();new Thread(()->{try{OfflineRouter router=new OfflineRouter(this);ArrayList<OfflineRouter.Place> places=new ArrayList<>();ArrayList<String> missing=new ArrayList<>();for(String packed:addresses){String[] fields=packed.split("\u001f",-1);String address=fields[0],district=fields.length>1?fields[1]:"";OfflineRouter.Place place=router.find(address,district);if(place==null)missing.add(address+(district.isEmpty()?"":" · "+district));else places.add(place);}if(places.size()<2)throw new Exception("Не удалось найти минимум 2 адреса");OfflineRouter.Result result=router.routeFrom(places,lastLocation.getLatitude(),lastLocation.getLongitude());runOnUiThread(()->drawRoute(result,missing));}catch(Exception ex){runOnUiThread(()->Toast.makeText(this,"Маршрут не построен: "+ex.getMessage(),Toast.LENGTH_LONG).show());}}).start();}
    private void drawRoute(OfflineRouter.Result result,List<String> missing){activeRoute=result;currentStop=0;if(routeLine!=null)mapView.getLayerManager().getLayers().remove(routeLine);for(Marker marker:stopMarkers)mapView.getLayerManager().getLayers().remove(marker);stopMarkers.clear();Paint paint=AndroidGraphicFactory.INSTANCE.createPaint();paint.setColor(AndroidGraphicFactory.INSTANCE.createColor(255,15,133,255));paint.setStrokeWidth(7*mapView.getModel().displayModel.getScaleFactor());paint.setStyle(Style.STROKE);routeLine=new Polyline(paint,AndroidGraphicFactory.INSTANCE);routeLine.setPoints(result.points);mapView.getLayerManager().getLayers().add(routeLine);double lat=lastLocation.getLatitude(),lon=lastLocation.getLongitude();StringBuilder report=new StringBuilder("Старт: моё местоположение\n\n");for(int i=0;i<result.order.size();i++){OfflineRouter.Place place=result.order.get(i);lat+=place.lat;lon+=place.lon;report.append(i+1).append(". ").append(place.query).append('\n');addStopMarker(place,i+1);}highlightDestination(result.order.get(0));mapView.getLayerManager().redrawLayers();show(lat/(result.order.size()+1),lon/(result.order.size()+1),(byte)12);mapStatus.setText("От вас: "+result.order.size()+" адресов · "+String.format(Locale.ROOT,"%.1f км",result.meters/1000));drivingButton.setEnabled(true);drivingButton.setAlpha(1f);report.append("\nОбщая длина: ").append(String.format(Locale.ROOT,"%.1f км",result.meters/1000));if(!missing.isEmpty())report.append("\n\nНе найдено: ").append(missing.size());new AlertDialog.Builder(this).setTitle("Маршрут от вашего положения").setMessage(report.toString()).setNegativeButton("Закрыть",null).setPositiveButton("Начать маршрут",(d,w)->showDrivingMode()).show();}
    private void addStopMarker(OfflineRouter.Place place,int number){int size=dp(42);android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(size,size,android.graphics.Bitmap.Config.ARGB_8888);android.graphics.Canvas canvas=new android.graphics.Canvas(image);android.graphics.Paint circle=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);circle.setColor(number==1?Color.rgb(19,170,100):Color.rgb(15,133,255));canvas.drawCircle(size/2f,size/2f,size*.46f,circle);circle.setStyle(android.graphics.Paint.Style.STROKE);circle.setStrokeWidth(dp(3));circle.setColor(Color.WHITE);canvas.drawCircle(size/2f,size/2f,size*.42f,circle);circle.setStyle(android.graphics.Paint.Style.FILL);circle.setColor(Color.WHITE);circle.setTextAlign(android.graphics.Paint.Align.CENTER);circle.setTypeface(Typeface.DEFAULT_BOLD);circle.setTextSize(dp(number>9?15:18));android.graphics.Paint.FontMetrics fm=circle.getFontMetrics();canvas.drawText(String.valueOf(number),size/2f,size/2f-(fm.ascent+fm.descent)/2,circle);org.mapsforge.core.graphics.Bitmap bitmap=AndroidGraphicFactory.convertToBitmap(new BitmapDrawable(getResources(),image));Marker marker=new Marker(new LatLong(place.lat,place.lon),bitmap,0,-size/2){@Override public boolean onTap(LatLong tap,org.mapsforge.core.model.Point layerXY,org.mapsforge.core.model.Point tapXY){if(contains(layerXY,tapXY,mapView)){mapStatus.setText(number+". "+place.query+" · на карте: "+place.label);highlightDestination(place);show(place.lat,place.lon,(byte)18);return true;}return false;}};stopMarkers.add(marker);mapView.getLayerManager().getLayers().add(marker);}
    private void highlightDestination(OfflineRouter.Place place){if(destinationCircle!=null)mapView.getLayerManager().getLayers().remove(destinationCircle);Paint fill=AndroidGraphicFactory.INSTANCE.createPaint();fill.setColor(AndroidGraphicFactory.INSTANCE.createColor(85,255,174,0));fill.setStyle(Style.FILL);Paint border=AndroidGraphicFactory.INSTANCE.createPaint();border.setColor(AndroidGraphicFactory.INSTANCE.createColor(255,255,174,0));border.setStrokeWidth(5);border.setStyle(Style.STROKE);destinationCircle=new Circle(new LatLong(place.lat,place.lon),24,fill,border);mapView.getLayerManager().getLayers().add(destinationCircle);mapView.getLayerManager().redrawLayers();}
    private void showDrivingMode(){if(activeRoute==null||activeRoute.order.isEmpty()){Toast.makeText(this,"Сначала постройте маршрут",Toast.LENGTH_SHORT).show();return;}getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(22),dp(14),dp(22),dp(8));TextView progress=label("",16,GREEN,true),address=label("",23,Color.WHITE,true),found=label("",13,Color.rgb(235,174,64),true),hint=label("Нажмите «Следующая», когда заявка выполнена",13,MUTED,false);address.setPadding(0,dp(12),0,dp(6));found.setPadding(0,0,0,dp(12));panel.addView(progress);panel.addView(address);panel.addView(found);panel.addView(hint);LinearLayout navigation=new LinearLayout(this);Button previous=control("← НАЗАД"),next=control("ГОТОВО · ДАЛЬШЕ →");navigation.addView(previous,new LinearLayout.LayoutParams(0,dp(58),1));navigation.addView(next,new LinearLayout.LayoutParams(0,dp(58),2));panel.addView(navigation);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("🚗  За рулём").setView(panel).setNegativeButton("Завершить",null).create();Runnable update=()->{OfflineRouter.Place place=activeRoute.order.get(currentStop);progress.setText("ТОЧКА "+(currentStop+1)+" ИЗ "+activeRoute.order.size());address.setText(place.query);found.setText("На карте: "+place.label);previous.setEnabled(currentStop>0);next.setText(currentStop==activeRoute.order.size()-1?"ЗАВЕРШИТЬ МАРШРУТ":"ГОТОВО · ДАЛЬШЕ →");highlightDestination(place);show(place.lat,place.lon,(byte)18);mapStatus.setText((currentStop+1)+". "+place.query);};previous.setOnClickListener(v->{if(currentStop>0){currentStop--;update.run();}});next.setOnClickListener(v->{if(currentStop+1<activeRoute.order.size()){currentStop++;update.run();}else dialog.dismiss();});dialog.setOnDismissListener(d->getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));dialog.setOnShowListener(d->{dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->dialog.dismiss());update.run();});dialog.show();}
    private void showAddress(String address,String district){mapStatus.setText("Ищу улицу и номер дома…");new Thread(()->{try{OfflineRouter.Place place=new OfflineRouter(this).find(address,district);runOnUiThread(()->{if(place==null){mapStatus.setText("Адрес не найден на офлайн-карте");return;}highlightDestination(place);show(place.lat,place.lon,(byte)18);mapStatus.setText("Дом выделен · на карте: "+place.label);});}catch(Exception ex){runOnUiThread(()->mapStatus.setText("Не удалось найти адрес"));}}).start();}
    private void showMyLocation(){if(android.os.Build.VERSION.SDK_INT>=23&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_PERMISSION);return;}locate();}
    @SuppressWarnings("MissingPermission") private void locate(){mapStatus.setText("Определяю положение по GPS…");LocationManager manager=(LocationManager)getSystemService(Context.LOCATION_SERVICE);Location best=null;for(String provider:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER})try{Location value=manager.getLastKnownLocation(provider);if(value!=null&&(best==null||value.getTime()>best.getTime()))best=value;}catch(Exception ignored){}if(best!=null)displayLocation(best);LocationListener listener=new LocationListener(){@Override public void onLocationChanged(Location location){displayLocation(location);manager.removeUpdates(this);}};try{if(manager.isProviderEnabled(LocationManager.GPS_PROVIDER))manager.requestSingleUpdate(LocationManager.GPS_PROVIDER,listener,null);else if(manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER))manager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER,listener,null);else mapStatus.setText("Включите геолокацию на телефоне");}catch(Exception ex){mapStatus.setText("Геолокация недоступна");}}
    private void displayLocation(Location location){lastLocation=location;LatLong point=new LatLong(location.getLatitude(),location.getLongitude());if(locationCircle!=null)mapView.getLayerManager().getLayers().remove(locationCircle);Paint fill=AndroidGraphicFactory.INSTANCE.createPaint();fill.setColor(AndroidGraphicFactory.INSTANCE.createColor(210,20,130,255));fill.setStyle(Style.FILL);Paint stroke=AndroidGraphicFactory.INSTANCE.createPaint();stroke.setColor(AndroidGraphicFactory.INSTANCE.createColor(255,255,255,255));stroke.setStrokeWidth(3);stroke.setStyle(Style.STROKE);locationCircle=new Circle(point,10,fill,stroke);mapView.getLayerManager().getLayers().add(locationCircle);show(point.latitude,point.longitude,(byte)16);mapStatus.setText("Вы здесь · точность ±"+Math.round(location.getAccuracy())+" м");mapView.getLayerManager().redrawLayers();if(pendingRoute!=null){ArrayList<String> route=pendingRoute;pendingRoute=null;buildRoute(route);}}
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){super.onRequestPermissionsResult(requestCode,permissions,results);if(requestCode==LOCATION_PERMISSION&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)locate();else if(requestCode==LOCATION_PERMISSION)mapStatus.setText("Нет разрешения на геолокацию");}
    private void show(double lat,double lon,byte zoom){if(mapView==null)return;mapView.setCenter(new LatLong(lat,lon));mapView.setZoomLevel(zoom);}
    private TextView label(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(color);view.setGravity(Gravity.CENTER_VERTICAL);if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private GradientDrawable rounded(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),Color.rgb(57,75,65));return d;}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override protected void onDestroy(){if(mapView!=null)mapView.destroyAll();AndroidGraphicFactory.clearResourceMemoryCache();super.onDestroy();}
}
