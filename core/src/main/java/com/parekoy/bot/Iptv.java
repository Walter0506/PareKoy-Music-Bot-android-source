package com.parekoy.bot;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 2.17: the IPTV player's lists. An M3U or M3U8 file is what IPTV providers hand out: a line
 * "#EXTINF:-1 tvg-name=...,Channel name" for each channel, then the channel's address on the next
 * line. The user drops those files into a folder called ITB inside the Parekoy folder, and the TV
 * command reads them from there.
 */
public final class Iptv {

    /** One channel: what to call it, and where it streams from. */
    public static final class Channel {
        public final String name, url, group;
        Channel(String name, String url, String group) { this.name = name; this.url = url; this.group = group; }
    }

    /** One file in ITB, with the channels it holds. */
    public static final class Playlist {
        public final String name;      // the file name without .m3u / .m3u8
        public final File file;
        public final List<Channel> channels;
        Playlist(String name, File file, List<Channel> channels) {
            this.name = name; this.file = file; this.channels = channels;
        }
    }

    private Iptv() { }

    /** The folder the user drops playlists into: Parekoy/ITB. Made when it isn't there. */
    public static File folder(Platform pf) {
        File f = new File(pf.parekoyDir(), "ITB");
        if (!f.isDirectory()) f.mkdirs();
        return f;
    }

    /** Every .m3u / .m3u8 in ITB, in name order, with its channels read. Files that hold no
     *  channel are left out, so the numbered list only shows lists that can actually play. */
    public static List<Playlist> playlists(Platform pf) {
        List<Playlist> out = new ArrayList<>();
        File dir = folder(pf);
        File[] files = dir.listFiles();
        if (files == null) return out;
        Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : files) {
            String n = f.getName().toLowerCase(java.util.Locale.ROOT);
            boolean m3u = n.endsWith(".m3u") || n.endsWith(".m3u8");
            boolean json = n.endsWith(".json");
            if (!m3u && !json) continue;
            if (!f.isFile()) continue;
            String text;
            try { text = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8); }
            catch (Exception e) { continue; }
            List<Channel> ch = json ? parseJson(text) : parse(text);
            if (ch.isEmpty()) continue;
            // 2.17: the list shows the title the file itself carries, and only falls back to the
            // file name when it carries none.
            String name = m3u ? playlistTitle(text) : jsonTitle(text);
            if (name == null || name.trim().isEmpty())
                name = f.getName().replaceFirst("(?i)\\.(m3u8?|json)$", "");
            out.add(new Playlist(name.trim(), f, ch));
        }
        return out;
    }

    /** Reads an M3U: an #EXTINF line names the next address, anything else is a comment. */
    public static List<Channel> parse(String text) {
        List<Channel> out = new ArrayList<>();
        if (text == null) return out;
        String pendingName = null, pendingGroup = null;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF")) {
                pendingGroup = attribute(line, "group-title");
                int comma = line.lastIndexOf(',');
                pendingName = comma >= 0 && comma + 1 < line.length() ? line.substring(comma + 1).trim() : null;
                if (pendingName != null && pendingName.isEmpty()) pendingName = null;
            } else if (line.startsWith("#")) {
                continue;                     // #EXTM3U, #EXTVLCOPT and the like
            } else {
                String name = pendingName != null ? pendingName : nameFromUrl(line);
                out.add(new Channel(name, line, pendingGroup));
                pendingName = null;
                pendingGroup = null;
            }
        }
        return out;
    }

    /** The name an M3U carries for itself: "#PLAYLIST:Pilipino", or a title attribute on #EXTM3U. */
    public static String playlistTitle(String text) {
        if (text == null) return null;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            String low = line.toLowerCase(java.util.Locale.ROOT);
            if (low.startsWith("#playlist:")) return line.substring("#playlist:".length()).trim();
            if (low.startsWith("#extm3u")) {
                String t = attribute(line, "name");
                if (t == null) t = attribute(line, "title");
                if (t != null && !t.isEmpty()) return t;
            }
        }
        return null;
    }

    /** A JSON list: either [{"name":..,"url":..}, ...] or {"name":..,"channels":[...]}. */
    @SuppressWarnings("unchecked")
    public static List<Channel> parseJson(String text) {
        List<Channel> out = new ArrayList<>();
        try {
            Object o = Json.parse(text);
            Object list = o;
            if (o instanceof java.util.Map) {
                java.util.Map<String, Object> m = (java.util.Map<String, Object>) o;
                for (String k : new String[]{"channels", "items", "streams", "list"}) {
                    if (m.get(k) instanceof List) { list = m.get(k); break; }
                }
            }
            if (!(list instanceof List)) return out;
            for (Object x : (List<Object>) list) {
                if (!(x instanceof java.util.Map)) continue;
                java.util.Map<String, Object> m = (java.util.Map<String, Object>) x;
                String url = str(m.get("url"));
                if (url.isEmpty()) url = str(m.get("link"));
                if (url.isEmpty()) url = str(m.get("stream"));
                if (url.isEmpty()) continue;
                String name = str(m.get("name"));
                if (name.isEmpty()) name = str(m.get("title"));
                if (name.isEmpty()) name = nameFromUrl(url);
                out.add(new Channel(name, url, str(m.get("group"))));
            }
        } catch (Exception ignored) { }
        return out;
    }

    public static String jsonTitle(String text) {
        try {
            Object o = Json.parse(text);
            if (o instanceof java.util.Map) {
                java.util.Map<String, Object> m = (java.util.Map<String, Object>) o;
                String n = str(m.get("name"));
                if (n.isEmpty()) n = str(m.get("title"));
                if (!n.isEmpty()) return n;
            }
        } catch (Exception ignored) { }
        return null;
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }

    private static String attribute(String line, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile(key + "=\"([^\"]*)\"", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(line);
        return m.find() ? m.group(1).trim() : null;
    }

    /** A channel line with no #EXTINF above it: use the last part of its address as the name. */
    private static String nameFromUrl(String url) {
        String s = url;
        int q = s.indexOf('?');
        if (q > 0) s = s.substring(0, q);
        int slash = s.lastIndexOf('/');
        String last = slash >= 0 ? s.substring(slash + 1) : s;
        if (last.isEmpty()) last = s;
        return last;
    }
}
