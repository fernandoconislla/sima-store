package com.simastore.data.local;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.simastore.data.model.Game;
import com.simastore.data.model.GameDetail;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** All SQLite catalog work occurs outside the main thread. */
public final class CatalogCacheAsync {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Result<T> { void onComplete(T value, Exception error); }

    private CatalogCacheAsync() {}

    public static void save(Context context, List<Game> games, Result<Boolean> cb) {
        IO.execute(() -> {
            Exception error = null;
            try { new CatalogCacheStore(context).replaceAll(games); }
            catch (Exception e) { error = e; }
            Exception failure = error;
            MAIN.post(() -> cb.onComplete(failure == null, failure));
        });
    }

    public static void search(Context context, String query, Result<List<Game>> cb) {
        IO.execute(() -> {
            List<Game> found = null;
            Exception error = null;
            try { found = new CatalogCacheStore(context).search(query); }
            catch (Exception e) { error = e; }
            List<Game> result = found;
            Exception failure = error;
            MAIN.post(() -> cb.onComplete(result, failure));
        });
    }

    public static void loadDetail(Context context, int gameId, Result<GameDetail> cb) {
        IO.execute(() -> {
            GameDetail detail = null;
            Exception error = null;
            try { detail = new CatalogCacheStore(context).findDetail(gameId); }
            catch (Exception e) { error = e; }
            GameDetail result = detail;
            Exception failure = error;
            MAIN.post(() -> cb.onComplete(result, failure));
        });
    }

    public static void saveDetail(Context context, GameDetail detail) {
        IO.execute(() -> new CatalogCacheStore(context).saveDetail(detail));
    }
}
