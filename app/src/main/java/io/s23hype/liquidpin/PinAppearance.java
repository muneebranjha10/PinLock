package io.s23hype.liquidpin;

import android.animation.ValueAnimator;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.os.SystemClock;
import android.view.animation.PathInterpolator;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Cosmetic only. Native digits, layout, hit targets and authentication are not modified. */
public final class PinAppearance implements IXposedHookLoadPackage {
 private static final String PKG="com.android.systemui";
 private static final String ROOT="com.android.keyguard.KeyguardSecPINView";
 private static final String KEY="com.android.keyguard.SecNumPadKey";
 private static final String BASE="com.android.keyguard.NumPadKey";
 private static final WeakHashMap<View,State> states=new WeakHashMap<>();
 private static boolean reported,failed;
 private static final class State {
  Drawable original;
  GlassCircle skin;
  int left,top,right,bottom;
  ViewTreeObserver.OnPreDrawListener listener;
  boolean shown;
 }
 @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
  if(!PKG.equals(p.packageName)||!PKG.equals(p.processName))return;
  try{
   Class<?> key=XposedHelpers.findClass(KEY,p.classLoader);
   Class<?> base=XposedHelpers.findClass(BASE,p.classLoader);
   int layout=XposedBridge.hookAllMethods(key,"onLayout",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam a){safe((ViewGroup)a.thisObject);}
   }).size();
   XposedBridge.hookAllMethods(key,"updateViewStyle",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam a){
     ViewGroup v=(ViewGroup)a.thisObject;v.post(()->safe(v));
    }
   });
   XposedBridge.hookAllMethods(key,"onAttachedToWindow",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam a){
     ViewGroup v=(ViewGroup)a.thisObject;v.post(()->safe(v));
    }
   });
   XposedBridge.hookAllMethods(key,"onDetachedFromWindow",new XC_MethodHook(){
    @Override protected void beforeHookedMethod(MethodHookParam a){try{restore((ViewGroup)a.thisObject);}catch(Throwable ignored){}}
   });
   // Only observe the generic visual press/release state. No touch coordinates,
   // digit values, PIN text, input history, click listeners or results are accessed.
   XposedHelpers.findAndHookMethod(base,"onTouchEvent",MotionEvent.class,new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam a){
     try {
      View k=(View)a.thisObject;
      if(!(k instanceof ViewGroup)||!KEY.equals(k.getClass().getName())||!(a.args[0] instanceof MotionEvent))return;
      State s=states.get(k);
      if(s==null||k.getBackground()!=s.skin){safe((ViewGroup)k);s=states.get(k);}
      if(s==null)return;
      int action=((MotionEvent)a.args[0]).getActionMasked();
      if(action==MotionEvent.ACTION_DOWN&&k.isEnabled())s.skin.touch(true);
      else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_OUTSIDE)s.skin.touch(false);
     }catch(Throwable ignored){}
    }
   });
   XposedBridge.log("PinLock 0.6: layout="+layout+" native press hook installed");
   try {
    Class<?> pin=XposedHelpers.findClass("com.android.keyguard.KeyguardPINView",p.classLoader);
    int count=XposedBridge.hookAllMethods(pin,"startAppearAnimation",new XC_MethodHook(){
     @Override protected void afterHookedMethod(MethodHookParam a){
      if(a.thisObject instanceof ViewGroup&&ROOT.equals(a.thisObject.getClass().getName())){
       ViewGroup v=(ViewGroup)a.thisObject;v.post(()->startEntrance(v));
      }
     }
    }).size();
    XposedBridge.log("PinLock 0.6: native entrance hooks="+count);
   }catch(Throwable ignored){XposedBridge.log("PinLock 0.6: native entrance signal unavailable; visibility fallback enabled");}
  }catch(Throwable e){XposedBridge.log("PinLock 0.6: setup failed "+e.getClass().getSimpleName());}
 }
 private static void startEntrance(ViewGroup parent){
  try {
   for(int i=0;i<parent.getChildCount();i++){
    View child=parent.getChildAt(i);
    if(!(child instanceof ViewGroup))continue;
    if(KEY.equals(child.getClass().getName())){
     ViewGroup key=(ViewGroup)child;safe(key);State state=states.get(key);
     if(state!=null){state.shown=true;state.skin.animateEntrance();}
    }else startEntrance((ViewGroup)child);
   }
  }catch(Throwable ignored){}
 }
 private static View root(View v){
  while(v!=null){
   if(ROOT.equals(v.getClass().getName()))return v;
   v=v.getParent() instanceof View?(View)v.getParent():null;
  }return null;
 }
 private static boolean supported(View r){
  Configuration c=r.getResources().getConfiguration();
  return c.orientation==Configuration.ORIENTATION_PORTRAIT&&c.screenWidthDp<600&&c.fontScale<=1.2f;
 }
 private static void safe(ViewGroup k){
  try{apply(k);}catch(Throwable e){try{restore(k);}catch(Throwable ignored){}if(!failed){failed=true;XposedBridge.log("PinLock 0.6: visual fallback "+e.getClass().getSimpleName());}}
 }
 private static void restore(ViewGroup k){
  State s=states.remove(k);if(s==null)return;
  ViewTreeObserver o=k.getViewTreeObserver();
  if(o.isAlive()&&s.listener!=null)o.removeOnPreDrawListener(s.listener);
  s.skin.stop();
  if(k.getBackground()==s.skin){k.setBackground(s.original);k.setPadding(s.left,s.top,s.right,s.bottom);}
 }
 private static void apply(ViewGroup k){
  View r=root(k);
  if(r==null||!supported(r)||k.getWidth()<=0||k.getHeight()<=0){restore(k);return;}
  if(!k.isAttachedToWindow())return;
  State s=states.get(k);
  if(s==null){
   s=new State();
   s.original=k.getBackground();
   s.left=k.getPaddingLeft();s.top=k.getPaddingTop();s.right=k.getPaddingRight();s.bottom=k.getPaddingBottom();
   s.skin=new GlassCircle(s.left,s.top,s.right,s.bottom);
   states.put(k,s);
   final State state=s;
   final WeakReference<View> ref=new WeakReference<>(k);
   s.listener=()->{
    View v=ref.get();
    if(v==null)return true;
    try{
     View pin=root(v);
     if(pin==null||!supported(pin)){restore((ViewGroup)v);return true;}
     boolean now=v.isShown()&&v.getWindowVisibility()==View.VISIBLE&&v.getAlpha()>.01f;
     if(now&&v.getBackground()!=state.skin)safe((ViewGroup)v);
     if(now&&!state.shown)state.skin.animateEntrance();
     else if(!now&&state.shown)state.skin.stop();
     state.shown=now;
    }catch(Throwable ignored){}
    return true;
   };
   k.getViewTreeObserver().addOnPreDrawListener(s.listener);
  }
  if(k.getBackground()!=s.skin){
   s.original=k.getBackground();
   s.left=k.getPaddingLeft();s.top=k.getPaddingTop();s.right=k.getPaddingRight();s.bottom=k.getPaddingBottom();
   s.skin.padding.set(s.left,s.top,s.right,s.bottom);
   k.setBackground(s.skin);
   k.setPadding(s.left,s.top,s.right,s.bottom);
  }
  // Restrict expansion to the native hit target. Never move or resize a digit.
  float d=Math.min(Math.min(k.getWidth(),k.getHeight())*.82f,r.getWidth()*Geometry.DIAMETER);
  s.skin.setDiameter(d);
  if(!reported){reported=true;XposedBridge.log("PinLock 0.6: cosmetic glass attached; native labels untouched");}
 }
 private static final class GlassCircle extends Drawable {
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Rect padding=new Rect();
  float diameter,press,entrance=1f;
  int alpha=255;
  boolean pressed,touchActive;
  long lastDown,lastEntrance;
  ValueAnimator pressAnimator,entranceAnimator;
  final Runnable release=()->animatePress(false);
  GlassCircle(int l,int t,int r,int b){padding.set(l,t,r,b);}
  void setDiameter(float d){if(Math.abs(diameter-d)>.1f){diameter=d;invalidateSelf();}}
  @Override public boolean getPadding(Rect p){p.set(padding);return padding.left!=0||padding.top!=0||padding.right!=0||padding.bottom!=0;}
  @Override public boolean isStateful(){return true;}
  @Override protected boolean onStateChange(int[] state){
   // Accessibility and keyboard input can also drive the native pressed state.
   boolean down=false,enabled=false;
   for(int x:state){if(x==android.R.attr.state_pressed)down=true;if(x==android.R.attr.state_enabled)enabled=true;}
   if(touchActive)return false;
   if(down&&enabled){animatePress(true);return true;}
   if(pressed){animatePress(false);return true;}
   return false;
  }
  void touch(boolean down){
   unscheduleSelf(release);
   if(down){
    touchActive=true;
    lastDown=SystemClock.uptimeMillis();
    animatePress(true);
   }else{
    // Short taps must show the highlight instead of being immediately cancelled.
    long when=Math.max(SystemClock.uptimeMillis(),lastDown+82);
    if(when>SystemClock.uptimeMillis())scheduleSelf(release,when);
    else animatePress(false);
    touchActive=false;
   }
  }
  void animatePress(boolean down){
   if(down==pressed)return;
   pressed=down;
   if(pressAnimator!=null)pressAnimator.cancel();
   pressAnimator=ValueAnimator.ofFloat(press,down?1f:0f);
   pressAnimator.setDuration(down?85:230);
   pressAnimator.setInterpolator(down?new PathInterpolator(.18f,.75f,.22f,1f):new PathInterpolator(.18f,.7f,.26f,1f));
   pressAnimator.addUpdateListener(a->{press=(Float)a.getAnimatedValue();invalidateSelf();});
   pressAnimator.start();
  }
  void animateEntrance(){
   long now=SystemClock.uptimeMillis();
   if(lastEntrance>0&&now-lastEntrance<280)return;
   lastEntrance=now;
   if(entranceAnimator!=null)entranceAnimator.cancel();
   entrance=0f;
   entranceAnimator=ValueAnimator.ofFloat(0f,1f);
   entranceAnimator.setDuration(235);
   entranceAnimator.setInterpolator(new PathInterpolator(.17f,.82f,.25f,1f));
   entranceAnimator.addUpdateListener(a->{entrance=(Float)a.getAnimatedValue();invalidateSelf();});
   entranceAnimator.start();
  }
  void stop(){
   if(pressAnimator!=null){pressAnimator.cancel();pressAnimator=null;}
   if(entranceAnimator!=null){entranceAnimator.cancel();entranceAnimator=null;}
   unscheduleSelf(release);
   press=0;pressed=false;touchActive=false;entrance=1;lastEntrance=0;invalidateSelf();
  }
  @Override public void jumpToCurrentState(){
   // Samsung may call this during touch feedback. Keep the current press
   // animation, but allow the explicit release and detach paths to finish it.
  }
  @Override public void draw(Canvas c){
   Rect b=getBounds();
   float progress=Math.max(0,Math.min(1,entrance));
   float cx=b.exactCenterX(),cy=b.exactCenterY()+(1-progress)*b.height()*.09f;
   float radius=Math.min(diameter*.5f*(1+.19f*press)*(.92f+.08f*progress),Math.min(b.width(),b.height())*.495f);
   if(radius<=0)return;
   float glow=Math.max(0,Math.min(1,press)),a=alpha/255f*progress;
   paint.setStyle(Paint.Style.FILL);
   int top=Color.argb((int)((47+glow*175)*a),255,255,255);
   int bottom=Color.argb((int)((22+glow*155)*a),255,255,255);
   paint.setColor(Color.WHITE);
   paint.setShader(new LinearGradient(cx-radius,cy-radius,cx+radius,cy+radius,top,bottom,Shader.TileMode.CLAMP));
   c.drawCircle(cx,cy,radius,paint);
   paint.setShader(null);
   paint.setStyle(Paint.Style.STROKE);
   paint.setStrokeWidth(Math.max(1,radius*.013f));
   paint.setColor(Color.WHITE);
   paint.setShader(new LinearGradient(cx-radius,cy-radius,cx+radius,cy+radius,
    Color.argb((int)((103+glow*100)*a),255,255,255),Color.argb((int)((36+glow*50)*a),255,255,255),Shader.TileMode.CLAMP));
   c.drawCircle(cx,cy,radius-paint.getStrokeWidth()/2,paint);
   paint.setShader(null);
  }
  @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
  @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}
