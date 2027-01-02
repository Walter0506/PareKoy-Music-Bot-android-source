package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 2.20.23: a beat grid is a tempo plus where the first beat actually falls. These build an onset
 * envelope with clicks at a known tempo and a known first beat and check that the grid comes back
 * with both, and that the beat positions it gives are the ones the clicks are on.
 */
public class BeatGridTest {

    /** Clicks every {@code beatSec}, the first at {@code firstBeatSec}, for {@code seconds}. */
    private static float[] clicks(double bpm, double firstBeatSec, double seconds) {
        int n = (int) Math.round(seconds * Beats.BIN_HZ);
        float[] env = new float[n];
        double beat = 60.0 / bpm;
        for (double t = firstBeatSec; t < seconds; t += beat) {
            int i = (int) Math.round(t * Beats.BIN_HZ);
            if (i >= 0 && i < n) env[i] = 1f;
        }
        return env;
    }

    @Test public void aKnownTempoAndFirstBeatAreBothFound() {
        float[] env = clicks(128, 0.25, 12);
        BeatGrid g = BeatGrid.of(env, env.length, 0);
        assertTrue("usable: bpm " + g.bpm + " conf " + g.confidence, g.usable());
        assertEquals("128 BPM", 128.0, g.bpm, 1.5);
        assertEquals("the first beat is at 0.25 s", 0.25, g.anchorSec, 0.03);
    }

    @Test public void theGridLandsOnTheClicks() {
        float[] env = clicks(120, 0.1, 10);
        BeatGrid g = BeatGrid.of(env, env.length, 0);
        assertTrue(g.usable());
        double beat = g.beatSeconds();
        // every click the test made should be within 20 ms of a beat the grid says
        for (double t = 0.1; t < 10; t += 0.5) {
            assertEquals("a click at " + t + " s is on a beat", 0.0, g.distanceToBeat(t), 0.02);
        }
        assertEquals("and one beat later is one beat later", g.anchorSec + beat, g.nextBeat(g.anchorSec + 0.001), 1e-6);
    }

    @Test public void aWindowThatStartsLateStillPutsTheBeatsWhereTheClicksAre() {
        // the analysis decodes from 30 s in. The anchor is wrapped inside one beat, which keeps the
        // lattice: the beats it gives still have to be the ones the clicks are on, at absolute times.
        float[] env = clicks(100, 0.0, 12);
        BeatGrid g = BeatGrid.of(env, env.length, 30.0);
        assertTrue(g.usable());
        assertEquals(100.0, g.bpm, 1.5);
        double beat = g.beatSeconds();
        assertTrue("wrapped inside one beat: " + g.anchorSec, g.anchorSec >= 0 && g.anchorSec < beat);
        for (double t = 30.0; t < 42.0; t += beat) {
            assertEquals("a click at " + t + " s is on a beat", 0.0, g.distanceToBeat(t), 0.02);
        }
    }

    @Test public void theWrongOctaveIsEasyToCorrect() {
        float[] env = clicks(90, 0.0, 12);
        BeatGrid g = BeatGrid.of(env, env.length, 0);
        assertTrue(g.usable());
        BeatGrid doubled = g.times(2);
        assertEquals(g.bpm * 2, doubled.bpm, 1e-6);
        // the doubled grid has twice as many beats, and the original beats are still on it
        assertEquals("the original beats are still beats", 0.0, doubled.distanceToBeat(g.anchorSec), 1e-6);
    }

    @Test public void noiseIsNotAGrid() {
        float[] env = new float[Beats.BIN_HZ * 12];
        java.util.Random r = new java.util.Random(7);
        for (int i = 0; i < env.length; i++) env[i] = r.nextFloat() * 0.02f;
        BeatGrid g = BeatGrid.of(env, env.length, 0);
        assertFalse("no grid from noise: bpm " + g.bpm + " conf " + g.confidence, g.usable());
    }

    @Test public void aSilentWindowIsNotAGrid() {
        BeatGrid g = BeatGrid.of(new float[Beats.BIN_HZ * 12], Beats.BIN_HZ * 12, 0);
        assertFalse(g.usable());
        assertEquals(5.0, g.nextBeat(5.0), 1e-9);   // unusable: the caller keeps its own timing
    }

    @Test public void beatArithmetic() {
        BeatGrid g = new BeatGrid(120, 0.25, 0.9, 12);   // a beat every 0.5 s from 0.25
        assertEquals(0.5, g.beatSeconds(), 1e-9);
        assertEquals(0.75, g.nextBeat(0.6), 1e-9);
        assertEquals(0.25, g.previousBeat(0.6), 1e-9);
        assertEquals(2, g.wholeBeats(1.0));
        assertEquals(1, g.wholeBeats(0.2));           // never zero beats
        assertEquals(0.05, g.distanceToBeat(0.7), 1e-9);
    }

    @Test public void aGridSurvivesBeingWrittenAndRead() {
        BeatGrid g = new BeatGrid(127.4, 0.318, 0.62, 30);
        BeatGrid back = BeatGrid.fromJson(g.toJson());
        assertNotNull(back);
        assertEquals(g.bpm, back.bpm, 0.01);
        assertEquals(g.anchorSec, back.anchorSec, 0.001);
        assertEquals(g.confidence, back.confidence, 0.01);
        assertEquals(null, BeatGrid.fromJson("not json"));
        assertEquals(null, BeatGrid.fromJson(""));
    }

    @Test public void theAnchorIsWrappedInsideOneBeat() {
        BeatGrid g = new BeatGrid(120, 1.30, 0.9, 12);   // 1.30 s is 2 beats + 0.30
        assertEquals(0.30, g.anchorSec, 1e-9);
    }
}
