package com.parekoy.bot;

import org.junit.Test;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public class ProcessCaptureTest {
    @Test public void normalCompletionCapturesBothStreams() throws Exception {
        Process child = new ProcessBuilder("sh", "-c", "printf hello; printf detail >&2").start();
        Platform.Result result = ProcessCapture.read(child, 2000, 100, 100);
        assertEquals(0, result.exitCode);
        assertEquals("hello", result.out);
        assertEquals("detail", result.err);
    }

    @Test public void timeoutDiscardsPartialOutputAndStopsChild() throws Exception {
        Process child = new ProcessBuilder("sh", "-c", "printf partial; exec sleep 10").start();
        try {
            try { ProcessCapture.read(child, 150, 100, 100); fail("should time out"); }
            catch (IOException e) { assertTrue(e.getMessage().contains("timed out")); }
            assertTrue(child.waitFor(2, TimeUnit.SECONDS));
        } finally { child.destroyForcibly(); }
    }

    @Test public void interruptionStopsChildDuringPipeRead() throws Exception {
        Process child = new ProcessBuilder("sh", "-c", "exec sleep 10").start();
        try {
            FutureTask<Boolean> result = new FutureTask<>(() -> {
                try { ProcessCapture.read(child, 5000, 100, 100); return false; }
                catch (InterruptedException e) { return true; }
            });
            Thread t = new Thread(result);
            t.start();
            t.interrupt();
            assertTrue(result.get(2, TimeUnit.SECONDS));
            assertTrue(child.waitFor(2, TimeUnit.SECONDS));
        } finally { child.destroyForcibly(); }
    }

    @Test public void persistentWorkerTimesOutOnBlockedWrite() throws Exception {
        Process child = new ProcessBuilder("sh", "-c", "printf '%s\\n' '{\"id\":\"ready\"}'; exec sleep 10").start();
        Platform pf = new Platform() {
            public void log(String line) { }
            public void onState(String line) { }
            public Process startFfmpeg(List<String> args) { return null; }
            public Process startYtWorker(String script) { return child; }
            public Result runYtDlp(List<String> args) { return null; }
        };
        YtWorker.acquire(pf);
        try {
            YtWorker worker = YtWorker.get(pf);
            assertTrue(worker.usable(3000));
            char[] chars = new char[256 * 1024];
            java.util.Arrays.fill(chars, 'x');
            assertNull(worker.call(Collections.singletonMap("q", new String(chars)), 400));
            assertTrue(child.waitFor(2, TimeUnit.SECONDS));
        } finally { YtWorker.release(); child.destroyForcibly(); }
    }
}
