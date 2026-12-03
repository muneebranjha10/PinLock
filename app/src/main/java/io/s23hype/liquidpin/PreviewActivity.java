package io.s23hype.liquidpin;
import android.app.Activity;
import android.os.Bundle;
import android.graphics.*;
import android.view.View;
/** Noninteractive geometry preview, never used for authentication. */
public final class PreviewActivity extends Activity {
 @Override public void onCreate(Bundle b) {
 super.onCreate(b);
 getWindow().getDecorView().setSystemUiVisibility(5894);
 setContentView(new View(this) {
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 void label(Canvas c,String s,float x,float y,float size,int color){
 p.setStyle(Paint.Style.FILL);p.setShader(null);p.setColor(color);p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
 }
 @Override protected void onDraw(Canvas c){
 float w=getWidth(),h=getHeight(),cx=w/2,r=w*Geometry.DIAMETER/2;
 c.drawColor(0xff20252c);
 p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
 float ly=h*Geometry.LOCK_Y;
 c.drawRoundRect(cx-w*.017f,ly-w*.005f,cx+w*.017f,ly+w*.022f,w*.004f,w*.004f,p);
 p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w*.004f);
 c.drawRoundRect(cx-w*.010f,ly-w*.024f,cx+w*.010f,ly+w*.005f,w*.009f,w*.009f,p);
 label(c,"Enter password",cx,h*Geometry.TITLE_Y,w*46f/829f,Color.WHITE);
 p.setStyle(Paint.Style.FILL);p.setColor(0x33ffffff);
 for(int i=0;i<6;i++)c.drawCircle(cx+(i-2.5f)*w*Geometry.DOT_STEP,h*Geometry.DOT_Y,w*Geometry.DOT_DIAMETER/2,p);
 // Compress spacing only if a shorter aspect ratio would cause overlap.
 float sy=Math.min(w*Geometry.STEP_Y,Math.max(0,(h*Geometry.EMERGENCY_Y-h*Geometry.ROW_Y-r-w*.07f)/3));
 for(int i=0;i<10;i++){
 int n=(i+1)%10;float x=cx+((i==9?1:i%3)-1)*w*Geometry.STEP_X,y=h*Geometry.ROW_Y+(i/3)*sy;
 p.setStyle(Paint.Style.FILL);p.setColor(0x28ffffff);c.drawCircle(x,y,r,p);
 p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w*.002f);p.setColor(0x55ffffff);c.drawCircle(x,y,r,p);
 label(c,Integer.toString(n),x,y,w*Geometry.NUMBER_EM,Color.WHITE);
 }
 float y=h*Geometry.EMERGENCY_Y;p.setStyle(Paint.Style.FILL);p.setColor(0x22ffffff);
 c.drawRoundRect(cx-w*.174f,y-w*.039f,cx+w*.174f,y+w*.039f,w*.039f,w*.039f,p);
 label(c,"Emergency call",cx,y,w*32f/829f,Color.WHITE);
 label(c,"NONINTERACTIVE PHASE 1 PREVIEW",cx,h*.975f,w*.024f,0xffb5bbc2);
 }
 });
 }
}
