package com.parekoy.bot;

/**
 * 2.20.15: finding the beat of the song that is playing, so the next one can come in on it.
 *
 * Nothing is decoded twice: the player already hands every 40 ms block of the song on now through
 * here, and this keeps a short energy envelope of it (100 values a second, the last 8 seconds). From
 * that envelope it works out the tempo (autocorrelation over the beat range) and where the beats
 * fall (the phase that lines up with the most energy), and says how sure it is.
 *
 * It is deliberately cheap: one multiply-add per sample, and an autocorrelation over 30..125 bins
 * (about 800 x 95 adds) once a second. On a phone that is a few milliseconds, on the thread that is
 * already decoding.
 *
 * What it cannot do: a song with no steady beat (a ballad, speech, a live recording) gives no
 * confidence, and then the player keeps its ordinary crossfade. Tempo is measured, not changed - the
 * two songs are lined up on the beat, not stretched to match each other.
 */
public final class Beats {

    private Beats() { }

    /** 2.20.17: 100 bins a second, one per 10 ms of audio. It was 25 (one per 40 ms block),
     *  which is one bin to four percent of tempo: a 120 BPM beat is 12.5 bins there, so it came out
     *  as 60 or as 125 and the tempo match had nothing solid to work from. */
    public static final int BIN_HZ = 100;
    /** Eight seconds of it, enough for two bars at 60 BPM. */
    public static final int WINDOW = 8 * BIN_HZ;
    /** 48 to 200 BPM. */
    static final int MIN_LAG = 30;    // 100 bins/s / 30 = 3.3 beats a second
    static final int MAX_LAG = 125;   // 100 / 125 = 0.8 beats a second
    /** Below this the tempo is not trusted and the ordinary crossfade is used. */
    public static final double MIN_CONFIDENCE = 0.18;

    /** What was found. */
    public static final class Result {
        /** Beats per minute, 0 when nothing was found. */
        public final double bpm;
        /** How strongly the beats stand out, 0 to 1. */
        public final double confidence;
        /** Bins per beat, rounded: the phase is counted in these. */
        public final int period;
        /** Bins per beat, not rounded: 120 BPM is 12.5 bins a beat, not 12 and not 13. */
        public final double periodF;
        /** Bins from the start of the window to the first beat of the pattern. */
        public final int phase;

        Result(double bpm, double confidence, int period, int phase) {
            this(bpm, confidence, period, period, phase);
        }

        Result(double bpm, double confidence, int period, double periodF, int phase) {
            this.bpm = bpm;
            this.confidence = confidence;
            this.period = period;
            this.periodF = periodF > 0 ? periodF : period;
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
        // 2.20.17: a beat at 120 BPM also repeats every two beats, every four. Take the fastest
        // reading that stands nearly as strong, so a 120 BPM track is not read as 60 - and do it on
        // the score between lags too, because 120 BPM is 12.5 bins a beat, so its own peak sits
        // between 12 and 13 and the exact 25 at two beats can easily score higher than either.
        int peak = 0;
        double bestAt = -1e9;
        for (int lag = MIN_LAG; lag <= maxLag; lag++) {
            if (score[lag] > bestAt) { bestAt = score[lag]; peak = lag; }
        }
        if (peak == 0) return new Result(0, 0, 0, 0);
        double lagF = peak;
        for (int guard = 0; guard < 4 && lagF / 2 >= MIN_LAG; guard++) {
            double half = lagF / 2;
            if (at(score, half) < bestAt * 0.86) break;
            lagF = half;
        }
        lagF = refine(score, lagF);          // where the peak really is, between two lags
        int bestLag = Math.max(MIN_LAG, (int) Math.round(lagF));
        double confidence = Math.max(0, Math.min(1, bestAt));
        if (confidence < MIN_CONFIDENCE) return new Result(0, confidence, bestLag, lagF, 0);

        // where the beats fall: the offset that lands on the most onset energy
        int phase = 0;
        double phaseBest = -1;
        for (int p = 0; p < bestLag; p++) {
            double sum = 0;
            for (double at = p; at < n; at += lagF) {
                int i = (int) Math.round(at);
                if (i >= 0 && i < n) sum += onset[i];
            }
            if (sum > phaseBest) { phaseBest = sum; phase = p; }
        }
        double bpm = 60.0 * BIN_HZ / lagF;
        return new Result(bpm, confidence, bestLag, lagF, phase);
    }

    /** The score at a lag that sits between two whole lags, by straight interpolation. */
    static double at(double[] score, double lag) {
        int a = (int) Math.floor(lag);
        int b = a + 1;
        if (a < 1 || b >= score.length) return -1e9;
        double f = lag - a;
        return score[a] * (1 - f) + score[b] * f;
    }

    /** Where the peak really is: a parabola through the score either side of it. */
    static double refine(double[] score, double lag) {
        int a = (int) Math.round(lag);
        if (a < 1 || a + 1 >= score.length) return lag;
        double y0 = score[a - 1], y1 = score[a], y2 = score[a + 1];
        double den = y0 - 2 * y1 + y2;
        if (Math.abs(den) < 1e-12) return a;
        double d = 0.5 * (y0 - y2) / den;
        if (d > 0.5) d = 0.5;
        if (d < -0.5) d = -0.5;
        return a + d;
    }

    /**
     * Bins from "now" (the end of a window of n bins) to the next beat, 0 when now is on one.
     * The window's phase counts from the first bin, so the beat positions are phase + k*period.
     */
    public static int binsToNextBeat(Result r, int n) {
        return (int) Math.round(binsToNextBeatF(r, n));
    }

    /** The same, not rounded: at 120 BPM a beat is 12.5 bins, so whole bins are not enough. */
    public static double binsToNextBeatF(Result r, int n) {
        if (r == null || r.periodF <= 0) return 0;
        double last = n - 1;
        double since = (last - r.phase) / r.periodF;
        double toGo = (1 - (since - Math.floor(since))) * r.periodF;
        return toGo >= r.periodF - 1e-9 ? 0 : toGo;
    }
}
