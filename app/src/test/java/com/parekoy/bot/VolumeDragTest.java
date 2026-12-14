package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Assume;
import org.junit.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 2.3, reliability: dragging the volume slider on the Listen screen changes the volume many times a
 * second. 2.2 made one volume drive both the stream and the phone's speaker, so that slider now
 * calls Player.setVolume on every step of the drag.
 *
 * Every change re-sends the audio listeners have not heard yet on a NEW TeamTalk stream, and a new
 * stream drops the old queue: during a drag the listeners heard the same moment restart over and
 * over, and the phone paid for a full re-send per step.
 *
 * The fix allows at most one re-send per Player.RESEND_MIN_MS. The gain itself still changes on the
 * very next block (that is what the ramp in applyOutGain is for), so the volume still feels
 * immediate; only the repeated re-send of the queued audio is held back.
 */
public class VolumeDragTest {

    static final class Pf implements Platform {
        final List<String> logs = Collections.synchronizedList(new ArrayList<>());
        public void log(String line) { logs.add(line); }
        public Result runYtDlp(List<String> args) { return new Result(1, "", "no yt-dlp here"); }
        public Process startYtWorker(String script) throws java.io.IOException { throw new java.io.IOException("no worker"); }
        public Process startFfmpeg(List<String> args) throws java.io.IOException {
            List<String> cmd = new ArrayList<>();
            cmd.add("/usr/bin/ffmpeg");
            cmd.addAll(args);
            return new ProcessBuilder(cmd).redirectError(new File("/dev/null")).start();
        }
        public void onState(String state) { }
    }

    /** TeamTalk stand-in: takes every block and records the stream id it arrived on. */
    static final class Sink implements Player.Sink {
        final List<Integer> ids = Collections.synchronizedList(new ArrayList<>());
        public boolean canTransmit() { return true; }
        public synchronized boolean insert(int id, byte[] pcm, int frames) { ids.add(id); return true; }
        public void cut(int id) { }
        public boolean monoChannel() { return false; }
    }

    @Test
    public void aVolumeDragDoesNotRestartTheStreamOverAndOver() throws Exception {
        Assume.assumeTrue(new File("/usr/bin/ffmpeg").exists());
        File wav = File.createTempFile("song1k", ".wav");
        wav.deleteOnExit();
        Process ff = new ProcessBuilder("/usr/bin/ffmpeg", "-y", "-v", "error", "-f", "lavfi",
                "-i", "sine=frequency=1000:duration=6", "-ar", "48000", "-ac", "2", wav.getPath()).start();
        assertEquals(0, ff.waitFor());

        Sink sink = new Sink();
        CountDownLatch ended = new CountDownLatch(1);
        Player p = new Player(new Pf(), sink, new Player.Listener() {
            public void started(Player.Session s) { }
            public void ended(Player.Session s, String e) { ended.countDown(); }
        });
        Track t = new Track();
        t.title = "song";
        t.streamUrl = wav.getPath();
        t.webpageUrl = wav.getPath();
        p.setVolume(60);
        p.play(t);
        Thread.sleep(1500);          // play a while, so TeamTalk holds a queue to re-send

        int start;
        synchronized (sink.ids) { start = sink.ids.size(); }
        assertTrue("the song should be playing before the drag", start > 10);

        // a drag: twenty steps, 20 ms apart, like a finger moving across the slider
        for (int i = 0; i < 20; i++) {
            p.setVolume(60 + (i % 40));
            Thread.sleep(20);
        }
        Thread.sleep(500);

        int changes = 0, last = -1;
        synchronized (sink.ids) {
            if (start > 0) last = sink.ids.get(start - 1);
            for (int i = start; i < sink.ids.size(); i++) {
                int id = sink.ids.get(i);
                if (id != last) { changes++; last = id; }
            }
        }
        System.out.println("VolumeDrag: " + changes + " stream restarts over a 20-step drag, "
                + sink.ids.size() + " blocks sent in total");
        assertTrue("the drag restarted the stream " + changes + " times; it must be at most 4",
                changes <= 4);
        assertTrue("the song still ends", ended.await(20, TimeUnit.SECONDS));
    }
}
