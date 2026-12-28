package com.wakedroid.launcher;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.HashSet;
import java.util.zip.*;

public final class RuntimeInstaller {
    private RuntimeInstaller() {}
    public static synchronized File install(Context ctx) throws IOException {
        File stage = new File(ctx.getFilesDir(), "runtime.tmp");
        File dst = new File(ctx.getFilesDir(), "runtime");
        if (dst.isDirectory()) {
            try { verifyManifest(dst); }
            catch (IOException invalid) { remove(dst); }
            // An unavailable adapter is not corruption: preserve a verified cache.
            if (dst.isDirectory()) { throwIfNoAndroidAdapter(dst); return dst; }
        } else if (dst.exists()) { throw new IOException("Invalid runtime path"); }
        remove(stage);
        if (!stage.mkdirs()) throw new IOException("Cannot create staging directory");
        try {
            long total = 0;
            HashSet<String> seen = new HashSet<>();
            String root = stage.getCanonicalPath() + File.separator;
            InputStream runtimeAsset;
            try {
                runtimeAsset = ctx.getAssets().open("runtime/alanwake-runtime.zip");
            } catch (FileNotFoundException missing) {
                throw new IOException("Runtime Android belum dibundel ke APK. Wine ARM64 Android dan display backend masih dalam tahap build.", missing);
            }
            try (ZipInputStream zip = new ZipInputStream(runtimeAsset)) {
                ZipEntry e;
                byte[] buf = new byte[32768];
                while ((e = zip.getNextEntry()) != null) {
                    File out = new File(stage, e.getName());
                    String path = out.getCanonicalPath();
                    if (!path.startsWith(root) || !seen.add(path)) throw new IOException("Unsafe/duplicate path");
                    if (e.isDirectory()) {
                        if (!out.mkdirs() && !out.isDirectory()) throw new IOException("mkdir failed");
                    } else {
                        File p = out.getParentFile();
                        if (!p.mkdirs() && !p.isDirectory()) throw new IOException("mkdir failed");
                        try (OutputStream o = new FileOutputStream(out)) {
                            int n;
                            while ((n = zip.read(buf)) != -1) {
                                total += n;
                                if (total > 2L * 1024 * 1024 * 1024) throw new IOException("Size limit");
                                o.write(buf, 0, n);
                            }
                        }
                    }
                    zip.closeEntry();
                }
            }
            for (String n : new String[]{"box64","wine","wineserver","alanwake-runner","display-server","input-receiver"}) {
                File f = new File(stage, "bin/" + n);
                if (!f.isFile() || !f.setExecutable(true, true)) throw new IOException("Missing/unusable: " + n);
            }
            for (String a : new String[]{"x32","x64"}) for (String n : new String[]{"d3d10core","d3d11","dxgi"}) {
                if (!new File(stage, "dxvk/" + a + "/" + n + ".dll").isFile()) throw new IOException("Missing DXVK: " + n);
            }
            if (!new File(stage,"manifest.sha256").isFile()) throw new IOException("Missing manifest");
            verifyManifest(stage);
            File rootfs = new File(stage, "rootfs-minimal/lib/aarch64-linux-gnu/libc.so.6");
            if (!rootfs.isFile() || rootfs.length() == 0) throw new IOException("Missing ARM64 rootfs libc");
            // A glibc rootfs alone is not an Android execution backend.
            // Never report this bundle as installed until a verified Android adapter exists.
            throwIfNoAndroidAdapter(stage);
            if (!stage.renameTo(dst)) throw new IOException("Publish failed");
            return dst;
        } catch (IOException | RuntimeException ex) {
            remove(stage);
            throw ex;
        }
    }
    private static void throwIfNoAndroidAdapter(File stage) throws IOException {
        throw new IOException("Runtime unavailable: no verified Android Bionic execution adapter. Linux ARM64 Wine/rootfs cannot be launched directly. Build the Android adapter and validate Wineboot before enabling Play.");
    }
    private static void verifyManifest(File stage) throws IOException {
        HashSet<String> expected = new HashSet<>();
        File manifest = new File(stage, "manifest.sha256");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(manifest), StandardCharsets.US_ASCII))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.matches("[0-9a-f]{64}  .+")) throw new IOException("Invalid manifest line");
                String name = line.substring(66);
                File file = new File(stage, name);
                String root = stage.getCanonicalPath() + File.separator;
                if (!file.getCanonicalPath().startsWith(root) || !file.isFile() || name.equals("manifest.sha256") || !expected.add(name))
                    throw new IOException("Invalid manifest entry: " + name);
                try {
                    MessageDigest digest = MessageDigest.getInstance("SHA-256");
                    try (InputStream in = new FileInputStream(file)) {
                        byte[] buffer = new byte[32768]; int n;
                        while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
                    }
                    StringBuilder actual = new StringBuilder();
                    for (byte b : digest.digest()) actual.append(String.format(Locale.ROOT, "%02x", b & 255));
                    if (!actual.toString().equals(line.substring(0, 64))) throw new IOException("Checksum mismatch: " + name);
                } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
            }
        }
        HashSet<String> actual = new HashSet<>();
        collectFiles(stage, stage, actual);
        actual.remove("manifest.sha256");
        if (!actual.equals(expected)) throw new IOException("Manifest does not cover every runtime file");
    }
    private static void collectFiles(File root, File dir, HashSet<String> files) throws IOException {
        File[] children = dir.listFiles();
        if (children == null) throw new IOException("Cannot list " + dir);
        for (File child : children) {
            if (child.isDirectory()) collectFiles(root, child, files);
            else files.add(root.toPath().relativize(child.toPath()).toString());
        }
    }
    private static void remove(File f) throws IOException {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children == null) throw new IOException("Cannot list " + f);
            for (File c : children) remove(c);
        }
        if (f.exists() && !f.delete()) throw new IOException("Cannot delete " + f);
    }
}
