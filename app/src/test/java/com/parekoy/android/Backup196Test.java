package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.ListView;

import androidx.test.core.app.ApplicationProvider;

import com.parekoy.bot.Equalizer;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowEnvironment;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;

/**
 * 1.9.6: More options, Backup and Restore. Fails when a setting, server, playlist or file doesn't
 * come back after backup then restore (also into a wiped app, as after an uninstall), a password is
 * written as plain text, a wrong password or a damaged file changes anything, an empty folder isn't
 * reported, the list isn't newest first, or a newer format isn't refused.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29)   // Android 7 to 10: the storage permission; 11+ uses all files access, the same hasAccess()
public class Backup196Test {

    Context ctx;
    File ext;

    @Before
    public void setUp() throws Exception {
        ctx = ApplicationProvider.getApplicationContext();
        ext = Files.createTempDirectory("sdcard").toFile();
        ShadowEnvironment.setExternalStorageDirectory(ext.toPath());
        Shadows.shadowOf((android.app.Application) ctx).grantPermissions(android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
                android.Manifest.permission.READ_EXTERNAL_STORAGE);
        ctx.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).edit().putBoolean("asked_storage", true).commit();
        Field f = BotManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        BackupActivity.runInline = false;
    }

    @After
    public void tearDown() {
        BackupActivity.runInline = false;
        Lang.choose(ctx, "");
        Lang.refresh();
    }

    static void write(File f, String text) throws Exception {
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(text.getBytes(StandardCharsets.UTF_8)); }
    }

    static String read(File f) throws Exception { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }

    ServerProfile server(String id, String name, String pw) {
        ServerProfile p = new ServerProfile();
        p.id = id;
        p.name = name;
        p.host = name.toLowerCase() + ".example";
        p.password = pw;
        p.channelPassword = "ch-" + pw;
        return p;
    }

    /** Fills every kind of data the app keeps. */
    void fill() throws Exception {
        ServerStore.put(ctx, server("s1", "Alpha", "secretA"));
        ServerStore.put(ctx, server("s2", "Beta", "secretB"));
        Equalizer.Settings eq = Equalizer.Settings.fromJson("");
        eq.customLevels[0] = 7; eq.atmosLevel = 77;
        EqStore.save(ctx, eq);
        ctx.getSharedPreferences("parekoy", Context.MODE_PRIVATE).edit()
                .putString("ytdlp_channel", "nightly").putString("ytdlp_version", "2026.01.01").commit();
        ctx.getSharedPreferences("parekoy_proxy", Context.MODE_PRIVATE).edit()
                .putBoolean("on", true).putString("host", "proxy.example").putInt("port", 8080)
                .putString("user", "puser").putString("pass", "proxypass").commit();
        ctx.getSharedPreferences("parekoy_ui", Context.MODE_PRIVATE).edit().putBoolean("unlocked_test", true)
                .putLong("some_long", 123456789012L).putFloat("some_float", 1.5f).commit();
        HashSet<String> set = new HashSet<>();
        set.add("s1");
        ctx.getSharedPreferences("background", Context.MODE_PRIVATE).edit().putStringSet("running", set)
                .putBoolean("keep", true).commit();
        ctx.getSharedPreferences("parekoy_ahangify", Context.MODE_PRIVATE).edit()
                .putString("user", "ahuser").putString("pass", "ahpass").putString("name", "Ah").commit();
        write(new File(Storage.playlistDir(ctx), "road trip.json"), "{\"songs\":[1,2,3]}");
        write(new File(Storage.sharedRoot(), "filter.txt"), "badword\n");
        write(new File(Storage.sharedRoot(), "global_settings.json"), "{\"gmail_app_password\":\"gmailpw\"}");
        write(new File(new File(ctx.getFilesDir(), "resume"), "s1.queue.json"), "[\"q\"]");
        write(CookiesTxt.file(ctx), "# Netscape HTTP Cookie File\n.youtube.com\tTRUE\t/\tTRUE\t0\tSID\tcookieval\n");
    }

    /** What an uninstall leaves: the Parekoy folder in shared storage, nothing else. */
    void wipeApp() throws Exception {
        for (String n : new String[]{"parekoy", "parekoy_proxy", "parekoy_ui", "background", "parekoy_ahangify", "parekoy_gemini"})
            ctx.getSharedPreferences(n, Context.MODE_PRIVATE).edit().clear().commit();
        deleteTree(new File(ctx.getFilesDir(), "resume"));
        CookiesTxt.file(ctx).delete();
        File[] in = Storage.sharedRoot().listFiles();
        for (File f : in) if (!f.getName().equals("backup")) deleteTree(f);
        Equalizer.set(Equalizer.Settings.fromJson(""));
    }

    static void deleteTree(File f) {
        File[] k = f.listFiles();
        if (k != null) for (File x : k) deleteTree(x);
        f.delete();
    }

    @Test
    public void backupThenRestoreIntoAWipedAppBringsEverythingBack() throws Exception {
        fill();
        Backup.Made m = Backup.backup(ctx, "pw123");
        assertTrue(m.file.isFile());
        assertEquals(new File(Storage.sharedRoot(), "backup"), m.file.getParentFile());
        assertTrue(m.file.getName().matches("Parekoy-backup-\\d{4}-\\d\\d-\\d\\d_\\d\\d-\\d\\d-\\d\\d\\.json"));
        assertEquals(2, m.servers);
        assertEquals(1, m.playlists);
        assertTrue(m.secrets);
        String raw = read(m.file);
        for (String secret : new String[]{"secretA", "secretB", "ch-secretA", "proxypass", "ahpass", "gmailpw", "cookieval"})
            assertFalse("plain text: " + secret, raw.contains(secret));
        assertFalse(raw.contains("ytdlp_version"));

        wipeApp();
        assertTrue(ServerStore.load(ctx).isEmpty());

        Backup.Restored r = Backup.restore(ctx, m.file, "pw123");
        assertEquals(2, r.servers);
        assertTrue(r.secrets);
        List<ServerProfile> list = ServerStore.load(ctx);
        assertEquals(2, list.size());
        assertEquals("secretA", ServerStore.get(ctx, "s1").password);
        assertEquals("ch-secretB", ServerStore.get(ctx, "s2").channelPassword);
        assertEquals("beta.example", ServerStore.get(ctx, "s2").host);
        assertEquals(7, Equalizer.get().customLevels[0], 0.001);
        assertEquals(77, Equalizer.get().atmosLevel);
        SharedPreferences p = ctx.getSharedPreferences("parekoy", Context.MODE_PRIVATE);
        assertEquals("nightly", p.getString("ytdlp_channel", ""));
        SharedPreferences px = ctx.getSharedPreferences("parekoy_proxy", Context.MODE_PRIVATE);
        assertTrue(px.getBoolean("on", false));
        assertEquals(8080, px.getInt("port", 0));
        assertEquals("proxypass", px.getString("pass", ""));
        SharedPreferences ui = ctx.getSharedPreferences("parekoy_ui", Context.MODE_PRIVATE);
        assertTrue(ui.getBoolean("unlocked_test", false));
        assertEquals(123456789012L, ui.getLong("some_long", 0));
        assertEquals(1.5f, ui.getFloat("some_float", 0), 0.0001);
        SharedPreferences bg = ctx.getSharedPreferences("background", Context.MODE_PRIVATE);
        assertTrue(bg.getBoolean("keep", false));
        assertFalse("which bots ran is about the old install", bg.contains("running"));
        assertEquals("ahpass", ctx.getSharedPreferences("parekoy_ahangify", Context.MODE_PRIVATE).getString("pass", ""));
        assertEquals("{\"songs\":[1,2,3]}", read(new File(Storage.playlistDir(ctx), "road trip.json")));
        assertEquals("badword\n", read(new File(Storage.sharedRoot(), "filter.txt")));
        assertTrue(read(new File(Storage.sharedRoot(), "global_settings.json")).contains("gmailpw"));
        assertEquals("[\"q\"]", read(new File(new File(ctx.getFilesDir(), "resume"), "s1.queue.json")));
        assertTrue(read(CookiesTxt.file(ctx)).contains("cookieval"));
    }

    @Test
    public void withoutAPasswordTheSecretsAreLeftOutAndThePhonesOwnAreKept() throws Exception {
        fill();
        Backup.Made m = Backup.backup(ctx, "");
        assertFalse(m.secrets);
        assertTrue(m.leftOut.contains("servers"));
        String raw = read(m.file);
        assertFalse(raw.contains("secretA"));
        assertFalse(raw.contains("proxypass"));
        assertNull(new JSONObject(raw).optJSONObject("secrets"));
        // change a setting, then restore: the setting comes back, the phone's password stays
        ctx.getSharedPreferences("parekoy", Context.MODE_PRIVATE).edit().putString("ytdlp_channel", "stable").commit();
        Backup.restore(ctx, m.file, "");
        assertEquals("nightly", ctx.getSharedPreferences("parekoy", Context.MODE_PRIVATE).getString("ytdlp_channel", ""));
        assertEquals("secretA", ServerStore.get(ctx, "s1").password);
        assertEquals("proxypass", ctx.getSharedPreferences("parekoy_proxy", Context.MODE_PRIVATE).getString("pass", ""));
    }

    @Test
    public void aWrongPasswordChangesNothing() throws Exception {
        fill();
        Backup.Made m = Backup.backup(ctx, "right");
        ServerStore.put(ctx, server("s3", "Gamma", "g"));
        try {
            Backup.restore(ctx, m.file, "wrong");
            fail();
        } catch (Backup.WrongPassword expected) { }
        assertEquals(3, ServerStore.load(ctx).size());
    }

    @Test
    public void emptyFolderSaysThereAreNoBackups() throws Exception {
        Backup.Found f = Backup.list(ctx);
        assertTrue(f.backups.isEmpty());
        assertTrue(f.unreadable.isEmpty());

        BackupActivity a = Robolectric.buildActivity(BackupActivity.class).setup().get();
        BackupActivity.runInline = true;
        a.doRestore();
        ShadowLooper.idleMainLooper();
        String said = a.result.getText().toString();
        assertTrue(said, said.startsWith("No backups found in "));
        assertTrue(said, said.contains("Parekoy/backup"));
    }

    @Test
    public void aCorruptFileIsSkippedInTheListAndChangesNothing() throws Exception {
        fill();
        File dir = new File(Storage.sharedRoot(), "backup");
        File bad = new File(dir, "Parekoy-backup-2026-01-01_00-00-00.json");
        write(bad, "{\"format\":\"parekoy-backup\",\"formatVersion\":1,\"prefs\":{\"parek");   // cut off
        write(new File(dir, "notes.json"), "{\"hello\":1}");                                      // not a backup
        Backup.Found f = Backup.list(ctx);
        assertTrue(f.backups.isEmpty());
        assertEquals(2, f.unreadable.size());
        try {
            Backup.restore(ctx, bad, "");
            fail();
        } catch (Backup.BackupException e) {
            assertEquals(R.string.br_corrupt, e.res);
        }
        // a backup whose values are damaged is refused before anything is written
        Backup.Made m = Backup.backup(ctx, "");
        JSONObject o = new JSONObject(read(m.file));
        o.getJSONObject("files").put("playlist/x.json", "%%% not base64 %%%");
        o.getJSONObject("prefs").getJSONObject("parekoy_ui").put("broken", new JSONObject().put("t", "b"));
        write(m.file, o.toString());
        ServerStore.put(ctx, server("s3", "Gamma", "g"));
        try {
            Backup.restore(ctx, m.file, "");
            fail();
        } catch (Backup.BackupException e) {
            assertEquals(R.string.br_corrupt, e.res);
        }
        assertEquals(3, ServerStore.load(ctx).size());
        assertFalse(new File(Storage.playlistDir(ctx), "x.json").exists());
    }

    @Test
    public void aNewerFormatIsRefused() throws Exception {
        Backup.Made m = Backup.backup(ctx, "");
        JSONObject o = new JSONObject(read(m.file));
        o.put("formatVersion", Backup.FORMAT_VERSION + 1);
        o.put("appVersion", "3.0");
        write(m.file, o.toString());
        try {
            Backup.load(m.file);
            fail();
        } catch (Backup.BackupException e) {
            assertEquals(R.string.br_too_new, e.res);
        }
    }

    @Test
    public void listIsNewestFirstAndFileNamesDontClash() throws Exception {
        Backup.Made a = Backup.backup(ctx, "");
        Backup.Made b = Backup.backup(ctx, "");
        assertFalse(a.file.equals(b.file));
        JSONObject old = new JSONObject(read(a.file));
        old.put("created", old.getLong("created") - 86400000L);
        write(a.file, old.toString());
        List<Backup.Entry> list = Backup.list(ctx).backups;
        assertEquals(2, list.size());
        assertEquals(b.file, list.get(0).file);
        assertEquals(a.file, list.get(1).file);
    }

    @Test
    public void unsafeFileNamesInABackupAreNotWritten() throws Exception {
        Backup.Made m = Backup.backup(ctx, "");
        JSONObject o = new JSONObject(read(m.file));
        o.getJSONObject("files").put("playlist/../../evil.json", android.util.Base64.encodeToString("x".getBytes(), android.util.Base64.NO_WRAP));
        write(m.file, o.toString());
        Backup.restore(ctx, m.file, "");
        assertFalse(new File(Storage.sharedRoot(), "evil.json").exists());
        assertFalse(new File(ext, "evil.json").exists());
    }

    @Test
    public void withoutFileAccessItSaysSo() throws Exception {
        Shadows.shadowOf((android.app.Application) ctx).denyPermissions(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
        try {
            Backup.backup(ctx, "");
            fail();
        } catch (Backup.NoAccess expected) { }
        try {
            Backup.list(ctx);
            fail();
        } catch (Backup.NoAccess expected) { }
    }

    @Test
    public void screenBackupThenRestoreThroughTheList() throws Exception {
        fill();
        BackupActivity a = Robolectric.buildActivity(BackupActivity.class).setup().get();
        BackupActivity.runInline = true;
        assertEquals("Backup and Restore", a.getTitle().toString());
        a.doBackup();
        String said = a.result.getText().toString();
        assertTrue(said, said.startsWith("Backup saved: Parekoy-backup-"));
        assertTrue(said, said.contains("It has 2 servers and 1 playlists."));
        assertTrue(said, said.contains("left out"));
        ServerStore.put(ctx, server("s3", "Gamma", "g"));

        a.doRestore();
        ShadowLooper.idleMainLooper();
        AlertDialog d = a.lastDialog;
        assertNotNull(d);
        ListView lv = d.getListView();
        assertEquals(1, lv.getAdapter().getCount());
        assertTrue(lv.getAdapter().getItem(0).toString().contains("2 servers"));
        Shadows.shadowOf(lv).performItemClick(0);
        ShadowLooper.idleMainLooper();
        a.lastDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        said = a.result.getText().toString();
        assertTrue(said, said.startsWith("Restored the backup from "));
        assertEquals(2, ServerStore.load(ctx).size());
    }

    @Test
    public void moreOptionsHasBackupAndRestore() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }
        a.showMoreOptions();
        ShadowLooper.idleMainLooper();
        ListView lv = a.moreDialog.getListView();
        // 2.20.0: Send feedback and Co-developers are after Backup and Restore now
        int at = 10;
        assertEquals("Backup and Restore", lv.getAdapter().getItem(at).toString());
        Shadows.shadowOf(a.moreDialog).clickOnItem(at);
        ShadowLooper.idleMainLooper();
        android.content.Intent i = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(i);
        assertEquals(BackupActivity.class.getName(), i.getComponent().getClassName());
    }

    @Test
    public void helpAndEnglishFileMentionIt() throws Exception {
        java.lang.reflect.Method m = com.parekoy.bot.ParekoyBot.class.getDeclaredMethod("helpText");
        m.setAccessible(true);
        String h = (String) m.invoke(null);
        // 1.9.22: was pinned to "Parekoy Android 1.9.8", so it broke on every later version
        assertTrue(h.startsWith("Parekoy Android " + com.parekoy.bot.ParekoyBot.VERSION + "\n"));
        assertFalse(h.contains("New in 1.9.6: the bot's phone can back up everything"));
        java.lang.reflect.Method c = com.parekoy.bot.ParekoyBot.class.getDeclaredMethod("changelogText");
        c.setAccessible(true);
        String changelog = (String) c.invoke(null);
        assertTrue(changelog.contains("New in 1.9.6: the bot's phone can back up everything"));
        assertTrue(changelog.indexOf("New in 1.9.8") < changelog.indexOf("New in 1.9.7"));
        assertTrue(changelog.indexOf("New in 1.9.7") < changelog.indexOf("New in 1.9.6"));
        assertTrue(h.contains("ch or changes - show what's new and recent changes"));   // 1.9.22: the help spells out the alias
        int entries = 0, at = 0;
        while ((at = changelog.indexOf("New in ", at)) >= 0) { entries++; at += 7; }
        // 1.9.22: a hard count broke every time an entry was added. What it guards is that no old
        // entry was dropped, so it is a floor now.
        assertTrue("all What's New entries in ch (" + entries + ")", entries >= 22);
        String en;
        try (java.io.InputStream in = com.parekoy.bot.ParekoyBot.class.getResourceAsStream("/com/parekoy/bot/i18n/en.txt")) {
            en = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(en.contains("\nNew in 1.9.6: the bot's phone can back up everything"));
    }
}
