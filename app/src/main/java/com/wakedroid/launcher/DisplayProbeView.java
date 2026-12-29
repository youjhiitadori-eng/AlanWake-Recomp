package com.wakedroid.launcher;

import android.content.Context;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/** Android-only display probe. Does not receive Wine or X11 frames. */
final class DisplayProbeView extends SurfaceView implements SurfaceHolder.Callback {
    interface Listener { void onState(String state); }
    private final Listener listener;
    private DisplayFrameBridge bridge;
    private int[] probePixels;
    private int probeWidth, probeHeight;
    private String last = "menunggu Surface Android";

    DisplayProbeView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        getHolder().addCallback(this);
    }

    private void report(String value) {
        last = value;
        listener.onState(value);
    }

    String getState() { return last; }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        report("Surface dibuat; menunggu ukuran");
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (width <= 0 || height <= 0) {
            report("Surface belum memiliki ukuran");
            return;
        }
        if (width > DisplayFrameBridge.MAX_WIDTH || height > DisplayFrameBridge.MAX_HEIGHT ||
                (long) width * height > DisplayFrameBridge.MAX_PIXELS) {
            report("Surface melebihi batas probe CPU");
            return;
        }
        if (bridge == null) bridge = new DisplayFrameBridge(holder);
        double sampleScale = Math.min(1.0, Math.min(640.0 / width, 360.0 / height));
        int sampleWidth = Math.max(1, (int) Math.round(width * sampleScale));
        int sampleHeight = Math.max(1, (int) Math.round(height * sampleScale));
        if (probePixels == null || probeWidth != sampleWidth || probeHeight != sampleHeight) {
            probePixels = new int[sampleWidth * sampleHeight];
            probeWidth = sampleWidth;
            probeHeight = sampleHeight;
        }
        int[] pixels = probePixels;
        int background = 0xff0c1219, grid = 0xff1e5f55;
        for (int y = 0; y < sampleHeight; y++)
            for (int x = 0; x < sampleWidth; x++)
                pixels[y * sampleWidth + x] = (x % 64 == 0 || y % 64 == 0) ? grid : background;
        boolean posted = NativeBridge.probeSurface(holder.getSurface());
        String backend = "native RGBA";
        if (!posted) {
            posted = bridge.present(pixels, sampleWidth, sampleHeight);
            backend = "Java CPU fallback";
        }
        report(posted ? "frame diagnostik " + width + "x" + height
                + " (" + backend + ", bukan X11/Wine)" : "gagal posting frame diagnostik");
    }

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        if (bridge != null) { bridge.release(); bridge = null; }
        probePixels = null;
        probeWidth = probeHeight = 0;
        report("Surface Android dilepas");
    }
}
