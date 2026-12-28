package com.wakedroid.launcher;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
public final class LauncherActivity extends Activity {
 private static final int PICK_GAME=1001;
 private TextView folderStatus;
 @Override protected void onCreate(Bundle s){
  super.onCreate(s);setContentView(R.layout.activity_main);
  folderStatus=findViewById(R.id.folder_status);refreshFolder();
  findViewById(R.id.btn_folder).setOnClickListener(v->chooseFolder());
  findViewById(R.id.btn_play).setOnClickListener(v->launchGame());
  findViewById(R.id.btn_settings).setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class)));
  findViewById(R.id.btn_logs).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("RUNTIME LOG").setMessage(NativeBridge.diagnostic(this)).setPositiveButton("CLOSE",null).show());
 }
 private void chooseFolder(){
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  startActivityForResult(i,PICK_GAME);
 }
 @Override protected void onActivityResult(int q,int result,Intent d){
  super.onActivityResult(q,result,d);
  if(q!=PICK_GAME||result!=RESULT_OK||d==null||d.getData()==null)return;
  Uri u=d.getData();
  try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
  catch(SecurityException e){Toast.makeText(this,"SAF: "+e.getMessage(),Toast.LENGTH_LONG).show();return;}
  getPreferences(MODE_PRIVATE).edit().putString("game_uri",u.toString()).apply();refreshFolder();
 }
 private void refreshFolder(){
  String u=getPreferences(MODE_PRIVATE).getString("game_uri","");
  folderStatus.setText(u.isEmpty()?"GAME FOLDER: NOT SELECTED":"GAME FOLDER: CONNECTED");
 }
 private void launchGame(){
  String u=getPreferences(MODE_PRIVATE).getString("game_uri","");
  if(u.isEmpty()){Toast.makeText(this,"Pilih folder game dulu",Toast.LENGTH_SHORT).show();return;}
  Intent i=new Intent(this,GameActivity.class);i.putExtra("game_uri",u);startActivity(i);
 }
}