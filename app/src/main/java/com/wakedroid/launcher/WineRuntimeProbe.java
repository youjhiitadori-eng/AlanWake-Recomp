package com.wakedroid.launcher;

import android.content.Context;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Device-side Wineboot smoke test; this is not a game launch test. */
public final class WineRuntimeProbe {
    private WineRuntimeProbe() {}

    public static Result runWineboot(Context context, File runtime) {
        BionicProcessLauncher.ProcessSession session = null;
        File hostLibs = null;
        File wineLibs = null;
        Map<String, String> env = new HashMap<>();
        boolean winebootStarted = false;
        try {
            File proton = new File(runtime, "proton");
            File prefix = new File(runtime, "prefix/.wine");
            File wineboot = new File(proton, "bin/wineboot");
            hostLibs = new File(proton, "lib/wine/aarch64-unix");
            wineLibs = new File(proton, "lib/wine");
            env.put("WINEPREFIX", prefix.getAbsolutePath());
            env.put("WINELOADER", new File(proton, "bin/wine").getAbsolutePath());
            env.put("WINESERVER", new File(proton, "bin/wineserver").getAbsolutePath());
            env.put("WINEDLLPATH", wineLibs.getAbsolutePath());
            env.put("WINEARCH", "win64");
            env.put("WINEDEBUG", "warn+all,err+all");
            env.put("PATH", new File(proton, "bin").getAbsolutePath() + File.pathSeparator + "/system/bin");
            env.put("REDIRECT_EXEC__PROC_SELF_EXE", new File(proton, "bin/wine").getAbsolutePath());
            env.put("WINE_NO_DUPLICATE_EXPLORER", "1");
            env.put("WINEESYNC", "0");
            env.put("WINEFSYNC", "0");
            env.put("DISPLAY", "");

            session = BionicProcessLauncher.start(
                    context, runtime, wineboot, runtime,
                    Arrays.asList(hostLibs, wineLibs, new File("/system/lib64")),
                    Arrays.asList("-u"), env);
            winebootStarted = true;

            if (!session.waitFor(180, TimeUnit.SECONDS)) {
                session.stop();
                return new Result(false, -1, "Wineboot timed out after 180 seconds.\\n" + session.getLog());
            }
            int exit = session.waitFor();
            String log = session.getLog();
            if (exit != 0) return new Result(false, exit, "Wineboot exited with code " + exit + ".\\n" + log);
            return new Result(true, exit, "Wineboot completed successfully.\\n" + log);
        } catch (Exception e) {
            if (session != null) session.stop();
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return new Result(false, -1, e.getClass().getSimpleName() + ": " + e.getMessage()
                    + (session == null ? "" : "\\n" + session.getLog()));
        } finally {
            // wineboot may leave wineserver running on success, failure, or timeout.
            boolean interrupted = Thread.interrupted();
            if (winebootStarted) stopWineServer(context, runtime, hostLibs, wineLibs, env);
            if (interrupted) Thread.currentThread().interrupt();
        }
    }

    private static void stopWineServer(Context context, File runtime, File hostLibs,
                                       File wineLibs, Map<String, String> env) {
        BionicProcessLauncher.ProcessSession stop = null;
        try {
            stop = BionicProcessLauncher.start(
                    context, runtime, new File(runtime, "proton/bin/wineserver"),
                    runtime, Arrays.asList(hostLibs, wineLibs, new File("/system/lib64")),
                    Arrays.asList("-k"), env);
            if (!stop.waitFor(20, TimeUnit.SECONDS)) stop.stop();
        } catch (Exception ignored) {
            if (stop != null) stop.stop();
            if (ignored instanceof InterruptedException) Thread.currentThread().interrupt();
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
