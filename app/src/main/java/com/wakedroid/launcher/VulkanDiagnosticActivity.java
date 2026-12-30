package com.wakedroid.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Diagnostic surface only; never shares a window with the GLES game renderer. */
public final class VulkanDiagnosticActivity extends Activity {
 private TextView status;
 private boolean tested;
 private volatile boolean alive=true;
 private HandlerThread worker;
 private Handler handler;
 @Override protected void onCreate(Bundle state) {
  super.onCreate(state);
  worker=new HandlerThread("WakeVulkanDiagnostic");
  worker.start();
  handler=new Handler(worker.getLooper());
  FrameLayout root=new FrameLayout(this);
  SurfaceView view=new SurfaceView(this);
  status=new TextView(this);
  status.setTextColor(0xffffffff);
  status.setBackgroundColor(0xdd101820);
  status.setPadding(24,24,24,24);
  status.setText("Vulkan diagnostic: waiting for Android surface");
  view.getHolder().addCallback(new SurfaceHolder.Callback(){
   @Override public void surfaceCreated(SurfaceHolder h) {}
   @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int height){
    if(tested||w<=0||height<=0||!h.getSurface().isValid())return;
    tested=true;
    Surface surface=h.getSurface();
    status.setText("Vulkan diagnostic: running off the UI thread");
    handler.post(() -> {
     if(!alive || !surface.isValid())return;
     String report=NativeBridge.vulkanSurfaceProbe(surface);
     if(!alive)return;
     runOnUiThread(() -> {
      if(!alive)return;
      status.setText(report);
      NativeBridge.saveDiagnostic(VulkanDiagnosticActivity.this,report);
     });
    });
   }
   @Override public void surfaceDestroyed(SurfaceHolder h){}
  });
  root.addView(view,new FrameLayout.LayoutParams(-1,-1));
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2);
  root.addView(status,lp);
  setContentView(root);
 }
 @Override protected void onDestroy(){
  alive=false;
  if(worker!=null)worker.quitSafely();
  super.onDestroy();
 }
}