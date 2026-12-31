package com.parekoy.android;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

/**
 * 2.20.11: the backup that happens by itself.
 *
 * What has to hold: nothing runs while signed out or before Google has been asked for the Drive
 * scope, a change makes it wait rather than run on the spot, five minutes is the most often it goes
 * by itself, leaving the app goes at once, and a finished backup clears the waiting line until the
 * next change.
 */
@RunWith(RobolectricTestRunner.class)
public class AutoBackup20Test {

    static Context ctx() { return ApplicationProvider.getApplicationContext(); }

    @Before public void setUp() {
        AutoBackup.prefs(ctx()).edit().clear().commit();
        GoogleSignIn.signOut(ctx());
        GoogleSignIn.remember(ctx(), "walter@example.com", "Walter");
        ctx().getSharedPreferences("parekoy", Context.MODE_PRIVATE).edit().clear().commit();
    }

    static void change(String key, String value) {
        ctx().getSharedPreferences("parekoy", Context.MODE_PRIVATE).edit().putString(key, value).commit();
    }

    @Test public void nothingRunsWhileSignedOut() {
        GoogleSignIn.signOut(ctx());
        AutoBackup.granted(ctx(), true);
        change("note", "something new");
        assertFalse(AutoBackup.shouldBackUp(ctx(), 1_000_000L, true));
        assertFalse("and nothing is waiting for a backup either", AutoBackup.waiting(ctx()));
    }

    @Test public void nothingRunsBeforeGoogleIsAsked() {
        change("note", "something new");
        assertFalse("no Drive grant yet", AutoBackup.shouldBackUp(ctx(), 1_000_000L, true));
    }

    @Test public void oneBackupEveryFiveMinutesHoweverMuchChanges() {
        AutoBackup.granted(ctx(), true);
        long now = 10_000_000L;
        change("note", "first");
        assertTrue("the first change is due", AutoBackup.shouldBackUp(ctx(), now, false));
        AutoBackup.tried(ctx(), now);                   // the backup that change started
        change("note", "second");
        assertFalse("not a minute later", AutoBackup.shouldBackUp(ctx(), now + 60_000L, false));
        assertTrue("five minutes later", AutoBackup.shouldBackUp(ctx(), now + AutoBackup.EVERY_MS, false));
        assertTrue("leaving the app goes at once", AutoBackup.shouldBackUp(ctx(), now + 60_000L, true));
    }

    @Test public void aFinishedBackupClearsTheWaitingLine() {
        AutoBackup.granted(ctx(), true);
        change("note", "something new");
        assertTrue("a change is waiting", AutoBackup.waiting(ctx()));
        AutoBackup.done(ctx(), System.currentTimeMillis());
        assertFalse("nothing left to back up", AutoBackup.waiting(ctx()));
        assertTrue("the time is kept", AutoBackup.lastBackup(ctx()) > 0);
        assertFalse("and nothing runs again for nothing",
                AutoBackup.shouldBackUp(ctx(), System.currentTimeMillis() + 60_000L, true));
        change("note", "and one more");
        assertTrue("the next change waits again", AutoBackup.waiting(ctx()));
    }

    @Test public void theScreenSaysWhatIsHappening() {
        AutoBackup.granted(ctx(), true);
        BackupActivity a = Robolectric.buildActivity(BackupActivity.class).setup().get();
        change("note", "something new");
        a.refresh();
        assertTrue("a change is announced", a.autoText().contains("Waiting to back up"));
        AutoBackup.done(ctx(), System.currentTimeMillis());
        a.refresh();
        assertFalse("nothing waiting", a.autoText().contains("Waiting to back up"));
        assertTrue("it says when it last ran", a.autoText().startsWith("Last backed up"));
        AutoBackup.granted(ctx(), false);
        a.refresh();
        assertTrue("and what it still needs", a.autoText().contains("allow"));
    }
}
