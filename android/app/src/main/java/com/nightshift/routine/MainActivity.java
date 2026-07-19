package com.nightshift.routine;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(ForegroundTimerPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
