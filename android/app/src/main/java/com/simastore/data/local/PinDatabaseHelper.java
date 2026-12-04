package com.simastore.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class PinDatabaseHelper extends SQLiteOpenHelper {
    public static final String DATABASE_NAME = "sima_local.db";
    public static final int DATABASE_VERSION = 4;

    public static final String TABLE_PIN_SECURITY = "pin_security";
    public static final String COL_USER_ID = "user_id";
    public static final String COL_PIN_HASH = "pin_hash";
    public static final String COL_UPDATED_AT = "updated_at";

    private static final String SQL_CREATE_PIN_TABLE =
            "CREATE TABLE IF NOT EXISTS " + TABLE_PIN_SECURITY + " ("
                    + COL_USER_ID + " INTEGER PRIMARY KEY, "
                    + COL_PIN_HASH + " TEXT NOT NULL, "
                    + COL_UPDATED_AT + " TEXT NOT NULL"
                    + ")";

    public static final String TABLE_LIBRARY_INDEX = "library_index";
    public static final String TABLE_GAMES_CATALOG = "games_catalog";
    private static final String SQL_CREATE_CATALOG =
            "CREATE TABLE IF NOT EXISTS games_catalog ("
                    + "game_id INTEGER PRIMARY KEY,"
                    + "title TEXT NOT NULL,"
                    + "price REAL NOT NULL,"
                    + "currency TEXT NOT NULL,"
                    + "image TEXT NOT NULL,"
                    + "description TEXT NOT NULL DEFAULT '',"
                    + "platform TEXT NOT NULL DEFAULT 'PC'"
                    + ")";


    private static final String SQL_CREATE_LIBRARY_INDEX =
            "CREATE TABLE IF NOT EXISTS library_index ("
            + "user_id INTEGER NOT NULL,"
            + "license_slot INTEGER NOT NULL,"
            + "game_id INTEGER NOT NULL,"
            + "title TEXT NOT NULL,"
            + "platform TEXT NOT NULL,"
            + "image TEXT NOT NULL,"
            + "order_id INTEGER NOT NULL,"
            + "purchased_at TEXT NOT NULL,"
            + "PRIMARY KEY(user_id, license_slot))";

    public PinDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_PIN_TABLE);
        db.execSQL(SQL_CREATE_LIBRARY_INDEX);
        db.execSQL(SQL_CREATE_CATALOG);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Migrate existing installs in place; NEVER delete an existing PIN hash.
        if (oldVersion < 2) db.execSQL(SQL_CREATE_LIBRARY_INDEX);
        if (oldVersion < 3) db.execSQL(SQL_CREATE_CATALOG);
        if (oldVersion < 4) {
            // This is only a derived metadata index, rebuilt from encrypted vault.
            // Never drop pin_security or games_catalog during this migration.
            db.execSQL("DROP TABLE IF EXISTS library_index");
            db.execSQL(SQL_CREATE_LIBRARY_INDEX);
        }
    }
}
