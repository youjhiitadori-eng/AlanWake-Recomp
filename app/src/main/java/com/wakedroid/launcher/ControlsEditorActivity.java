package com.wakedroid.launcher;
import android.app.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
public final class ControlsEditorActivity extends Activity{
 @Override protected void onCreate(Bundle s){super.onCreate(s);
  FrameLayout f=new FrameLayout(this);setContentView(f);
  TouchOverlay o=new TouchOverlay(this,true);f.addView(o);
  TextView tip=new TextView(this);tip.setText("DRAG • +/− UKURAN • OPACITY • BACK SIMPAN");tip.setTextColor(0xffffd300);f.addView(tip);
  LinearLayout bar=new LinearLayout(this);bar.setOrientation(0);
  for(String x:new String[]{"−","+","RESET"}){Button b=new Button(this);b.setText(x);bar.addView(b);b.setOnClickListener(v->{if(x.equals("RESET"))o.reset();else o.resize(x.equals("+")?1.1f:.9f);});}
  SeekBar a=new SeekBar(this);a.setMax(80);a.setProgress(45);a.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int p,boolean u){o.opacity((p+20)/100f);}});
  bar.addView(a,new LinearLayout.LayoutParams(220,60));FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,70,Gravity.BOTTOM);f.addView(bar,lp);
 }
}