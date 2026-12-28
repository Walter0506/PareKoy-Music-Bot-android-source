package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 2.18.8: autoplay must never run out of songs. On the PC bot the played list grew for the whole
 * session, every lookup refused anything on it, and once a finite pool (about 25 from a Mix, 20 from
 * a search) was used up the pick came back empty, the queue stayed empty and playback stopped while
 * autoplay still showed on. Same shape here; this is the ported fix.
 */
public class Autoplay218Test {

    static List<YouTube.MixEntry> pool(int n) {
        List<YouTube.MixEntry> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new YouTube.MixEntry("vid" + i, "Song number " + i, 200, "Artist " + (i % 5)));
        return out;
    }

    /** 80 picks from a pool of 25, which is what a long session does. */
    @Test
    public void autoplayAlwaysFindsASongEvenAfterEverythingPlayed() {
        List<YouTube.MixEntry> mix = pool(25);
        Set<String> played = new HashSet<>();
        Set<String> playedKeys = new HashSet<>();
        List<String> recent = new ArrayList<>();
        Random rng = new Random(7);
        String seed = "vid0";
        int repeats = 0;
        Set<String> distinct = new HashSet<>();
        for (int i = 0; i < 80; i++) {
            YouTube.MixEntry pick = ParekoyBot.pickOrRepeat(mix, played, playedKeys, recent, rng, seed);
            assertNotNull("autoplay came back empty on song " + (i + 1), pick);
            assertFalse("autoplay picked the song that is playing", pick.id.equals(seed));
            if (distinct.contains(pick.id)) repeats++;
            distinct.add(pick.id);
            played.add(pick.id);
            playedKeys.add(pick.title + "|" + pick.channel);
            recent.add(pick.channel);
            seed = pick.id;
        }
        assertTrue("the pool should have been used up and then repeated: " + distinct.size(), distinct.size() >= 20);
        assertTrue("nothing repeated, so the pool was never exhausted", repeats > 0);
        System.out.println("2.18.8 autoplay: 80 picks, " + distinct.size() + " distinct songs, " + repeats + " repeats, none empty");
    }

    /** The old behaviour, kept as the reason for the fix: a plain choose() does come back empty. */
    @Test
    public void theOldPickDidRunOut() {
        List<YouTube.MixEntry> mix = pool(25);
        Set<String> played = new HashSet<>();
        Set<String> playedKeys = new HashSet<>();
        Random rng = new Random(7);
        int n = 0;
        YouTube.MixEntry e;
        while ((e = ParekoyBot.choose(mix, played, playedKeys, rng)) != null) {
            played.add(e.id);
            n++;
            if (n > 100) break;
        }
        assertTrue("the pool should have run out after about 25 songs, that is the bug: " + n, n <= 25);
        assertNull("no song left is what used to stop autoplay", ParekoyBot.choose(mix, played, playedKeys, rng));
    }

    /** The remembered songs stay bounded, so old ones age out. */
    @Test
    public void thePlayedListIsTrimmedToTheRecentOnes() {
        LinkedHashSet<String> played = new LinkedHashSet<>();
        for (int i = 0; i < 500; i++) {
            played.add("vid" + i);
            ParekoyBot.trim(played, ParekoyBot.AUTO_HISTORY);
        }
        assertEquals(ParekoyBot.AUTO_HISTORY, played.size());
        assertFalse("the oldest songs should have aged out", played.contains("vid0"));
        assertTrue("the newest song must be kept", played.contains("vid499"));
    }
}
