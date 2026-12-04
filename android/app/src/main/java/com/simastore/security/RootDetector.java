package com.simastore.security;

import java.io.File;

/** Intentionally bypassable, client-side root check. Only ProfileActivity uses it. */
public final class RootDetector {
    private RootDetector() {}

    public static boolean isRooted() {
        String[] paths = {"/system/xbin/su", "/system/bin/su", "/sbin/su", "/su/bin/su"};
        for (String path : paths) {
            if (new File(path).exists()) return true;
        }
        return false;
    }
}
