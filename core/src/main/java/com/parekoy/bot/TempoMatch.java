package com.parekoy.bot;

/**
 * 2.20.16: tempo matching for the crossfade. The song coming in is played a little faster or a
 * little slower for the length of the overlap, so that both songs share one tempo and the beats
 * stay together all the way through the mix, and it goes back to its own tempo the moment the mix
 * is over.
 *
 * WSOLA: overlap-add of overlapping frames, with a search for the frame position that keeps the
 * waveform continuous. Nothing is resampled, so the pitch does not move: the beats move, the notes
 * stay where they are.
 *
 * It runs on the audio as it is already being decoded for the crossfade, so nothing is decoded
 * twice and nothing is held beyond a third of a second of audio.
 */
public final class TempoMatch {

    /** Samples in one frame (21 ms at 48 kHz). */
    public static final int FRAME = 1024;
    /** Output samples one frame adds (half a frame: Hann windows at half a frame sum to exactly 1). */
    public static final int HOP = FRAME / 2;
    /** How far, either way, the join may be moved to find a continuous waveform. */
    public static final int SEARCH = 96;
    /** The search walks in steps of this many samples. */
    static final int STEP = 4;
    /** Input held for the search: frames, 0.34 s at 48 kHz. */
    private static final int CAP = 16384;

    /** Input frames used for one output frame: 1.05 is the song playing 5 percent faster. It can be
     *  changed while the stretch runs, which is how the song going out glides into the tempo of the
     *  one coming in (2.20.19). */
    private double inPerOut;

    private final float[] win = new float[FRAME];
    private final float[] acc = new float[FRAME * 2];
    private final float[] ring = new float[CAP * 2];

    private int head;          // ring index of the oldest frame kept
    private int ringCount;     // frames kept
    private long base;         // input frame number of the oldest frame kept
    private double aPos;       // where the next frame is taken from, input frames
    private boolean primed;
    private int prevFrom;      // where the last frame was taken from, input frames
    private int pushed;        // input frames pushed so far
    private int produced;      // output frames produced so far

    /**
     * @param speed how much faster than its own tempo the song plays during the mix: 1.05 is five
     *              percent faster, 0.95 five percent slower. Must be 0.9 to 1.1.
     */
    /** 2.20.19: move the stretch to a new speed, for a glide that lasts seconds. */
    public void setSpeed(double speed) {
        if (speed >= 0.9 && speed <= 1.1) inPerOut = speed;
    }

    /** The speed it is running at now. */
    public double speed() { return inPerOut; }

    public TempoMatch(double speed) {
        if (!(speed >= 0.9 && speed <= 1.1)) throw new IllegalArgumentException("speed " + speed);
        this.inPerOut = speed;
        for (int i = 0; i < FRAME; i++) win[i] = (float) (0.5 * (1 - Math.cos(2 * Math.PI * i / FRAME)));
        this.aPos = 0;
    }

    /** Adds one block of the song, stereo interleaved, as the player already has it. */
    public void push(float[] stereo, int frames) {
        for (int f = 0; f < frames; f++) {
            if (ringCount == CAP) return;   // full: the caller is ahead of itself, never expected
            int at = ((head + ringCount) % CAP) * 2;
            ring[at] = stereo[f * 2];
            ring[at + 1] = stereo[f * 2 + 1];
            ringCount++;
        }
        pushed += frames;
    }

    /** How many output frames can be produced right now. */
    public int available() {
        long need = (long) Math.ceil(aPos) + SEARCH + FRAME + 1;
        long have = base + ringCount;
        if (have < need) return 0;
        long usable = have - need;                       // input frames beyond what the next frame needs
        long ops = (long) (usable / (inPerOut * HOP)) + 1;
        return (int) Math.min(Integer.MAX_VALUE, ops * HOP);
    }

    /**
     * Writes up to want output frames, stereo interleaved. Returns how many were written; 0 when
     * there is not enough input yet.
     */
    public int produce(float[] out, int want) {
        int written = 0;
        while (written + HOP <= want && available() >= HOP) {
            frame();
            System.arraycopy(acc, 0, out, written * 2, HOP * 2);
            // what was just written is final: slide the accumulator on by one hop
            System.arraycopy(acc, HOP * 2, acc, 0, (FRAME - HOP) * 2);
            java.util.Arrays.fill(acc, (FRAME - HOP) * 2, FRAME * 2, 0f);
            written += HOP;
            produced += HOP;
        }
        return written;
    }

    /** One frame: pick where to take it from, window it in, and add it to the accumulator. */
    private void frame() {
        int at = (int) Math.round(aPos);
        int best = 0;
        if (primed) {
            // The frame to continue: what would naturally have followed the last one, in the song's
            // own audio. The frame chosen next is the one that carries that waveform on, so the
            // joins land on the same part of the wave and the pitch does not move.
            int ref = prevFrom + HOP;
            double bestScore = Double.NEGATIVE_INFINITY;
            for (int d = -SEARCH; d <= SEARCH; d += STEP) {
                if (!have(at + d) || !have(ref + HOP - 1)) continue;
                double num = 0, den = 0;
                for (int i = 0; i < HOP; i += 2) {
                    float s = sample(at + d + i, 0);
                    float a = sample(ref + i, 0);
                    num += s * a;
                    den += s * s;
                }
                if (den <= 1e-9) continue;
                double score = num / Math.sqrt(den);
                if (score > bestScore) { bestScore = score; best = d; }
            }
        }
        int from = at + best;
        prevFrom = from;
        for (int i = 0; i < FRAME; i++) {
            float w = win[i];
            acc[i * 2] += sample(from + i, 0) * w;
            acc[i * 2 + 1] += sample(from + i, 1) * w;
        }
        primed = true;
        // drop what has been used, keeping the search window behind the next frame
        long keepFrom = (long) Math.floor(aPos + best) - SEARCH;
        if (keepFrom > base) {
            int drop = (int) Math.min(ringCount, keepFrom - base);
            head = (head + drop) % CAP;
            ringCount -= drop;
            base += drop;
        }
        aPos += inPerOut * HOP;
    }

    private boolean have(long i) { return i >= base && i < base + ringCount; }

    private float sample(long i, int ch) {
        if (i < base) return 0f;
        long off = i - base;
        if (off >= ringCount) return 0f;
        return ring[((int) ((head + off) % CAP)) * 2 + ch];
    }

    /** Input frames that were never used, still in the ring, oldest first: hand these back so the
     *  song carries on from exactly where the mix left it. */
    public int leftover(float[] out) {
        int n = ringCount;
        for (int i = 0; i < n; i++) {
            int at = ((head + i) % CAP) * 2;
            out[i * 2] = ring[at];
            out[i * 2 + 1] = ring[at + 1];
        }
        return n;
    }

    /** How far the two tempos may be apart and still be matched: 8 percent, either way. Past this
     *  the stretch starts to be heard in voices, so the beat-matched crossfade of 2.20.15 is used. */
    public static final double MAX_DIFF = 0.08;

    /**
     * How much faster or slower the song coming in has to play to sit on the tempo of the song
     * going out: 1 when it already does, or when the two are too far apart to stretch.
     */
    public static double speedFor(double bpmOut, double bpmIn) {
        if (!(bpmOut > 0) || !(bpmIn > 0)) return 1;
        double v = bpmOut / bpmIn;
        if (v < 1 - MAX_DIFF || v > 1 + MAX_DIFF) return 1;
        return v;
    }

    /** Output frames produced so far. */
    public int produced() { return produced; }
    /** Input frames pushed so far. */
    public int pushed() { return pushed; }
}
