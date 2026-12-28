package com.wakedroid.launcher;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
public final class SettingsActivity extends Activity {
 @Override protected void onCreate(Bundle s){
  super.onCreate(s);setContentView(R.layout.activity_settings);
  bind(R.id.renderer,"renderer",new String[]{"DXVK","Vulkan Native (experimental)","OpenGL (experimental)"});
  bind(R.id.resolution,"resolution",new String[]{"640x360","854x480","1280x720","1920x1080"});
  bind(R.id.fps,"fps",new String[]{"30","60","90","120","Unlimited"});
  bind(R.id.msaa,"msaa",new String[]{"Off","2x","4x"});
  bind(R.id.box64,"box64",new String[]{"Performance","Balanced","Compatible"});
  Switch vs=findViewById(R.id.vsync);vs.setChecked(p().getBoolean("vsync",false));
  vs.setOnCheckedChangeListener((b,c)->p().edit().putBoolean("vsync",c).apply());
  findViewById(R.id.touch_editor).setOnClickListener(v->startActivity(new Intent(this,ControlsEditorActivity.class)));
  findViewById(R.id.reset_prefix).setOnClickListener(v->new AlertDialog.Builder(this).setMessage("Reset prefix belum tersedia tanpa runtime.").setPositiveButton("OK",null).show());
 }
 private android.content.SharedPreferences p(){return getSharedPreferences("wake_settings",MODE_PRIVATE);}
 private void bind(int id,String key,String[] values){
  Spinner s=findViewById(id);s.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values));
  s.setSelection(p().getInt(key,0));
  s.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
   public void onNothingSelected(android.widget.AdapterView<?> a){}
   public void onItemSelected(android.widget.AdapterView<?> a,android.view.View v,int n,long x){p().edit().putInt(key,n).apply();}
  });
 }
}