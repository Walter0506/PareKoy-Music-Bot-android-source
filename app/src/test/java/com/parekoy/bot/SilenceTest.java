package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 2.20.22: the crossfade is cued from where a song's audio really ends. A downloaded track carries
 * silence or encoder padding at its end, and a fade spent inside that is a fade nobody hears.
 */
public class SilenceTest {

    private static final int RATE = 8000;   // the rate the probe decodes at

    /** A second of loud audio, then {@code silentSec} of exact zeros. */
    private static short[] withSilence(int soundSec, double silentSec) {
        int sound = soundSec * RATE;
        int silent = (int) Math.round(silentSec * RATE);
        short[] pcm = new short[sound + silent];
        for (int i = 0; i < sound; i++) pcm[i] = (short) (8000 * Math.sin(2 * Math.PI * 440 * i / RATE));
        return pcm;   // the rest stays 0: digital silence
    }

    @Test public void twoSecondsOfSilenceAtTheEndAreTwoSeconds() {
        double tail = Silence.tailSeconds(withSilence(3, 2), RATE);
        assertEquals("a file ending in two seconds of digital silence", 2.0, tail, 0.03);
    }

    @Test public void aFileThatEndsWithSoundHasNoTail() {
        assertEquals(0.0, Silence.tailSeconds(withSilence(3, 0), RATE), 0.03);
    }

    @Test public void halfASecondIsHalfASecond() {
        assertEquals(0.5, Silence.tailSeconds(withSilence(2, 0.5), RATE), 0.03);
    }

    @Test public void allSilenceMeasuresNothing() {
        // nothing to measure against: the caller keeps the declared length instead of cueing at 0
        assertEquals(0.0, Silence.tailSeconds(new short[RATE * 4], RATE), 0.001);
    }

    @Test public void anEmptyOrBrokenBufferIsZero() {
        assertEquals(0.0, Silence.tailSeconds(null, RATE), 0.001);
        assertEquals(0.0, Silence.tailSeconds(new short[0], RATE), 0.001);
        assertEquals(0.0, Silence.tailSeconds(new short[RATE], 0), 0.001);
        assertEquals(0.0, Silence.tailSeconds(new short[10], RATE), 0.001);
    }

    @Test public void aQuietButRealEndingIsNotSilence() {
        // a fade-out to a low level is still sound: the floor is about 1 percent of full scale
        short[] pcm = withSilence(2, 0);
        for (int i = pcm.length - RATE / 2; i < pcm.length; i++) pcm[i] = (short) 500;
        assertEquals(0.0, Silence.tailSeconds(pcm, RATE), 0.03);
    }

    @Test public void theTailNeverExceedsTheBuffer() {
        double tail = Silence.tailSeconds(withSilence(1, 1), RATE);
        assertTrue("under a second and a half: " + tail, tail > 0.9 && tail < 1.5);
    }
}
