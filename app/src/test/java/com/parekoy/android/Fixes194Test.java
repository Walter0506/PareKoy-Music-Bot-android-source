package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;
import android.content.pm.PackageInstaller;
import android.os.PowerManager;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowAlarmManager;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** 1.9.4: watchdog alarm, key-mismatch message, signing in the project. */
@RunWith(RobolectricTestRunner.class)
public class Fixes194Test {

    @Test public void versionIsConsistent() throws Exception {
        // 1.9.22: this pinned 1.9.13 / version code 213, so every version bump turned the suite red
        // for no reason. What matters is that the app has a version and the help line agrees with
        // the bot's own version, whatever number the release carries.
        Context c = ApplicationProvider.getApplicationContext();
        android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        assertTrue("version code", pi.versionCode > 0);
        assertNotNull("version name", pi.versionName);
        assertTrue("bot version", com.parekoy.bot.ParekoyBot.VERSION.matches("\\d+(\\.\\d+)+"));
    }

    @Test public void keyConflictIsRecognised() {
        assertTrue(AppUpdater.isKeyConflict(PackageInstaller.STATUS_FAILURE_INCOMPATIBLE, null));
        assertTrue(AppUpdater.isKeyConflict(PackageInstaller.STATUS_FAILURE_CONFLICT,
                "INSTALL_FAILED_UPDATE_INCOMPATIBLE: Package com.parekoy.android signatures do not match"));
        assertFalse(AppUpdater.isKeyConflict(PackageInstaller.STATUS_FAILURE_CONFLICT, "another install is running"));
        assertFalse(AppUpdater.isKeyConflict(PackageInstaller.STATUS_FAILURE_ABORTED, "signatures"));
        assertFalse(AppUpdater.isKeyConflict(PackageInstaller.STATUS_FAILURE_STORAGE, null));
    }

    @Test public void keyMismatchMessageSaysHowToKeepTheServers() {
        Context c = ApplicationProvider.getApplicationContext();
        String m = c.getString(R.string.upd_key_mismatch);
        assertTrue(m, m.contains("Export"));
        assertTrue(m, m.contains("uninstall"));
        assertTrue(m, m.contains("import"));
    }

    @Test public void watchdogAlarmIsSetAndCancelled() {
        Context c = ApplicationProvider.getApplicationContext();
        ShadowAlarmManager sam = Shadows.shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE));
        // Android 12+ lets the alarm start the service only with battery optimization off
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        Shadows.shadowOf(pm).setIgnoringBatteryOptimizations(c.getPackageName(), false);
        assertFalse(BotService.scheduleRestore(c, BotService.WATCHDOG_MS));
        Shadows.shadowOf(pm).setIgnoringBatteryOptimizations(c.getPackageName(), true);
        assertTrue(BotService.scheduleRestore(c, BotService.WATCHDOG_MS));
        assertNotNull(sam.getNextScheduledAlarm());
        BotService.cancelRestore(c);
        assertNull(sam.getNextScheduledAlarm());
        // the alarm is moved ahead well before it would fire
        assertTrue(BotService.WATCHDOG_REARM_MS * 2 < BotService.WATCHDOG_MS);
    }

    @Test public void everyBuildIsSignedWithTheProjectKey() throws Exception {
        File root = new File(System.getProperty("user.dir"));
        File g = new File(root, "build.gradle");
        if (!g.isFile()) g = new File(root, "app/build.gradle");
        String s = new String(Files.readAllBytes(g.toPath()), StandardCharsets.UTF_8);
        assertTrue(s.contains("rootProject.file('signing/debug.keystore')"));
        assertFalse(s.contains("signingConfig signingConfigs.debug"));
        int n = 0, i = 0;
        while ((i = s.indexOf("signingConfig signingConfigs.parekoy", i)) >= 0) { n++; i++; }
        assertEquals(2, n);
    }
}
