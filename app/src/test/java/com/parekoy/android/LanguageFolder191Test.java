package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.widget.ListView;

import androidx.test.core.app.ApplicationProvider;

import com.parekoy.bot.BotConfig;
import com.parekoy.bot.I18n;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

/**
 * 1.9.1: English is built in; other languages are files in the Parekoy language folder. Fails when
 * a built-in translation comes back, the template misses a string, a folder file isn't read, a
 * missing or broken line isn't shown in English, or right to left isn't kept.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanguageFolder191Test {

    Context ctx;
    File dir;

    @Before
    public void setUp() throws Exception {
        ctx = ApplicationProvider.getApplicationContext();
        dir = Lang.folder(ctx);
        dir.mkdirs();
        for (File f : dir.listFiles()) f.delete();
        Lang.loadFolder(ctx);
    }

    @After
    public void reset() {
        for (File f : dir.listFiles()) f.delete();
        Lang.choose(ctx, "");
        Lang.refresh();
        Locale.setDefault(Locale.US);
    }

    void write(String name, String text) throws Exception {
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) {
            o.write(text.getBytes(StandardCharsets.UTF_8));
        }
        I18n.reload();
        Lang.refresh();
    }

    static final String PASTE = "Paste a key first.";

    String persian() {
        return "\uFEFF# a Persian test file\n"
                + "language.name = \u0641\u0627\u0631\u0633\u06cc\n"
                + "language.direction = rtl\n"
                + "app.more_options = \u06af\u0632\u06cc\u0646\u0647\u200c\u0647\u0627\u06cc \u0628\u06cc\u0634\u062a\u0631\n"
                + "app.save = \u0630\u062e\u06cc\u0631\u0647\n"
                // a broken placeholder (%1$s missing): English
                + "app.upd_none = \u0646\u0633\u062e\u0647 \u062c\u062f\u06cc\u062f\u06cc \u0646\u06cc\u0633\u062a\n"
                + "app.upd_percent_said = %1$d \u062f\u0631\u0635\u062f\n"
                + I18n.key(PASTE) + " = \u0627\u0628\u062a\u062f\u0627 \u06cc\u06a9 \u06a9\u0644\u06cc\u062f \u0628\u0686\u0633\u0628\u0627\u0646\u06cc\u062f.\n"
                + "\n";
    }

    @Test
    public void noBuiltInTranslations() {
        assertEquals(Arrays.asList("en"), Arrays.asList(Lang.codes()));
        assertEquals(PASTE, I18n.tr(PASTE, "fa"));
        assertEquals(PASTE, I18n.tr(PASTE, "fil"));
        assertTrue(I18n.available().isEmpty());
        assertEquals(null, I18n.class.getResourceAsStream("/com/parekoy/bot/i18n/fa.txt"));
        assertEquals(null, I18n.class.getResourceAsStream("/com/parekoy/bot/i18n/langs.txt"));
        // the phone's language isn't followed any more
        assertEquals("en", Lang.code(ctx));
    }

    @Test
    public void templateHasEveryString() throws Exception {
        Map<String, String> app = Lang.englishStrings(ctx);
        assertTrue(app.size() > 250);
        I18n.writeTemplate(dir, "1.9.1", app);
        String t = new String(Files.readAllBytes(new File(dir, I18n.TEMPLATE).toPath()), StandardCharsets.UTF_8);
        assertTrue(t.startsWith("# Parekoy translation template (English), Parekoy 1.9.1"));
        assertTrue(t.contains("\nlanguage.name = English\n"));
        assertTrue(t.contains("\napp.more_options = More options\n"));
        assertTrue(t.contains("\napp.upd_percent_said = %1$d percent\n"));
        assertTrue(t.contains("\n" + I18n.key(PASTE) + " = " + PASTE + "\n"));
        for (String k : app.keySet()) assertTrue(k, t.contains("\napp." + k + " = "));
        assertTrue(new File(dir, I18n.README).isFile());
        // the template is not a language, and an English copy of it reads the same as English
        Lang.loadFolder(ctx);
        assertEquals(Arrays.asList("en"), Arrays.asList(Lang.codes()));
        write("xx.txt", t.replace("language.name = English", "language.name = Test"));
        assertEquals(PASTE, I18n.tr(PASTE, "xx"));
        assertEquals("Test", Lang.name("xx"));
    }

    @Test
    public void folderFileIsReadWithFallbackAndRtl() throws Exception {
        write("fa.txt", persian());
        assertEquals(Arrays.asList("en", "fa"), Arrays.asList(Lang.codes()));
        assertEquals("\u0641\u0627\u0631\u0633\u06cc", Lang.name("fa"));
        assertTrue(I18n.rtl("fa"));
        String fa = I18n.tr(PASTE, "fa");
        assertEquals('\u200F', fa.charAt(0));
        assertTrue(fa.contains("\u0627\u0628\u062a\u062f\u0627"));
        // a line the file doesn't have: English
        assertEquals("Gento - SB19", I18n.tr("Gento - SB19", "fa").replace("\u200F", "").replace("\u200E", ""));
        assertEquals("Volume set to 50%", I18n.tr("Volume set to 50%", "fa").replace("\u200F", "").replace("\u200E", ""));
        // app strings: placeholders checked
        assertEquals("\u0630\u062e\u06cc\u0631\u0647", I18n.app("fa", "save", "Save"));
        assertEquals(null, I18n.app("fa", "upd_none", "You have the newest version (%1$s)."));
        assertEquals(null, I18n.app("fa", "cancel", "Cancel"));
        // a file can say ltr for a code that is usually rtl, and a new file is found by its name
        write("ar-test.txt", "language.name = Test\nlanguage.direction = ltr\n");
        assertFalse(I18n.rtl("ar-test"));
        assertEquals("ar-test", I18n.find("Test"));
        assertEquals("fa", I18n.find("FA"));
    }

    @Test
    public void bracePlaceholdersMustMatch() throws Exception {
        String en = "Volume set to {0}%";
        assertEquals(Arrays.asList("{0}"), I18n.braces(en));
        assertTrue(I18n.sameFormat("Updated %1$s to %2$s", "%2$s ... %1$s"));
        assertFalse(I18n.sameFormat("Updated %1$s to %2$s", "%1$s"));
        assertFalse(I18n.sameFormat("Song {0}", "Song"));
        assertTrue(I18n.sameFormat("%1$d percent", "%1$d \u062f\u0631\u0635\u062f"));
    }

    static MainActivity main() {
        Lang.refresh();
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    @Test
    public void screensFollowThePickedFile() throws Exception {
        write("fa.txt", persian());
        MainActivity a = main();
        assertEquals("More options", a.getString(R.string.more_options));
        a.showLanguage();
        ListView ll = a.languageDialog.getListView();
        assertEquals(2, ll.getAdapter().getCount());                   // English + fa, no "Phone language"
        assertEquals("English", ll.getAdapter().getItem(0).toString());
        assertEquals("\u0641\u0627\u0631\u0633\u06cc", ll.getAdapter().getItem(1).toString());
        Lang.choose(ctx, "fa");
        MainActivity b = main();
        assertEquals("fa", Lang.code(b));
        assertEquals("\u06af\u0632\u06cc\u0646\u0647\u200c\u0647\u0627\u06cc \u0628\u06cc\u0634\u062a\u0631", b.getString(R.string.more_options));
        assertEquals("Cancel", b.getString(R.string.cancel));                          // not in the file
        assertEquals("You have the newest version (1.9.1).", b.getString(R.string.upd_none, "1.9.1"));   // broken line
        // the percent is written with the language's own digits (\u06f4\u06f0 in Persian)
        assertTrue(b.getString(R.string.upd_percent_said, 40).matches("(40|\u06f4\u06f0) \u062f\u0631\u0635\u062f"));
        assertEquals(View.LAYOUT_DIRECTION_RTL, b.getResources().getConfiguration().getLayoutDirection());
        assertNotEquals(PASTE, Lang.ui(PASTE));
        // the file is removed: English again
        new File(dir, "fa.txt").delete();
        I18n.reload();
        Lang.refresh();
        MainActivity c = main();
        assertEquals("en", Lang.code(c));
        assertEquals("More options", c.getString(R.string.more_options));
        assertEquals(PASTE, Lang.ui(PASTE));
    }

    @Test
    public void serverLanguageAndCmSaveAndReachTheBot() throws Exception {
        write("fa.txt", persian());
        ServerProfile p = new ServerProfile();
        p.host = "example.org";
        p.language = "fa";
        p.channelReplies = true;
        ServerProfile q = ServerProfile.fromJson(p.toJson());
        assertEquals("fa", q.language);
        assertTrue(q.channelReplies);
        BotConfig c = q.toConfig();
        assertEquals("fa", c.language);
        assertTrue(c.channelReplies);
        assertEquals("fa", Lang.bot(ctx, c.language));
        assertEquals("en", Lang.bot(ctx, ""));
        assertEquals("en", Lang.bot(ctx, "es"));            // no es.txt: English
        JSONObject old = new JSONObject("{\"host\":\"a\"}");
        assertEquals("", ServerProfile.fromJson(old).language);
        assertFalse(ServerProfile.fromJson(old).channelReplies);
    }
}
