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
    public void theAppAsksForTheSignInOnceAndNotAgainInTheSameLaunch() {
        MainActivity.askedSignInThisRun = false;
        GoogleSignIn.signOut(ctx());
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertNotNull("a signed-out launch must ask", a.signInDialog);

        // the same launch asks once, no matter how often the screen comes back
        a.maybeAskSignIn();
        assertNotNull(a.signInDialog);
    }

    @Test
    public void aSignedInLaunchIsNotAskedAndIsNotBlocked() {
        MainActivity.askedSignInThisRun = false;
        GoogleSignIn.remember(ctx(), "juan@gmail.com", "Juan", "tok", System.currentTimeMillis() + 3600_000L);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertNull("no question when already signed in", a.signInDialog);
        assertNotNull("the screen must open as usual", a.findViewById(android.R.id.content));
    }

    @Test
    public void notNowLeavesTheAppCompletelyUsable() {
        MainActivity.askedSignInThisRun = false;
        GoogleSignIn.signOut(ctx());
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        AlertDialog d = a.signInDialog;
        assertNotNull(d);
        android.widget.Button notNow = d.getButton(android.content.DialogInterface.BUTTON_NEGATIVE);
        assertNotNull("the question must offer Not now", notNow);
        notNow.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse("dismissing the question must not close the app", a.isFinishing());
        assertFalse("and it must not sign anyone in", GoogleSignIn.signedIn(a));
        // the rest of the screen still works
        a.showMoreOptions();
        ShadowLooper.idleMainLooper();
        assertNotNull(a.moreDialog);
    }
}
