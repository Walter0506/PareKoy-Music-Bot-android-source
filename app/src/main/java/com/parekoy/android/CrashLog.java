package com.parekoy.android;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 1.1: when Parekoy closes with "keeps stopping", the full crash report (phone, Android version,
 * app version, what went wrong and where) is written to a text file in the Parekoy folder, and
 * the next start offers to show or share it. Crashes inside TeamTalk or another native library
 * and "app not responding" closes are picked up on the next start from Android's own record
 * (Android 11 and later), and so is the phone closing the app in the background.
 */
final class CrashLog {
    private CrashLog() { }

    static final String PREFS = "crash";
    private static final String PENDING = "pending";      // path of a report not shown yet
    private static final String LAST_EXIT = "last_exit";  // newest Android exit record already read
    static final int KEEP = 10;

    private static volatile boolean installed;
    private static Context app;

    static synchronized void install(Context c) {
        if (installed) return;
        installed = true;
        app = c.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try { SessionLog.flush(); } catch (Throwable ignored) { }   // 1.9.2: lines still queued
            try {
                write(app, "Crash (Java)", t.getName(), stackOf(e));
            } catch (Throwable ignored) { }
            if (previous != null) previous.uncaughtException(t, e);
            else {
                android.os.Process.killProcess(android.os.Process.myPid());
                System.exit(10);
            }
        });
    }

    static String stackOf(Throwable e) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        e.printStackTrace(pw);
        pw.flush();
        return sw.toString();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The folder reports go to: Parekoy/crash reports in the phone's storage when file access
     *  is allowed, else the app's own Parekoy folder. */
    static File dir(Context c) {
        File d = null;
        try {
            if (Storage.hasAccess(c)) {
                d = new File(Storage.sharedRoot(), "crash reports");
                if (!d.isDirectory() && !d.mkdirs()) d = null;
            }
        } catch (Throwable ignored) {
            d = null;
        }
        if (d == null) {
            d = new File(Storage.appRoot(c), "crash reports");
            d.mkdirs();
        }
        return d;
    }

    static String header(Context c) { return header(c, null, 0); }

    /** crashedIn: for a crash found later in Android's records, the version that crashed and when
     *  (the report itself is made by the version running now, maybe after an update). */
    static String header(Context c, String crashedIn, long crashTime) {
        StringBuilder b = new StringBuilder();
        String ver = "?";
        long code = 0;
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            ver = pi.versionName;
            code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Throwable ignored) { }
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new Date());
        if (crashedIn != null) {
            b.append("Crashed in: ").append(crashedIn).append('\n');
            b.append("Crash time: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new Date(crashTime))).append('\n');
            b.append("Report written by: Parekoy ").append(ver).append(" (").append(code).append("), ").append(now).append('\n');
        } else {
            b.append("App: Parekoy ").append(ver).append(" (").append(code).append(")\n");
            b.append("Time: ").append(now).append('\n');
        }
        b.append("Phone: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append(" (").append(Build.BRAND).append(", ").append(Build.DEVICE).append(", ").append(Build.PRODUCT).append(")\n");
        b.append("Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")");
        String oneUi = oneUi();
        if (!oneUi.isEmpty()) b.append(", One UI ").append(oneUi);
        b.append('\n');
        b.append("Build: ").append(Build.DISPLAY).append('\n');
        b.append("CPU types: ").append(Arrays.toString(Build.SUPPORTED_ABIS))
                .append(", app running as ").append(android.os.Process.is64Bit() ? "64-bit" : "32-bit").append('\n');
        try {
            b.append("Battery optimization off: ").append(Phones.batteryUnrestricted(c) ? "yes" : "no").append('\n');
            b.append("File access: ").append(Storage.hasAccess(c) ? "yes" : "no").append('\n');
            if (Build.VERSION.SDK_INT >= 33) b.append("Notifications allowed: ").append(
                    c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED ? "yes" : "no").append('\n');
            b.append("Microphone allowed: ").append(
                    c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED ? "yes" : "no").append('\n');
        } catch (Throwable ignored) { }
        return b.toString();
    }

    /** Samsung's One UI version ("6.1"), or "" on other phones. */
    static String oneUi() {
        try {
            if (!"samsung".equalsIgnoreCase(Build.MANUFACTURER)) return "";
            java.lang.reflect.Field f = Build.VERSION.class.getDeclaredField("SEM_PLATFORM_INT");
            int v = f.getInt(null) - 90000;
            if (v <= 0) return "";
            return (v / 10000) + "." + ((v % 10000) / 100);
        } catch (Throwable e) {
            return "";
        }
    }

    /** Writes a report and marks it to be offered on the next start. Returns the file. */
    static File write(Context c, String kind, String thread, String details) {
        return write(c, kind, thread, details, null, 0);
    }

    static File write(Context c, String kind, String thread, String details, String crashedIn, long crashTime) {
        return write(c, kind, thread, details, crashedIn, crashTime, false);
    }

    /** quiet (1.9): saved with the other reports, but not offered on the next start. */
    static File write(Context c, String kind, String thread, String details, String crashedIn, long crashTime, boolean quiet) {
        final boolean fromRecord = crashedIn != null;
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
        StringBuilder b = new StringBuilder();
        b.append("Parekoy crash report - ").append(kind).append("\n\n");
        b.append(header(c, crashedIn, crashTime));
        if (thread != null) b.append("Thread: ").append(thread).append('\n');
        b.append("\nWhat went wrong:\n").append(details).append('\n');
        File f = null;
        for (File d : new File[] {dir(c), new File(c.getFilesDir(), "crash reports")}) {
            try {
                d.mkdirs();
                File out = new File(d, "Parekoy-crash-" + stamp + ".txt");
                try (Writer w = new OutputStreamWriter(new FileOutputStream(out), StandardCharsets.UTF_8)) {
                    w.write(b.toString());
                }
                f = out;
                prune(d);
                break;
            } catch (Throwable ignored) { }
        }
        if (f == null) return null;
        if (!quiet) prefs(c).edit().putString(PENDING, f.getAbsolutePath()).commit(); // commit: the process is about to end
        // the servers and the log come last: if anything there hangs, the report is already saved
        StringBuilder x = new StringBuilder();
        if (fromRecord) {
            // 1.8: the lines from before the crash are in the report already; these are from this start
            try {
                List<String> log = BotManager.get(c).logLines(null);
                int from = Math.max(0, log.size() - 15);
                x.append("\nLog lines from this start (after the crash):\n");
                for (int i = from; i < log.size(); i++) x.append(log.get(i)).append('\n');
            } catch (Throwable ignored) { }
        } else try {
            List<String> running = BotManager.get(c).runningTitles();
            x.append("\nServers running: ").append(running.isEmpty() ? "none" : android.text.TextUtils.join(", ", running)).append('\n');
            List<String> log = BotManager.get(c).logLines(null);
            int from = Math.max(0, log.size() - 60);
            x.append("\nLast log lines:\n");
            for (int i = from; i < log.size(); i++) x.append(log.get(i)).append('\n');
        } catch (Throwable ignored) { }
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f, true), StandardCharsets.UTF_8)) {
            w.write(x.toString());
        } catch (Throwable ignored) { }
        return f;
    }

    private static void prune(File d) {
        File[] all = d.listFiles((dir, n) -> n.startsWith("Parekoy-crash-") && n.endsWith(".txt"));
        if (all == null || all.length <= KEEP) return;
        Arrays.sort(all, (a, b) -> a.getName().compareTo(b.getName()));
        for (int i = 0; i < all.length - KEEP; i++) all[i].delete();
    }

    /** A report the user hasn't been offered yet (null: none). */
    static File pending(Context c) {
        String p = prefs(c).getString(PENDING, null);
        if (p == null) return null;
        File f = new File(p);
        if (!f.isFile()) { clearPending(c); return null; }
        return f;
    }

    static void clearPending(Context c) { prefs(c).edit().remove(PENDING).apply(); }

    static String read(File f) {
        try (InputStream in = new FileInputStream(f)) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
            return b.toString();
        } catch (Throwable e) {
            return "Couldn't read " + f + ": " + e;
        }
    }

    /**
     * 1.8: called first thing in every start of the app's process (the screen, or the background
     * service on its own). Android's exit records say when and how a process ended, but not which
     * app version it was running; a crash found on a later start, maybe after an update, must say
     * the version that crashed, not the version making the report. So each run leaves its process
     * id and version in two places: Android's own exit record for this process
     * (setProcessStateSummary, Android 11+), and runs.txt, matched by process id.
     */
    static SessionLog.Run noteRun(Context c) {
        long code = 0;
        String name = "?";
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            name = pi.versionName;
            code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Throwable ignored) { }
        SessionLog.Run run = new SessionLog.Run(android.os.Process.myPid(), code, name, System.currentTimeMillis());
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                if (am != null) am.setProcessStateSummary(run.line().getBytes(StandardCharsets.UTF_8));
            } catch (Throwable ignored) { }
        }
        try {
            File d = new File(c.getFilesDir(), "logs");
            d.mkdirs();
            File f = new File(d, RUNS);
            java.util.ArrayList<String> lines = new java.util.ArrayList<>();
            if (f.isFile()) for (String l : read(f).split("\n")) if (!l.trim().isEmpty()) lines.add(l);
            lines.add(run.line());
            int from = Math.max(0, lines.size() - KEEP_RUNS);
            try (Writer w = new OutputStreamWriter(new FileOutputStream(f, false), StandardCharsets.UTF_8)) {
                for (int i = from; i < lines.size(); i++) { w.write(lines.get(i)); w.write('\n'); }
            }
        } catch (Throwable ignored) { }
        return run;
    }

    private static final String RUNS = "runs.txt";
    static final int KEEP_RUNS = 40;

    /** The run an exit record belongs to: from Android's record itself, else runs.txt by process
     *  id (the newest run with that id that had started by then). Null: not known (a version
     *  before 1.8 was running). */
    // 2.6: an ApplicationExitInfo can only exist on Android 11 (API 30), and every caller
    // of these helpers is behind an SDK_INT check, so the API 30 calls inside them are safe.
    @android.annotation.SuppressLint("NewApi")
    static SessionLog.Run runOf(Context c, ApplicationExitInfo e) {
        try {
            byte[] s = e.getProcessStateSummary();
            if (s != null) {
                SessionLog.Run r = SessionLog.Run.parse(new String(s, StandardCharsets.UTF_8));
                if (r != null) return r;
            }
        } catch (Throwable ignored) { }
        SessionLog.Run best = null;
        try {
            File f = new File(new File(c.getFilesDir(), "logs"), RUNS);
            if (f.isFile()) {
                for (String l : read(f).split("\n")) {
                    SessionLog.Run r = SessionLog.Run.parse(l.trim());
                    if (r == null || r.pid != e.getPid() || r.start > e.getTimestamp()) continue;
                    if (best == null || r.start > best.start) best = r;
                }
            }
        } catch (Throwable ignored) { }
        return best;
    }

    /** "Parekoy 1.7 (170)": the version that was running when that process ended. */
    @android.annotation.SuppressLint("NewApi")
    static String versionOf(Context c, ApplicationExitInfo e, PackageInfo pi) {
        SessionLog.Run r = runOf(c, e);
        if (r != null) return "Parekoy " + r.versionName + " (" + r.versionCode + ")";
        String now = pi == null ? "Parekoy ?" : "Parekoy " + pi.versionName + " (" + versionCode(pi) + ")";
        if (pi != null && e.getTimestamp() < pi.lastUpdateTime) {
            // an update closes every process of the old version, so this one ran the version before it
            return "an earlier version, not " + now + " (" + now + " was installed over it later, at "
                    + stamp(pi.lastUpdateTime) + ")";
        }
        return now;
    }

    private static long versionCode(PackageInfo pi) {
        return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
    }

    private static PackageInfo packageInfo(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        } catch (Throwable e) {
            return null;
        }
    }

    static String stamp(long t) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(t));
    }

    /** Android 14 records a memory error that GWP-ASan caught while the app went on running as a
     *  native crash too, with this description. The app didn't close for it. */
    @android.annotation.SuppressLint("NewApi")
    static boolean recoverable(ApplicationExitInfo e) {
        return e.getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE && "recoverable_crash".equals(e.getDescription());
    }

    @android.annotation.SuppressLint("NewApi")
    private static String kindOf(ApplicationExitInfo e, java.util.Map<ApplicationExitInfo, byte[]> traces) {
        if (e.getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE && traces.containsKey(e)
                && !Tombstone.whatCrashed(traces.get(e), e.getProcessName()).equals("app")) return FF_CRASH;
        return kindOf(e);
    }

    @android.annotation.SuppressLint("NewApi")
    private static String kindOf(ApplicationExitInfo e) {
        if (e.getReason() == ApplicationExitInfo.REASON_ANR) return "Not responding";
        if (recoverable(e)) return "Memory error (the app kept running)";
        return "Crash (native)";
    }

    /**
     * Android 11+: how the app ended, from Android's own records. A native crash or an "isn't
     * responding" becomes a report (returned, and offered like a Java crash); the phone closing
     * the app in the background is written to the log. Each record is read once: the newest one
     * read is remembered, also across updates, and it's saved before the report is made, so a
     * report that fails can't come back on every start. Records from before this install (an
     * uninstall and a new install) are never reported. Returns the new report or null.
     * 1.8: slow work (the crash record can be big): call it off the main thread.
     */
    static File checkLastExit(Context c) {
        if (Build.VERSION.SDK_INT < 30) return null;
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return null;
            List<ApplicationExitInfo> list = am.getHistoricalProcessExitReasons(c.getPackageName(), 0, 16);
            if (list == null || list.isEmpty()) return null;
            PackageInfo pi = packageInfo(c);
            long seen = prefs(c).getLong(LAST_EXIT, 0);
            long floor = seen;
            if (pi != null) floor = Math.max(floor, pi.firstInstallTime);
            long newest = seen;
            java.util.ArrayList<ApplicationExitInfo> fresh = new java.util.ArrayList<>();
            for (ApplicationExitInfo e : list) {
                newest = Math.max(newest, e.getTimestamp());
                if (e.getTimestamp() > floor) fresh.add(e);
            }
            if (newest > seen) prefs(c).edit().putLong(LAST_EXIT, newest).commit();
            if (fresh.isEmpty()) return null;
            fresh.sort((a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));   // newest first
            java.util.ArrayList<ApplicationExitInfo> appCrashes = new java.util.ArrayList<>();
            java.util.ArrayList<ApplicationExitInfo> ffCrashes = new java.util.ArrayList<>();
            java.util.ArrayList<ApplicationExitInfo> ffClosing = new java.util.ArrayList<>();
            java.util.HashMap<ApplicationExitInfo, byte[]> traces = new java.util.HashMap<>();
            for (ApplicationExitInfo e : fresh) {
                int why = e.getReason();
                if (why == ApplicationExitInfo.REASON_ANR) {
                    appCrashes.add(e);
                } else if (why == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                    // 1.9: ffmpeg runs as its own process, and Android files its crashes under the app
                    byte[] trace = readTrace(e);
                    traces.put(e, trace);
                    String what = Tombstone.whatCrashed(trace, e.getProcessName());
                    if (what.equals("ffmpeg-closing")) ffClosing.add(e);
                    else if (what.equals("ffmpeg")) ffCrashes.add(e);
                    else appCrashes.add(e);
                } else if (why == ApplicationExitInfo.REASON_CRASH) {
                    // the Java handler wrote that one already
                }
                // 1.9.2: every other end (the phone closing the app) is logged by ExitLog when the
                // app starts, with how long that run had lasted
            }
            String closingLine = ffClosing.isEmpty() ? null : closingSummary(c, ffClosing, pi);
            if (closingLine != null) {
                // 1.9: ffmpeg crashing while it closes doesn't touch the app or the music: one line
                // in the log and a quiet report with the details, never the report screen
                BotManager.get(c).appLog(closingLine);
                quietClosingReport(c, ffClosing, traces.get(ffClosing.get(0)), closingLine, pi);
            }
            ApplicationExitInfo main = !appCrashes.isEmpty() ? appCrashes.get(0) : !ffCrashes.isEmpty() ? ffCrashes.get(0) : null;
            if (main == null) return null;
            java.util.ArrayList<ApplicationExitInfo> more = new java.util.ArrayList<>();
            for (ApplicationExitInfo e : appCrashes) if (e != main) more.add(e);
            for (ApplicationExitInfo e : ffCrashes) if (e != main) more.add(e);
            return report(c, main, more, pi, traces, closingLine, appCrashes.isEmpty());
        } catch (Throwable e) {
            return null;
        }
    }

    static final String FF_CLOSING = "ffmpeg (the music decoder) crashed while closing \u2014 the app kept running";
    static final String FF_CRASH = "ffmpeg (the music decoder) crashed \u2014 the app kept running";

    @android.annotation.SuppressLint("NewApi")
    private static byte[] readTrace(ApplicationExitInfo e) {
        try (InputStream in = e.getTraceInputStream()) {
            if (in == null) return null;
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[64 * 1024];
            int r;
            while ((r = in.read(buf)) > 0 && bo.size() < 8 * 1024 * 1024) bo.write(buf, 0, r);
            return bo.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** "ffmpeg (...) crashed while closing — the app kept running: 10 times, 13:02 to 13:12, in Parekoy 1.8 (180)" */
    @android.annotation.SuppressLint("NewApi")
    static String closingSummary(Context c, List<ApplicationExitInfo> list, PackageInfo pi) {
        long first = Long.MAX_VALUE, last = 0;
        java.util.LinkedHashSet<String> versions = new java.util.LinkedHashSet<>();
        for (ApplicationExitInfo e : list) {
            first = Math.min(first, e.getTimestamp());
            last = Math.max(last, e.getTimestamp());
            versions.add(versionOf(c, e, pi));
        }
        return closingSummary(list.size(), first, last, versions);
    }

    static String closingSummary(int n, long first, long last, java.util.Collection<String> versions) {
        StringBuilder b = new StringBuilder(FF_CLOSING).append(": ");
        b.append(n == 1 ? "once, at " + stamp(first) : n + " times, " + stamp(first) + " to " + stamp(last).substring(11));
        b.append(", in ").append(android.text.TextUtils.join(", ", versions));
        b.append(". The song had already been played; this is not an app crash.");
        return b.toString();
    }

    @android.annotation.SuppressLint("NewApi")
    private static void quietClosingReport(Context c, List<ApplicationExitInfo> list, byte[] trace, String line, PackageInfo pi) {
        ApplicationExitInfo e = list.get(0);
        StringBuilder d = new StringBuilder(line).append('\n');
        d.append("Process: ").append(e.getProcessName()).append(" (").append(e.getPid()).append(")\n");
        if (trace != null && trace.length > 0) {
            try { d.append("\nWhere the newest one crashed (from Android's crash record):\n").append(Tombstone.describe(trace, 12)); }
            catch (Throwable ignored) { }
        }
        d.append("\nAll of them:\n");
        for (ApplicationExitInfo m : list)
            d.append("- ").append(stamp(m.getTimestamp())).append(", pid ").append(m.getPid()).append(", in ").append(versionOf(c, m, pi)).append('\n');
        write(c, "ffmpeg closing crash (the app kept running)", null, d.toString(), versionOf(c, e, pi), e.getTimestamp(), true);
    }

    @android.annotation.SuppressLint("NewApi")
    private static File report(Context c, ApplicationExitInfo e, List<ApplicationExitInfo> more, PackageInfo pi,
                               java.util.Map<ApplicationExitInfo, byte[]> traces, String closingLine, boolean ffmpegOnly) {
        int why = e.getReason();
        String when = stamp(e.getTimestamp());
        String crashedIn = versionOf(c, e, pi);
        StringBuilder d = new StringBuilder();
        if (ffmpegOnly && why == ApplicationExitInfo.REASON_CRASH_NATIVE) d.append(FF_CRASH).append(" (the bot restarts the song where it stopped)");
        else if (why == ApplicationExitInfo.REASON_ANR) d.append("The app stopped responding (ANR)");
        else if (recoverable(e)) d.append("A memory error in native code that Android caught while the app went on running (GWP-ASan); the app did not close for it");
        else d.append("Crash in native code (TeamTalk, ffmpeg or Python)");
        d.append(" at ").append(when).append(", in ").append(crashedIn).append('\n');
        if (e.getDescription() != null) d.append("Android says: ").append(e.getDescription()).append('\n');
        if (why == ApplicationExitInfo.REASON_CRASH_NATIVE && e.getStatus() > 0)
            d.append("Signal: ").append(Tombstone.signalName(e.getStatus())).append(' ').append(e.getStatus()).append('\n');
        d.append("Importance: ").append(e.getImportance()).append(", process: ").append(e.getProcessName())
                .append(" (").append(e.getPid()).append(")\n");
        // 1.8: Android's own record of the crash: for a native crash (Android 12+) the
        // tombstone, with the signal and the crashing thread's backtrace; for a
        // "not responding", the threads
        byte[] trace = traces.containsKey(e) ? traces.get(e) : readTrace(e);
        if (why == ApplicationExitInfo.REASON_ANR) {
            if (trace != null) {
                int n = Math.min(trace.length, 96 * 1024);
                d.append("\nThreads at the time:\n").append(new String(trace, 0, n, StandardCharsets.UTF_8));
            }
        } else if (trace != null && trace.length > 0) {
            try {
                d.append("\nWhere it crashed (from Android's crash record):\n").append(Tombstone.describe(trace, 24));
            } catch (Throwable t) {
                d.append("\nCouldn't read Android's crash record: ").append(t).append('\n');
            }
        } else {
            d.append("\nAndroid gave no crash record (backtrace) for this crash")
                    .append(Build.VERSION.SDK_INT < 31 ? " (Android 11 doesn't give one to apps).\n" : ".\n");
        }
        if (!more.isEmpty()) {
            d.append("\nAndroid also recorded these, not reported on their own:\n");
            for (ApplicationExitInfo m : more)
                d.append("- ").append(kindOf(m, traces)).append(" at ").append(stamp(m.getTimestamp()))
                        .append(", in ").append(versionOf(c, m, pi)).append('\n');
        }
        if (closingLine != null) d.append("\nAlso, not an app crash: ").append(closingLine).append('\n');
        // 1.9.1: an ffmpeg crash has ffmpeg's process id; its command line and last lines are kept
        // by the app (SessionLog.ffmpegRun), and the log is the app run's that started that ffmpeg
        int logPid = e.getPid();
        if (ffmpegOnly) {
            String run = SessionLog.ffmpegRunOf(e.getPid());
            if (!run.isEmpty()) d.append("\nThe ffmpeg run that crashed (command line and its last lines):\n").append(run);
            else d.append("\nThe ffmpeg run that crashed isn't kept (only the last ")
                    .append(SessionLog.KEEP_FFMPEG_RUNS).append(" runs are, from Parekoy 1.9.1 on).\n");
            int app = SessionLog.appOfFfmpeg(e.getPid());
            if (app <= 0) app = SessionLog.runAt(e.getTimestamp());
            if (app > 0) logPid = app;
        }
        String srv = SessionLog.serversOf(logPid, e.getTimestamp());
        if (!srv.isEmpty()) d.append("\nServers running at the time: ").append(srv).append('\n');
        List<String> before = SessionLog.linesOf(logPid, e.getTimestamp(), 80);
        if (!before.isEmpty()) {
            d.append("\nLast log lines before the crash:\n");
            for (String l : before) d.append(l).append('\n');
        } else {
            d.append("\nThe log from the run that crashed isn't kept")
                    .append(runOf(c, e) == null ? " (that version didn't save its log).\n" : " (the app has started several times since).\n");
        }
        return write(c, ffmpegOnly && why == ApplicationExitInfo.REASON_CRASH_NATIVE ? FF_CRASH : kindOf(e), null, d.toString(), crashedIn, e.getTimestamp());
    }

    static String reasonName(int why) {
        switch (why) {
            case 0: return "reason not known";
            case 1: return "the app exited by itself";
            case 2: return "stopped by a signal (killed)";
            case 3: return "low memory";
            case 4: return "crash";
            case 5: return "native crash";
            case 6: return "not responding";
            case 7: return "couldn't start";
            case 8: return "a permission changed";
            case 9: return "too much battery or CPU use";
            case 10: return "closed on request (by the user, or by the phone's own manager)";
            case 11: return "force stopped";
            case 12: return "a part it needs stopped";
            case 13: return "other";
            case 14: return "frozen in the background";
            case 15: return "the app was turned off or changed";
            case 16: return "the app was updated";
            default: return "reason " + why;
        }
    }
}
