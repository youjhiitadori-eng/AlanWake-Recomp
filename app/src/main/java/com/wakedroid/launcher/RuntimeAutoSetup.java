package com.wakedroid.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** First-launch runtime bootstrap, independent from selecting/importing the game folder. */
public final class RuntimeAutoSetup {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static boolean running;

    private RuntimeAutoSetup() {}

    public static synchronized void start(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed() || running) return;
        if (RuntimeInstaller.isInstalled(activity)) return;

        running = true;
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        content.setPadding(pad, pad, pad, pad);

        TextView message = new TextView(activity);
        message.setText("WakeDroid sedang mengunduh komponen runtime.\nJangan hapus data aplikasi selama proses berlangsung.");
        content.addView(message, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ProgressBar progress = new ProgressBar(activity, null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progressParams.topMargin = pad;
        content.addView(progress, progressParams);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("MENYIAPKAN WAKEDROID")
                .setView(content)
                .setCancelable(false)
                .create();
        dialog.show();

        WORKER.execute(() -> {
            try {
                File runtime = RuntimeInstaller.install(activity.getApplicationContext(),
                        (stage, percent) -> activity.runOnUiThread(() -> {
                            if (!activity.isFinishing() && !activity.isDestroyed()) {
                                message.setText(stage);
                                progress.setProgress(percent);
                            }
                        }));
                activity.runOnUiThread(() -> {
                    running = false;
                    if (dialog.isShowing()) dialog.dismiss();
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        Toast.makeText(activity, "Runtime dasar berhasil dipasang.", Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception error) {
                final String detail = error.getMessage() == null
                        ? error.getClass().getSimpleName() : error.getMessage();
                activity.runOnUiThread(() -> {
                    running = false;
                    if (dialog.isShowing()) dialog.dismiss();
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        new AlertDialog.Builder(activity)
                                .setTitle("RUNTIME BELUM TERPASANG")
                                .setMessage(detail + "\n\nPeriksa koneksi internet dan ruang kosong, lalu coba lagi.")
                                .setPositiveButton("COBA LAGI", (d, which) -> start(activity))
                                .setNegativeButton("NANTI", null)
                                .show();
                    }
                });
            }
        });
    }
}
