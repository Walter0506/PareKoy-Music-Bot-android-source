package com.parekoy.android;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.parekoy.bot.Ahangify;

/**
 * 1.4: More options, Ahangify account. Ahangify signs in with a username or email and a password
 * (its own login form); accounts made with Telegram, Google or Apple set a password on the site
 * first, or use cookies.txt from a browser where they're signed in. Sign in once here; the app
 * keeps the sign-in, signs in again by itself when it runs out, and Sign out forgets it.
 */
public class AhangifyActivity extends Activity {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }
    TextView status, result;
    EditText user, pass;
    Button signIn, useCookies, signOut;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(R.string.ahangify_account);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 8), pad, pad);
        scroll.addView(root);

        status = Ui.text(this, "");
        root.addView(status);
        root.addView(Ui.text(this, getString(R.string.ahangify_hint)));
        // 1.5: labels that stay above the boxes, with a helper line, read by TalkBack with the box
        user = (EditText) Ui.field(this, root, getString(R.string.ahangify_user), getString(R.string.h_ahangify_user),
                Ahangify.account().user, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        pass = (EditText) Ui.field(this, root, getString(R.string.ahangify_pass), getString(R.string.h_ahangify_pass),
                "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        signIn = Ui.button(this, getString(R.string.ahangify_sign_in), null, v -> doSignIn());
        signIn.setLayoutParams(Ui.wide(this, 12));
        root.addView(signIn);
        useCookies = Ui.button(this, getString(R.string.ahangify_use_cookies), null, v -> doCookies());
        root.addView(useCookies);
        signOut = Ui.button(this, getString(R.string.ahangify_sign_out), null, v -> {
            setBusy(true);
            new Thread(() -> {
                Ahangify.signOut();
                runOnUiThread(() -> { pass.setText(""); result.setText(R.string.ahangify_signed_out); setBusy(false); refresh(); });
            }, "ahangify-out").start();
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
        Ahangify.Account a = Ahangify.account();
        status.setText(a.signedIn() ? getString(R.string.ahangify_status_in, a.name.isEmpty() ? a.user : a.name)
                : getString(R.string.ahangify_status_out));
        signOut.setEnabled(a.signedIn());
    }

    private void setBusy(boolean busy) {
        signIn.setEnabled(!busy);
        useCookies.setEnabled(!busy);
        signOut.setEnabled(!busy && Ahangify.signedIn());
        if (busy) result.setText(R.string.ahangify_working);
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
            try {
                String name = Ahangify.signIn(u, p);
                msg = getString(R.string.ahangify_ok, name);
            } catch (Exception e) {
                msg = getString(R.string.ahangify_failed, e.getMessage());
            }
            final String m = msg;
            runOnUiThread(() -> { result.setText(m); setBusy(false); refresh(); });
        }, "ahangify-in").start();
    }

    /** Uses the Ahangify cookies in the cookies.txt imported in More options, Import cookies.txt. */
    private void doCookies() {
        setBusy(true);
        new Thread(() -> {
            String msg;
            try {
                java.io.File f = CookiesTxt.file(this);
                if (!f.isFile()) throw new Exception(getString(R.string.ahangify_no_cookies));
                String txt = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8);
                java.util.Map<String, String> ck = Ahangify.cookiesFromTxt(txt);
                if (ck.isEmpty()) throw new Exception(getString(R.string.ahangify_no_cookies));
                msg = getString(R.string.ahangify_ok, Ahangify.useCookies(ck));
            } catch (Exception e) {
                msg = getString(R.string.ahangify_failed, e.getMessage());
            }
            final String m = msg;
            runOnUiThread(() -> { result.setText(m); setBusy(false); refresh(); });
        }, "ahangify-ck").start();
    }
}
