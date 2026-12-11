package ru.tochnyischetchik.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;
import android.app.AlertDialog;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.ResultPoint;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.LuminanceSource;
import com.google.zxing.client.android.Intents;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.BarcodeView;
import com.journeyapps.barcodescanner.DefaultDecoderFactory;
import com.journeyapps.barcodescanner.camera.CameraSettings;
import java.util.Arrays;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.common.Barcode;

public class BarcodeCaptureActivity extends Activity {
    private static final int PICK_IMAGE=601;
    private BarcodeView camera; private boolean torch; private boolean delivered; private TextView status,zoomText; private String candidate=""; private long candidateTime; private int zoomLevel;
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(Color.rgb(14,21,18));FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        camera=new BarcodeView(this);List<BarcodeFormat> formats=supportedFormats();Map<DecodeHintType,Object> hints=new EnumMap<>(DecodeHintType.class);hints.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);camera.setDecoderFactory(new DefaultDecoderFactory(formats,hints,"UTF-8",0));CameraSettings cs=new CameraSettings();cs.setAutoFocusEnabled(true);cs.setContinuousFocusEnabled(true);camera.setCameraSettings(cs);root.addView(camera,new FrameLayout.LayoutParams(-1,-1));
        root.addView(new ScannerOverlayView(this),new FrameLayout.LayoutParams(-1,-1));LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setGravity(Gravity.CENTER_HORIZONTAL);panel.setPadding(dp(20),dp(16),dp(20),dp(16));panel.setBackground(rounded(0xE617211C,20,0xFF2A3931));panel.setElevation(dp(8));FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);pp.setMargins(dp(16),dp(22),dp(16),0);root.addView(panel,pp);
        panel.addView(text("УМНЫЙ СКАНЕР",20,Color.WHITE,true));TextView sub=text("Держите код ровно — результат проверяется дважды",12,0xFFB4C2BA,false);sub.setGravity(Gravity.CENTER);sub.setPadding(0,dp(5),0,0);panel.addView(sub);status=text("Поиск штрихкода…",13,0xFF34C783,true);status.setGravity(Gravity.CENTER);status.setPadding(0,dp(7),0,0);panel.addView(status);
        LinearLayout zoom=new LinearLayout(this);zoom.setGravity(Gravity.CENTER);zoom.setPadding(dp(3),dp(3),dp(3),dp(3));zoom.setBackground(rounded(0xE617211C,18,0xFF34483D));Button minus=button("−");Button plus=button("+");zoomText=text("Зум 1×",12,Color.WHITE,true);zoomText.setGravity(Gravity.CENTER);zoom.addView(minus,new LinearLayout.LayoutParams(dp(64),dp(44)));zoom.addView(zoomText,new LinearLayout.LayoutParams(dp(100),dp(44)));zoom.addView(plus,new LinearLayout.LayoutParams(dp(64),dp(44)));minus.setOnClickListener(v->changeZoom(-1));plus.setOnClickListener(v->changeZoom(1));FrameLayout.LayoutParams zp=new FrameLayout.LayoutParams(-2,dp(50),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);zp.setMargins(0,0,0,dp(86));root.addView(zoom,zp);
        LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER);controls.setPadding(dp(8),dp(9),dp(8),dp(14));controls.setBackground(rounded(0xF217211C,22,0xFF2A3931));Button close=button("Назад");close.setOnClickListener(v->finish());controls.addView(close);Button photo=button("Фото");photo.setOnClickListener(v->pickImage());controls.addView(photo);Button manual=button("Ввод");manual.setOnClickListener(v->manualEntry());controls.addView(manual);Button light=button("Свет");light.setOnClickListener(v->{torch=!torch;camera.setTorch(torch);light.setText(torch?"Выкл":"Свет");});controls.addView(light);FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);cp.setMargins(dp(10),0,dp(10),dp(8));root.addView(controls,cp);setContentView(root);
        camera.decodeContinuous(new BarcodeCallback(){@Override public void barcodeResult(BarcodeResult result){if(delivered||result.getText()==null||result.getText().trim().isEmpty())return;String value=result.getText().trim();long now=System.currentTimeMillis();if(!value.equals(candidate)||now-candidateTime>1500){candidate=value;candidateTime=now;status.setText("Проверяю: "+value);return;}deliver(value,result.getBarcodeFormat().toString());}@Override public void possibleResultPoints(List<ResultPoint> points){}});
        new Handler(Looper.getMainLooper()).postDelayed(()->{if(!delivered&&candidate.isEmpty())status.setText("Не читается? Включите свет или выберите ФОТО");},8000);
    }
    private List<BarcodeFormat> supportedFormats(){return Arrays.asList(BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,BarcodeFormat.UPC_A,BarcodeFormat.UPC_E,BarcodeFormat.ITF,BarcodeFormat.CODABAR,BarcodeFormat.CODE_128,BarcodeFormat.CODE_39,BarcodeFormat.CODE_93,BarcodeFormat.QR_CODE,BarcodeFormat.DATA_MATRIX,BarcodeFormat.AZTEC,BarcodeFormat.PDF_417);}
    private void changeZoom(int direction){try{camera.changeCameraParameters(parameters->{if(parameters.isZoomSupported()){int max=parameters.getMaxZoom();int step=Math.max(1,max/8);zoomLevel=Math.max(0,Math.min(max,zoomLevel+direction*step));parameters.setZoom(zoomLevel);final int shown=Math.max(1,Math.round(1f+3f*zoomLevel/Math.max(1,max)));runOnUiThread(()->zoomText.setText("ЗУМ "+shown+"×"));}return parameters;});}catch(Exception ignored){status.setText("Зум камеры недоступен");}}
    private void pickImage(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_IMAGE);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==PICK_IMAGE&&resultCode==RESULT_OK&&data!=null&&data.getData()!=null){camera.pause();status.setText("Усиленная обработка фотографии…");new Thread(()->decodeImage(data)).start();}}
    private void decodeImage(Intent data){try{BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(data.getData())){BitmapFactory.decodeStream(in,null,bounds);}int sample=1;while(Math.max(bounds.outWidth,bounds.outHeight)/sample>1800)sample*=2;BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=sample;Bitmap source;try(InputStream in=getContentResolver().openInputStream(data.getData())){source=BitmapFactory.decodeStream(in,null,options);}if(source==null)throw new Exception("Изображение не открывается");for(int angle:new int[]{0,90,180,270}){Bitmap image=source;if(angle!=0){Matrix m=new Matrix();m.postRotate(angle);image=Bitmap.createBitmap(source,0,0,source.getWidth(),source.getHeight(),m,true);}com.google.zxing.Result found=decodeBitmap(image);if(image!=source)image.recycle();if(found!=null){source.recycle();String value=found.getText();String format=found.getBarcodeFormat().toString();runOnUiThread(()->deliver(value,format));return;}}source.recycle();throw new Exception("Штрихкод не найден");}catch(Exception ex){runOnUiThread(()->{status.setText(ex.getMessage()+". Попробуйте другое фото");camera.resume();});}}
    private com.google.zxing.Result decodeBitmap(Bitmap bitmap){try{int w=bitmap.getWidth(),h=bitmap.getHeight();int[] pixels=new int[w*h];bitmap.getPixels(pixels,0,w,0,0,w,h);RGBLuminanceSource source=new RGBLuminanceSource(w,h,pixels);Map<DecodeHintType,Object> hints=new EnumMap<>(DecodeHintType.class);hints.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);hints.put(DecodeHintType.POSSIBLE_FORMATS,supportedFormats());int[][] zones={{0,0,w,h},{0,h/4,w,h/2},{w/4,0,w/2,h},{0,0,w,h/2},{0,h/2,w,h/2},{w/10,h/10,w*8/10,h*8/10}};for(int[] z:zones){LuminanceSource part=(z[0]==0&&z[1]==0&&z[2]==w&&z[3]==h)?source:source.crop(z[0],z[1],Math.max(1,z[2]),Math.max(1,z[3]));com.google.zxing.Result result=decodeSource(part,hints);if(result==null)result=decodeSource(part.invert(),hints);if(result!=null)return result;}return decodeMlKit(bitmap);}catch(Exception ignored){return null;}}
    private com.google.zxing.Result decodeMlKit(Bitmap bitmap){BarcodeScanner scanner=null;try{BarcodeScannerOptions options=new BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).enableAllPotentialBarcodes().build();scanner=BarcodeScanning.getClient(options);List<Barcode> codes=Tasks.await(scanner.process(InputImage.fromBitmap(bitmap,0)),12,TimeUnit.SECONDS);Barcode best=null;int bestArea=-1;for(Barcode code:codes){String value=code.getRawValue();if(value==null||value.trim().isEmpty())continue;android.graphics.Rect box=code.getBoundingBox();int area=box==null?0:box.width()*box.height();if(best==null||area>bestArea){best=code;bestArea=area;}}if(best==null)return null;return new com.google.zxing.Result(best.getRawValue().trim(),null,null,BarcodeFormat.CODE_128);}catch(Exception ignored){return null;}finally{if(scanner!=null)scanner.close();}}
    private com.google.zxing.Result decodeSource(LuminanceSource source,Map<DecodeHintType,Object> hints){try{return new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(source)),hints);}catch(Exception ignored){}try{return new MultiFormatReader().decode(new BinaryBitmap(new GlobalHistogramBinarizer(source)),hints);}catch(Exception ignored){return null;}}
    private void manualEntry(){camera.pause();EditText value=new EditText(this);value.setHint("Штрихкод или серийный номер");value.setSingleLine(true);new AlertDialog.Builder(this).setTitle("Ручной ввод").setView(value).setNegativeButton("Отмена",(d,w)->camera.resume()).setPositiveButton("Готово",(d,w)->{String code=value.getText().toString().trim();if(code.isEmpty())camera.resume();else deliver(code,"MANUAL");}).setOnCancelListener(d->camera.resume()).show();}
    private void deliver(String value,String format){if(delivered)return;delivered=true;status.setText("✓ Код распознан");try{((Vibrator)getSystemService(VIBRATOR_SERVICE)).vibrate(90);}catch(Exception ignored){}Intent data=new Intent();data.putExtra(Intents.Scan.RESULT,value);data.putExtra(Intents.Scan.RESULT_FORMAT,format);setResult(RESULT_OK,data);finish();}
    @Override protected void onResume(){super.onResume();camera.resume();}@Override protected void onPause(){camera.pause();super.onPause();}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(11);b.setTextColor(Color.WHITE);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),rounded(0xFF137A4E,14,0xFF1D9964),null));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(50),1);p.setMargins(dp(3),0,dp(3),0);b.setLayoutParams(p);return b;}
    private GradientDrawable rounded(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);return v;}private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
