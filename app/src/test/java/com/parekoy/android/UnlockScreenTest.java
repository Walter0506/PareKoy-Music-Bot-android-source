package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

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
import org.robolectric.shadows.ShadowToast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.21: the hidden unlock on the About box. The real passwords are not in this file: they come from
 * the PK21_PW_A / PK21_PW_B environment variables, and the tests that need them are skipped without.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UnlockScreenTest {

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
    }

    private MainActivity open() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        return a;
    }

    private AlertDialog about(MainActivity a) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod("showAbout");
        m.setAccessible(true);
        m.invoke(a);
        ShadowLooper.idleMainLooper();
        return (AlertDialog) ShadowAlertDialog.getLatestDialog();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
    }


    private static List<String> texts(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        List<String> t = new ArrayList<>();
        for (View v : all) if (v instanceof TextView && v.getVisibility() == View.VISIBLE) t.add(((TextView) v).getText().toString());
        return t;
    }

    private static String title(Dialog d) {
        return String.valueOf(Shadows.shadowOf((AlertDialog) d).getTitle());
    }

    private void tap(View version, int times) {
        for (int i = 0; i < times; i++) version.performClick();
        ShadowLooper.idleMainLooper();
    }

    private void enter(String pw) {
        AlertDialog d = (AlertDialog) ShadowAlertDialog.getLatestDialog();
        assertEquals("Password Required", title(d));
        List<View> all = new ArrayList<>();
        collect(d.getWindow().getDecorView(), all);
        EditText e = null;
        for (View v : all) if (v instanceof EditText) e = (EditText) v;
        assertNotNull(e);
        e.setText(pw);
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
    }

    private static String pw(String name) {
        String v = System.getenv(name);
        Assume.assumeTrue(name + " not set", v != null && !v.isEmpty());
        return v;
    }

    @Test
    public void nothingShowsBeforeTheUnlock() throws Exception {
        MainActivity a = open();
        List<String> main = texts(a.getWindow().getDecorView());
        for (String s : main) {
            assertFalse(s, s.contains("Premium"));
            assertFalse(s, s.contains("Merge"));
        }
        AlertDialog d = about(a);
        List<String> t = texts(d.getWindow().getDecorView());
        System.out.println("ABOUT21: " + t);
        for (String s : t) { assertFalse(s.toLowerCase().contains("premium")); assertFalse(s.toLowerCase().contains("password")); assertFalse(s.contains("30")); assertFalse(s.toLowerCase().contains("hidden")); }
        // the version line answers a tap like the other lines (TalkBack says the same for all three)
        TextView version = d.findViewById(R.id.about_version);
        assertNotNull(version);
        assertTrue(version.isClickable());
        int clickable = 0;
        for (View v : listOf(d.getWindow().getDecorView())) if (v instanceof TextView && !(v instanceof android.widget.Button) && v.isClickable()) clickable++;
        assertTrue("clickable lines: " + clickable, clickable >= 3);
    }

    private static List<View> listOf(View root) { List<View> l = new ArrayList<>(); collect(root, l); return l; }

    @Test
    public void twentyNineTapsDoNothingThirtyOpensThePrompt() throws Exception {
        MainActivity a = open();
        AlertDialog d = about(a);
        TextView version = d.findViewById(R.id.about_version);
        tap(version, 29);
        assertTrue(ShadowAlertDialog.getLatestDialog() == d);
        tap(version, 1);
        Dialog p = ShadowAlertDialog.getLatestDialog();
        assertTrue(p != d);
        assertEquals("Password Required", title(p));
    }

    @Test
    public void aPauseOfMoreThanFourSecondsStartsTheCountAgain() {
        int[] opened = {0};
        Extras.TapCounter c = new Extras.TapCounter(() -> opened[0]++);
        long t = 1_000_000;
        for (int i = 0; i < 29; i++) c.tap(t += 300);
        c.tap(t += 4001);                // too long: this is tap 1 again
        assertEquals(0, opened[0]);
        for (int i = 0; i < 28; i++) c.tap(t += 3999);
        assertEquals(0, opened[0]);
        c.tap(t += 100);                 // the 30th in a row
        assertEquals(1, opened[0]);
    }

    @Test
    public void wrongPasswordFails() throws Exception {
        MainActivity a = open();
        while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }   // the permission prompt at start
        tap(about(a).findViewById(R.id.about_version), 30);
        enter("not-the-password");
        assertEquals("Incorrect password.", ShadowToast.getTextOfLatestToast());
        assertFalse(Extras.anyUnlocked(ctx));
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());
        for (String s : texts(a.getWindow().getDecorView())) assertFalse(s.contains("Premium"));
    }

    @Test
    public void firstPasswordUnlocksPremiumFeatureAndItStaysAfterARestart() throws Exception {
        String p = pw("PK21_PW_A");
        MainActivity a = open();
        tap(about(a).findViewById(R.id.about_version), 30);
        enter(p);
        assertTrue(Extras.listenUnlocked(ctx));
        assertFalse(Extras.mergeUnlocked(ctx));
        Intent started = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(ListenActivity.class.getName(), started.getComponent().getClassName());
        assertTrue(texts(a.getWindow().getDecorView()).contains("Premium Feature"));
        a.finish();
        // a new start of the app (the setting is kept in the app's own storage)
        MainActivity b = open();
        List<String> t = texts(b.getWindow().getDecorView());
        assertTrue(t.contains("Premium Feature"));
        assertFalse(t.contains("Merge Server (Bridge)"));
    }

    @Test
    public void secondPasswordUnlocksMergeServer() throws Exception {
        String p = pw("PK21_PW_B");
        MainActivity a = open();
        tap(about(a).findViewById(R.id.about_version), 30);
        enter(p);
        assertTrue(Extras.mergeUnlocked(ctx));
        // 0.22: Merge Server lives in More options; with no servers running, Python's warning comes first
        Dialog w = ShadowAlertDialog.getLatestDialog();
        assertEquals("Merge Server", title(w));
        MainActivity b = open();
        assertFalse(texts(b.getWindow().getDecorView()).contains("Merge Server (Bridge)"));
    }

    @Test
    public void extraScreensOpenWithNoServerRunning() {
        ListenActivity l = Robolectric.buildActivity(ListenActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertTrue(texts(l.getWindow().getDecorView()).contains("No server is running. Start a server on the main screen first."));
        MergeActivity m = Robolectric.buildActivity(MergeActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertTrue(texts(m.getWindow().getDecorView()).contains("You need TWO CONNECTED (Running) servers before using Merge Server. Connect both first, then try again."));
        ServerViewActivity s = Robolectric.buildActivity(ServerViewActivity.class,
                new Intent(ctx, ServerViewActivity.class).putExtra("id", "nope")).setup().get();
        assertTrue(s.isFinishing());
    }

    @Test
    public void extraScreensHaveNamesForTalkBack() {
        ListenActivity l = Robolectric.buildActivity(ListenActivity.class).setup().get();
        l.volume.show(80);
        l.gain.show(100);
        assertTrue(String.valueOf(l.volume.bar.getContentDescription()).startsWith("Speaker volume"));
        assertTrue(String.valueOf(l.gain.bar.getContentDescription()).startsWith("Microphone gain"));
        assertEquals("Server", String.valueOf(l.server.getContentDescription()));
        assertEquals("Start Listening", l.toggle.getText().toString());
        assertEquals("Start Talking", l.micToggle.getText().toString());
        MergeActivity m = Robolectric.buildActivity(MergeActivity.class).setup().get();
        m.volume.show(30);
        assertTrue(String.valueOf(m.volume.bar.getContentDescription()).startsWith("Bridge volume"));
        assertEquals("Server A", String.valueOf(m.serverA.getContentDescription()));
        assertEquals("Server B", String.valueOf(m.serverB.getContentDescription()));
        assertEquals("Mute Bridge:  Off", m.mute.getText().toString()); // 1.5: its state in words
    }
}
