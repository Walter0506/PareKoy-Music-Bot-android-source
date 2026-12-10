package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

/**
 * 1.1: what's needed to bring the bots back if the phone closes the app in the background
 * (Infinix/Tecno/itel, Xiaomi, Oppo/Vivo and Samsung all do this to save battery):
 * the servers that were running, and for each one the song, its position and the queue.
 * A server stopped on purpose (Stop, Stop all, Exit, qq) is taken off the list.
 */
final class BgStore {
    private BgStore() { }

    private static final String PREFS = "background";
    private static final String RUNNING = "running";

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static synchronized Set<String> running(Context c) {
        return new HashSet<>(prefs(c).getStringSet(RUNNING, new HashSet<>()));
    }

    static synchronized void setRunning(Context c, String id, boolean on) {
        Set<String> s = running(c);
        if (on ? !s.add(id) : !s.remove(id)) return;
        prefs(c).edit().putStringSet(RUNNING, s).apply();
    }

    static synchronized void clearRunning(Context c) {
        prefs(c).edit().remove(RUNNING).apply();
    }

    // The song and queue are files (a 5,000-song queue is about 1 MB, too big for settings).
    private static File file(Context c, String id, String kind) {
        File d = new File(c.getApplicationContext().getFilesDir(), "resume");
        d.mkdirs();
        return new File(d, id.replaceAll("[^A-Za-z0-9_.-]", "_") + "." + kind + ".json");
    }

    private static String read(File f) {
        if (!f.isFile()) return "";
        try (java.io.InputStream in = new java.io.FileInputStream(f)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    /** Written to a new file, then renamed over the old one, so a kill mid-write leaves the old one. */
    private static synchronized void write(File f, String text) {
        if (text == null || text.isEmpty()) { f.delete(); return; }
        File tmp = new File(f.getPath() + ".tmp");
        try (java.io.OutputStream out = new java.io.FileOutputStream(tmp)) {
            out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) {
            tmp.delete();
            return;
        }
        if (!tmp.renameTo(f)) {
            // 1.9.22: some file systems refuse to rename over an existing file, so the new snapshot
            // was thrown away every time and the app resumed from an old one. Remove the old file
            // and try once more; if that still fails, keep nothing rather than a half state.
            f.delete();
            if (!tmp.renameTo(f)) tmp.delete();
        }
    }

    static String resume(Context c, String id) { return read(file(c, id, "song")); }

    static void saveResume(Context c, String id, String state) { write(file(c, id, "song"), state); }

    static String resumeQueue(Context c, String id) { return read(file(c, id, "queue")); }

    static void saveResumeQueue(Context c, String id, String queue) { write(file(c, id, "queue"), queue); }

    /** How many times in a row the app brought servers back by itself (reset when one stays up). */
    static int restores(Context c) { return prefs(c).getInt("restores", 0); }

    static void setRestores(Context c, int n) { prefs(c).edit().putInt("restores", n).apply(); }

    /** The background tips were shown once (on the first Start). */
    static boolean tipShown(Context c) { return prefs(c).getBoolean("tip_shown", false); }

    static void setTipShown(Context c) { prefs(c).edit().putBoolean("tip_shown", true).apply(); }
}
