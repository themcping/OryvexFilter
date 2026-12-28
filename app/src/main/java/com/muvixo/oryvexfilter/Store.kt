package com.muvixo.oryvexfilter

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONException
import org.json.JSONObject

class Store(context: Context) : SQLiteOpenHelper(context, "oryvex_filter.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE samples(id INTEGER PRIMARY KEY, value TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun add(item: JSONObject) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val v = ContentValues().apply { put("value", item.toString()) }
            db.insertOrThrow("samples", null, v)
            db.execSQL(
                "DELETE FROM samples WHERE id <= (SELECT id FROM samples ORDER BY id DESC LIMIT 1 OFFSET 500)"
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clear() {
        writableDatabase.delete("samples", null, null)
    }

    fun load(): List<JSONObject> {
        val rows = ArrayList<JSONObject>()
        readableDatabase.rawQuery("SELECT value FROM samples ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) {
                try {
                    rows.add(JSONObject(c.getString(0)))
                } catch (_: JSONException) {
                }
            }
        }
        return rows
    }
}
