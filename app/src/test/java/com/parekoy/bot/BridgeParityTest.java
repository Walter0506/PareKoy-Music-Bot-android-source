package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * A brand new bridge must not play quieter than the server it comes from. The bridge gain is
 * LiveMix's listen curve (32 * (volume/100)^3) divided by its value at the default, so at the
 * default it is exactly unity, and every other volume keeps the same curve, only shifted.
 */
public class BridgeParityTest {

    @Test
    public void aNewBridgeIsExactlyUnity() {
        float g = Premium.bridgeGainFor(Premium.BRIDGE_DEFAULT_VOLUME);
        assertEquals("a fresh bridge must play at parity with the source", 1.0f, g, 0.0f);
    }

    @Test
    public void theRestOfTheCurveIsUnchangedApartFromTheShift() {
        float shift = LiveMix.listenGain(Premium.BRIDGE_DEFAULT_VOLUME);
        for (int v = 1; v <= 100; v++) {
            assertEquals("volume " + v, LiveMix.listenGain(v) / shift, Premium.bridgeGainFor(v), 1e-6f);
        }
        // the slider still goes well above and below unity, as it did before
        assertTrue(Premium.bridgeGainFor(100) > 25f);
        assertTrue(Premium.bridgeGainFor(1) < 0.001f);
        // and louder is still louder, all the way up
        for (int v = 2; v <= 100; v++)
            assertTrue("volume " + v, Premium.bridgeGainFor(v) > Premium.bridgeGainFor(v - 1));
    }

    @Test
    public void theLowestVolumeIsStillNearlySilent() {
        // the curve clamps to 1, and silence itself is the separate mute flag, not volume 0
        assertEquals(Premium.bridgeGainFor(1), Premium.bridgeGainFor(0), 1e-9f);
        assertTrue("volume 1 should be effectively silent", Premium.bridgeGainFor(1) < 0.001f);
    }
}
