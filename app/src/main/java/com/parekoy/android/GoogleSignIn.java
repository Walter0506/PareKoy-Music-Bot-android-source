package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 2.20.0: who is signed in for feedback.
 *
 * Only the address and the display name are kept, so the Feedback screen can say who is sending
 * and the script can put a Reply-To on the mail. Nothing here signs anyone in yet: the Google
 * client ID is not set up, so {@link #canSignIn()} is false and the screen says so plainly
 * instead of pretending.
 *
 * When the client ID arrives this is the one place that changes: start the Credential Manager
 * request, and on success call {@link #remember(Context, String, String)} with the address and
 * name from the ID token.
 */
final class GoogleSignIn {

    private GoogleSignIn() { }

    static final String PREFS = "feedback_signin";
    private static final String EMAIL = "email";
    private static final String NAME = "name";

    static boolean canSignIn() { return FeedbackConfig.canSignIn(); }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String email(Context c) {
        String e = prefs(c).getString(EMAIL, "");
        return e == null ? "" : e.trim();
    }

    static String name(Context c) {
        String n = prefs(c).getString(NAME, "");
        return n == null ? "" : n.trim();
    }

    static boolean signedIn(Context c) { return !email(c).isEmpty(); }

    static void remember(Context c, String email, String name) {
        prefs(c).edit().putString(EMAIL, email == null ? "" : email.trim())
                .putString(NAME, name == null ? "" : name.trim()).apply();
    }

    static void signOut(Context c) {
        prefs(c).edit().remove(EMAIL).remove(NAME).apply();
    }
}
