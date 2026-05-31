package com.example.chicken_run;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * Tiny SQLite store for run records: one row per finished game (score + when).
 * The game-over screen reads the best score; the table also keeps a history.
 */
public class ScoreStore extends SQLiteOpenHelper {

    private static final String DB = "chicken_run.db";
    private static final int VERSION = 1;

    public ScoreStore(Context context) {
        super(context, DB, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE runs ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "score INTEGER NOT NULL, "
                + "played_at INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        db.execSQL("DROP TABLE IF EXISTS runs");
        onCreate(db);
    }

    public void addRun(int score) {
        ContentValues v = new ContentValues();
        v.put("score", score);
        v.put("played_at", System.currentTimeMillis());
        getWritableDatabase().insert("runs", null, v);
    }

    /** Highest score ever recorded, or 0 if none yet. */
    public int best() {
        Cursor c = getReadableDatabase().rawQuery("SELECT MAX(score) FROM runs", null);
        int best = 0;
        if (c.moveToFirst() && !c.isNull(0)) best = c.getInt(0);
        c.close();
        return best;
    }
}
