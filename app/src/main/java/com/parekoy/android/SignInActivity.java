package com.parekoy.android;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 2.20.6: the sign-in gate.
 *
 * Walter asked for sign-in to be required before anyone goes on into the app, so this screen stands
 * between the launcher and everything else. There is no "Not now".
 *
 * The one way past it is the phone having no internet at all: a sign-in that fails with no network
 * offers "Continue without signing in", with the reminder that backup is off and that they are not
 * signed in. That exception exists so a phone offline on first run is not bricked - it appears only
 * after a sign-in attempt has actually failed for want of a network, never as a plain skip.
 */
public class SignInActivity extends Activity {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    /** True when this run of the app has been allowed past the gate because there is no network. */
    static boolean offlineBypass;

    TextView why, status;
    Button signIn, offline;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(R.string.gate_title);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 24), pad, pad);
        scroll.addView(root);

        why = Ui.text(this, getString(R.string.gate_why));
        root.addView(why);

        signIn = Ui.primaryButton(this, getString(R.string.feedback_sign_in), v -> start());
        signIn.setLayoutParams(Ui.wide(this, 20));
        root.addView(signIn);

        status = Ui.text(this, "");
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);

        offline = Ui.button(this, getString(R.string.gate_continue_offline), null, v -> continueOffline());
        offline.setLayoutParams(Ui.wide(this, 16));
        offline.setVisibility(View.GONE);
        root.addView(offline);

        setContentView(scroll);
    }

    void start() {
        if (!GoogleSignIn.canSignIn()) {
            status.setText(R.string.feedback_needs_web_client);
            return;
        }
        signIn.setEnabled(false);
        status.setText(R.string.feedback_signing_in);
        GoogleSignIn.start(this, new GoogleSignIn.Done() {
            @Override public void ok(String email, String name) {
                signIn.setEnabled(true);
                status.setText(Lang.str(SignInActivity.this, R.string.signin_done, email));
                askDrive();
            }

            @Override public void no(String message) {
                signIn.setEnabled(true);
                status.setText(message);
                // the one exception: a phone with no internet at all is not left stuck
                offline.setVisibility(online(SignInActivity.this) ? View.GONE : View.VISIBLE);
            }
        });
    }

    void continueOffline() {
        offlineBypass = true;
        goOn();
    }

    void goOn() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    /**
     * 2.20.11: the one Drive grant, asked here and only here - right after the sign-in gate, on the
     * first run. Asking now is what lets the automatic backup work quietly for good, instead of a
     * Google sheet appearing on its own some minutes later while someone is listening to music.
     * A refusal is not a wall: the app carries on, and the Backup and Restore screen says what the
     * automatic backup still needs.
     */
    void askDrive() {
        if (AutoBackup.granted(this)) { goOn(); return; }
        status.setText(R.string.drive_ask_once);
        GoogleDriveToken.ask(this, new GoogleDriveToken.Cb() {
            @Override public void ok(String token) {
                AutoBackup.granted(SignInActivity.this, true);
                goOn();
            }
            @Override public void no(int messageRes) {
                goOn();
            }
        });
    }

    /** The Drive consent sheet's answer. */
    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        if (req == GoogleDriveToken.RC) {
            GoogleDriveToken.afterConsent(this, data, new GoogleDriveToken.Cb() {
                @Override public void ok(String token) {
                    AutoBackup.granted(SignInActivity.this, true);
                    goOn();
                }
                @Override public void no(int messageRes) {
                    goOn();
                }
            });
            return;
        }
        super.onActivityResult(req, res, data);
    }

    /** Back does not walk past the gate: it leaves the app. */
    @Override public void onBackPressed() {
        moveTaskToBack(true);
    }

    static boolean online(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            if (Build.VERSION.SDK_INT >= 23) {
                NetworkCapabilities n = cm.getNetworkCapabilities(cm.getActiveNetwork());
                return n != null && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }
            return cm.getActiveNetworkInfo() != null && cm.getActiveNetworkInfo().isConnected();
        } catch (Throwable e) {
            return false;
        }
    }

    /** For the tests: what the screen shows and whether the offline way out is offered. */
    boolean offlineOffered() { return offline.getVisibility() == View.VISIBLE; }
}
