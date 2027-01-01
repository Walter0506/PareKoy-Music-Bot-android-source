package com.parekoy.bot;

/**
 * 2.20.15: finding the beat of the song that is playing, so the next one can come in on it.
 *
 * Nothing is decoded twice: the player already hands every 40 ms block of the song on now through
 * here, and this keeps a short energy envelope of it (25 values a second, the last 8 seconds). From
 * that envelope it works out the tempo (autocorrelation over the beat range) and where the beats
 * fall (the phase that lines up with the most energy), and says how sure it is.
 *
 * It is deliberately cheap: one multiply-add per sample, and an autocorrelation over 8..25 bins
 * (about 200 x 18 adds) once a second. On a phone that is a few milliseconds, on the thread that is
 * already decoding.
 *
 * What it cannot do: a song with no steady beat (a ballad, speech, a live recording) gives no
 * confidence, and then the player keeps its ordinary crossfade. Tempo is measured, not changed - the
 * two songs are lined up on the beat, not stretched to match each other.
 */
public final class Beats {

    private Beats() { }

    /** 25 bins a second: one per 40 ms block of audio. */
    public static final int BIN_HZ = 25;
    /** Eight seconds of it, enough for two bars at 60 BPM. */
    public static final int WINDOW = 8 * BIN_HZ;
    /** 48 to 200 BPM. */
    static final int MIN_LAG = 8;    // 25 bins/s / 8 = 3.1 beats a second
    static final int MAX_LAG = 31;   // 25 / 31 = 0.8 beats a second
    /** Below this the tempo is not trusted and the ordinary crossfade is used. */
    public static final double MIN_CONFIDENCE = 0.18;

    /** What was found. */
    public static final class Result {
        /** Beats per minute, 0 when nothing was found. */
        public final double bpm;
        /** How strongly the beats stand out, 0 to 1. */
        public final double confidence;
        /** Bins per beat. */
        public final int period;
        /** Bins from the start of the window to the first beat of the pattern. */
        public final int phase;

        Result(double bpm, double confidence, int period, int phase) {
            this.bpm = bpm;
            this.confidence = confidence;
            this.period = period;
            this.phase = phase;
        }

        public boolean confident() { return bpm > 0 && confidence >= MIN_CONFIDENCE && period > 0; }

        /** Seconds one beat lasts. */
        public double beatSeconds() { return bpm <= 0 ? 0 : 60.0 / bpm; }
    }

    /**
     * Reads a window of energy values, oldest first, one every 1/BIN_HZ seconds.
     * Returns a Result with bpm 0 when the window is too short or nothing stands out.
     */
    public static Result analyse(float[] env, int n) {
        if (env == null || n < MIN_LAG * 4) return new Result(0, 0, 0, 0);
        // onset strength: how much the energy rose from one bin to the next
        float[] onset = new float[n];
        float mean = 0;
        for (int i = 1; i < n; i++) {
            float d = env[i] - env[i - 1];
            onset[i] = d > 0 ? d : 0;
            mean += onset[i];
        }
        mean /= Math.max(1, n - 1);
        if (mean <= 0.0001f) return new Result(0, 0, 0, 0);
        for (int i = 0; i < n; i++) onset[i] -= mean;   // centre it, so a steady rise does not win

        // which beat period explains the onsets best
        double energy = 0;
        for (int i = 0; i < n; i++) energy += onset[i] * (double) onset[i];
        if (energy <= 0) return new Result(0, 0, 0, 0);
        int maxLag = Math.min(MAX_LAG, n / 2);
        double[] score = new double[maxLag + 1];
        double best = -1e9;
        for (int lag = MIN_LAG; lag <= maxLag; lag++) {
            double sum = 0;
            for (int i = lag; i < n; i++) sum += onset[i] * (double) onset[i - lag];
            score[lag] = sum / (energy * (n - lag) / (double) n);
            if (score[lag] > best) best = score[lag];
        }
        // a beat at 120 BPM also repeats every two beats, every four: take the fastest reading that
        // stands nearly as strong, so a 120 BPM track is not read as 60
        int bestLag = 0;
        for (int lag = MIN_LAG; lag <= maxLag; lag++) {
            if (score[lag] >= best * 0.88) { bestLag = lag; break; }
        }
        if (bestLag == 0) return new Result(0, 0, 0, 0);
        double confidence = Math.max(0, Math.min(1, best));
        if (confidence < MIN_CONFIDENCE) return new Result(0, confidence, bestLag, 0);

        // where the beats fall: the offset that lands on the most onset energy
        int phase = 0;
        double phaseBest = -1;
        for (int p = 0; p < bestLag; p++) {
            double sum = 0;
            for (int i = p; i < n; i += bestLag) sum += onset[i];
            if (sum > phaseBest) { phaseBest = sum; phase = p; }
        }
        double bpm = 60.0 * BIN_HZ / bestLag;
        return new Result(bpm, confidence, bestLag, phase);
    }

    /**
     * Bins from "now" (the end of a window of n bins) to the next beat, 0 when now is on one.
     * The window's phase counts from the first bin, so the beat positions are phase + k*period.
     */
    public static int binsToNextBeat(Result r, int n) {
        if (r == null || r.period <= 0) return 0;
        int last = n - 1;
        int since = Math.floorMod(last - r.phase, r.period);
        return since == 0 ? 0 : r.period - since;
    }
}
