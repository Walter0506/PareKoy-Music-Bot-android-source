package com.parekoy.bot;

import static org.junit.Assert.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.*;

/** 1.8.1: the BotClockVoice crash (ArrayIndexOutOfBounds in Dsp.split from mixGeminiIdle) and the
 *  idle voice path with Gemini, Bot Clock clips, mono and stereo channels, odd chunk sizes and a
 *  TeamTalk queue that turns blocks away. */
public class GeminiIdle181Test {

    static final class NullPf implements Platform {
        final List<String> logs = Collections.synchronizedList(new ArrayList<>());
        public void log(String line) { logs.add(line); }
        public Result runYtDlp(List<String> args) { return new Result(1, "", "no yt-dlp here"); }
        public Process startYtWorker(String script) throws java.io.IOException { throw new java.io.IOException("no worker"); }
        public Process startFfmpeg(List<String> args) throws java.io.IOException {
            List<String> cmd = new ArrayList<>();
            cmd.add("/usr/bin/ffmpeg");
            cmd.addAll(args);
            return new ProcessBuilder(cmd).redirectError(new java.io.File("/dev/null")).start();
        }
        public void onState(String state) { }
    }

    /** A TeamTalk stand-in: paces like a 400 ms queue, turns away every third try, records blocks. */
    static final class Sink implements Player.Sink {
        final boolean mono;
        final List<byte[]> accepted = Collections.synchronizedList(new ArrayList<>());
        final AtomicInteger tries = new AtomicInteger(), refused = new AtomicInteger(), retriesSame = new AtomicInteger(), retriesDiff = new AtomicInteger();
        byte[] lastRefused;
        Sink(boolean mono) { this.mono = mono; }
        public boolean canTransmit() { return true; }
        public synchronized boolean insert(int id, byte[] pcm, int frames) {
            assertEquals("block size", frames * 4, pcm.length);
            int t = tries.incrementAndGet();
            if (lastRefused != null) {
                if (lastRefused == pcm || Arrays.equals(lastRefused, pcm)) retriesSame.incrementAndGet(); else retriesDiff.incrementAndGet();
                lastRefused = null;
            }
            if (t % 3 == 0) { refused.incrementAndGet(); lastRefused = pcm.clone(); return false; }
            accepted.add(pcm.clone());
            return true;
        }
        public void cut(int id) { }
        public boolean monoChannel() { return mono; }
    }

    static final Player.Listener L = new Player.Listener() {
        public void started(Player.Session s) { }
        public void ended(Player.Session s, String e) { }
    };

    final List<Throwable> threadErrors = Collections.synchronizedList(new ArrayList<>());
    Thread.UncaughtExceptionHandler old;

    @Before public void catchThreads() {
        old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> threadErrors.add(e));
    }

    @After public void restore() { Thread.setDefaultUncaughtExceptionHandler(old); }

    /** Gemini's 24 kHz 16-bit audio as bytes. */
    static byte[] tone24(int ms, double hz, int amp) {
        int n = 24000 * ms / 1000;
        byte[] b = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            short s = (short) (amp * Math.sin(2 * Math.PI * hz * i / 24000.0));
            b[2 * i] = (byte) s; b[2 * i + 1] = (byte) (s >> 8);
        }
        return b;
    }

    /** A Bot Clock clip: 48 kHz stereo interleaved. */
    static short[] clip(int ms, double hz) {
        int n = 48000 * ms / 1000;
        short[] s = new short[n * 2];
        for (int i = 0; i < n; i++) s[2 * i] = s[2 * i + 1] = (short) (7000 * Math.sin(2 * Math.PI * hz * i / 48000.0));
        return s;
    }

    /** Feeds Gemini's audio in chunks of the odd sizes given, through the same byte path as the real session. */
    static int feedOdd(Player p, GeminiLive g, byte[] all, int[] sizes) {
        int pos = 0, k = 0, samples = 0;
        while (pos < all.length) {
            int n = Math.min(sizes[k++ % sizes.length], all.length - pos);
            short[] pcm = g.pcmOf(Arrays.copyOfRange(all, pos, pos + n));
            pos += n;
            samples += pcm.length;
            boolean was = p.gemini.hasVoice();
            p.gemini.add(pcm);
            if (!was) p.liveWoke();
        }
        return samples;
    }

    static double goertzel(List<byte[]> blocks, double hz) {
        double s1 = 0, s2 = 0, w = 2 * Math.cos(2 * Math.PI * hz / 48000.0);
        long n = 0;
        for (byte[] b : blocks)
            for (int i = 0; i + 3 < b.length; i += 4) {
                double x = ((short) ((b[i] & 0xff) | (b[i + 1] << 8))) / 32768.0;
                double s0 = x + w * s1 - s2; s2 = s1; s1 = s0; n++;
            }
        return n == 0 ? 0 : Math.sqrt(s1 * s1 + s2 * s2 - w * s1 * s2) / n;
    }

    static int peak(List<byte[]> blocks) {
        int m = 0;
        for (byte[] b : blocks) for (int i = 0; i + 1 < b.length; i += 2) m = Math.max(m, Math.abs((short) ((b[i] & 0xff) | (b[i + 1] << 8))));
        return m;
    }

    static void waitQuiet(Player p, Sink s, long maxMs) throws Exception {
        long end = System.currentTimeMillis() + maxMs;
        int last = -1, still = 0;
        while (System.currentTimeMillis() < end) {
            Thread.sleep(100);
            int now = s.tries.get();
            if (now == last && !p.gemini.hasVoice()) { if (++still >= 4) return; } else still = 0;
            last = now;
        }
    }

    static final int[] ODD = {1, 7, 333, 1001, 0, 2399, 4801, 3, 960, 1919, 7681};

    private void run(boolean mono, boolean withClip) throws Exception {
        NullPf pf = new NullPf();
        Sink sink = new Sink(mono);
        Player p = new Player(pf, sink, L);
        GeminiLive g = new GeminiLive("TESTKEY", "Elle", "Puck", null);
        p.gemini.setOn(true);
        if (withClip) p.say(clip(1500, 1000));
        byte[] talk = tone24(2000, 300, 9000);
        int samples = feedOdd(p, g, talk, ODD);
        assertEquals("no sample lost or doubled across odd chunks", talk.length / 2, samples);
        waitQuiet(p, sink, 8000);
        String where = (mono ? "mono" : "stereo") + (withClip ? " + Bot Clock clip" : "");
        assertTrue(where + ": thread errors " + threadErrors, threadErrors.isEmpty());
        for (String l : pf.logs) assertFalse(where + ": " + l, l.contains("skipped one piece"));
        // 2 s of Gemini at 24 kHz is 2 s at 48 kHz: about 50 blocks of 40 ms (+ the clip)
        int blocks = sink.accepted.size();
        assertTrue(where + ": blocks " + blocks, blocks >= 49 && blocks <= 60);
        assertTrue(where + ": refused some", sink.refused.get() > 5);
        assertEquals(where + ": a refused block is sent again unchanged", 0, sink.retriesDiff.get());
        assertTrue(where + ": Gemini's 300 Hz is there", goertzel(sink.accepted, 300) > 0.03);
        if (withClip) assertTrue(where + ": the clip's 1 kHz is there", goertzel(sink.accepted, 1000) > 0.03);
        assertTrue(where + ": peak " + peak(sink.accepted), peak(sink.accepted) <= 32767 * 0.95);
        System.out.println("GeminiIdle181 " + where + ": blocks=" + blocks + " tries=" + sink.tries + " refused=" + sink.refused
                + " resentSame=" + sink.retriesSame + " 300Hz=" + String.format(Locale.US, "%.3f", goertzel(sink.accepted, 300))
                + " 1kHz=" + String.format(Locale.US, "%.3f", goertzel(sink.accepted, 1000)) + " peak=" + peak(sink.accepted));
        p.gemini.setOn(false);
    }

    @Test public void geminiIdleStereo() throws Exception { run(false, false); }
    @Test public void geminiIdleMono() throws Exception { run(true, false); }
    @Test public void geminiWithBotClockStereo() throws Exception { run(false, true); }
    @Test public void geminiWithBotClockMono() throws Exception { run(true, true); }

    /** Gemini talking while a song plays (the music path, real ffmpeg), on mono and stereo channels. */
    private void withMusic(boolean mono) throws Exception {
        org.junit.Assume.assumeTrue(new java.io.File("/usr/bin/ffmpeg").exists());
        java.io.File wav = java.io.File.createTempFile("song1k", ".wav");
        Process ff = new ProcessBuilder("/usr/bin/ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", "sine=frequency=1000:duration=5",
                "-ar", "48000", "-ac", "2", wav.getPath()).start();
        assertEquals(0, ff.waitFor());
        NullPf pf = new NullPf();
        Sink sink = new Sink(mono);
        CountDownLatch ended = new CountDownLatch(1);
        Player p = new Player(pf, sink, new Player.Listener() {
            public void started(Player.Session x) { }
            public void ended(Player.Session x, String e) { ended.countDown(); }
        });
        Track t = new Track();
        t.title = "song"; t.streamUrl = wav.getPath(); t.webpageUrl = wav.getPath();
        p.setVolume(70);
        p.play(t);
        Thread.sleep(1500);
        System.out.println("GeminiIdle181 music blocks after 1.5 s: " + sink.accepted.size());
        GeminiLive g = new GeminiLive("TESTKEY", "Elle", "Puck", null);
        p.gemini.setOn(true);
        int from = sink.accepted.size();
        feedOdd(p, g, tone24(1500, 300, 9000), ODD);
        assertTrue("song ended", ended.await(20, TimeUnit.SECONDS));
        String where = (mono ? "mono" : "stereo") + " with music";
        assertTrue(where + ": thread errors " + threadErrors, threadErrors.isEmpty());
        List<byte[]> during = new ArrayList<>(sink.accepted.subList(from, Math.min(sink.accepted.size(), from + 30)));
        List<byte[]> before = new ArrayList<>(sink.accepted.subList(Math.max(0, from - 10), from));
        System.out.println("GeminiIdle181 " + where + " before: 1kHz=" + String.format(Locale.US, "%.4f", goertzel(before, 1000)) + " during: 300Hz="
                + String.format(Locale.US, "%.4f", goertzel(during, 300)) + " 1kHz=" + String.format(Locale.US, "%.4f", goertzel(during, 1000)) + " n=" + during.size());
        assertTrue(where + ": Gemini's 300 Hz is there", goertzel(during, 300) > 0.03);
        assertTrue(where + ": the song's 1 kHz is still there (ducked)", goertzel(during, 1000) > 0.003);
        for (String l : pf.logs) assertFalse(where + ": " + l, l.contains("skipped one piece"));
        System.out.println("GeminiIdle181 " + where + ": blocks=" + sink.accepted.size() + " refused=" + sink.refused + " 300Hz="
                + String.format(Locale.US, "%.3f", goertzel(during, 300)) + " 1kHz=" + String.format(Locale.US, "%.3f", goertzel(during, 1000)));
        p.gemini.setOn(false);
        p.stop();
        wav.delete();
    }

    @Test public void geminiWithMusicStereo() throws Exception { withMusic(false); }
    @Test public void geminiWithMusicMono() throws Exception { withMusic(true); }

    /** The exact 1.8 crash: a 1920-frame stereo 16-bit block (7680 bytes) with Gemini talking. */
    @Test public void the7680ByteBlock() {
        Player p = new Player(new NullPf(), new Sink(false), L);
        p.gemini.setOn(true);
        GeminiLive g = new GeminiLive("TESTKEY", "Elle", "Puck", null);
        p.gemini.add(g.pcmOf(tone24(500, 300, 9000)));
        byte[] out = new byte[1920 * 4];
        assertEquals(7680, out.length);
        p.mixGeminiIdle(out, 1920, 5);          // 1.8 threw ArrayIndexOutOfBounds: length=7680; index=7680
        assertTrue(peak(Collections.singletonList(out)) > 1000);
        p.mixGeminiIdle(new byte[100], 1920, 5); // a short block can't read past its end either
        p.gemini.setOn(false);
    }

    @Test public void oddBytesStayAligned() {
        GeminiLive g = new GeminiLive("TESTKEY", "Elle", "Puck", null);
        byte[] all = tone24(100, 300, 9000);
        List<Short> got = new ArrayList<>();
        int pos = 0, k = 0;
        while (pos < all.length) {
            int n = Math.min(ODD[k++ % ODD.length], all.length - pos);
            for (short s : g.pcmOf(Arrays.copyOfRange(all, pos, pos + n))) got.add(s);
            pos += n;
        }
        assertEquals(all.length / 2, got.size());
        for (int i = 0; i < got.size(); i++) assertEquals((short) ((all[2 * i] & 0xff) | (all[2 * i + 1] << 8)), (short) got.get(i));
    }

    @Test public void emptyAndShortMixesAreSafe() {
        GeminiVoice v = new GeminiVoice();
        v.setOn(true);
        v.add(new short[0]);
        v.add(new short[]{1});
        v.add(new short[0]);
        float[] l = new float[10], r = new float[10];
        v.mix(l, r, 1920, false); // more frames than the arrays: capped, no exception
    }
}
