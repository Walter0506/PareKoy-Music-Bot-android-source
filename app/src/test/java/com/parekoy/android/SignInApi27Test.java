package com.parekoy.android;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 2.20.20: the sign-in on Android 8.
 *
 * A user on a Vivo Y91C (Android 8, 64-bit) reported the app closing as soon as he tapped sign in
 * with Google. The path called Activity.getMainExecutor(), which only exists from Android 9 (API
 * 28), and the NoSuchMethodError it threw is an Error, so the catch (Exception) around it never saw
 * it. This runs the same call on the API 27 framework: it must not throw, and a failure must come
 * back as a message instead of closing the app.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27)
public class SignInApi27Test {

    @Test
    public void startingTheSignInOnAndroid8DoesNotThrow() {
        Activity a = org.robolectric.Robolectric.buildActivity(Activity.class).setup().get();
        final String[] said = new String[1];
        final Throwable[] thrown = new Throwable[1];
        try {
            GoogleSignIn.start(a, new GoogleSignIn.Done() {
                @Override public void ok(String email, String name) { said[0] = "ok " + email; }
                @Override public void no(String message) { said[0] = message; }
            });
        } catch (Throwable t) {
            thrown[0] = t;
        }
        assertTrue("nothing was thrown on API 27, it was: " + thrown[0], thrown[0] == null);
        assertTrue("the screen was told something, not left hanging", said[0] != null);
    }
}
