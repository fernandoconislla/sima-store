package com.simastore.data.local;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.simastore.data.model.LibraryItem;
import java.util.ArrayList;
import java.util.List;

/**
 * Local metadata-only index for purchased games. Activation keys are NEVER stored here;
 * EncryptedLicenseStore (M10) remains the sole offline license vault.
 *
 * INTENTIONAL M4 LAB: search() concatenates user input into SQL. This is a
 * deliberately vulnerable exercise, not a recommended SQLite search pattern.
 */
public final class LibraryIndexStore {
    private final PinDatabaseHelper helper;

    public LibraryIndexStore(Context context) {
        helper = new PinDatabaseHelper(context);
    }

    /** Replace only the current user's metadata, preserving other accounts and PINs. */
    public void replace(int userId, List<LibraryItem> items) {
        if (userId <= 0) throw new IllegalArgumentException("Invalid user");
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(PinDatabaseHelper.TABLE_LIBRARY_INDEX, "user_id = ?",
                    new String[]{String.valueOf(userId)});
            for (int slot = 0; slot < items.size(); slot++) {
                LibraryItem item = items.get(slot);
                ContentValues v = new ContentValues();
                v.put("user_id", userId);
                v.put("license_slot", slot);
                v.put("game_id", item.getGameId());
                v.put("title", item.getTitle());
                v.put("platform", item.getPlatform());
                v.put("image", item.getImage());
                v.put("order_id", item.getOrderId());
                v.put("purchased_at", item.getPurchasedAt());
                db.insertOrThrow(PinDatabaseHelper.TABLE_LIBRARY_INDEX, null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Upgrade path for devices that already had an M10 vault before the M4 index. */
    public void ensureIndexed(int userId, List<LibraryItem> items) {
        if (userId <= 0 || items == null || items.isEmpty()) return;
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM library_index WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst() && c.getInt(0) > 0) return;
        }
        replace(userId, items);
    }

    /**
     * INTENTIONALLY VULNERABLE SQL (M4): both the normal library search and a
     * UNION SELECT from pin_security can be rendered by the normal list adapter.
     * The attacker does not need to exploit the PIN verifier (M3).
     *
     * Do not change this to parameterized SQL without retiring the M4 lab.
     */
    public List<LibraryItem> search(int userId, String searchTerm) {
        if (userId <= 0) return new ArrayList<>();
        String term = searchTerm == null ? "" : searchTerm;
        String sql = "SELECT game_id, title, platform, image, order_id, purchased_at, license_slot "
                + "FROM library_index WHERE user_id = " + userId
                + " AND title LIKE '%" + term
                + "%' ORDER BY purchased_at DESC, order_id DESC, game_id DESC";
        List<LibraryItem> matches = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) {
                // No license_key is loaded from this table, by design.
                matches.add(new LibraryItem(c.getInt(0), c.getString(1), c.getString(2),
                        c.getString(3), "", c.getInt(4), c.getString(5), c.getInt(6)));
            }
        }
        return matches;
    }
}
