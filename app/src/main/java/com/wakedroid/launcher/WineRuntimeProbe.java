package com.wakedroid.launcher;

import android.content.Context;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Device-side smoke test for the native AArch64 Wine host binary.
 * This deliberately does not invoke Proton's shell-script launchers or claim
 * that a Windows game can run.
 */
public final class WineRuntimeProbe {
    private WineRuntimeProbe() {}

    public static Result runWineHostProbe(Context context, File runtime) {
        BionicProcessLauncher.ProcessSession session = null;
        try {
            File proton = new File(runtime, "proton");
            File hostWine = new File(proton, "lib/wine/aarch64-unix/wine");
            File prefix = new File(runtime, "prefix/.wine");
            File wineLibs = new File(proton, "lib/wine");
            Map<String, String> env = new HashMap<>();
            env.put("WINEPREFIX", prefix.getAbsolutePath());
            env.put("WINEDLLPATH", wineLibs.getAbsolutePath());
            env.put("WINEARCH", "win64");
            env.put("WINEDEBUG", "warn+all,err+all");
            env.put("WINEESYNC", "0");
            env.put("WINEFSYNC", "0");

            session = BionicProcessLauncher.start(
                    context, runtime, hostWine, runtime,
                    Arrays.asList(new File(proton, "lib/wine/aarch64-unix"),
                            wineLibs, new File("/system/lib64")),
                    Arrays.asList("--version"), env);

            if (!session.waitFor(30, TimeUnit.SECONDS)) {
                session.stop();
                return new Result(false, -1,
                        "Wine host --version timed out after 30 seconds.\\n" + session.getLog());
            }
            int exit = session.waitFor();
            String log = session.getLog();
            if (exit != 0) {
                return new Result(false, exit,
                        "Wine host --version exited with code " + exit + ".\\n" + log);
            }
            return new Result(true, exit,
                    "Wine AArch64 host binary responded to --version. This is not a game-launch test.\\n" + log);
        } catch (Exception e) {
            if (session != null) session.stop();
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return new Result(false, -1, e.getClass().getSimpleName() + ": " + e.getMessage()
                    + (session == null ? "" : "\\n" + session.getLog()));
        }
    }

    public static final class Result {
        public final boolean success;
        public final int exitCode;
        public final String diagnostic;
        Result(boolean success, int exitCode, String diagnostic) {
            this.success = success;
            this.exitCode = exitCode;
            this.diagnostic = diagnostic;
        }
    }
}
