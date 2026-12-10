package com.parekoy.android;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import com.parekoy.bot.I18n;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 1.9.2: why and when the phone closed Parekoy, in the log of the next start. Some phones (an OPPO
 * with ColorOS) closed the app about an hour after the bot started, and nothing in the app has a
 * one-hour limit, so the log now says, when the app starts again:
 * - Android's own record of each earlier end (Android 11 and later): the reason (low memory,
 *   battery or CPU use, frozen, a signal, the user...), Android's description, how important
 *   the app was then (a foreground service or not), its memory, and how long that run had lasted;
 * - for every phone, from a small note the app keeps once a minute while a bot runs: when that
 *   run started, when it was last seen alive, and how many bots were running.
 * No setting, no screen: lines in the log only.
 */
final class ExitLog {
    private ExitLog() { }

    private static final String PREFS = "exitlog";
    private static final String SEEN = "seen";            // newest Android exit record already logged
    private static final String HB_PID = "hb_pid";
    private static final String HB_START = "hb_start";    // when that run started (wall clock)
    private static final String HB_LAST = "hb_last";      // last time it was seen alive with a bot running
    private static final String HB_BOTS = "hb_bots";      // bots running then (0: none, nothing to report)
    private static final String HB_SINCE = "hb_since";
    private static final String HB_RUNS = "hb_runs";     // 1.9.3: the last runs' notes, pid:start:last:bots:since;...
    private static final int MAX_RUNS = 12;    // when the first of those bots started
    static final long BEAT_MS = 60_000;

    private static long runStart = System.currentTimeMillis();
    private static volatile int bots;
    private static long botsSince;
    private static Thread beat;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** At start: logs how the last run ended (off the main thread), then starts this run's note. */
    static void start(final Context c) {
        runStart = System.currentTimeMillis();
        // read now, before a bot brought back by the service writes this run's note over it
        final Last last = Last.read(prefs(c));
        // 1.9.3: this run's note is written now, beside the earlier ones, so a run closed in its
        // first seconds (a crash loop after an update) still has one
        synchronized (ExitLog.class) { if (bots == 0) write(c, true); }
        Thread t = new Thread(() -> {
            try {
                List<String> lines = lastEnds(c, last);
                for (String l : lines) BotManager.get(c).appLog(l);
            } catch (Throwable ignored) { }
        }, "parekoy-exit-log");
        t.setPriority(Thread.NORM_PRIORITY - 1);
        t.start();
    }

    /** The lines for the log about how the earlier runs ended (empty: nothing worth saying). */
    /** The note the last run left. */
    static final class Last {
        int pid, bots; long start, last, since;
        /** 1.9.3: the notes of the last runs (newest last), this one included. 1.9.2 kept only the
         *  newest, so when Android had closed more than one run since the app last opened (an update,
         *  a run brought back by the service and closed again), the older ones had no note and their
         *  line said "Bots running: not known". */
        final List<Last> runs = new ArrayList<>();
        static Last read(SharedPreferences p) {
            Last l = new Last();
            try {
                l.pid = p.getInt(HB_PID, 0); l.bots = p.getInt(HB_BOTS, 0);
                l.start = p.getLong(HB_START, 0); l.last = p.getLong(HB_LAST, 0); l.since = p.getLong(HB_SINCE, 0);
                for (String e : p.getString(HB_RUNS, "").split(";")) {
                    String[] f = e.split(":");
                    if (f.length != 5) continue;
                    Last r = new Last();
                    r.pid = Integer.parseInt(f[0]); r.start = Long.parseLong(f[1]); r.last = Long.parseLong(f[2]);
                    r.bots = Integer.parseInt(f[3]); r.since = Long.parseLong(f[4]);
                    l.runs.add(r);
                }
            } catch (Throwable ignored) { }
            if (l.pid != 0 && l.of(l.pid, Long.MAX_VALUE) == null) {   // a note from 1.9.2
                Last r = new Last();
                r.pid = l.pid; r.start = l.start; r.last = l.last; r.bots = l.bots; r.since = l.since;
                l.runs.add(r);
            }
            return l;
        }
        /** The note of the run with that process id that had started by that time. */
        Last of(int pid, long when) {
            Last best = null;
            for (Last r : runs) {
                if (r.pid != pid || (r.start > 0 && r.start > when)) continue;
                if (best == null || r.start > best.start) best = r;
            }
            return best;
        }
        String encode() {
            return pid + ":" + start + ":" + last + ":" + bots + ":" + since;
        }
    }

    static List<String> lastEnds(Context c, Last hb) {
        List<String> out = new ArrayList<>();
        SharedPreferences p = prefs(c);
        int hbPid = hb.pid;
        long hbStart = hb.start, hbLast = hb.last, hbSince = hb.since;
        int hbBots = hb.bots;
        int me = android.os.Process.myPid();
        boolean hbExplained = hbPid == 0 || hbPid == me || hbBots <= 0;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                List<ApplicationExitInfo> list = am == null ? null
                        : am.getHistoricalProcessExitReasons(c.getPackageName(), 0, 16);
                long seen = p.getLong(SEEN, 0), newest = seen;
                long floor = seen;
                try {
                    floor = Math.max(floor, c.getPackageManager().getPackageInfo(c.getPackageName(), 0).firstInstallTime);
                } catch (Throwable ignored) { }
                List<ApplicationExitInfo> fresh = new ArrayList<>();
                if (list != null) {
                    for (ApplicationExitInfo e : list) {
                        newest = Math.max(newest, e.getTimestamp());
                        if (e.getTimestamp() > floor && e.getPid() != me
                                && c.getPackageName().equals(e.getProcessName())) fresh.add(e);
                    }
                }
                fresh.sort((a, b) -> Long.compare(a.getTimestamp(), b.getTimestamp()));   // oldest first
                for (ApplicationExitInfo e : fresh) {
                    SessionLog.Run r = CrashLog.runOf(c, e);
                    Last note = hb.of(e.getPid(), e.getTimestamp());
                    long started = r != null ? r.start : (note != null ? note.start : 0);
                    Beat b = note != null ? new Beat(note.last, note.bots, note.since) : null;
                    out.add(line(e.getTimestamp(), e.getReason(), e.getDescription(), e.getStatus(),
                            e.getImportance(), e.getPss(), e.getRss(), started, b));
                    if (e.getPid() == hbPid) hbExplained = true;
                }
                if (newest > seen) p.edit().putLong(SEEN, newest).apply();
            } catch (Throwable ignored) { }
        }
        if (!hbExplained) {
            // Android kept no record of that end (Android 10 and older, or the phone's own manager)
            out.add(I18n.fmt("en", "The last run of Parekoy ended without a record from Android. It started at {0} "
                    + "and was last seen at {1} with {2} running, so the phone closed it within a minute after that.",
                    stamp(hbStart), stamp(hbLast), hbSince > 0 ? I18n.fmt("en", "{0} (for {1})", hbBots, dur(hbLast - hbSince))
                            : String.valueOf(hbBots)));
        }
        if (!out.isEmpty()) out.add(phoneLine(c));
        return out;
    }

    static final class Beat {
        final long last, since; final int bots;
        Beat(long last, int bots, long since) { this.last = last; this.bots = bots; this.since = since; }
    }

    /** One log line for an exit record. Kept apart from Android's classes, for the tests. The
     *  line is one template with values, so the Log screen shows it in the app's language. */
    static String line(long when, int reason, String desc, int status, int importance, long pssKb, long rssKb,
                       long started, Beat beat) {
        String why = CrashLog.reasonName(reason);
        if (reason == 2 && status > 0) why = I18n.fmt("en", "{0}, signal {1}", why, status);   // REASON_SIGNALED
        if (desc != null && !desc.trim().isEmpty()) why = why + " (" + desc.trim() + ")";
        String ran = started > 0 && when >= started ? dur(when - started) : "an unknown time";
        String botsNow;
        // 1.9.4: a run with no note (closed in its first moment, or from before 1.9.3) says so
        // plainly instead of "not known"
        if (beat == null) botsNow = "no note from that run (it was closed before it could save one, or it was an older version)";
        else if (beat.bots <= 0) botsNow = "none";
        else if (beat.since > 0 && when >= beat.since) botsNow = I18n.fmt("en", "{0} (for {1})", beat.bots, dur(when - beat.since));
        else botsNow = String.valueOf(beat.bots);
        long mb = Math.max(pssKb, rssKb) / 1024;
        return I18n.fmt("en", "Earlier, Parekoy was closed at {0}: {1}. It had been running for {2}. Bots running: {3}. "
                + "Android had it as {4}, using {5} MB.", stamp(when), why, ran, botsNow, importance(importance),
                mb > 0 ? String.valueOf(mb) : "?");
    }

    static String phoneLine(Context c) {
        String battery;
        try { battery = Phones.batteryUnrestricted(c) ? "unrestricted" : "optimized (Android may close it)"; }
        catch (Throwable e) { battery = "not known"; }
        // 1.9.3: and the phone's memory (a low-RAM phone uses less, see LowRam)
        return I18n.fmt("en", "Phone: {0}, Android {1}, {3}; battery use for Parekoy: {2}.",
                Build.MANUFACTURER + " " + Build.MODEL, Build.VERSION.RELEASE, battery, LowRam.describe());
    }

    static String importance(int i) {
        if (i <= 100) return "on screen";
        if (i <= 125) return "a foreground service (the bot's notification)";
        if (i <= 200) return "visible";
        if (i <= 230) return "perceptible";
        if (i <= 300) return "a background service";
        if (i <= 325) return "top sleeping";
        if (i <= 350) return "can't save state";
        if (i <= 400) return "cached (in the background)";
        return "gone (importance " + i + ")";
    }

    static String dur(long ms) {
        long s = Math.max(0, ms / 1000);
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return I18n.fmt("en", "{0} h {1} min", h, m);
        if (m > 0) return I18n.fmt("en", "{0} min {1} s", m, sec);
        return I18n.fmt("en", "{0} s", sec);
    }

    static String stamp(long t) {
        return t <= 0 ? "an unknown time" : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(t));
    }

    // ------------------------------------------------------------------ this run's note

    /** How many bots run now (from BotManager). The note is kept once a minute while it's above 0. */
    static synchronized void botsChanged(Context c, int n) {
        final Context app = c.getApplicationContext();
        if (n > 0 && bots == 0) botsSince = System.currentTimeMillis();
        bots = n;
        write(app);
        if (n > 0 && beat == null) {
            Thread t = new Thread(() -> {
                while (true) {
                    try { Thread.sleep(BEAT_MS); } catch (InterruptedException e) { break; }
                    synchronized (ExitLog.class) {
                        if (bots <= 0) { beat = null; break; }
                        write(app);
                    }
                }
            }, "parekoy-alive-note");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            beat = t;
            t.start();
        }
    }

    private static void write(Context c) { write(c, false); }

    /** now: saved at once (1.9.4, the run's first note), so a run Android closes within its
     *  first second still has one; the minute notes are saved in the background as before. */
    private static void write(Context c, boolean now) {
        try {
            SharedPreferences p = prefs(c);
            Last me = new Last();
            me.pid = android.os.Process.myPid(); me.start = runStart; me.last = System.currentTimeMillis();
            me.bots = bots; me.since = bots > 0 ? botsSince : 0;
            // 1.9.3: this run's note is kept beside the last runs' notes, not over them
            Last all = Last.read(p);
            StringBuilder runs = new StringBuilder();
            List<Last> keep = new ArrayList<>();
            for (Last r : all.runs) if (!(r.pid == me.pid && r.start == me.start)) keep.add(r);
            keep.add(me);
            for (int i = Math.max(0, keep.size() - MAX_RUNS); i < keep.size(); i++) {
                if (runs.length() > 0) runs.append(';');
                runs.append(keep.get(i).encode());
            }
            SharedPreferences.Editor e = p.edit().putInt(HB_PID, me.pid).putLong(HB_START, me.start)
                    .putLong(HB_LAST, me.last).putInt(HB_BOTS, me.bots)
                    .putLong(HB_SINCE, me.since).putString(HB_RUNS, runs.toString());
            if (now) e.commit(); else e.apply();
        } catch (Throwable ignored) { }
    }
}
