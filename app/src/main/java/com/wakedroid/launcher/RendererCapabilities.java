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
  android.content.pm.ConfigurationInfo config=am==null?null:am.getDeviceConfigurationInfo();
  int es=config==null?0:config.reqGlEsVersion;
  boolean g=es>=0x30000;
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

 static final class Check {
  final int mode; final boolean ready; final String reason;
  Check(int m,boolean r,String s){mode=m;ready=r;reason=s;}
 }
 static int[] fallbackOrder(int preferred){
  if(preferred<0||preferred>2)preferred=0;
  if(preferred==DXVK)return new int[]{DXVK,VULKAN,OPENGL};
  if(preferred==VULKAN)return new int[]{VULKAN,OPENGL};
  return new int[]{OPENGL};
 }
 Check preflight(File runtime,int mode){
  if(mode!=OPENGL&&!vulkan)return new Check(mode,false,"Vulkan tidak terdeteksi");
  if(mode==OPENGL&&!gles3)return new Check(mode,false,"OpenGL ES 3.x tidak terdeteksi");
  if(mode==DXVK){
   // Alan Wake PC is a 32-bit Windows title. Validate the x86 DLL set first;
   // keep x64 checks too so a future 64-bit title cannot silently reuse it.
   for(String arch:new String[]{"x32","x64"}){
    File dir=new File(runtime,"dxvk/"+arch);
    for(String name:new String[]{"d3d10core.dll","d3d11.dll","dxgi.dll"}){
     if(!isPe(new File(dir,name)))return new Check(mode,false,"DXVK "+arch+" DLL belum valid: "+name);
    }
   }
   return new Check(mode,false,"DXVK x86/x64 DLL ditemukan; Wine Vulkan loader dan presentasi belum tervalidasi");
  }
  return new Check(mode,false,mode==VULKAN?"Wine Vulkan loader/presentasi belum terintegrasi":"Wine OpenGL ke EGL/GLES belum terintegrasi");
 }
 private static boolean isPe(File f){
  try(java.io.RandomAccessFile in=new java.io.RandomAccessFile(f,"r")){
   if(in.length()<256||in.readUnsignedByte()!=77||in.readUnsignedByte()!=90)return false;
   in.seek(60);int off=Integer.reverseBytes(in.readInt());
   if(off<64||off>in.length()-24)return false;
   in.seek(off);if(in.readInt()!=0x00004550)return false;
   int machine=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   int sections=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   in.seek(off+20);
   int optionalSize=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   int flags=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   int magic=Short.toUnsignedInt(Short.reverseBytes(in.readShort()));
   long sectionTable=(long)off+24+optionalSize;
   return machine==0x8664&&magic==0x20b&&(flags&0x2000)!=0
    &&sections>0&&sections<=96&&optionalSize>=112
    &&sectionTable+(long)sections*40<=in.length();
  }catch(java.io.IOException ex){return false;}
 }
 String report(File runtime,int preferred){
  StringBuilder b=new StringBuilder("Renderer preflight (belum menjalankan backend):");
  for(int mode:fallbackOrder(preferred)){
   Check c=preflight(runtime,mode);
   b.append("\n").append(mode==DXVK?"DXVK":mode==VULKAN?"Vulkan Native":"OpenGL Native").append(": ").append(c.reason);
  }
  return b.toString();
 }
}
