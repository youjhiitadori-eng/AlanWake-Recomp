package com.wakedroid.launcher;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Validates an already-running app-private X11/SHM endpoint and builds the
 * environment for a Wine process. This class does not implement or start an
 * X server or the SysV shared-memory service.
 */
public final class X11Environment {
    private X11Environment() {}

    public static final class Endpoints {
        public final String display;
        public final File x11Socket;
        public final File shmSocket;

        public Endpoints(String display, File x11Socket, File shmSocket) {
            if (display == null || !display.matches(":[0-9]{1,3}")) {
                throw new IllegalArgumentException("Invalid local X11 display");
            }
            if (x11Socket == null || shmSocket == null) {
                throw new IllegalArgumentException("Missing X11/SHM socket path");
            }
            this.display = display;
            this.x11Socket = x11Socket;
            this.shmSocket = shmSocket;
        }
    }

    /** Connects to both endpoints; never starts Wine. */
    public static void requireReady(Endpoints endpoints, int timeoutMs) throws IOException {
        if (endpoints == null) {
            throw new IOException("Missing X11/SHM endpoint configuration");
        }
        if (timeoutMs < 1 || timeoutMs > 10_000) {
            throw new IllegalArgumentException("Timeout must be 1..10000 ms");
        }
        requireSocket(endpoints.x11Socket, "X11");
        requireSocket(endpoints.shmSocket, "SysV SHM");
    }

    private static void requireSocket(File path, String label) throws IOException {
        // A filesystem Unix-domain socket is not a regular file. File.isFile()
        // returns false for socket nodes on Android/Linux, so checking it here
        // would reject every real X11/SHM endpoint before attempting connect.
        if (path == null || !path.exists() || path.isDirectory()) {
            throw new IOException(label + " socket is missing: " + path);
        }
        LocalSocket socket = new LocalSocket();
        try {
            socket.connect(new LocalSocketAddress(path.getAbsolutePath(),
                    LocalSocketAddress.Namespace.FILESYSTEM));
        } catch (IOException e) {
            throw new IOException(label + " endpoint is not accepting connections: " + path, e);
        } finally {
            try { socket.close(); } catch (IOException ignored) { }
        }
    }

    /** Environment entries to merge into BionicProcessLauncher for Wine. */
    public static Map<String, String> wineEnvironment(Endpoints endpoints) {
        Map<String, String> env = new HashMap<>();
        env.put("DISPLAY", endpoints.display);
        env.put("ANDROID_SYSVSHM_SERVER", endpoints.shmSocket.getAbsolutePath());
        env.put("WAKE_X11_SOCKET", endpoints.x11Socket.getAbsolutePath());
        return env;
    }
}
