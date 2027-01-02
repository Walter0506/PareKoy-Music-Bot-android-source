package com.parekoy.bot;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 2.20.13: scheduled playlist blocks.
 *
 * Walter: "pag oras na niya, tutugtog na dapat kung anong oras naka-schedule", "kung marami yung
 * playlist na yon, kung hindi natapos ngayong araw yon, sa susunod na araw tutugtog yung mga
 * natira pa hanggang maubos", and then the shape he settled: every block has a start time and an
 * end time; a block stops at its end time and resumes the leftovers at the next start time until
 * the playlist is exhausted.
 *
 * A block is one of two kinds:
 *   "link" - a playlist link. Its tracks are fetched once, the first time it runs, and kept in this
 *            file, so the leftovers are always counted against the same list.
 *   "file" - a JSON playlist uploaded in the app, which lands in the playlist folder like any other
 *            playlist, so the block is just its name.
 *
 * The schedule is one file in the Parekoy folder, beside the playlist folder, so it survives the
 * app being closed or restarted and every running bot reads the same one. The app writes the
 * blocks; a bot only moves a cursor, keeps the fetched tracks and writes the day it last started.
 */
public final class Blocks {

    private Blocks() { }

    public static final String FILE = "schedule.json";
    public static final String KIND_LINK = "link";
    public static final String KIND_FILE = "file";
    private static final Object LOCK = new Object();

    /** One block: a start, an end, a playlist, and where the last run stopped. */
    public static final class Block {
        public String id = "";
        public String kind = KIND_FILE;
        /** The playlist name for a file block, the link for a link block. */
        public String source = "";
        public int startHour;
        public int startMinute;
        public int endHour;
        public int endMinute;
        public boolean on = true;
        /** Index of the next song to play: where the last run stopped. */
        public int cursor;
        /** The day it last started (yyyy-mm-dd), "" when it never has. */
        public String lastDay = "";
        /** A link block's fetched tracks, as a JSON array of {title,url}; "" until it has run. */
        public String tracks = "";

        public String start() { return String.format(Locale.ROOT, "%02d:%02d", startHour, startMinute); }

        public String end() { return String.format(Locale.ROOT, "%02d:%02d", endHour, endMinute); }

        public int startMin() { return startHour * 60 + startMinute; }

        public int endMin() { return endHour * 60 + endMinute; }

        public boolean isLink() { return KIND_LINK.equals(kind); }

        /** True while the block's own window is open. An end before the start runs past midnight. */
        public boolean inWindow(int nowMin) {
            int s = startMin(), e = endMin();
            if (s == e) return false;
            if (e > s) return nowMin >= s && nowMin < e;
            return nowMin >= s || nowMin < e;
        }
    }

    public static File file(File parekoyDir) { return new File(parekoyDir, FILE); }

    /** The schedule beside the playlist folder - both live in the Parekoy folder. */
    public static File beside(File playlistDir) {
        if (playlistDir == null) return null;
        File parent = playlistDir.getParentFile();
        return file(parent == null ? playlistDir : parent);
    }

    public static List<Block> load(File f) {
        synchronized (LOCK) { return loadUnlocked(f); }
    }

    /** 2.20.21: a file we could not read must never be saved over with an empty list, which is
     *  what used to happen when the read threw (on Android 7 the read itself threw, and every
     *  block start then wrote the schedule away). */
    private static final java.util.Set<String> UNREADABLE = new java.util.HashSet<>();

    private static List<Block> loadUnlocked(File f) {
        List<Block> out = new ArrayList<>();
        if (f == null || !f.isFile()) return out;
        try {
            String text = new String(Compat.readAllBytes(f), StandardCharsets.UTF_8);
            Object o = Json.parse(text);
            if (!(o instanceof Map)) return out;
            Object list = ((Map<?, ?>) o).get("blocks");
            if (!(list instanceof List)) return out;
            for (Object x : (List<?>) list) {
                if (!(x instanceof Map)) continue;
                Map<?, ?> m = (Map<?, ?>) x;
                Block b = new Block();
                b.id = str(m.get("id"));
                b.kind = KIND_LINK.equalsIgnoreCase(str(m.get("kind"))) ? KIND_LINK : KIND_FILE;
                b.source = str(m.get("source"));
                b.startHour = (int) num(m.get("startHour"));
                b.startMinute = (int) num(m.get("startMinute"));
                b.endHour = (int) num(m.get("endHour"));
                b.endMinute = (int) num(m.get("endMinute"));
                b.on = !"false".equalsIgnoreCase(str(m.get("on")));
                b.cursor = (int) num(m.get("cursor"));
                b.lastDay = str(m.get("lastDay"));
                Object tr = m.get("tracks");
                b.tracks = tr instanceof List ? jsonTracks((List<?>) tr) : "";
                if (b.id.isEmpty() || b.source.trim().isEmpty()) continue;
                if (!validTime(b.startHour, b.startMinute) || !validTime(b.endHour, b.endMinute)) continue;
                out.add(b);
            }
            UNREADABLE.remove(f.getPath());
        } catch (Throwable ignored) {
            UNREADABLE.add(f.getPath());
            return out;
        }
        out.sort((a, b) -> a.startMin() != b.startMin()
                ? Integer.compare(a.startMin(), b.startMin())
                : Integer.compare(a.endMin(), b.endMin()));
        return out;
    }

    private static boolean validTime(int h, int m) { return h >= 0 && h <= 23 && m >= 0 && m <= 59; }

    public static boolean save(File f, List<Block> blocks) {
        synchronized (LOCK) { return saveUnlocked(f, blocks); }
    }

    private static boolean saveUnlocked(File f, List<Block> blocks) {
        if (f == null) return false;
        // 2.20.21: never write an empty schedule over a file that could not be read.
        if (blocks.isEmpty() && UNREADABLE.contains(f.getPath())) return false;
        try {
            File parent = f.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            File tmp = new File(f.getPath() + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(toJson(blocks).getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(f)) { tmp.delete(); return false; }
            UNREADABLE.remove(f.getPath());
            return true;
        } catch (Throwable ignored) { return false; }
    }

    /**
     * Moves a block's cursor (and the day it last started) and saves it in one step, so two bots
     * writing at the same time cannot lose each other's songs.
     */
    public static void mark(File f, String id, int cursor, String lastDay) {
        synchronized (LOCK) {
            List<Block> all = loadUnlocked(f);
            for (Block b : all) {
                if (b.id.equals(id)) {
                    b.cursor = cursor;
                    if (lastDay != null) b.lastDay = lastDay;
                }
            }
            saveUnlocked(f, all);
        }
    }

    /** Keeps the tracks a link block fetched, so the leftovers are counted against the same list. */
    public static void setTracks(File f, String id, String tracksJson) {
        synchronized (LOCK) {
            List<Block> all = loadUnlocked(f);
            for (Block b : all) if (b.id.equals(id)) b.tracks = tracksJson == null ? "" : tracksJson;
            saveUnlocked(f, all);
        }
    }

    /**
     * The block that should start now: switched on, its start time has come today, its window is
     * still open, and it has not started today yet. The latest such block wins, so a schedule whose
     * time passed while the app was closed still starts when the app is back inside the window,
     * and a later block takes over an earlier one.
     */
    public static Block due(List<Block> blocks, int nowMin, String today) {
        if (blocks == null) return null;
        String day = today == null ? "" : today;
        Block best = null;
        int bestMin = -1;
        for (Block b : blocks) {
            if (!b.on) continue;
            if (day.equals(b.lastDay)) continue;
            if (b.startMin() > nowMin) continue;
            if (!b.inWindow(nowMin)) continue;
            if (b.startMin() > bestMin) { bestMin = b.startMin(); best = b; }
        }
        return best;
    }

    /** True when the block's window has closed, so it plays no more songs until the next start. */
    public static boolean over(Block b, int nowMin) {
        if (b == null) return false;
        return !b.inWindow(nowMin);
    }

    /** Where the next run starts: the leftover cursor, and 0 (the top) once the playlist is used up. */
    public static int nextIndex(Block b, int total) {
        if (total <= 0) return 0;
        int c = b == null ? 0 : b.cursor;
        if (c < 0 || c >= total) return 0;
        return c;
    }

    /** How many songs the next run still has. */
    public static int left(Block b, int total) {
        if (total <= 0) return 0;
        return total - nextIndex(b, total);
    }

    // ------------------------------------------------------------------ reading and writing

    private static String toJson(List<Block> blocks) {
        StringBuilder b = new StringBuilder();
        b.append("{\n  \"version\": 1,\n  \"blocks\": [");
        boolean first = true;
        for (Block x : blocks == null ? new ArrayList<Block>() : blocks) {
            if (!first) b.append(',');
            first = false;
            b.append("\n    {\"id\": ").append(quote(x.id))
             .append(", \"kind\": ").append(quote(x.kind))
             .append(", \"source\": ").append(quote(x.source))
             .append(", \"startHour\": ").append(x.startHour)
             .append(", \"startMinute\": ").append(x.startMinute)
             .append(", \"endHour\": ").append(x.endHour)
             .append(", \"endMinute\": ").append(x.endMinute)
             .append(", \"on\": ").append(x.on)
             .append(", \"cursor\": ").append(x.cursor)
             .append(", \"lastDay\": ").append(quote(x.lastDay))
             .append(", \"tracks\": ").append(x.tracks == null || x.tracks.trim().isEmpty() ? "[]" : x.tracks)
             .append('}');
        }
        if (!first) b.append('\n');
        b.append("  ]\n}\n");
        return b.toString();
    }

    private static String jsonTracks(List<?> tracks) {
        StringBuilder b = new StringBuilder("[");
        boolean first = true;
        for (Object x : tracks) {
            if (!(x instanceof Map)) continue;
            Map<?, ?> m = (Map<?, ?>) x;
            if (!first) b.append(',');
            first = false;
            b.append("{\"title\": ").append(quote(str(m.get("title"))))
             .append(", \"url\": ").append(quote(str(m.get("url")))).append('}');
        }
        return b.append(']').toString();
    }

    private static String quote(String s) {
        if (s == null) return "\"\"";
        StringBuilder b = new StringBuilder(s.length() + 2).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c == '\r') b.append(' ');
            else if (c < 0x20) b.append(' ');
            else b.append(c);
        }
        return b.append('"').toString();
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }

    private static double num(Object o) {
        if (o instanceof Number) return ((Number) o).doubleValue();
        try { return Double.parseDouble(String.valueOf(o)); } catch (Exception e) { return 0; }
    }
}
