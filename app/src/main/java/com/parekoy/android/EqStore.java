package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;

import com.parekoy.bot.Equalizer;

/**
 * 0.12: keeps the equalizer like Python's global_settings.json: one set for all servers, with Python's keys
 * (global_eq, eq_preset, dolby_atmos_*, custom_reverb_*), so it survives a restart of the bot or the app.
 */
final class EqStore {
    private EqStore() { }

    static final String PREFS = "parekoy";
    static final String KEY = "global_settings";
    private static boolean loaded;

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Loads the saved settings into every bot, once per app start, before any bot plays. */
    static synchronized void load(Context c) {
        if (loaded) return;
        loaded = true;
        Equalizer.set(Equalizer.Settings.fromJson(prefs(c).getString(KEY, "")));
    }

    /** 2.20.22: true when the settings really reached the disk, so the screen can say when a tuning
     *  is going to be lost instead of letting it vanish at the next start. */
    static synchronized boolean save(Context c, Equalizer.Settings s) {
        return prefs(c).edit().putString(KEY, s.toJson()).commit();
    }

    /** For the screen tests: forget that the settings were loaded. */
    static synchronized void resetForTest() { loaded = false; }
}
