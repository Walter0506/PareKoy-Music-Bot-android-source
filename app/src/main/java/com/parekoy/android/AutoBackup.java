package com.parekoy.android;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 2.20.11: the backup that happens by itself, in the user's own Google Drive.
 *
 * Walter's rules, and how each one is kept here:
 *
 *  - not on every small change: at most one automatic backup every five minutes (EVERY_MS). The
 *    first change starts the clock, everything else in those five minutes rides along.
 *  - always once when the app goes to the background: the last screen stopping flushes it, even
 *    when the five minutes are not up.
 *  - never blocks the screen: the fingerprint, the token and the upload all happen on background
 *    threads; nothing here touches a view.
 *  - never fails loudly offline: a phone with no connection is skipped without a word, the change
 *    stays pending, and the Backup and Restore screen says "Waiting to back up."
 *  - never while signed out: no account, no backup.
 *
 * "Something has changed" is a fingerprint of everything a backup carries - the settings files,
 * the playlists, the language files, the filters, cookies.txt and the mail settings - so no store
 * has to remember to call anything, and a change in any of them counts.
 *
 * The Drive grant itself is asked for once, right after the sign-in gate on the first run
 * (SignInActivity). After that this asks Google quietly: if Google ever wants a decision, it is
 * left for the next manual Back up now rather than a sheet appearing out of nowhere.
 */
final class AutoBackup {

    private AutoBackup() { }

    /** At most one automatic backup in this long, however much changes in between. */
    static final long EVERY_MS = 5 * 60 * 1000L;

    /** Long enough after launch that the app has finished starting up. */
    private static final long FIRST_CHECK_MS = 5000L;

    static final String PREFS = "parekoy_auto_backup";
    private static final String LAST_OK = "last_ok";
    private static final String LAST_PRINT = "last_print";
    private static final String LAST_TRY = "last_try";
    private static final String GRANTED = "granted";

    private static Application app;
    private static Activity screen;
    private static int open;
    private static volatile boolean busy;   // 2.20.21: set and cleared on different threads
    private static final Handler main = new Handler(Looper.getMainLooper());

    private static final Runnable tick = new Runnable() {
        @Override public void run() {
            if (app != null) check(app, false);
            main.postDelayed(this, EVERY_MS);
        }
    };

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------- what the screen shows

    /** Whether Google has been asked for the Drive scope. Asked once, on the first run. */
    static boolean granted(Context c) { return prefs(c).getBoolean(GRANTED, false); }

    static void granted(Context c, boolean on) { prefs(c).edit().putBoolean(GRANTED, on).apply(); }

    /** When the last backup finished, 0 when none has. */
    static long lastBackup(Context c) { return prefs(c).getLong(LAST_OK, 0); }

    /** True when something has changed since the last backup. */
    static boolean waiting(Context c) {
        if (!GoogleSignIn.signedIn(c)) return false;
        return !fingerprint(c).equals(prefs(c).getString(LAST_PRINT, ""));
    }

    /** A backup finished (automatic or the button): remember when, and what it covered. */
    static void done(Context c, long when) { done(c, when, fingerprint(c)); }

    static void done(Context c, long when, String print) {
        prefs(c).edit().putLong(LAST_OK, when).putLong(LAST_TRY, when).putString(LAST_PRINT, print).apply();
    }

    /** For the tests, and for the attempt that is already in flight. */
    static void tried(Context c, long when) { prefs(c).edit().putLong(LAST_TRY, when).apply(); }

    /**
     * Whether an automatic backup should run now. flush is the app going to the background, which
     * skips the five minutes but nothing else.
     */
    static boolean shouldBackUp(Context c, long now, boolean flush) {
        if (!GoogleSignIn.signedIn(c)) return false;
        if (!granted(c)) return false;
        if (fingerprint(c).equals(prefs(c).getString(LAST_PRINT, ""))) return false;
        if (!flush) {
            long last = prefs(c).getLong(LAST_TRY, 0);
            if (last > 0 && now - last < EVERY_MS) return false;
        }
        return true;
    }

    // ------------------------------------------------------------- when it runs

    /** Called once, from the app starting. */
    static void attach(Application a) {
        if (app != null) return;
        app = a;
        try {
            a.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override public void onActivityCreated(Activity activity, Bundle b) { }

                @Override public void onActivityStarted(Activity activity) {
                    screen = activity;
                    if (open++ == 0) {
                        main.removeCallbacks(tick);
                        main.postDelayed(tick, FIRST_CHECK_MS);   // catch up on this launch
                    }
                }

                @Override public void onActivityResumed(Activity activity) { screen = activity; }

                @Override public void onActivityPaused(Activity activity) { }

                @Override public void onActivityStopped(Activity activity) {
                    screen = activity;
                    if (--open <= 0) {
                        open = 0;
                        main.removeCallbacks(tick);
                        check(activity, true);   // always once when the app goes to the background
                    }
                }

                @Override public void onActivitySaveInstanceState(Activity activity, Bundle b) { }

                @Override public void onActivityDestroyed(Activity activity) {
                    if (screen == activity) screen = null;
                }
            });
        } catch (Throwable ignored) { }
    }

    /** Runs one backup if it is due. Silent: nothing here can fail in front of anyone. */
    static void check(Context c, boolean flush) {
        if (busy) return;
        final long now = System.currentTimeMillis();
        if (!shouldBackUp(c, now, flush)) return;
        if (!SignInActivity.online(c)) return;          // offline: keep it pending, say nothing
        final Activity a = screen;
        if (a == null) return;                          // no screen to ask Google from
        final String print = fingerprint(c);
        busy = true;
        tried(c, now);
        GoogleDriveToken.quiet(a, new GoogleDriveToken.Cb() {
            @Override public void ok(final String token) {
                new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            String json = DriveBackup.make(c, GoogleSignIn.email(c));
                            String id = DriveApi.find(token);
                            DriveApi.save(token, json, id);
                            done(c, System.currentTimeMillis(), print);
                        } catch (Throwable e) {
                            // offline, or Google said no: the change stays pending and the next
                            // check tries again. Never a dialog, never a notification - but it is
                            // written to the app log, at most once an hour, so a backup that keeps
                            // failing can be seen instead of looking like nothing changed (2.20.22).
                            noteUploadFailure(e);
                        } finally {
                            busy = false;
                        }
                    }
                }, "parekoy-auto-backup").start();
            }

            @Override public void no(int messageRes) {
                busy = false;
            }
        });
    }

    // ------------------------------------------------------------- what counts as a change

    /**
     * Everything a backup carries, boiled down to one short string. Sizes and times for the files,
     * the values themselves for the settings, so a change anywhere shows up here without any store
     * having to announce it.
     */
    static String fingerprint(Context c) {
        try {
            StringBuilder b = new StringBuilder(512);
            for (String name : Backup.PREF_FILES) {
                Map<String, ?> all = c.getSharedPreferences(name, Context.MODE_PRIVATE).getAll();
                List<String> keys = new ArrayList<>(all.keySet());
                Collections.sort(keys);
                for (String k : keys) {
                    if (Backup.skipKey(name, k)) continue;
                    Object v = all.get(k);
                    b.append(name).append('.').append(k).append('=')
                            .append(v == null ? "" : v.toString()).append('\n');
                }
            }
            files(b, "playlist", Storage.playlistDir(c), ".json");
            files(b, "language", Lang.folder(c), ".txt");
            filters(b, Storage.sharedRoot());
            filters(b, Storage.appRoot(c));
            one(b, "cookies", CookiesTxt.file(c));
            one(b, "mail", Backup.globalSettings(c));
            return hash(b.toString());
        } catch (Throwable e) {
            // 2.20.22: this runs on the main thread every five minutes. A failure here used to be
            // silent, and a silent one looks exactly like "nothing changed", so the automatic backup
            // stopped for good without a word. It still does not back up, but it says so in the log.
            notePrintFailure(e);
            return "";
        }
    }

    private static volatile long lastPrintError, lastUploadError;

    private static void noteUploadFailure(Throwable e) {
        long now = System.currentTimeMillis();
        if (now - lastUploadError < 60 * 60 * 1000L) return;
        lastUploadError = now;
        try {
            if (app != null) BotManager.get(app).appLog("Auto backup: the backup to Drive did not go through (" + e + "), it tries again in a few minutes");
        } catch (Throwable ignored) { }
    }

    private static void notePrintFailure(Throwable e) {
        long now = System.currentTimeMillis();
        if (now - lastPrintError < 60 * 60 * 1000L) return;
        lastPrintError = now;
        try {
            if (app != null) BotManager.get(app).appLog("Auto backup: could not work out what changed (" + e + "), so no automatic backup runs until it can");
        } catch (Throwable ignored) { }
    }

    private static void files(StringBuilder b, String tag, File dir, String suffix) {
        if (dir == null) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        List<String> names = new ArrayList<>();
        for (File f : list) {
            if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(suffix)) {
                names.add(f.getName() + ":" + f.length() + ":" + f.lastModified());
            }
        }
        Collections.sort(names);
        for (String n : names) b.append(tag).append(' ').append(n).append('\n');
    }

    private static void filters(StringBuilder b, File root) {
        if (root == null) return;
        File[] list = root.listFiles();
        if (list == null) return;
        List<String> names = new ArrayList<>();
        for (File f : list) {
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (f.isFile() && n.startsWith("filter") && n.endsWith(".txt")) {
                names.add(f.getName() + ":" + f.length() + ":" + f.lastModified());
            }
        }
        Collections.sort(names);
        for (String n : names) b.append("filter ").append(n).append('\n');
    }

    private static void one(StringBuilder b, String tag, File f) {
        b.append(tag).append(' ');
        if (f == null || !f.isFile()) { b.append("none\n"); return; }
        b.append(f.length()).append(':').append(f.lastModified()).append('\n');
    }

    private static String hash(String s) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] out = d.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder(32);
            for (int i = 0; i < 16; i++) b.append(String.format(Locale.ROOT, "%02x", out[i]));
            return b.toString();
        } catch (Throwable e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
