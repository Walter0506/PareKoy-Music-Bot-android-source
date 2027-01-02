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
    /** 2.20.18: below this the tempo is not trusted and the ordinary crossfade is used. The score
     *  itself is now read against the other lags (see MIN_STANDOUT), so this is only a floor that
     *  keeps near-silence and pure noise out. */
    public static final double MIN_CONFIDENCE = 0.06;
    /** 2.20.18: how far the winning lag stands above the rest of the lags, in deviations. A real
     *  recording's beat clears this easily; noise does not. */
    static final double MIN_STANDOUT = 3.0;
    /** The raw score the peak must reach at all. */
    static final double MIN_SCORE = 0.06;
    /** 2.20.18: the octave the tempo is reported in, so the same song always reads the same. */
    static final double MIN_BPM = 70;
    /** 2.20.18: how strong the neighbouring octave has to be to move the reading into 70..180. */
    static final double OCTAVE_RATIO = 0.50;
    static final double MAX_BPM = 180;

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
        /** 2.20.18: how far the beat stood above the other lags, in deviations. 0 when not read. */
        public double standOut;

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
        // 2.20.18: which octave. A beat repeats every two beats and every four, so the strongest
        // lag is not always the beat itself: bring the reading into the range a DJ would work in
        // (70 to 180 BPM) whenever the neighbouring octave is nearly as strong. Without this the
        // same song reads 66 in one window and 133 in the next, and a tempo match then compares two
        // different octaves and gives up.
        int peak = 0;
        double bestAt = -1e9;
        for (int lag = MIN_LAG; lag <= maxLag; lag++) {
            if (score[lag] > bestAt) { bestAt = score[lag]; peak = lag; }
        }
        if (peak == 0) return new Result(0, 0, 0, 0);
        double lagF = refine(score, peak);
        for (int guard = 0; guard < 3; guard++) {           // too slow: try the octave above
            if (bpmOf(lagF) >= MIN_BPM || lagF / 2 < MIN_LAG) break;
            if (at(score, lagF / 2) < bestAt * OCTAVE_RATIO) break;
            lagF /= 2;
        }
        for (int guard = 0; guard < 3; guard++) {           // too fast: try the octave below
            if (bpmOf(lagF) <= MAX_BPM || lagF * 2 > maxLag) break;
            if (at(score, lagF * 2) < bestAt * OCTAVE_RATIO) break;
            lagF *= 2;
        }
        // 2.20.18: how much the beat stands out, measured against the rest of the lags rather than
        // against a fixed number. Real recordings score 0.1 to 0.3 on the raw measure, clicks score
        // 1.0, so a fixed bar either let noise through or turned every real song away.
        double[] sorted = java.util.Arrays.copyOfRange(score, MIN_LAG, maxLag + 1);
        java.util.Arrays.sort(sorted);
        double median = sorted[sorted.length / 2];
        double mad = 0;
        for (double v : sorted) mad += Math.abs(v - median);
        mad /= sorted.length;
        double spread = Math.max(mad * 1.4826, 1e-4);
        double standOut = (bestAt - median) / spread;
        int bestLag = Math.max(MIN_LAG, (int) Math.round(lagF));
        double confidence = Math.max(0, Math.min(1, bestAt));
        if (standOut < MIN_STANDOUT || bestAt < MIN_SCORE) {
            Result no = new Result(0, confidence, bestLag, lagF, 0);
            no.standOut = standOut;
            return no;
        }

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
        Result r = new Result(bpm, confidence, bestLag, lagF, phase);
        r.standOut = standOut;
        return r;
    }

    static double bpmOf(double lag) { return lag <= 0 ? 0 : 60.0 * BIN_HZ / lag; }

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
