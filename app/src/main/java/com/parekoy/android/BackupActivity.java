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

    TextView where, result;
    EditText password;
    Button backup, restore, allow;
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

        root.addView(Ui.text(this, getString(R.string.br_hint)));
        where = Ui.text(this, "");
        root.addView(where);
        allow = Ui.button(this, getString(R.string.storage), null, v -> askStorage());
        allow.setLayoutParams(Ui.wide(this, 8));
        root.addView(allow);

        root.addView(Ui.heading(this, getString(R.string.br_backup), 18));
        password = Ui.field(this, root, getString(R.string.br_password), getString(R.string.h_br_password), "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        // 2.6: setImportantForAutofill is only on Android 8 and newer (API 26); on Android 7 it
        // threw NoSuchMethodError and this screen closed as soon as it opened.
        if (Build.VERSION.SDK_INT >= 26) password.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        backup = Ui.button(this, getString(R.string.br_backup), null, v -> doBackup());
        backup.setLayoutParams(Ui.wide(this, 12));
        root.addView(backup);

        root.addView(Ui.heading(this, getString(R.string.br_restore), 18));
        root.addView(Ui.text(this, getString(R.string.br_restore_hint)));
        restore = Ui.button(this, getString(R.string.br_restore), null, v -> doRestore());
        restore.setLayoutParams(Ui.wide(this, 12));
        root.addView(restore);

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

    private void refresh() {
        boolean signedIn = GoogleSignIn.signedIn(this);
        accountState.setText(signedIn
                ? Lang.str(this, R.string.drive_account, GoogleSignIn.email(this))
                : getString(R.string.drive_not_signed_in));
        signIn.setVisibility(signedIn ? View.GONE : View.VISIBLE);
        backUpNow.setEnabled(signedIn);
        restoreNow.setEnabled(signedIn);
        boolean ok = Storage.hasAccess(this);
        File dir = Backup.folder(this);
        where.setText(ok ? getString(R.string.br_where, dir == null ? Backup.shownPath() : dir.getPath())
                : getString(R.string.br_no_access));
        allow.setVisibility(ok ? View.GONE : View.VISIBLE);
    }

    private void askStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            if (!Phones.start(this, new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName())))
                    && !Phones.start(this, new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))) {
                Phones.openAppInfo(this);
            }
        } else {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE}, 3);
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] p, int[] r) {
        super.onRequestPermissionsResult(req, p, r);
        refresh();
    }

    private void busy(boolean on, int res) {
        backup.setEnabled(!on);
        restore.setEnabled(!on);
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

    void doBackup() {
        final String pw = password.getText().toString();
        busy(true, R.string.br_working);
        work("parekoy-backup", () -> {
            String text;
            try {
                Backup.Made m = Backup.backup(this, pw);
                text = getString(R.string.br_done, m.file.getName(), m.file.getParent(), m.servers, m.playlists);
                if (m.secrets) text += "\n\n" + getString(R.string.br_done_secrets);
                else if (!m.leftOut.isEmpty()) text += "\n\n" + getString(R.string.br_done_no_secrets);
            } catch (Backup.BackupException e) {
                text = e.text(this);
            }
            final String t = text;
            ui(() -> { busy(false, 0); password.setText(""); say(R.string.br_backup, t); refresh(); });
        });
    }

    // ------------------------------------------------------------------ restore

    void doRestore() {
        busy(true, R.string.br_looking);
        work("parekoy-backup-list", () -> {
            Backup.Found found = null;
            String error = null;
            try { found = Backup.list(this); } catch (Backup.BackupException e) { error = e.text(this); }
            final Backup.Found f = found;
            final String err = error;
            ui(() -> {
                busy(false, 0);
                if (err != null) { say(R.string.br_restore, err); return; }
                String bad = f.unreadable.isEmpty() ? "" : "\n\n" + getString(R.string.br_unreadable, f.unreadable.size(),
                        android.text.TextUtils.join(", ", f.unreadable));
                if (f.backups.isEmpty()) {
                    File dir = Backup.folder(this);
                    say(R.string.br_restore, getString(R.string.br_none, dir == null ? Backup.shownPath() : dir.getPath()) + bad);
                    return;
                }
                if (!bad.isEmpty()) result.setText(bad.trim());
                choose(f.backups);
            });
        });
    }

    String label(Backup.Entry e) {
        String when = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale(Lang.code(this)))
                .format(new Date(e.created));
        return getString(R.string.br_item, when, e.appVersion.isEmpty() ? "?" : e.appVersion, e.servers);
    }

    private void choose(final List<Backup.Entry> list) {
        List<String> items = new ArrayList<>();
        for (Backup.Entry e : list) items.add(label(e));
        lastDialog = new Ui.Dialog(this)
                .setTitle(R.string.br_choose)
                .setItems(items.toArray(new String[0]), (d, which) -> confirm(list.get(which)))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    void confirm(final Backup.Entry e) {
        final EditText pw = new EditText(this);
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Ui.Dialog d = new Ui.Dialog(this)
                .setTitle(R.string.br_confirm_title)
                .setMessage(getString(R.string.br_confirm, label(e)) + (e.secrets ? "\n\n" + getString(R.string.br_confirm_password) : ""));
        if (e.secrets) d.setView(Ui.dialogField(this, getString(R.string.br_password), pw));
        lastDialog = d.setPositiveButton(R.string.br_restore, (x, w) -> run(e, e.secrets ? pw.getText().toString() : ""))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    void run(final Backup.Entry e, final String pw) {
        busy(true, R.string.br_restoring);
        final BotManager m = BotManager.get(this);
        work("parekoy-restore", () -> {
            // the bots save their volume, status and so on as they play: stop them first
            List<String> wasRunning = new ArrayList<>();
            for (ServerProfile p : ServerStore.load(this)) if (m.isRunning(p.id)) wasRunning.add(p.id);
            String text;
            boolean langChanged = false;
            try {
                // check the file and the password before stopping anything
                org.json.JSONObject o = Backup.load(e.file);
                if (o.optJSONObject("secrets") != null && !pw.isEmpty())
                    Backup.decrypt(o.optJSONObject("secrets"), pw);
                if (!wasRunning.isEmpty()) {
                    m.stopAll();
                    long until = System.currentTimeMillis() + 15000;
                    while (m.runningCount() > 0 && System.currentTimeMillis() < until) {
                        try { Thread.sleep(200); } catch (InterruptedException ie) { break; }
                    }
                }
                Backup.Restored r = Backup.restore(this, e.file, pw);
                langChanged = r.languageChanged;
                text = getString(R.string.br_restored, label(e), r.servers, r.files);
                if (e.secrets && !r.secrets) text += "\n\n" + getString(R.string.br_restored_no_secrets);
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
                say(R.string.br_restore, t);
                if (lc && !runInline) lastDialog.setOnDismissListener(x -> recreate());
            });
        });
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
                text += "\n\n" + getString(R.string.drive_restored_no_secrets);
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
