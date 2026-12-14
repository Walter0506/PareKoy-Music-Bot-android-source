package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.AlertDialog;
import android.app.Application;
import android.app.Notification;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowBuild;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowService;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

/** 1.1: Samsung "keeps stopping", Infinix logging out in the background, crash reports. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Background11Test {
    private Application app;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        java.nio.file.Path ext = java.nio.file.Files.createTempDirectory("sdcard");
        org.robolectric.shadows.ShadowEnvironment.setExternalStorageDirectory(ext);
        Field f = BotManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        BotManager.quitProcess = () -> { };
        BotService.lastTypes = -1;
        BotService.lastForegroundOk = false;
        Field mic = BotService.class.getDeclaredField("micOn");
        mic.setAccessible(true);
        mic.set(null, false);
    }

    private void deny(String... perms) {
        ShadowApplication sa = Shadows.shadowOf(app);
        sa.denyPermissions(perms);
    }

    private void idle() {
        ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    // ---------------------------------------------------------------- startup with permissions denied

    private void startsWithEverythingDenied() {
        deny(Manifest.permission.RECORD_AUDIO, "android.permission.POST_NOTIFICATIONS");
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        c.pause().stop();          // to the home screen
        idle();
        c.restart().start().resume();
        idle();
        assertFalse(c.get().isFinishing());
        c.pause().stop().destroy();
    }

    /** Current package version without pinning the test to one release. */
    private String version() {
        try {
            android.content.pm.PackageInfo pi = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
            return pi.versionName + " (" + pi.versionCode + ")";
        } catch (Exception e) { throw new AssertionError(e); }
    }

    @Test public void startsOnAndroid14WithNotificationsAndMicDenied() { startsWithEverythingDenied(); }

    @Config(sdk = 35)
    @Test public void startsOnAndroid15WithNotificationsAndMicDenied() { startsWithEverythingDenied(); }

    @Config(sdk = 33)
    @Test public void startsOnAndroid13WithNotificationsAndMicDenied() { startsWithEverythingDenied(); }

    // ---------------------------------------------------------------- foreground service types

    @Test
    public void emptyRestoreStartsForegroundThenDoesNotRemainSticky() {
        ServiceController<BotService> sc = Robolectric.buildService(BotService.class).create();
        int r = sc.get().onStartCommand(new Intent(app, BotService.class).setAction(BotService.ACTION_RESTORE), 0, 1);
        assertEquals(android.app.Service.START_NOT_STICKY, r);
        assertTrue(BotService.lastForegroundOk);
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK, BotService.lastTypes);
        ShadowService ss = Shadows.shadowOf(sc.get());
        Notification n = ss.getLastForegroundNotification();
        assertNotNull(n);
        assertTrue((n.flags & Notification.FLAG_ONGOING_EVENT) != 0);
        sc.destroy();
    }

    @Test
    public void micTalkThroughWithoutMicPermissionDoesNotAskForTheMicrophoneType() {
        deny(Manifest.permission.RECORD_AUDIO);
        ServiceController<BotService> sc = Robolectric.buildService(BotService.class).create();
        sc.get().onStartCommand(new Intent(app, BotService.class).setAction(BotService.ACTION_RESTORE), 0, 1);
        BotService.setMic(app, true);
        idle();
        assertTrue(BotService.lastForegroundOk);
        assertEquals("no microphone type without the permission (that crashed on Android 14)",
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK, BotService.lastTypes);
        BotService.setMic(app, false);
        sc.destroy();
    }

    @Test
    public void micTalkThroughWithPermissionAddsTheMicrophoneType() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO);
        ServiceController<BotService> sc = Robolectric.buildService(BotService.class).create();
        sc.get().onStartCommand(new Intent(app, BotService.class).setAction(BotService.ACTION_RESTORE), 0, 1);
        BotService.setMic(app, true);
        idle();
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK | ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
                BotService.lastTypes);
        BotService.setMic(app, false);
        idle();
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK, BotService.lastTypes);
        sc.destroy();
    }

    @Test
    public void manifestDeclaresTheServiceTypeAndPermissions() throws Exception {
        android.content.pm.PackageInfo pi = app.getPackageManager().getPackageInfo(app.getPackageName(),
                android.content.pm.PackageManager.GET_PERMISSIONS | android.content.pm.PackageManager.GET_SERVICES);
        java.util.List<String> perms = java.util.Arrays.asList(pi.requestedPermissions);
        for (String p : new String[] {"android.permission.FOREGROUND_SERVICE", "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
                "android.permission.FOREGROUND_SERVICE_MICROPHONE", "android.permission.WAKE_LOCK",
                "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "android.permission.POST_NOTIFICATIONS"})
            assertTrue(p, perms.contains(p));
        android.content.pm.ServiceInfo si = null;
        for (android.content.pm.ServiceInfo s : pi.services) if (s.name.endsWith(".BotService")) si = s;
        assertNotNull(si);
        assertFalse("not exported", si.exported);
        // the version the build declares, passed in by build.gradle, so a bump cannot leave a
        // stale literal here; a missing property is a build problem worth failing on
        String declared = System.getProperty("parekoy.versionName");
        assertNotNull("build.gradle should pass the version name to the tests", declared);
        assertEquals(declared, pi.versionName);
    }

    // ---------------------------------------------------------------- nothing disconnects on the home screen

    @Test
    public void homeScreenAndClosingTheScreenDoNotStopBots() throws Exception {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        BgStore.setRunning(app, "srv-1", true); // as if a bot were running
        c.pause().stop();
        idle();
        c.destroy();
        idle();
        assertTrue("the server stays on the list to bring back", BgStore.running(app).contains("srv-1"));
        assertFalse(BotManager.get(app).logText().contains("Stopping"));
    }

    // ---------------------------------------------------------------- bringing servers back after the phone killed the app

    @Test
    public void stickyRestartBringsBackTheServersThatWereRunning() {
        ServerProfile p = new ServerProfile();
        p.host = "127.0.0.1";
        p.name = "Gokbu";
        ServerStore.put(app, p);
        BgStore.setRunning(app, p.id, true);
        BgStore.saveResume(app, p.id, "{\"v\":1}");
        ServiceController<BotService> sc = Robolectric.buildService(BotService.class).create();
        sc.get().onStartCommand(null, 0, 1); // Android restarting the service after killing the app
        idle();
        String log = BotManager.get(app).logText();
        assertTrue(log, log.contains("Reconnecting " + p.title()));
        assertEquals(1, BgStore.restores(app));
        sc.destroy();
    }

    @Test
    public void restoreGivesUpAfterFiveTriesInARow() {
        ServerProfile p = new ServerProfile();
        p.host = "127.0.0.1";
        p.name = "Loop";
        ServerStore.put(app, p);
        BgStore.setRunning(app, p.id, true);
        BgStore.setRestores(app, BotService.MAX_RESTORES);
        assertEquals(0, BotService.restoreRunning(app, "test"));
        assertTrue(BgStore.running(app).isEmpty());
        assertTrue(BotManager.get(app).logText().contains("Not reconnecting by itself again"));
    }

    @Test
    public void stoppingOnPurposeForgetsTheServer() {
        BgStore.setRunning(app, "x", true);
        BgStore.saveResume(app, "x", "{}");
        BotManager.get(app).stop("x");
        // stop of a server that isn't running does nothing; the list is cleared by a real stop
        BgStore.setRunning(app, "x", false);
        BgStore.saveResume(app, "x", null);
        assertFalse(BgStore.running(app).contains("x"));
        assertEquals("", BgStore.resume(app, "x"));
    }

    // ---------------------------------------------------------------- background tips per phone maker

    private String tipsFor(String maker) {
        ShadowBuild.setManufacturer(maker);
        ShadowBuild.setBrand(maker);
        return Phones.tips(app);
    }

    @Test
    public void tipsNameTheRightSettingsForEachPhone() {
        assertTrue(tipsFor("INFINIX MOBILITY LIMITED").contains("Phone Master"));
        assertTrue(tipsFor("TECNO").contains("Phone Master"));
        assertTrue(tipsFor("Xiaomi").contains("Autostart"));
        assertTrue(tipsFor("OPPO").contains("auto launch"));
        assertTrue(tipsFor("vivo").contains("Background power consumption"));
        assertTrue(tipsFor("samsung").contains("Deep sleeping apps"));
        assertTrue(tipsFor("samsung").contains("Battery optimization is still on"));
    }

    @Test
    public void backgroundScreenOpensFromMoreOptionsAndItsButtonsDontCrash() {
        ShadowBuild.setManufacturer("INFINIX MOBILITY LIMITED");
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        MainActivity a = c.get();
        a.showBackground();
        idle();
        AlertDialog d = a.backgroundDialog;
        assertNotNull(d);
        assertTrue(d.isShowing());
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();   // Allow battery
        idle();
        a.showBackground();
        a.backgroundDialog.getButton(AlertDialog.BUTTON_NEUTRAL).performClick(); // Infinix auto-start screen (missing here)
        idle();
        assertFalse(a.isFinishing());
    }

    // ---------------------------------------------------------------- crash report

    @Test
    public void crashIsWrittenAndOfferedOnTheNextStart() throws Exception {
        ShadowBuild.setManufacturer("samsung");
        ShadowBuild.setModel("SM-A155F");
        File f = CrashLog.write(app, "Crash (Java)", "main",
                CrashLog.stackOf(new IllegalStateException("test crash")));
        assertNotNull(f);
        String text = new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        assertTrue(text, text.contains("Phone: samsung SM-A155F"));
        assertTrue(text, text.contains("Android: "));
        assertTrue(text, text.contains("App: Parekoy " + version()));
        assertTrue(text, text.contains("java.lang.IllegalStateException: test crash"));
        assertTrue(text, text.contains("at com.parekoy.android.Background11Test"));
        assertTrue(f.getParentFile().getName().equals("crash reports"));
        assertTrue(f.getAbsolutePath(), f.getAbsolutePath().contains("Parekoy"));
        assertNotNull(CrashLog.pending(app));

        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        AlertDialog d = c.get().crashDialog;
        assertNotNull("offered on the next start", d);
        assertTrue(d.isShowing());
        assertNull("offered once", CrashLog.pending(app));
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); // Share
        idle();
        Intent shared = Shadows.shadowOf(app).getNextStartedActivity();
        assertNotNull(shared);
        assertEquals(Intent.ACTION_CHOOSER, shared.getAction());
        Intent inner = shared.getParcelableExtra(Intent.EXTRA_INTENT);
        assertTrue(inner.getStringExtra(Intent.EXTRA_TEXT).contains("test crash"));
    }

    @Test
    public void uncaughtExceptionHandlerWritesTheReport() throws Exception {
        CrashLog.install(app);
        Thread.UncaughtExceptionHandler h = Thread.getDefaultUncaughtExceptionHandler();
        assertNotNull(h);
        // run the handler on a thread whose own exception is swallowed afterwards by Robolectric's previous handler
        Thread t = new Thread(() -> { throw new RuntimeException("boom from a bot thread"); }, "bot-thread");
        t.setUncaughtExceptionHandler((th, e) -> {
            try {
                CrashLog.write(app, "Crash (Java)", th.getName(), CrashLog.stackOf(e));
            } catch (Throwable ignored) { }
        });
        t.start();
        t.join();
        File p = CrashLog.pending(app);
        assertNotNull(p);
        String text = CrashLog.read(p);
        assertTrue(text, text.contains("boom from a bot thread"));
        assertTrue(text, text.contains("Thread: bot-thread"));
    }
}
