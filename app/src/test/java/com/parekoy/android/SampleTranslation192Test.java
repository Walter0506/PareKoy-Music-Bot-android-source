package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.parekoy.bot.I18n;
import com.parekoy.bot.YtDlpUpdater;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 1.9.2 (Elle's ask): a sample translation is put in the language folder, made from the template
 * with "ZZ " before every line, and picked. The Merge Server screen, the Update yt-dlp screen
 * and its messages ("Checking GitHub...", "already up to date"), and the Log screen must then
 * show it; a copied log stays in English. Fails on any English text left on those screens.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SampleTranslation192Test {

    Context ctx;
    File dir;

    @Before
    public void setUp() throws Exception {
        ctx = ApplicationProvider.getApplicationContext();
        java.nio.file.Path ext = Files.createTempDirectory("sdcard");
        org.robolectric.shadows.ShadowEnvironment.setExternalStorageDirectory(ext);
        ctx.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).edit().putBoolean("asked_storage", true).apply();
        Field f = BotManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        Extras.runningForTest = null;
        dir = Lang.folder(ctx);
        dir.mkdirs();
        for (File x : dir.listFiles()) x.delete();
        Lang.loadFolder(ctx);
        // the sample: the template with "ZZ " before every text
        I18n.writeTemplate(dir, "1.9.2", Lang.englishStrings(ctx));
        String t = new String(Files.readAllBytes(new File(dir, I18n.TEMPLATE).toPath()), StandardCharsets.UTF_8);
        StringBuilder zz = new StringBuilder("language.name = Zed\n");
        int n = 0;
        for (String line : t.split("\n")) {
            int eq = line.indexOf(" = ");
            if (line.startsWith("#") || eq < 0 || line.startsWith("language.")) continue;
            zz.append(line, 0, eq + 3).append("ZZ ").append(line.substring(eq + 3)).append('\n');
            n++;
        }
        assertTrue("lines in the sample: " + n, n > 1500);
        try (FileOutputStream o = new FileOutputStream(new File(dir, "zz.txt"))) {
            o.write(zz.toString().getBytes(StandardCharsets.UTF_8));
        }
        I18n.reload();
        Lang.loadFolder(ctx);
        Lang.choose(ctx, "zz");
        Lang.refresh();
        assertEquals("zz", Lang.code(ctx));
    }

    @After
    public void reset() {
        Lang.choose(ctx, "");
        for (File x : dir.listFiles()) x.delete();
        I18n.reload();
        Lang.refresh();
        Extras.runningForTest = null;
    }

    // a text with words in it must carry the sample's mark; numbers, names and versions need not
    static final Pattern WORDS = Pattern.compile(".*[A-Za-z]{3,}.*", Pattern.DOTALL);

    static void allTranslated(String where, List<String> texts) {
        List<String> english = new ArrayList<>();
        for (String s : texts) {
            if (s == null || s.trim().isEmpty() || !WORDS.matcher(s).matches()) continue;
            // Android's own back arrow: named by the phone in the phone's language, not by Parekoy
            if (s.equals("Navigate up")) continue;
            if (!s.contains("ZZ ")) english.add(s);
        }
        assertTrue(where + " still shows English: " + english, english.isEmpty());
    }

    @SuppressWarnings("unchecked")
    static <T extends View> List<T> find(View root, Class<T> c) {
        List<T> out = new ArrayList<>();
        if (c.isInstance(root)) out.add((T) root);
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(find(g.getChildAt(i), c));
        }
        return out;
    }

    /** Every text and TalkBack name on the screen, shown or not. */
    static List<String> everything(View root) {
        List<String> t = new ArrayList<>();
        for (View v : find(root, View.class)) {
            if (v instanceof TextView) t.add(((TextView) v).getText().toString());
            if (v.getContentDescription() != null) t.add(v.getContentDescription().toString());
        }
        return t;
    }

    static String title(AlertDialog d) { return String.valueOf(Shadows.shadowOf(d).getTitle()); }
    static String message(AlertDialog d) { return String.valueOf(Shadows.shadowOf(d).getMessage()); }

    @Test
    public void mergeServerUsesTheSample() {
        MergeActivity m = Robolectric.buildActivity(MergeActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        List<String> t = new ArrayList<>();
        t.add(m.getTitle().toString());
        AlertDialog note = m.lastDialog;
        t.add(title(note));
        t.add(message(note));
        t.add(note.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
        note.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        m.controls.setVisibility(View.VISIBLE);
        t.addAll(everything(m.getWindow().getDecorView()));
        allTranslated("Merge Server", t);
        assertTrue(t.contains("ZZ Start Bridge"));
        assertTrue(t.contains("ZZ Stop Bridge"));
        assertTrue(t.toString(), t.contains("ZZ Bridge Volume is "
                + com.parekoy.bot.Premium.BRIDGE_DEFAULT_VOLUME + "%:"));
        assertTrue(t.contains("ZZ Mute Bridge \u2014 silence audio between the two bridged bots"));
        // Start Bridge with nothing chosen: its dialog too
        for (Button b : find(m.getWindow().getDecorView(), Button.class))
            if ("ZZ Start Bridge".contentEquals(b.getText())) b.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("ZZ Missing selection", title(m.lastDialog));
        assertEquals("ZZ Select two running servers (Server A and Server B).", message(m.lastDialog));
    }

    @Test
    public void updateYtDlpUsesTheSample() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        Method show = MainActivity.class.getDeclaredMethod("showUpdate");
        show.setAccessible(true);
        show.invoke(a);
        ShadowLooper.idleMainLooper();
        AlertDialog d = (AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertNotNull(d);
        List<String> t = new ArrayList<>();
        t.add(title(d));
        t.add(d.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
        t.addAll(everything(d.getWindow().getDecorView()));
        allTranslated("Update yt-dlp", t);
        assertTrue(t.toString(), a.ytDlpStable.getText().toString().startsWith("ZZ "));
        assertTrue(a.ytDlpNightly.getText().toString().startsWith("ZZ "));
        assertTrue(a.ytDlpCheck.getText().toString().startsWith("ZZ "));
        // "Checking GitHub..." comes from BotManager with the app's own context (English in 1.9.1)
        String checking = Lang.str(ctx.getApplicationContext(), R.string.ytdlp_checking);
        assertEquals("ZZ Checking GitHub for the newest yt-dlp\u2026", checking);
        // "already up to date (version, channel)" was built in English in 1.9.1
        YtDlpUpdater.Outcome o = outcome(YtDlpUpdater.Kind.UP_TO_DATE, "2025.11.12.232901", "2025.11.12.232901");
        o.channel = YtDlpUpdater.Channel.NIGHTLY;
        String msg = o.message(Lang::fmt, a.getString(R.string.ytdlp_nightly));
        assertTrue(msg, msg.startsWith("ZZ yt-dlp is already up to date (version 2025.11.12.232901, ZZ "));
        YtDlpUpdater.Outcome up = outcome(YtDlpUpdater.Kind.UPDATED, "2025.10.22", "2025.11.12");
        msg = up.message(Lang::fmt, a.getString(R.string.ytdlp_stable));
        assertTrue(msg, msg.startsWith("ZZ Updated yt-dlp from 2025.10.22 to 2025.11.12 (ZZ "));
        // the log keeps English
        assertEquals("yt-dlp is already up to date (version 2025.11.12.232901, Nightly channel).", o.message());
    }

    static YtDlpUpdater.Outcome outcome(YtDlpUpdater.Kind k, String from, String to) throws Exception {
        Constructor<YtDlpUpdater.Outcome> c = YtDlpUpdater.Outcome.class.getDeclaredConstructor(
                YtDlpUpdater.Kind.class, String.class, String.class, String.class);
        c.setAccessible(true);
        return c.newInstance(k, from, to, null);
    }

    @Test
    public void logScreenUsesTheSampleAndCopiesEnglish() {
        BotManager m = BotManager.get(ctx);
        m.appLog("yt-dlp is already up to date (version 2025.11.12, Stable channel).");
        m.appLog("Bot stopped");
        LogActivity l = Robolectric.buildActivity(LogActivity.class, new Intent(ctx, LogActivity.class)).setup().get();
        ShadowLooper.idleMainLooper();
        List<String> t = new ArrayList<>();
        t.add(l.getTitle().toString());
        t.addAll(everything(l.getWindow().getDecorView()));
        // the folder line names a path; the rest must be translated
        List<String> words = new ArrayList<>();
        for (String s : t) if (!s.contains("/")) words.add(s);
        allTranslated("Log", words);
        boolean upToDate = false, stopped = false;
        for (String s : t) {
            if (s.matches("\\d\\d:\\d\\d:\\d\\d ZZ Parekoy: ZZ yt-dlp is already up to date \\(version 2025.11.12, ZZ Stable channel\\)\\.")
                    || s.matches("\\d\\d:\\d\\d:\\d\\d .*: ZZ yt-dlp is already up to date \\(version 2025.11.12, .*Stable channel\\)\\.")) upToDate = true;
            if (s.matches("\\d\\d:\\d\\d:\\d\\d .*: ZZ Bot stopped")) stopped = true;
        }
        assertTrue(t.toString(), upToDate);
        assertTrue(t.toString(), stopped);
        // Copy log: English
        for (Button b : find(l.getWindow().getDecorView(), Button.class)) if (b.getText().toString().startsWith("ZZ ")) { b.performClick(); break; }
        ShadowLooper.idleMainLooper();
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        String copied = cm.getPrimaryClip().getItemAt(0).getText().toString();
        assertTrue(copied, copied.contains(": yt-dlp is already up to date (version 2025.11.12, Stable channel)."));
        assertTrue(copied, copied.contains(": Bot stopped"));
        assertFalse(copied, copied.contains("ZZ "));
    }

    @Test
    public void exitLogLinesUseTheSample() {
        String line = ExitLog.line(1_700_000_000_000L, 10, null, 0, 125, 0, 200_000, 1_700_000_000_000L - 3_600_000L,
                new ExitLog.Beat(1_699_999_990_000L, 1, 1_700_000_000_000L - 3_500_000L));
        assertTrue(line, line.contains("It had been running for 1 h 0 min. Bots running: 1 (for 58 min 20 s)."));
        assertTrue(line, line.contains("closed on request"));
        assertTrue(line, line.contains("a foreground service"));
        String shown = Lang.logLine("12:00:00 Parekoy: " + line);
        assertTrue(shown, shown.contains("ZZ Earlier, Parekoy was closed at "));
    }
}
