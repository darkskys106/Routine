package com.nightshift.routine;

import android.content.Context;
import android.content.Intent;
import androidx.core.content.ContextCompat;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * JS-facing control surface for ForegroundTimerService. The web layer calls
 * start()/stop() exactly when it already calls its own
 * requestWakeLock()/releaseWakeLock() (workout timer or a schedule running),
 * so this plugin has no timing logic of its own — it just keeps the process
 * alive for however long the web app says it needs to.
 */
@CapacitorPlugin(name = "ForegroundTimer")
public class ForegroundTimerPlugin extends Plugin {

    @PluginMethod
    public void start(PluginCall call) {
        Context context = getContext();
        Intent intent = new Intent(context, ForegroundTimerService.class);
        intent.setAction(ForegroundTimerService.ACTION_START);
        intent.putExtra(ForegroundTimerService.EXTRA_TITLE, call.getString("title", "Night Shift Routine"));
        intent.putExtra(ForegroundTimerService.EXTRA_TEXT, call.getString("text", "Timer running"));
        ContextCompat.startForegroundService(context, intent);
        call.resolve();
    }

    @PluginMethod
    public void stop(PluginCall call) {
        Context context = getContext();
        Intent intent = new Intent(context, ForegroundTimerService.class);
        intent.setAction(ForegroundTimerService.ACTION_STOP);
        context.stopService(intent);
        call.resolve();
    }
}
