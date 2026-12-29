package com.wakedroid.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

public final class GameActivity extends Activity {
    private TextView status;
    private volatile String surfaceState = "menunggu Surface Android";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);

        FrameLayout frame = new FrameLayout(this);
        setContentView(frame);
        DisplayProbeView display = new DisplayProbeView(this, value -> surfaceState = value);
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
                        + "GAMEPLAY BELUM AKTIF. X11/frame bridge, input, audio dan uji WoW64 "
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
