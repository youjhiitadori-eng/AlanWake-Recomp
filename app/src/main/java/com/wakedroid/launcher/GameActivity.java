package com.wakedroid.launcher;
import android.app.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.net.Uri;
public final class GameActivity extends Activity {
 @Override protected void onCreate(Bundle s){
  super.onCreate(s);getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);
  FrameLayout frame=new FrameLayout(this);setContentView(frame);
  TextView status=new TextView(this);status.setTextColor(0xffffd300);status.setGravity(Gravity.CENTER);status.setText("MEMERIKSA GAME...");
  TouchOverlay overlay=new TouchOverlay(this,false);
  frame.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
  frame.addView(status,new FrameLayout.LayoutParams(-1,-1));
  status.setClickable(false);
  new Thread(()->{
   try{
    Uri u=Uri.parse(getIntent().getStringExtra("game_uri"));
    java.io.File exe=FolderImporter.importGame(this,u);
    runOnUiThread(()->status.setText("MEMASANG DAN MEMVERIFIKASI RUNTIME..."));
    java.io.File runtime=RuntimeInstaller.install(this);
    runOnUiThread(()->status.setText("MEMULAI RUNTIME..."));
    int result=NativeBridge.launch(exe.getAbsolutePath(),runtime.getAbsolutePath());
    String diagnostic=NativeBridge.diagnostic(); // Native diagnostic is thread-local: read on launch thread.
    runOnUiThread(()->{if(!isFinishing() && !isDestroyed()) status.setText("RUNTIME STATUS "+result+"\n"+diagnostic);});
   }catch(Exception e){runOnUiThread(()->status.setText("IMPORT ERROR\n"+e));}
  }).start();
 }
}