package com.simastore.security;

import android.content.Context;
import android.util.Log;
import com.scottyab.rootbeer.RootBeer;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

/** M7 lab: one bypassable client-side decision, used only by ProfileActivity. */
public final class RootDetector {
    public static final String TAG = "SIMA_M7";
    private RootDetector() {}

    /** Runs blocking disk/process/JNI operations; invoke from a worker thread. */
    public static boolean isRooted(Context context) {
        RootBeer beer = new RootBeer(context.getApplicationContext());
        beer.setLogging(false);

        boolean management = probe("root_management_apps", beer::detectRootManagementApps);
        boolean dangerousApps = probe("dangerous_apps", beer::detectPotentiallyDangerousApps);
        boolean cloak = probe("root_cloaking_apps", beer::detectRootCloakingApps);
        boolean su = probe("su_binary", beer::checkForSuBinary);
        boolean suPath = probe("su_on_path", beer::checkSuExists);
        boolean magisk = probe("magisk_binary", beer::checkForMagiskBinary);
        boolean busybox = probe("busybox_binary", beer::checkForBusyBoxBinary);
        boolean props = probe("dangerous_props", beer::checkForDangerousProps);
        boolean writable = probe("rw_system_paths", beer::checkForRWPaths);
        boolean testKeys = probe("firmware_test_keys", beer::detectTestKeys);
        boolean nativeSu = probe("native_su", beer::checkForRootNative);

        String build = getProp("ro.build.type");
        String debug = getProp("ro.debuggable");
        String adb = getProp("service.adb.root");
        boolean adbRoot = hasAdbRootEvidence(build, debug, adb);
        Log.d(TAG, "signal:build_userdebug=" + "userdebug".equals(build));
        Log.d(TAG, "signal:ro_debuggable=" + "1".equals(debug));
        Log.d(TAG, "signal:service_adb_root=" + "1".equals(adb));
        Log.d(TAG, "check:emulator_adb_root=" + adbRoot);

        boolean rooted = management || dangerousApps || cloak || su || suPath
                || magisk || busybox || props || writable || testKeys || nativeSu || adbRoot;
        Log.d(TAG, "rooted=" + rooted);
        return rooted;
    }

    static boolean hasAdbRootEvidence(String buildType, String debuggable, String adbRoot) {
        // Debuggable/userdebug alone are development signals, not actual root.
        return "1".equals(adbRoot)
                && ("userdebug".equals(buildType) || "eng".equals(buildType)
                || "1".equals(debuggable));
    }

    private interface Probe { boolean check(); }
    private static boolean probe(String name, Probe check) {
        try {
            boolean found = check.check();
            Log.d(TAG, "check:" + name + "=" + found);
            return found;
        } catch (RuntimeException | LinkageError error) {
            Log.w(TAG, "check:" + name + "=unavailable (" +
                    error.getClass().getSimpleName() + ")");
            return false;
        }
    }

    private static String getProp(String name) {
        Process process = null;
        try {
            process = new ProcessBuilder("getprop", name).redirectErrorStream(true).start();
            String value;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                value = reader.readLine();
            }
            if (!process.waitFor(2, TimeUnit.SECONDS)) return "";
            return value == null ? "" : value.trim();
        } catch (IOException e) {
            Log.d(TAG, "property_unavailable:" + name);
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        } finally {
            if (process != null) process.destroy();
        }
    }
}
