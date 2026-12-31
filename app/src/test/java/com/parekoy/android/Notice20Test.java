package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

/**
 * 2.20.9: the notice the owner publishes.
 *
 * The rules that matter: one notice is shown once per phone and never twice, an empty answer shows
 * nothing at all, and a phone with no connection says nothing and waits for the next launch rather
 * than queueing an announcement.
 */
@RunWith(RobolectricTestRunner.class)
public class Notice20Test {

    static Context ctx() { return ApplicationProvider.getApplicationContext(); }

    static JSONObject notice(String id, String text) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("when", "2026-12-31T10:00:00.000Z");
        o.put("text", text);
        return o;
    }

    @Test
    public void aNoticeIsReadAndAnEmptyAnswerIsNotANotice() throws Exception {
        assertNotNull(Notice.parse("{\"id\":\"17\",\"text\":\"New version is out\"}"));
        assertNull("nothing published yet", Notice.parse(""));
        assertNull(Notice.parse("   "));
        assertNull("a notice with no text is not shown", Notice.parse("{\"id\":\"17\",\"text\":\"\"}"));
        assertNull("a notice with no id cannot be remembered", Notice.parse("{\"text\":\"hello\"}"));
        assertNull(Notice.parse("not json"));
        assertNull(Notice.parse(null));
    }

    @Test
    public void aNewNoticeIsShownOnceAndNeverAgain() throws Exception {
        Notice.markSeen(ctx(), "");
        JSONObject n = notice("1001", "Version 2.21 is out.");
        assertTrue(Notice.isNew(ctx(), n));

        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        Notice.show(a, n);
        ShadowLooper.idleMainLooper();
        android.app.AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("the notice must be on screen", d);
        assertEquals("1001", Notice.seenId(ctx()));

        assertFalse("the same notice must not come back", Notice.isNew(ctx(), n));
        assertTrue("a different notice is new again", Notice.isNew(ctx(), notice("1002", "Another one")));
    }

    @Test
    public void theNoticeCanBeDismissedAndDoesNotBlockTheApp() throws Exception {
        Notice.markSeen(ctx(), "");
        JSONObject n = notice("2002", "Short maintenance tonight.");
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        Notice.show(a, n);
        ShadowLooper.idleMainLooper();
        android.app.AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(d);
        android.widget.Button ok = d.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
        assertNotNull(ok);
        ok.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse("dismissing must not close the screen", a.isFinishing());
        assertEquals("2002", Notice.seenId(ctx()));
    }

    @Test
    public void anOfflineLaunchShowsNothingAndQueuesNothing() {
        Notice.markSeen(ctx(), "");
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        int before = ShadowAlertDialog.getShownDialogs().size();
        Notice.checkAndShow(a);          // no network here: the fetch fails and says nothing
        ShadowLooper.idleMainLooper();
        assertEquals("nothing may be shown when the notice cannot be read", before, ShadowAlertDialog.getShownDialogs().size());
        assertEquals("and nothing is remembered as seen", "", Notice.seenId(ctx()));
    }

    @Test
    public void theOwnerSendsANoticeAndIsToldItGoesToEveryone() {
        Context c = ApplicationProvider.getApplicationContext();
        GoogleSignIn.remember(c, c.getString(R.string.owner_email), "Walter", "tok",
                System.currentTimeMillis() + 3600_000L);
        CoDevStore.saveSecret(c, "abcd1234");
        CoDevActivity a = Robolectric.buildActivity(CoDevActivity.class).setup().get();
        ShadowLooper.idleMainLooper();

        a.sendNotice.performClick();
        assertEquals("Write the notice first.", a.status.getText().toString());

        a.noticeText.setText("Version 2.21 is out. Update from the releases page.");
        a.sendNotice.performClick();
        ShadowLooper.idleMainLooper();
        android.app.AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("a broadcast must be confirmed first", d);
        String shown = Shadows.shadowOf(d).getMessage() == null ? "" : Shadows.shadowOf(d).getMessage().toString();
        assertTrue(shown, shown.contains("every person who has Parekoy"));
        assertTrue("the exact words must be on the confirmation", shown.contains("Version 2.21 is out."));
    }
}
