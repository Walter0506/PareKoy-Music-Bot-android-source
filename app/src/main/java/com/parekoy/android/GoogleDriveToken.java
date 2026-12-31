package com.parekoy.android;

import android.app.Activity;
import android.content.Intent;

import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;

import java.util.Collections;

/**
 * 2.20.5: the access token for the user's own Drive.
 *
 * The Google sign-in (Credential Manager) proves who someone is; it does not give an app access to
 * Drive. Google keeps those separate, so this asks for the one scope the backup needs - the app's
 * own private folder - and Google shows its own consent sheet the first time. Nothing is read
 * outside that folder.
 */
final class GoogleDriveToken {

    private GoogleDriveToken() { }

    static final int RC = 4242;

    interface Cb {
        void ok(String token);
        void no(int messageRes);
    }

    /** Asks Google. The callback is called on the UI thread; may open the consent sheet. */
    static void ask(final Activity a, final Cb cb) {
        try {
            AuthorizationRequest request = AuthorizationRequest.builder()
                    .setRequestedScopes(Collections.singletonList(new com.google.android.gms.common.api.Scope(DriveApi.SCOPE)))
                    .build();
            Identity.getAuthorizationClient(a).authorize(request)
                    .addOnSuccessListener(new OnSuccessListener<AuthorizationResult>() {
                        @Override public void onSuccess(AuthorizationResult r) {
                            if (r.hasResolution()) {
                                try {
                                    a.startIntentSenderForResult(r.getPendingIntent().getIntentSender(),
                                            RC, null, 0, 0, 0, null);
                                } catch (Exception e) {
                                    cb.no(R.string.drive_not_allowed);
                                }
                                return;
                            }
                            String token = r.getAccessToken();
                            if (token == null || token.isEmpty()) cb.no(R.string.drive_not_allowed);
                            else cb.ok(token);
                        }
                    })
                    .addOnFailureListener(new OnFailureListener() {
                        @Override public void onFailure(Exception e) {
                            cb.no(R.string.drive_not_allowed);
                        }
                    });
        } catch (Exception e) {
            cb.no(R.string.drive_not_allowed);
        }
    }

    /**
     * 2.20.11: the same ask, but it never opens a sheet. The automatic backup must not interrupt
     * anyone, so when Google wants a decision this answers no and the change waits for the next
     * manual Back up now. The grant itself is asked for once, right after the sign-in gate.
     */
    static void quiet(final Activity a, final Cb cb) {
        try {
            AuthorizationRequest request = AuthorizationRequest.builder()
                    .setRequestedScopes(Collections.singletonList(new com.google.android.gms.common.api.Scope(DriveApi.SCOPE)))
                    .build();
            Identity.getAuthorizationClient(a).authorize(request)
                    .addOnSuccessListener(new OnSuccessListener<AuthorizationResult>() {
                        @Override public void onSuccess(AuthorizationResult r) {
                            if (r == null || r.hasResolution()) { cb.no(R.string.drive_not_allowed); return; }
                            String token = r.getAccessToken();
                            if (token == null || token.isEmpty()) cb.no(R.string.drive_not_allowed);
                            else cb.ok(token);
                        }
                    })
                    .addOnFailureListener(new OnFailureListener() {
                        @Override public void onFailure(Exception e) { cb.no(R.string.drive_not_allowed); }
                    });
        } catch (Exception e) {
            cb.no(R.string.drive_not_allowed);
        }
    }

    /** The consent sheet's answer. Call from the screen's onActivityResult with RC. */
    static void afterConsent(Activity a, Intent data, Cb cb) {
        try {
            AuthorizationResult r = Identity.getAuthorizationClient(a).getAuthorizationResultFromIntent(data);
            String token = r == null ? null : r.getAccessToken();
            if (token == null || token.isEmpty()) cb.no(R.string.drive_not_allowed);
            else cb.ok(token);
        } catch (Exception e) {
            cb.no(R.string.drive_not_allowed);
        }
    }
}
