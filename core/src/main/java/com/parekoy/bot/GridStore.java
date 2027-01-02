package com.parekoy.bot;

import java.io.File;
import java.nio.charset.StandardCharsets;

/**
 * 2.20.23: where a track's beat grid is kept, so it is measured once and not on every play.
 *
 * One small file per track in the Parekoy folder, named after the track's own identity. The grid is
 * re-used only while it still describes the same audio: a local file is keyed by its size and
 * modification time, and a stream by the length the lookup reported, so a replaced or re-uploaded
 * track is measured again instead of being mixed on a stale grid.
 */
public final class GridStore {

    private static final String DIR = "beatgrid";

    private GridStore() { }

    /** A name for this track's grid: its video id when it has one, else a hash of the link. */
    static String key(Track t) {
        if (t == null) return "";
        String id = t.id == null ? "" : t.id.trim();
        if (!id.isEmpty()) return safe(id);
        String u = t.streamUrl == null ? "" : t.streamUrl;
        int q = u.indexOf('?');
        if (q > 0) u = u.substring(0, q);          // the query carries an expiring signature
        return "u" + Integer.toHexString(u.hashCode()) + Integer.toHexString(u.length());
    }

    private static String safe(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < 80; i++) {
            char c = s.charAt(i);
            b.append(Character.isLetterOrDigit(c) || c == '-' || c == '_' ? c : '_');
        }
        return b.toString();
    }

    /** What the grid was measured against, so a replaced track is measured again. */
    static String stamp(Track t) {
        if (t == null) return "";
        String u = t.streamUrl == null ? "" : t.streamUrl;
        File f = u.startsWith("/") ? new File(u) : null;
        if (f != null && f.isFile()) return "file:" + f.length() + ":" + f.lastModified();
        return "stream:" + Math.round(t.duration * 1000);
    }

    private static File dir(File parekoyDir) {
        File d = new File(parekoyDir, DIR);
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    private static File file(File parekoyDir, Track t) {
        String k = key(t);
        return k.isEmpty() ? null : new File(dir(parekoyDir), k + ".json");
    }

    /** The saved grid for this track, or null when there is none or it is for other audio. */
    public static BeatGrid load(File parekoyDir, Track t) {
        File f = file(parekoyDir, t);
        if (f == null || !f.isFile()) return null;
        try {
            String json = new String(Compat.readAllBytes(f), StandardCharsets.UTF_8);
            Object o = Json.parse(json);
            if (!(o instanceof java.util.Map)) return null;
            Object stamp = ((java.util.Map<?, ?>) o).get("stamp");
            if (stamp == null || !stamp.toString().equals(stamp(t))) return null;
            Object g = ((java.util.Map<?, ?>) o).get("grid");
            return g == null ? null : BeatGrid.fromJson(g.toString());
        } catch (Throwable e) {
            return null;
        }
    }

    /** Saves it, and says whether it reached the disk. */
    public static boolean save(File parekoyDir, Track t, BeatGrid g) {
        File f = file(parekoyDir, t);
        if (f == null || g == null) return false;
        try {
            String json = "{\"stamp\": \"" + stamp(t).replace("\\", "\\\\").replace("\"", "\\\"")
                    + "\", \"grid\": " + g.toJson() + "}";
            File tmp = new File(f.getPath() + ".tmp");
            try (java.io.FileOutputStream o = new java.io.FileOutputStream(tmp)) {
                o.write(json.getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(f)) { tmp.delete(); return false; }
            return true;
        } catch (Throwable e) {
            return false;
        }
    }
}
