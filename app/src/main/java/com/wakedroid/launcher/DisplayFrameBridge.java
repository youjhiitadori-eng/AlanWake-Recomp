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
    private final AtomicBoolean releasePending = new AtomicBoolean(false);
    private Bitmap cachedBitmap;

    DisplayFrameBridge(SurfaceHolder holder) {
        if (holder == null) throw new IllegalArgumentException("holder");
        this.holder = holder;
    }

    static Rect destinationRect(int viewWidth, int viewHeight, int frameWidth, int frameHeight) {
        FrameGeometry g = FrameGeometry.fit(viewWidth, viewHeight, frameWidth, frameHeight);
        return new Rect(g.left, g.top, g.left + g.width, g.top + g.height);
    }

    /** Maps a view-local touch to a source pixel, excluding letterbox bars. */
    static int[] mapTouch(float x, float y, int viewWidth, int viewHeight,
                          int frameWidth, int frameHeight) {
        try {
            return FrameGeometry.fit(viewWidth, viewHeight, frameWidth, frameHeight)
                    .map(x, y, frameWidth, frameHeight);
        } catch (IllegalArgumentException invalid) { return null; }
    }

    private void recycleCachedBitmap() {
        if (cachedBitmap != null) { cachedBitmap.recycle(); cachedBitmap = null; }
    }

    /** Release is deferred when a frame owns the bitmap. */
    boolean release() {
        releasePending.set(true);
        if (!busy.compareAndSet(false, true)) return false;
        try { if (releasePending.getAndSet(false)) recycleCachedBitmap(); }
        finally { busy.set(false); }
        return true;
    }

    /** Returns false when detached, busy, or the frame cannot be posted. */
    boolean present(int[] argb, int width, int height) {
        if (width < 1 || height < 1 || width > MAX_WIDTH || height > MAX_HEIGHT)
            throw new IllegalArgumentException("unsupported frame dimensions");
        long pixels = (long) width * height;
        if (argb == null || pixels != argb.length)
            throw new IllegalArgumentException("ARGB pixel count mismatch");
        if (!busy.compareAndSet(false, true)) return false;
        Canvas canvas = null;
        boolean posted = false;
        boolean drawn = false;
        try {
            if (!holder.getSurface().isValid()) return false;
            if (cachedBitmap == null || cachedBitmap.getWidth() != width || cachedBitmap.getHeight() != height) {
                Bitmap replacement = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                recycleCachedBitmap();
                cachedBitmap = replacement;
            }
            cachedBitmap.setPixels(argb, 0, width, 0, 0, width, height);
            canvas = holder.lockCanvas();
            if (canvas == null) return false;
            canvas.drawColor(Color.BLACK);
            int cw = canvas.getWidth(), ch = canvas.getHeight();
            Rect dst = destinationRect(cw, ch, width, height);
            canvas.drawBitmap(cachedBitmap, null, dst, null);
            drawn = true;
        } catch (RuntimeException error) {
            return false;
        } finally {
            if (canvas != null) {
                try { holder.unlockCanvasAndPost(canvas); posted = drawn; }
                catch (RuntimeException error) { posted = false; }
            }
            if (releasePending.getAndSet(false)) recycleCachedBitmap();
            busy.set(false);
            if (releasePending.get()) release();
        }
        return posted;
    }
}
