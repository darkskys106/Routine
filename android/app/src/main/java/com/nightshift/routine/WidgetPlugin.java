package com.nightshift.routine;

import android.content.Intent;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Lets the web layer ask the home-screen widget to redraw immediately after
 * a routine-affecting change (checking an item, switching profiles), rather
 * than waiting for Android's own ~30-minute minimum widget update interval.
 */
@CapacitorPlugin(name = "Widget")
public class WidgetPlugin extends Plugin {

    @PluginMethod
    public void refresh(PluginCall call) {
        Intent intent = new Intent(getContext(), RoutineWidgetProvider.class);
        intent.setAction(RoutineWidgetProvider.ACTION_REFRESH);
        getContext().sendBroadcast(intent);
        call.resolve();
    }
}
