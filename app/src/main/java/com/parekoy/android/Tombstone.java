package com.parekoy.android;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 1.8: reads Android's native crash record (the "tombstone", Android 12+, given to the app by
 * ApplicationExitInfo.getTraceInputStream()) and turns it into plain text for the crash report:
 * the signal (for example SIGSEGV 11), where it happened, the crashing thread and the top of its
 * backtrace (library and function names), and the app's last Android log lines. It's a protobuf
 * (Android's tombstone.proto); this reads only the fields it needs and skips the rest.
 */
final class Tombstone {
    private Tombstone() { }

    static final class Frame {
        long relPc;
        String function = "", file = "";
        long offset;
    }

    static final class Thread {
        int id;
        String name = "";
        final List<Frame> frames = new ArrayList<>();
    }

    static final class Info {
        int pid, tid;
        int signal;
        String signalName = "", codeName = "", abort = "", fingerprint = "";
        int code;
        boolean hasFault;
        long faultAddress;
        final List<String> causes = new ArrayList<>();
        final Map<Integer, Thread> threads = new LinkedHashMap<>();
        final List<String> logs = new ArrayList<>();
        final List<String> commandLine = new ArrayList<>();   // 1.9: which program crashed
    }

    /** 1.9: what crashed, from the record: "app", "ffmpeg-closing" (ffmpeg, the app's music decoder
     *  child process, crashed in its exit clean-up: exit() / __cxa_finalize on the stack) or
     *  "ffmpeg" (ffmpeg crashed somewhere else). processName is Android's name for the process. */
    static String whatCrashed(byte[] data, String processName) {
        boolean ff = processName != null && processName.contains("libffmpeg");
        boolean closing = false;
        if (data != null && data.length > 0) {
            if (looksLikeText(data)) {
                String t = new String(data, 0, Math.min(data.length, 200_000), StandardCharsets.UTF_8);
                int k = t.indexOf(">>> ");
                if (k >= 0) {
                    int e = t.indexOf(" <<<", k);
                    if (e > k && t.substring(k, e).contains("libffmpeg")) ff = true;
                }
                if (t.matches("(?s).*name: libffmpeg\\.so\\b.*")) ff = true;
                closing = t.contains("__cxa_finalize") || t.matches("(?s).*\\(exit\\+\\d+\\).*");
            } else {
                try {
                    Info i = parse(data);
                    if (!i.commandLine.isEmpty() && i.commandLine.get(0).endsWith("libffmpeg.so")) ff = true;
                    Thread main = i.threads.get(i.pid);
                    if (main != null && main.name.equals("libffmpeg.so")) ff = true;
                    Thread crash = i.threads.get(i.tid);
                    if (crash != null) {
                        if (crash.name.equals("libffmpeg.so")) ff = true;
                        for (Frame f : crash.frames)
                            if (f.function.equals("__cxa_finalize") || f.function.equals("exit") || f.function.equals("__cxa_thread_finalize")) {
                                closing = true;
                                break;
                            }
                    }
                } catch (Throwable ignored) { }
            }
        }
        return !ff ? "app" : closing ? "ffmpeg-closing" : "ffmpeg";
    }

    /** Text tombstones (Android 11) are passed through; protobuf ones are decoded. */
    static String describe(byte[] data, int maxFrames) {
        if (data == null || data.length == 0) return "";
        if (looksLikeText(data)) {
            String t = new String(data, StandardCharsets.UTF_8);
            return t.length() > 12000 ? t.substring(0, 12000) + "\n..." : t;
        }
        try {
            return format(parse(data), maxFrames);
        } catch (Throwable e) {
            return "(Android's crash record couldn't be read: " + e + ")";
        }
    }

    private static boolean looksLikeText(byte[] d) {
        int n = Math.min(d.length, 64);
        for (int i = 0; i < n; i++) {
            int b = d[i] & 0xff;
            if (b < 9 || (b > 13 && b < 32)) return false;
        }
        return true;
    }

    static String format(Info t, int maxFrames) {
        StringBuilder b = new StringBuilder();
        b.append("Signal: ").append(t.signalName.isEmpty() ? signalName(t.signal) : t.signalName).append(' ').append(t.signal);
        if (!t.codeName.isEmpty()) b.append(" (").append(t.codeName).append(')');
        if (t.hasFault) b.append(", fault address 0x").append(Long.toHexString(t.faultAddress));
        b.append('\n');
        for (String c : t.causes) b.append("Cause: ").append(c).append('\n');
        if (!t.abort.isEmpty()) b.append("Abort message: ").append(t.abort).append('\n');
        Thread crash = t.threads.get(t.tid);
        if (crash != null) {
            b.append("Crashing thread: \"").append(crash.name).append("\" (tid ").append(crash.id).append(")\n");
            String where = where(crash);
            if (!where.isEmpty()) b.append("Crashed in: ").append(where).append('\n');
            b.append("Backtrace (top ").append(Math.min(maxFrames, crash.frames.size())).append(" of ").append(crash.frames.size()).append("):\n");
            for (int i = 0; i < crash.frames.size() && i < maxFrames; i++) {
                Frame f = crash.frames.get(i);
                b.append(String.format(Locale.US, "  #%02d pc %08x  %s", i, f.relPc, f.file.isEmpty() ? "?" : f.file));
                if (!f.function.isEmpty()) b.append(" (").append(f.function).append('+').append(f.offset).append(')');
                b.append('\n');
            }
        } else {
            b.append("Crashing thread: tid ").append(t.tid).append(" (no backtrace in the record)\n");
        }
        if (!t.logs.isEmpty()) {
            b.append("\nAndroid log just before the crash:\n");
            int from = Math.max(0, t.logs.size() - 40);
            for (int i = from; i < t.logs.size(); i++) b.append(t.logs.get(i)).append('\n');
        }
        return b.toString();
    }

    /** The first frame that is in the app's own libraries (TeamTalk, ffmpeg, Python, ...), else the top one. */
    static String where(Thread th) {
        Frame pick = null;
        for (Frame f : th.frames) {
            String low = f.file.toLowerCase(Locale.ROOT);
            if (low.contains("com.parekoy") || low.contains("teamtalk") || low.contains("ffmpeg") || low.contains("python")
                    || low.contains("libav") || low.contains("libsw")) { pick = f; break; }
        }
        if (pick == null && !th.frames.isEmpty()) pick = th.frames.get(0);
        if (pick == null) return "";
        String lib = pick.file;
        int s = lib.lastIndexOf('/');
        if (s >= 0) lib = lib.substring(s + 1);
        return lib + (pick.function.isEmpty() ? "" : " (" + pick.function + ")");
    }

    static String signalName(int n) {
        switch (n) {
            case 4: return "SIGILL";
            case 5: return "SIGTRAP";
            case 6: return "SIGABRT";
            case 7: return "SIGBUS";
            case 8: return "SIGFPE";
            case 9: return "SIGKILL";
            case 11: return "SIGSEGV";
            case 13: return "SIGPIPE";
            case 15: return "SIGTERM";
            case 31: return "SIGSYS";
            default: return "signal";
        }
    }

    // ------------------------------------------------------------------ protobuf

    private static final class Reader {
        final byte[] d;
        int p;
        final int end;
        Reader(byte[] d, int from, int to) { this.d = d; p = from; end = to; }
        boolean more() { return p < end; }
        long varint() {
            long v = 0;
            int s = 0;
            while (true) {
                if (p >= end) throw new IllegalStateException("truncated");
                int b = d[p++] & 0xff;
                v |= (long) (b & 0x7f) << s;
                if (b < 0x80) return v;
                s += 7;
                if (s > 63) throw new IllegalStateException("bad varint");
            }
        }
        /** The bytes of a length-delimited field: [from, to). */
        int[] bytes() {
            int n = (int) varint();
            if (n < 0 || p + n > end) throw new IllegalStateException("truncated");
            int[] r = {p, p + n};
            p += n;
            return r;
        }
        String string() { int[] r = bytes(); return new String(d, r[0], r[1] - r[0], StandardCharsets.UTF_8); }
        void skip(int wire) {
            switch (wire) {
                case 0: varint(); break;
                case 1: p += 8; break;
                case 2: bytes(); break;
                case 5: p += 4; break;
                default: throw new IllegalStateException("bad wire type " + wire);
            }
            if (p > end) throw new IllegalStateException("truncated");
        }
    }

    static Info parse(byte[] d) {
        Info t = new Info();
        Reader r = new Reader(d, 0, d.length);
        while (r.more()) {
            long key = r.varint();
            int f = (int) (key >>> 3), w = (int) (key & 7);
            if (f == 2 && w == 2) t.fingerprint = r.string();
            else if (f == 5 && w == 0) t.pid = (int) r.varint();
            else if (f == 6 && w == 0) t.tid = (int) r.varint();
            else if (f == 9 && w == 2) t.commandLine.add(r.string());
            else if (f == 10 && w == 2) signal(d, r.bytes(), t);
            else if (f == 14 && w == 2) t.abort = r.string();
            else if (f == 15 && w == 2) {
                int[] b = r.bytes();
                Reader c = new Reader(d, b[0], b[1]);
                while (c.more()) {
                    long k = c.varint();
                    if ((k >>> 3) == 1 && (k & 7) == 2) t.causes.add(c.string()); else c.skip((int) (k & 7));
                }
            } else if (f == 16 && w == 2) {
                int[] b = r.bytes();
                Reader e = new Reader(d, b[0], b[1]);
                int keyId = 0;
                Thread th = null;
                while (e.more()) {
                    long k = e.varint();
                    int ef = (int) (k >>> 3), ew = (int) (k & 7);
                    if (ef == 1 && ew == 0) keyId = (int) e.varint();
                    else if (ef == 2 && ew == 2) th = thread(d, e.bytes());
                    else e.skip(ew);
                }
                if (th != null) t.threads.put(th.id != 0 ? th.id : keyId, th);
            } else if (f == 18 && w == 2) logBuffer(d, r.bytes(), t);
            else r.skip(w);
        }
        return t;
    }

    private static void signal(byte[] d, int[] b, Info t) {
        Reader r = new Reader(d, b[0], b[1]);
        while (r.more()) {
            long k = r.varint();
            int f = (int) (k >>> 3), w = (int) (k & 7);
            if (f == 1 && w == 0) t.signal = (int) r.varint();
            else if (f == 2 && w == 2) t.signalName = r.string();
            else if (f == 3 && w == 0) t.code = (int) r.varint();
            else if (f == 4 && w == 2) t.codeName = r.string();
            else if (f == 8 && w == 0) t.hasFault = r.varint() != 0;
            else if (f == 9 && w == 0) t.faultAddress = r.varint();
            else r.skip(w);
        }
    }

    private static Thread thread(byte[] d, int[] b) {
        Thread th = new Thread();
        Reader r = new Reader(d, b[0], b[1]);
        while (r.more()) {
            long k = r.varint();
            int f = (int) (k >>> 3), w = (int) (k & 7);
            if (f == 1 && w == 0) th.id = (int) r.varint();
            else if (f == 2 && w == 2) th.name = r.string();
            else if (f == 4 && w == 2) {
                int[] fb = r.bytes();
                Reader q = new Reader(d, fb[0], fb[1]);
                Frame fr = new Frame();
                while (q.more()) {
                    long kk = q.varint();
                    int ff = (int) (kk >>> 3), ww = (int) (kk & 7);
                    if (ff == 1 && ww == 0) fr.relPc = q.varint();
                    else if (ff == 4 && ww == 2) fr.function = q.string();
                    else if (ff == 5 && ww == 0) fr.offset = q.varint();
                    else if (ff == 6 && ww == 2) fr.file = q.string();
                    else q.skip(ww);
                }
                th.frames.add(fr);
            } else r.skip(w);
        }
        return th;
    }

    private static void logBuffer(byte[] d, int[] b, Info t) {
        Reader r = new Reader(d, b[0], b[1]);
        while (r.more()) {
            long k = r.varint();
            int f = (int) (k >>> 3), w = (int) (k & 7);
            if (f == 2 && w == 2) {
                int[] mb = r.bytes();
                Reader m = new Reader(d, mb[0], mb[1]);
                String ts = "", tag = "", msg = "";
                int prio = 0;
                while (m.more()) {
                    long kk = m.varint();
                    int ff = (int) (kk >>> 3), ww = (int) (kk & 7);
                    if (ff == 1 && ww == 2) ts = m.string();
                    else if (ff == 4 && ww == 0) prio = (int) m.varint();
                    else if (ff == 5 && ww == 2) tag = m.string();
                    else if (ff == 6 && ww == 2) msg = m.string();
                    else m.skip(ww);
                }
                if (t.logs.size() < 400) t.logs.add(ts + " " + "??VDIWEF".charAt(Math.max(0, Math.min(7, prio))) + " " + tag + ": " + msg.trim());
            } else r.skip(w);
        }
    }
}
