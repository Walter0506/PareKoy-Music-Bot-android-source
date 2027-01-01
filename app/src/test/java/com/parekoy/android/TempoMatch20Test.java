package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.parekoy.bot.TempoMatch;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * 2.20.16: the tempo match, measured on a synthetic tone. What is checked: the song really does
 * come out longer or shorter by the ratio asked for, and the pitch does not move while it does.
 */
@RunWith(RobolectricTestRunner.class)
public class TempoMatch20Test {

    private static final int RATE = 48000;
    private static final double HZ = 440;

    /** A steady tone, stereo, the way the player holds audio. */
    private static float[] tone(double seconds) {
        int frames = (int) Math.round(seconds * RATE);
        float[] s = new float[frames * 2];
        for (int i = 0; i < frames; i++) {
            float v = (float) (0.4 * Math.sin(2 * Math.PI * HZ * i / RATE));
            s[i * 2] = v;
            s[i * 2 + 1] = v;
        }
        return s;
    }

    /** Pushes in blocks like the player does, and collects everything it produces. */
    private static float[] run(float[] in, double speed) {
        TempoMatch t = new TempoMatch(speed);
        int frames = in.length / 2;
        float[] out = new float[frames * 4 + 8 * TempoMatch.FRAME];
        float[] tmp = new float[frames * 4 + 8 * TempoMatch.FRAME];
        int written = 0;
        int block = 1920;
        int at = 0;
        while (at < frames) {
            int n = Math.min(block, frames - at);
            float[] b = new float[n * 2];
            System.arraycopy(in, at * 2, b, 0, n * 2);
            t.push(b, n);
            at += n;
            int got = t.produce(tmp, n + TempoMatch.HOP);
            System.arraycopy(tmp, 0, out, written * 2, got * 2);
            written += got;
        }
        while (t.available() >= TempoMatch.HOP) {
            int got = t.produce(tmp, tmp.length / 2);
            if (got <= 0) break;
            System.arraycopy(tmp, 0, out, written * 2, got * 2);
            written += got;
        }
        return java.util.Arrays.copyOf(out, written * 2);
    }

    /** Frequency of a tone, from the zero crossings in the middle of it. */
    private static double frequency(float[] s) {
        int frames = s.length / 2;
        int from = frames / 4, to = frames * 3 / 4;
        int crossings = 0;
        for (int i = from + 1; i < to; i++) {
            if (s[(i - 1) * 2] < 0 && s[i * 2] >= 0) crossings++;
        }
        return crossings / ((to - from) / (double) RATE);
    }

    @Test
    public void fivePercentFasterComesOutFivePercentShorter() {
        float[] in = tone(2.0);
        float[] out = run(in, 1.05);
        double inSec = (in.length / 2) / (double) RATE;
        double outSec = (out.length / 2) / (double) RATE;
        assertEquals("2 s in, about 1.9 s out", inSec / 1.05, outSec, 0.06);
    }

    @Test
    public void fivePercentSlowerComesOutFivePercentLonger() {
        float[] in = tone(2.0);
        float[] out = run(in, 0.95);
        double inSec = (in.length / 2) / (double) RATE;
        double outSec = (out.length / 2) / (double) RATE;
        assertEquals("2 s in, about 2.1 s out", inSec / 0.95, outSec, 0.06);
    }

    @Test
    public void thePitchDoesNotMove() {
        float[] in = tone(2.0);
        float[] out = run(in, 1.05);
        assertEquals("440 Hz in, 440 Hz out: the notes stay put", HZ, frequency(out), HZ * 0.02);
        assertEquals("and the same at the slower side", HZ, frequency(run(in, 0.95)), HZ * 0.02);
    }

    @Test
    public void theLeftoverIsWhatWasNotUsed() {
        TempoMatch t = new TempoMatch(1.05);
        float[] in = tone(1.0);
        int frames = in.length / 2;
        float[] out = new float[frames * 4];
        float[] tmp = new float[frames * 2];
        int produced = 0, at = 0, block = 1920;
        while (at < frames) {
            int n = Math.min(block, frames - at);
            float[] b = new float[n * 2];
            System.arraycopy(in, at * 2, b, 0, n * 2);
            t.push(b, n);
            at += n;
            produced += t.produce(tmp, n + TempoMatch.HOP);
        }
        float[] left = new float[frames * 4];
        int n = t.leftover(left);
        assertTrue("produced something", produced > 0);
        assertEquals("input = what was played at the new tempo, plus what is left over",
                frames, produced * 1.05 + n, TempoMatch.FRAME + 2.0 * TempoMatch.SEARCH);
    }

    @Test
    public void closeTemposAreMatchedAndFarOnesAreNot() {
        assertEquals("120 into 118 is a small stretch up", 120 / 118.0, TempoMatch.speedFor(120, 118), 1e-9);
        assertEquals("120 into 126 is a small stretch down", 120 / 126.0, TempoMatch.speedFor(120, 126), 1e-9);
        assertEquals("the same tempo is no stretch at all", 1.0, TempoMatch.speedFor(120, 120), 1e-9);
        assertEquals("120 against 100 is too far: its own tempo, on the beat", 1.0, TempoMatch.speedFor(120, 100), 1e-9);
        assertEquals("and the other way round too", 1.0, TempoMatch.speedFor(100, 120), 1e-9);
        assertEquals("8 percent is the edge and still inside", 1.08, TempoMatch.speedFor(108, 100), 1e-9);
        assertEquals("just past it is out", 1.0, TempoMatch.speedFor(108.5, 100), 1e-9);
        assertEquals("nothing known is no stretch", 1.0, TempoMatch.speedFor(0, 120), 1e-9);
    }
}
