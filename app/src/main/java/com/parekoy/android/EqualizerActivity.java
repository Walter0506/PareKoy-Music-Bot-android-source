package com.parekoy.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.parekoy.bot.Equalizer;

/**
 * 0.12: Setup Equalizer, the Python version's EqualizerDialog on a phone. A preset list, Enable Dolby Atmos
 * with Edit..., the ten bands from 31Hz to 16kHz (-24 to +12 dB, only for Custom), Reset All, Edit Room...
 * and Close. Every change plays at once on all servers, like Python; the settings are saved when the screen
 * closes (and whenever it goes to the background).
 */
public class EqualizerActivity extends Activity {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    Equalizer.Settings settings;
    Button presetButton, atmosEdit, resetButton, roomButton, closeButton;
    CheckBox atmosBox;
    final Slider[] bands = new Slider[Equalizer.BANDS];
    AlertDialog openDialog;

    static final String[] BAND_ACCESSIBILITY_NAMES = {
            "Deep bass, 31 hertz", "Bass, 63 hertz", "Upper bass, 125 hertz", "Low mids, 250 hertz",
            "Midrange, 500 hertz", "Upper midrange, 1 kilohertz", "Presence, 2 kilohertz",
            "Upper presence, 4 kilohertz", "Treble, 8 kilohertz", "High treble, 16 kilohertz"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EqStore.load(this);
        settings = Equalizer.get();
        setTitle(R.string.setup_equalizer);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 4), pad, pad);
        scroll.addView(root);

        TextView header = Ui.heading(this, getString(R.string.eq_header), 18);
        header.setLayoutParams(Ui.wide(this, 8));
        root.addView(header);

        presetButton = Ui.button(this, "", null, v -> choosePreset());
        presetButton.setLayoutParams(Ui.wide(this, 8));
        root.addView(presetButton);

        atmosBox = new CheckBox(this);
        atmosBox.setChecked(settings.atmosEnabled);
        // 1.5: "Enable Dolby Atmos: On" / "Off" in words
        Ui.onOff(atmosBox, getString(R.string.eq_enable_atmos), (b, on) -> {
            settings.atmosEnabled = on;
            atmosEdit.setEnabled(on);
            apply();
        });
        root.addView(atmosBox, Ui.wide(this, 4));
        atmosEdit = Ui.button(this, getString(R.string.eq_edit), getString(R.string.eq_edit_atmos_desc), v -> editAtmos());
        root.addView(atmosEdit, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        root.addView(Ui.text(this, getString(R.string.eq_preset_hint)));

        for (int i = 0; i < Equalizer.BANDS; i++) {
            final int band = i;
            bands[i] = new Slider(this, Equalizer.LABELS[i], Equalizer.MIN_DB, Equalizer.MAX_DB, 1,
                    v -> Equalizer.fmtDb(v) + " dB", v -> {
                settings.customLevels[band] = v;
                apply();
            }, BAND_ACCESSIBILITY_NAMES[i]);
            root.addView(bands[i].row);
        }

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setLayoutParams(Ui.wide(this, 12));
        resetButton = Ui.button(this, getString(R.string.eq_reset_all), null, v -> resetAll());
        roomButton = Ui.button(this, getString(R.string.eq_edit_room), getString(R.string.eq_edit_room_desc), v -> editRoom());
        closeButton = Ui.button(this, getString(R.string.close), null, v -> finish());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        buttons.addView(resetButton, blp);
        buttons.addView(roomButton, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        buttons.addView(closeButton, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);

        Ui.polish(root);
        setContentView(scroll);
        refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // 2.20.22: only speaks up when it failed - a tuning that could not be written would
        // otherwise be gone at the next start without a word.
        if (!EqStore.save(this, settings)) {
            Ui.toast(this, getString(R.string.eq_save_failed), android.widget.Toast.LENGTH_LONG).show();
        }
    }

    /** Plays the change on every server at once, like Python's on_eq. */
    void apply() {
        Equalizer.set(settings);
    }

    /** Python's set_preset/_update_slider_state: show the levels that play, and only let Custom be changed. */
    void refresh() {
        boolean custom = "Custom".equals(settings.preset);
        presetButton.setText(getString(R.string.eq_preset_value, settings.preset));
        presetButton.setContentDescription(getString(R.string.eq_preset_desc, settings.preset));
        double[] lv = settings.activeLevels();
        for (int i = 0; i < bands.length; i++) {
            bands[i].show(lv[i]);
            bands[i].setEnabled(custom);
        }
        resetButton.setEnabled(custom);
        roomButton.setEnabled(custom);
        atmosEdit.setEnabled(settings.atmosEnabled);
    }

    void choosePreset() {
        String[] names = Equalizer.PRESET_NAMES;
        int at = Math.max(0, Equalizer.presetIndex(settings.preset));
        openDialog = new Ui.Dialog(this)
                .setTitle(R.string.eq_preset_title)
                .setSingleChoiceItems(names, at, (d, which) -> {
                    setPreset(names[which]);
                    d.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    void setPreset(String name) {
        settings.preset = name;
        apply();
        refresh();
    }

    /** Python's Reset All: the Custom bands back to 0 (the room and Atmos stay). */
    void resetAll() {
        if (!"Custom".equals(settings.preset)) return;
        for (int i = 0; i < Equalizer.BANDS; i++) settings.customLevels[i] = 0;
        apply();
        refresh();
        if (Build.VERSION.SDK_INT >= 16) resetButton.announceForAccessibility(getString(R.string.eq_reset_done));
    }

    /** Python's CustomRoomDialog. */
    void editRoom() {
        LinearLayout box = dialogBox(getString(R.string.eq_room_title), getString(R.string.eq_room_info));
        box.addView(new Slider(this, getString(R.string.eq_room_amount), 0, 100, 5, v -> (int) v + "%", v -> {
            settings.customReverbAmount = (int) v;
            apply();
        }, getString(R.string.eq_room_amount_name)).show(settings.customReverbAmount).row);
        box.addView(new Slider(this, getString(R.string.eq_room_width), 0, 100, 5, v -> (int) v + "%", v -> {
            settings.customReverbWidth = (int) v;
            apply();
        }, getString(R.string.eq_room_width_name)).show(settings.customReverbWidth).row);
        openDialog = new Ui.Dialog(this)
                .setTitle(R.string.eq_room_title)
                .setView(scrolling(box))
                .setPositiveButton(R.string.close, null)
                .show();
    }

    /** Python's DolbyAtmosDialog. */
    void editAtmos() {
        LinearLayout box = dialogBox(getString(R.string.eq_atmos_heading), getString(R.string.eq_atmos_info));
        box.addView(new Slider(this, getString(R.string.eq_atmos_level), 0, 100, 5, v -> (int) v + "%", v -> {
            settings.atmosLevel = (int) v;
            apply();
        }, getString(R.string.eq_atmos_level_name)).show(settings.atmosLevel).row);
        box.addView(new Slider(this, getString(R.string.eq_atmos_spatial), 0, 100, 5, v -> (int) v + "%", v -> {
            settings.atmosSpatial = (int) v;
            apply();
        }, getString(R.string.eq_atmos_spatial_name)).show(settings.atmosSpatial).row);
        box.addView(new Slider(this, getString(R.string.eq_atmos_reverb), 0, 100, 5, v -> (int) v + "%", v -> {
            settings.atmosReverb = (int) v;
            apply();
        }, getString(R.string.eq_atmos_reverb_name)).show(settings.atmosReverb).row);
        openDialog = new Ui.Dialog(this)
                .setTitle(R.string.eq_atmos_title)
                .setView(scrolling(box))
                .setPositiveButton(R.string.close, null)
                .show();
    }

    private LinearLayout dialogBox(String heading, String info) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 8));
        TextView h = Ui.heading(this, heading, 17);
        h.setLayoutParams(Ui.wide(this, 4));
        box.addView(h);
        box.addView(Ui.text(this, info));
        Ui.polish(box);
        return box;
    }

    private ScrollView scrolling(View v) {
        ScrollView s = new ScrollView(this);
        s.addView(v);
        return s;
    }

    // ------------------------------------------------------------------ a slider TalkBack reads well

    interface Format { String of(double v); }
    interface Change { void to(double v); }

    /**
     * A labelled SeekBar with its value beside it. TalkBack reads the name and the value ("31Hz, 3 dB,
     * slider"); swiping up or down while it has focus (or the volume keys) moves it one step.
     */
    static final class Slider {
        final LinearLayout row;
        final TextView label, value;
        final SeekBar bar;
        final String name;
        final int min;
        final Format format;
        double current;
        private boolean quiet;

        Slider(Activity a, String label, int min, int max, int step, Format format, Change change) {
            this(a, label, min, max, step, format, change, null);
        }

        /** name: what TalkBack says before the value (Python's SetName); the label when null. */
        Slider(Activity a, String labelText, int min, int max, int step, Format format, Change change, String name) {
            this.min = min;
            this.format = format;
            this.name = Lang.ui(name != null ? name : labelText);
            row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setLayoutParams(Ui.wide(a, 4));
            label = new TextView(a);
            label.setText(Lang.ui(labelText));
            label.setTextSize(16);
            label.setMinWidth(Ui.dp(a, 64));
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bar = new SeekBar(a);
            bar.setMax(max - min);
            bar.setKeyProgressIncrement(step);
            bar.setMinimumHeight(Ui.dp(a, 48));
            value = new TextView(a);
            value.setTextSize(16);
            value.setMinWidth(Ui.dp(a, 64));
            value.setGravity(android.view.Gravity.END);
            value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(label);
            row.addView(bar, new LinearLayout.LayoutParams(0, Ui.dp(a, 48), 1f));
            row.addView(value);
            bar.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    if (Build.VERSION.SDK_INT >= 30) {
                        info.setContentDescription(Slider.this.name);
                        info.setStateDescription(format.of(current));
                    } else {
                        info.setContentDescription(Slider.this.name + ", " + format.of(current));
                    }
                }

                /** TalkBack's swipe up/down: one step (1 dB on a band), not SeekBar's default of 1/20 of the range. */
                @Override
                public boolean performAccessibilityAction(View host, int action, android.os.Bundle args) {
                    if ((action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                            || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) && bar.isEnabled()) {
                        int p = bar.getProgress() + (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? step : -step);
                        p = Math.max(0, Math.min(bar.getMax(), p));
                        if (p == bar.getProgress()) return false;
                        bar.setProgress(p);
                        return true;
                    }
                    return super.performAccessibilityAction(host, action, args);
                }
            });
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                    if (quiet) return;
                    current = progress + Slider.this.min;
                    showText();
                    change.to(current);
                }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
        }

        /** Shows a value without treating it as a change (a preset's levels, the saved settings). */
        Slider show(double v) {
            current = v;
            quiet = true;
            bar.setProgress((int) Math.round(v) - min);
            quiet = false;
            showText();
            return this;
        }

        void setEnabled(boolean on) {
            bar.setEnabled(on);
            label.setEnabled(on);
            value.setEnabled(on);
        }

        private void showText() {
            String v = format.of(current);
            value.setText(v);
            if (Build.VERSION.SDK_INT >= 30) {
                bar.setContentDescription(name);
                bar.setStateDescription(v);
            } else {
                bar.setContentDescription(name + ", " + v);
            }
        }
    }
}
