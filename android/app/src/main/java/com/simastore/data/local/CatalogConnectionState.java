package com.simastore.data.local;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores only non-sensitive offline mode state; not used as a security boundary. */
public final class CatalogConnectionState {
    private static final String PREF = "sima_catalog_network";
    private static final String OFFLINE = "offline";
    private final SharedPreferences prefs;

    public CatalogConnectionState(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public boolean isOffline() { return prefs.getBoolean(OFFLINE, false); }
    public void setOffline(boolean offline) { prefs.edit().putBoolean(OFFLINE, offline).apply(); }
}
