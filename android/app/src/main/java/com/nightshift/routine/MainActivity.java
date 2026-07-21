package com.nightshift.routine;

import android.os.Bundle;
import android.webkit.WebView;
import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        registerPlugin(ForegroundTimerPlugin.class);
        registerPlugin(SpeechPlugin.class);
        registerPlugin(SystemSettingsPlugin.class);
        registerPlugin(DatabasePlugin.class);
        registerPlugin(WidgetPlugin.class);
        super.onCreate(savedInstanceState);

        ViewCompat.setOnApplyWindowInsetsListener(getBridge().getWebView(), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            float density = getResources().getDisplayMetrics().density;
            int bottomDp = Math.round(systemBars.bottom / density);
            int topDp = Math.round(systemBars.top / density);
            String script = "document.documentElement.style.setProperty('--ns-safe-bottom', '" + bottomDp + "px');" +
                    "document.documentElement.style.setProperty('--ns-safe-top', '" + topDp + "px');";
            ((WebView) view).evaluateJavascript(script, null);
            return insets;
        });
    }
}