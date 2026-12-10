package com.parekoy.android;

import org.junit.Test;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

public class DjDecodeTest {
    @Test public void deadlineIncludesWaitingForFirstByte() throws Exception {
        Process child = new ProcessBuilder("sh", "-c", "exec sleep 10").start();
        try {
            assertNull(DjDecode.read(child, 150, 4096));
            assertTrue(child.waitFor(2, TimeUnit.SECONDS));
        } finally { child.destroyForcibly(); }
    }

    @Test public void decodesStereoPcmAndRejectsOversizedClip() throws Exception {
        assertArrayEquals(new short[]{1, -1}, DjDecode.read(clip(), 2000, 4));
        assertNull(DjDecode.read(clip(), 2000, 3));
    }

    private static Process clip() throws Exception {
        return new ProcessBuilder("sh", "-c", "printf '\\001\\000\\377\\377'").start();
    }
}
