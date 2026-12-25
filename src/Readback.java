package io.github.callmebakugo.leaftranslate;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.widget.ImageButton;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/** Foreground, user-initiated playback. All state changes run on the main thread. */
final class Readback {
    private final MainActivity activity;
    private final ImageButton speaker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final String script;
    private final Runnable poll = () -> inspect(false);
    private TextToSpeech engine;
    private boolean automatic, initializing, playing;
    private int session, utterance;
    private String previous, candidate;

    Readback(MainActivity owner, ImageButton button) {
        activity = owner;
        speaker = button;
        StringBuilder source = new StringBuilder();
        try (BufferedReader input = new BufferedReader(new InputStreamReader(
                owner.getResources().openRawResource(R.raw.translation), StandardCharsets.UTF_8))) {
            String line;
            while ((line = input.readLine()) != null) source.append(line).append('\n');
        } catch (IOException e) {
            source.setLength(0);
        }
        script = source.toString();
    }

    boolean isAutomatic() { return automatic; }

    void toggleAutomatic() {
        if (automatic) {
            close();
            activity.message("Auto-read off");
        } else request(true);
    }

    void tap() {
        if (playing) stop();
        else request(false);
    }

    private void request(boolean auto) {
        if (activity.translator() == null) {
            activity.message("Open a text translation first.");
            return;
        }
        if (initializing) return;
        if (engine != null && !auto) {
            inspect(true);
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle(auto ? "Read translations automatically?" : "Read translation aloud?")
                .setMessage("Android may fall back to another speech engine if your preferred engine is unavailable. "
                        + "The selected engine will receive the translated text. Leaf only uses voices marked as installed and offline. "
                        + "Continue only if you trust your installed speech engines.\n\n"
                        + (auto ? "Allow this for each completed translation until you leave this screen or turn off auto-read?"
                                : "Allow this when you tap the speaker until you leave this screen? Tap again to stop playback."))
                .setNegativeButton("Cancel", null)
                .setPositiveButton(auto ? "Enable" : "Read aloud",
                        (dialog, which) -> begin(auto)).show();
    }

    private void begin(boolean auto) {
        if (activity.translator() == null) return;
        if (auto) {
            automatic = true;
            activity.message("Auto-read on until you leave this screen");
        }
        int id = session;
        if (engine != null) {
            main.postDelayed(poll, 300);
            updateButton();
            return;
        }
        initializing = true;
        engine = new TextToSpeech(activity.getApplicationContext(), result -> main.post(() -> {
            if (id != session) return;
            initializing = false;
            if (result != TextToSpeech.SUCCESS) {
                close();
                activity.message("Choose an offline engine in Android’s Text-to-speech output settings.");
                return;
            }
            engine.setOnUtteranceProgressListener(new Progress());
            updateButton();
            main.postDelayed(() -> { if (id == session) inspect(!auto); }, 250);
        }));
    }

    private void inspect(boolean manual) {
        Browser browser = activity.translator();
        if (browser == null || engine == null || initializing || (!manual && !automatic)) return;
        if (script.isEmpty()) {
            close();
            activity.message("Readback is unavailable.");
            return;
        }
        if (!browser.hasWindowFocus()) {
            if (!manual) schedule();
            return;
        }
        int id = session;
        browser.evaluateJavascript(script, data -> {
            if (session != id || activity.translator() != browser) return;
            if (!manual) schedule();
            if (!browser.hasWindowFocus()) return;
            if (data == null || "null".equals(data) || data.length() > 195000) {
                previous = candidate = null;
                if (manual) activity.message("Wait for a completed text translation.");
                return;
            }
            if (!manual) {
                if (data.equals(previous)) { candidate = null; return; }
                if (!data.equals(candidate)) {
                    candidate = data;
                    return;
                }
            }
            try {
                JSONArray values = new JSONArray(data);
                if (values.length() != 3) throw new JSONException("Unexpected result");
                String label = values.getString(0);
                String lang = values.getString(1);
                String text = values.getString(2);
                if (label.length() > 80 || lang.length() > 24 || text.isEmpty() || text.length() > 32000)
                    throw new JSONException("Invalid length");
                previous = automatic ? data : null;
                candidate = null;
                speak(text, Locale.forLanguageTag(SpeechRules.language(label, Locale.forLanguageTag(lang))));
            } catch (JSONException e) {
                if (manual) activity.message("Couldn’t identify a completed translation.");
            }
        });
    }

    private void schedule() {
        main.removeCallbacks(poll);
        main.postDelayed(poll, 850);
    }

    private static boolean offline(Voice voice) {
        return voice != null && !voice.isNetworkConnectionRequired()
                && voice.getFeatures() != null
                && !voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED);
    }

    private void speak(String text, Locale desired) {
        stop();
        Voice chosen = null;
        int best = -1;
        Set<Voice> voices = engine.getVoices();
        if (voices != null) for (Voice v : voices) {
            if (v == null || v.getName() == null) continue;
            int score = SpeechRules.rank(v.getLocale(), desired, v.isNetworkConnectionRequired(),
                    v.getFeatures() == null || v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED));
            if (score > best || (score == best && chosen != null && v.getQuality() > chosen.getQuality())) {
                chosen = v;
                best = score;
            }
        }
        if (chosen == null || engine.setVoice(chosen) != TextToSpeech.SUCCESS) {
            activity.message("No installed offline voice for this language. Check Android’s Text-to-speech output settings.");
            return;
        }
        Voice active = engine.getVoice();
        if (!offline(active) || !chosen.getName().equals(active.getName())) {
            activity.message("Couldn’t confirm the offline voice.");
            return;
        }
        playing = true;
        updateButton();
        int limit = TextToSpeech.getMaxSpeechInputLength();
        for (int start = 0; start < text.length();) {
            int end = SpeechRules.end(text, start, limit);
            int mode = start == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
            String id = utterance + (end == text.length() ? ":end" : ":part");
            if (engine.speak(text.substring(start, end), mode, null, id) != TextToSpeech.SUCCESS) {
                stop();
                activity.message("Playback failed. Check your offline voice.");
                return;
            }
            start = end;
        }
    }

    private final class Progress extends UtteranceProgressListener {
        @Override public void onStart(String id) {}
        @Override public void onDone(String id) {
            main.post(() -> {
                if (id != null && id.equals(utterance + ":end")) {
                    playing = false;
                    updateButton();
                }
            });
        }
        @SuppressWarnings("deprecation") // The one-argument callback remains abstract on Android.
        @Override public void onError(String id) {
            main.post(() -> {
                if (id != null && id.startsWith(utterance + ":")) {
                    stop();
                    activity.message("Playback failed. Check your offline voice.");
                }
            });
        }
    }

    void updateButton() {
        speaker.setImageDrawable(activity.getDrawable(playing ? R.drawable.stop : R.drawable.speak));
        speaker.setColorFilter(activity.color(playing || automatic ? android.R.attr.colorAccent : R.attr.leafIcon));
        String label = playing ? "Stop reading" : automatic ? "Read again, auto-read on" : "Read translation aloud";
        speaker.setContentDescription(label);
        speaker.setTooltipText(label);
    }

    private void stop() {
        utterance++;
        if (engine != null && playing) engine.stop();
        playing = false;
        updateButton();
    }

    void close() {
        session++;
        main.removeCallbacks(poll);
        automatic = initializing = false;
        previous = candidate = null;
        stop();
        if (engine != null) engine.shutdown();
        engine = null;
    }
}
