package com.parekoy.android;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.accessibility.AccessibilityManager;

import java.util.Locale;

/**
 * 1.9.1: says a short line out loud: through the user's own screen reader (TalkBack, Jieshuo and
 * others read accessibility announcements) when one is on, else with Android's TextToSpeech.
 * Used for the update download's progress.
 */
final class Speak {
    private Speak() { }

    private static TextToSpeech tts;
    private static volatile boolean ttsReady;
    private static String pending;

    /** True when a screen reader (touch exploration) or any spoken-feedback service is on. */
    static boolean screenReaderOn(Context c) {
        try {
            AccessibilityManager am = (AccessibilityManager) c.getSystemService(Context.ACCESSIBILITY_SERVICE);
            if (am == null || !am.isEnabled()) return false;
            if (am.isTouchExplorationEnabled()) return true;
            return !am.getEnabledAccessibilityServiceList(
                    android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_SPOKEN).isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Says text: announced from view when a screen reader is on, else spoken by TextToSpeech. */
    @SuppressWarnings("deprecation")
    static void say(Context c, View view, String text) {
        if (text == null || text.isEmpty()) return;
        if (screenReaderOn(c)) {
            if (view != null) {
                view.announceForAccessibility(text);
                return;
            }
        }
        speak(c.getApplicationContext(), text);
    }

    private static synchronized void speak(Context app, String text) {
        try {
            if (tts == null) {
                pending = text;
                tts = new TextToSpeech(app, status -> {
                    synchronized (Speak.class) {
                        ttsReady = status == TextToSpeech.SUCCESS;
                        if (ttsReady && pending != null) {
                            tts.speak(pending, TextToSpeech.QUEUE_FLUSH, null, "parekoy");
                            pending = null;
                        }
                    }
                });
                return;
            }
            if (!ttsReady) { pending = text; return; }
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "parekoy");
        } catch (Throwable ignored) { }
    }

    /** Frees TextToSpeech after the last line was said. */
    static synchronized void shutdownLater() {
        final TextToSpeech t = tts;
        if (t == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            synchronized (Speak.class) {
                if (tts == t && !t.isSpeaking()) {
                    t.shutdown();
                    tts = null;
                    ttsReady = false;
                }
            }
        }, 8000);
    }

    /** The step to say: 10, 20 ... 90 (100 is "Download complete"); -1 when pct isn't a new step. */
    static int step(int pct, int lastSaid) {
        int s = (pct / 10) * 10;
        if (s <= 0 || s >= 100 || s <= lastSaid) return -1;
        return s;
    }

    static Locale unused() { return Locale.ROOT; }
}
