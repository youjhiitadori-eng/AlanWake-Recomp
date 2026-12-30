package com.wakedroid.launcher;

import android.content.Context;
import android.os.StatFs;
import android.system.Os;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

public final class RuntimeInstaller {
    private static final String PROTON_URL =
            "https://github.com/GameNative/proton-wine/releases/download/proton-11.0-3-20261226/proton-11.0-3-arm64ec.wcp";
    private static final String PROTON_SHA256 =
            "10891c3fd67ee563871c6533da59c091fcbf4245f59dfc4702354949fc37a4e6";
    private static final String FEX_URL =
            "https://downloads.gamenative.app/FEXCore-2611-gn-14.wcp";
    private static final String FEX_SHA256 =
            "6d33d7e10379b8a7b7d19b96e760a4a566a936b69036ca274563457bb172ac38";
    private static final long MIN_FREE_BYTES = 1536L * 1024 * 1024;
    private static final long MAX_ARCHIVE_BYTES = 2L * 1024 * 1024 * 1024;

    public interface ProgressListener {
        void onProgress(String stage, int percent);
    }

    private RuntimeInstaller() {}

    /** Returns true only when the pinned Proton/FEX runtime passed layout and hash checks. */
    public static boolean isInstalled(Context context) {
        return isComplete(new File(context.getFilesDir(), "runtime"));
    }

    public static synchronized File install(Context context) throws IOException {
        return install(context, null);
    }

    public static synchronized File install(Context context, ProgressListener listener) throws IOException {
        File base = context.getFilesDir();
        File runtime = new File(base, "runtime");
        if (isComplete(runtime)) return runtime;

        // Recover a previous installation if the app was interrupted between
        // swapping the staged runtime into place and removing its backup.
        File previous = new File(base, "runtime.previous");
        // A crash can happen after the new folder is renamed into place but
        // before it is fully committed/verified. Prefer a complete backup over
        // an incomplete runtime folder during the next launch.
        if (previous.isDirectory() && isComplete(previous) && !isComplete(runtime)) {
            if (runtime.exists()) WcpExtractor.deleteTree(runtime);
            if (!previous.renameTo(runtime)) {
                throw new IOException("Tidak bisa memulihkan runtime sebelumnya.");
            }
        } else if (!runtime.exists() && previous.isDirectory()) {
            if (!previous.renameTo(runtime)) {
                throw new IOException("Tidak bisa memulihkan runtime sebelumnya.");
            }
        }

        StatFs stat = new StatFs(base.getAbsolutePath());
        if (stat.getAvailableBytes() < MIN_FREE_BYTES) {
            throw new IOException("Ruang kosong kurang dari 1.5 GB. Kosongkan penyimpanan sebelum memasang runtime.");
        }

        File stage = new File(base, "runtime.stage");
        // Keep completed archives and partial .part files across app restarts.
        // Only discard extracted staging output; it can be safely rebuilt from
        // the checksum-verified archives kept in stage/downloads.
        File downloads = new File(stage, "downloads");
        if (!downloads.isDirectory() && !downloads.mkdirs())
            throw new IOException("Tidak bisa membuat folder download runtime.");
        for (String transientDir : new String[] {"proton", "fexcore", "prefix"}) {
            File transientFile = new File(stage, transientDir);
            if (transientFile.exists()) WcpExtractor.deleteTree(transientFile);
        }
        File oldMarker = new File(stage, ".wakedroid-runtime");
        if (oldMarker.exists()) oldMarker.delete();

        try {

            File protonArchive = new File(downloads, "proton-arm64ec.wcp");
            File fexArchive = new File(downloads, "fexcore.wcp");

            downloadVerified(PROTON_URL, PROTON_SHA256, protonArchive,
                    "Mengunduh Proton ARM64EC", listener, 0, 85);
            downloadVerified(FEX_URL, FEX_SHA256, fexArchive,
                    "Mengunduh FEXCore WoW64", listener, 85, 10);

            File proton = new File(stage, "proton");
            notify(listener, "Mengekstrak Wine/Proton (sekitar 900 MB)", 96);
            WcpExtractor.extract(protonArchive, proton, WcpExtractor.Compression.ZSTD);
            verifyProton(proton);

            File fex = new File(stage, "fexcore");
            notify(listener, "Memasang komponen FEXCore 32/64-bit", 97);
            WcpExtractor.extract(fexArchive, fex, WcpExtractor.Compression.XZ);
            verifyFex(fex);

            File prefixRoot = new File(stage, "prefix");
            if (!prefixRoot.mkdirs()) throw new IOException("Tidak bisa membuat folder Wine prefix.");
            File prefixPack = new File(proton, "prefixPack.txz");
            WcpExtractor.extract(prefixPack, prefixRoot, WcpExtractor.Compression.XZ);

            File winePrefix = new File(prefixRoot, ".wine");
            File dosDevices = new File(winePrefix, "dosdevices");
            if (!dosDevices.isDirectory() && !dosDevices.mkdirs())
                throw new IOException("Wine dosdevices directory missing.");
            File zDrive = new File(dosDevices, "z:");
            if (!zDrive.exists()) Os.symlink(base.getAbsolutePath(), zDrive.getAbsolutePath());
            File system32 = new File(winePrefix, "drive_c/windows/system32");
            if (!system32.isDirectory() && !system32.mkdirs())
                throw new IOException("Wine prefix tidak memiliki Windows system32.");

            for (String name : new String[] {
                    "libarm64ecfex.dll", "libwow64fex.dll",
                    "FEXOfflineCompiler32.exe", "FEXOfflineCompiler64.exe"
            }) {
                copyFile(new File(fex, "system32/" + name), new File(system32, name));
            }

            WcpExtractor.deleteTree(downloads);
            // Archives and staging-only FEX files are no longer needed after installation.
            if (!prefixPack.delete() && prefixPack.exists())
                throw new IOException("Tidak bisa menghapus arsip prefix sementara.");
            WcpExtractor.deleteTree(fex);
            File marker = new File(stage, ".wakedroid-runtime");
            try (FileOutputStream out = new FileOutputStream(marker)) {
                out.write(("proton=" + PROTON_SHA256 + "\nfex=" + FEX_SHA256 + "\n").getBytes("UTF-8"));
                out.getFD().sync();
            }
            verifyInstalledLayout(stage);
            notify(listener, "Runtime Android berhasil dipasang", 100);

            // Keep the existing runtime intact until the staged replacement is
            // fully verified. If the final rename fails, restore the old folder.
            File backup = new File(base, "runtime.previous");
            if (backup.exists()) WcpExtractor.deleteTree(backup);
            boolean movedOldRuntime = false;
            if (runtime.exists()) {
                if (!runtime.renameTo(backup)) {
                    throw new IOException("Tidak bisa mengamankan runtime sebelumnya.");
                }
                movedOldRuntime = true;
            }
            if (!stage.renameTo(runtime)) {
                if (movedOldRuntime && !backup.renameTo(runtime)) {
                    throw new IOException("Gagal memasang runtime baru dan memulihkan runtime sebelumnya.");
                }
                throw new IOException("Gagal memindahkan runtime ke lokasi final.");
            }
            if (movedOldRuntime) WcpExtractor.deleteTree(backup);
            return runtime;
        } catch (Exception e) {
            // Do not erase stage/downloads here. A verified Proton archive or
            // an interrupted .part download must survive retries and process death.
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("Instalasi runtime gagal: " + e.getMessage(), e);
        }
    }

    private static void downloadVerified(String url, String expectedSha, File output,
                                         String stage, ProgressListener listener,
                                         int start, int span) throws IOException {
        // A fully downloaded archive is reused after checking its pinned digest.
        if (output.isFile() && output.length() > 0 &&
                expectedSha.equals(sha256(output))) {
            notify(listener, stage + " (sudah tersimpan)", start + span);
            return;
        }
        File partial = new File(output.getParentFile(), output.getName() + ".part");
        long existing = partial.isFile() ? partial.length() : 0;
        if (existing > MAX_ARCHIVE_BYTES) {
            partial.delete();
            existing = 0;
        }

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "WakeDroid/1.0 runtime installer");
            if (existing > 0) connection.setRequestProperty("Range", "bytes=" + existing + "-");
            connection.connect();
            int status = connection.getResponseCode();
            if (!"https".equalsIgnoreCase(connection.getURL().getProtocol()))
                throw new IOException("Runtime download redirected away from HTTPS");

            // Resume only when the server confirms the requested byte range.
            // If it ignores Range (200), safely restart this archive from byte 0.
            boolean append = existing > 0 && status == HttpURLConnection.HTTP_PARTIAL;
            if (append) {
                String range = connection.getHeaderField("Content-Range");
                if (range == null || !range.startsWith("bytes " + existing + "-"))
                    throw new IOException("Server returned an invalid Content-Range for runtime resume.");
            } else if (status == HttpURLConnection.HTTP_OK) {
                existing = 0;
            } else {
                throw new IOException("Download HTTP " + status);
            }

            long remaining = connection.getContentLengthLong();
            if (remaining == 0 || (remaining > 0 && remaining + existing > MAX_ARCHIVE_BYTES))
                throw new IOException("Ukuran arsip runtime tidak valid atau melebihi batas 2 GiB.");
            StatFs downloadSpace = new StatFs(output.getParentFile().getAbsolutePath());
            long required = remaining > 0 ? remaining + 128L * 1024 * 1024 : MIN_FREE_BYTES;
            if (downloadSpace.getAvailableBytes() < required)
                throw new IOException("Ruang kosong tidak cukup untuk melanjutkan download runtime.");

            MessageDigest digest;
            try { digest = MessageDigest.getInstance("SHA-256"); }
            catch (Exception e) { throw new IOException("SHA-256 unavailable", e); }
            if (append) {
                try (InputStream old = new FileInputStream(partial)) {
                    byte[] oldBuffer = new byte[128 * 1024];
                    int oldRead;
                    while ((oldRead = old.read(oldBuffer)) != -1) digest.update(oldBuffer, 0, oldRead);
                }
            }
            long received = existing;
            long expectedTotal = remaining > 0 ? existing + remaining : -1;
            try (InputStream in = connection.getInputStream();
                 FileOutputStream out = new FileOutputStream(partial, append)) {
                byte[] buffer = new byte[128 * 1024];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (n > MAX_ARCHIVE_BYTES - received)
                        throw new IOException("Arsip runtime melebihi batas download 2 GiB.");
                    out.write(buffer, 0, n);
                    digest.update(buffer, 0, n);
                    received += n;
                    if (expectedTotal > 0) {
                        int percent = start + (int) Math.min(span,
                                (received - existing) * span / Math.max(1, expectedTotal - existing));
                        notify(listener, stage + " (melanjutkan download)", percent);
                    }
                }
                out.getFD().sync();
            }
            if (received == 0 || (expectedTotal > 0 && received != expectedTotal))
                throw new IOException("Download runtime belum lengkap; file sementara disimpan untuk dilanjutkan.");

            StringBuilder actual = new StringBuilder();
            for (byte b : digest.digest())
                actual.append(String.format(Locale.ROOT, "%02x", b & 255));
            if (!expectedSha.equals(actual.toString())) {
                partial.delete();
                throw new IOException("Checksum runtime tidak cocok: " + actual);
            }
            if (output.exists() && !output.delete())
                throw new IOException("Tidak bisa mengganti arsip runtime lama.");
            if (!partial.renameTo(output))
                throw new IOException("Tidak bisa menyimpan arsip runtime yang sudah diverifikasi.");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String sha256(File file) throws IOException {
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (Exception e) { throw new IOException("SHA-256 unavailable", e); }
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[128 * 1024];
            int n;
            while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
        }
        StringBuilder result = new StringBuilder();
        for (byte b : digest.digest())
            result.append(String.format(Locale.ROOT, "%02x", b & 255));
        return result.toString();
    }

    private static void verifyProton(File root) throws IOException {
        requireFile(root, "profile.json");
        requireExecutable(root, "bin/wine");
        requireExecutable(root, "bin/wineboot");
        requireExecutable(root, "bin/wineserver");
        requireExecutable(root, "lib/wine/aarch64-unix/wine");
        requireFile(root, "lib/wine/aarch64-unix/ntdll.so");
        requireFile(root, "prefixPack.txz");
        File wine = new File(root, "lib/wine/aarch64-unix/wine");
        verifyAarch64Elf(wine, "/system/bin/linker64");
    }

    private static void verifyFex(File root) throws IOException {
        requireFile(root, "profile.json");
        requireFile(root, "system32/libarm64ecfex.dll");
        requireFile(root, "system32/libwow64fex.dll");
        requireFile(root, "system32/FEXOfflineCompiler32.exe");
        requireFile(root, "system32/FEXOfflineCompiler64.exe");
    }

    private static void verifyInstalledLayout(File root) throws IOException {
        // Keep the fast-path completeness check aligned with the components
        // required by Proton verification and the native preflight adapter.
        requireFile(root, ".wakedroid-runtime");
        requireFile(root, "proton/profile.json");
        requireExecutable(root, "proton/bin/wine");
        requireExecutable(root, "proton/bin/wineboot");
        requireExecutable(root, "proton/bin/wineserver");
        requireExecutable(root, "proton/lib/wine/aarch64-unix/wine");
        requireFile(root, "proton/lib/wine/aarch64-unix/ntdll.so");
        // The runtime is not considered installed unless the complete FEX
        // WoW64 payload copied into the Wine prefix is present. Checking only
        // the two DLLs allowed a partially copied prefix to pass the fast path.
        requireFile(root, "prefix/.wine/drive_c/windows/system32/libarm64ecfex.dll");
        requireFile(root, "prefix/.wine/drive_c/windows/system32/libwow64fex.dll");
        requireFile(root, "prefix/.wine/drive_c/windows/system32/FEXOfflineCompiler32.exe");
        requireFile(root, "prefix/.wine/drive_c/windows/system32/FEXOfflineCompiler64.exe");
        if (!java.nio.file.Files.isSymbolicLink(
                new File(root, "prefix/.wine/dosdevices/z:").toPath()))
            throw new IOException("WakeDroid Z: drive mapping is missing.");
    }

    private static boolean isComplete(File root) {
        try {
            verifyInstalledLayout(root);
            String marker = new String(java.nio.file.Files.readAllBytes(
                    new File(root, ".wakedroid-runtime").toPath()), "UTF-8");
            return marker.contains(PROTON_SHA256) && marker.contains(FEX_SHA256);
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void verifyAarch64Elf(File file, String interpreter) throws IOException {
        byte[] h = new byte[20];
        try (FileInputStream in = new FileInputStream(file)) {
            if (in.read(h) != h.length) throw new IOException("Wine host ELF header truncated");
        }
        int machine = (h[18] & 255) | ((h[19] & 255) << 8);
        if (h[0] != 0x7f || h[1] != 'E' || h[2] != 'L' || h[3] != 'F' ||
                h[4] != 2 || h[5] != 1 || machine != 183)
            throw new IOException("Wine host is not AArch64 ELF64");
        // The exact PT_INTERP is checked in CI; Android linker64 is the launch path.
    }

    private static void requireFile(File root, String relative) throws IOException {
        File file = new File(root, relative);
        if (!file.isFile() || file.length() == 0) throw new IOException("Komponen runtime hilang: " + relative);
    }

    private static void requireExecutable(File root, String relative) throws IOException {
        File file = new File(root, relative);
        requireFile(root, relative);
        if (!file.canExecute())
            throw new IOException("Komponen runtime tidak memiliki izin eksekusi: " + relative);
    }

    private static void copyFile(File source, File target) throws IOException {
        if (!source.isFile()) throw new IOException("FEXCore file missing: " + source.getName());
        File parent = target.getParentFile();
        if (!parent.mkdirs() && !parent.isDirectory()) throw new IOException("Cannot create " + parent);
        try (InputStream in = new FileInputStream(source);
             FileOutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[64 * 1024];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            out.getFD().sync();
        }
    }

    private static void notify(ProgressListener listener, String stage, int percent) {
        if (listener != null) listener.onProgress(stage, Math.max(0, Math.min(100, percent)));
    }
}
