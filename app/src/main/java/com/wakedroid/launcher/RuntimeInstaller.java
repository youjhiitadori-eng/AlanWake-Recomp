package com.wakedroid.launcher;

import android.content.Context;
import java.io.*;
import java.util.HashSet;
import java.util.zip.*;

public final class RuntimeInstaller {
    private RuntimeInstaller() {}
    public static synchronized File install(Context ctx) throws IOException {
        File stage = new File(ctx.getFilesDir(), "runtime.tmp");
        File dst = new File(ctx.getFilesDir(), "runtime");
        if (dst.exists()) throw new IOException("Runtime already installed; explicit replacement required");
        remove(stage);
        if (!stage.mkdirs()) throw new IOException("Cannot create staging directory");
        try {
            long total = 0;
            HashSet<String> seen = new HashSet<>();
            String root = stage.getCanonicalPath() + File.separator;
            try (ZipInputStream zip = new ZipInputStream(ctx.getAssets().open("runtime/alanwake-runtime.zip"))) {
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
            if (!stage.renameTo(dst)) throw new IOException("Publish failed");
            return dst;
        } catch (IOException | RuntimeException ex) {
            remove(stage);
            throw ex;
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
