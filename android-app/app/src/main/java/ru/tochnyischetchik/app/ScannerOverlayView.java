package ru.tochnyischetchik.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

public class ScannerOverlayView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF frame=new RectF();
    public ScannerOverlayView(Context context){super(context);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight();float fw=Math.min(w*0.86f,dp(360));float fh=Math.min(dp(220),h*0.28f);float left=(w-fw)/2f,top=(h-fh)/2f-10;frame.set(left,top,left+fw,top+fh);
        paint.setStyle(Paint.Style.FILL);paint.setColor(0x8A000000);canvas.drawRect(0,0,w,top,paint);canvas.drawRect(0,top,left,top+fh,paint);canvas.drawRect(left+fw,top,w,top+fh,paint);canvas.drawRect(0,top+fh,w,h,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(5));paint.setStrokeCap(Paint.Cap.ROUND);paint.setColor(0xFF34C783);float c=dp(34);canvas.drawLine(left,top,left+c,top,paint);canvas.drawLine(left,top,left,top+c,paint);canvas.drawLine(left+fw-c,top,left+fw,top,paint);canvas.drawLine(left+fw,top,left+fw,top+c,paint);canvas.drawLine(left,top+fh-c,left,top+fh,paint);canvas.drawLine(left,top+fh,left+c,top+fh,paint);canvas.drawLine(left+fw-c,top+fh,left+fw,top+fh,paint);canvas.drawLine(left+fw,top+fh-c,left+fw,top+fh,paint);
        float phase=(SystemClock.uptimeMillis()%2200L)/2200f;float y=top+dp(10)+(fh-dp(20))*phase;paint.setStyle(Paint.Style.FILL);paint.setShader(new android.graphics.LinearGradient(left,y,left+fw,y,new int[]{0x0034C783,0xFF34C783,0x0034C783},null,android.graphics.Shader.TileMode.CLAMP));canvas.drawRoundRect(left+dp(8),y-dp(1),left+fw-dp(8),y+dp(1),dp(2),dp(2),paint);paint.setShader(null);postInvalidateDelayed(16);}
    private float dp(float n){return n*getResources().getDisplayMetrics().density;}
}
