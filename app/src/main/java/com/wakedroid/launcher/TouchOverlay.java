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
 void reset(){for(int i=0;i<20;i++){x[i]=.12f+(i%5)*.19f;y[i]=.14f+(i/5)*.23f;size[i]=.07f;alpha[i]=.65f;}x[0]=.16f;y[0]=.70f;size[0]=.13f;x[1]=.83f;y[1]=.70f;size[1]=.13f;save();invalidate();}
 void resize(float f){if(active>=0){size[active]=Math.max(.03f,Math.min(.25f,size[active]*f));x[active]=Math.max(size[active],Math.min(1-size[active],x[active]));y[active]=Math.max(size[active],Math.min(1-size[active],y[active]));save();invalidate();}}
 void opacity(float f){if(active>=0){alpha[active]=f;save();invalidate();}}
 void save(){android.content.SharedPreferences.Editor e=getContext().getSharedPreferences("touch",0).edit();for(int i=0;i<20;i++){e.putFloat(i+"x",x[i]);e.putFloat(i+"y",y[i]);e.putFloat(i+"s",size[i]);e.putFloat(i+"a",alpha[i]);}e.apply();}
 float d(float n){return n*getResources().getDisplayMetrics().density;}
 int color(int c,float a){return (c&0xffffff)|(Math.max(0,Math.min(255,(int)(255*a)))<<24);}
 void line(Canvas c,float x,float y,float xx,float yy,int col,float a,float sw){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(sw);p.setColor(color(col,a));c.drawLine(x,y,xx,yy,p);}
 protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight(),base=Math.min(w,h);for(int i=0;i<20;i++){float cx=x[i]*w,cy=y[i]*h,r=size[i]*base;boolean down=pointer[i]>=0;float a=alpha[i];int accent=i==14?0xffff5c53:0xffffd45b;
 p.setStyle(Paint.Style.FILL);p.setColor(color(down?0xff574018:0xff10151b,a*.88f));c.drawCircle(cx,cy,r,p);
 p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(down?2.8f:1.5f));p.setColor(color(accent,a*(down?1:.78f)));c.drawCircle(cx,cy,r-d(1),p);
 p.setColor(color(accent,a*(down?1:.35f)));p.setStrokeWidth(d(2));c.drawArc(cx-r+d(4),cy-r+d(4),cx+r-d(4),cy+r-d(4),215,105,false,p);c.drawArc(cx-r+d(4),cy-r+d(4),cx+r-d(4),cy+r-d(4),35,55,false,p);
 if(i<2){p.setStrokeWidth(d(1));p.setColor(color(accent,a*.42f));c.drawCircle(cx,cy,r*.55f,p);line(c,cx-r*.7f,cy,cx+r*.7f,cy,accent,a*.35f,d(1));line(c,cx,cy-r*.7f,cx,cy+r*.7f,accent,a*.35f,d(1));
 if(i==0){float t=Math.min(r*.28f,d(10));Path q=new Path();q.moveTo(cx,cy-r*.76f);q.lineTo(cx-t*.45f,cy-r*.60f);q.lineTo(cx+t*.45f,cy-r*.60f);q.close();p.setStyle(Paint.Style.FILL);p.setColor(color(accent,a));c.drawPath(q,p);c.save();c.rotate(90,cx,cy);c.drawPath(q,p);c.rotate(90,cx,cy);c.drawPath(q,p);c.rotate(90,cx,cy);c.drawPath(q,p);c.restore();}}
 p.setStyle(Paint.Style.FILL);p.setColor(color(down?0xffffffff:accent,a));p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.max(d(10),Math.min(d(i<2?23:17),r*(i<2?.31f:.40f))));Paint.FontMetrics fm=p.getFontMetrics();c.drawText(KEYS[i],cx,cy-(fm.ascent+fm.descent)/2,p);
 if(i>=2){float bar=r*.32f;line(c,cx-bar,cy+r*.57f,cx+bar,cy+r*.57f,accent,a*.5f,d(1));}
 }}
 public boolean onTouchEvent(MotionEvent e){
  int a=e.getActionMasked(),idx=e.getActionIndex(),pid=e.getPointerId(idx);float w=getWidth(),h=getHeight(),base=Math.min(w,h);
  if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
   float xx=e.getX(idx),yy=e.getY(idx);for(int i=19;i>=0;i--)if(Math.hypot(xx-x[i]*w,yy-y[i]*h)<size[i]*base){active=i;pointer[i]=pid;if(!edit&&i>1){held[i]=MAP[i];NativeBridge.sendInput(held[i],true);}invalidate();return true;}
  }else if(a==MotionEvent.ACTION_MOVE){
   for(int i=0;i<20;i++)if(pointer[i]>=0){int k=e.findPointerIndex(pointer[i]);if(k<0)continue;float xx=e.getX(k),yy=e.getY(k);
    if(edit&&i==active){x[i]=Math.max(size[i],Math.min(1-size[i],xx/w));y[i]=Math.max(size[i],Math.min(1-size[i],yy/h));save();}
    else if(!edit&&i==1)NativeBridge.sendMouse((xx-x[i]*w)/base,(yy-y[i]*h)/base);
    else if(!edit&&i==0){String key=Math.abs(xx-x[i]*w)>Math.abs(yy-y[i]*h)?(xx>x[i]*w?"D":"A"):(yy>y[i]*h?"S":"W");if(!key.equals(held[i])){if(held[i]!=null)NativeBridge.sendInput(held[i],false);held[i]=key;NativeBridge.sendInput(key,true);}}
   }invalidate();return true;
  }else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP||a==MotionEvent.ACTION_CANCEL){
   for(int i=0;i<20;i++)if(a==MotionEvent.ACTION_CANCEL||pointer[i]==pid){if(held[i]!=null)NativeBridge.sendInput(held[i],false);held[i]=null;pointer[i]=-1;}return true;
  }return true;
 }
}