package com.parekoy.android;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * 1.8: the app's log lines on disk while the app runs (session.log in the app's private files,
 * at most about 400 KB, then it keeps the newest half). Each run's file starts with a line naming
 * the run: its process id, the app version and when it started. When the app starts, the last
 * runs' files move down (session-1.log is the run before this one, up to session-3.log), so a
 * crash report made later shows the lines of the run that actually crashed, found by its process
 * id, and never the lines of a later start. The servers that were running are kept the same way.
 */
final class SessionLog {
    private SessionLog() { }

    static final int KEEP_RUNS = 3;
    private static final long MAX = 400 * 1024;
    private static final String HEAD = "#run ";
    private static File dir, cur, curServers;
    private static String head;
    private static Writer w;
    private static long size;
    private static final Object LOCK = new Object();

    /** This run's details, as written on the first line of its file. */
    static final class Run {
        final int pid;
        final long versionCode;
        final String versionName;
        final long start;
        Run(int pid, long versionCode, String versionName, long start) {
            this.pid = pid; this.versionCode = versionCode; this.versionName = versionName; this.start = start;
        }
        String line() {
            return HEAD + "pid=" + pid + " vc=" + versionCode + " vn=" + versionName + " start=" + start;
        }
        static Run parse(String l) {
            if (l == null || !l.startsWith(HEAD)) return null;
            try {
                int pid = 0; long vc = 0, st = 0; String vn = "?";
                for (String part : l.substring(HEAD.length()).trim().split(" ")) {
                    int eq = part.indexOf('=');
                    if (eq < 0) continue;
                    String k = part.substring(0, eq), v = part.substring(eq + 1);
                    if (k.equals("pid")) pid = Integer.parseInt(v);
                    else if (k.equals("vc")) vc = Long.parseLong(v);
                    else if (k.equals("vn")) vn = v;
                    else if (k.equals("start")) st = Long.parseLong(v);
                }
                return pid > 0 ? new Run(pid, vc, vn, st) : null;
            } catch (Throwable e) {
                return null;
            }
        }
    }

    static void start(Context c, Run run) {
        synchronized (LOCK) {
            if (cur != null) return;
            dir = new File(c.getFilesDir(), "logs");
            dir.mkdirs();
            cur = new File(dir, "session.log");
            curServers = new File(dir, "servers.txt");
            // the old single "previous" files of the first 1.8 builds
            new File(dir, "session-previous.log").delete();
            new File(dir, "servers-previous.txt").delete();
            rotate("session", ".log");
            rotate("servers", ".txt");
            head = run.line();
            open(false);
        }
    }

    private static void rotate(String name, String ext) {
        new File(dir, name + "-" + KEEP_RUNS + ext).delete();
        for (int i = KEEP_RUNS - 1; i >= 1; i--) {
            File f = new File(dir, name + "-" + i + ext);
            if (f.isFile()) f.renameTo(new File(dir, name + "-" + (i + 1) + ext));
        }
        File now = new File(dir, name + ext);
        if (now.isFile()) now.renameTo(new File(dir, name + "-1" + ext));
    }

    private static void open(boolean append) {
        try {
            if (w != null) w.close();
        } catch (Throwable ignored) { }
        try {
            w = new OutputStreamWriter(new FileOutputStream(cur, append), StandardCharsets.UTF_8);
            size = append ? cur.length() : 0;
            if (!append && head != null) { w.write(head); w.write('\n'); w.flush(); size += head.length() + 1; }
        } catch (Throwable e) {
            w = null;
        }
    }

    /**
     * 1.9.2: a line is only queued here, and a background thread writes it. 1.9.1 wrote and
     * flushed every line to storage on the thread that logged it (the bot's own thread, while
     * holding the log's lock), so a slow phone storage (seen on Samsung) held up the bot's replies.
     * The writer wakes at once, so a crash loses at most the last few milliseconds of lines.
     */
    private static final java.util.concurrent.LinkedBlockingQueue<String> pending =
            new java.util.concurrent.LinkedBlockingQueue<>();
    private static Thread writer;

    // lines leave the queue only under LOCK, so a reader or a new run never misses one in flight
    private static final java.util.concurrent.Semaphore signal = new java.util.concurrent.Semaphore(0);

    static void add(String line) {
        if (line == null) return;
        pending.offer(line);
        signal.release();
        startWriter();
    }

    private static synchronized void startWriter() {
        if (writer != null) return;
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    signal.acquire();
                    signal.drainPermits();
                    synchronized (LOCK) { drainLocked(); }
                } catch (InterruptedException e) {
                    return;
                } catch (Throwable ignored) {
                }
            }
        }, "parekoy-log-writer");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        writer = t;
        t.start();
    }

    /** Writes what is still queued now (readers, tests and crash reports see every line). */
    static void flush() {
        synchronized (LOCK) { drainLocked(); }
    }

    private static void drainLocked() {
        if (pending.isEmpty()) return;
        java.util.ArrayList<String> batch = new java.util.ArrayList<>();
        pending.drainTo(batch);
        writeLocked(batch);
    }

    private static void writeLocked(List<String> lines) {
        if (w == null || lines.isEmpty()) return;
        try {
            for (String line : lines) {
                if (size > MAX) {
                    // keep the newest half (and the run's first line), so the lines before a crash are always there
                    w.flush();
                    List<String> keep = tail(cur, 1500, false);
                    open(false);
                    for (String l : keep) { w.write(l); w.write('\n'); size += l.length() + 1; }
                }
                w.write(line);
                w.write('\n');
                size += line.length() + 1;
            }
            w.flush();   // once per batch: a native crash gives no chance to flush later
        } catch (Throwable ignored) { }
    }

    static void servers(List<String> titles) {
        synchronized (LOCK) {
            if (curServers == null) return;
            try (Writer s = new OutputStreamWriter(new FileOutputStream(curServers, false), StandardCharsets.UTF_8)) {
                if (head != null) s.write(head + "\n");
                s.write(titles == null || titles.isEmpty() ? "none" : android.text.TextUtils.join(", ", titles));
            } catch (Throwable ignored) { }
        }
    }

    /** The file of an earlier run (session-1.log and on) whose process id was pid and that had
     *  started by the time given; null when none of the kept runs is that one. */
    private static File runFile(String name, String ext, int pid, long before) {
        if (dir == null) return null;
        drainLocked();
        // 1.9.1: the run going now too. An ffmpeg crash is filed while the app keeps running, so its
        // report looked only in the earlier runs and said "The log from the run that crashed isn't kept".
        File now = new File(dir, name + ext);
        if (now.isFile()) {
            Run r = Run.parse(firstLine(now));
            if (r != null && r.pid == pid && (before <= 0 || r.start <= before)) return now;
        }
        for (int i = 1; i <= KEEP_RUNS; i++) {
            File f = new File(dir, name + "-" + i + ext);
            if (!f.isFile()) continue;
            Run r = Run.parse(firstLine(f));
            if (r != null && r.pid == pid && (before <= 0 || r.start <= before)) return f;
        }
        return null;
    }

    /** 1.9.1: the app run (its process id) that was going at time t, newest first; 0 if none is kept. */
    static int runAt(long t) {
        synchronized (LOCK) {
            if (dir == null) return 0;
            drainLocked();
            Run best = null;
            java.util.ArrayList<File> fs = new java.util.ArrayList<>();
            fs.add(new File(dir, "session.log"));
            for (int i = 1; i <= KEEP_RUNS; i++) fs.add(new File(dir, "session-" + i + ".log"));
            for (File f : fs) {
                if (!f.isFile()) continue;
                Run r = Run.parse(firstLine(f));
                if (r != null && r.start <= t && (best == null || r.start > best.start)) best = r;
            }
            return best == null ? 0 : best.pid;
        }
    }

    // ------------------------------------------------------------------ 1.9.1 ffmpeg runs
    static final int KEEP_FFMPEG_RUNS = 16;
    private static final String FF_HEAD = "=== ffmpeg run ";

    /** Keeps the last ffmpeg runs (command line and last lines), so the report of an ffmpeg crash
     *  can show the run that crashed: Android's crash record has only ffmpeg's process id. */
    static void ffmpegRun(long ffPid, String cmd, int exit, List<String> stderr) {
        synchronized (LOCK) {
            if (dir == null) return;
            File f = new File(dir, "ffmpeg-runs.txt");
            List<String> old = tail(f, 4000, false);
            java.util.ArrayList<List<String>> blocks = new java.util.ArrayList<>();
            for (String l : old) {
                if (l.startsWith(FF_HEAD) || blocks.isEmpty()) blocks.add(new java.util.ArrayList<>());
                blocks.get(blocks.size() - 1).add(l);
            }
            java.util.ArrayList<String> b = new java.util.ArrayList<>();
            b.add(FF_HEAD + "ffpid=" + ffPid + " app=" + android.os.Process.myPid() + " exit=" + exit
                    + " end=" + System.currentTimeMillis() + " (" + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                    java.util.Locale.US).format(new java.util.Date()) + ")");
            b.add("Command: " + cmd);
            for (String l : stderr) b.add("  " + l);
            blocks.add(b);
            while (blocks.size() > KEEP_FFMPEG_RUNS) blocks.remove(0);
            try (Writer o = new java.io.OutputStreamWriter(new java.io.FileOutputStream(f), StandardCharsets.UTF_8)) {
                for (List<String> bl : blocks) for (String l : bl) o.write(l + "\n");
            } catch (Throwable ignored) { }
        }
    }

    /** The kept run of the ffmpeg that had process id ffPid ("" if it isn't kept). */
    static String ffmpegRunOf(long ffPid) {
        synchronized (LOCK) {
            if (dir == null) return "";
            StringBuilder out = new StringBuilder();
            boolean in = false;
            for (String l : tail(new File(dir, "ffmpeg-runs.txt"), 4000, false)) {
                if (l.startsWith(FF_HEAD)) {
                    if (in) break;
                    in = l.startsWith(FF_HEAD + "ffpid=" + ffPid + " ");
                }
                if (in) out.append(l).append('\n');
            }
            return out.toString();
        }
    }

    /** The app's process id that ran that ffmpeg (0 if unknown). */
    static int appOfFfmpeg(long ffPid) {
        String b = ffmpegRunOf(ffPid);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(" app=(\\d+) ").matcher(b);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    /** The last lines of the earlier run that had process id pid (empty: that run's log isn't kept). */
    static List<String> linesOf(int pid, long before, int n) {
        synchronized (LOCK) {
            File f = runFile("session", ".log", pid, before);
            return f == null ? new ArrayList<>() : tail(f, n, true);
        }
    }

    /** The servers that earlier run had going ("": not known). */
    static String serversOf(int pid, long before) {
        synchronized (LOCK) {
            File f = runFile("servers", ".txt", pid, before);
            if (f == null) return "";
            List<String> l = tail(f, 1, true);
            return l.isEmpty() ? "" : l.get(0);
        }
    }

    private static String firstLine(File f) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            return r.readLine();
        } catch (Throwable e) {
            return null;
        }
    }

    private static List<String> tail(File f, int n, boolean dropHead) {
        ArrayDeque<String> q = new ArrayDeque<>();
        if (f == null || !f.isFile()) return new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String l;
            while ((l = r.readLine()) != null) {
                if (l.startsWith(HEAD)) continue;
                q.add(l);
                if (q.size() > n) q.poll();
            }
        } catch (Throwable ignored) { }
        return new ArrayList<>(q);
    }

    /** For the tests: forget the files so start() runs again. */
    static void resetForTest() {
        synchronized (LOCK) {
            drainLocked();
            pending.clear();
            try { if (w != null) w.close(); } catch (Throwable ignored) { }
            w = null; cur = null; curServers = null; dir = null; head = null; size = 0;
        }
    }
}
