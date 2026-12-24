package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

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
 * 2.15: New Server and More options are buttons you can see on the main screen, the lines that
 * separate things can actually be seen, and a field never paints itself white on a dark screen.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MainButtons215Test {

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

    private MainActivity open() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }   // the startup permission asks
        return a;
    }

    private static String say(View v) {
        if (v.getContentDescription() != null) return v.getContentDescription().toString();
        return v instanceof TextView ? ((TextView) v).getText().toString() : v.toString();
    }

    private static void collect(View v, List<View> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v.isClickable() || v instanceof TextView) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private View buttonSaying(MainActivity a, String label) {
        List<View> all = new ArrayList<>();
        collect(a.getWindow().getDecorView().findViewById(android.R.id.content), all);
        for (View v : all) if (label.equals(say(v)) && v instanceof Button) return v;
        return null;
    }

    @Test
    public void newServerAndMoreOptionsAreButtonsAtTheTop() {
        MainActivity a = open();
        View newServer = buttonSaying(a, "New Server");
        View more = buttonSaying(a, "More options");
        assertNotNull("New Server is a button on the main screen", newServer);
        assertNotNull("More options is a button on the main screen", more);
        assertTrue(newServer instanceof Button);
        assertTrue(more instanceof Button);

        // Same row, New Server first and wider or equal, More options to its right.
        assertTrue(newServer.getParent() == more.getParent());
        int[] n = new int[2], m = new int[2];
        newServer.getLocationOnScreen(n);
        more.getLocationOnScreen(m);
        System.out.println("2.15 NEW SERVER x=" + n[0] + " w=" + newServer.getWidth()
                + "; MORE OPTIONS x=" + m[0] + " w=" + more.getWidth());
        assertTrue(m[0] >= n[0]);

        // Big enough to tap with a thumb, on both.
        float density = ctx.getResources().getDisplayMetrics().density;
        assertTrue(newServer.getMinimumHeight() >= 48 * density);
        assertTrue(more.getMinimumHeight() >= 48 * density);

        // Both are announced as buttons, and both can be pressed by TalkBack.
        assertEquals("android.widget.Button", newServer.createAccessibilityNodeInfo().getClassName().toString());
        assertEquals("android.widget.Button", more.createAccessibilityNodeInfo().getClassName().toString());
        assertTrue(newServer.createAccessibilityNodeInfo().isClickable());
        assertTrue(more.createAccessibilityNodeInfo().isClickable());
    }

    @Test
    public void newServerOpensTheEmptyForm() {
        MainActivity a = open();
        assertTrue(buttonSaying(a, "New Server").performClick());
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(ServerEditActivity.class.getName(), next.getComponent().getClassName());
        assertNull(next.getStringExtra(ServerEditActivity.EXTRA_ID));
    }

    @Test
    public void moreOptionsKeepsEveryItem() {
        MainActivity a = open();
        assertTrue(buttonSaying(a, "More options").performClick());
        AlertDialog d = (AlertDialog) ShadowAlertDialog.getLatestDialog();
        ShadowAlertDialog sd = Shadows.shadowOf(d);
        String[] expected = {"Import/Export", "Setup Equalizer", "Merge Server (Bridge)", "Import cookies.txt",
                "Background running", "Proxy", "Ahangify account", "Gemini API key", "Check for updates",
                "Language", "Backup and Restore"};
        assertEquals("More options still holds all eleven items", 11, sd.getItems().length);
        for (int i = 0; i < expected.length; i++)
            assertEquals("More options item " + i, expected[i], sd.getItems()[i].toString());
        assertNotNull("Cancel is still there", d.getButton(AlertDialog.BUTTON_NEGATIVE));
    }

    @Test
    public void aboutShowsTheAppsOwnVersion() {
        MainActivity a = open();
        try {
            java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("showAbout");
            m.setAccessible(true);
            m.invoke(a);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        ShadowLooper.idleMainLooper();
        AlertDialog d = (AlertDialog) ShadowAlertDialog.getLatestDialog();
        TextView v = d.findViewById(R.id.about_version);
        assertNotNull("About has a version line", v);
        String expected = MainActivity.appVersion(ctx);
        System.out.println("2.15 ABOUT VERSION: \"" + v.getText() + "\" app=" + expected
                + " core=" + com.parekoy.bot.ParekoyBot.version());
        assertTrue(v.getText().toString().contains(expected));
        // And the core's own number is not what a user is shown any more.
        assertEquals(expected, com.parekoy.bot.ParekoyBot.version());
    }

    @Test
    public void linesThatSeparateThingsCanBeSeen() {
        // 3:1 is the WCAG minimum for a line or a border.
        assertTrue("divider and card border on white", Ui.contrast(Ui.LINE, 0xFFFFFFFF) >= 3.0);
        assertTrue("field border on white", Ui.contrast(Ui.BORDER, 0xFFFFFFFF) >= 3.0);
        // Text keeps its comfortable ratios too.
        assertTrue(Ui.contrast(Ui.TEXT, 0xFFFFFFFF) >= 7.0);
        assertTrue(Ui.contrast(Ui.HELP, 0xFFFFFFFF) >= 7.0);
        assertTrue(Ui.contrast(Ui.GREEN, 0xFFFFFFFF) >= 4.5);
        assertTrue(Ui.contrast(Ui.AMBER, 0xFFFFFFFF) >= 4.5);
        assertTrue(Ui.contrast(Ui.RED, 0xFFFFFFFF) >= 4.5);
        // The accent: white writing on it, and it on white.
        assertTrue(Ui.contrast(0xFFFFFFFF, Ui.ACCENT) >= 4.5);
        assertTrue(Ui.contrast(Ui.ACCENT, 0xFFFFFFFF) >= 4.5);
    }

    @Test
    public void aFieldIsNeverWhiteOnADarkScreen() {
        // A dark theme, as a phone in dark mode would hand us.
        Context dark = new ContextThemeWrapper(ctx, android.R.style.Theme_Material);
        EditText e = new EditText(dark);
        Ui.styleField(e);
        int bg = Ui.surface(dark);
        System.out.println("2.15 dark surface=" + Integer.toHexString(bg)
                + " field text=" + Integer.toHexString(e.getCurrentTextColor())
                + " contrast=" + Ui.contrast(bg, e.getCurrentTextColor()));
        assertTrue("field writing stands out on a dark screen", Ui.contrast(bg, e.getCurrentTextColor()) >= 4.5);

        // The light theme the app ships keeps dark writing on white.
        EditText w = new EditText(ctx);
        Ui.styleField(w);
        int wbg = Ui.surface(ctx);
        assertTrue(Ui.contrast(wbg, w.getCurrentTextColor()) >= 7.0);
    }
}
