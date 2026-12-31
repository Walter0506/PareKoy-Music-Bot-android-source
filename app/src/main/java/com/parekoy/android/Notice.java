package com.parekoy.android;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/**
 * 2.20.9: the notice the owner publishes for everybody.
 *
 * One notice is live at a time. On launch, after the sign-in gate, the app asks the script for it
 * and shows it if this phone has not shown that one before; the id of the last one shown is kept,
 * so the same notice never comes back. It is a dialog with one button, it can be dismissed, and it
 * never stands between the person and the app.
 *
 * Offline: nothing is fetched, nothing is shown, nothing is queued. The next launch tries again.
 */
final class Notice {

    private Notice() { }

    static final String PREFS = "notice";
    private static final String SEEN = "seen";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String seenId(Context c) {
        String s = prefs(c).getString(SEEN, "");
        return s == null ? "" : s;
    }

    static void markSeen(Context c, String id) {
        prefs(c).edit().putString(SEEN, id == null ? "" : id).apply();
    }

    /** The notice the script returned, or null when there is none or it cannot be read. */
    static JSONObject parse(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(t);
            String body = o.optString("text", "");
            String id = o.optString("id", "");
            if (body.trim().isEmpty() || id.trim().isEmpty()) return null;
            return o;
        } catch (Exception e) {
            return null;
        }
    }

    /** True when this phone should show this notice: it is new to it. */
    static boolean isNew(Context c, JSONObject notice) {
        if (notice == null) return false;
        String id = notice.optString("id", "");
        if (id.isEmpty()) return false;
        return !id.equals(seenId(c));
    }

    /**
     * Asks for the notice and shows it if it is new. Called from the main screen once the person is
     * inside the app; the fetch runs on a background thread and a failure says nothing at all.
     */
    static void checkAndShow(final Activity a) {
        if (!FeedbackConfig.canSend() || !GoogleSignIn.signedIn(a)) return;
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            final String text = FeedbackSender.getNotice(FeedbackConfig.scriptUrl());
            final JSONObject n = parse(text);
            if (n != null) {
                // 2.20.12: the same notice goes into the channel of every server that is connected
                // and has it switched on, once per notice, whether or not this phone has seen it
                final String id = n.optString("id", "");
                final String body = n.optString("text", "");
                new Thread(() -> NoticeToChannel.post(app, id, body), "parekoy-notice-channel").start();
            }
            if (!isNew(app, n)) return;
            a.runOnUiThread(() -> show(a, n));
        }).start();
    }

    static void show(final Activity a, final JSONObject n) {
        if (a == null || a.isFinishing() || n == null) return;
        final String id = n.optString("id", "");
        Ui.Dialog builder = new Ui.Dialog(a);
        builder.setTitle(R.string.notice_title)
                .setMessage(n.optString("text", ""))
                .setPositiveButton(R.string.notice_ok, (d, w) -> markSeen(a, id));
        android.app.AlertDialog d = builder.show();
        // remembered the moment it is on screen, so a phone closed with the notice up does not
        // show it again next time
        markSeen(a, id);
        d.setOnDismissListener(x -> markSeen(a, id));
    }
}
