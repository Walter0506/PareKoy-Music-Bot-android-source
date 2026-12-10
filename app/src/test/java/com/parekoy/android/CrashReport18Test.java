package com.parekoy.android;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.pm.PackageInfo;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivityManager;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

/**
 * 1.8: the Galaxy A04s report. The first open after installing 1.7 showed a native crash from
 * 45 minutes earlier, labelled 1.7. Each crash Android recorded is reported once, says the version
 * that actually crashed, never comes from before this install, and an update or a force stop is
 * never a crash. The screen doesn't wait for the crash check or for the yt-dlp update check.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CrashReport18Test {
    private Application app;
    private ShadowActivityManager am;
    private long now;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        java.nio.file.Path ext = java.nio.file.Files.createTempDirectory("sdcard");
        org.robolectric.shadows.ShadowEnvironment.setExternalStorageDirectory(ext);
        Field f = BotManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        BotManager.quitProcess = () -> { };
        app.getSharedPreferences(CrashLog.PREFS, Context.MODE_PRIVATE).edit().clear().commit();
        new File(new File(app.getFilesDir(), "logs"), "runs.txt").delete();
        am = Shadows.shadowOf((ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE));
        now = System.currentTimeMillis();
        PackageInfo pi = Shadows.shadowOf(app.getPackageManager()).getInternalMutablePackageInfo(app.getPackageName());
        pi.firstInstallTime = now - 30L * 24 * 3600 * 1000;   // installed a month ago
        pi.lastUpdateTime = now - 10L * 24 * 3600 * 1000;     // this version since 10 days ago
    }

    private ShadowActivityManager.ApplicationExitInfoBuilder record(int reason, long ts, int pid) {
        return ShadowActivityManager.ApplicationExitInfoBuilder.newBuilder()
                .setProcessName(app.getPackageName()).setPid(pid).setReason(reason).setTimestamp(ts)
                .setImportance(125).setStatus(reason == ApplicationExitInfo.REASON_CRASH_NATIVE ? 11 : 0);
    }

    private void add(ShadowActivityManager.ApplicationExitInfoBuilder b) {
        am.addApplicationExitInfo(b.build());
    }

    private static byte[] summary(int pid, long vc, String vn, long start) {
        return new SessionLog.Run(pid, vc, vn, start).line().getBytes(StandardCharsets.UTF_8);
    }

    /** The version this build really is, so the report's own line doesn't have to be re-pinned on
     *  every release (it used to say 1.9.13 (213) whatever the app was). */
    private String version() {
        try {
            PackageInfo pi = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
            return pi.versionName + " (" + pi.versionCode + ")";
        } catch (Exception e) { throw new AssertionError(e); }
    }

    @Test
    public void saysTheVersionThatCrashedAndReportsItOnce() {
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 60_000, 4242)
                .setProcessStateSummary(summary(4242, 170, "1.7", now - 600_000)));
        File f = CrashLog.checkLastExit(app);
        assertNotNull(f);
        String text = CrashLog.read(f);
        assertTrue(text, text.contains("Crashed in: Parekoy 1.7 (170)"));
        assertTrue(text, text.contains("Report written by: Parekoy " + version()));   // 1.9.22: was pinned to 1.9.13 (213)
        assertTrue(text, text.contains("Crash time: "));
        assertFalse("the report isn't labelled with the version making it", text.contains("App: Parekoy 1.8"));
        assertTrue(text, text.contains("Signal: SIGSEGV 11"));
        CrashLog.clearPending(app);
        assertNull("each crash is reported once", CrashLog.checkLastExit(app));
        assertNull(CrashLog.pending(app));
    }

    @Test
    public void aCrashFromBeforeTheUpdateIsAnEarlierVersion() {
        // the A04s: 1.7 installed (over the old version) at 12:24, the crash was at 11:40, the old
        // version didn't leave its version anywhere
        PackageInfo pi = Shadows.shadowOf(app.getPackageManager()).getInternalMutablePackageInfo(app.getPackageName());
        pi.lastUpdateTime = now - 60_000;
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 45 * 60_000, 31337));
        File f = CrashLog.checkLastExit(app);
        assertNotNull(f);
        String text = CrashLog.read(f);
        assertTrue(text, text.contains("Crashed in: an earlier version, not Parekoy " + version()));   // 1.9.22, as above
        assertTrue(text, text.contains("that version didn't save its log"));
    }

    @Test
    public void afterTheUpdateWithNoSummaryTheRunListSaysTheVersion() throws Exception {
        File runs = new File(new File(app.getFilesDir(), "logs"), "runs.txt");
        runs.getParentFile().mkdirs();
        try (Writer w = new OutputStreamWriter(new FileOutputStream(runs, true), StandardCharsets.UTF_8)) {
            w.write(new SessionLog.Run(777, 175, "1.7.5", now - 9_000_000).line() + "\n");   // an older run, same pid
            w.write(new SessionLog.Run(777, 179, "1.7.9", now - 300_000).line() + "\n");
            w.write(new SessionLog.Run(888, 180, "1.8", now - 200_000).line() + "\n");
        }
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 100_000, 777));
        String text = CrashLog.read(CrashLog.checkLastExit(app));
        assertTrue(text, text.contains("Crashed in: Parekoy 1.7.9 (179)"));
    }

    @Test
    public void nothingFromBeforeThisInstall() {
        // uninstalled and installed again: the old crash records aren't this install's
        PackageInfo pi = Shadows.shadowOf(app.getPackageManager()).getInternalMutablePackageInfo(app.getPackageName());
        pi.firstInstallTime = now - 1000;
        pi.lastUpdateTime = now - 1000;
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 3_600_000, 99));
        add(record(ApplicationExitInfo.REASON_ANR, now - 7_200_000, 98));
        assertNull(CrashLog.checkLastExit(app));
        assertNull(CrashLog.pending(app));
    }

    @Test
    public void anUpdateOrAForceStopIsNoCrash() {
        add(record(ApplicationExitInfo.REASON_USER_REQUESTED, now - 50_000, 10).setDescription("stop com.parekoy.android due to from pid 1234"));
        add(record(ApplicationExitInfo.REASON_PACKAGE_UPDATED, now - 40_000, 11));
        add(record(ApplicationExitInfo.REASON_USER_STOPPED, now - 30_000, 12));
        add(record(ApplicationExitInfo.REASON_EXIT_SELF, now - 20_000, 13));
        assertNull(CrashLog.checkLastExit(app));
        assertNull(CrashLog.pending(app));
    }

    @Test
    public void olderCrashesAreListedNotReportedAgain() {
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 90_000, 21)
                .setProcessStateSummary(summary(21, 170, "1.7", now - 100_000)));
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 30_000, 22)
                .setProcessStateSummary(summary(22, 180, "1.8", now - 40_000)));
        String text = CrashLog.read(CrashLog.checkLastExit(app));
        assertTrue(text, text.contains("Crashed in: Parekoy 1.8 (180)"));
        assertTrue(text, text.contains("Android also recorded these"));
        assertTrue(text, text.contains("in Parekoy 1.7 (170)"));
        CrashLog.clearPending(app);
        assertNull(CrashLog.checkLastExit(app));
    }

    @Test
    public void aMemoryErrorTheAppSurvivedIsSaidSo() {
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 30_000, 23).setDescription("recoverable_crash"));
        String text = CrashLog.read(CrashLog.checkLastExit(app));
        assertTrue(text, text.contains("Memory error (the app kept running)"));
        assertTrue(text, text.contains("did not close for it"));
    }

    @Test
    public void theLogIsFromTheRunThatCrashed() throws Exception {
        SessionLog.resetForTest();
        SessionLog.start(app, new SessionLog.Run(555, 180, "1.8", now - 500_000));
        SessionLog.add("10:00:00 App: line from the run that crashed");
        SessionLog.resetForTest();
        SessionLog.start(app, new SessionLog.Run(999, 180, "1.8", now - 100_000));   // started again later
        SessionLog.add("10:05:00 App: line from a later start");
        SessionLog.resetForTest();
        SessionLog.start(app, new SessionLog.Run(1001, 180, "1.8", now));            // this start
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 400_000, 555)
                .setProcessStateSummary(summary(555, 180, "1.8", now - 500_000)));
        String text = CrashLog.read(CrashLog.checkLastExit(app));
        assertTrue(text, text.contains("line from the run that crashed"));
        assertFalse(text, text.contains("line from a later start"));
        assertFalse("the run's own first line isn't shown", text.contains("#run "));
        SessionLog.resetForTest();
    }

    @Test
    public void theScreenOffersTheReportWithoutWaitingForIt() throws Exception {
        add(record(ApplicationExitInfo.REASON_CRASH_NATIVE, now - 30_000, 24));
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        Thread t = MainActivity.exitCheck;
        assertNotNull("checked in the background", t);
        t.join(10_000);
        ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS);
        AlertDialog d = c.get().crashDialog;
        assertNotNull(d);
        assertTrue(d.isShowing());
        assertNull("offered once", CrashLog.pending(app));
    }

    @Test
    public void theScreenDoesntWaitForTheYtDlpUpdateCheck() throws Exception {
        Field tools = BotManager.class.getDeclaredField("TOOLS");
        tools.setAccessible(true);
        final Object lock = tools.get(null);
        final java.util.concurrent.CountDownLatch held = new java.util.concurrent.CountDownLatch(1);
        Thread check = new Thread(() -> {
            synchronized (lock) {      // the update check, waiting on GitHub
                held.countDown();
                try { Thread.sleep(3000); } catch (InterruptedException ignored) { }
            }
        });
        check.start();
        held.await();
        long t0 = System.currentTimeMillis();
        BotManager m = BotManager.get(app);
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        long took = System.currentTimeMillis() - t0;
        assertNotNull(m);
        assertTrue("took " + took + " ms", took < 2500);
        assertFalse(c.get().isFinishing());
        check.join();
    }
}
