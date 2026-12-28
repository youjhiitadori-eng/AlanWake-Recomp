package com.wakedroid.launcher;
public final class NativeBridge {
 static {System.loadLibrary("wakedroid");}
 public static native String diagnostic();
 public static native int launch(String gamePath,String runtimePath);
 public static native boolean sendInput(String key,boolean down);
 public static native boolean sendMouse(float x,float y);
}