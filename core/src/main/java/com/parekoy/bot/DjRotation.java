package com.parekoy.bot;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Recent DJ rotation history, stored per bot so it survives session and process restarts. */
final class DjRotation {
    private final Set<String> videoIds = new LinkedHashSet<>();
    private final Set<String> songTitles = new LinkedHashSet<>();
    private final File store;
    private final Consumer<String> log;

    DjRotation() { this(null, null); }

    DjRotation(File store) { this(store, null); }

    DjRotation(File store, Consumer<String> log) {
        this.store = store;
        this.log = log == null ? s -> { } : log;
        load();
    }

    synchronized boolean contains(YouTube.MixEntry entry) {
        return entry != null && (videoIds.contains(entry.id) || SongKey.matches(entry.title, entry.channel, songTitles));
    }

    synchronized void remember(YouTube.MixEntry entry) {
        if (entry == null || entry.id == null || entry.id.isEmpty()) return;
        boolean changed = videoIds.add(entry.id);
        changed |= songTitles.addAll(SongKey.keys(entry.title, entry.channel));
        if (changed) save();
    }

    synchronized int size() { return videoIds.size(); }

    private void load() {
        if (store == null || !store.isFile()) return;
        try {
            byte[] bytes;
            try (FileInputStream in = new FileInputStream(store)) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) >= 0) out.write(buffer, 0, n);
                bytes = out.toByteArray();
            }
            Object parsed = Json.parseComplete(new String(bytes, StandardCharsets.UTF_8));
            if (!(parsed instanceof Map)) throw new IllegalArgumentException("history is not an object");
            Map<?, ?> root = (Map<?, ?>) parsed;
            addStrings(root.get("videoIds"), videoIds);
            addStrings(root.get("songTitles"), songTitles);
        } catch (Exception e) {
            log.accept("DJ history could not be read: " + e.getMessage());
        }
    }

    private static void addStrings(Object value, Set<String> into) {
        if (!(value instanceof List)) return;
        for (Object item : (List<?>) value) if (item instanceof String && !((String) item).isEmpty()) into.add((String) item);
    }

    private void save() {
        if (store == null) return;
        File parent = store.getAbsoluteFile().getParentFile();
        File tmp = new File(store.getPath() + ".tmp");
        try {
            if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory())
                throw new java.io.IOException("can't create history folder");
            StringBuilder json = new StringBuilder("{\"videoIds\":[");
            appendStrings(json, videoIds);
            json.append("],\"songTitles\":[");
            appendStrings(json, songTitles);
            json.append("]}");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(json.toString().getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            if (!tmp.renameTo(store)) {
                File backup = new File(store.getPath() + ".bak");
                if (backup.exists() && !backup.delete()) throw new java.io.IOException("can't remove stale history backup");
                boolean hadOld = store.isFile();
                if (hadOld && !store.renameTo(backup)) throw new java.io.IOException("can't preserve old DJ history");
                if (!tmp.renameTo(store)) {
                    if (hadOld) backup.renameTo(store);
                    throw new java.io.IOException("can't replace DJ history");
                }
                if (hadOld) backup.delete();
            }
        } catch (Exception e) {
            tmp.delete();
            log.accept("DJ history could not be saved: " + e.getMessage());
        }
    }

    private static void appendStrings(StringBuilder out, Set<String> values) {
        boolean first = true;
        for (String value : values) {
            if (!first) out.append(',');
            first = false;
            out.append('"');
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c == '"' || c == '\\') out.append('\\').append(c);
                else if (c == '\n') out.append("\\n");
                else if (c == '\r') out.append("\\r");
                else if (c == '\t') out.append("\\t");
                else if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                else out.append(c);
            }
            out.append('"');
        }
    }

    static File storeFile(File dataDir, String host, int port) {
        String identity = (host == null ? "" : host.trim().toLowerCase(java.util.Locale.ROOT)) + ":" + port;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
            StringBuilder name = new StringBuilder();
            for (int i = 0; i < 16; i++) name.append(String.format("%02x", digest[i]));
            return new File(new File(dataDir, "dj-history"), name + ".json");
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
