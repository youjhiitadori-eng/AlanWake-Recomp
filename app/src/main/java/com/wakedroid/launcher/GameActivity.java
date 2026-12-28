package com.wakedroid.launcher;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

public final class GameActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);

        FrameLayout frame = new FrameLayout(this);
        setContentView(frame);
        TextView status = new TextView(this);
        status.setTextColor(0xffffd300);
        status.setGravity(Gravity.CENTER);
        status.setPadding(24, 24, 24, 24);
        status.setText("MEMERIKSA RUNTIME ANDROID...");
        frame.addView(status, new FrameLayout.LayoutParams(-1, -1));

        // Check the runtime first. Never copy a multi-gigabyte game folder when
        // this APK has no usable Android execution backend yet.
        new Thread(() -> {
            try {
                java.io.File runtime = RuntimeInstaller.install(this);
                runOnUiThread(() -> status.setText("RUNTIME SIAP. MENGIMPORT FOLDER GAME..."));

                String selected = getIntent().getStringExtra("game_uri");
                if (selected == null || selected.isEmpty())
                    throw new java.io.IOException("Folder game belum dipilih");
                java.io.File exe = FolderImporter.importGame(this, Uri.parse(selected));

                runOnUiThread(() -> status.setText("MEMERIKSA EXECUTABLE..."));
                int result = NativeBridge.launch(exe.getAbsolutePath(), runtime.getAbsolutePath());
                String diagnostic = "RUNTIME STATUS " + result + "\n" + NativeBridge.diagnostic();
                NativeBridge.saveDiagnostic(this, diagnostic);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) status.setText(diagnostic);
                });
            } catch (Exception error) {
                String message = error.getMessage();
                String diagnostic = "RUNTIME / STARTUP ERROR\n"
                        + (message == null ? error.getClass().getSimpleName() : message);
                NativeBridge.saveDiagnostic(this, diagnostic);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) status.setText(diagnostic);
                });
            }
        }, "wakedroid-startup").start();
    }
}
