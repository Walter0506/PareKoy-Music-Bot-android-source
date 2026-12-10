package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.parekoy.bot.Equalizer;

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

import java.util.ArrayList;
import java.util.List;

/**
 * 0.12: the Setup Equalizer screen the way a TalkBack user meets it: what each control says and in which
 * order, the sliders ("Deep bass, 31 hertz, 3 dB"), presets, Reset All, Edit Room, Dolby Atmos, and saving under Python's
 * keys. Runs on the computer (Robolectric), not a phone.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EqualizerScreenTest {

    private Context ctx;
    private ActivityController<EqualizerActivity> controller;

    @Before
    public void setUp() {
        ctx = ApplicationProvider.getApplicationContext();
        ctx.getSharedPreferences(EqStore.PREFS, Context.MODE_PRIVATE).edit().clear().commit();
        EqStore.resetForTest();
        Equalizer.set(new Equalizer.Settings());
    }

    private EqualizerActivity open() {
        controller = Robolectric.buildActivity(EqualizerActivity.class).setup();
        ShadowLooper.idleMainLooper();
        return controller.get();
    }

    /** What TalkBack says for a view: content description and state description, as it reads them. */
    static String spoken(View v) {
        AccessibilityNodeInfo n = v.createAccessibilityNodeInfo();
        String d = n.getContentDescription() != null ? n.getContentDescription().toString()
                : (n.getText() != null ? n.getText().toString() : "");
        if (n.getStateDescription() != null && n.getStateDescription().length() > 0) d += ", " + n.getStateDescription();
        return d;
    }

    private static void stops(View v, List<View> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof android.widget.ScrollView) { stops(((ViewGroup) v).getChildAt(0), out); return; }
        boolean speaks = v.isImportantForAccessibility()
                && (v.isClickable() || v.isFocusable() || v.getContentDescription() != null
                || (v instanceof TextView && ((TextView) v).getText().length() > 0));
        if (speaks && (v.isClickable() || v.isFocusable() || !(v instanceof ViewGroup))) {
            out.add(v);
            if (v.isClickable() || v.isFocusable()) return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) stops(g.getChildAt(i), out);
        }
    }

    private static List<String> order(EqualizerActivity a) {
        List<View> vs = new ArrayList<>();
        stops(a.getWindow().getDecorView().findViewById(android.R.id.content), vs);
        List<String> out = new ArrayList<>();
        for (View v : vs) out.add(spoken(v));
        return out;
    }

    private static double[] saved(Context c) {
        return Equalizer.Settings.fromJson(c.getSharedPreferences(EqStore.PREFS, Context.MODE_PRIVATE)
                .getString(EqStore.KEY, "")).customLevels;
    }

    @Test
    public void talkBackOrderAndLabels() {
        EqualizerActivity a = open();
        assertEquals("Setup Equalizer", a.getTitle().toString());
        List<String> said = order(a);
        System.out.println("EQ FOCUS ORDER: " + said);
        assertEquals("Adjust Frequency Gain (dB)", said.get(0));
        assertEquals("Equalizer preset, Custom", said.get(1));
        assertEquals("Enable Dolby Atmos, not checked", said.get(2));
        assertEquals("Edit Dolby Atmos settings", said.get(3));
        assertTrue(said.get(4).startsWith("Select a built-in preset"));
        for (int i = 0; i < Equalizer.BANDS; i++) assertEquals(EqualizerActivity.BAND_ACCESSIBILITY_NAMES[i] + ", 0 dB", said.get(5 + i));
        assertEquals("Reset All", said.get(15));
        assertEquals("Edit Custom EQ room reverb", said.get(16));
        assertEquals("Close", said.get(17));
        assertEquals(18, said.size());
    }

    @Test
    public void sliderReadsNameAndValue_andMovesTheBand() {
        EqualizerActivity a = open();
        SeekBar bar = a.bands[0].bar;
        assertEquals(36, bar.getMax());              // -24 .. +12
        bar.setProgress(24 + 3);                     // 3 dB
        assertEquals("Deep bass, 31 hertz, 3 dB", spoken(bar));
        AccessibilityNodeInfo n = bar.createAccessibilityNodeInfo();
        System.out.println("31Hz SLIDER node: class=" + n.getClassName() + " desc=" + n.getContentDescription()
                + " state=" + n.getStateDescription() + " range=" + (n.getRangeInfo() == null ? null
                : n.getRangeInfo().getMin() + ".." + n.getRangeInfo().getMax()));
        assertEquals("android.widget.SeekBar", n.getClassName().toString());
        assertEquals("3 dB", a.bands[0].value.getText().toString());
        assertEquals(3.0, Equalizer.get().customLevels[0], 0);   // plays at once
        // Scroll actions = TalkBack swipe up/down: one step each.
        assertTrue(bar.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null));
        assertEquals("Deep bass, 31 hertz, 4 dB", spoken(bar));
        assertTrue(bar.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null));
        assertTrue(bar.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null));
        assertEquals("Deep bass, 31 hertz, 2 dB", spoken(bar));
        a.bands[9].bar.setProgress(0);
        assertEquals("High treble, 16 kilohertz, -24 dB", spoken(a.bands[9].bar));
        a.bands[5].bar.setProgress(36);
        assertEquals("Upper midrange, 1 kilohertz, 12 dB", spoken(a.bands[5].bar));
    }

    @Test
    public void allBandsHaveFunctionalAccessibilityNames() {
        EqualizerActivity a = open();
        String[] expected = {"Deep bass, 31 hertz", "Bass, 63 hertz", "Upper bass, 125 hertz", "Low mids, 250 hertz",
                "Midrange, 500 hertz", "Upper midrange, 1 kilohertz", "Presence, 2 kilohertz",
                "Upper presence, 4 kilohertz", "Treble, 8 kilohertz", "High treble, 16 kilohertz"};
        assertEquals(expected.length, a.bands.length);
        for (int i=0;i<expected.length;i++) assertEquals(expected[i] + ", 0 dB", spoken(a.bands[i].bar));
    }

    @Test
    public void presetsListInPythonOrder_andLockTheSliders() {
        EqualizerActivity a = open();
        assertTrue(a.presetButton.performClick());
        AlertDialog d = (AlertDialog) ShadowAlertDialog.getLatestDialog();
        ListView lv = d.getListView();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < lv.getAdapter().getCount(); i++) names.add(lv.getAdapter().getItem(i).toString());
        System.out.println("PRESETS: " + names);
        assertEquals(16, names.size());
        assertEquals(java.util.Arrays.asList(Equalizer.PRESET_NAMES), names);
        assertEquals("Preset", Shadows.shadowOf(d).getTitle().toString());
        Shadows.shadowOf(d).clickOnItem(names.indexOf("Bass Boost"));
        ShadowLooper.idleMainLooper();
        assertEquals("Bass Boost", Equalizer.get().preset);
        assertEquals("Equalizer preset, Bass Boost", spoken(a.presetButton));
        assertEquals("Preset: Bass Boost", a.presetButton.getText().toString());
        assertEquals("Deep bass, 31 hertz, 4 dB", spoken(a.bands[0].bar));
        assertEquals("Upper midrange, 1 kilohertz, 0 dB", spoken(a.bands[5].bar));   // 1.6 re-tuned Bass Boost
        for (Slider s : sliders(a)) assertFalse(s.bar.isEnabled());
        a.bands[0].bar.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null);
        assertEquals("Deep bass, 31 hertz, 4 dB", spoken(a.bands[0].bar));   // locked outside Custom
        assertEquals(0.0, Equalizer.get().customLevels[0], 0);
        assertFalse(a.resetButton.isEnabled());
        assertFalse(a.roomButton.isEnabled());
        // Decimals show as they are.
        a.setPreset("Small Room");
        assertEquals("Deep bass, 31 hertz, -1.5 dB", spoken(a.bands[0].bar));   // 1.6 Small Room
        // Custom brings back its own levels, which switching presets never changed.
        a.setPreset("Custom");
        a.bands[2].bar.setProgress(24 + 5);
        a.setPreset("Rock");
        a.setPreset("Custom");
        assertEquals("Upper bass, 125 hertz, 5 dB", spoken(a.bands[2].bar));
        for (Slider s : sliders(a)) assertTrue(s.bar.isEnabled());
        assertTrue(a.resetButton.isEnabled());
    }

    private static List<Slider> sliders(EqualizerActivity a) {
        List<Slider> l = new ArrayList<>();
        for (EqualizerActivity.Slider s : a.bands) l.add(new Slider(s));
        return l;
    }

    /** Small wrapper so the loops above read plainly. */
    private static final class Slider {
        final SeekBar bar;
        Slider(EqualizerActivity.Slider s) { bar = s.bar; }
    }

    @Test
    public void resetAll_flattensCustom() {
        EqualizerActivity a = open();
        a.bands[1].bar.setProgress(24 + 7);
        a.bands[8].bar.setProgress(24 - 10);
        assertTrue(a.resetButton.performClick());
        for (int i = 0; i < Equalizer.BANDS; i++) {
            assertEquals(EqualizerActivity.BAND_ACCESSIBILITY_NAMES[i] + ", 0 dB", spoken(a.bands[i].bar));
            assertEquals(0.0, Equalizer.get().customLevels[i], 0);
        }
    }

    @Test
    public void editRoomAndAtmos_dialogsWithNamedSliders() {
        EqualizerActivity a = open();
        assertTrue(a.roomButton.performClick());
        AlertDialog room = (AlertDialog) ShadowAlertDialog.getLatestDialog();
        assertEquals("Custom EQ Room Reverb", Shadows.shadowOf(room).getTitle().toString());
        List<SeekBar> rb = bars(room.getWindow().getDecorView());
        assertEquals(2, rb.size());
        assertEquals("Custom EQ reverb amount, 0%", spoken(rb.get(0)));
        assertEquals("Custom EQ room width, 50%", spoken(rb.get(1)));
        rb.get(0).setProgress(40);
        assertEquals(40, Equalizer.get().customReverbAmount);
        assertEquals("Custom EQ reverb amount, 40%", spoken(rb.get(0)));
        assertTrue(rb.get(0).performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null));
        assertEquals("Custom EQ reverb amount, 45%", spoken(rb.get(0)));   // 5% steps, like Python
        room.getButton(AlertDialog.BUTTON_POSITIVE).performClick();

        assertFalse(a.atmosEdit.isEnabled());
        CheckBox box = a.atmosBox;
        box.performClick();
        assertTrue(Equalizer.get().atmosEnabled);
        assertTrue(a.atmosEdit.isEnabled());
        assertTrue(a.atmosEdit.performClick());
        AlertDialog at = (AlertDialog) ShadowAlertDialog.getLatestDialog();
        assertEquals("Dolby Atmos Settings", Shadows.shadowOf(at).getTitle().toString());
        List<SeekBar> ab = bars(at.getWindow().getDecorView());
        assertEquals(3, ab.size());
        assertEquals("Dolby Atmos enhancement strength, 50%", spoken(ab.get(0)));
        assertEquals("Dolby Atmos spatial intensity, 50%", spoken(ab.get(1)));
        assertEquals("Dolby Atmos reverb amount, 50%", spoken(ab.get(2)));
        ab.get(1).setProgress(80);
        assertEquals(80, Equalizer.get().atmosSpatial);
        System.out.println("ATF Atmos dialog: " + MainScreenTest.atfProblems(at.getWindow().getDecorView()));
    }

    private static List<SeekBar> bars(View v) {
        List<SeekBar> out = new ArrayList<>();
        if (v instanceof SeekBar) out.add((SeekBar) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(bars(g.getChildAt(i)));
        }
        return out;
    }

    @Test
    public void savesUnderPythonKeys_onCloseAndOnLeaving_andLoadsOnStart() {
        EqualizerActivity a = open();
        a.bands[0].bar.setProgress(24 + 3);
        a.setPreset("Vocal");
        controller.pause();   // leaving the screen saves too
        String json = ctx.getSharedPreferences(EqStore.PREFS, Context.MODE_PRIVATE).getString(EqStore.KEY, "");
        System.out.println("SAVED: " + json);
        assertTrue(json.contains("\"global_eq\": [3.0, 0.0"));
        assertTrue(json.contains("\"eq_preset\": \"Vocal\""));
        assertTrue(json.contains("\"dolby_atmos_enabled\": false"));
        assertTrue(json.contains("\"custom_reverb_width\": 50"));
        controller.resume();
        a.setPreset("Custom");
        assertTrue(a.closeButton.performClick());
        controller.pause().stop().destroy();
        assertTrue(a.isFinishing());
        assertEquals(3.0, saved(ctx)[0], 0);
        // A fresh app start loads it before any bot plays.
        Equalizer.set(new Equalizer.Settings());
        EqStore.resetForTest();
        EqualizerActivity b = open();
        assertEquals("Deep bass, 31 hertz, 3 dB", spoken(b.bands[0].bar));
        assertEquals("Custom", Equalizer.get().preset);
    }

    @Test
    public void touchTargetsAndAtf() {
        EqualizerActivity a = open();
        float density = ctx.getResources().getDisplayMetrics().density;
        for (Button b : new Button[]{a.presetButton, a.atmosEdit, a.resetButton, a.roomButton, a.closeButton}) {
            assertTrue(b.getMinimumHeight() >= 48 * density || b.getMinHeight() >= 48 * density);
        }
        for (EqualizerActivity.Slider s : a.bands) assertNotNull(s.bar.getContentDescription());
        List<String> problems = MainScreenTest.atfProblems(a.getWindow().getDecorView());
        System.out.println("ATF Setup Equalizer: " + problems.size() + " problems");
        for (String p : problems) System.out.println("  ATF " + p);
    }
}
