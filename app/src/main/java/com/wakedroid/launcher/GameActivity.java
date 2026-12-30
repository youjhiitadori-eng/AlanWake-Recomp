package com.wakedroid.launcher;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class GameActivity extends Activity {
    private TextView status;
    private volatile String surfaceState = "menunggu Surface Android";
    private final AtomicBoolean activityClosed = new AtomicBoolean(false);
    private final ExecutorService startupExecutor = Executors.newSingleThreadExecutor(r ->
            new Thread(r, "wakedroid-game-startup"));

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);

        FrameLayout frame = new FrameLayout(this);
        setContentView(frame);
        SurfaceView display = new SurfaceView(this);
        display.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder holder) {
                surfaceState="menunggu ukuran surface";
            }
            @Override public void surfaceChanged(SurfaceHolder holder,int format,int width,int height) {
                NativeBridge.stopFrameTransport();
                NativeBridge.stopFrameSurface();
                boolean surfaceOk=width>0 && height>0
                        && NativeBridge.startFrameSurface(holder.getSurface());
                if (!surfaceOk) {
                    surfaceState="renderer gagal dimulai";
                    return;
                }
                String socketName="wakedroid-frame-" + android.os.Process.myUid();
                boolean transportOk=NativeBridge.startFrameTransport(socketName);
                if (transportOk) {
                    boolean frameAccepted = FrameIngressSelfTest.submitDiagnosticFrame();
                    surfaceState = frameAccepted
                            ? "renderer aktif; frame diagnostik diterima; socket menunggu producer: " + socketName
                            : "renderer aktif; tes frame diagnostik gagal; socket: " + socketName;
                } else {
                    surfaceState = "renderer aktif, tetapi socket frame gagal dibuka";
                }
            }
            @Override public void surfaceDestroyed(SurfaceHolder holder) {
                NativeBridge.stopFrameTransport();
                NativeBridge.stopFrameSurface();
                surfaceState="surface dilepas";
            }
        });
        frame.addView(display, new FrameLayout.LayoutParams(-1, -1));
        status = new TextView(this);
        status.setTextColor(0xffffffff);
        status.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        status.setTextSize(12);
        status.setMaxLines(5);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        status.setPadding(16, 12, 16, 12);
        status.setBackgroundColor(0x99000000);
        status.setText("MENYIAPKAN RUNTIME ANDROID...");
        FrameLayout.LayoutParams statusParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        frame.addView(status, statusParams);

        final String selectedUri = getIntent().getStringExtra("game_uri");
        startupExecutor.execute(() -> {
            try {
                if (selectedUri == null || selectedUri.isEmpty())
                    throw new IllegalStateException("Folder game belum dipilih. Pilih folder yang berisi AlanWake.exe.");

                java.io.File runtime = RuntimeInstaller.install(getApplicationContext(), (stage, percent) ->
                        showStatus(stage + "\n" + percent + "%"));
                ensureActivityOpen();

                showStatus("MENYALIN FOLDER GAME KE PENYIMPANAN APLIKASI...\nGame dapat berukuran beberapa GB.");
                File gameExe = FolderImporter.importGame(getApplicationContext(), Uri.parse(selectedUri));
                ensureActivityOpen();
                if (!gameExe.isFile() || !gameExe.canRead())
                    throw new IllegalStateException("AlanWake.exe hasil import tidak bisa dibaca.");

                showStatus("MENGUJI WINE AARCH64 HOST...");
                WineRuntimeProbe.Result probe = WineRuntimeProbe.runWineHostProbe(getApplicationContext(), runtime);
                ensureActivityOpen();

                int preferred = getSharedPreferences("wake_settings", MODE_PRIVATE).getInt("renderer", 0);
                String rendererReport = RendererCapabilities.inspect(getApplicationContext()).report(runtime, preferred);
                if (android.os.Build.VERSION.SDK_INT >= 24) rendererReport += "\n" + NativeBridge.vulkanProbe();
                int launchResult = NativeBridge.launch(gameExe.getAbsolutePath(),
                        runtime.getAbsolutePath());
                String launchDiagnostic = "kode " + launchResult;
                String diagnostic = "GAME TERDETEKSI DAN BERHASIL DIIMPORT\n"
                        + "Executable: " + gameExe.getAbsolutePath() + "\n"
                        + "Wine host --version: " + (probe.success ? "LULUS" : "GAGAL") + "\n"
                        + probe.diagnostic + "\n" + rendererReport + "\n"
                        + "Native launch preflight: " + launchDiagnostic + "\n"
                        + "Display lokal: " + surfaceState + "\n"
                        + "GAMEPLAY BELUM AKTIF: native launch adapter, X11/game frame producer, "
                        + "input, audio dan DirectX/DXVK masih belum tersedia.";
                NativeBridge.saveDiagnostic(getApplicationContext(), diagnostic);
                showStatus(diagnostic);
            } catch (Exception error) {
                if (activityClosed.get()) return;
                String message = error.getMessage();
                String diagnostic = "STARTUP / GAME IMPORT ERROR\n"
                        + (message == null ? error.getClass().getSimpleName() : message)
                        + "\nDisplay lokal: " + surfaceState;
                NativeBridge.saveDiagnostic(this, diagnostic);
                showStatus(diagnostic);
            }
        });
    }

    private void ensureActivityOpen() {
        if (activityClosed.get() || isFinishing() || isDestroyed())
            throw new IllegalStateException("Game screen was closed during startup.");
    }

    @Override protected void onDestroy() {
        activityClosed.set(true);
        startupExecutor.shutdownNow();
        NativeBridge.stopFrameTransport();
        NativeBridge.stopFrameSurface();
        super.onDestroy();
    }

    private void showStatus(String value) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) status.setText(value);
        });
    }
}
