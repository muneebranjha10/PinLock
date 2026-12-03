package io.s23hype.liquidpin;
import android.animation.ValueAnimator;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;
import android.widget.ImageView;
import java.util.WeakHashMap;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Appearance only: never inspect PIN input, intercept touches, or modify verification. */
public final class PinAppearance implements IXposedHookLoadPackage {
 private static final String PKG="com.android.systemui",ROOT="com.android.keyguard.KeyguardSecPINView",KEY="com.android.keyguard.SecNumPadKey";
 private static final WeakHashMap<View,State> states=new WeakHashMap<>();
 private static boolean reported,failed;
 private static final class State {
  Drawable original; GlassCircle skin;
  int left,top,right,bottom;
  int lettersVisibility;
  boolean hiddenLetters;
  float originalX,originalY;
 }
 @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
  if(!PKG.equals(p.packageName)||!PKG.equals(p.processName))return;
  try {
   Class<?> key=XposedHelpers.findClass(KEY,p.classLoader);
   int n=XposedBridge.hookAllMethods(key,"onLayout",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam a){safe((ViewGroup)a.thisObject);}
   }).size();
   XposedBridge.hookAllMethods(key,"updateViewStyle",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam a){ViewGroup v=(ViewGroup)a.thisObject;v.post(()->safe(v));}
   });
   XposedBridge.hookAllMethods(key,"onAttachedToWindow",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam a){ViewGroup v=(ViewGroup)a.thisObject;v.post(()->safe(v));}
   });
   XposedBridge.hookAllMethods(key,"onDetachedFromWindow",new XC_MethodHook(){
    @Override protected void beforeHookedMethod(MethodHookParam a){try{restore((ViewGroup)a.thisObject);}catch(Throwable ignored){}}
   });
   XposedBridge.log("PinLock 0.4: native layout hooks="+n);
  }catch(Throwable e){XposedBridge.log("PinLock 0.4: setup failed "+e.getClass().getSimpleName());}
 }
 private static View root(View v){
  while(v!=null){
   if(ROOT.equals(v.getClass().getName()))return v;
   v=v.getParent() instanceof View?(View)v.getParent():null;
  }return null;
 }
 private static <T> T field(View v,String name,Class<T> type){
  try{Object o=XposedHelpers.getObjectField(v,name);return type.isInstance(o)?type.cast(o):null;}catch(Throwable ignored){return null;}
 }
 private static boolean supported(View r){
  Configuration c=r.getResources().getConfiguration();
  return c.orientation==Configuration.ORIENTATION_PORTRAIT&&c.screenWidthDp<600&&c.fontScale<=1.2f;
 }
 private static boolean visible(View v){
  return v!=null&&v.getVisibility()==View.VISIBLE&&v.getAlpha()>.01f&&v.getWidth()>0&&v.getHeight()>0;
 }
 private static void safe(ViewGroup k){
  try{apply(k);}catch(Throwable e){try{restore(k);}catch(Throwable ignored){}if(!failed){failed=true;XposedBridge.log("PinLock 0.4: fallback "+e.getClass().getSimpleName());}}
 }
 private static void restore(ViewGroup k){
  State s=states.remove(k);if(s==null)return;
  s.skin.stop();
  if(k.getBackground()==s.skin){k.setBackground(s.original);k.setPadding(s.left,s.top,s.right,s.bottom);}
  TextView digit=field(k,"mDigitText",TextView.class),letters=field(k,"mKlondikeText",TextView.class);
  if(digit!=null){digit.setTranslationX(s.originalX);digit.setTranslationY(s.originalY);}
  if(letters!=null&&s.hiddenLetters&&letters.getVisibility()==View.INVISIBLE)letters.setVisibility(s.lettersVisibility);
 }
 private static void apply(ViewGroup k){
  View r=root(k);if(r==null||!supported(r)||k.getWidth()<=0||k.getHeight()<=0){restore(k);return;}
  TextView digit=field(k,"mDigitText",TextView.class),letters=field(k,"mKlondikeText",TextView.class);
  ImageView image=field(k,"mDigitImage",ImageView.class);
  // Do not replace or guess digit content; use whichever native renderer Samsung exposes.
  boolean imageMode=visible(image)&&image.getDrawable()!=null;
  boolean textMode=visible(digit)&&!imageMode;
  if(!imageMode&&!textMode){restore(k);return;}
  State s=states.get(k);
  if(s==null){
   s=new State();s.original=k.getBackground();
   s.left=k.getPaddingLeft();s.top=k.getPaddingTop();s.right=k.getPaddingRight();s.bottom=k.getPaddingBottom();
   if(digit!=null){s.originalX=digit.getTranslationX();s.originalY=digit.getTranslationY();}
   s.lettersVisibility=letters==null?View.GONE:letters.getVisibility();
   s.skin=new GlassCircle(s.left,s.top,s.right,s.bottom);
   states.put(k,s);
  }
  // Keep Samsung's measured child bounds, text style, visibility, alpha, and padding.
  // If a native label cannot fit, retain the native label position instead.
  if(k.getBackground()!=s.skin){
   s.original=k.getBackground();
   s.left=k.getPaddingLeft();s.top=k.getPaddingTop();s.right=k.getPaddingRight();s.bottom=k.getPaddingBottom();
   s.skin.padding.set(s.left,s.top,s.right,s.bottom);
   k.setBackground(s.skin);k.setPadding(s.left,s.top,s.right,s.bottom);
  }
  s.skin.setDiameter(Math.min(Math.min(k.getWidth(),k.getHeight())*.92f,r.getWidth()*Geometry.DIAMETER));
  if(textMode&&digit!=null&&digit.getWidth()<=k.getWidth()&&digit.getHeight()<=k.getHeight()){
   if(letters!=null&&letters.getVisibility()==View.VISIBLE){s.lettersVisibility=View.VISIBLE;letters.setVisibility(View.INVISIBLE);s.hiddenLetters=true;}
   float dx=(k.getWidth()-digit.getWidth())*.5f-digit.getLeft(),dy=(k.getHeight()-digit.getHeight())*.5f-digit.getTop();
   digit.setTranslationX(dx);digit.setTranslationY(dy);
  }else{
   if(digit!=null){digit.setTranslationX(s.originalX);digit.setTranslationY(s.originalY);}
   if(letters!=null&&s.hiddenLetters&&letters.getVisibility()==View.INVISIBLE){letters.setVisibility(s.lettersVisibility);s.hiddenLetters=false;}
  }
  if(!reported){reported=true;XposedBridge.log("PinLock 0.4: native label-preserving glass active");}
 }
 private static final class GlassCircle extends Drawable {
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final Rect padding=new Rect();
  float diameter,press=0f;int alpha=255;boolean pressed;ValueAnimator animator;
  GlassCircle(int l,int t,int r,int b){padding.set(l,t,r,b);}
  void setDiameter(float d){if(Math.abs(diameter-d)>.1f){diameter=d;invalidateSelf();}}
  @Override public boolean getPadding(Rect p){p.set(padding);return !padding.isEmpty()||padding.left!=0||padding.top!=0||padding.right!=0||padding.bottom!=0;}
  @Override public boolean isStateful(){return true;}
  @Override protected boolean onStateChange(int[] state){
   boolean down=false,enabled=false;
   for(int x:state){if(x==android.R.attr.state_pressed)down=true;if(x==android.R.attr.state_enabled)enabled=true;}
   down=down&&enabled;if(down==pressed)return false;pressed=down;
   if(animator!=null)animator.cancel();
   animator=ValueAnimator.ofFloat(press,down?1f:0f);
   animator.setDuration(down?95:320);
   animator.setInterpolator(down?new DecelerateInterpolator():new OvershootInterpolator(1.15f));
   animator.addUpdateListener(a->{press=(Float)a.getAnimatedValue();invalidateSelf();});animator.start();return true;
  }
  void stop(){if(animator!=null){animator.cancel();animator=null;}press=0;pressed=false;invalidateSelf();}
  @Override public void jumpToCurrentState(){stop();}
  @Override public void draw(Canvas c){
   Rect b=getBounds();float cx=b.exactCenterX(),cy=b.exactCenterY();
   float radius=Math.min(diameter*.5f*(1+.12f*press),Math.min(b.width(),b.height())*.49f);
   if(radius<=0)return;
   float glow=Math.max(0,Math.min(1,press));
   paint.setStyle(Paint.Style.FILL);
   paint.setShader(new LinearGradient(cx-radius,cy-radius,cx+radius,cy+radius,
    new int[]{Color.argb(64+(int)(glow*65),255,255,255),Color.argb(33+(int)(glow*45),255,255,255)},null,Shader.TileMode.CLAMP));
   paint.setAlpha(alpha);c.drawCircle(cx,cy,radius,paint);paint.setShader(null);
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,radius*.015f));paint.setColor(Color.argb((int)((75+glow*100)*alpha/255f),255,255,255));
   c.drawCircle(cx,cy,radius-paint.getStrokeWidth()/2,paint);
  }
  @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
  @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}
