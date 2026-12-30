package com.wakedroid.launcher;
import android.content.Context;
public final class NativeBridge {
 static {System.loadLibrary("wakedroid");}
 public static native String diagnostic();
 public static native String vulkanProbe();
 public static native String vulkanSurfaceProbe(android.view.Surface surface);
 public static native boolean startFrameSurface(android.view.Surface surface);
 public static native boolean submitFrameBytes(byte[] bytes);
 public static native boolean startFrameTransport(String abstractSocketName);
 public static native void stopFrameTransport();
 public static native void stopFrameSurface();
 public static native boolean probeSurface(android.view.Surface surface);
 public static native int launch(String gamePath,String runtimePath);
 public static native boolean sendInput(String key,boolean down);
 public static native boolean sendMouse(float x,float y);
 public static void saveDiagnostic(Context context,String message){context.getSharedPreferences("runtime_log",Context.MODE_PRIVATE).edit().putString("last",message).apply();}
 public static String diagnostic(Context context){return context.getSharedPreferences("runtime_log",Context.MODE_PRIVATE).getString("last",diagnostic());}
}