package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.parekoy.bot.Beats;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * 2.20.15: the beat under a beat-matched transition.
 *
 * The rules that matter: a steady beat is found and its tempo is right, where the beats fall is
 * right, a song with no beat says so instead of inventing one, and the wait for the next beat is
 * never longer than a beat.
 */
@RunWith(RobolectricTestRunner.class)
public class BeatMatch20Test {

    /** A click track: energy 1 on every beat, quiet between, one beat every period bins. */
    static float[] click(int period, int offsetBins, int bins) {
        float[] env = new float[bins];
        for (int i = 0; i < bins; i++) env[i] = 0.02f;
        for (int i = offsetBins; i < bins; i += period) env[i] = 1f;
        return env;
    }

    @Test public void aSteadyBeatIsFoundAndItsTempoIsRight() {
        // 50 bins a beat at 100 bins a second is 120 BPM
        float[] env = click(50, 3, Beats.WINDOW);
        Beats.Result r = Beats.analyse(env, env.length);
        assertTrue("a steady click track is a beat", r.confident());
        assertEquals("120 BPM", 120, r.bpm, 1);
        assertEquals("50 bins a beat", 50, r.period);
    }

    @Test public void aSlowerBeatTooAndWhereItFalls() {
        // 68 bins a beat is about 88 BPM
        float[] env = click(68, 5, Beats.WINDOW);
        Beats.Result r = Beats.analyse(env, env.length);
        assertTrue(r.confident());
        assertEquals(88.2, r.bpm, 1);
        assertEquals("the beats fall on the clicks", 5, r.phase);
        int toNext = Beats.binsToNextBeat(r, env.length);
        assertTrue("the wait is never a whole beat or more", toNext >= 0 && toNext < r.period);
    }

    @Test public void aBeatBetweenTwoBinsIsNotReadAsHalfTempo() {
        // 2.20.17: 118 BPM is 50.85 bins a beat at 100 bins a second. It used to come out as 59
        // (half tempo), which made every tempo match give up.
        float[] env = click(51, 2, Beats.WINDOW);
        Beats.Result r = Beats.analyse(env, env.length);
        assertTrue(r.confident());
        assertEquals("117.6 BPM, not 58.8", 117.6, r.bpm, 1.5);
        assertEquals("the beat is not rounded to two beats", true, r.periodF < 60);
    }

    @Test public void nothingToFindSaysSoInsteadOfInventingABeat() {
        float[] flat = new float[Beats.WINDOW];
        for (int i = 0; i < flat.length; i++) flat[i] = 0.5f;
        assertFalse("a steady tone has no beat", Beats.analyse(flat, flat.length).confident());
        assertFalse("silence has none either", Beats.analyse(new float[Beats.WINDOW], Beats.WINDOW).confident());
        float[] noise = new float[Beats.WINDOW];
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < noise.length; i++) noise[i] = rnd.nextFloat();
        assertFalse("noise is not a beat", Beats.analyse(noise, noise.length).confident());
    }

    @Test public void tooLittleAudioYetIsNotABeat() {
        float[] shortWin = click(12, 0, 20);
        assertFalse(Beats.analyse(shortWin, shortWin.length).confident());
    }

    @Test public void theSwitchIsOffUnlessTurnedOnAndIsKeptWithTheServer() throws Exception {
        ServerProfile p = new ServerProfile();
        assertFalse("off by default", p.beatMatch);
        assertFalse("and off on the bot's side too", p.toConfig().beatMatch);
        p.beatMatch = true;
        assertTrue("the bot is told", p.toConfig().beatMatch);
        assertTrue("and it survives a save", ServerProfile.fromJson(p.toJson()).beatMatch);
    }
}
