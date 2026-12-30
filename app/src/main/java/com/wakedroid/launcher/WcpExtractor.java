package com.wakedroid.launcher;

import android.system.Os;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream;
import org.apache.commons.compress.compressors.zstandard.ZstdCompressorInputStream;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Safe extractor for upstream XZ/Zstandard-compressed tar WCP components. */
final class WcpExtractor {
    enum Compression { XZ, ZSTD }
    private static final long MAX_EXPANDED_BYTES = 2L * 1024 * 1024 * 1024;
    private static final int MAX_ENTRIES = 150000;

    private WcpExtractor() {}

    static void extract(File archive, File destination, Compression compression) throws IOException {
        if (!archive.isFile()) throw new IOException("WCP archive missing: " + archive);
        if (destination.exists()) deleteTree(destination);
        if (!destination.mkdirs()) throw new IOException("Cannot create extraction directory");
        File root = destination.getCanonicalFile();
        String rootPath = root.getPath();
        Set<String> seen = new HashSet<>();
        List<Link> links = new ArrayList<>();
        long expanded = 0;
        int count = 0;

        try (InputStream raw = new BufferedInputStream(new FileInputStream(archive), 128 * 1024);
             InputStream decoded = compression == Compression.XZ
                     ? new XZCompressorInputStream(raw)
                     : new ZstdCompressorInputStream(raw);
             TarArchiveInputStream tar = new TarArchiveInputStream(decoded)) {
            TarArchiveEntry entry;
            byte[] buffer = new byte[64 * 1024];
            while ((entry = tar.getNextTarEntry()) != null) {
                if (++count > MAX_ENTRIES) throw new IOException("WCP has too many entries");
                String name = entry.getName();
                Path relative = safeRelative(name);
                if (relative.getNameCount() == 0) continue;
                File output = new File(root, relative.toString()).getCanonicalFile();
                if (!output.getPath().startsWith(rootPath + File.separator))
                    throw new IOException("WCP path escapes destination: " + name);
                String normalized = relative.toString();
                if (!seen.add(normalized)) throw new IOException("Duplicate WCP entry: " + name);

                if (entry.isDirectory()) {
                    if (!output.mkdirs() && !output.isDirectory()) throw new IOException("Cannot create " + output);
                } else if (entry.isSymbolicLink()) {
                    String target = entry.getLinkName();
                    if (target == null || target.isEmpty()
                            || target.indexOf('\0') >= 0 || target.indexOf('\\') >= 0)
                        throw new IOException("Invalid WCP symlink target: " + name);
                    Path targetPath = Paths.get(target);
                    if (targetPath.isAbsolute()) continue; // Drop upstream machine-specific absolute drive mappings.
                    Path resolved = output.getParentFile().toPath().resolve(targetPath).normalize();
                    if (!resolved.startsWith(root.toPath())) throw new IOException("Symlink escapes WCP root: " + name);
                    links.add(new Link(output, target));
                } else if (entry.isLink()) {
                    throw new IOException("Hard links are not supported in WCP: " + name);
                } else if (entry.isFile()) {
                    long declaredSize = entry.getSize();
                    if (declaredSize < 0 || declaredSize > MAX_EXPANDED_BYTES - expanded)
                        throw new IOException("WCP expands beyond 2 GiB limit or has an invalid entry size");
                    File parent = output.getParentFile();
                    if (!parent.mkdirs() && !parent.isDirectory()) throw new IOException("Cannot create " + parent);
                    long written = 0;
                    try (FileOutputStream out = new FileOutputStream(output)) {
                        int n;
                        while ((n = tar.read(buffer)) != -1) {
                            written += n;
                            if (written > declaredSize || written > MAX_EXPANDED_BYTES - expanded)
                                throw new IOException("WCP entry exceeded its declared or global size limit: " + name);
                            out.write(buffer, 0, n);
                        }
                    }
                    if (written != declaredSize)
                        throw new IOException("Truncated WCP entry: " + name);
                    expanded += written;
                    try { Os.chmod(output.getAbsolutePath(), entry.getMode() & 0777); }
                    catch (Exception ignored) { output.setExecutable((entry.getMode() & 0111) != 0, true); }
                } else {
                    throw new IOException("Unsupported WCP entry type: " + name);
                }
            }
        } catch (Exception e) {
            deleteTree(destination);
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("WCP extraction failed: " + e.getMessage(), e);
        }

        // Create symlinks only after regular files, preventing archive entries from
        // redirecting later extraction writes outside the destination.
        try {
            for (Link link : links) {
                File parent = link.path.getParentFile();
                if (!parent.mkdirs() && !parent.isDirectory())
                    throw new IOException("Cannot create symlink parent: " + parent);
                Os.symlink(link.target, link.path.getAbsolutePath());
            }
        } catch (Exception e) {
            try { deleteTree(destination); } catch (IOException cleanup) { e.addSuppressed(cleanup); }
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("Cannot create WCP symlink", e);
        }
    }

    private static Path safeRelative(String raw) throws IOException {
        if (raw == null || raw.isEmpty()) throw new IOException("Empty WCP entry path");
        if (raw.indexOf('\0') >= 0 || raw.indexOf('\\') >= 0)
            throw new IOException("Invalid WCP entry path characters: " + raw);
        Path path = Paths.get(raw);
        if (path.isAbsolute()) throw new IOException("Absolute WCP path rejected: " + raw);
        for (Path part : path) if (part.toString().equals("..")) throw new IOException("Parent traversal rejected: " + raw);
        Path normalized = path.normalize();
        if (normalized.startsWith("..")) throw new IOException("WCP path traversal rejected: " + raw);
        return normalized;
    }

    static void deleteTree(File file) throws IOException {
        if (!file.exists() && !java.nio.file.Files.isSymbolicLink(file.toPath())) return;
        if (java.nio.file.Files.isSymbolicLink(file.toPath())) {
            if (!file.delete()) throw new IOException("Cannot remove symlink " + file);
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) throw new IOException("Cannot list " + file);
            for (File child : children) deleteTree(child);
        }
        if (!file.delete()) throw new IOException("Cannot delete " + file);
    }

    private static final class Link {
        final File path;
        final String target;
        Link(File path, String target) { this.path = path; this.target = target; }
    }
}
