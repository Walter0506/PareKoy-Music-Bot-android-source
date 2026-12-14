package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.Assume;
import org.junit.Test;

/**
 * Checks what the volume-drag change is supposed to preserve, by measuring the audio that actually
 * reaches the sink rather than trusting the count of stream restarts:
 *
 *  1. the gain still follows the slider during a drag (the level of the sent blocks rises with it),
 *  2. the stream is not restarted on every step of the drag,
 *  3. audio keeps flowing through the drag, so no blocks are lost while re-sends are held back.
 */
public class VolumeGainResponseTest {

    static final class Pf implements Platform {
        public void log(String line) { }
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

    /** Records every block that reaches TeamTalk, with the stream it arrived on. */
    static final class Sink implements Player.Sink {
        final List<Integer> ids = Collections.synchronizedList(new ArrayList<>());
        final List<byte[]> pcm = Collections.synchronizedList(new ArrayList<>());
        public boolean canTransmit() { return true; }
        public synchronized boolean insert(int id, byte[] block, int frames) {
            ids.add(id);
            pcm.add(block.clone());
            return true;
        }
        public void cut(int id) { }
        public boolean monoChannel() { return false; }

        double rms(int from, int to) {
            long sum = 0; long n = 0;
            synchronized (pcm) {
                for (int i = Math.max(0, from); i < Math.min(to, pcm.size()); i++) {
                    byte[] b = pcm.get(i);
                    for (int k = 0; k + 1 < b.length; k += 2) {
                        int v = (short) ((b[k] & 0xff) | (b[k + 1] << 8));
                        sum += (long) v * v;
                        n++;
                    }
                }
            }
            return n == 0 ? 0 : Math.sqrt((double) sum / n);
        }

        int restartsBetween(int from, int to) {
            int changes = 0; int last = -1;
            synchronized (ids) {
                if (from > 0 && from <= ids.size()) last = ids.get(from - 1);
                for (int i = Math.max(0, from); i < Math.min(to, ids.size()); i++) {
                    int id = ids.get(i);
                    if (id != last) { changes++; last = id; }
                }
            }
            return changes;
        }

        int size() { return ids.size(); }
    }

    @Test
    public void theGainFollowsTheSliderAndTheStreamStopsRestartingOnEveryStep() throws Exception {
        Assume.assumeTrue("/usr/bin/ffmpeg", new File("/usr/bin/ffmpeg").exists());
        File wav = File.createTempFile("gain1k", ".wav");
        wav.deleteOnExit();
        Process ff = new ProcessBuilder("/usr/bin/ffmpeg", "-y", "-v", "error", "-f", "lavfi",
                "-i", "sine=frequency=1000:duration=8", "-ar", "48000", "-ac", "2", wav.getPath()).start();
        assertEquals(0, ff.waitFor());

        Sink sink = new Sink();
        CountDownLatch ended = new CountDownLatch(1);
        Player p = new Player(new Pf(), sink, new Player.Listener() {
            public void started(Player.Session s) { }
            public void ended(Player.Session s, String e) { ended.countDown(); }
        });
        Track t = new Track();
        t.title = "sine";
        t.streamUrl = wav.getPath();
        t.webpageUrl = wav.getPath();

        p.setVolume(30);
        p.play(t);
        Thread.sleep(1500);                       // let TeamTalk build its queue

        int before = sink.size();
        assertTrue("the song should be playing before the drag", before > 10);
        double quiet = sink.rms(before - 10, before);
        assertTrue("the quiet level should be audible", quiet > 100);

        // one drag, twenty steps, low to high, 20 ms apart
        int dragStart = sink.size();
        for (int i = 1; i <= 20; i++) {
            p.setVolume(30 + i * 3);              // 33 .. 90
            Thread.sleep(20);
        }
        int dragEnd = sink.size();
        Thread.sleep(600);

        int after = sink.size();
        double loud = sink.rms(after - 10, after);

        int restarts = sink.restartsBetween(dragStart, dragEnd);
        int blocksDuringDrag = dragEnd - dragStart;
        System.out.println("VolumeGain: quiet rms=" + Math.round(quiet) + " loud rms=" + Math.round(loud)
                + " ratio=" + String.format("%.2f", loud / quiet) + " restarts=" + restarts
                + " blocksDuringDrag=" + blocksDuringDrag);

        // 1. the level really did rise with the slider
        assertTrue("the volume did not follow the slider: " + Math.round(quiet) + " -> " + Math.round(loud),
                loud > quiet * 1.5);
        // 2. a 20-step drag must not restart the stream on every step (19 before the fix)
        assertTrue("the drag restarted the stream " + restarts + " times", restarts <= 4);
        // 3. audio kept flowing through the drag instead of being dropped while re-sends were held back
        assertTrue("only " + blocksDuringDrag + " blocks went out during the drag", blocksDuringDrag >= 10);

        assertTrue("the song still ends", ended.await(25, TimeUnit.SECONDS));
    }
}
