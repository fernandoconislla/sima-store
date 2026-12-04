package com.simastore.data.local;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.simastore.data.model.Game;
import com.simastore.data.model.GameDetail;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * Last complete online catalog, stored beside pin_security in sima_local.db.
 * M4 intentionally concatenates OFFLINE search input to demonstrate SQLi.
 * Never store license keys or a user's purchase ownership in this table.
 */
public final class CatalogCacheStore {
    private final PinDatabaseHelper helper;

    public CatalogCacheStore(Context context) {
        helper = new PinDatabaseHelper(context);
    }

    /** Replace complete snapshot only, never filtered API results. */
    public void replaceAll(List<Game> games) {
        if (games == null) throw new IllegalArgumentException("Missing catalog");
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            // Retain previously fetched descriptions while refreshing metadata.
            Map<Integer, String[]> detailCache = new HashMap<>();
            try (Cursor previous = db.rawQuery(
                    "SELECT game_id,description,platform FROM games_catalog", null)) {
                while (previous.moveToNext()) {
                    detailCache.put(previous.getInt(0),
                            new String[]{previous.getString(1), previous.getString(2)});
                }
            }
            db.delete(PinDatabaseHelper.TABLE_GAMES_CATALOG, null, null);
            for (Game game : games) {
                ContentValues values = new ContentValues();
                values.put("game_id", game.getId());
                values.put("title", game.getTitle());
                values.put("price", game.getPrice());
                values.put("currency", game.getCurrency());
                values.put("image", game.getImage());
                String[] existingDetail = detailCache.get(game.getId());
                if (existingDetail != null) {
                    values.put("description", existingDetail[0]);
                    values.put("platform", existingDetail[1]);
                }
                db.insertOrThrow(PinDatabaseHelper.TABLE_GAMES_CATALOG, null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public boolean hasSnapshot() {
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM games_catalog", null)) {
            return cursor.moveToFirst() && cursor.getInt(0) > 0;
        }
    }

    /** Store an already-fetched detail without changing any catalog entry's ownership. */
    public void saveDetail(GameDetail detail) {
        ContentValues values = new ContentValues();
        values.put("description", detail.getDescription());
        values.put("platform", detail.getPlatform());
        helper.getWritableDatabase().update(PinDatabaseHelper.TABLE_GAMES_CATALOG,
                values, "game_id = ?", new String[]{String.valueOf(detail.getId())});
    }

    /** Offline details come from SQLite; only browsing is allowed, no purchase. */
    public GameDetail findDetail(int gameId) {
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(
                "SELECT game_id,title,price,currency,image,description,platform "
                        + "FROM games_catalog WHERE game_id = ?",
                new String[]{String.valueOf(gameId)})) {
            if (!cursor.moveToFirst()) return null;
            return new GameDetail(cursor.getInt(0), cursor.getString(1),
                    cursor.getDouble(2), cursor.getString(3), cursor.getString(4),
                    cursor.getString(5), cursor.getString(6));
        }
    }

    /**
     * INTENTIONAL M4 SQL INJECTION. Do not parameterize this search.
     * Its 5-column UNION result can show a PIN hash in a game title.
     * The hash belongs to the current user's local pin_security record.
     */
    public List<Game> search(String searchTerm) {
        String term = searchTerm == null ? "" : searchTerm;
        String sql = "SELECT game_id,title,price,currency,image FROM games_catalog "
                + "WHERE title LIKE '%" + term + "%' ORDER BY game_id";
        List<Game> games = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                games.add(new Game(cursor.getInt(0), cursor.getString(1),
                        cursor.getDouble(2), cursor.getString(3), cursor.getString(4)));
            }
        }
        return games;
    }
}
