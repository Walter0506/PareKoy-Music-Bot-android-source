package com.parekoy.bot;

/**
 * 2.20.22: where a song's audio actually ends.
 *
 * Downloaded tracks often carry a second or two of digital silence or encoder padding at the end,
 * and the container's declared length counts it. A crossfade cued from the declared length spends
 * part of itself inside that silence, so the join sounds late or empty. This looks at the last
 * stretch of the audio in 20 ms blocks and says how many seconds of it are silence.
 *
 * The method is the one TG Drop Deck uses: seek to the end, decode, take the peak of each 20 ms
 * block, and find the last block that rises above a floor.
 */
public final class Silence {

    private Silence() { }

    /** One block is 20 ms. */
    public static final int BLOCK_MS = 20;

    /**
     * Below this peak a block counts as silence: about 1 percent of full scale, which is under the
     * noise floor of any real recording but well above the exact zeros of encoder padding.
     */
    public static final int FLOOR = 328;

    /**
     * How many seconds of silence the audio ends with. 0 when it ends with sound, and 0 when the
     * whole thing is silence (there is nothing to cue from, so the caller keeps the declared length).
     */
    public static double tailSeconds(short[] pcm, int sampleRate) {
        if (pcm == null || pcm.length == 0 || sampleRate <= 0) return 0;
        int block = Math.max(1, sampleRate * BLOCK_MS / 1000);
        int blocks = pcm.length / block;
        if (blocks == 0) return 0;
        int lastSound = -1;
        for (int b = blocks - 1; b >= 0; b--) {
            int peak = 0;
            int from = b * block, to = from + block;
            for (int i = from; i < to; i++) {
                int v = Math.abs(pcm[i]);
                if (v > peak) peak = v;
            }
            if (peak > FLOOR) { lastSound = b; break; }
        }
        if (lastSound < 0) return 0;                       // all silence: nothing to measure against
        int soundEnd = (lastSound + 1) * block;            // the sample just after the last audible block
        int tailSamples = pcm.length - soundEnd;
        if (tailSamples <= 0) return 0;
        return tailSamples / (double) sampleRate;
    }
}
