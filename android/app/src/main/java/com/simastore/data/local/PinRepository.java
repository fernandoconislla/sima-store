package com.simastore.data.local;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.time.Instant;

public class PinRepository {
    private final PinDatabaseHelper dbHelper;

    public PinRepository(Context context) {
        this.dbHelper = new PinDatabaseHelper(context);
    }

    public boolean hasPin(int userId) {
        if (userId <= 0) {
            return false;
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor cursor = db.query(
                PinDatabaseHelper.TABLE_PIN_SECURITY,
                new String[]{PinDatabaseHelper.COL_USER_ID},
                PinDatabaseHelper.COL_USER_ID + " = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                null
        )) {
            return cursor.moveToFirst();
        }
    }

    public void savePin(int userId, String pin) {
        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid userId");
        }
        String hash = PinHasher.sha256Hex(pin);
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(PinDatabaseHelper.COL_USER_ID, userId);
        values.put(PinDatabaseHelper.COL_PIN_HASH, hash);
        values.put(PinDatabaseHelper.COL_UPDATED_AT, Instant.now().toString());
        db.insertWithOnConflict(
                PinDatabaseHelper.TABLE_PIN_SECURITY,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
        );
    }

    public boolean verifyPin(int userId, String pin) {
        if (userId <= 0 || !PinHasher.isValidPin(pin)) {
            return false;
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor cursor = db.query(
                PinDatabaseHelper.TABLE_PIN_SECURITY,
                new String[]{PinDatabaseHelper.COL_PIN_HASH},
                PinDatabaseHelper.COL_USER_ID + " = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                null
        )) {
            if (!cursor.moveToFirst()) {
                return false;
            }
            String storedHash = cursor.getString(0);
            String candidateHash = PinHasher.sha256Hex(pin);
            return storedHash != null && storedHash.equalsIgnoreCase(candidateHash);
        }
    }
}
