package com.alanwakerecomp;
import android.app.*;import android.os.*;import android.content.*;import android.view.*;import android.widget.*;import java.util.*;
public class MainActivity extends Activity {
 LinearLayout root; android.content.SharedPreferences prefs;
 String[] keys={"renderer","quality","fps","resolution","hz","driver"};
 String[][] values={{"Auto","Vulkan","OpenGL ES"},{"Low","Medium","High"},{"30","45","60","90","120","Unlimited"},{"360p","480p","540p","720p","900p","1080p"},{"Auto","60 Hz","90 Hz","120 Hz"},{"System","Advanced (high-end only)"}};
 public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("graphics",MODE_PRIVATE);home();}
 void page(String title){root=new LinearLayout(this);root.setOrientation(1);root.setPadding(36,48,36,24);root.setBackgroundColor(0xff10151e);TextView t=new TextView(this);t.setText(title);t.setTextColor(0xffdce8f3);t.setTextSize(26);root.addView(t);setContentView(root);}
 void button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->r.run());root.addView(b);}
 void home(){page("AWRECOMP  /  AlanWake Recomp");button("Graphics settings",this::settings);button("Launch native probe (not playable)",()->{Intent i=new Intent();i.setClassName(this,"android.app.NativeActivity");startActivity(i);});}
 void settings(){page("GRAPHICS SETTINGS");String[] labels={"Renderer","Graphics quality","FPS limit","Render resolution","Display refresh rate","GPU driver"};
 for(int n=0;n<keys.length;n++){final int j=n;TextView label=new TextView(this);label.setText(labels[n]);label.setTextColor(-1);root.addView(label);Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,values[n]));s.setSelection(prefs.getInt(keys[n],0));s.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> p){} public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){prefs.edit().putInt(keys[j],pos).apply();}});root.addView(s);}
 button("Reset defaults",()->{prefs.edit().clear().apply();settings();});button("Back",this::home);
 }
 public void onBackPressed(){home();}
}
