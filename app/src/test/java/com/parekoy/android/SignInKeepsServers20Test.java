package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;

/**
 * 2.20.14: a server list added before the Google sign-in has to survive the sign-in.
 *
 * A user on 2.20.13 reported that his servers disappeared after he signed in. This walks the real
 * first-run path - the gate, the sign-in, the Drive grant, the main screen - over servers that are
 * already saved, and checks that they are still there afterwards, in the settings and on the screen.
 */
@RunWith(RobolectricTestRunner.class)
public class SignInKeepsServers20Test {

    static Context ctx() { return ApplicationProvider.getApplicationContext(); }

    static void addServers(int n) {
        for (int i = 0; i < n; i++) {
            ServerProfile p = new ServerProfile();
            p.name = "server " + (i + 1);
            p.host = "s" + (i + 1) + ".example.net";
            p.tcpPort = 1666 + i;
            p.udpPort = 1666 + i;
            p.nickname = "Parekoy";
            p.channel = "/Music/";
            p.volume = 40 + i;
            ServerStore.put(ctx(), p);
        }
    }

    @Before public void setUp() {
        ctx().getSharedPreferences("parekoy", Context.MODE_PRIVATE).edit().clear().commit();
        ctx().getSharedPreferences(GoogleSignIn.PREFS, Context.MODE_PRIVATE).edit().clear().commit();
        ctx().getSharedPreferences(AutoBackup.PREFS, Context.MODE_PRIVATE).edit().clear().commit();
        GoogleSignIn.signOut(ctx());
        SignInActivity.offlineBypass = false;
    }

    @Test public void serversAddedBeforeSignInAreStillThereAfterwards() {
        addServers(3);
        assertEquals("three servers saved", 3, ServerStore.load(ctx()).size());

        // he opens the app and gets the gate
        SignInActivity gate = Robolectric.buildActivity(SignInActivity.class).setup().get();
        ShadowLooper.idleMainLooper();

        // he signs in: what the Google sheet hands back
        GoogleSignIn.remember(ctx(), "johnaaronmathewblanza2@gmail.com", "John Aaron");
        assertTrue(GoogleSignIn.signedIn(ctx()));

        // the gate's own continuation - the Drive grant, then on into the app
        gate.askDrive();
        ShadowLooper.idleMainLooper();

        // and the main screen, which is where he would see the list
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();

        List<ServerProfile> after = ServerStore.load(ctx());
        assertEquals("the servers are still in the settings", 3, after.size());
        assertEquals("server 1", after.get(0).name);
        assertEquals("/Music/", after.get(0).channel);
        assertEquals(42, after.get(2).volume);
        assertEquals("and on the screen", 3, main.rowCount());
    }

    @Test public void aLostListIsGotBackFromTheSecondCopy() {
        addServers(3);
        // what a lost settings file looks like: the main list gone, the copy still there
        ctx().getSharedPreferences("parekoy", Context.MODE_PRIVATE).edit()
                .remove("servers").commit();
        assertEquals("the copy is used", 3, ServerStore.load(ctx()).size());
        assertEquals("and the main list is put back", 3, ServerStore.load(ctx()).size());
        assertTrue("and the main list is put back", ctx().getSharedPreferences("parekoy", Context.MODE_PRIVATE)
                .getString("servers", "").contains("server 1"));
    }

    @Test public void deletingEveryServerStaysDeleted() {
        addServers(2);
        for (ServerProfile p : ServerStore.load(ctx())) ServerStore.delete(ctx(), p.id);
        assertEquals("the owner emptied the list on purpose", 0, ServerStore.load(ctx()).size());
        assertEquals("and it does not come back", 0, ServerStore.load(ctx()).size());
    }

    @Test public void anEmptyBackupNeverReplacesTheServers() {
        addServers(3);
        String empty = "{\"parekoyDrive\":2,\"account\":\"johnaaronmathewblanza2@gmail.com\","
                + "\"created\":1,\"full\":true,\"body\":{\"format\":\"parekoy-backup\","
                + "\"formatVersion\":1,\"prefs\":{\"parekoy\":{}}}}";
        boolean refused = false;
        try {
            DriveBackup.restore(ctx(), empty);
        } catch (Backup.BackupException e) {
            refused = true;
            assertEquals("it says why, plainly", R.string.drive_restore_empty, e.res);
        }
        assertTrue("a backup with no servers is refused", refused);
        assertEquals("and the servers are still here", 3, ServerStore.load(ctx()).size());
    }

    @Test public void aSecondLaunchAfterSignInKeepsThemToo() {
        addServers(2);
        GoogleSignIn.remember(ctx(), "johnaaronmathewblanza2@gmail.com", "John Aaron");
        AutoBackup.granted(ctx(), true);
        MainActivity first = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertEquals(2, first.rowCount());

        // a later launch, with the notice check and the update check running as they do
        MainActivity second = Robolectric.buildActivity(MainActivity.class).setup().get();
        second.onResume();
        ShadowLooper.idleMainLooper();
        assertEquals("still two after a second launch", 2, ServerStore.load(ctx()).size());
        assertEquals(2, second.rowCount());
    }
}
