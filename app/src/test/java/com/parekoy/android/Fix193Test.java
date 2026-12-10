package com.parekoy.android;

import static org.junit.Assert.*;

import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import androidx.test.core.app.ApplicationProvider;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivityManager;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Fix193Test {
    Application app;

    @Before public void setUp() {
        app = ApplicationProvider.getApplicationContext();
    }

    // ------------------------------------------------ the Android 15 crash after an in-app update

    /** Android casts the app's base context to ContextImpl before it makes a manifest receiver
     *  (ActivityThread.handleReceiver). 1.9.2 wrapped it in Lang.LangContext, and on Android 15 the
     *  update installer's result (AppUpdater$InstallResult) crashed the app. */
    @Test public void appBaseContextIsAndroidsOwn() {
        assertTrue(app instanceof ParekoyApp);
        Context base = app.getBaseContext();
        assertFalse(base.getClass().getName(), base instanceof Lang.LangContext);
        assertFalse(base.getClass().getName(), base.getClass().getName().startsWith("com.parekoy"));
        assertEquals("android.app.ContextImpl", base.getClass().getName());
    }

    /** Every receiver, service and provider of the app: what Android does before it makes them. */
    @Test public void everyManifestComponentCanBeMade() throws Exception {
        PackageManager pm = app.getPackageManager();
        android.content.pm.PackageInfo pi = pm.getPackageInfo(app.getPackageName(),
                PackageManager.GET_RECEIVERS | PackageManager.GET_SERVICES | PackageManager.GET_PROVIDERS);
        int n = 0;
        if (pi.receivers != null) for (ActivityInfo r : pi.receivers) {
            // handleReceiver: ContextImpl context = (ContextImpl) app.getBaseContext();
            Class<?> impl = Class.forName("android.app.ContextImpl");
            assertTrue(r.name, impl.isInstance(app.getBaseContext()));
            Object o = Class.forName(r.name).getDeclaredConstructor().newInstance();
            assertTrue(r.name, o instanceof BroadcastReceiver);
            n++;
        }
        assertTrue("the updater's InstallResult receiver is in the manifest", n >= 1);
    }

    @Test public void installResultBroadcastIsDelivered() throws Exception {
        Class<?> c = Class.forName("com.parekoy.android.AppUpdater$InstallResult");
        BroadcastReceiver r = (BroadcastReceiver) c.getDeclaredConstructor().newInstance();
        Intent i = new Intent(app, c);
        i.putExtra("android.content.pm.extra.STATUS", 0);
        r.onReceive(app, i);   // must not throw
    }

    /** The language still applies to the app's own text, without the wrapper. */
    @Test public void appResourcesStillGoThroughTheLanguageFile() {
        assertTrue(app.getResources().getClass().getName(), app.getResources() instanceof Lang.LangResources);
        assertEquals(app.getString(R.string.ok), app.getResources().getString(R.string.ok));
    }

    // ------------------------------------------------ "Bots running: not known"

    private void prefs(String runs, int pid, long start, long last, int bots, long since) {
        app.getSharedPreferences("exitlog", Context.MODE_PRIVATE).edit().clear()
                .putInt("hb_pid", pid).putLong("hb_start", start).putLong("hb_last", last)
                .putInt("hb_bots", bots).putLong("hb_since", since).putString("hb_runs", runs).commit();
    }

    private void killed(int pid, long when) {
        ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        Shadows.shadowOf(am).addApplicationExitInfo(ShadowActivityManager.ApplicationExitInfoBuilder.newBuilder()
                .setProcessName(app.getPackageName()).setPid(pid).setReason(ApplicationExitInfo.REASON_LOW_MEMORY)
                .setTimestamp(when).setImportance(125).setDescription("lmk").build());
    }

    private List<String> lastEnds() {
        return ExitLog.lastEnds(app, ExitLog.Last.read(app.getSharedPreferences("exitlog", Context.MODE_PRIVATE)));
    }

    /** Two runs closed since the app last opened (as on the TECNO): 1.9.2 kept only the newest note,
     *  so the older one said "Bots running: not known". */
    @Test @Config(sdk = 34) public void everyClosedRunHasItsBotCount() {
        long now = System.currentTimeMillis();
        long s1 = now - 7_200_000, k1 = now - 3_600_000, s2 = now - 3_500_000, k2 = now - 60_000;
        String runs = "111:" + s1 + ":" + (k1 - 30_000) + ":3:" + (s1 + 60_000)
                + ";222:" + s2 + ":" + (k2 - 30_000) + ":6:" + (s2 + 10_000);
        prefs(runs, 222, s2, k2 - 30_000, 6, s2 + 10_000);
        killed(111, k1);
        killed(222, k2);
        List<String> l = lastEnds();
        String all = l.toString();
        assertFalse(all, all.contains("Bots running: not known"));
        assertTrue(all, all.contains("Bots running: 3 ("));
        assertTrue(all, all.contains("Bots running: 6 ("));
    }

    /** A note from 1.9.2 (no list yet) is still read after the update. */
    @Test public void noteFrom192IsStillRead() {
        long now = System.currentTimeMillis();
        long s = now - 800_000, k = now - 30_000;
        prefs("", 333, s, k - 20_000, 6, s + 1_000);
        killed(333, k);
        String all = lastEnds().toString();
        assertTrue(all, all.contains("Bots running: 6 ("));
    }

    /** The heartbeat keeps the earlier runs' notes beside this one. */
    @Test public void heartbeatKeepsEarlierRuns() {
        long now = System.currentTimeMillis();
        prefs("444:" + (now - 900_000) + ":" + (now - 600_000) + ":2:" + (now - 890_000), 444, now - 900_000,
                now - 600_000, 2, now - 890_000);
        ExitLog.botsChanged(app, 4);
        ExitLog.Last l = ExitLog.Last.read(app.getSharedPreferences("exitlog", Context.MODE_PRIVATE));
        assertTrue(l.runs.size() >= 2);
        assertNotNull(l.of(444, now));
        assertEquals(2, l.of(444, now).bots);
        assertEquals(4, l.of(android.os.Process.myPid(), Long.MAX_VALUE).bots);
        ExitLog.botsChanged(app, 0);
    }

    // ------------------------------------------------ low-RAM phones

    static long gib(double g) { return (long) (g * 1024 * 1024 * 1024); }

    @Test public void ramIsRoundedToTheBoxSize() {
        assertEquals(4f, LowRam.boxSize(gib(3.6)), 0);
        assertEquals(4f, LowRam.boxSize(gib(3.75)), 0);
        assertEquals(3f, LowRam.boxSize(gib(2.7)), 0);
        assertEquals(2f, LowRam.boxSize(gib(1.8)), 0);
        assertEquals(6f, LowRam.boxSize(gib(5.5)), 0);
        assertEquals(8f, LowRam.boxSize(gib(7.4)), 0);
        assertEquals(12f, LowRam.boxSize(gib(11.2)), 0);
        assertEquals(0f, LowRam.boxSize(0), 0);
        assertEquals("3", LowRam.gbText(3f));
        assertEquals("1.5", LowRam.gbText(1.5f));
    }

    @Test public void onlyLowRamPhonesUseLess() {
        assertTrue(LowRam.decideLean(true, 4f));    // Android Go, any size
        assertTrue(LowRam.decideLean(false, 2f));
        assertTrue(LowRam.decideLean(false, 3f));
        assertFalse(LowRam.decideLean(false, 4f));
        assertFalse(LowRam.decideLean(false, 8f));
        assertFalse(LowRam.decideLean(false, 0f));  // not known: as before
    }

    @Test public void suggestedBots() {
        assertEquals(3, LowRam.suggestedBots(2f, true));
        assertEquals(5, LowRam.suggestedBots(3f, true));
        assertEquals(6, LowRam.suggestedBots(4f, true));
        assertEquals(4, LowRam.suggestedBots(4f, false));
    }

    @Test public void ramNoteIsTranslatable() {
        String s = app.getString(R.string.ram_note, "3", 5);
        assertTrue(s, s.startsWith("You have a 3 GB RAM phone."));
        assertTrue(s, s.contains("5 bots"));
    }
}
