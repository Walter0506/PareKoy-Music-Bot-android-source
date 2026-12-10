package com.parekoy.bot;

import static org.junit.Assert.*;

import org.junit.Test;

/** 1.8.1: ahangify_debug.log never holds a secret; copies of the same song are recognised. */
public class Ahangify181Test {

    @Test public void maskHidesSecrets() {
        String in = "POST /login -> 302: {\"password\":\"hunter2\",\"_token\":\"abcDEF123\",\"email\":\"me@site.ir\"} "
                + "XSRF-TOKEN=eyJpdiI6IkFiY2RlZmdoaWprbG1ub3AiLCJ2YWx1ZSI6 "
                + "{\"file\":\"https://cloud.ahangify.com/tracks/59db/0/a.mp3?Expires=1&Signature=XyZ&Key-Pair-Id=K1\"} "
                + "remember_token=s3cr3t; access_token: tok999";
        String out = Ahangify.mask(in);
        for (String secret : new String[]{"hunter2", "abcDEF123", "me@site.ir", "eyJpdiI6", "Signature=XyZ", "Key-Pair-Id", "s3cr3t", "tok999"})
            assertFalse(secret + " leaked: " + out, out.contains(secret));
        assertTrue(out, out.contains("https://cloud.ahangify.com/tracks/59db/0/a.mp3?***"));
        assertTrue(out, out.contains("POST /login -> 302"));
    }

    private static Ahangify.Result r(String id, String performer, String title, int dur) {
        Ahangify.Result x = new Ahangify.Result();
        x.id = id; x.performer = performer; x.title = title; x.duration = dur;
        return x;
    }

    @Test public void sameSongCopies() {
        Ahangify.Result fa = r("59db3d5250bf643dcbc4b03f", "مرتضی پاشایی", "بغض", 233);
        assertTrue(ParekoyBot.sameAhSong(fa, r("2127151", "مرتضی پاشایی", "بغض", 233)));
        assertTrue("Latin spelling, same length", ParekoyBot.sameAhSong(fa, r("1", "Morteza Pashaei", "Boghz", 234)));
        assertFalse("a remix is another song", ParekoyBot.sameAhSong(fa, r("2", "Morteza Pashaei", "Boghz (Remix)", 233)));
        assertFalse("different length", ParekoyBot.sameAhSong(fa, r("3", "Morteza Pashaei", "Boghz", 260)));
        assertFalse("another song", ParekoyBot.sameAhSong(fa, r("4", "مرتضی پاشایی", "یکی هست", 233)));
    }
}
