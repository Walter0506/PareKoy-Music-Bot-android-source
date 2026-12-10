package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicInteger;

/** 0.24: qq on a server closes the whole app (Python os._exit), once, after stopping everything. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class QuitTest {
    private final AtomicInteger closed = new AtomicInteger();
    private BotManager manager;

    @Before
    public void setUp() throws Exception {
        Context ctx = ApplicationProvider.getApplicationContext();
        java.nio.file.Path ext = java.nio.file.Files.createTempDirectory("sdcard");
        org.robolectric.shadows.ShadowEnvironment.setExternalStorageDirectory(ext);
        Field f = BotManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        BotManager.quitProcess = closed::incrementAndGet; // never kill the test JVM
        manager = BotManager.get(ctx);
    }

    private void waitClosed() throws InterruptedException {
        long end = System.currentTimeMillis() + 10000;
        while (closed.get() == 0 && System.currentTimeMillis() < end) {
            ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS);
            Thread.sleep(20);
        }
    }

    @Test
    public void qqStopsEverythingThenClosesTheApp() throws Exception {
        manager.quitApp("Gokbu");
        waitClosed();
        assertEquals(1, closed.get());
        String log = manager.logText();
        assertTrue(log, log.contains("qq on Gokbu: closing the app"));
        assertTrue(log, log.contains("Exit: everything stopped"));
        assertTrue("stopped before closing", log.indexOf("Exit: everything stopped") > log.indexOf("qq on Gokbu"));
    }

    @Test
    public void qqFromTwoServersClosesOnce() throws Exception {
        manager.quitApp("Gokbu");
        manager.quitApp("Other");
        waitClosed();
        Thread.sleep(300);
        ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(1, closed.get());
        assertTrue(!manager.logText().contains("qq on Other"));
    }
}
