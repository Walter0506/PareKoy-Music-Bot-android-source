package com.parekoy.android;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.parekoy.bot.AudioVault;

/**
 * 1.9.5: More options, AudioVault. Asks for the AudioVault email and password (labelled boxes
 * read by TalkBack, the password hidden), checks them by signing in on audiovault.net, and says
 * if it worked. Only the site's sign-in is kept (encrypted); the password box is emptied and the
 * password is never saved. Sign out forgets the sign-in.
 */
public class AudioVaultActivity extends Activity {

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }
    TextView status, result;
    EditText user, pass;
    Button signIn, signOut;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        AudioVaultStore.apply(this);
        setTitle(R.string.audiovault);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 8), pad, pad);
        scroll.addView(root);

        status = Ui.text(this, "");
        status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);
        root.addView(Ui.text(this, getString(R.string.av_hint)));
        user = (EditText) Ui.field(this, root, getString(R.string.av_user), getString(R.string.h_av_user),
                AudioVault.account().email, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        pass = (EditText) Ui.field(this, root, getString(R.string.av_pass), getString(R.string.h_av_pass),
                "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pass.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_YES);

        signIn = Ui.button(this, getString(R.string.av_sign_in), null, v -> doSignIn());
        signIn.setLayoutParams(Ui.wide(this, 12));
        root.addView(signIn);
        signOut = Ui.button(this, getString(R.string.av_sign_out), null, v -> {
            setBusy(true);
            new Thread(() -> {
                AudioVault.signOut();
                runOnUiThread(() -> { pass.setText(""); result.setText(R.string.av_signed_out); setBusy(false); refresh(); });
            }, "audiovault-out").start();
        });
        root.addView(signOut);
        result = Ui.text(this, "");
        result.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(result);
        Ui.polish(root);
        setContentView(scroll);
        refresh();
    }

    private void refresh() {
        AudioVault.Account a = AudioVault.account();
        status.setText(a.signedIn() ? getString(R.string.av_status_in, a.email) : getString(R.string.av_status_out));
        signOut.setEnabled(a.signedIn());
    }

    private void setBusy(boolean busy) {
        signIn.setEnabled(!busy);
        signOut.setEnabled(!busy && AudioVault.signedIn());
        if (busy) result.setText(R.string.av_working);
    }

    private void doSignIn() {
        final String u = user.getText().toString().trim(), p = pass.getText().toString();
        if (u.isEmpty() || p.isEmpty()) {   // 1.9.22: say so at once instead of waiting on the site for a vague error
            result.setText(getString(R.string.signin_need_fields));
            (u.isEmpty() ? user : pass).requestFocus();
            return;
        }
        setBusy(true);
        new Thread(() -> {
            String msg;
            boolean ok;
            try {
                String name = AudioVault.signIn(u, p);
                msg = getString(R.string.av_ok, name);
                ok = true;
            } catch (Exception e) {
                msg = getString(R.string.av_failed, e.getMessage());
                ok = false;
            }
            final String m = msg;
            final boolean done = ok;
            runOnUiThread(() -> {
                if (done) pass.setText("");
                result.setText(m);
                setBusy(false);
                refresh();
            });
        }, "audiovault-in").start();
    }
}
