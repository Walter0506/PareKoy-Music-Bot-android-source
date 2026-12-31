package com.parekoy.android;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * 2.20.0: More options > Co-developers.
 *
 * Two things live here: the admin code, made on this phone and never sent anywhere, and the list
 * of addresses feedback is mailed to. Walter copies the code out of this screen straight into the
 * Apps Script property ADMIN_SECRET, so it never travels through a chat or a build.
 *
 * The list is what the script mails. Until the script URL is set up the list is kept on this
 * phone and the screen says so, so he can build it up now and push it later.
 */
public class CoDevActivity extends Activity {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    TextView code, codeHint, status, listTitle;
    Button makeCode, copy, add, sync, feedback, sendNotice;
    EditText noticeText;
    EditText email;
    LinearLayout rows;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 2.20.3: only the owner's phone opens this. The row is hidden from everyone else, and this
        // closes the screen if it is ever reached another way.
        if (!FeedbackConfig.isOwner(this)) {
            finish();
            return;
        }
        setTitle(R.string.coders);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 8), pad, pad);
        scroll.addView(root);

        root.addView(Ui.text(this, getString(R.string.coders_hint)));

        root.addView(Ui.heading(this, getString(R.string.coders_code_label), 18));
        code = Ui.text(this, "");
        code.setTextIsSelectable(true);
        code.setTypeface(android.graphics.Typeface.MONOSPACE);
        root.addView(code);
        codeHint = Ui.text(this, "");
        root.addView(codeHint);

        makeCode = Ui.primaryButton(this, getString(R.string.coders_code_make), v -> {
            CoDevStore.saveSecret(this, CoDevStore.newCode());
            status.setText(R.string.coders_code_made);
            refresh();
            copy.requestFocus();
        });
        makeCode.setLayoutParams(Ui.wide(this, 12));
        root.addView(makeCode);

        copy = Ui.button(this, getString(R.string.coders_copy), getString(R.string.coders_copy_hint), v -> copyCode());
        copy.setLayoutParams(Ui.wide(this, 8));
        root.addView(copy);

        root.addView(Ui.heading(this, getString(R.string.coders_add_label), 20));
        email = Ui.field(this, root, getString(R.string.coders_email_field), getString(R.string.coders_email_helper), "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        add = Ui.primaryButton(this, getString(R.string.coders_add), v -> addAddress());
        add.setLayoutParams(Ui.wide(this, 8));
        root.addView(add);

        listTitle = Ui.heading(this, getString(R.string.coders_list_label), 20);
        root.addView(listTitle);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        root.addView(rows);

        status = Ui.text(this, "");
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);

        sync = Ui.button(this, getString(R.string.coders_sync), null, v -> push());
        sync.setLayoutParams(Ui.wide(this, 12));
        root.addView(sync);

        // 2.20.6: what has already been sent, read only
        root.addView(Ui.heading(this, getString(R.string.coders_feedback_title), 20));
        root.addView(Ui.text(this, getString(R.string.coders_feedback_hint)));
        feedback = Ui.button(this, getString(R.string.coders_feedback), null, v -> showFeedback());
        feedback.setLayoutParams(Ui.wide(this, 8));
        root.addView(feedback);

        // 2.20.9: a notice for everyone who is signed in
        root.addView(Ui.heading(this, getString(R.string.coders_notice_label), 20));
        root.addView(Ui.text(this, getString(R.string.coders_notice_hint)));
        noticeText = Ui.field(this, root, getString(R.string.coders_notice_field), null, "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        noticeText.setSingleLine(false);
        noticeText.setMinLines(4);
        sendNotice = Ui.primaryButton(this, getString(R.string.coders_notice_send), v -> confirmNotice());
        sendNotice.setLayoutParams(Ui.wide(this, 8));
        root.addView(sendNotice);

        setContentView(scroll);
        refresh();
    }

    void copyCode() {
        String c = CoDevStore.secret(this);
        if (c.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.coders_code_label), c));
        status.setText(R.string.coders_copied);
    }

    void addAddress() {
        String e = email.getText().toString().trim();
        if (!CoDevStore.looksLikeEmail(e)) {
            status.setText(R.string.coders_bad_email);
            email.requestFocus();
            return;
        }
        if (!CoDevStore.add(this, e)) {
            status.setText(R.string.coders_already);
            return;
        }
        email.setText("");
        status.setText(R.string.coders_added);
        refresh();
        push();
    }

    void push() {
        if (!FeedbackConfig.canSend()) {
            status.setText(R.string.coders_not_setup);
            return;
        }
        final String secret = CoDevStore.secret(this);
        if (secret.isEmpty()) {
            status.setText(R.string.coders_no_secret);
            return;
        }
        final String url = FeedbackConfig.scriptUrl();
        final StringBuilder list = new StringBuilder();
        for (String e : CoDevStore.list(this)) {
            if (list.length() > 0) list.append(',');
            list.append(e);
        }
        status.setText(R.string.coders_pushing);
        new Thread(() -> {
            int err = FeedbackSender.postCoders(url, secret, list.toString());
            runOnUiThread(() -> {
                status.setText(err == FeedbackSender.OK ? R.string.coders_pushed : R.string.coders_push_failed);
                refresh();
            });
        }).start();
    }

    /** 2.20.6: reads the feedback list back from the script. Nothing here changes anything. */
    void showFeedback() {
        final String secret = CoDevStore.secret(this);
        if (secret.isEmpty()) { status.setText(R.string.coders_no_secret); return; }
        if (!FeedbackConfig.canSend()) { status.setText(R.string.coders_not_setup); return; }
        status.setText(R.string.coders_feedback_loading);
        final String url = FeedbackConfig.scriptUrl();
        new Thread(() -> {
            final int[] err = new int[1];
            final String json = FeedbackSender.postList(url, secret, err);
            runOnUiThread(() -> {
                if (json == null) {
                    status.setText(err[0] == FeedbackSender.NO_SECRET ? R.string.coders_no_secret : R.string.coders_feedback_failed);
                    return;
                }
                status.setText("");
                showRows(json);
            });
        }).start();
    }

    void showRows(String json) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        box.setPadding(pad, Ui.dp(this, 4), pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        org.json.JSONArray rows = null;
        try { rows = new org.json.JSONArray(json); } catch (Exception e) { rows = null; }
        if (rows == null || rows.length() == 0) {
            box.addView(Ui.text(this, getString(R.string.coders_feedback_empty)));
        } else {
            for (int i = 0; i < rows.length(); i++) {
                org.json.JSONObject r = rows.optJSONObject(i);
                if (r == null) continue;
                String kind = r.optString("kind", "bug").equals("idea")
                        ? getString(R.string.feedback_kind_idea) : getString(R.string.feedback_kind_bug);
                String when = r.optString("when", "");
                int dot = when.indexOf('T');
                if (dot > 0) when = when.substring(0, dot);
                box.addView(Ui.text(this, Lang.str(this, R.string.coders_feedback_row,
                        when, kind, r.optString("email", ""))));
                String text = r.optString("text", "");
                if (text.length() > 400) text = text.substring(0, 400) + "…";
                box.addView(Ui.text(this, text));
            }
        }
        new Ui.Dialog(this).setTitle(R.string.coders_feedback_title).setView(scroll)
                .setNegativeButton(R.string.close, null).show();
    }

    /** 2.20.9: names plainly that this is a broadcast, and shows exactly what will go. */
    void confirmNotice() {
        final String text = noticeText.getText().toString().trim();
        if (text.isEmpty()) { status.setText(R.string.coders_notice_empty); noticeText.requestFocus(); return; }
        if (CoDevStore.secret(this).isEmpty()) { status.setText(R.string.coders_no_secret); return; }
        new Ui.Dialog(this)
                .setTitle(R.string.coders_notice_confirm_title)
                .setMessage(Lang.str(this, R.string.coders_notice_confirm, text))
                .setPositiveButton(R.string.coders_notice_send, (d, w) -> sendNotice(text))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    void sendNotice(final String text) {
        final String secret = CoDevStore.secret(this);
        if (secret.isEmpty()) { status.setText(R.string.coders_no_secret); return; }
        if (!FeedbackConfig.canSend()) { status.setText(R.string.coders_not_setup); return; }
        status.setText(R.string.coders_notice_sending);
        final String url = FeedbackConfig.scriptUrl();
        new Thread(() -> {
            final int err = FeedbackSender.announce(url, secret, text);
            runOnUiThread(() -> {
                if (err == FeedbackSender.OK) {
                    noticeText.setText("");
                    status.setText(R.string.coders_notice_sent);
                } else {
                    status.setText(R.string.coders_notice_failed);
                }
            });
        }).start();
    }

    void refresh() {
        String c = CoDevStore.secret(this);
        boolean has = !c.isEmpty();
        code.setText(has ? c : getString(R.string.coders_code_none));
        codeHint.setText(R.string.coders_code_hint);
        makeCode.setText(has ? R.string.coders_code_remake : R.string.coders_code_make);
        copy.setEnabled(has);
        sync.setEnabled(FeedbackConfig.canSend());

        rows.removeAllViews();
        List<String> all = CoDevStore.list(this);
        if (all.isEmpty()) {
            rows.addView(Ui.text(this, getString(R.string.coders_empty)));
            return;
        }
        for (final String e : all) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView t = Ui.text(this, e);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            t.setLayoutParams(lp);
            Button del = Ui.button(this, getString(R.string.coders_remove), getString(R.string.coders_remove_hint), v -> {
                CoDevStore.remove(this, e);
                status.setText(R.string.coders_removed);
                refresh();
                push();
            });
            row.addView(t);
            row.addView(del);
            rows.addView(row);
        }
    }
}
