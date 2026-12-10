package com.parekoy.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 0.21: the two extra menu items of the Python bot ("Premium Feature" and "Merge Server (Bridge)").
 * Hidden until unlocked from the About box; Python's passwords are kept only as hashes.
 */
final class Extras {
    private Extras() { }

    static final int TAPS = 30;
    static final long TAP_GAP_MS = 4000;          // a longer pause starts the count again

    private static final String PREFS = "parekoy_ui";
    private static final String K_A = "ui_lm";      // Premium Feature (Listen Mode, Mic, Full Server View)
    static final String K_B = "ui_br";        // Merge Server (Bridge)
    // sha256("pk21:" + password) for Python's two passwords (yt_streamer.pyw, on_premium_feature / on_merge_server)
    private static final String H_A = "REPLACED-AT-RESTORE-TIME";
    private static final String H_B = "REPLACED-AT-RESTORE-TIME";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static boolean listenUnlocked(Context c) { return prefs(c).getBoolean(K_A, false); }
    static boolean mergeUnlocked(Context c) { return prefs(c).getBoolean(K_B, false); }
    static boolean anyUnlocked(Context c) { return listenUnlocked(c) || mergeUnlocked(c); }

    static boolean announce(Context c, String serverId) { return prefs(c).getBoolean("ann_" + serverId, false); }
    static void setAnnounce(Context c, String serverId, boolean on) { prefs(c).edit().putBoolean("ann_" + serverId, on).apply(); }

    static String hash(String pw) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(("pk21:" + pw).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** 0 = wrong, 1 = Premium Feature, 2 = Merge Server. */
    static int check(String pw) {
        String h = hash(pw == null ? "" : pw.trim());
        if (h.equals(H_A)) return 1;
        if (h.equals(H_B)) return 2;
        return 0;
    }

    /** Counts taps on the version line; the 30th in a row opens the password box. */
    static final class TapCounter {
        private int count;
        private long last;
        private final Runnable onThirty;

        TapCounter(Runnable onThirty) { this.onThirty = onThirty; }

        void tap() { tap(System.currentTimeMillis()); }

        void tap(long now) {
            if (now - last > TAP_GAP_MS) count = 0;
            last = now;
            if (++count >= TAPS) {
                count = 0;
                onThirty.run();
            }
        }

        void reset() { count = 0; last = 0; }

        int count() { return count; }
    }

    // ---------------------------------------------------------------- 0.22: Merge Server in More options

    /** For the tests: the last box this flow showed. */
    static AlertDialog lastMergeDialog;
    /** For the tests: how many servers count as running (null: the real number). */
    static java.util.function.IntSupplier runningForTest;

    /**
     * More options > Merge Server (Bridge), Python's on_enable_merge_server: the "Premium Feature" notice,
     * then "Password Required". A wrong password shows "Access Denied". Unlike Python, the right password
     * is remembered (as in 0.21), so later the item goes straight on. Then, like Python, it needs two
     * running servers before the screen opens.
     */
    static void openMerge(Activity a) {
        if (mergeUnlocked(a)) { mergeNeedsTwo(a); return; }
        lastMergeDialog = new Ui.Dialog(a)
                .setTitle(Lang.ui("Notice"))
                .setMessage("Premium Feature.\n\nAsk the developer for the password.")
                .setPositiveButton(R.string.ok, (x, y) -> askMergePassword(a))
                .show();
    }

    private static void askMergePassword(Activity a) {
        EditText pw = new EditText(a);
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pw.setSingleLine(true);
        lastMergeDialog = new Ui.Dialog(a)
                .setTitle(Lang.ui("Password Required"))
                .setView(Ui.dialogField(a, "Password", pw)) // 1.5: a visible label above the box
                .setPositiveButton(R.string.ok, (x, y) -> {
                    // only Merge Server's own password, like Python's menu item
                    if (check(pw.getText().toString()) != 2) {
                        lastMergeDialog = new Ui.Dialog(a)
                                .setTitle(Lang.ui("Access Denied"))
                                .setMessage("Incorrect password.")
                                .setPositiveButton(R.string.ok, null)
                                .show();
                        return;
                    }
                    prefs(a).edit().putBoolean(K_B, true).apply();
                    mergeNeedsTwo(a);
                })
                .setNegativeButton(Lang.ui("Cancel"), null)
                .create();
        lastMergeDialog.show();
        pw.requestFocus();
    }

    private static void mergeNeedsTwo(Activity a) {
        int running = runningForTest != null ? runningForTest.getAsInt() : BotManager.get(a).connectedBots().size();
        if (running < 2) {
            lastMergeDialog = new Ui.Dialog(a)
                    .setTitle(Lang.ui("Merge Server"))
                    .setMessage("You need TWO CONNECTED (Running) servers before using Merge Server. "
                            + "Connect both first, then try again.")
                    .setPositiveButton(R.string.ok, null)
                    .show();
            return;
        }
        lastMergeDialog = null;
        a.startActivity(new Intent(a, MergeActivity.class));
    }

    /** Python's "Password Required" box. Unlocks and opens the screen for whichever password it is. */
    static void askPassword(Activity a, Runnable afterUnlock) {
        EditText pw = new EditText(a);
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pw.setSingleLine(true);
        AlertDialog d = new Ui.Dialog(a)
                .setTitle(Lang.ui("Password Required"))
                .setView(Ui.dialogField(a, "Password", pw)) // 1.5: a visible label above the box
                .setPositiveButton(R.string.ok, (x, y) -> {
                    int which = check(pw.getText().toString());
                    if (which == 0) {
                        Ui.toast(a, "Incorrect password.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    prefs(a).edit().putBoolean(which == 1 ? K_A : K_B, true).apply();
                    if (afterUnlock != null) afterUnlock.run();
                    // 0.22: Merge Server lives in More options now; its password here still unlocks it
                    if (which == 1) a.startActivity(new Intent(a, ListenActivity.class));
                    else mergeNeedsTwo(a);
                })
                .setNegativeButton(Lang.ui("Cancel"), null)
                .create();
        d.show();
        pw.requestFocus();
    }
}
