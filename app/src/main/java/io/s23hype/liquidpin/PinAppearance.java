package io.s23hype.liquidpin;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
/** Appearance only. Never read or log credentials or intercept click/verification methods. */
public final class PinAppearance implements IXposedHookLoadPackage {
 private static final String PKG="com.android.systemui",ROOT="com.android.keyguard.KeyguardSecPINView",KEY="com.android.keyguard.SecNumPadKey";
 private static final Map<View,Float> active=new WeakHashMap<>();
 private static final Map<View,Boolean> registered=new WeakHashMap<>();
 @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
 if(!PKG.equals(p.packageName)||!PKG.equals(p.processName))return;
 try {
 Class<?> root=XposedHelpers.findClass(ROOT,p.classLoader);
 XposedBridge.hookAllMethods(root,"onFinishInflate",new XC_MethodHook(){
 @Override protected void afterHookedMethod(MethodHookParam p){
 try{register((ViewGroup)p.thisObject);}catch(Throwable ignored){}
 }
 });
 } catch(Throwable ignored){XposedBridge.log("PinLock: unsupported SystemUI; native layout retained");}
 }
 private static void register(ViewGroup root){
 if(registered.put(root,true)!=null)return;
 root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)root.post(()->apply(root));});
 root.post(()->apply(root));
 }
 private static void collect(ViewGroup v,LinkedHashMap<LinearLayout,ArrayList<ViewGroup>> rows){
 for(int i=0;i<v.getChildCount();i++){
 View c=v.getChildAt(i);
 if(c instanceof ViewGroup){
 if(KEY.equals(c.getClass().getName())&&v instanceof LinearLayout){
 ArrayList<ViewGroup> list=rows.get(v);if(list==null){list=new ArrayList<>();rows.put((LinearLayout)v,list);}list.add((ViewGroup)c);
 }else collect((ViewGroup)c,rows);
 }
 }
 }
 private static boolean supported(View root){
 Configuration c=root.getResources().getConfiguration();
 return c.orientation==Configuration.ORIENTATION_PORTRAIT&&c.screenWidthDp<600&&c.fontScale<=1.2f;
 }
 private static void apply(ViewGroup root){
 if(!supported(root)||root.getWidth()<=0)return;
 try {
 LinkedHashMap<LinearLayout,ArrayList<ViewGroup>> rows=new LinkedHashMap<>();collect(root,rows);
 if(rows.size()!=4)return;
 int[] counts={3,3,3,1};int i=0;
 int width=root.getWidth(),size=Math.round(width*Geometry.DIAMETER),gap=Math.round(width*(Geometry.STEP_X-Geometry.DIAMETER));
 for(Map.Entry<LinearLayout,ArrayList<ViewGroup>> e:rows.entrySet()){
 LinearLayout row=e.getKey();boolean last=i==3;
 if(e.getValue().size()!=counts[i++]||row.getOrientation()!=LinearLayout.HORIZONTAL)return;
 if(!last&&row.getChildCount()!=3)return;
 for(ViewGroup k:e.getValue()){
 if(!(k.getLayoutParams() instanceof LinearLayout.LayoutParams)||k.getChildCount()!=2||!(k.getChildAt(0) instanceof TextView)||!(k.getChildAt(1) instanceof TextView))return;
 }
 }
 // Keep native row heights and control placement. Only resize complete rows when
 // their existing measured area can fit the target, so no controls are clipped.
 i=0;
 for(Map.Entry<LinearLayout,ArrayList<ViewGroup>> e:rows.entrySet()){
 LinearLayout row=e.getKey();boolean last=i++==3;
 boolean fits=!last&&row.getWidth()-row.getPaddingLeft()-row.getPaddingRight()>=size*3+gap*2&&row.getHeight()-row.getPaddingTop()-row.getPaddingBottom()>=size;
 for(int j=0;j<e.getValue().size();j++){
 ViewGroup k=e.getValue().get(j);
 if(fits){
 LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)k.getLayoutParams();int margin=j==1?gap:0;
 if(lp.width!=size||lp.height!=size||lp.leftMargin!=margin||lp.rightMargin!=margin||lp.weight!=0){
 lp.width=size;lp.height=size;lp.leftMargin=margin;lp.rightMargin=margin;lp.weight=0;k.setLayoutParams(lp);
 }
 }
 if(!active.containsKey(k)){
 k.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff),oval(),mask()));
 k.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(supported(root))try{centerDigit(k);}catch(Throwable ignored){}});
 }
 active.put(k,width*Geometry.NUMBER_EM);centerDigit(k);
 }
 }
 }catch(Throwable ignored){XposedBridge.log("PinLock: layout update stopped");}
 }
 private static GradientDrawable oval(){
 GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0x33ffffff,0x24ffffff});g.setShape(GradientDrawable.OVAL);g.setStroke(1,0x55ffffff);return g;
 }
 private static GradientDrawable mask(){GradientDrawable g=new GradientDrawable();g.setShape(GradientDrawable.OVAL);g.setColor(Color.WHITE);return g;}
 private static void centerDigit(ViewGroup k){
 if(k.getChildCount()!=2)return;
 TextView digit=(TextView)k.getChildAt(0);View letters=k.getChildAt(1);
 Float size=active.get(k);if(size==null)return;
 if(letters.getVisibility()!=View.INVISIBLE)letters.setVisibility(View.INVISIBLE);
 if(Math.abs(digit.getTextSize()-size)>.5f)digit.setTextSize(TypedValue.COMPLEX_UNIT_PX,size);
 if(digit.getTypeface()!=Typeface.DEFAULT)digit.setTypeface(Typeface.DEFAULT);
 if(digit.getMeasuredWidth()>0&&digit.getMeasuredHeight()>0){
 int l=(k.getWidth()-digit.getMeasuredWidth())/2,t=(k.getHeight()-digit.getMeasuredHeight())/2;
 digit.layout(l,t,l+digit.getMeasuredWidth(),t+digit.getMeasuredHeight());
 }
 }
}
