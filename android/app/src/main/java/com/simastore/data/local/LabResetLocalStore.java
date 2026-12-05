package com.simastore.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Clear SIMA-owned local data AFTER the backend confirms its atomic reset. */
public final class LabResetLocalStore {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private LabResetLocalStore() {}

    public interface Callback { void onFinished(Exception error); }

    public static void clear(Context context, Callback callback) {
        Context app = context.getApplicationContext();
        IO.execute(() -> {
            Exception error = null;
            try {
                // Reset the entire client, including the saved backend address.
                SQLiteDatabase db = new PinDatabaseHelper(app).getWritableDatabase();
                try {
                    db.beginTransaction();
                    try {
                        db.delete(PinDatabaseHelper.TABLE_PIN_SECURITY, null, null);
                        db.delete(PinDatabaseHelper.TABLE_LIBRARY_INDEX, null, null);
                        db.delete(PinDatabaseHelper.TABLE_GAMES_CATALOG, null, null);
                        db.setTransactionSuccessful();
                    } finally {
                        db.endTransaction();
                    }
                } finally {
                    db.close();
                }

                File[] localFiles = app.getFilesDir().listFiles();
                if (localFiles == null) throw new IOException("Cannot list app files");
                for (File file : localFiles) {
                    if (file.isFile() &&
                            file.getName().matches("licenses_[0-9]+\\.json(\\.tmp)?")) {
                        if (!file.delete()) throw new IOException("Cannot delete " + file.getName());
                    }
                }

                for (String name : new String[]{
                        "sima_session", "sima_cart", "sima_catalog_network",
                        "sima_server_config"}) {
                    if (!app.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
                            .clear().commit()) {
                        throw new IOException("Cannot clear " + name);
                    }
                }
            } catch (Exception ex) {
                error = ex;
            }
            Exception result = error;
            MAIN.post(() -> callback.onFinished(result));
        });
    }
}
