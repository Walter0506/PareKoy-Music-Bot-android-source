package com.parekoy.android;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 2.20.0: feedback that has not been sent yet, kept on the phone.
 *
 * One line per item in a plain file in the app's own storage, so an item survives the app being
 * closed, the phone being restarted and the phone being offline. Nothing here touches the network.
 *
 * The line is URL-encoded fields joined by '|', which keeps it readable, keeps any character a
 * person types (newlines, |, emoji) safe, and needs no JSON library. The field order is fixed:
 *
 *   id | time (millis) | kind (bug or idea) | email | app version | android version | phone |
 *   language | text
 *
 * The file is capped: when it grows past MAX the oldest items are dropped, so a phone that is
 * offline for months cannot fill its storage with feedback.
 */
final class FeedbackStore {

    private FeedbackStore() { }

    static final int MAX = 200;
    static final String FILE = "feedback-queue.txt";

    /** One unsent item. */
    static final class Item {
        String id = "";
        long time;
        String kind = "bug";
        String email = "";
        String app = "";
        String android = "";
        String phone = "";
        String lang = "en";
        String text = "";

        String line() {
            StringBuilder b = new StringBuilder();
            b.append(enc(id)).append('|')
                    .append(time).append('|')
                    .append(enc(kind)).append('|')
                    .append(enc(email)).append('|')
                    .append(enc(app)).append('|')
                    .append(enc(android)).append('|')
                    .append(enc(phone)).append('|')
                    .append(enc(lang)).append('|')
                    .append(enc(text));
            return b.toString();
        }

        static Item parse(String line) {
            if (line == null) return null;
            String[] p = line.split("\\|", -1);
            if (p.length < 9) return null;
            Item i = new Item();
            i.id = dec(p[0]);
            try { i.time = Long.parseLong(p[1]); } catch (Exception e) { i.time = 0; }
            i.kind = dec(p[2]);
            i.email = dec(p[3]);
            i.app = dec(p[4]);
            i.android = dec(p[5]);
            i.phone = dec(p[6]);
            i.lang = dec(p[7]);
            i.text = dec(p[8]);
            if (i.id.isEmpty()) return null;
            return i;
        }
    }

    private static String enc(String s) {
        if (s == null) return "";
        try { return URLEncoder.encode(s, StandardCharsets.UTF_8.name()); } catch (Exception e) { return ""; }
    }

    private static String dec(String s) {
        try { return URLDecoder.decode(s == null ? "" : s, StandardCharsets.UTF_8.name()); } catch (Exception e) { return ""; }
    }

    /** The queue file inside a folder the app owns. */
    static File file(File dir) { return new File(dir, FILE); }

    /** Adds an item and returns its id. */
    static synchronized String add(File f, Item item) {
        List<Item> all = list(f);
        if (item.id == null || item.id.isEmpty()) item.id = newId(item);
        if (item.time <= 0) item.time = System.currentTimeMillis();
        all.add(item);
        while (all.size() > MAX) all.remove(0);
        // 2.20.22: null when it could not be written, so the screen can say so instead of promising
        // that what was typed is saved.
        return write(f, all) ? item.id : null;
    }

    /** A stable, unique id: the time plus a counter, so two items made in the same millisecond differ. */
    private static synchronized String newId(Item item) {
        seq++;
        return Long.toString(System.currentTimeMillis(), 36) + "-" + Integer.toString(seq, 36);
    }

    private static int seq;

    /** Everything still waiting to be sent, oldest first. */
    static synchronized List<Item> list(File f) {
        List<Item> out = new ArrayList<>();
        if (f == null || !f.isFile()) return out;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                Item i = Item.parse(line);
                if (i != null) out.add(i);
            }
        } catch (IOException ignored) {
            return out;
        }
        return out;
    }

    static synchronized int count(File f) { return list(f).size(); }

    /** Drops one item by id. Returns true when it was there. */
    static synchronized boolean remove(File f, String id) {
        List<Item> all = list(f);
        boolean found = false;
        for (int k = all.size() - 1; k >= 0; k--) {
            if (all.get(k).id.equals(id)) { all.remove(k); found = true; }
        }
        if (found) write(f, all);
        return found;
    }

    private static boolean write(File f, List<Item> all) {
        if (f == null) return false;
        File dir = f.getParentFile();
        if (dir != null && !dir.isDirectory()) dir.mkdirs();
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f, false), StandardCharsets.UTF_8)) {
            for (Item i : all) w.write(i.line() + "\n");
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
