package com.nightshift.routine;

import android.speech.tts.TextToSpeech;
import android.widget.Toast;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.Locale;

@CapacitorPlugin(name = "Speech")
public class SpeechPlugin extends Plugin {
    private TextToSpeech tts;

    @Override
    public void load() {
        tts = new TextToSpeech(getContext(), status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.UK);
            }
        });
    }

    @PluginMethod
    public void speak(PluginCall call) {
        String text = call.getString("value");
        if (text != null && tts != null) {
            getActivity().runOnUiThread(() -> {
                Toast.makeText(getContext(), "Speaking: " + text, Toast.LENGTH_SHORT).show();
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cap_tts");
            });
            call.resolve();
        } else {
            call.reject("Text is null or TTS not initialized");
        }
    }

    @Override
    protected void handleOnDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.handleOnDestroy();
    }
}
