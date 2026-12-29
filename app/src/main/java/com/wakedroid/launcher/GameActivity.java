package com.wakedroid.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

public final class GameActivity extends Activity {
    private TextView status;
    private volatile String surfaceState = "menunggu Surface Android";

    private void drawProbe(SurfaceHolder holder) {
        Canvas canvas = null;
        boolean painted = false;
        try {
            if (!holder.getSurface().isValid()) return;
            canvas = holder.lockCanvas();
            if (canvas == null) return;
            canvas.drawColor(Color.rgb(12, 18, 25));
            Paint paint = new Paint();
            paint.setColor(Color.rgb(30, 95, 85));
            paint.setStrokeWidth(2f);
            int w = canvas.getWidth(), h = canvas.getHeight();
            for (int x = 0; x < w; x += 64) canvas.drawLine(x, 0, x, h, paint);
            for (int y = 0; y < h; y += 64) canvas.drawLine(0, y, w, y, paint);
            surfaceState = "frame diagnostik " + w + "x" + h
                    + " (bukan X11/Wine)";
            painted = true;
        } catch (RuntimeException error) {
            surfaceState = "gagal menggambar Surface: " + error.getClass().getSimpleName();
        } finally {
            if (canvas != null) {
                try { holder.unlockCanvasAndPost(canvas); }
                catch (RuntimeException error) {
                    painted = false;
                    surfaceState = "gagal posting Surface: " + error.getClass().getSimpleName();
                }
            }
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);

        FrameLayout frame = new FrameLayout(this);
        setContentView(frame);
        SurfaceView display = new SurfaceView(this);
        display.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder holder) { drawProbe(holder); }
            @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
                drawProbe(holder);
            }
            @Override public void surfaceDestroyed(SurfaceHolder holder) {
                surfaceState = "Surface Android dilepas";
            }
        });
        frame.addView(display, new FrameLayout.LayoutParams(-1, -1));
        status = new TextView(this);
        status.setTextColor(0xffffffff);
        status.setGravity(Gravity.CENTER);
        status.setPadding(28, 28, 28, 28);
        status.setText("MENYIAPKAN RUNTIME ANDROID...");
        frame.addView(status, new FrameLayout.LayoutParams(-1, -1));

        new Thread(() -> {
            try {
                java.io.File runtime = RuntimeInstaller.install(this, (stage, percent) ->
                        runOnUiThread(() -> {
                            if (!isFinishing() && !isDestroyed())
                                status.setText(stage + "\n" + percent + "%");
                        }));

                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed())
                        status.setText("RUNTIME TERPASANG. MENJALANKAN UJI WINEBOOT...");
                });
                WineRuntimeProbe.Result probe = WineRuntimeProbe.runWineboot(this, runtime);
                String diagnostic = "RUNTIME BERHASIL DIPASANG\n"
                        + "Proton 11.0-3 ARM64EC + FEXCore 2611-gn-14\n"
                        + "Wineboot: " + (probe.success ? "LULUS" : "GAGAL") + "\n"
                        + probe.diagnostic + "\n"
                        + "Display lokal: " + surfaceState + "\n"
                        + "GAMEPLAY BELUM AKTIF. X11/SurfaceView, input, audio dan uji WoW64 "
                        + "32-bit masih perlu diselesaikan. Folder game belum disalin agar tidak "
                        + "membuang ruang penyimpanan.";
                NativeBridge.saveDiagnostic(this, diagnostic);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) status.setText(diagnostic);
                });
            } catch (Exception error) {
                String message = error.getMessage();
                String diagnostic = "RUNTIME / STARTUP ERROR\n"
                        + (message == null ? error.getClass().getSimpleName() : message)
                        + "\nDisplay lokal: " + surfaceState;
                NativeBridge.saveDiagnostic(this, diagnostic);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) status.setText(diagnostic);
                });
            }
        }, "wakedroid-runtime-install").start();
    }
}
