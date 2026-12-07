package com.simastore.data.local;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.model.LibraryItem;
import com.simastore.ui.GameCoverLoader;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Sync a user's licensed games to the deliberately weak local M10 vault. */
public final class LicenseSync {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface SaveCallback { void onSaved(boolean success); }
    public static void save(Context context, int userId, List<LibraryItem> items, SaveCallback callback) {
        Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            boolean success;
            try {
                new EncryptedLicenseStore(app).save(userId, items);
                new LibraryIndexStore(app).replace(userId, items);
                success = true;
            }
            catch (Exception ex) { success = false; }
            boolean result = success;
            if (callback != null) MAIN.post(() -> callback.onSaved(result));
        });
    }

    public interface ReadCallback { void onLoaded(List<LibraryItem> items); }

    public static void load(Context context, int userId, ReadCallback callback) {
        Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            List<LibraryItem> records;
            try {
                records = new EncryptedLicenseStore(app).read(userId);
                new LibraryIndexStore(app).ensureIndexed(userId, records);
            }
            catch (Exception ex) { records = null; }
            List<LibraryItem> result = records;
            MAIN.post(() -> callback.onLoaded(result));
        });
    }

    public interface SearchCallback {
        void onResults(List<LibraryItem> items, String error);
    }

    public static void search(Context context, int userId, String query, SearchCallback callback) {
        Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            List<LibraryItem> result = null;
            String error = null;
            try { result = new LibraryIndexStore(app).search(userId, query); }
            catch (Exception ex) { error = ex.getMessage(); }
            final List<LibraryItem> matches = result;
            final String failure = error;
            MAIN.post(() -> callback.onResults(matches, failure));
        });
    }

    public static void fetch(Context context, ApiClient client, String token, int userId) {
        if (userId <= 0 || token == null || token.isEmpty()) return;
        client.getLibrary(token, new ApiCallback<>() {
            @Override public void onSuccess(List<LibraryItem> result) {
                GameCoverLoader.prefetchLibrary(context, result);
                save(context, userId, result, null);
            }
            @Override public void onError(ApiException error) { /* keep last valid offline snapshot */ }
        });
    }
}
