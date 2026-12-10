package com.parekoy.bot;

import static org.junit.Assert.*;

import java.io.IOException;
import java.util.List;
import org.junit.Test;

/** 1.9.3: only a low-RAM phone gets the lighter ffmpeg chain; every other phone keeps 1.9.2's exactly. */
public class LeanFfmpeg193Test {

    static Platform pf(boolean lean) {
        return new Platform() {
            public Result runYtDlp(List<String> args) { return null; }
            public Process startYtWorker(String script) throws IOException { throw new IOException(); }
            public Process startFfmpeg(List<String> args) throws IOException { throw new IOException(); }
            public void log(String line) { }
            public void onState(String state) { }
            public boolean leanMemory() { return lean; }
        };
    }

    static String af(List<String> a) { return a.get(a.indexOf("-af") + 1); }

    static Track song() {
        Track t = new Track();
        t.title = "Song"; t.streamUrl = "https://rr1---sn-abc.googlevideo.com/videoplayback?x=1";
        return t;
    }

    @Test public void otherPhonesKeepLoudnormAndSoxr() {
        String f = af(new Player(pf(false), null, null).ffmpegArgs(song(), true));
        assertEquals(Player.LEVEL_FILTER + "," + Player.LEVEL_TAIL_FIX + "," + Player.RESAMPLE_FILTER, f);
        assertTrue(f, f.contains("loudnorm") && f.contains("soxr"));
    }

    @Test public void lowRamPhoneUsesTheLighterChain() {
        String f = af(new Player(pf(true), null, null).ffmpegArgs(song(), true));
        assertFalse(f, f.contains("loudnorm"));
        assertFalse(f, f.contains("soxr"));
        assertTrue(f, f.startsWith("dynaudnorm="));
        assertTrue(f, f.endsWith(Player.RESAMPLE_FILTER_SWR));
    }

    @Test public void levelingOffIsTheSameAsBefore() {
        assertEquals(Player.RESAMPLE_FILTER, af(new Player(pf(false), null, null).ffmpegArgs(song(), false)));
    }
}
