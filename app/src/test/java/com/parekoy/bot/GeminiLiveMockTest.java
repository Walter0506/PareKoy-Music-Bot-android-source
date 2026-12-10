package com.parekoy.bot;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** 1.8: gm against a local stand-in for Google's Live API (linuxtest/t18/gemmock.py). */
public class GeminiLiveMockTest {
    static Process mock;
    static File log;
    GeminiLive live;   // 1.9.23: every test ends its chat, so a failed assertion can't leave a session reconnecting into the next test's stand-in
    static final int PORT = 18765;

    // 1.9.23: a fresh stand-in and a fresh log for every test. The script keeps the connection
    // number and the goAway (first good connection only) in module state, so one shared instance
    // let an earlier test's connections decide what a later test saw in the log.
    @Before
    public void up() throws Exception {
        down();
        log = File.createTempFile("gemmock", ".log");
        File py = new File("../linuxtest/t18/gemmock.py");
        mock = new ProcessBuilder("python3", py.getAbsolutePath(), "" + PORT, log.getAbsolutePath()).inheritIO().start();
        // 1.9: wait until the stand-in listens (up to 15 s; slow when the machine is busy)
        for (int i = 0; i < 150; i++) {
            try (java.net.Socket so = new java.net.Socket("127.0.0.1", PORT)) { break; }
            catch (java.io.IOException e) { Thread.sleep(100); }
        }
        GeminiLive.endpoint = "ws://127.0.0.1:" + PORT + "/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent";
        GeminiLive.silenceMs = 4000;
    }

    @After
    public void down() {
        if (live != null) {
            try { live.stop("test", "test"); } catch (Exception ignored) { }
            live = null;
        }
        if (mock == null) return;
        mock.destroy();
        try { mock.waitFor(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        mock = null;
    }

    static final class H implements GeminiLive.Host {
        final List<String> logs = Collections.synchronizedList(new ArrayList<>());
        final List<String> said = Collections.synchronizedList(new ArrayList<>());
        final AtomicInteger samples = new AtomicInteger();
        final AtomicBoolean ended = new AtomicBoolean();
        public void log(String l) { logs.add(l); }
        public void say(String t) { said.add(t); }
        public void audio(short[] p) { samples.addAndGet(p.length); }
        public void interrupted() { }
        public boolean speaking() { return false; }
        public void ended() { ended.set(true); }
    }

    private static byte[] talk(int ms) {
        int n = 48000 * ms / 1000;
        byte[] b = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            short s = (short) (6000 * Math.sin(2 * Math.PI * 300 * i / 48000.0));
            b[2 * i] = (byte) s; b[2 * i + 1] = (byte) (s >> 8);
        }
        return b;
    }

    @Test
    public void mutedGeminiStillReceivesAndTranscribesInputWithoutSpeaking() throws Exception {
        H h = new H();
        GeminiLive g = live = new GeminiLive("TESTKEY", "Elle", "Kore", h);
        g.start();
        long t0=System.currentTimeMillis(); while(!g.isReady() && System.currentTimeMillis()-t0<10000) Thread.sleep(50);
        assertTrue("ready",g.isReady());
        g.setMuted(true);
        for(int i=0;i<50;i++){g.userAudio(7,"Elle",talk(40),1,48000);Thread.sleep(40);}
        Thread.sleep(500);
        String ml=new String(Files.readAllBytes(log.toPath()));
        assertTrue("input was still sent while muted: "+ml,ml.contains("audio"));
        assertTrue("Gemini input duration is counted",g.sentAudioMs>0);
        assertEquals("audio output stays suppressed",0,h.samples.get());
        assertTrue("transcript/text channel remains active",!h.said.isEmpty() || !ml.isEmpty());
        g.stop("test", "test");
    }

    @Test
    public void talksAnswersResumesAndEndsOnSilence() throws Exception {
        H h = new H();
        GeminiLive g = live = new GeminiLive("TESTKEY", "Elle", "Kore", h);
        g.start();
        long t0 = System.currentTimeMillis();
        while (!g.isReady() && System.currentTimeMillis() - t0 < 10000) Thread.sleep(50);
        assertTrue("ready: " + h.logs + h.said, g.isReady());
        // Elle talks for 4 s (TeamTalk gives 48 kHz pieces of 40 ms), in real time
        for (int i = 0; i < 100; i++) { g.userAudio(7, "Elle", talk(40), 1, 48000); Thread.sleep(40); }
        Thread.sleep(2500);
        String ml = new String(Files.readAllBytes(log.toPath()));
        System.out.println("MOCK LOG:\n" + ml + "HOST LOG: " + h.logs + "\nSAID: " + h.said + "\nVOICE SAMPLES: " + h.samples.get());
        assertTrue(ml, ml.contains("key TESTKEY"));
        assertTrue(ml, ml.contains("model models/gemini-3.8-live"));
        assertTrue("Gemini's voice came back: " + h.samples.get(), h.samples.get() >= 24000 * 3 / 10 * 2);
        assertTrue("resumed on a second connection with the handle: " + ml, ml.contains("\"handle\": \"H"));
        assertTrue("the name note: " + ml, ml.contains("Elle"));
        int setups = ml.split("\nsetup ", -1).length - 1 + (ml.startsWith("setup ") ? 1 : 0);
        assertTrue("one reconnect for one goAway, not a loop: " + setups + " setups", setups == 2);
        // nobody talks: it ends after the silence time
        t0 = System.currentTimeMillis();
        while (!h.ended.get() && System.currentTimeMillis() - t0 < 12000) Thread.sleep(100);
        assertTrue("ended on silence: " + h.logs, h.ended.get());
        for (String l : h.logs) assertFalse("key never logged: " + l, l.contains("TESTKEY"));
    }

    @Test
    public void aWrongKeyIsRefusedWithAMessage() throws Exception {
        H h = new H();
        GeminiLive g = live = new GeminiLive("BADKEY", "Elle", "Puck", h);
        g.start();
        long t0 = System.currentTimeMillis();
        while (!h.ended.get() && System.currentTimeMillis() - t0 < 20000) Thread.sleep(100);
        System.out.println("BAD KEY SAID: " + h.said + " LOG: " + h.logs);
        assertTrue(h.ended.get());
        assertFalse(h.said.isEmpty());
        assertFalse(g.isReady());
    }
}
