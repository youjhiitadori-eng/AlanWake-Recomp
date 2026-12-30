package com.wakedroid.launcher;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;
import java.nio.charset.StandardCharsets;
import android.os.StatFs;

public final class FolderImporter {
    private static final long LIMIT = 16L * 1024 * 1024 * 1024;
    private static final String MARKER = ".wakedroid-source-uri";
    private static long total;
    private static long availableBytes;

    private FolderImporter() {}

    public static synchronized File importGame(Context context, Uri tree) throws IOException {
        if (tree == null) throw new IOException("Folder game belum dipilih");
        File base = context.getFilesDir();
        File root = new File(base, "game");
        String source = tree.toString();

        // Reuse a completed import instead of copying a multi-gigabyte game on every Play.
        File marker = new File(root, MARKER);
        if (root.isDirectory() && marker.isFile()) {
            String cached = readText(marker);
            File exe = findExe(root);
            if (source.equals(cached) && exe != null) return exe;
        }

        File stage = new File(base, "game.importing");
        File backup = new File(base, "game.previous");
        remove(stage);
        remove(backup);
        if (!stage.mkdirs()) throw new IOException("Tidak bisa membuat folder staging");
        total = 0;
        StatFs storage = new StatFs(base.getAbsolutePath());
        availableBytes = storage.getAvailableBytes();
        try {
            String documentId = DocumentsContract.getTreeDocumentId(tree);
            copy(context, tree, documentId, stage, 0);
            File exe = findExe(stage);
            if (exe == null) throw new IOException("AlanWake.exe tidak ditemukan di folder yang dipilih");
            if (Thread.currentThread().isInterrupted())
                throw new IOException("Import dibatalkan sebelum penyimpanan final");
            writeText(new File(stage, MARKER), source);

            // Keep the previous import recoverable until the new folder is published.
            if (root.exists() && !root.renameTo(backup))
                throw new IOException("Tidak bisa memindahkan folder game lama");
            if (!stage.renameTo(root)) {
                if (backup.exists()) backup.renameTo(root);
                throw new IOException("Gagal menyelesaikan import folder game");
            }
            remove(backup);
            File result = findExe(root);
            if (result == null) throw new IOException("AlanWake.exe hilang setelah import");
            return result;
        } catch (IOException | RuntimeException error) {
            remove(stage);
            if (!root.exists() && backup.exists()) backup.renameTo(root);
            throw error;
        }
    }

    private static void copy(Context context, Uri tree, String parentId, File output, int depth)
            throws IOException {
        if (depth > 32) throw new IOException("Struktur folder terlalu dalam");
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
        String[] columns = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
        };
        try (Cursor cursor = context.getContentResolver().query(children, columns, null, null, null)) {
            if (cursor == null) throw new IOException("Penyedia file tidak bisa membaca folder SAF");
            while (cursor.moveToNext()) {
                if (Thread.currentThread().isInterrupted())
                    throw new IOException("Import dibatalkan karena proses dihentikan");
                String id = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (id == null || name == null || name.isEmpty() || name.contains("/")
                        || name.contains("\\") || name.equals(".") || name.equals("..")
                        || name.equals(MARKER)) {
                    throw new IOException("Nama file/folder tidak aman: " + name);
                }
                File destination = new File(output, name);
                String canonicalRoot = output.getCanonicalPath() + File.separator;
                if (!destination.getCanonicalPath().startsWith(canonicalRoot))
                    throw new IOException("Path keluar dari folder import");

                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    if (!destination.mkdirs() && !destination.isDirectory())
                        throw new IOException("Gagal membuat folder: " + name);
                    copy(context, tree, id, destination, depth + 1);
                } else {
                    Uri document = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                    try (InputStream input = context.getContentResolver().openInputStream(document)) {
                        if (input == null) throw new IOException("File tidak bisa dibaca: " + name);
                        try (OutputStream outputStream = new BufferedOutputStream(new FileOutputStream(destination))) {
                            byte[] buffer = new byte[65536];
                            int count;
                            while ((count = input.read(buffer)) != -1) {
                                if (Thread.currentThread().isInterrupted())
                                    throw new IOException("Import dibatalkan karena proses dihentikan");
                                total += count;
                                if (total > LIMIT) throw new IOException("Import melebihi batas 16 GiB");
                                if (total > availableBytes - (64L * 1024 * 1024))
                                    throw new IOException("Ruang penyimpanan tidak cukup. Sisakan minimal 64 MiB untuk sistem.");
                                outputStream.write(buffer, 0, count);
                            }
                        }
                    }
                }
            }
        }
    }

    private static String readText(File file) throws IOException {
        try (InputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void writeText(File file, String value) throws IOException {
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write(value);
        }
    }

    private static File findExe(File directory) {
        File[] entries = directory.listFiles();
        if (entries == null) return null;
        for (File entry : entries)
            if (entry.isFile() && entry.getName().equalsIgnoreCase("AlanWake.exe")) return entry;
        for (File entry : entries) {
            if (entry.isDirectory()) {
                File found = findExe(entry);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void remove(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) remove(child);
        }
        if (file.exists()) file.delete();
    }
}
