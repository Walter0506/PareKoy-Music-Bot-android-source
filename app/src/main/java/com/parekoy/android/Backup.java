package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import com.parekoy.bot.Equalizer;
import com.parekoy.bot.ProxyBridge;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 1.9.6: More options, Backup and Restore. A backup is one JSON file in Parekoy/backup in the
 * phone's shared storage (the same Parekoy folder as the playlists), so it stays when the app is
 * uninstalled and a fresh install can restore it.
 *
 * What is in it: the saved servers and their settings, the equalizer and effects, the app's
 * language, the yt-dlp channel, the proxy, the unlocked extras, the other app settings, and copies
 * of the playlists, the translation files and filter.txt.
 *
 * Passwords and keys are never written as plain text. With a backup password they go into a
 * "secrets" block encrypted with AES-256-GCM and a key made from that password (PBKDF2): the
 * TeamTalk server and channel passwords, the proxy password, the Ahangify account, the Gemini API
 * key and cookies.txt. Without one they are left out. The Ahangify and Gemini sign-ins are always left out
 * (sign in again after a restore).
 *
 * The format has a version (FORMAT_VERSION). A newer app reads older backups; a backup made by a
 * newer format than this app knows is refused with a message, before anything changes.
 */
final class Backup {
    private Backup() { }

    static final String FORMAT = "parekoy-backup";
    static final int FORMAT_VERSION = 1;
    static final String FOLDER = "backup";
    /** A playlist, translation or filter file bigger than this is not copied into a backup. */
    static final long MAX_FILE = 20L * 1024 * 1024;
    /** A file in the backup folder bigger than this is not read as a backup. */
    static final long MAX_BACKUP = 200L * 1024 * 1024;
    static final int ITERATIONS = 60000;

    /** The settings files in a backup. Not here: crash and exit logs, the encrypted Gemini key and
     *  Ahangify and Gemini sign-ins (keys inside the phone's keystore, gone after an uninstall), and the
     *  Ahangify account (in the secrets block). */
    static final String[] PREF_FILES = {"parekoy", "parekoy_proxy", "parekoy_ui", "background", "MainActivity"};

    /** Keys that are about this install, not the owner's choices: never backed up, never replaced. */
    static boolean skipKey(String file, String key) {
        switch (file) {
            case "parekoy": return key.equals("ytdlp_version");
            case "parekoy_proxy": return key.equals("pass");      // in the secrets block
            case "background": return key.equals("running") || key.equals("restores");
            default: return false;
        }
    }

    // ------------------------------------------------------------------ errors

    static class BackupException extends Exception {
        final int res;
        final String detail;
        BackupException(int res, String detail) { super(detail); this.res = res; this.detail = detail; }
        String text(Context c) { return detail == null ? c.getString(res) : c.getString(res, detail); }
    }

    static final class NoAccess extends BackupException { NoAccess() { super(R.string.br_no_access, null); } }
    static final class WrongPassword extends BackupException { WrongPassword() { super(R.string.br_wrong_password, null); } }

    // ------------------------------------------------------------------ where

    /** Parekoy/backup in shared storage, or null when the app may not use the Parekoy folder. */
    static File folder(Context c) {
        if (!Storage.hasAccess(c)) return null;
        return new File(Storage.sharedRoot(), FOLDER);
    }

    /** The folder as the owner sees it in a file manager. */
    static String shownPath() { return new File("Parekoy", FOLDER).getPath(); }

    // ------------------------------------------------------------------ backup

    static final class Made {
        File file;
        int servers, playlists, files;
        boolean secrets;
        List<String> leftOut = new ArrayList<>();
    }

    /** Writes a new backup file and returns what went in. password: "" or null keeps passwords out. */
    static Made backup(Context c, String password) throws BackupException {
        File dir = folder(c);
        if (dir == null) throw new NoAccess();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new BackupException(R.string.br_cant_write, dir.getPath());
        Made m = new Made();
        long now = System.currentTimeMillis();
        try {
            JSONObject root = build(c, password, now, m);
            File f = newFile(dir, now);
            File tmp = new File(dir, f.getName() + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(root.toString(1).getBytes(StandardCharsets.UTF_8));
                o.getFD().sync();
            }
            if (!tmp.renameTo(f)) { tmp.delete(); throw new IOException("rename failed"); }
            m.file = f;
            return m;
        } catch (BackupException e) {
            throw e;
        } catch (Exception e) {
            throw new BackupException(R.string.br_cant_write, dir.getPath() + " (" + e.getMessage() + ")");
        }
    }

    static File newFile(File dir, long now) {
        String base = new SimpleDateFormat("'Parekoy-backup-'yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date(now));
        File f = new File(dir, base + ".json");
        for (int i = 2; f.exists(); i++) f = new File(dir, base + "-" + i + ".json");
        return f;
    }

    static JSONObject build(Context c, String password, long now, Made m) throws Exception {
        return build(c, password, now, m, false);
    }

    /**
     * 2.20.7: plainSecrets keeps the passwords and keys in the backup as they are, with no
     * password of its own. It is for the Google Drive backup only: that file lives in the user's
     * own private Drive folder, so it can carry everything the file backup used to carry.
     */
    static JSONObject build(Context c, String password, long now, Made m, boolean plainSecrets) throws Exception {
        JSONObject root = new JSONObject();
        root.put("format", FORMAT);
        root.put("formatVersion", FORMAT_VERSION);
        root.put("created", now);
        String ver = "";
        int code = 0;
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            ver = pi.versionName;
            code = pi.versionCode;
        } catch (Exception ignored) { }
        root.put("appVersion", ver == null ? "" : ver);
        root.put("appVersionCode", code);

        JSONObject secrets = new JSONObject();
        JSONObject serverSecrets = new JSONObject();

        JSONObject prefs = new JSONObject();
        for (String name : PREF_FILES) {
            JSONObject one = new JSONObject();
            for (Map.Entry<String, ?> e : c.getSharedPreferences(name, Context.MODE_PRIVATE).getAll().entrySet()) {
                String k = e.getKey();
                if (skipKey(name, k) || e.getValue() == null) continue;
                Object v = e.getValue();
                if (name.equals("parekoy") && k.equals("servers")) v = stripServers(String.valueOf(v), serverSecrets, m);
                one.put(k, encode(v));
            }
            prefs.put(name, one);
        }
        root.put("prefs", prefs);
        if (serverSecrets.length() > 0) secrets.put("servers", serverSecrets);

        String proxyPass = c.getSharedPreferences("parekoy_proxy", Context.MODE_PRIVATE).getString("pass", "");
        if (!proxyPass.isEmpty()) secrets.put("proxy_pass", proxyPass);
        SharedPreferences ah = c.getSharedPreferences("parekoy_ahangify", Context.MODE_PRIVATE);
        if (!ah.getAll().isEmpty()) {
            JSONObject a = new JSONObject();
            for (String k : new String[]{"user", "pass", "name", "cookies"}) a.put(k, ah.getString(k, ""));
            if (!a.optString("user").isEmpty() || !a.optString("cookies").isEmpty()) secrets.put("ahangify", a);
        }
        String gem = "";
        try { gem = GeminiKeyStore.load(c); } catch (Throwable ignored) { }
        try { secrets.put("gemini_voice", GeminiKeyStore.voice(c)); } catch (Throwable ignored) { }
        if (gem != null && !gem.isEmpty()) secrets.put("gemini_key", gem);
        File ck = CookiesTxt.file(c);
        if (ck.isFile() && ck.length() <= MAX_FILE) secrets.put("cookies_txt", new String(read(ck), StandardCharsets.UTF_8));
        // the email (Gmail app password, SMTP) and Telegram settings: they hold passwords
        File gs = globalSettings(c);
        if (gs.isFile() && gs.length() <= MAX_FILE) secrets.put("global_settings_json", new String(read(gs), StandardCharsets.UTF_8));

        if (secrets.length() > 0) {
            if (plainSecrets) {
                root.put("secretsPlain", secrets);
                m.secrets = true;
            } else if (password != null && !password.isEmpty()) {
                root.put("secrets", encrypt(secrets.toString(), password));
                m.secrets = true;
            } else {
                for (Iterator<String> it = secrets.keys(); it.hasNext(); ) m.leftOut.add(it.next());
                root.put("secretsLeftOut", new JSONArray(m.leftOut));
            }
        }

        JSONObject files = new JSONObject();
        addFiles(files, "playlist", Storage.playlistDir(c), ".json", null, m);
        m.playlists = files.length();
        File lang = Lang.folder(c);
        if (lang != null) addFiles(files, "language", lang, ".txt", "template.txt", m);
        File shared = Storage.sharedRoot();
        File[] roots = {shared, Storage.appRoot(c)};
        for (File r : roots) {
            File[] list = r.listFiles();
            if (list == null) continue;
            for (File f : list) {
                String n = f.getName();
                if (f.isFile() && n.toLowerCase(Locale.ROOT).startsWith("filter") && n.toLowerCase(Locale.ROOT).endsWith(".txt")
                        && f.length() <= MAX_FILE && !files.has("root/" + n)) {
                    files.put("root/" + n, Base64.encodeToString(read(f), Base64.NO_WRAP));
                }
            }
        }
        // where each bot was in its song and queue, for Resume after a restart
        addFiles(files, "resume", new File(c.getFilesDir(), "resume"), ".json", null, m);
        m.files = files.length();
        root.put("files", files);
        return root;
    }

    /** The servers list with the passwords taken out (into secrets). */
    private static String stripServers(String json, JSONObject secrets, Made m) throws JSONException {
        JSONArray a;
        try { a = new JSONArray(json); } catch (JSONException e) { return json; }
        for (int i = 0; i < a.length(); i++) {
            JSONObject s = a.getJSONObject(i);
            String pw = s.optString("password", ""), cpw = s.optString("channelPassword", "");
            if (!pw.isEmpty() || !cpw.isEmpty()) {
                JSONObject x = new JSONObject();
                x.put("password", pw);
                x.put("channelPassword", cpw);
                secrets.put(s.optString("id", "#" + i), x);
            }
            s.put("password", "");
            s.put("channelPassword", "");
        }
        m.servers = a.length();
        return a.toString();
    }

    private static void addFiles(JSONObject out, String kind, File dir, String ext, String skip, Made m) throws Exception {
        File[] list = dir == null ? null : dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            String n = f.getName();
            if (!f.isFile() || !n.toLowerCase(Locale.ROOT).endsWith(ext) || n.equals(skip) || f.length() > MAX_FILE) continue;
            out.put(kind + "/" + n, Base64.encodeToString(read(f), Base64.NO_WRAP));
        }
    }

    private static JSONObject encode(Object v) throws JSONException {
        JSONObject o = new JSONObject();
        if (v instanceof Boolean) o.put("t", "b");
        else if (v instanceof Integer) o.put("t", "i");
        else if (v instanceof Long) o.put("t", "l");
        else if (v instanceof Float) { o.put("t", "f"); o.put("v", ((Float) v).doubleValue()); return o; }
        else if (v instanceof Set) {
            o.put("t", "set");
            JSONArray a = new JSONArray();
            for (Object x : (Set<?>) v) a.put(String.valueOf(x));
            o.put("v", a);
            return o;
        } else { o.put("t", "s"); o.put("v", String.valueOf(v)); return o; }
        o.put("v", v);
        return o;
    }

    private static void put(SharedPreferences.Editor ed, String k, JSONObject o) throws JSONException {
        String t = o.getString("t");
        switch (t) {
            case "b": ed.putBoolean(k, o.getBoolean("v")); break;
            case "i": ed.putInt(k, o.getInt("v")); break;
            case "l": ed.putLong(k, o.getLong("v")); break;
            case "f": ed.putFloat(k, (float) o.getDouble("v")); break;
            case "set": {
                Set<String> s = new HashSet<>();
                JSONArray a = o.getJSONArray("v");
                for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
                ed.putStringSet(k, s);
                break;
            }
            default: ed.putString(k, o.getString("v"));
        }
    }

    // ------------------------------------------------------------------ encryption

    static JSONObject encrypt(String text, String password) throws Exception {
        SecureRandom r = new SecureRandom();
        byte[] salt = new byte[16], iv = new byte[12];
        r.nextBytes(salt);
        r.nextBytes(iv);
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS, ""), new GCMParameterSpec(128, iv));
        JSONObject o = new JSONObject();
        o.put("cipher", "AES-256-GCM");
        o.put("kdf", "PBKDF2WithHmacSHA1");
        o.put("iterations", ITERATIONS);
        o.put("salt", Base64.encodeToString(salt, Base64.NO_WRAP));
        o.put("iv", Base64.encodeToString(iv, Base64.NO_WRAP));
        o.put("data", Base64.encodeToString(ci.doFinal(text.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP));
        return o;
    }

    static String decrypt(JSONObject o, String password) throws BackupException {
        try {
            byte[] salt = Base64.decode(o.getString("salt"), Base64.NO_WRAP);
            byte[] iv = Base64.decode(o.getString("iv"), Base64.NO_WRAP);
            byte[] data = Base64.decode(o.getString("data"), Base64.NO_WRAP);
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.DECRYPT_MODE, key(password, salt, o.optInt("iterations", ITERATIONS), o.optString("kdf", "")),
                    new GCMParameterSpec(128, iv));
            return new String(ci.doFinal(data), StandardCharsets.UTF_8);
        } catch (javax.crypto.AEADBadTagException e) {
            throw new WrongPassword();
        } catch (JSONException | IllegalArgumentException e) {
            throw new BackupException(R.string.br_corrupt, e.getMessage());
        } catch (Exception e) {
            // some phones report a wrong key as a plain BadPaddingException / GeneralSecurityException
            throw new WrongPassword();
        }
    }

    private static SecretKeySpec key(String password, byte[] salt, int iterations, String kdf) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
        // PBKDF2 with SHA-1 is on every Android from 7 (SHA-256 only from 8)
        byte[] k = SecretKeyFactory.getInstance(kdf.isEmpty() ? "PBKDF2WithHmacSHA1" : kdf).generateSecret(spec).getEncoded();
        spec.clearPassword();
        return new SecretKeySpec(k, "AES");
    }

    // ------------------------------------------------------------------ list

    static final class Entry {
        File file;
        long created;
        String appVersion = "";
        boolean secrets;
        int servers;
    }

    static final class Found {
        final List<Entry> backups = new ArrayList<>();
        final List<String> unreadable = new ArrayList<>();
    }

    /** Every backup in Parekoy/backup, newest first. Files that aren't Parekoy backups (or are
     *  damaged) are counted in unreadable, by name. */
    static Found list(Context c) throws BackupException {
        File dir = folder(c);
        if (dir == null) throw new NoAccess();
        Found out = new Found();
        File[] files = dir.listFiles();
        if (files == null) return out;
        for (File f : files) {
            String n = f.getName();
            if (!f.isFile() || !n.toLowerCase(Locale.ROOT).endsWith(".json")) continue;
            try {
                JSONObject o = load(f);
                Entry e = new Entry();
                e.file = f;
                e.created = o.optLong("created", f.lastModified());
                e.appVersion = o.optString("appVersion", "");
                e.secrets = o.optJSONObject("secrets") != null;
                JSONObject p = o.optJSONObject("prefs");
                JSONObject s = p == null ? null : p.optJSONObject("parekoy");
                JSONObject sv = s == null ? null : s.optJSONObject("servers");
                if (sv != null) try { e.servers = new JSONArray(sv.optString("v", "[]")).length(); } catch (JSONException ignored) { }
                out.backups.add(e);
            } catch (Exception ex) {
                out.unreadable.add(n);
            }
        }
        Collections.sort(out.backups, (a, b) -> Long.compare(b.created, a.created));
        Collections.sort(out.unreadable);
        return out;
    }

    /** Reads a backup file and checks it is one this version can restore. */
    static JSONObject load(File f) throws BackupException {
        if (f.length() > MAX_BACKUP) throw new BackupException(R.string.br_corrupt, f.getName());
        JSONObject o;
        try {
            o = new JSONObject(new String(read(f), StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new BackupException(R.string.br_corrupt, f.getName());
        }
        if (!FORMAT.equals(o.optString("format")) || o.optJSONObject("prefs") == null)
            throw new BackupException(R.string.br_corrupt, f.getName());
        if (o.optInt("formatVersion", 0) > FORMAT_VERSION)
            throw new BackupException(R.string.br_too_new, o.optString("appVersion", "?"));
        if (o.optInt("formatVersion", 0) < 1) throw new BackupException(R.string.br_corrupt, f.getName());
        return o;
    }

    // ------------------------------------------------------------------ restore

    static final class Restored {
        int servers, files;
        boolean secrets;
        boolean languageChanged;
    }

    /**
     * Puts everything in the backup back and applies it. Checks the whole file (and the password)
     * first, so a damaged file or a wrong password changes nothing. password "" or null: restores
     * everything except the passwords and keys, and keeps the ones this phone already has for the
     * same servers. Stop the bots first; the caller starts them again.
     */
    static Restored restore(Context c, File f, String password) throws BackupException {
        JSONObject o = load(f);
        JSONObject secrets = null;
        JSONObject enc = o.optJSONObject("secrets");
        if (enc != null && password != null && !password.isEmpty()) {
            try { secrets = new JSONObject(decrypt(enc, password)); }
            catch (JSONException e) { throw new WrongPassword(); }
        }
        // 2.20.7: a Google Drive backup keeps them as they are, in the user's own private folder
        JSONObject plain = o.optJSONObject("secretsPlain");
        if (secrets == null && plain != null) secrets = plain;
        // check everything before changing anything
        JSONObject prefs = o.optJSONObject("prefs");
        JSONObject files = o.optJSONObject("files");
        Map<String, byte[]> decoded = new HashMap<>();
        try {
            for (Iterator<String> it = prefs.keys(); it.hasNext(); ) {
                String name = it.next();
                JSONObject one = prefs.getJSONObject(name);
                for (Iterator<String> k = one.keys(); k.hasNext(); ) {
                    JSONObject v = one.getJSONObject(k.next());
                    v.getString("t");
                    if (!v.has("v")) throw new JSONException("missing");
                }
            }
            if (files != null) for (Iterator<String> it = files.keys(); it.hasNext(); ) {
                String k = it.next();
                decoded.put(k, Base64.decode(files.getString(k), Base64.NO_WRAP));
            }
        } catch (Exception e) {
            throw new BackupException(R.string.br_corrupt, f.getName());
        }

        Restored r = new Restored();
        String oldLang = Lang.chosen(c);
        Map<String, String[]> oldPw = new HashMap<>();
        for (ServerProfile p : ServerStore.load(c)) oldPw.put(p.id, new String[]{p.password, p.channelPassword});
        JSONObject serverSecrets = secrets == null ? null : secrets.optJSONObject("servers");

        try {
            for (String name : PREF_FILES) {
                JSONObject one = prefs.optJSONObject(name);
                if (one == null) continue;   // a file an older backup didn't have: left as it is
                SharedPreferences sp = c.getSharedPreferences(name, Context.MODE_PRIVATE);
                SharedPreferences.Editor ed = sp.edit();
                for (String k : sp.getAll().keySet()) if (!skipKey(name, k)) ed.remove(k);
                for (Iterator<String> it = one.keys(); it.hasNext(); ) {
                    String k = it.next();
                    if (skipKey(name, k)) continue;
                    JSONObject v = one.getJSONObject(k);
                    if (name.equals("parekoy") && k.equals("servers")) {
                        String merged = mergeServers(v.getString("v"), serverSecrets, oldPw, r);
                        ed.putString(k, merged);
                    } else {
                        put(ed, k, v);
                    }
                }
                ed.commit();
            }
            if (secrets != null) {
                r.secrets = true;
                if (secrets.has("proxy_pass"))
                    c.getSharedPreferences("parekoy_proxy", Context.MODE_PRIVATE).edit().putString("pass", secrets.getString("proxy_pass")).commit();
                JSONObject a = secrets.optJSONObject("ahangify");
                if (a != null) {
                    SharedPreferences.Editor ed = c.getSharedPreferences("parekoy_ahangify", Context.MODE_PRIVATE).edit();
                    for (String k : new String[]{"user", "pass", "name", "cookies"}) ed.putString(k, a.optString(k, ""));
                    ed.commit();
                }
                if (secrets.has("gemini_key")) GeminiKeyStore.save(c, secrets.getString("gemini_key"));
                if (secrets.has("gemini_voice")) GeminiKeyStore.saveVoice(c, secrets.getString("gemini_voice"));
                if (secrets.has("global_settings_json")) {
                    File gs = globalSettings(c);
                    gs.getParentFile().mkdirs();
                    write(gs, secrets.getString("global_settings_json").getBytes(StandardCharsets.UTF_8));
                }
                if (secrets.has("cookies_txt")) {
                    String t = CookiesTxt.normalize(secrets.getString("cookies_txt").getBytes(StandardCharsets.UTF_8));
                    if (t != null) CookiesTxt.save(CookiesTxt.file(c), t);
                }
            }
            // files: playlists, translations, filter.txt (same name: replaced; other files stay)
            File playlists = Storage.playlistDir(c);
            File lang = Lang.folder(c);
            File root = Storage.hasAccess(c) ? Storage.sharedRoot() : Storage.appRoot(c);
            for (Map.Entry<String, byte[]> e : decoded.entrySet()) {
                String k = e.getKey();
                int slash = k.indexOf('/');
                if (slash < 0) continue;
                String kind = k.substring(0, slash), name = k.substring(slash + 1);
                if (!safeName(name)) continue;
                File dir = kind.equals("playlist") ? playlists : kind.equals("language") ? lang : kind.equals("root") ? root
                        : kind.equals("resume") ? new File(c.getFilesDir(), "resume") : null;
                if (dir == null) continue;
                dir.mkdirs();
                write(new File(dir, name), e.getValue());
                r.files++;
            }
        } catch (Exception e) {
            throw new BackupException(R.string.br_restore_failed, String.valueOf(e.getMessage()));
        }
        apply(c);
        r.languageChanged = !oldLang.equals(Lang.chosen(c));
        return r;
    }

    private static String mergeServers(String json, JSONObject secrets, Map<String, String[]> old, Restored r) throws JSONException {
        JSONArray a = new JSONArray(json);
        for (int i = 0; i < a.length(); i++) {
            JSONObject s = a.getJSONObject(i);
            String id = s.optString("id", "#" + i);
            JSONObject x = secrets == null ? null : secrets.optJSONObject(id);
            if (x != null) {
                s.put("password", x.optString("password", ""));
                s.put("channelPassword", x.optString("channelPassword", ""));
            } else if (secrets == null && old.containsKey(id)) {
                // no password given: keep what this phone already has for the same server
                s.put("password", old.get(id)[0]);
                s.put("channelPassword", old.get(id)[1]);
            }
        }
        r.servers = a.length();
        return a.toString();
    }

    /** The bots' global_settings.json (email and Telegram settings), beside the playlist folder. */
    static File globalSettings(Context c) {
        return new File(Storage.playlistDir(c).getParentFile(), "global_settings.json");
    }

    static boolean safeName(String n) {
        return !n.isEmpty() && !n.contains("/") && !n.contains("\\") && !n.equals(".") && !n.equals("..") && n.indexOf('\0') < 0;
    }

    /** Makes the running app use what was just restored (the bots read the rest when they start). */
    static void apply(Context c) {
        try {
            Equalizer.set(Equalizer.Settings.fromJson(c.getSharedPreferences(EqStore.PREFS, Context.MODE_PRIVATE)
                    .getString(EqStore.KEY, "")));
        } catch (Throwable ignored) { }
        try { ProxyBridge.configure(ProxyStore.load(c)); } catch (Throwable ignored) { }
        try { AhangifyStore.apply(c); } catch (Throwable ignored) { }
        try { GeminiKeyStore.apply(c); } catch (Throwable ignored) { }
        try { Lang.loadFolder(c); Lang.refresh(); } catch (Throwable ignored) { }
    }

    // ------------------------------------------------------------------ files

    static byte[] read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static void write(File f, byte[] data) throws IOException {
        File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(data); }
        if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) { tmp.delete(); throw new IOException("can't write " + f); } }
    }
}
