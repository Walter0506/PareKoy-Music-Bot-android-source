package com.parekoy.android;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * 2.20.5: the backup that lives in the user's own Google Drive.
 *
 * The body is exactly the payload the existing Backup export makes - the same servers, settings,
 * equalizers, playlists, language files and filters - wrapped in a small envelope that says which
 * account it belongs to and which version of the envelope it is:
 *
 *   { "parekoyDrive": 1, "account": "...", "created": 1234567890, "body": { ...Backup.build... } }
 *
 * No password, by his decision. So the backup carries everything except the stored secrets - server
 * passwords, the proxy password, the Ahangify login, the Gemini key, cookies.txt and the mail or
 * Telegram settings - which stay on the phone and are typed again after a restore. Those are left
 * out by Backup itself when it is given no password, and the file records which ones were left out.
 */
final class DriveBackup {

    private DriveBackup() { }

    static final String ENVELOPE = "parekoyDrive";
    static final int ENVELOPE_VERSION = 2;

    /** The text to upload. */
    static String make(Context c, String account) throws Exception {
        Backup.Made made = new Backup.Made();
        // 2.20.7: the whole thing, passwords and keys included - this file lives in the user's own
        // private Drive folder, which only this app can read
        JSONObject body = Backup.build(c, "", System.currentTimeMillis(), made, true);
        JSONObject root = new JSONObject();
        root.put(ENVELOPE, ENVELOPE_VERSION);
        root.put("account", account == null ? "" : account);
        root.put("created", System.currentTimeMillis());
        root.put("full", true);
        root.put("body", body);
        return root.toString(1);
    }

    /** The Backup payload inside an envelope, checked for a version this build understands. */
    static JSONObject unwrap(String text) throws Backup.BackupException {
        JSONObject root;
        try {
            root = new JSONObject(text);
        } catch (Exception e) {
            throw new Backup.BackupException(R.string.drive_corrupt, DriveApi.NAME);
        }
        int v = root.optInt(ENVELOPE, 0);
        if (v <= 0) throw new Backup.BackupException(R.string.drive_corrupt, DriveApi.NAME);
        if (v > ENVELOPE_VERSION) throw new Backup.BackupException(R.string.drive_too_new, String.valueOf(v));
        JSONObject body = root.optJSONObject("body");
        if (body == null) throw new Backup.BackupException(R.string.drive_corrupt, DriveApi.NAME);
        int bv = body.optInt("formatVersion", 0);
        if (bv > Backup.FORMAT_VERSION) throw new Backup.BackupException(R.string.br_too_new, body.optString("appVersion", "?"));
        if (bv < 1) throw new Backup.BackupException(R.string.drive_corrupt, DriveApi.NAME);
        return body;
    }

    /**
     * 2.20.7: true when this backup carries the passwords and keys. A backup made before 2.20.7
     * does not, and a restore of one has to say so instead of leaving them empty.
     */
    static boolean hasSecrets(String text) {
        try {
            JSONObject root = new JSONObject(text);
            if (root.optInt(ENVELOPE, 0) >= 2) return true;
            JSONObject body = root.optJSONObject("body");
            if (body == null) return false;
            return body.optJSONObject("secretsPlain") != null || body.optJSONObject("secrets") != null;
        } catch (Exception e) {
            return false;
        }
    }

    /** When the backup was made, from the envelope. */
    static long created(String text) {
        try {
            return new JSONObject(text).optLong("created", 0);
        } catch (Exception e) {
            return 0;
        }
    }

    /** Which account the backup was made with. */
    static String account(String text) {
        try {
            return new JSONObject(text).optString("account", "");
        } catch (Exception e) {
            return "";
        }
    }

    /** How many servers a backup body carries, or -1 when that cannot be told. */
    static int serversIn(JSONObject body) {
        try {
            JSONObject prefs = body.optJSONObject("prefs");
            if (prefs == null) return -1;
            JSONObject p = prefs.optJSONObject("parekoy");
            if (p == null) return -1;
            JSONObject enc = p.optJSONObject("servers");
            String raw = enc == null ? "" : enc.optString("v", "");
            if (raw.trim().isEmpty()) return 0;
            return new org.json.JSONArray(raw).length();
        } catch (Exception e) {
            return -1;
        }
    }

    /** True when the phone already has something a restore would replace. */
    static boolean phoneHasData(Context c) {
        try {
            return !ServerStore.load(c).isEmpty();
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * Puts the body on a temporary file and lets the existing restore do the work, so a Google
     * restore behaves exactly like a file restore. password "" keeps the passwords this phone
     * already has and leaves out the ones the backup does not carry.
     */
    static Backup.Restored restore(Context c, String text) throws Backup.BackupException {
        JSONObject body = unwrap(text);
        // 2.20.14: a backup that carries no servers never replaces a phone that has some. An empty
        // backup is what a phone with nothing set up uploads, and restoring it used to empty the
        // list of a phone that had servers.
        if (serversIn(body) == 0 && phoneHasData(c)) {
            throw new Backup.BackupException(R.string.drive_restore_empty, DriveApi.NAME);
        }
        File tmp = new File(c.getCacheDir(), "drive-restore.json");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(body.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new Backup.BackupException(R.string.br_cant_write, tmp.getPath());
        }
        try {
            return Backup.restore(c, tmp, "");
        } finally {
            tmp.delete();
        }
    }
}
