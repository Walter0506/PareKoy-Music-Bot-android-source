package com.parekoy.bot;

/**
 * 2.20.23: one track's beat grid - the tempo AND where the first beat actually falls.
 *
 * The tempo alone is not enough to land a join on a beat: a two-beat overlap placed from a tempo
 * still starts wherever the fade happens to begin. A grid is the tempo plus a phase anchor, so every
 * beat position is known exactly: anchor + k * (60 / bpm). It is measured once per track from a
 * decoded window, kept with the track, and every feature that needs a beat reads this one grid.
 *
 * The idea is from TG Drop Deck, which is not open source: its changelog describes the architecture
 * (a per-track grid with tempo and phase, nudged finely and wrapped inside one beat), and this is the
 * same shape written from that description. No code is taken from it.
 */
public final class BeatGrid {

    /** Below this a grid is not used for a join: a wrong grid is worse than no grid. */
    public static final double MIN_CONFIDENCE = 0.10;

    /** The tempo, beats per minute. */
    public final double bpm;
    /** Where a beat falls, in seconds from the start of the track. */
    public final double anchorSec;
    /** 0 to 1, from the estimator. */
    public final double confidence;
    /** How much of the track the grid was measured over, for the log. */
    public final double measuredSec;

    public BeatGrid(double bpm, double anchorSec, double confidence, double measuredSec) {
        this.bpm = bpm;
        this.confidence = confidence;
        this.measuredSec = measuredSec;
        double beat = bpm > 0 ? 60.0 / bpm : 0;
        // the anchor is wrapped inside one beat, so two measurements of the same track agree
        double a = anchorSec;
        if (beat > 0) {
            a = a % beat;
            if (a < 0) a += beat;
        }
        this.anchorSec = a;
    }

    public boolean usable() { return bpm > 0 && confidence >= MIN_CONFIDENCE; }

    public double beatSeconds() { return bpm > 0 ? 60.0 / bpm : 0; }

    /** The first beat at or after {@code t} seconds, or {@code t} when the grid is not usable. */
    public double nextBeat(double t) {
        if (!usable()) return t;
        double beat = beatSeconds();
        if (t <= anchorSec) return anchorSec;
        double k = Math.ceil((t - anchorSec) / beat);
        return anchorSec + k * beat;
    }

    /** The beat before {@code t}. */
    public double previousBeat(double t) {
        if (!usable()) return t;
        double beat = beatSeconds();
        double k = Math.floor((t - anchorSec) / beat);
        return anchorSec + k * beat;
    }

    /** How many beats fit in {@code seconds}, rounded to the nearest whole beat (at least 1). */
    public int wholeBeats(double seconds) {
        if (!usable()) return 0;
        return Math.max(1, (int) Math.round(seconds / beatSeconds()));
    }

    /** How far {@code t} is from the nearest beat, in seconds. */
    public double distanceToBeat(double t) {
        if (!usable()) return 0;
        double n = nextBeat(t);
        double p = previousBeat(t);
        return Math.min(n - t, t - p);
    }

    public String toJson() {
        return "{\"bpm\": " + round(bpm, 4) + ", \"anchor\": " + round(anchorSec, 5)
                + ", \"confidence\": " + round(confidence, 4) + ", \"measured\": " + round(measuredSec, 2) + "}";
    }

    private static String round(double v, int places) {
        return String.format(java.util.Locale.ROOT, "%." + places + "f", v);
    }

    /** Reads a grid back; null when the text is not one. */
    public static BeatGrid fromJson(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            Object o = Json.parse(json);
            if (!(o instanceof java.util.Map)) return null;
            java.util.Map<?, ?> m = (java.util.Map<?, ?>) o;
            double bpm = num(m.get("bpm")), anchor = num(m.get("anchor"));
            double conf = num(m.get("confidence")), measured = num(m.get("measured"));
            if (bpm <= 0) return null;
            return new BeatGrid(bpm, anchor, conf, measured);
        } catch (Exception e) {
            return null;
        }
    }

    private static double num(Object o) {
        if (o instanceof Number) return ((Number) o).doubleValue();
        if (o instanceof String) {
            try { return Double.parseDouble(((String) o).trim()); } catch (NumberFormatException e) { return 0; }
        }
        return 0;
    }

    /**
     * The grid of a decoded window: the tempo and phase from the estimator, turned into an absolute
     * anchor. {@code env} is the onset envelope of {@code windowStartSec} onwards, one value every
     * {@link Beats#BIN_HZ} to the second.
     */
    public static BeatGrid of(float[] env, int n, double windowStartSec) {
        Beats.Result r = Beats.analyse(env, n);
        if (r == null || !r.confident() || r.periodF <= 0) {
            return new BeatGrid(0, 0, r == null ? 0 : r.confidence, n / (double) Beats.BIN_HZ);
        }
        double anchor = windowStartSec + r.phase / (double) Beats.BIN_HZ;
        return new BeatGrid(r.bpm, anchor, r.confidence, n / (double) Beats.BIN_HZ);
    }

    /** The same grid, doubled or halved: for a track the estimator read at the wrong octave. */
    public BeatGrid times(double factor) {
        if (factor <= 0) return this;
        return new BeatGrid(bpm * factor, anchorSec, confidence, measuredSec);
    }
}
