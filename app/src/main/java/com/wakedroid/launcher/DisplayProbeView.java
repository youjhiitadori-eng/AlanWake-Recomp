package com.wakedroid.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/** Android-only display probe. Does not receive Wine or X11 frames. */
final class DisplayProbeView extends SurfaceView implements SurfaceHolder.Callback {
    interface Listener { void onState(String state); }
    private final Listener listener;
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
        Canvas canvas = null;
        String result = "frame belum diposting";
        try {
            if (!holder.getSurface().isValid()) {
                result = "Surface tidak valid";
                return;
            }
            canvas = holder.lockCanvas();
            if (canvas == null) {
                result = "Canvas tidak tersedia";
                return;
            }
            canvas.drawColor(Color.rgb(12, 18, 25));
            Paint paint = new Paint();
            paint.setColor(Color.rgb(30, 95, 85));
            paint.setStrokeWidth(2f);
            for (int x = 0; x < canvas.getWidth(); x += 64)
                canvas.drawLine(x, 0, x, canvas.getHeight(), paint);
            for (int y = 0; y < canvas.getHeight(); y += 64)
                canvas.drawLine(0, y, canvas.getWidth(), y, paint);
            result = "frame diagnostik " + canvas.getWidth() + "x" + canvas.getHeight()
                    + " (bukan X11/Wine)";
        } catch (RuntimeException error) {
            result = "gagal menggambar: " + error.getClass().getSimpleName();
        } finally {
            if (canvas != null) {
                try { holder.unlockCanvasAndPost(canvas); }
                catch (RuntimeException error) {
                    result = "gagal posting: " + error.getClass().getSimpleName();
                }
            }
            report(result);
        }
    }

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        report("Surface Android dilepas");
    }
}
