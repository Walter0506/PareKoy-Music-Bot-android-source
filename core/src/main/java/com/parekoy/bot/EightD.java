package com.parekoy.bot;

/**
 * 2.17: 8D audio - the sound goes round the listener's head instead of sitting still in front.
 * A slow, even circle: the left channel swells as the right one fades, then the other way round,
 * one turn every ten seconds, with constant power so the song never gets quieter or louder on the
 * way round. It is applied to the decoded audio before the volume, the same place as the equalizer.
 */
public final class EightD {

    /** One full turn of the circle, in seconds. */
    private static final double TURN_SECONDS = 10.0;
    /** How far the sound still comes out of the quiet side, so neither ear ever goes silent. */
    private static final double FLOOR = 0.18;

    private static volatile boolean on;

    public static void set(boolean b) { on = b; }
    public static boolean isOn() { return on; }
    /** The command: 8d on its own turns it on, 8d off turns it off. Returns the new state. */
    public static boolean toggle() { on = !on; return on; }

    private double phase;

    /** Spins this block round the head. l and r are interleaved-in-two-arrays floats, frames each. */
    public void process(float[] l, float[] r, int frames, int rate) {
        if (!on || frames <= 0) return;
        double step = 2 * Math.PI * (1.0 / TURN_SECONDS) / Math.max(1, rate);
        for (int i = 0; i < frames; i++) {
            double gl = FLOOR + (1 - FLOOR) * (0.5 + 0.5 * Math.cos(phase));
            double gr = FLOOR + (1 - FLOOR) * (0.5 + 0.5 * Math.cos(phase + Math.PI));
            l[i] = (float) (l[i] * gl);
            r[i] = (float) (r[i] * gr);
            phase += step;
            if (phase > 2 * Math.PI) phase -= 2 * Math.PI;
        }
    }
}
