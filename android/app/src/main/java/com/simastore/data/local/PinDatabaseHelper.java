package com.simastore.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class PinDatabaseHelper extends SQLiteOpenHelper {
    public static final String DATABASE_NAME = "sima_local.db";
    public static final int DATABASE_VERSION = 1;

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

    public PinDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_PIN_TABLE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PIN_SECURITY);
        onCreate(db);
    }
}
