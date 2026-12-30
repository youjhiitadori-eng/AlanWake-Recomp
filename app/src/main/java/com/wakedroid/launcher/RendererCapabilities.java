package com.wakedroid.launcher;
import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Renderer selection is configuration only; no backend is implied to be running. */
final class RendererCapabilities {
 static final int DXVK=0,VULKAN=1,OPENGL=2;
 final boolean vulkan,gles3;
 private RendererCapabilities(boolean v,boolean g){vulkan=v;gles3=g;}
 static RendererCapabilities inspect(Context c){
  PackageManager pm=c.getPackageManager();
  ActivityManager am=(ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
  boolean g=am!=null && am.getDeviceConfigurationInfo().reqGlEsVersion>=0x30000;
  boolean v=Build.VERSION.SDK_INT>=24 && pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
   && pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION);
  return new RendererCapabilities(v,g);
 }
 String[] labels(){return new String[]{
  "DXVK • "+(vulkan?"Vulkan terdeteksi; DXVK belum dipasang":"Vulkan tidak terdeteksi")+" • belum aktif",
  "Vulkan Native • "+(vulkan?"terdeteksi; backend belum aktif":"tidak terdeteksi"),
  "OpenGL ES Native • "+(gles3?"ES 3.x terdeteksi; backend belum aktif":"ES 3.x tidak terdeteksi")};}
 String describe(int mode){switch(mode){case DXVK:return "DXVK: D3D ke Vulkan memerlukan DLL DXVK dan Vulkan loader Wine yang kompatibel.";
 case VULKAN:return "Vulkan Native: memerlukan backend presentasi Vulkan dan dukungan Vulkan Wine.";
 case OPENGL:return "OpenGL ES Native: memerlukan jembatan OpenGL Wine ke EGL/GLES Android; bukan DXVK.";
 default:throw new IllegalArgumentException("Unknown renderer");}}
 Map<String,String> requestedEnvironment(int mode,File privateCache){
  if(mode<0||mode>2)throw new IllegalArgumentException("Unknown renderer");
  Map<String,String> e=new HashMap<>();
  if(mode==DXVK){e.put("DXVK_LOG_LEVEL","warn");e.put("DXVK_STATE_CACHE_PATH",privateCache.getAbsolutePath());}
  return e;
 }
}
