package com.wakedroid.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.SurfaceHolder;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * CPU reference bridge for app-owned ARGB_8888 frames.
 * This is not an X11 server, shared-memory transport, or GPU renderer.
 */
final class DisplayFrameBridge {
    static final int MAX_WIDTH = 4096;
    static final int MAX_HEIGHT = 4096;
    private final SurfaceHolder holder;
    private final AtomicBoolean busy = new AtomicBoolean(false);

    DisplayFrameBridge(SurfaceHolder holder) {
        if (holder == null) throw new IllegalArgumentException("holder");
        this.holder = holder;
    }

    static Rect destinationRect(int viewWidth, int viewHeight, int frameWidth, int frameHeight) {
        if (viewWidth <= 0 || viewHeight <= 0 || frameWidth <= 0 || frameHeight <= 0 ||
                frameWidth > MAX_WIDTH || frameHeight > MAX_HEIGHT)
            throw new IllegalArgumentException("invalid display geometry");
        double scale = Math.min((double) viewWidth / frameWidth, (double) viewHeight / frameHeight);
        int dw = Math.max(1, (int) Math.round(frameWidth * scale));
        int dh = Math.max(1, (int) Math.round(frameHeight * scale));
        int left = (viewWidth - dw) / 2, top = (viewHeight - dh) / 2;
        return new Rect(left, top, left + dw, top + dh);
    }

    /** Maps a view-local touch to a source pixel, excluding letterbox bars. */
    static int[] mapTouch(float x, float y, int viewWidth, int viewHeight,
                          int frameWidth, int frameHeight) {
        if (viewWidth <= 0 || viewHeight <= 0 || frameWidth <= 0 || frameHeight <= 0)
            return null;
        if (frameWidth > MAX_WIDTH || frameHeight > MAX_HEIGHT ||
                Float.isNaN(x) || Float.isNaN(y) || Float.isInfinite(x) || Float.isInfinite(y))
            return null;
        Rect dst = destinationRect(viewWidth, viewHeight, frameWidth, frameHeight);
        if (x < dst.left || y < dst.top || x >= dst.right || y >= dst.bottom) return null;
        int px = Math.min(frameWidth - 1, (int) ((x - dst.left) * frameWidth / dst.width()));
        int py = Math.min(frameHeight - 1, (int) ((y - dst.top) * frameHeight / dst.height()));
        return new int[]{px, py};
    }

    /** Returns false when detached, busy, or the frame cannot be posted. */
    boolean present(int[] argb, int width, int height) {
        if (width < 1 || height < 1 || width > MAX_WIDTH || height > MAX_HEIGHT)
            throw new IllegalArgumentException("unsupported frame dimensions");
        long pixels = (long) width * height;
        if (argb == null || pixels != argb.length)
            throw new IllegalArgumentException("ARGB pixel count mismatch");
        if (!busy.compareAndSet(false, true)) return false;
        Bitmap bitmap = null;
        Canvas canvas = null;
        boolean posted = false;
        try {
            if (!holder.getSurface().isValid()) return false;
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            bitmap.setPixels(argb, 0, width, 0, 0, width, height);
            canvas = holder.lockCanvas();
            if (canvas == null) return false;
            canvas.drawColor(Color.BLACK);
            int cw = canvas.getWidth(), ch = canvas.getHeight();
            Rect dst = destinationRect(cw, ch, width, height);
            canvas.drawBitmap(bitmap, null, dst, null);
        } catch (RuntimeException error) {
            return false;
        } finally {
            if (canvas != null) {
                try { holder.unlockCanvasAndPost(canvas); posted = true; }
                catch (RuntimeException error) { posted = false; }
            }
            if (bitmap != null) bitmap.recycle();
            busy.set(false);
        }
        return posted;
    }
}
