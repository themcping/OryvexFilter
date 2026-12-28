package com.muvixo.oryvexfilter;

import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import java.util.*;
import org.json.*;

final class Store extends SQLiteOpenHelper {
  Store(Context c) {
    super(c, "oryvex_filter.db", null, 1);
  }

  public void onCreate(SQLiteDatabase db) {
    db.execSQL("CREATE TABLE samples(id INTEGER PRIMARY KEY, value TEXT NOT NULL)");
  }

  public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {}

  void add(JSONObject item) {
    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();
    try {
      ContentValues v = new ContentValues();
      v.put("value", item.toString());
      db.insertOrThrow("samples", null, v);
      db.execSQL(
          "DELETE FROM samples WHERE id <= (SELECT id FROM samples ORDER BY id DESC LIMIT 1 OFFSET"
              + " 500)");
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
  }

  void clear() {
    getWritableDatabase().delete("samples", null, null);
  }

  List<JSONObject> load() {
    List<JSONObject> rows = new ArrayList<>();
    try (Cursor c =
        getReadableDatabase().rawQuery("SELECT value FROM samples ORDER BY id DESC", null)) {
      while (c.moveToNext())
        try {
          rows.add(new JSONObject(c.getString(0)));
        } catch (JSONException ignored) {
        }
    }
    return rows;
  }
}
