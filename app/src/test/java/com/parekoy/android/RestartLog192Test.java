package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.pm.PackageInfo;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivityManager;

import java.io.File;
import java.util.List;

/**
 * 1.9.2: the OPPO that closed Parekoy after about an hour. When the app starts again, the log says
 * why Android ended the last run, when, how long it had run and how many bots were playing; with
 * no record from Android (Android 10 and older, or the phone's own manager), the note kept once a
 * minute says when it was last seen alive. Lines that are already logged are not logged again.
 * Also: the log is written by a background thread, and loses no line.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RestartLog192Test {
    private Application app;
    private ShadowActivityManager am;
    private long now;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        // the app's own start-up check runs on its thread; let it finish before the test's notes
        for (Thread t : Thread.getAllStackTraces().keySet()) if (t.getName().equals("parekoy-exit-log")) t.join(10_000);
        app.getSharedPreferences("exitlog", Context.MODE_PRIVATE).edit().clear().commit();
        am = Shadows.shadowOf((ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE));
        now = System.currentTimeMillis();
        PackageInfo pi = Shadows.shadowOf(app.getPackageManager()).getInternalMutablePackageInfo(app.getPackageName());
        pi.firstInstallTime = now - 30L * 24 * 3600 * 1000;
    }

    private void note(int pid, long start, long last, int bots, long since) {
        app.getSharedPreferences("exitlog", Context.MODE_PRIVATE).edit().putInt("hb_pid", pid).putLong("hb_start", start)
                .putLong("hb_last", last).putInt("hb_bots", bots).putLong("hb_since", since).commit();
    }

    private List<String> lastEnds() {
        return ExitLog.lastEnds(app, ExitLog.Last.read(app.getSharedPreferences("exitlog", Context.MODE_PRIVATE)));
    }

    @Test
    public void androidsRecordIsLoggedWithHowLongItRan() {
        long start = now - 3_700_000, killed = now - 100_000;
        note(4321, start, killed - 20_000, 2, start + 60_000);
        am.addApplicationExitInfo(ShadowActivityManager.ApplicationExitInfoBuilder.newBuilder()
                .setProcessName(app.getPackageName()).setPid(4321).setReason(ApplicationExitInfo.REASON_SIGNALED)
                .setStatus(9).setTimestamp(killed).setImportance(125).setDescription("kill background").build());
        List<String> l = lastEnds();
        assertEquals(l.toString(), 2, l.size());
        String s = l.get(0);
        assertTrue(s, s.startsWith("Earlier, Parekoy was closed at "));
        assertTrue(s, s.contains(": stopped by a signal (killed), signal 9 (kill background). "));
        assertTrue(s, s.contains("It had been running for 1 h 0 min. Bots running: 2 (for 59 min 0 s). "));
        assertTrue(s, s.contains("Android had it as a foreground service (the bot's notification)"));
        assertTrue(l.get(1), l.get(1).startsWith("Phone: "));
        assertTrue(l.get(1), l.get(1).contains("battery use for Parekoy: "));
        // logged once
        assertTrue(lastEnds().isEmpty() || !lastEnds().get(0).startsWith("Earlier"));
    }

    @Test
    public void noRecordFromAndroidUsesTheNote() {
        long start = now - 4_000_000, last = now - 300_000;
        note(777, start, last, 1, start + 10_000);
        List<String> l = lastEnds();
        assertEquals(l.toString(), 2, l.size());
        assertTrue(l.get(0), l.get(0).startsWith("The last run of Parekoy ended without a record from Android."));
        assertTrue(l.get(0), l.get(0).contains("with 1 (for 1 h 1 min) running"));
    }

    @Test
    public void stoppedBotsOrThisRunSayNothing() {
        note(777, now - 4_000_000, now - 300_000, 0, 0);          // the user stopped the bots
        assertTrue(lastEnds().isEmpty());
        note(android.os.Process.myPid(), now - 4_000_000, now - 300_000, 1, now - 4_000_000);   // this run
        assertTrue(lastEnds().isEmpty());
    }

    @Test
    public void theNoteIsKeptWhileBotsRun() {
        ExitLog.botsChanged(app, 1);
        ExitLog.Last l = ExitLog.Last.read(app.getSharedPreferences("exitlog", Context.MODE_PRIVATE));
        assertEquals(android.os.Process.myPid(), l.pid);
        assertEquals(1, l.bots);
        assertTrue(l.since > 0 && l.last >= l.since);
        ExitLog.botsChanged(app, 0);
        l = ExitLog.Last.read(app.getSharedPreferences("exitlog", Context.MODE_PRIVATE));
        assertEquals(0, l.bots);
    }

    @Test
    public void theLogIsWrittenInTheBackgroundAndLosesNoLine() throws Exception {
        SessionLog.resetForTest();
        SessionLog.start(app, new SessionLog.Run(4242, 192, "1.9.2", now));
        int n = 20_000;
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) SessionLog.add("10:00:00 App: line " + i + " of a long log to fill the file a little");
        long perLineNs = (System.nanoTime() - t0) / n;
        System.out.println("SessionLog.add on the caller: " + perLineNs + " ns per line");
        assertTrue("per line " + perLineNs + " ns", perLineNs < 200_000);
        SessionLog.flush();
        List<String> got = SessionLog.linesOf(4242, now + 1, n + 10);
        String all = String.join("\n", got);
        assertTrue(all.length() + "", all.contains("line " + (n - 1) + " of a long log"));
        // in order, with the newest line last
        assertTrue(got.get(got.size() - 1), got.get(got.size() - 1).contains("line " + (n - 1) + " "));
        SessionLog.resetForTest();
    }
}
