package com.parekoy.android;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 2.9: the source code link on the About screen. It has to be one focus stop that says what it
 * opens (a bare URL reads as gibberish in TalkBack), open the repository in a browser, and not
 * count towards the 30 taps that open the hidden password box.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AboutSourceLinkTest {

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
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        return c.get();
    }

    private static List<View> spoken(View v, List<View> out) {
        if (v.getVisibility() != View.VISIBLE) return out;
        if (v instanceof android.widget.ScrollView) { spoken(((ViewGroup) v).getChildAt(0), out); return out; }
        boolean speaks = v.isImportantForAccessibility()
                && (v.isClickable() || v.isFocusable() || v.getContentDescription() != null
                || (v instanceof TextView && ((TextView) v).getText().length() > 0));
        if (speaks && (v.isClickable() || v.isFocusable() || !(v instanceof ViewGroup))) {
            out.add(v);
            if (v.isClickable() || v.isFocusable()) return out;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) spoken(g.getChildAt(i), out);
        }
        return out;
    }

    private static String say(View v) {
        if (v.getContentDescription() != null) return v.getContentDescription().toString();
        return v instanceof TextView ? ((TextView) v).getText().toString() : v.toString();
    }

    /** Opens About from the bottom bar, the way a phone does. */
    private AlertDialog openAbout(MainActivity a) {
        List<View> order = spoken(a.getWindow().getDecorView().findViewById(android.R.id.content), new ArrayList<>());
        View about = null;
        for (View v : order) if ("About".equals(say(v))) about = v;
        assertNotNull("About is on the main screen", about);
        about.performClick();
        ShadowLooper.idleMainLooper();
        return (AlertDialog) ShadowAlertDialog.getLatestDialog();
    }

    private static TextView findText(View v, String text) {
        if (v instanceof TextView && text.equals(((TextView) v).getText().toString())) return (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView t = findText(g.getChildAt(i), text);
                if (t != null) return t;
            }
        }
        return null;
    }

    @Test
    public void aboutHasOneSourceCodeLinkThatOpensTheRepository() {
        MainActivity a = open();
        AlertDialog d = openAbout(a);
        View root = d.getWindow().getDecorView();

        TextView link = findText(root, a.getString(R.string.about_source));
        assertNotNull("the About screen shows a source code link", link);
        assertEquals(a.getString(R.string.about_source_desc), String.valueOf(link.getContentDescription()));
        assertTrue("it is a real link", link.isClickable() && link.isFocusable());
        assertTrue("48 dp touch target", link.getMinHeight() >= Ui.dp(a, 48));
        assertTrue("underlined, so it is not colour alone",
                (link.getPaintFlags() & android.graphics.Paint.UNDERLINE_TEXT_FLAG) != 0);

        link.performClick();
        Intent i = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("the link starts a browser", i);
        assertEquals(Intent.ACTION_VIEW, i.getAction());
        assertEquals(Uri.parse("https://github.com/Walter0506/PareKoy-Music-Bot-android-source"), i.getData());
    }

    @Test
    public void theLinkIsReadAsWordsNotAsAUrl() {
        MainActivity a = open();
        AlertDialog d = openAbout(a);
        View root = d.getWindow().getDecorView();
        TextView link = findText(root, a.getString(R.string.about_source));
        assertNotNull(link);
        String said = String.valueOf(link.getContentDescription());
        assertFalse("no bare URL in the spoken label: " + said, said.contains("http"));
        assertTrue("says it is the source code: " + said, said.toLowerCase(java.util.Locale.ROOT).contains("source code"));
    }

    @Test
    public void theLinkDoesNotCountTowardsTheThirtyTaps() {
        MainActivity a = open();
        AlertDialog d = openAbout(a);
        TextView link = findText(d.getWindow().getDecorView(), a.getString(R.string.about_source));
        assertNotNull(link);
        for (int k = 0; k < 30; k++) link.performClick();
        assertEquals("the hidden password box stays shut", 0, a.aboutTaps.count());
    }
}
