package com.parekoy.android;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * 2.20.0: More options > Send feedback.
 *
 * A bug or a suggestion, what will go with it shown on the screen, and one Send button. Signing in
 * with Google is what identifies the sender; until the Google client ID is set up the screen says
 * that plainly and the form still works, because the queue is local and nothing is lost.
 *
 * Offline: Send puts the item in the queue file first and only then tries the network, so a phone
 * with no signal keeps the feedback and sends it later. "Waiting to send" lists what is held.
 */
public class FeedbackActivity extends Activity {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    TextView who, details, status, queueLabel;
    RadioGroup kind;
    EditText text;
    Button signIn, signOut, send, queue;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(R.string.feedback);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 8), pad, pad);
        scroll.addView(root);

        root.addView(Ui.text(this, getString(R.string.feedback_hint)));

        who = Ui.text(this, "");
        who.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(who);

        signIn = Ui.primaryButton(this, getString(R.string.feedback_sign_in), v -> startSignIn());
        signIn.setLayoutParams(Ui.wide(this, 12));
        root.addView(signIn);

        signOut = Ui.textButton(this, getString(R.string.feedback_sign_out), v -> {
            GoogleSignIn.signOut(this);
            status.setText("");
            refresh();
        });
        signOut.setLayoutParams(Ui.wide(this, 4));
        root.addView(signOut);

        root.addView(Ui.heading(this, getString(R.string.feedback_kind_label), 18));
        kind = new RadioGroup(this);
        kind.setOrientation(RadioGroup.VERTICAL);
        RadioButton bug = new RadioButton(this);
        bug.setId(View.generateViewId());
        bug.setText(R.string.feedback_kind_bug);
        Ui.polish(bug);
        RadioButton idea = new RadioButton(this);
        idea.setId(View.generateViewId());
        idea.setText(R.string.feedback_kind_idea);
        Ui.polish(idea);
        kind.addView(bug);
        kind.addView(idea);
        kind.check(bug.getId());
        root.addView(kind);

        text = Ui.field(this, root, getString(R.string.feedback_text_label), getString(R.string.feedback_text_helper), "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        text.setSingleLine(false);
        text.setMinLines(5);
        text.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);

        root.addView(Ui.heading(this, getString(R.string.feedback_details_label), 18));
        details = Ui.text(this, "");
        root.addView(details);

        send = Ui.primaryButton(this, getString(R.string.feedback_send), v -> doSend());
        send.setLayoutParams(Ui.wide(this, 16));
        root.addView(send);

        status = Ui.text(this, "");
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);

        queueLabel = Ui.text(this, "");
        root.addView(queueLabel);
        queue = Ui.button(this, getString(R.string.feedback_queue_button), null, v -> showQueue());
        queue.setLayoutParams(Ui.wide(this, 8));
        root.addView(queue);

        setContentView(scroll);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        // a phone that was offline when the last item was written tries again on every visit
        new Thread(() -> {
            int sent = FeedbackSender.flush(getApplicationContext());
            if (sent > 0) runOnUiThread(this::refresh);
        }).start();
    }

    void refresh() {
        boolean in = GoogleSignIn.signedIn(this);
        if (in) {
            String name = GoogleSignIn.name(this);
            who.setText(name.isEmpty()
                    ? Lang.str(this, R.string.feedback_signed_in_as, GoogleSignIn.email(this))
                    : Lang.str(this, R.string.feedback_signed_in_as_name, GoogleSignIn.email(this), name));
        } else {
            who.setText(R.string.feedback_not_signed_in);
        }
        signIn.setVisibility(in ? View.GONE : View.VISIBLE);
        signOut.setVisibility(in ? View.VISIBLE : View.GONE);
        // 2.20.4: always tappable while signed out, so a tap explains what is missing
        signIn.setEnabled(!in);
        details.setText(Lang.str(this, R.string.feedback_details,
                GoogleSignIn.signedIn(this) ? GoogleSignIn.email(this) : getString(R.string.feedback_no_email),
                appVersion(), androidVersion(), phoneModel(), Lang.code(this)));
        int n = FeedbackStore.count(FeedbackStore.file(getFilesDir()));
        queueLabel.setText(Lang.str(this, R.string.feedback_queue_label, n));
        queue.setEnabled(n > 0);
    }

    String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    static String androidVersion() { return android.os.Build.VERSION.RELEASE == null ? "" : android.os.Build.VERSION.RELEASE; }

    static String phoneModel() {
        String m = android.os.Build.MANUFACTURER == null ? "" : android.os.Build.MANUFACTURER;
        String d = android.os.Build.MODEL == null ? "" : android.os.Build.MODEL;
        String s = (m + " " + d).trim();
        return s.isEmpty() ? "" : s;
    }

    /** True when the words are waiting for a sign-in to go out. */
    boolean sendAfterSignIn;

    void startSignIn() {
        if (!GoogleSignIn.canSignIn()) {
            status.setText(FeedbackConfig.hasAndroidClient()
                    ? R.string.feedback_needs_web_client : R.string.feedback_not_setup);
            return;
        }
        status.setText(R.string.feedback_signing_in);
        GoogleSignIn.start(this, new GoogleSignIn.Done() {
            @Override public void ok(String email, String name) {
                refresh();
                status.setText(R.string.feedback_signed_in_now);
                if (sendAfterSignIn) {
                    sendAfterSignIn = false;
                    doSend();
                }
            }

            @Override public void no(String message) {
                sendAfterSignIn = false;
                status.setText(message);
            }
        });
    }

    void doSend() {
        if (!GoogleSignIn.signedIn(this)) {
            status.setText(R.string.feedback_sign_in_first);
            who.requestFocus();
            return;
        }
        String body = text.getText().toString().trim();
        if (body.isEmpty()) {
            status.setText(R.string.feedback_write_first);
            text.requestFocus();
            return;
        }
        FeedbackStore.Item item = new FeedbackStore.Item();
        item.kind = kind.getCheckedRadioButtonId() == kind.getChildAt(0).getId() ? "bug" : "idea";
        item.text = body;
        item.email = GoogleSignIn.email(this);
        item.app = appVersion();
        item.android = androidVersion();
        item.phone = phoneModel();
        item.lang = Lang.code(this);
        // 2.20.1: the words are written down first, always. Nothing typed is lost if the phone is
        // offline, if the sign-in has run out, or if the script cannot be reached.
        // 2.20.22: only clear the box and promise it is saved when it really was written.
        if (FeedbackStore.add(FeedbackStore.file(getFilesDir()), item) == null) {
            status.setText(R.string.feedback_save_failed);
            Speak.say(this, status, getString(R.string.feedback_save_failed));
            return;
        }
        text.setText("");
        refresh();
        if (GoogleSignIn.token(this).isEmpty() && GoogleSignIn.canSignIn()) {
            // the hour is up: the script would refuse it, so ask Google first and then send
            sendAfterSignIn = true;
            status.setText(R.string.feedback_sign_in_again);
            startSignIn();
            return;
        }
        send.setEnabled(false);
        status.setText(R.string.feedback_sending);
        final Context app = getApplicationContext();
        new Thread(() -> {
            int sent = FeedbackSender.flush(app);
            runOnUiThread(() -> {
                send.setEnabled(true);
                status.setText(sent > 0 ? R.string.feedback_sent
                        : (FeedbackConfig.canSend() ? R.string.feedback_saved : R.string.feedback_saved_not_setup));
                refresh();
            });
        }).start();
    }

    void showQueue() {
        final List<FeedbackStore.Item> all = FeedbackStore.list(FeedbackStore.file(getFilesDir()));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        box.setPadding(pad, Ui.dp(this, 4), pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        if (all.isEmpty()) {
            box.addView(Ui.text(this, getString(R.string.feedback_queue_empty)));
        } else {
            for (final FeedbackStore.Item i : all) {
                TextView head = Ui.text(this, Lang.str(this, R.string.feedback_queue_item,
                        i.kind.equals("idea") ? getString(R.string.feedback_kind_idea) : getString(R.string.feedback_kind_bug),
                        i.app, oneLine(i.text)));
                box.addView(head);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                Button now = Ui.button(this, getString(R.string.feedback_queue_resend), null, v -> {
                    new Thread(() -> {
                        int err = FeedbackSender.post(FeedbackConfig.scriptUrl(), i, GoogleSignIn.token(getApplicationContext()));
                        if (err == FeedbackSender.OK) FeedbackStore.remove(FeedbackStore.file(getFilesDir()), i.id);
                        runOnUiThread(() -> {
                            status.setText(err == FeedbackSender.OK ? R.string.feedback_sent : R.string.feedback_still_waiting);
                            refresh();
                        });
                    }).start();
                });
                Button del = Ui.button(this, getString(R.string.feedback_queue_delete), null, v -> {
                    FeedbackStore.remove(FeedbackStore.file(getFilesDir()), i.id);
                    status.setText(R.string.feedback_queue_deleted);
                    refresh();
                });
                row.addView(now);
                row.addView(del);
                box.addView(row);
            }
        }
        new Ui.Dialog(this).setTitle(R.string.feedback_queue_title).setView(scroll)
                .setNegativeButton(R.string.close, null).show();
    }

    static String oneLine(String s) {
        String t = s == null ? "" : s.replace('\n', ' ').trim();
        return t.length() > 60 ? t.substring(0, 60) + "…" : t;
    }

    /** Kept for the tests: the details line the screen shows before Send. */
    String detailsForTest() { return details.getText().toString(); }

    /** Kept for the tests: puts an address in as if the sign-in had finished. */
    void signInForTest(String email, String name) {
        GoogleSignIn.remember(this, email, name, "test-token", System.currentTimeMillis() + 3600_000L);
        refresh();
    }
}
