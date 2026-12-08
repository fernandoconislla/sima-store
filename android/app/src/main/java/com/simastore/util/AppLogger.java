package com.simastore.util;

import android.util.Log;

import com.simastore.data.model.Game;
import com.simastore.data.model.User;

import java.util.List;
import java.util.Locale;

/**
 * Shared diagnostic logging for application events and server data.
 */
public final class AppLogger {
    public static final String TAG = "SIMA_STORE";

    private AppLogger() {}

    public static void logProfile(User user) {
        if (user == null) return;
        Log.d(TAG, "Profile loaded: user_id=" + user.getId());
        Log.d(TAG, "name=" + user.getName());
        Log.d(TAG, "email=" + user.getEmail());
        Log.d(TAG, "phone=" + user.getPhone());
        Log.d(TAG, "billing_address=" + user.getBillingAddress());
        Log.d(TAG, "date_of_birth=" + user.getDateOfBirth());
        Log.d(TAG, "last_login_ip=" + user.getLastLoginIp());
    }

    public static void logCatalog(List<Game> games) {
        if (games == null) {
            Log.d(TAG, "Catalog response: no data");
            return;
        }
        Log.d(TAG, "Catalog response: " + games.size() + " games");
        for (Game game : games) {
            if (game == null) continue;
            Log.d(TAG, String.format(Locale.US,
                    "Game: id=%d, title=%s, price=%.2f %s, image=%s",
                    game.getId(), game.getTitle(), game.getPrice(),
                    game.getCurrency(), game.getImage()));
        }
    }

    public static void logSearchResultCount(int count, boolean offline) {
        Log.d(TAG, "Catalog search: " + count
                + " results, source=" + (offline ? "local" : "server"));
    }
}
