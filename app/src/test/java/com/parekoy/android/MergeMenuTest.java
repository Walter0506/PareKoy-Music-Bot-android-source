package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.22: Merge Server (Bridge) in More options, next to Setup Equalizer, with Python's notice and password.
 * The passwords come from PK21_PW_A / PK21_PW_B; the tests that need them are skipped without.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MergeMenuTest {

    private Context ctx;

    @Before
    public void setUp() throws Exception {
        ctx = ApplicationProvider.getApplicationContext();
        java.nio.file.Path ext = java.nio.file.Files.createTempDirectory("sdcard");
        org.robolectric.shadows.ShadowEnvironment.setExternalStorageDirectory(ext);
        ctx.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).edit().putBoolean("asked_storage", true).apply();
        Field f = BotManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        Extras.runningForTest = null;
    }

    @After
    public void tearDown() { Extras.runningForTest = null; }

    private MainActivity open() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }   // the startup permission asks
        return a;
    }

    private static String title(AlertDialog d) { return String.valueOf(Shadows.shadowOf(d).getTitle()); }
    private static String message(AlertDialog d) { return String.valueOf(Shadows.shadowOf(d).getMessage()); }

    private static void ok(AlertDialog d) {
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
    }

    /** Opens More options and taps Merge Server (Bridge). */
    private void tapMerge(MainActivity a) {
        a.showMoreOptions();
        ShadowLooper.idleMainLooper();
        Shadows.shadowOf(a.moreDialog).clickOnItem(2);
        ShadowLooper.idleMainLooper();
    }

    private void typePassword(String pw) {
        AlertDialog d = Extras.lastMergeDialog;
        assertEquals("Password Required", title(d));
        EditText e = find(d.getWindow().getDecorView(), EditText.class).get(0);
        assertEquals("Password", Ui.labelOf(e)); // 1.5: a visible label above the box, tied to it
        e.setText(pw);
        ok(d);
    }

    private static String pw(String which) {
        String p = System.getenv("PK21_PW_" + which);
        Assume.assumeTrue(p != null && !p.isEmpty());
        return p;
    }

    @SuppressWarnings("unchecked")
    private static <T extends View> List<T> find(View root, Class<T> c) {
        List<T> out = new ArrayList<>();
        if (c.isInstance(root)) out.add((T) root);
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(find(g.getChildAt(i), c));
        }
        return out;
    }

    private static List<String> texts(View root) {
        List<String> t = new ArrayList<>();
        for (TextView v : find(root, TextView.class)) if (v.isShown()) t.add(v.getText().toString());
        return t;
    }

    @Test
    public void moreOptionsListsMergeServerRightAfterSetupEqualizer() {
        MainActivity a = open();
        a.showMoreOptions();
        ShadowLooper.idleMainLooper();
        CharSequence[] items = Shadows.shadowOf(a.moreDialog).getItems();
        assertEquals(12, items.length);   // 2.20.3: Send feedback (Co-developers is the owner only); 1.9.7: Backup and Restore; 1.9: Language; 1.8: Gemini API key; 0.26: Import cookies.txt after it; 1.1: Background running; 1.4: Proxy, Ahangify account, Check for updates
        assertEquals("Import/Export", items[0].toString());
        assertEquals("Setup Equalizer", items[1].toString());
        assertEquals("Merge Server (Bridge)", items[2].toString());
        assertEquals("More options", title(a.moreDialog));
    }

    @Test
    public void lockedItemShowsPythonsNoticeThenPasswordAndRefusesAWrongOne() {
        MainActivity a = open();
        tapMerge(a);
        AlertDialog n = Extras.lastMergeDialog;
        assertEquals("Notice", title(n));
        assertEquals("Premium Feature.\n\nAsk the developer for the password.", message(n));
        ok(n);
        typePassword("not-the-password");
        AlertDialog d = Extras.lastMergeDialog;
        assertEquals("Access Denied", title(d));
        assertEquals("Incorrect password.", message(d));
        assertFalse(Extras.mergeUnlocked(ctx));
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    }

    @Test
    public void premiumFeaturePasswordDoesNotOpenMergeServer() {
        String p = pw("A");
        MainActivity a = open();
        tapMerge(a);
        ok(Extras.lastMergeDialog);
        typePassword(p);
        assertEquals("Access Denied", title(Extras.lastMergeDialog));
        assertFalse(Extras.mergeUnlocked(ctx));
        assertFalse(Extras.listenUnlocked(ctx));
    }

    @Test
    public void rightPasswordUnlocksAndThenNeedsTwoRunningServers() {
        String p = pw("B");
        MainActivity a = open();
        tapMerge(a);
        ok(Extras.lastMergeDialog);
        typePassword(p);
        assertTrue(Extras.mergeUnlocked(ctx));
        AlertDialog w = Extras.lastMergeDialog;
        assertEquals("Merge Server", title(w));
        assertEquals("You need TWO CONNECTED (Running) servers before using Merge Server. "
                + "Connect both first, then try again.", message(w));
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());
        ok(w);
        // stays unlocked: next time no notice and no password, straight on
        MainActivity b = open();
        tapMerge(b);
        assertEquals("Merge Server", title(Extras.lastMergeDialog));
        // with two servers running it opens the screen
        Extras.runningForTest = () -> 2;
        tapMerge(b);
        assertNull(Extras.lastMergeDialog);
        Intent started = Shadows.shadowOf(b).getNextStartedActivity();
        assertEquals(MergeActivity.class.getName(), started.getComponent().getClassName());
        // the main screen has no Merge Server button any more
        assertFalse(texts(b.getWindow().getDecorView()).contains("Merge Server (Bridge)"));
    }

    @Test
    public void unlockedFrom30TapsAlsoSkipsThePassword() {
        Extras.prefs(ctx).edit().putBoolean(Extras.K_B, true).apply();
        Extras.runningForTest = () -> 2;
        MainActivity a = open();
        tapMerge(a);
        Intent started = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(started);
        assertEquals(MergeActivity.class.getName(), started.getComponent().getClassName());
    }

    @Test
    public void mergeScreenCopiesPythonsLayoutAndWording() {
        MergeActivity m = Robolectric.buildActivity(MergeActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertEquals("Premium Feature \u2014 Merge Server (Bridge)", m.getTitle().toString());
        AlertDialog note = m.lastDialog;
        assertEquals("Note", title(note));
        assertEquals(MergeActivity.NOTE, message(note));
        ok(note);
        List<String> t = texts(m.getWindow().getDecorView());
        assertTrue(t.contains(MergeActivity.INTRO));
        // no servers running: Python's two-server message instead of the controls
        assertTrue(t.contains("You need TWO CONNECTED (Running) servers before using Merge Server. Connect both first, then try again."));
        assertTrue(t.contains("Close"));
        // the controls, as Python lays them out, each with a TalkBack name
        View root = m.getWindow().getDecorView();
        m.controls.setVisibility(View.VISIBLE);
        t = texts(root);
        int ia = t.indexOf("Server A:"), ib = t.indexOf("Server B:"), st = t.indexOf("Status: Not bridged."),
                vl = t.indexOf("Bridge Volume is " + com.parekoy.bot.Premium.BRIDGE_DEFAULT_VOLUME + "%:"),
                sb = t.indexOf("Start Bridge"), sp = t.indexOf("Stop Bridge"),
                mu = t.indexOf("Mute Bridge:  Off"); // 1.5: its state in words
        assertTrue(ia >= 0 && ia < ib && ib < st && st < vl && vl < sb && sb < sp && sp < mu);
        List<Spinner> sps = find(root, Spinner.class);
        assertEquals(2, sps.size());
        assertEquals("Server A", String.valueOf(sps.get(0).getContentDescription()));
        assertEquals("Server B", String.valueOf(sps.get(1).getContentDescription()));
        SeekBar bar = find(root, SeekBar.class).get(0);
        assertNotNull(bar.getContentDescription());
        assertTrue(String.valueOf(bar.getContentDescription()).startsWith("Bridge volume"));
        CheckBox mute = find(root, CheckBox.class).get(0);
        assertFalse(mute.isEnabled());   // Python: only with an active bridge
        assertEquals("Mute Bridge \u2014 silence audio between the two bridged bots", String.valueOf(mute.getContentDescription()));
        // 2.5: the two per-direction mutes sit right under it, off and disabled until a bridge is up,
        // and each says which direction it silences
        java.util.List<CheckBox> boxes = find(root, CheckBox.class);
        assertEquals(3, boxes.size());
        assertEquals("Mute Server A \u2014 the people on Server A are no longer heard on Server B",
                String.valueOf(boxes.get(1).getContentDescription()));
        assertEquals("Mute Server B \u2014 the people on Server B are no longer heard on Server A",
                String.valueOf(boxes.get(2).getContentDescription()));
        assertFalse(boxes.get(1).isEnabled());
        assertFalse(boxes.get(2).isEnabled());
        assertFalse(boxes.get(1).isChecked());
        assertFalse(boxes.get(2).isChecked());
        for (Button b : find(root, Button.class))
            assertFalse(b.getText().toString().isEmpty() && b.getContentDescription() == null && b.getText() == null);
        // Start Bridge with nothing selected: Python's message
        for (Button b : find(root, Button.class)) if ("Start Bridge".contentEquals(b.getText())) b.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("Missing selection", title(m.lastDialog));
        assertEquals("Select two running servers (Server A and Server B).", message(m.lastDialog));
        ok(m.lastDialog);
        for (Button b : find(root, Button.class)) if ("Stop Bridge".contentEquals(b.getText())) b.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("Select a server first.", message(m.lastDialog));
    }
}
