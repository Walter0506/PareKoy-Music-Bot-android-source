package com.parekoy.bot;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * 2.5: muting one side of a bridge must make that direction exactly silent, not merely quiet, and
 * must leave the other side and the volume alone.
 */
public class BridgeSideMuteTest {

    @Test
    public void aMutedDirectionIsExactlySilent() {
        assertEquals("a muted side must be true zero, not a small gain",
                0.0f, Premium.bridgeGainFor(Premium.BRIDGE_DEFAULT_VOLUME, true), 0.0f);
        assertEquals(0.0f, Premium.bridgeGainFor(1, true), 0.0f);
        assertEquals(0.0f, Premium.bridgeGainFor(50, true), 0.0f);
        assertEquals(0.0f, Premium.bridgeGainFor(100, true), 0.0f);
    }

    @Test
    public void anUnmutedDirectionIsUnchanged() {
        assertEquals("a fresh bridge is still exactly unity",
                1.0f, Premium.bridgeGainFor(Premium.BRIDGE_DEFAULT_VOLUME, false), 0.0f);
        for (int v = 1; v <= 100; v++)
            assertEquals("volume " + v, Premium.bridgeGainFor(v), Premium.bridgeGainFor(v, false), 0.0f);
    }
}
