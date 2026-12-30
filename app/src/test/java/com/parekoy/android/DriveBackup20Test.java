package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.app.AlertDialog;
import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowLooper;

/**
 * 2.20.5: the backup that lives in the user's own Google Drive, and the sign-in question on the
 * main screen.
 *
 * What matters here is that a backup is always recognisable, that a backup from a newer Parekoy is
 * refused instead of half-applied, that the Google backup carries no passwords, and that the app
 * still opens and works when nobody is signed in.
 */
@RunWith(RobolectricTestRunner.class)
public class DriveBackup20Test {

    static Context ctx() { return ApplicationProvider.getApplicationContext(); }

    @Test
    public void aBackupSaysWhatItIsAndWhoItBelongsTo() throws Exception {
        String text = DriveBackup.make(ctx(), "juan@gmail.com");
        JSONObject root = new JSONObject(text);
        assertEquals(1, root.optInt("parekoyDrive", 0));
        assertEquals("juan@gmail.com", root.optString("account"));
        assertTrue(root.optLong("created") > 0);

        JSONObject body = DriveBackup.unwrap(text);
        assertEquals(Backup.FORMAT, body.optString("format"));
        assertEquals(Backup.FORMAT_VERSION, body.optInt("formatVersion"));
        assertNotNull("the body must carry the same prefs the file export makes", body.optJSONObject("prefs"));
        assertEquals("juan@gmail.com", DriveBackup.account(text));
        assertTrue(DriveBackup.created(text) > 0);
    }

    @Test
    public void theGoogleBackupCarriesNoPasswordsOrKeys() throws Exception {
        String text = DriveBackup.make(ctx(), "juan@gmail.com");
        JSONObject body = DriveBackup.unwrap(text);
        assertNull("no password means no secrets block at all", body.optJSONObject("secrets"));
    }

    @Test
    public void aBackupFromANewerParekoyIsRefusedWithItsVersion() {
        try {
            DriveBackup.unwrap("{\"parekoyDrive\":2,\"account\":\"a@b.co\",\"body\":{\"format\":\"parekoy-backup\",\"formatVersion\":1,\"prefs\":{}}}");
            fail("a newer envelope must be refused");
        } catch (Backup.BackupException e) {
            String said = e.text(ctx());
            assertTrue(said, said.contains("2"));
        }
    }

    @Test
    public void aNewerBodyInsideAnOlderEnvelopeIsRefusedToo() {
        try {
            DriveBackup.unwrap("{\"parekoyDrive\":1,\"body\":{\"format\":\"parekoy-backup\",\"formatVersion\":99,\"appVersion\":\"9.9\",\"prefs\":{}}}");
            fail("a newer body must be refused");
        } catch (Backup.BackupException e) {
            String said = e.text(ctx());
            assertTrue(said, said.contains("9.9"));
        }
    }

    @Test
    public void rubbishIsRefusedRatherThanRestored() {
        for (String bad : new String[]{"", "not json at all", "{}", "{\"parekoyDrive\":1}",
                "{\"parekoyDrive\":1,\"body\":{\"format\":\"something else\"}}"}) {
            try {
                DriveBackup.unwrap(bad);
                fail("this should not have been accepted: " + bad);
            } catch (Backup.BackupException expected) {
                assertNotNull(expected.text(ctx()));
            }
        }
    }

    @Test
    public void aPhoneWithNoServersSaysThereIsNothingToReplace() {
        for (ServerProfile p : ServerStore.load(ctx())) ServerStore.delete(ctx(), p.id);
        assertFalse(DriveBackup.phoneHasData(ctx()));
    }

    @Test
    public void restoringABackupMadeHereGivesTheDataBack() throws Exception {
        for (ServerProfile old : ServerStore.load(ctx())) ServerStore.delete(ctx(), old.id);
        ServerProfile p = new ServerProfile();
        p.id = "s1";
        p.name = "My server";
        p.host = "example.com";
        ServerStore.put(ctx(), p);
        assertTrue(DriveBackup.phoneHasData(ctx()));

        String text = DriveBackup.make(ctx(), "juan@gmail.com");
        ServerStore.delete(ctx(), "s1");
        assertFalse(DriveBackup.phoneHasData(ctx()));

        Backup.Restored r = DriveBackup.restore(ctx(), text);
        assertNotNull(r);
        assertEquals(1, ServerStore.load(ctx()).size());
        assertEquals("My server", ServerStore.load(ctx()).get(0).name);
    }

    @Test
    public void aSignedOutLaunchPutsTheSignInScreenInFront() {
        SignInActivity.offlineBypass = false;
        GoogleSignIn.signOut(ctx());
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertTrue("the gate must go up when nobody is signed in", a.gateShown);
        android.content.Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("the sign-in screen must be opened", next);
        assertEquals(SignInActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void aSignedInLaunchIsNotGated() {
        SignInActivity.offlineBypass = false;
        GoogleSignIn.remember(ctx(), "juan@gmail.com", "Juan", "tok", System.currentTimeMillis() + 3600_000L);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertFalse("a signed-in phone goes straight in", a.gateShown);
        android.content.Intent next;
        while ((next = Shadows.shadowOf(a).getNextStartedActivity()) != null) {
            assertFalse("the sign-in screen must not be opened for a signed-in phone",
                    next.getComponent() != null && SignInActivity.class.getName().equals(next.getComponent().getClassName()));
        }
    }

    @Test
    public void theOfflineWayOutOnlyAppearsAfterAFailedSignInWithNoNetwork() {
        SignInActivity.offlineBypass = false;
        SignInActivity g = Robolectric.buildActivity(SignInActivity.class).setup().get();
        assertFalse("there must be no skip button before an attempt", g.offlineOffered());
        // with no network and a failed attempt, the way out appears
        Shadows.shadowOf((android.net.ConnectivityManager) g.getSystemService(Context.CONNECTIVITY_SERVICE))
                .setActiveNetworkInfo(null);
        g.status.setText("Google did not finish the sign-in.");
        g.offline.setVisibility(SignInActivity.online(g) ? android.view.View.GONE : android.view.View.VISIBLE);
        assertTrue("a phone with no internet must not be bricked", g.offlineOffered());
    }

    @Test
    public void theOfflineWayOutLetsThisRunThroughAndIsRemembered() {
        SignInActivity.offlineBypass = false;
        SignInActivity g = Robolectric.buildActivity(SignInActivity.class).setup().get();
        g.continueOffline();
        assertTrue("this run is let through", SignInActivity.offlineBypass);
        GoogleSignIn.signOut(ctx());
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertFalse("the gate must not go up again in the same run", a.gateShown);
        SignInActivity.offlineBypass = false;
    }
}
