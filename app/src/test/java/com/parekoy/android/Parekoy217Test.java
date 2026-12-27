package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.parekoy.bot.Iptv;

import org.junit.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** 2.17: the IPTV lists (M3U and JSON), 8D audio, and the help and change list. */
public class Parekoy217Test {

    private static final String M3U =
            "#EXTM3U\n"
            + "#PLAYLIST:Pilipino\n"
            + "#EXTINF:-1 tvg-name=\"kapamilya\" group-title=\"News\",Kapamilya Online Channel\n"
            + "http://example.net/live/kapamilya.m3u8\n"
            + "#EXTINF:-1 group-title=\"News\",GMA\n"
            + "http://example.net/live/gma.m3u8\n";

    @Test
    public void readsAnM3uList() {
        List<Iptv.Channel> ch = Iptv.parse(M3U);
        assertEquals(2, ch.size());
        assertEquals("Kapamilya Online Channel", ch.get(0).name);
        assertEquals("http://example.net/live/kapamilya.m3u8", ch.get(0).url);
        assertEquals("GMA", ch.get(1).name);
        System.out.println("2.17 M3U: " + ch.get(0).name + " / " + ch.get(1).name);
    }

    @Test
    public void theListIsNamedAfterItsOwnTitle() {
        assertEquals("Pilipino", Iptv.playlistTitle(M3U));
        // no title of its own: the caller falls back to the file name
        assertEquals(null, Iptv.playlistTitle("#EXTM3U\n#EXTINF:-1,A\nhttp://x/a.m3u8\n"));
    }

    @Test
    public void readsAJsonList() {
        String json = "{\"name\":\"English\",\"channels\":["
                + "{\"name\":\"BBC One\",\"url\":\"http://e/1.m3u8\"},"
                + "{\"title\":\"CNN\",\"link\":\"http://e/2.m3u8\"}]}";
        List<Iptv.Channel> ch = Iptv.parseJson(json);
        assertEquals(2, ch.size());
        assertEquals("BBC One", ch.get(0).name);
        assertEquals("CNN", ch.get(1).name);
        assertEquals("English", Iptv.jsonTitle(json));
    }

    @Test
    public void aLineWithNoNameGetsOneFromItsAddress() {
        List<Iptv.Channel> ch = Iptv.parse("http://example.net/live/unknown-channel.m3u8\n");
        assertEquals(1, ch.size());
        assertEquals("unknown-channel.m3u8", ch.get(0).name);
    }

    @Test
    public void eightDKeepsThePowerAndMovesIt() {
        com.parekoy.bot.EightD d = new com.parekoy.bot.EightD();
        // ten seconds at 48 kHz: exactly one turn of the circle
        float[] l = new float[480000], r = new float[480000];
        java.util.Arrays.fill(l, 1f);
        java.util.Arrays.fill(r, 1f);
        com.parekoy.bot.EightD.set(true);
        d.process(l, r, l.length, 48000);
        com.parekoy.bot.EightD.set(false);
        // every moment: the two sides are different (the sound is off to one side)...
        assertTrue("the sides differ", Math.abs(l[0] - r[0]) > 0.5);
        assertTrue("and the other way later", Math.abs(l[l.length / 2] - r[r.length / 2]) > 0.5);
        // ...and the total coming out never changes, so the song keeps its level all the way round
        double first = l[0] + r[0], min = 9, max = 0;
        for (int i = 0; i < l.length; i++) {
            double sum = l[i] + r[i];
            min = Math.min(min, sum);
            max = Math.max(max, sum);
        }
        System.out.println("2.17 8D level stays between " + String.format(java.util.Locale.ENGLISH, "%.3f", min)
                + " and " + String.format(java.util.Locale.ENGLISH, "%.3f", max) + " (first " + first + ")");
        assertTrue("level stays put", max - min < 0.02);
    }

    private static String resource(String path) throws Exception {
        try (InputStream in = Parekoy217Test.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing " + path);
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return new String(o.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void helpAndTheChangeListNameTheNewCommands() throws Exception {
        String en = resource("/com/parekoy/bot/i18n/en.txt");
        for (String line : new String[]{"tv - the IPTV player", "tv <number> - opens that playlist",
                "8d - 8D audio", "ban <name> - bans that person", "unban <name> - lifts the ban"})
            assertTrue("help has: " + line, en.contains(line));
        assertTrue("the change list has 2.17", en.contains("New in 2.17:"));
        assertTrue("the change list has 2.16", en.contains("New in 2.16:"));
        System.out.println("2.17 help and changes present");
    }
}
