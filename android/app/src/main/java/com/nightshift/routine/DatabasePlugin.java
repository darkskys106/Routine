package com.nightshift.routine;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.util.Iterator;

@CapacitorPlugin(name = "Database")
public class DatabasePlugin extends Plugin {
    private static final String DB_NAME = "routine_data.db";
    private static final int DB_VERSION = 1;

    private SQLiteOpenHelper dbHelper;

    @Override
    public void load() {
        dbHelper = new SQLiteOpenHelper(getContext(), DB_NAME, null, DB_VERSION) {
            @Override
            public void onCreate(SQLiteDatabase db) {
                db.execSQL("CREATE TABLE IF NOT EXISTS kv_store (key TEXT PRIMARY KEY, value TEXT)");
            }

            @Override
            public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            }
        };
    }

    @PluginMethod
    public void set(PluginCall call) {
        String key = call.getString("key");
        String value = call.getString("value");
        if (key == null || value == null) {
            call.reject("Key or value missing");
            return;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("key", key);
        values.put("value", value);
        db.replace("kv_store", null, values);
        call.resolve();
    }

    @PluginMethod
    public void get(PluginCall call) {
        String key = call.getString("key");
        if (key == null) {
            call.reject("Key missing");
            return;
        }

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query("kv_store", new String[]{"value"}, "key = ?", new String[]{key}, null, null, null);
        
        JSObject ret = new JSObject();
        if (cursor.moveToFirst()) {
            ret.put("value", cursor.getString(0));
        } else {
            ret.put("value", null);
        }
        cursor.close();
        call.resolve(ret);
    }

    @PluginMethod
    public void getAllKeys(PluginCall call) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query("kv_store", new String[]{"key"}, null, null, null, null, null);
        
        JSArray keys = new JSArray();
        while (cursor.moveToNext()) {
            keys.put(cursor.getString(0));
        }
        cursor.close();
        
        JSObject ret = new JSObject();
        ret.put("keys", keys);
        call.resolve(ret);
    }

    @PluginMethod
    public void remove(PluginCall call) {
        String key = call.getString("key");
        if (key == null) {
            call.reject("Key missing");
            return;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete("kv_store", "key = ?", new String[]{key});
        call.resolve();
    }
}
