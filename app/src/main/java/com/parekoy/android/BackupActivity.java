package com.parekoy.android;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 1.9.6: More options, Backup and Restore. Backup writes everything to a new file in
 * Parekoy/backup; Restore lists the backups there, newest first, and puts the chosen one back.
 * Every result is spoken by TalkBack (live region) and also shown in a dialog.
 */
public class BackupActivity extends Activity {

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    TextView result;
    // 2.20.5: the Google Drive backup, in the user's own Drive, nothing in Walter's account
    TextView accountState;
    Button signIn, backUpNow, restoreNow;
    /** For the tests. */
    AlertDialog lastDialog;
    /** For the tests: runs the work on the calling thread. */
    static boolean runInline;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(R.string.backup_restore);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 8), pad, pad);
        scroll.addView(root);

        // 2.20.7: the file backup and restore are gone - there is one place a backup lives now,
        // the user's own Google Drive folder, and nothing to pick on the phone.
        root.addView(Ui.text(this, getString(R.string.br_hint)));

        root.addView(Ui.heading(this, getString(R.string.drive_section), 18));
        root.addView(Ui.text(this, getString(R.string.drive_hint)));
        accountState = Ui.text(this, "");
        root.addView(accountState);
        signIn = Ui.button(this, getString(R.string.feedback_sign_in), null, v -> startActivity(
                new Intent(this, FeedbackActivity.class)));
        signIn.setLayoutParams(Ui.wide(this, 8));
        root.addView(signIn);
        backUpNow = Ui.primaryButton(this, getString(R.string.drive_backup_now), v -> driveBackup());
        backUpNow.setLayoutParams(Ui.wide(this, 12));
        root.addView(backUpNow);
        restoreNow = Ui.button(this, getString(R.string.drive_restore), null, v -> driveRestore());
        restoreNow.setLayoutParams(Ui.wide(this, 8));
        root.addView(restoreNow);

        result = Ui.text(this, "");
        result.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(result);
        Ui.polish(root);
        setContentView(scroll);
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();   // back from the file access screen
    }



    /** 2.20.7: the Google account state, and nothing else - there is no folder to pick any more. */
    private void refresh() {
        boolean signedIn = GoogleSignIn.signedIn(this);
        accountState.setText(signedIn
                ? Lang.str(this, R.string.drive_account, GoogleSignIn.email(this))
                : getString(R.string.drive_not_signed_in));
        signIn.setVisibility(signedIn ? View.GONE : View.VISIBLE);
        backUpNow.setEnabled(signedIn);
        restoreNow.setEnabled(signedIn);
    }

    private void busy(boolean on, int res) {
        backUpNow.setEnabled(!on);
        restoreNow.setEnabled(!on);
        if (on) result.setText(res);
    }

    private void work(String name, Runnable r) {
        if (runInline) r.run(); else new Thread(r, name).start();
    }

    private void ui(Runnable r) {
        if (runInline) r.run(); else runOnUiThread(r);
    }

    /** Shows the result on the screen (TalkBack reads it) and in a dialog. */
    private void say(int title, String text) {
        result.setText(text);
        if (isFinishing()) return;
        lastDialog = new Ui.Dialog(this).setTitle(title).setMessage(text)
                .setPositiveButton(R.string.ok, null).show();
    }

    // ------------------------------------------------------------------ backup


    // ------------------------------------------------------------------ restore


    String label(Backup.Entry e) {
        String when = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale(Lang.code(this)))
                .format(new Date(e.created));
        return getString(R.string.br_item, when, e.appVersion.isEmpty() ? "?" : e.appVersion, e.servers);
    }




    // ---------------------------------------------------------------- 2.20.5: the Google Drive backup

    /** Says what the last Google backup did, in the same line the file backup uses. */
    private void sayDrive(int titleRes, String text) { say(titleRes, text); }

    void driveBackup() {
        if (!GoogleSignIn.signedIn(this)) { result.setText(R.string.drive_sign_in_first); return; }
        busy(true, R.string.drive_working);
        GoogleDriveToken.ask(this, new GoogleDriveToken.Cb() {
            @Override public void ok(final String token) {
                final String account = GoogleSignIn.email(BackupActivity.this);
                work("parekoy-drive-backup", () -> {
                    String text;
                    try {
                        String json = DriveBackup.make(BackupActivity.this, account);
                        String id = DriveApi.find(token);
                        DriveApi.save(token, json, id);
                        text = getString(R.string.drive_backed_up, account);
                    } catch (DriveApi.Err e) {
                        text = getString(e.res);
                    } catch (Backup.BackupException e) {
                        text = e.text(BackupActivity.this);
                    } catch (Exception e) {
                        text = getString(R.string.drive_failed);
                    }
                    final String t = text;
                    ui(() -> { busy(false, 0); sayDrive(R.string.drive_backup_now, t); });
                });
            }

            @Override public void no(int messageRes) {
                busy(false, 0);
                result.setText(messageRes);
            }
        });
    }

    void driveRestore() {
        if (!GoogleSignIn.signedIn(this)) { result.setText(R.string.drive_sign_in_first); return; }
        busy(true, R.string.drive_working);
        GoogleDriveToken.ask(this, new GoogleDriveToken.Cb() {
            @Override public void ok(final String token) {
                work("parekoy-drive-restore", () -> {
                    String text;
                    String body = null;
                    try {
                        String id = DriveApi.find(token);
                        if (id == null) {
                            text = getString(R.string.drive_none);
                        } else {
                            body = DriveApi.download(token, id);
                            DriveBackup.unwrap(body);   // check it before offering anything
                            text = null;
                        }
                    } catch (DriveApi.Err e) {
                        text = getString(e.res);
                    } catch (Backup.BackupException e) {
                        text = e.text(BackupActivity.this);
                    } catch (Exception e) {
                        text = getString(R.string.drive_failed);
                    }
                    final String t = text;
                    final String b = body;
                    ui(() -> {
                        busy(false, 0);
                        if (t != null) { sayDrive(R.string.drive_restore, t); return; }
                        askDriveRestore(b);
                    });
                });
            }

            @Override public void no(int messageRes) {
                busy(false, 0);
                result.setText(messageRes);
            }
        });
    }

    /** Never overwrites silently: says what is on the phone and asks first. */
    void askDriveRestore(final String body) {
        boolean has = DriveBackup.phoneHasData(this);
        String when = android.text.format.DateFormat.getMediumDateFormat(this)
                .format(new java.util.Date(DriveBackup.created(body)));
        String msg = has
                ? getString(R.string.drive_restore_confirm, when, ServerStore.load(this).size())
                : getString(R.string.drive_restore_confirm_empty, when);
        new Ui.Dialog(this)
                .setTitle(R.string.drive_restore)
                .setMessage(msg)
                .setPositiveButton(R.string.drive_restore, (d, w) -> runDriveRestore(body))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    void runDriveRestore(final String body) {
        busy(true, R.string.br_restoring);
        final BotManager m = BotManager.get(this);
        work("parekoy-drive-restore", () -> {
            List<String> wasRunning = new ArrayList<>();
            for (ServerProfile p : ServerStore.load(this)) if (m.isRunning(p.id)) wasRunning.add(p.id);
            String text;
            boolean langChanged = false;
            try {
                DriveBackup.unwrap(body);   // again, before anything is stopped
                if (!wasRunning.isEmpty()) {
                    m.stopAll();
                    long until = System.currentTimeMillis() + 15000;
                    while (m.runningCount() > 0 && System.currentTimeMillis() < until) {
                        try { Thread.sleep(200); } catch (InterruptedException ie) { break; }
                    }
                }
                Backup.Restored r = DriveBackup.restore(this, body);
                langChanged = r.languageChanged;
                text = getString(R.string.drive_restored, r.servers, r.files);
                // 2.20.7: a full backup brings the passwords with it; an older one cannot, and
                // says so rather than leaving them silently empty
                text += "\n\n" + getString(DriveBackup.hasSecrets(body)
                        ? R.string.drive_restored_full : R.string.drive_restored_old);
                int again = 0;
                for (String id : wasRunning) {
                    if (ServerStore.get(this, id) != null) { BotService.startBot(this, id); again++; }
                }
                if (again > 0) text += "\n\n" + getString(R.string.br_restarted, again);
            } catch (Backup.BackupException ex) {
                text = ex.text(this);
            }
            final String t = text;
            final boolean lc = langChanged;
            ui(() -> {
                busy(false, 0);
                sayDrive(R.string.drive_restore, t);
                if (lc && !runInline) lastDialog.setOnDismissListener(x -> recreate());
            });
        });
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        if (req == GoogleDriveToken.RC) {
            GoogleDriveToken.afterConsent(this, data, new GoogleDriveToken.Cb() {
                @Override public void ok(String token) { busy(false, 0); result.setText(R.string.drive_try_again); }
                @Override public void no(int messageRes) { busy(false, 0); result.setText(messageRes); }
            });
            return;
        }
        super.onActivityResult(req, res, data);
    }
}
