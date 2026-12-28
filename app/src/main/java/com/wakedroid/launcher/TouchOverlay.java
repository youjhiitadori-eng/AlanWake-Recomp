package com.wakedroid.launcher;
import android.content.*;
import android.graphics.*;
import android.view.*;
import java.util.*;
public final class TouchOverlay extends View{
 static final String[] KEYS={"WASD","MOUSE","L1","L2","1","2","3","4","T","R","SHIFT","E","R1","R2","ESC","TAB","F","G","H","Q"};
 static final String[] MAP={"WASD","MOUSE","MOUSE_RIGHT","SHIFT","1","2","3","4","T","R","SHIFT","E","MOUSE_LEFT","MOUSE_RIGHT","ESC","TAB","F","G","H","Q"};
 float[] x=new float[20],y=new float[20],size=new float[20],alpha=new float[20];
 Paint p=new Paint(3);boolean edit;int active=-1;int[] pointer=new int[20];String[] held=new String[20];
 TouchOverlay(Context c,boolean e){super(c);edit=e;reset();android.content.SharedPreferences sp=c.getSharedPreferences("touch",0);for(int i=0;i<20;i++){x[i]=sp.getFloat(i+"x",x[i]);y[i]=sp.getFloat(i+"y",y[i]);size[i]=sp.getFloat(i+"s",size[i]);alpha[i]=sp.getFloat(i+"a",alpha[i]);}Arrays.fill(pointer,-1);}
 void reset(){for(int i=0;i<20;i++){x[i]=.12f+(i%5)*.19f;y[i]=.14f+(i/5)*.23f;size[i]=.07f;alpha[i]=.65f;}x[0]=.16f;y[0]=.76f;size[0]=.13f;x[1]=.83f;y[1]=.75f;size[1]=.13f;save();invalidate();}
 void resize(float f){if(active>=0){size[active]=Math.max(.03f,Math.min(.25f,size[active]*f));save();invalidate();}}
 void opacity(float f){if(active>=0){alpha[active]=f;save();invalidate();}}
 void save(){android.content.SharedPreferences.Editor e=getContext().getSharedPreferences("touch",0).edit();for(int i=0;i<20;i++){e.putFloat(i+"x",x[i]);e.putFloat(i+"y",y[i]);e.putFloat(i+"s",size[i]);e.putFloat(i+"a",alpha[i]);}e.apply();}
 protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight(),base=Math.min(w,h);
  for(int i=0;i<20;i++){p.setColor(Color.BLACK);p.setAlpha((int)(180*alpha[i]));p.setStyle(Paint.Style.FILL);c.drawCircle(x[i]*w,y[i]*h,size[i]*base,p);
  p.setColor(0xffffd300);p.setAlpha((int)(255*alpha[i]));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawCircle(x[i]*w,y[i]*h,size[i]*base,p);p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.max(11,size[i]*base*.34f));c.drawText(KEYS[i],x[i]*w,y[i]*h,p);}}
 public boolean onTouchEvent(MotionEvent e){
  int a=e.getActionMasked(),idx=e.getActionIndex(),pid=e.getPointerId(idx);float w=getWidth(),h=getHeight(),base=Math.min(w,h);
  if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
   float xx=e.getX(idx),yy=e.getY(idx);for(int i=19;i>=0;i--)if(Math.hypot(xx-x[i]*w,yy-y[i]*h)<size[i]*base){active=i;pointer[i]=pid;if(!edit&&i>1){held[i]=MAP[i];NativeBridge.sendInput(held[i],true);}invalidate();return true;}
  }else if(a==MotionEvent.ACTION_MOVE){
   for(int i=0;i<20;i++)if(pointer[i]>=0){int k=e.findPointerIndex(pointer[i]);if(k<0)continue;float xx=e.getX(k),yy=e.getY(k);
    if(edit&&i==active){x[i]=Math.max(0,Math.min(1,xx/w));y[i]=Math.max(0,Math.min(1,yy/h));save();}
    else if(!edit&&i==1)NativeBridge.sendMouse((xx-x[i]*w)/base,(yy-y[i]*h)/base);
    else if(!edit&&i==0){String key=Math.abs(xx-x[i]*w)>Math.abs(yy-y[i]*h)?(xx>x[i]*w?"D":"A"):(yy>y[i]*h?"S":"W");if(!key.equals(held[i])){if(held[i]!=null)NativeBridge.sendInput(held[i],false);held[i]=key;NativeBridge.sendInput(key,true);}}
   }invalidate();return true;
  }else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP||a==MotionEvent.ACTION_CANCEL){
   for(int i=0;i<20;i++)if(a==MotionEvent.ACTION_CANCEL||pointer[i]==pid){if(held[i]!=null)NativeBridge.sendInput(held[i],false);held[i]=null;pointer[i]=-1;}return true;
  }return true;
 }
}