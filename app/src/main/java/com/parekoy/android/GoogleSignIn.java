package com.parekoy.android;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

/**
 * 2.20.1: Sign in with Google, and the ID token that proves who is sending feedback.
 *
 * The token is what the Apps Script checks with Google before it takes anything: without it the
 * script answers "error: sign in again" and the app keeps the item queued. Tokens last about an
 * hour, so the expiry is kept here too; when it has passed the app asks Google again on the next
 * Send rather than posting something the script will refuse.
 */
final class GoogleSignIn {

    private GoogleSignIn() { }

    static final String PREFS = "feedback_signin";
    private static final String EMAIL = "email";
    private static final String NAME = "name";
    private static final String TOKEN = "token";
    private static final String EXPIRES = "expires";

    /** What the screen is told when the sign-in finishes. */
    interface Done {
        void ok(String email, String name);
        void no(String message);
    }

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

    /** The ID token, or "" when it is missing or past its hour. */
    static String token(Context c) {
        String t = prefs(c).getString(TOKEN, "");
        long exp = prefs(c).getLong(EXPIRES, 0);
        if (t == null || t.isEmpty()) return "";
        // a minute of slack: a token that expires while the post is in flight is no use
        if (exp > 0 && System.currentTimeMillis() > exp - 60_000L) return "";
        return t;
    }

    static void remember(Context c, String email, String name, String token, long expiresAt) {
        prefs(c).edit()
                .putString(EMAIL, email == null ? "" : email.trim())
                .putString(NAME, name == null ? "" : name.trim())
                .putString(TOKEN, token == null ? "" : token)
                .putLong(EXPIRES, expiresAt)
                .apply();
    }

    static void remember(Context c, String email, String name) {
        remember(c, email, name, "", 0);
    }

    static void signOut(Context c) {
        prefs(c).edit().remove(EMAIL).remove(NAME).remove(TOKEN).remove(EXPIRES).apply();
    }

    /**
     * Opens Google's account sheet and comes back with the address and the token. Called on the
     * UI thread from the Feedback screen; Done is called on the UI thread too.
     */
    static void start(Activity a, final Done done) {
        if (!canSignIn()) {
            // 2.20.4: without the web client ID Google cannot hand back an ID token at all
            done.no(a.getString(FeedbackConfig.hasAndroidClient()
                    ? R.string.feedback_needs_web_client : R.string.feedback_not_setup));
            return;
        }
        try {
            GetGoogleIdOption option = new GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(FeedbackConfig.webClientId().trim())
                    .setAutoSelectEnabled(false)
                    .build();
            GetCredentialRequest request = new GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build();
            CredentialManager manager = CredentialManager.create(a);
            // 2.20.20: Activity.getMainExecutor() is API 28, so on Android 7 and 8 tapping sign in
            // threw NoSuchMethodError and closed the app. ContextCompat has done this since API 14.
            manager.getCredentialAsync(a, request, null, androidx.core.content.ContextCompat.getMainExecutor(a),
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override public void onResult(GetCredentialResponse r) {
                            try {
                                if (!(r.getCredential() instanceof CustomCredential)) {
                                    done.no(a.getString(R.string.feedback_sign_in_failed));
                                    return;
                                }
                                CustomCredential cc = (CustomCredential) r.getCredential();
                                if (!GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(cc.getType())) {
                                    done.no(a.getString(R.string.feedback_sign_in_failed));
                                    return;
                                }
                                GoogleIdTokenCredential g = GoogleIdTokenCredential.createFrom(cc.getData());
                                String mail = g.getId();
                                String who = g.getDisplayName() == null ? "" : g.getDisplayName();
                                String tok = g.getIdToken();
                                remember(a, mail, who, tok, expiryOf(tok));
                                done.ok(mail, who);
                            } catch (Throwable e) {
                                SessionLog.add("feedback sign-in result failed: " + e.getClass().getSimpleName() + " " + e.getMessage());
                                done.no(a.getString(R.string.feedback_sign_in_failed));
                            }
                        }

                        @Override public void onError(GetCredentialException e) {
                            // 2.20.4: the reason is kept in the log screen, so a failure on a real
                            // phone can be read back instead of guessed at
                            SessionLog.add("feedback sign-in failed: " + e.getClass().getSimpleName()
                                    + " " + e.getMessage());
                            if (e instanceof GetCredentialCancellationException) {
                                done.no(a.getString(R.string.feedback_sign_in_cancelled));
                            } else if (e instanceof NoCredentialException) {
                                done.no(a.getString(R.string.feedback_sign_in_no_account));
                            } else {
                                done.no(a.getString(R.string.feedback_sign_in_provider));
                            }
                        }
                    });
        } catch (Throwable e) {
            // 2.20.20: Throwable, not Exception. A missing class or method on an older Android is an
            // Error, and catching only Exception is how this closed the app instead of saying so.
            SessionLog.add("feedback sign-in could not start: " + e.getClass().getSimpleName() + " " + e.getMessage());
            done.no(a.getString(R.string.feedback_sign_in_failed));
        }
    }

    /** The exp claim inside the ID token, in millis. 0 when it cannot be read. */
    static long expiryOf(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length < 2) return 0;
            String json = new String(android.util.Base64.decode(parts[1],
                    android.util.Base64.URL_SAFE | android.util.Base64.NO_PADDING | android.util.Base64.NO_WRAP),
                    java.nio.charset.StandardCharsets.UTF_8.name());
            int i = json.indexOf("\"exp\"");
            if (i < 0) return 0;
            int c = json.indexOf(':', i);
            int k = c + 1;
            while (k < json.length() && !Character.isDigit(json.charAt(k))) k++;
            int e = k;
            while (e < json.length() && Character.isDigit(json.charAt(e))) e++;
            if (e <= k) return 0;
            return Long.parseLong(json.substring(k, e)) * 1000L;
        } catch (Exception e) {
            return 0;
        }
    }
}
