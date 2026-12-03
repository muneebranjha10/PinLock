package io.s23hype.liquidpin;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.WeakHashMap;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Visual-only hooks. No credential reads, click hooks, or authentication changes. */
public final class PinAppearance implements IXposedHookLoadPackage {
 private static final String PKG="com.android.systemui",ROOT="com.android.keyguard.KeyguardSecPINView",KEY="com.android.keyguard.SecNumPadKey";
 private static final WeakHashMap<View,State> states=new WeakHashMap<>();
 private static boolean reported,failed,unsupported;
 private static final class State {
  Drawable original,skin; int w,h,d,letterVisibility; float size; Typeface font; ColorStateList colors;
 }
 @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
  if(!PKG.equals(p.packageName)||!PKG.equals(p.processName))return;
  try {
   Class<?> key=XposedHelpers.findClass(KEY,p.classLoader);
   int hooks=XposedBridge.hookAllMethods(key,"onLayout",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam param){safe((ViewGroup)param.thisObject);}
   }).size();
   XposedBridge.log("PinLock 0.3: native key layout hooks="+hooks);
   XposedBridge.hookAllMethods(key,"updateViewStyle",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam param){
     ViewGroup v=(ViewGroup)param.thisObject; v.post(()->safe(v));
    }
   });
   XposedBridge.hookAllMethods(key,"onAttachedToWindow",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam param){
     ViewGroup v=(ViewGroup)param.thisObject;v.post(()->safe(v));
    }
   });
  }catch(Throwable e){XposedBridge.log("PinLock 0.3: setup failed "+e.getClass().getSimpleName());}
 }
 private static View findRoot(View v){
  while(v!=null){
   if(ROOT.equals(v.getClass().getName()))return v;
   v=v.getParent() instanceof View?(View)v.getParent():null;
  }
  return null;
 }
 private static void safe(ViewGroup key){
  try{apply(key);}catch(Throwable e){if(!failed){failed=true;XposedBridge.log("PinLock 0.3: visual hook failed "+e.getClass().getSimpleName());}}
 }
 private static TextView text(View v,String field){
  Object o=XposedHelpers.getObjectField(v,field);
  return o instanceof TextView?(TextView)o:null;
 }
 private static boolean supported(View root){
  Configuration c=root.getResources().getConfiguration();
  return c.orientation==Configuration.ORIENTATION_PORTRAIT&&c.screenWidthDp<600&&c.fontScale<=1.2f;
 }
 private static void apply(ViewGroup key){
  View root=findRoot(key);
  if(root==null)return;
  TextView digit=text(key,"mDigitText"),letters=text(key,"mKlondikeText");
  if(digit==null||letters==null)return;
  int w=key.getWidth(),h=key.getHeight();
  State s=states.get(key);
  if(!supported(root)||digit.getVisibility()!=View.VISIBLE){
   if(s!=null){
    states.remove(key);
    if(key.getBackground()==s.skin)key.setBackground(s.original);
    if(letters.getVisibility()==View.INVISIBLE)letters.setVisibility(s.letterVisibility);
    digit.setTextSize(TypedValue.COMPLEX_UNIT_PX,s.size);digit.setTypeface(s.font);digit.setTextColor(s.colors);
    key.requestLayout();
   }
   if(!unsupported){unsupported=true;XposedBridge.log("PinLock 0.3: native layout retained for unsupported configuration");}
   return;
  }
  if(w<=0||h<=0||root.getWidth()<=0)return;
  int d=Math.min(Math.min(w,h),Math.round(root.getWidth()*Geometry.DIAMETER));
  if(d<=0)return;
  if(s==null){
   s=new State();s.original=key.getBackground();s.letterVisibility=letters.getVisibility();
   s.size=digit.getTextSize();s.font=digit.getTypeface();s.colors=digit.getTextColors();states.put(key,s);
  }
  if(key.getBackground()!=s.skin&&key.getBackground()!=null)s.original=key.getBackground();
  if(s.skin==null||s.w!=w||s.h!=h||s.d!=d){
   int l=(w-d)/2,t=(h-d)/2,r=w-d-l,b=h-d-t;
   GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0x44ffffff,0x24ffffff});glass.setShape(GradientDrawable.OVAL);
   glass.setStroke(Math.max(1,Math.round(root.getWidth()*.0015f)),0x66ffffff);
   GradientDrawable mask=new GradientDrawable();mask.setShape(GradientDrawable.OVAL);mask.setColor(Color.WHITE);
   s.skin=new RippleDrawable(ColorStateList.valueOf(0x55ffffff),new InsetDrawable(glass,l,t,r,b),new InsetDrawable(mask,l,t,r,b));
   s.w=w;s.h=h;s.d=d;
  }
  if(key.getBackground()!=s.skin)key.setBackground(s.skin);
  if(letters.getVisibility()!=View.INVISIBLE)letters.setVisibility(View.INVISIBLE);
  float size=Math.min(root.getWidth()*Geometry.NUMBER_EM,d*.51f);
  if(Math.abs(digit.getTextSize()-size)>.5f)digit.setTextSize(TypedValue.COMPLEX_UNIT_PX,size);
  if(!Typeface.DEFAULT.equals(digit.getTypeface()))digit.setTypeface(Typeface.DEFAULT);
  if(digit.getCurrentTextColor()!=Color.WHITE)digit.setTextColor(Color.WHITE);
  int dw=digit.getMeasuredWidth(),dh=digit.getMeasuredHeight();
  if(dw>0&&dh>0){int l=(w-dw)/2,t=(h-dh)/2;digit.layout(l,t,l+dw,t+dh);}
  if(!reported){reported=true;XposedBridge.log("PinLock 0.3: native PIN appearance applied");}
 }
}
