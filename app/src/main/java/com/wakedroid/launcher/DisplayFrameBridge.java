package com.wakedroid.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.SurfaceHolder;

/**
 * CPU reference bridge for app-owned ARGB_8888 frames.
 * This is not an X11 server, shared-memory transport, or GPU renderer.
 */
final class DisplayFrameBridge {
    static final int MAX_WIDTH = 4096;
    static final int MAX_HEIGHT = 4096;
    // Bound the bitmap allocation even when both dimensions are individually valid.
    static final long MAX_PIXELS = 8L * 1024 * 1024;
    private final SurfaceHolder holder;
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

    /** Serializes cleanup with rendering; never recycles an in-flight bitmap. */
    synchronized boolean release() {
        recycleCachedBitmap();
        return true;
    }

    /** Returns false when detached or the frame cannot be posted. */
    synchronized boolean present(int[] argb, int width, int height) {
        if (width < 1 || height < 1 || width > MAX_WIDTH || height > MAX_HEIGHT)
            throw new IllegalArgumentException("unsupported frame dimensions");
        long pixels = (long) width * height;
        if (pixels > MAX_PIXELS)
            throw new IllegalArgumentException("frame exceeds CPU pixel budget");
        if (argb == null || pixels != argb.length)
            throw new IllegalArgumentException("ARGB pixel count mismatch");
        Canvas canvas = null;
        boolean posted = false;
        boolean drawn = false;
        try {
            if (holder.getSurface() == null || !holder.getSurface().isValid()) return false;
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
        }
        return posted;
    }
}
