package com.wakedroid.launcher;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
public final class SettingsActivity extends Activity {
 @Override protected void onCreate(Bundle s){
  super.onCreate(s);setContentView(R.layout.activity_settings);
  RendererCapabilities caps=RendererCapabilities.inspect(this);
  bind(R.id.renderer,"renderer",caps.labels());
  TextView rendererInfo=new TextView(this); rendererInfo.setTextColor(0xffffd45b); rendererInfo.setPadding(16,8,16,8);
  android.view.View renderer=findViewById(R.id.renderer); ((android.view.ViewGroup)renderer.getParent()).addView(rendererInfo,((android.view.ViewGroup)renderer.getParent()).indexOfChild(renderer)+1);
  ((Spinner)renderer).setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){} public void onItemSelected(android.widget.AdapterView<?> a,android.view.View v,int n,long id){p().edit().putInt("renderer",n).apply();rendererInfo.setText(caps.describe(n));}});
  bind(R.id.resolution,"resolution",new String[]{"640x360 (tersimpan)","854x480 (tersimpan)","1280x720 (tersimpan)","1920x1080 (tersimpan)"});
  bind(R.id.fps,"fps",new String[]{"30 FPS (tersimpan)","60 FPS (tersimpan)","90 FPS (tersimpan)","120 FPS (tersimpan)","Unlimited (tersimpan)"});
  bind(R.id.msaa,"msaa",new String[]{"Off (tersimpan)","2x (tersimpan)","4x (tersimpan)"});
  bind(R.id.box64,"box64",new String[]{"Performance (tersimpan)","Balanced (tersimpan)","Compatible (tersimpan)"});
  Switch vs=findViewById(R.id.vsync);vs.setChecked(p().getBoolean("vsync",false));
  vs.setOnCheckedChangeListener((b,c)->p().edit().putBoolean("vsync",c).apply());
  Button vkTest=new Button(this);vkTest.setText("Test Vulkan Surface (diagnostic)");
  ((android.view.ViewGroup)renderer.getParent()).addView(vkTest,((android.view.ViewGroup)renderer.getParent()).indexOfChild(rendererInfo)+1);
  vkTest.setOnClickListener(v->startActivity(new Intent(this,VulkanDiagnosticActivity.class)));
  findViewById(R.id.touch_editor).setOnClickListener(v->startActivity(new Intent(this,ControlsEditorActivity.class)));
  findViewById(R.id.reset_prefix).setOnClickListener(v->new AlertDialog.Builder(this).setMessage("Reset prefix belum tersedia karena runtime Android belum terpasang.").setPositiveButton("OK",null).show());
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