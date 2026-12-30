package com.wakedroid.launcher;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Starts an Android/Bionic AArch64 ELF through Android's dynamic linker.
 *
 * This is deliberately not wired to Play yet: the pinned Wine component,
 * FEXCore, library closure and display backend must be validated first.
 */
public final class BionicProcessLauncher {
    private static final String LINKER64 = "/system/bin/linker64";
    private static final int MAX_LOG_CHARS = 64 * 1024;

    private BionicProcessLauncher() {}

    public static ProcessSession start(
            Context context,
            File runtimeRoot,
            File executable,
            File workingDirectory,
            List<File> libraryDirectories,
            List<String> arguments,
            Map<String, String> environment) throws IOException {

        File privateRoot = context.getFilesDir().getCanonicalFile();
        File root = requireInside(privateRoot, runtimeRoot, "runtime root");
        File binary = requireInside(root, executable, "executable");
        File cwd = requireInside(privateRoot, workingDirectory, "working directory");
        if (!binary.isFile() || !binary.canRead()) {
            throw new IOException("Runtime executable is missing or unreadable: " + binary);
        }
        if (!cwd.isDirectory()) throw new IOException("Working directory is missing: " + cwd);
        verifyAarch64Elf(binary);

        File linker = new File(LINKER64);
        if (!linker.isFile() || !linker.canExecute()) {
            throw new IOException("Android linker64 is unavailable on this device");
        }

        List<String> command = new ArrayList<>();
        command.add(LINKER64);
        // Launch the canonical path that was validated above. Using the caller's
        // possibly-relative path here could make ProcessBuilder resolve a different
        // file from its working directory after validation.
        command.add(binary.getAbsolutePath());
        if (arguments != null) command.addAll(arguments);

        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(cwd);
        builder.redirectErrorStream(true);

        StringBuilder ldPath = new StringBuilder();
        if (libraryDirectories != null) {
            for (File dir : libraryDirectories) {
                File lib = requireLibraryDirectory(root, dir);
                if (!lib.isDirectory()) throw new IOException("Library directory missing: " + lib);
                if (ldPath.length() > 0) ldPath.append(File.pathSeparator);
                ldPath.append(lib.getAbsolutePath());
            }
        }
        if (ldPath.length() == 0) throw new IOException("At least one verified runtime library directory is required");

        Map<String, String> env = builder.environment();
        env.clear();
        env.put("ANDROID_ROOT", "/system");
        env.put("ANDROID_DATA", "/data");
        env.put("PATH", "/system/bin");
        env.put("LD_LIBRARY_PATH", ldPath.toString());
        env.put("HOME", new File(root, "home").getAbsolutePath());
        env.put("TMPDIR", new File(root, "tmp").getAbsolutePath());
        if (environment != null) {
            for (Map.Entry<String, String> entry : environment.entrySet()) {
                String key = entry.getKey();
                if (key == null || !key.matches("[A-Z0-9_]+") ||
                        key.equals("LD_LIBRARY_PATH") || key.equals("LD_PRELOAD") ||
                        key.equals("HOME") || key.equals("TMPDIR")) {
                    throw new IOException("Rejected reserved/invalid runtime environment key: " + key);
                }
                if (entry.getValue() == null || entry.getValue().indexOf('\0') >= 0) {
                    throw new IOException("Invalid environment value for " + key);
                }
                if (key.equals("PATH") || key.equals("WINELOADER") || key.equals("WINESERVER") ||
                        key.equals("WINEPREFIX") || key.equals("WINEDLLPATH") ||
                        key.equals("FONTCONFIG_PATH") || key.equals("ANDROID_SYSVSHM_SERVER") ||
                        key.equals("WAKE_X11_SOCKET") || key.equals("REDIRECT_EXEC__PROC_SELF_EXE")) {
                    validateRuntimePathValue(root, entry.getValue(), key.equals("PATH"));
                }
                env.put(key, entry.getValue());
            }
        }

        File home = new File(root, "home");
        File tmp = new File(root, "tmp");
        if ((!home.isDirectory() && !home.mkdirs()) || (!tmp.isDirectory() && !tmp.mkdirs())) {
            throw new IOException("Cannot create runtime HOME/TMPDIR");
        }

        Process process = builder.start();
        return new ProcessSession(process);
    }

    private static File requireLibraryDirectory(File root, File candidate) throws IOException {
        if (candidate == null) throw new IOException("Missing library directory");
        File canonical = candidate.getCanonicalFile();
        File systemLib64 = new File("/system/lib64").getCanonicalFile();
        if (canonical.equals(systemLib64)) return canonical;
        return requireInside(root, canonical, "library directory");
    }

    private static void validateRuntimePathValue(File root, String value, boolean allowSystemBin) throws IOException {
        String[] parts = value.split(java.util.regex.Pattern.quote(File.pathSeparator), -1);
        for (String part : parts) {
            if (part.isEmpty()) continue;
            File path = new File(part).getCanonicalFile();
            boolean inside = path.equals(root) || path.getPath().startsWith(root.getPath() + File.separator);
            boolean systemBin = allowSystemBin && path.equals(new File("/system/bin").getCanonicalFile());
            if (!inside && !systemBin) throw new IOException("Runtime environment path escapes allowed roots: " + part);
        }
    }

    private static File requireInside(File root, File candidate, String label) throws IOException {
        if (candidate == null) throw new IOException("Missing " + label);
        File canonical = candidate.getCanonicalFile();
        String prefix = root.getPath() + File.separator;
        if (!canonical.equals(root) && !canonical.getPath().startsWith(prefix)) {
            throw new IOException(label + " escapes app-private storage");
        }
        return canonical;
    }

    private static void verifyAarch64Elf(File file) throws IOException {
        // Read enough of the ELF header to validate both its identity and type
        // before handing it to Android's linker.
        byte[] header = new byte[24];
        try (FileInputStream in = new FileInputStream(file)) {
            int offset = 0;
            while (offset < header.length) {
                int count = in.read(header, offset, header.length - offset);
                if (count < 0) throw new IOException("Truncated ELF header: " + file.getName());
                offset += count;
            }
        }
        int type = (header[16] & 0xff) | ((header[17] & 0xff) << 8);
        int machine = (header[18] & 0xff) | ((header[19] & 0xff) << 8);
        int version = (header[20] & 0xff) | ((header[21] & 0xff) << 8) |
                ((header[22] & 0xff) << 16) | ((header[23] & 0xff) << 24);
        if (header[0] != 0x7f || header[1] != 'E' || header[2] != 'L' ||
                header[3] != 'F' || header[4] != 2 || header[5] != 1 ||
                header[6] != 1 || (type != 2 && type != 3) || machine != 183 || version != 1) {
            throw new IOException("Expected valid little-endian AArch64 ELF64 executable/shared object: "
                    + file.getName());
        }
    }

    public static final class ProcessSession {
        private final Process process;
        private final StringBuilder output = new StringBuilder();
        private final Thread reader;

        private ProcessSession(Process process) {
            this.process = process;
            reader = new Thread(() -> drain(process), "WakeDroid-runtime-log");
            reader.setDaemon(true);
            reader.start();
        }

        private void drain(Process child) {
            // Read bounded chunks: readLine() can allocate an unbounded string when a
            // noisy child writes without newlines. Keep only the diagnostic tail.
            try (InputStreamReader in = new InputStreamReader(
                    child.getInputStream(), StandardCharsets.UTF_8)) {
                char[] chunk = new char[4096];
                int count;
                while ((count = in.read(chunk, 0, chunk.length)) != -1) {
                    synchronized (output) {
                        output.append(chunk, 0, count);
                        if (output.length() > MAX_LOG_CHARS) {
                            output.delete(0, output.length() - MAX_LOG_CHARS);
                        }
                    }
                }
            } catch (IOException e) {
                appendLog("Log reader: " + e.getMessage());
            }
        }

        private void appendLog(String line) {
            synchronized (output) {
                output.append(line).append('\n');
                if (output.length() > MAX_LOG_CHARS) output.delete(0, output.length() - MAX_LOG_CHARS);
            }
        }

        public boolean isAlive() { return process.isAlive(); }
        public int waitFor() throws InterruptedException {
            int code = process.waitFor();
            reader.join(1000);
            return code;
        }
        public boolean waitFor(long timeout, java.util.concurrent.TimeUnit unit) throws InterruptedException {
            boolean finished = process.waitFor(timeout, unit);
            if (finished) reader.join(1000);
            return finished;
        }

        public String getLog() {
            synchronized (output) { return output.toString(); }
        }

        public void stop() {
            process.destroy();
            try {
                if (!process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS);
                }
                reader.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
            }
        }
    }
}
