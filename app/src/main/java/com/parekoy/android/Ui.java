package com.parekoy.android;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers for building the screens in code.
 *  1.5: visible labels, helper lines, On/Off in words, high contrast and 48 dp touch targets for
 *  low-vision users. All sizes are in sp, so they follow the phone's own font size setting. */
final class Ui {
    private Ui() { }

    /** 1.5 colours on the light (white) screens. Contrast against white: text about 18:1, helper
     *  lines about 10:1, hints about 7:1, field borders about 7:1. */
    static final int TEXT = 0xFF111111;
    static final int HELP = 0xFF3D3D3D;
    static final int HINT = 0xFF595959;
    static final int BORDER = 0xFF595959;
    /** Server status colours, always with words and a symbol beside them, never colour alone.
     *  Each is at least 7:1 on white. */
    static final int GREEN = 0xFF1B5E20, AMBER = 0xFF7A4100, RED = 0xFFB71C1C, GREY = 0xFF424242;
    /** 2.9: the one link on the About screen (about 6.5:1 on white), underlined as well, so it
     *  never relies on colour alone. */
    static final int LINK = 0xFF0B57D0;

    /** 1.5: a visible label for a field (16 sp, bold). */
    static TextView label(Context c, String text) {
        text = Lang.ui(text);
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(TEXT);
        t.setLayoutParams(wide(c, 14));
        return t;
    }

    /** 1.5: a short helper line under a label (14 sp), for what a field means. */
    static TextView help(Context c, String text) {
        text = Lang.ui(text);
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setTextColor(HELP);
        t.setLayoutParams(wide(c, 2));
        return t;
    }

    /** 1.5: a text box that can be seen: 16 sp text, a dark border all round, 48 dp tall at least. */
    static void styleField(android.widget.EditText e) {
        Context c = e.getContext();
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setTextColor(TEXT);
        e.setHintTextColor(HINT);
        e.setMinHeight(dp(c, 48));
        e.setMinimumHeight(dp(c, 48));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFFFF);
        bg.setCornerRadius(dp(c, 6));
        bg.setStroke(dp(c, 2), BORDER);
        e.setBackground(bg);
        int h = dp(c, 12), v = dp(c, 10);
        e.setPadding(h, v, h, v);
    }

    /**
     * 1.5: a labelled text box: the label always shows above the box (it doesn't go away when
     * typing, like a hint does), then a helper line when there is one, then the box. TalkBack
     * reads the label with the box (labelFor), once.
     */
    static android.widget.EditText field(Context c, LinearLayout root, String label, String helper, String value, int type) {
        TextView l = label(c, label);
        root.addView(l);
        if (helper != null && !helper.isEmpty()) root.addView(help(c, helper));
        android.widget.EditText e = new android.widget.EditText(c);
        e.setId(View.generateViewId());
        e.setInputType(type);
        e.setText(value);
        e.setSingleLine(true);
        styleField(e);
        LinearLayout.LayoutParams lp = wide(c, 4);
        e.setLayoutParams(lp);
        l.setLabelFor(e.getId());
        root.addView(e);
        return e;
    }

    /** 1.5: what a text box's visible label says (the TextView whose labelFor is it), or null. */
    static String labelOf(View e) {
        View p = e.getRootView();
        TextView l = findLabel(p, e.getId());
        return l == null ? null : l.getText().toString();
    }

    private static TextView findLabel(View v, int id) {
        if (v instanceof TextView && v.getLabelFor() == id && id != View.NO_ID) return (TextView) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView t = findLabel(g.getChildAt(i), id);
                if (t != null) return t;
            }
        }
        return null;
    }

    /**
     * 1.5: a check box that shows its state in words: "Encrypted: On" / "Encrypted: Off". TalkBack
     * reads the label and its own "checked" / "not checked" once (no "On" twice). then runs too,
     * when the box is ticked or unticked.
     */
    static void onOff(final android.widget.CompoundButton cb, final String label,
                      final android.widget.CompoundButton.OnCheckedChangeListener then) {
        onOffTr(cb, Lang.ui(label), then);
    }

    private static void onOffTr(final android.widget.CompoundButton cb, final String label,
                      final android.widget.CompoundButton.OnCheckedChangeListener then) {
        Context c = cb.getContext();
        cb.setContentDescription(label);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        cb.setTextColor(TEXT);
        cb.setMinHeight(dp(c, 48));
        cb.setMinimumHeight(dp(c, 48));
        cb.setText(stateText(c, label, cb.isChecked()));
        cb.setOnCheckedChangeListener((b, on) -> {
            b.setText(stateText(c, label, on));
            if (then != null) then.onCheckedChanged(b, on);
        });
    }

    static CharSequence stateText(Context c, String label, boolean on) {
        String st = c.getString(on ? R.string.on_word : R.string.off_word);
        android.text.SpannableString s = new android.text.SpannableString(label + ":  " + st);
        s.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), s.length() - st.length(), s.length(), 0);
        return s;
    }

    /**
     * 1.5: goes through a screen and makes what's on it easy to see: dark text on white, text boxes
     * with a border, and buttons, boxes, lists and sliders 48 dp tall at least. Views tagged
     * KEEP_COLOR (the coloured server status) keep their colour.
     */
    static void polish(View v) {
        Context c = v.getContext();
        if (v instanceof android.widget.EditText) {
            if (!(v.getBackground() instanceof GradientDrawable)) styleField((android.widget.EditText) v);
            else { ((TextView) v).setTextColor(TEXT); ((TextView) v).setHintTextColor(HINT); }
        } else if (v instanceof android.widget.CompoundButton || v instanceof Button) {
            v.setMinimumHeight(dp(c, 48));
            ((TextView) v).setMinHeight(dp(c, 48));
            if (v instanceof android.widget.CompoundButton) ((TextView) v).setTextColor(TEXT);
        } else if (v instanceof TextView) {
            if (v.getTag(R.id.keep_color) == null) ((TextView) v).setTextColor(
                    ((TextView) v).getCurrentTextColor() == HELP ? HELP : TEXT);
        } else if (v instanceof android.widget.Spinner || v instanceof android.widget.SeekBar) {
            v.setMinimumHeight(dp(c, 48));
        }
        if (v instanceof android.view.ViewGroup && !(v instanceof android.widget.AdapterView)) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) polish(g.getChildAt(i));
        }
    }

    /** 1.5: a text box for a dialog, with its visible label above it (read with it by TalkBack). */
    static LinearLayout dialogField(Context c, String label, android.widget.EditText e) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(c, 20);
        box.setPadding(pad, dp(c, 4), pad, 0);
        TextView l = label(c, label);
        box.addView(l);
        if (e.getId() == View.NO_ID) e.setId(View.generateViewId());
        e.setContentDescription(null);
        styleField(e);
        box.addView(e, wide(c, 4));
        l.setLabelFor(e.getId());
        return box;
    }

    /** 1.5: a row of buttons that share the width, so none is pushed off the screen at a large font. */
    static LinearLayout buttonRow(Context c, Button... bs) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(wide(c, 16));
        for (int i = 0; i < bs.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(c, 8);
            row.addView(bs[i], lp);
        }
        return row;
    }

    static int dp(Context c, int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static LinearLayout.LayoutParams wide(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topDp);
        return lp;
    }

    static TextView heading(Context c, String text, int sp) {
        text = Lang.ui(text);
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(TEXT);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        t.setLayoutParams(wide(c, 20));
        return t;
    }

    static TextView text(Context c, String text) {
        text = Lang.ui(text);
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTextColor(TEXT);
        t.setLayoutParams(wide(c, 6));
        return t;
    }

    static Button button(Context c, String text, String description, View.OnClickListener l) {
        text = Lang.ui(text);
        description = Lang.ui(description);
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        if (description != null) b.setContentDescription(description);
        b.setOnClickListener(l);
        return b;
    }

    static LinearLayout card(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(c, 12);
        box.setPadding(p, p, p, p);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(c, 8));
        bg.setStroke(dp(c, 1), 0x55888888);
        box.setBackground(bg);
        box.setLayoutParams(wide(c, 10));
        return box;
    }

    /** 1.9.2: a toast whose English text is shown in the app's language. */
    static android.widget.Toast toast(Context c, CharSequence text, int duration) {
        return android.widget.Toast.makeText(c, Lang.ui(text), duration);
    }

    static android.widget.Toast toast(Context c, int res, int duration) {
        return android.widget.Toast.makeText(c, res, duration);
    }

    /**
     * 1.9.2: a dialog builder whose English title, message, buttons and list items are shown in
     * the app's language (text from R.string already is). Used everywhere instead of
     * AlertDialog.Builder, so no dialog text is left out of the language file.
     */
    static class Dialog extends android.app.AlertDialog.Builder {
        Dialog(Context c) { super(c); }
        Dialog(Context c, int theme) { super(c, theme); }
        @Override public Dialog setTitle(CharSequence t) { super.setTitle(Lang.ui(t)); return this; }
        @Override public Dialog setTitle(int t) { super.setTitle(t); return this; }
        @Override public Dialog setMessage(CharSequence t) { super.setMessage(Lang.ui(t)); return this; }
        @Override public Dialog setMessage(int t) { super.setMessage(t); return this; }
        @Override public Dialog setPositiveButton(CharSequence t, android.content.DialogInterface.OnClickListener l) {
            super.setPositiveButton(Lang.ui(t), l); return this;
        }
        @Override public Dialog setPositiveButton(int t, android.content.DialogInterface.OnClickListener l) {
            super.setPositiveButton(t, l); return this;
        }
        @Override public Dialog setNegativeButton(CharSequence t, android.content.DialogInterface.OnClickListener l) {
            super.setNegativeButton(Lang.ui(t), l); return this;
        }
        @Override public Dialog setNegativeButton(int t, android.content.DialogInterface.OnClickListener l) {
            super.setNegativeButton(t, l); return this;
        }
        @Override public Dialog setNeutralButton(CharSequence t, android.content.DialogInterface.OnClickListener l) {
            super.setNeutralButton(Lang.ui(t), l); return this;
        }
        @Override public Dialog setNeutralButton(int t, android.content.DialogInterface.OnClickListener l) {
            super.setNeutralButton(t, l); return this;
        }
        @Override public Dialog setItems(CharSequence[] items, android.content.DialogInterface.OnClickListener l) {
            super.setItems(Lang.ui(items), l); return this;
        }
        @Override public Dialog setItems(int items, android.content.DialogInterface.OnClickListener l) {
            super.setItems(items, l); return this;
        }
        @Override public Dialog setSingleChoiceItems(CharSequence[] items, int checked, android.content.DialogInterface.OnClickListener l) {
            super.setSingleChoiceItems(Lang.ui(items), checked, l); return this;
        }
        @Override public Dialog setMultiChoiceItems(CharSequence[] items, boolean[] checked, android.content.DialogInterface.OnMultiChoiceClickListener l) {
            super.setMultiChoiceItems(Lang.ui(items), checked, l); return this;
        }
        @Override public Dialog setView(View v) { super.setView(v); return this; }
        @Override public Dialog setCancelable(boolean b) { super.setCancelable(b); return this; }
        @Override public Dialog setOnDismissListener(android.content.DialogInterface.OnDismissListener l) { super.setOnDismissListener(l); return this; }
        @Override public Dialog setOnCancelListener(android.content.DialogInterface.OnCancelListener l) { super.setOnCancelListener(l); return this; }
    }
}
