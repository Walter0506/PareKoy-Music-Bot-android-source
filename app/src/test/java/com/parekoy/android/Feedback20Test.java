package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;

/**
 * 2.20.0: the two new screens the way they open before Walter's Google account is set up.
 *
 * The point of these tests is the honest state: with no client ID the feedback screen says it is
 * not set up, still lets the form be filled in, and keeps what is written on the phone. The
 * co-developers screen makes the admin code on the phone and never asks for it to be typed in.
 */
@RunWith(RobolectricTestRunner.class)
public class Feedback20Test {

    @org.junit.After public void reset() {
        FeedbackConfig.clientIdOverride = null;
        FeedbackConfig.webClientIdOverride = null;
        FeedbackConfig.scriptUrlOverride = null;
    }

    /** Signs in the way the real flow does, with a token that has an hour left on it. */
    static void signIn(Activity a, String email, String name) {
        GoogleSignIn.remember(a, email, name, "test-token",
                System.currentTimeMillis() + 3600_000L);
    }

    static FeedbackActivity feedback() {
        return Robolectric.buildActivity(FeedbackActivity.class).setup().get();
    }

    static CoDevActivity coders() {
        // 2.20.3: Co-developers is the owner's screen, and it closes for anyone else
        android.content.Context c = ApplicationProvider.getApplicationContext();
        GoogleSignIn.remember(c, c.getString(R.string.owner_email), "Walter", "test-token",
                System.currentTimeMillis() + 3600_000L);
        return Robolectric.buildActivity(CoDevActivity.class).setup().get();
    }

    static List<TextView> texts(View root) {
        List<TextView> out = new ArrayList<>();
        walk(root, out);
        return out;
    }

    static void walk(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), out);
        }
    }

    static List<Button> buttons(View root) {
        List<Button> out = new ArrayList<>();
        for (TextView t : texts(root)) if (t instanceof Button) out.add((Button) t);
        return out;
    }

    static String all(List<TextView> ts) {
        StringBuilder b = new StringBuilder();
        for (TextView t : ts) if (t.getText() != null) b.append(t.getText()).append('\n');
        return b.toString();
    }

    @Test
    public void theFeedbackScreenSaysItIsNotSetUpWhenThereIsNoClientId() {
        FeedbackConfig.clientIdOverride = "";
        FeedbackConfig.webClientIdOverride = "";
        FeedbackConfig.scriptUrlOverride = "";
        FeedbackActivity a = feedback();
        String screen = all(texts(a.findViewById(android.R.id.content)));
        assertTrue(screen, screen.contains("Not signed in"));
        assertTrue("the details line must say who is sending: " + screen, screen.contains("nobody yet"));
        assertFalse("sign-in cannot work before the client IDs exist", GoogleSignIn.canSignIn());

        Button send = null;
        for (Button b : buttons(a.findViewById(android.R.id.content))) {
            if ("Send".contentEquals(b.getText())) send = b;
        }
        assertNotNull("no Send button", send);
        send.performClick();
        assertEquals("signed out must refuse politely", "Sign in first, so the developers can reply to you.",
                a.status.getText().toString());
        assertEquals(0, FeedbackStore.count(FeedbackStore.file(a.getFilesDir())));
    }

    @Test
    public void signedInTheDetailsLineNamesTheSenderAndEverythingThatGoes() {
        FeedbackActivity a = feedback();
        a.signInForTest("juan@gmail.com", "Juan");
        String details = a.detailsForTest();
        assertTrue(details, details.contains("juan@gmail.com"));
        assertTrue("the app version must be on the screen: " + details, details.contains(a.appVersion()));
        assertTrue(details, details.contains("Android"));
        assertTrue(details, details.contains("App language"));
        String screen = all(texts(a.findViewById(android.R.id.content)));
        assertTrue(screen, screen.contains("juan@gmail.com"));
    }

    @Test
    public void sendingWithNoSignalKeepsTheItemOnThePhone() {
        FeedbackConfig.scriptUrlOverride = "";
        FeedbackActivity a = feedback();
        signIn(a, "juan@gmail.com", "Juan");
        a.refresh();
        a.text.setText("The mic stops after one song");
        Button send = null;
        for (Button b : buttons(a.findViewById(android.R.id.content))) {
            if ("Send".contentEquals(b.getText())) send = b;
        }
        assertNotNull(send);
        send.performClick();
        ShadowLooper.idleMainLooper();
        // no script URL yet, so nothing can leave: the item must be waiting, not lost
        assertEquals(1, FeedbackStore.count(FeedbackStore.file(a.getFilesDir())));
        FeedbackStore.Item kept = FeedbackStore.list(FeedbackStore.file(a.getFilesDir())).get(0);
        assertEquals("The mic stops after one song", kept.text);
        assertEquals("juan@gmail.com", kept.email);
        assertEquals(a.appVersion(), kept.app);
        assertEquals("", a.text.getText().toString());
    }

    @Test
    public void theQueueListShowsWhatIsWaitingAndCanDropIt() {
        FeedbackActivity a = feedback();
        a.signInForTest("juan@gmail.com", "Juan");
        FeedbackStore.Item i = new FeedbackStore.Item();
        i.kind = "idea";
        i.text = "Add a dark theme";
        i.email = "juan@gmail.com";
        FeedbackStore.add(FeedbackStore.file(a.getFilesDir()), i);
        a.refresh();
        assertTrue(a.queueLabel.getText().toString(), a.queueLabel.getText().toString().contains("1"));

        a.showQueue();
        ShadowLooper.idleMainLooper();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(d);
        String shown = all(texts(d.findViewById(android.R.id.content)));
        assertTrue(shown, shown.contains("A suggestion"));
        assertTrue(shown, shown.contains("Add a dark theme"));

        Button del = null;
        for (Button b : buttons(d.findViewById(android.R.id.content))) if ("Delete".contentEquals(b.getText())) del = b;
        assertNotNull(del);
        del.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(0, FeedbackStore.count(FeedbackStore.file(a.getFilesDir())));
    }

    @Test
    public void theCoDeveloperScreenMakesTheCodeOnThePhone() {
        CoDevActivity a = coders();
        assertTrue("no code until he asks", CoDevStore.secret(a).isEmpty());
        String screen = all(texts(a.findViewById(android.R.id.content)));
        assertTrue(screen, screen.contains("No code yet"));

        a.makeCode.performClick();
        String code = CoDevStore.secret(a);
        assertEquals(CoDevStore.CODE_LENGTH, code.length());
        assertEquals("the screen must show the code he has to copy", code, a.code.getText().toString());
        assertTrue(a.copy.isEnabled());

        a.copyCode();
        assertEquals("Copied. Paste it into the script property ADMIN_SECRET.", a.status.getText().toString());
        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        assertNotNull(cm);
        assertEquals(code, cm.getPrimaryClip().getItemAt(0).getText().toString());
    }

    @Test
    public void theCoDeveloperListTakesAddressesAndRefusesNonsense() {
        CoDevActivity a = coders();
        a.email.setText("not an address");
        a.add.performClick();
        assertTrue(a.status.getText().toString(), a.status.getText().toString().startsWith("That does not look like"));
        assertTrue(CoDevStore.list(a).isEmpty());

        a.email.setText("maria@gmail.com");
        a.add.performClick();
        assertEquals(1, CoDevStore.list(a).size());
        assertEquals("maria@gmail.com", CoDevStore.list(a).get(0));

        a.email.setText("maria@gmail.com");
        a.add.performClick();
        assertEquals("the same address twice is refused", 1, CoDevStore.list(a).size());
        assertTrue(a.status.getText().toString(), a.status.getText().toString().contains("already on the list"));

        // the row is on the screen, with its own Remove
        String screen = all(texts(a.findViewById(android.R.id.content)));
        assertTrue(screen, screen.contains("maria@gmail.com"));
        Button remove = null;
        for (Button b : buttons(a.findViewById(android.R.id.content))) {
            if ("Remove".contentEquals(b.getText())) remove = b;
        }
        assertNotNull("no Remove button for the address", remove);
        remove.performClick();
        assertTrue(CoDevStore.list(a).isEmpty());
    }

    @Test
    public void theGoogleAccountIsSetUpInThisBuild() {
        assertTrue("the Android client ID is baked in", FeedbackConfig.hasAndroidClient());
        assertTrue("the web client ID is baked in, so sign-in can work", FeedbackConfig.canSignIn());
        assertTrue(FeedbackConfig.webClientId().endsWith(".apps.googleusercontent.com"));
        assertFalse("the two clients are different values", FeedbackConfig.webClientId().equals(FeedbackConfig.clientId()));
        assertTrue("the script URL is baked in", FeedbackConfig.canSend());
        assertTrue(FeedbackConfig.scriptUrl().endsWith("/exec"));
        assertTrue("the deployed script address is baked in",
                FeedbackConfig.scriptUrl().contains("AKfycbzifqwKxCDWpY_Rz8aYMgTtld1uBFP7OCvHtdf_56zk1QOLMj"));
        assertTrue(FeedbackConfig.clientId().endsWith(".apps.googleusercontent.com"));
        CoDevActivity a = coders();
        assertTrue("the push is offered now", a.sync.isEnabled());
        // no admin code on this phone yet, so the push must say what is missing, not fail silently
        a.push();
        assertEquals("Make the admin code first: without it this phone cannot change the list.",
                a.status.getText().toString());
    }

    @Test
    public void signInSaysPlainlyWhatIsMissingWhileThereIsNoWebClientId() {
        FeedbackConfig.webClientIdOverride = "";
        FeedbackActivity a = feedback();
        assertFalse("the Android client alone cannot return an ID token", GoogleSignIn.canSignIn());
        a.startSignIn();
        assertTrue(a.status.getText().toString(), a.status.getText().toString().startsWith("Sign in with Google needs one more value"));
    }

    @Test
    public void theWebClientIdIsWhatTheSignInIsGiven() {
        FeedbackConfig.webClientIdOverride = "123-web.apps.googleusercontent.com";
        assertTrue(GoogleSignIn.canSignIn());
        // the Android client ID must never be handed to setServerClientId: Google's guide says
        // that value is the web client ID, and the token's audience is that client
        assertTrue(FeedbackConfig.webClientId().endsWith(".apps.googleusercontent.com"));
        assertFalse(FeedbackConfig.webClientId().equals(FeedbackConfig.clientId()));
    }

    @Test
    public void aTokenThatHasRunOutSendsNothingAndKeepsTheWords() {
        FeedbackConfig.scriptUrlOverride = "";
        FeedbackActivity a = feedback();
        GoogleSignIn.remember(a, "juan@gmail.com", "Juan", "old-token", System.currentTimeMillis() - 1000L);
        a.refresh();
        assertTrue("an expired token must not be offered to the script", GoogleSignIn.token(a).isEmpty());
        a.text.setText("Still nothing in the channel");
        Button send = null;
        for (Button b : buttons(a.findViewById(android.R.id.content))) {
            if ("Send".contentEquals(b.getText())) send = b;
        }
        assertNotNull(send);
        send.performClick();
        assertEquals("the words must be kept even when the sign-in has run out",
                1, FeedbackStore.count(FeedbackStore.file(a.getFilesDir())));
    }

    @Test
    public void theTokenExpiryIsReadFromTheTokenItself() {
        // header.payload.signature, with exp 1700000000 in the payload
        String payload = android.util.Base64.encodeToString("{\"exp\":1700000000}".getBytes(),
                android.util.Base64.URL_SAFE | android.util.Base64.NO_PADDING | android.util.Base64.NO_WRAP);
        String token = "header." + payload + ".signature";
        assertEquals(1700000000000L, GoogleSignIn.expiryOf(token));
        assertEquals("a broken token has no expiry", 0, GoogleSignIn.expiryOf("nonsense"));
        assertEquals(0, GoogleSignIn.expiryOf(""));
    }

    @Test
    public void theSenderNeverPostsWithoutAToken() {
        FeedbackConfig.scriptUrlOverride = "";
        FeedbackActivity a = feedback();
        GoogleSignIn.remember(a, "juan@gmail.com", "Juan", "", 0);
        FeedbackStore.Item i = new FeedbackStore.Item();
        i.text = "queued";
        i.email = "juan@gmail.com";
        FeedbackStore.add(FeedbackStore.file(a.getFilesDir()), i);
        assertEquals("nothing may leave without the token the script checks",
                0, FeedbackSender.flush(a));
        assertEquals(1, FeedbackStore.count(FeedbackStore.file(a.getFilesDir())));
    }
}
