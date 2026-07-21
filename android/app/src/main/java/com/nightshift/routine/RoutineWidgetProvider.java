package com.nightshift.routine;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Calendar;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Home-screen widget showing today's next unchecked routine item and a
 * completion count. Reads the same SQLite database the app's Database
 * plugin writes to (routine_data.db, table kv_store) directly -- this file
 * never touches the WebView/JS layer, it just mirrors the same day/week key
 * scheme (storageKeyFor) the app already uses so both sides agree on which
 * row holds which day's checked state.
 */
public class RoutineWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "com.nightshift.routine.action.WIDGET_REFRESH";

    private static final String[] DAYS = { "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday" };
    private static final Pattern TIME_PATTERN = Pattern.compile("^\\s*(\\d{1,2}):(\\d{2})");

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, RoutineWidgetProvider.class));
            if (ids != null && ids.length > 0) onUpdate(context, manager, ids);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context));
        }
    }

    private RemoteViews buildViews(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_routine);

        Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (launchIntent != null) {
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(context, 0, launchIntent, flags);
            views.setOnClickPendingIntent(R.id.widget_root, pi);
        }

        WidgetData data = null;
        try {
            data = loadWidgetData(context);
        } catch (Exception e) {
            data = null;
        }

        if (data == null) {
            views.setTextViewText(R.id.widget_time, "");
            views.setTextViewText(R.id.widget_title, "Open the app to get started");
            views.setTextViewText(R.id.widget_progress, "");
        } else if (data.nextTitle == null) {
            views.setTextViewText(R.id.widget_time, "");
            views.setTextViewText(R.id.widget_title, "All caught up ✅");
            views.setTextViewText(R.id.widget_progress, data.doneCount + " / " + data.total + " done · " + data.dayName);
        } else {
            views.setTextViewText(R.id.widget_time, data.nextTime);
            views.setTextViewText(R.id.widget_title, data.nextTitle);
            views.setTextViewText(R.id.widget_progress, data.doneCount + " / " + data.total + " done · " + data.dayName);
        }
        return views;
    }

    private static class WidgetData {
        String nextTime;
        String nextTitle;
        int doneCount;
        int total;
        String dayName;
    }

    private WidgetData loadWidgetData(Context context) throws Exception {
        File dbFile = context.getDatabasePath("routine_data.db");
        if (!dbFile.exists()) return null;

        SQLiteDatabase db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READONLY);
        try {
            String profilesJson = readKey(db, "routineProfiles");
            if (profilesJson == null) return null;

            JSONObject store = new JSONObject(profilesJson);
            String activeProfile = store.optString("activeProfile", "");
            JSONObject profiles = store.optJSONObject("profiles");
            JSONObject profile = profiles == null ? null : profiles.optJSONObject(activeProfile);
            JSONObject days = profile == null ? null : profile.optJSONObject("days");
            if (days == null) return null;

            Calendar now = Calendar.getInstance();
            String dayName = dayNameFor(now);
            JSONArray schedule = days.optJSONArray(dayName);
            if (schedule == null) schedule = new JSONArray();

            String checkedJson = readKey(db, storageKeyFor(dayName, activeProfile, now));
            JSONObject checked = checkedJson != null ? new JSONObject(checkedJson) : new JSONObject();

            int nowMins = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

            WidgetData data = new WidgetData();
            data.dayName = dayName;
            data.total = schedule.length();

            int done = 0;
            String nextTime = null, nextTitle = null;
            Integer bestMins = null;

            for (int i = 0; i < schedule.length(); i++) {
                JSONObject item = schedule.optJSONObject(i);
                if (item == null) continue;
                boolean isChecked = checked.optBoolean(String.valueOf(i), false);
                if (isChecked) { done++; continue; }

                Integer mins = parseStartMinutes(item.optString("time", ""));
                if (mins == null) continue;
                // Prefer the earliest unchecked item still at/after now.
                if (mins >= nowMins && (bestMins == null || mins < bestMins)) {
                    bestMins = mins;
                    nextTime = item.optString("time", "");
                    nextTitle = item.optString("title", "");
                }
            }
            if (bestMins == null) {
                // Nothing left today at/after now -- fall back to the earliest
                // unchecked item regardless of time (already behind schedule).
                for (int i = 0; i < schedule.length(); i++) {
                    JSONObject item = schedule.optJSONObject(i);
                    if (item == null) continue;
                    if (checked.optBoolean(String.valueOf(i), false)) continue;
                    nextTime = item.optString("time", "");
                    nextTitle = item.optString("title", "");
                    break;
                }
            }

            data.doneCount = done;
            data.nextTime = nextTime;
            data.nextTitle = nextTitle;
            return data;
        } finally {
            db.close();
        }
    }

    private String readKey(SQLiteDatabase db, String key) {
        Cursor c = db.query("kv_store", new String[]{"entry_value"}, "entry_key = ?", new String[]{key}, null, null, null);
        try {
            return c.moveToFirst() ? c.getString(0) : null;
        } finally {
            c.close();
        }
    }

    private static String dayNameFor(Calendar cal) {
        int dow = cal.get(Calendar.DAY_OF_WEEK); // Calendar.SUNDAY=1 .. Calendar.SATURDAY=7
        int idx = (dow + 5) % 7; // remap to Monday=0 .. Sunday=6, matching the app's own DAYS order
        return DAYS[idx];
    }

    private static String storageKeyFor(String day, String profileName, Calendar now) {
        Calendar monday = (Calendar) now.clone();
        int daysSinceMonday = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        monday.add(Calendar.DAY_OF_MONTH, -daysSinceMonday);
        String stamp = String.format("%04d-%02d-%02d",
                monday.get(Calendar.YEAR), monday.get(Calendar.MONTH) + 1, monday.get(Calendar.DAY_OF_MONTH));
        return "routine:" + stamp + ":" + profileName + ":" + day;
    }

    private static Integer parseStartMinutes(String time) {
        if (time == null) return null;
        Matcher m = TIME_PATTERN.matcher(time);
        if (!m.find()) return null;
        int h = Integer.parseInt(m.group(1));
        int mi = Integer.parseInt(m.group(2));
        if (h > 23 || mi > 59) return null;
        return h * 60 + mi;
    }
}
