package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * 2.20.12: the notice the owner publishes, written in the channel by the bot itself.
 *
 * Walter asked for the notice to reach the people who are sitting in a server's channel, not only
 * the people who open the app. So the same notice the app fetches is also posted as a channel
 * message, with three rules:
 *
 *  - once per notice per server: the id of the last notice posted there is kept, so a restart, a
 *    reconnect or a second launch never repeats it;
 *  - only on servers that are connected right now (BotManager.connectedBots), because a bot that
 *    is not in the channel has nowhere to write;
 *  - only on servers where the owner switched it on (ServerProfile.noticeToChannel), so a server
 *    used for testing or for something else is never touched.
 *
 * A server that was off when a notice went out gets it the next time it is connected and the app
 * fetches the same notice again. Nothing is queued while offline, and nothing here ever fails in
 * front of anyone.
 */
final class NoticeToChannel {

    private NoticeToChannel() { }

    /** The same file the notice itself uses: what this phone has shown, and what each server has. */
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Notice.PREFS, Context.MODE_PRIVATE);
    }

    private static String key(String serverId) { return "sent_" + serverId; }

    /** The last notice this server was given, or "" when none. */
    static String sentId(Context c, String serverId) {
        String s = prefs(c).getString(key(serverId), "");
        return s == null ? "" : s;
    }

    static void markSent(Context c, String serverId, String noticeId) {
        prefs(c).edit().putString(key(serverId), noticeId == null ? "" : noticeId).apply();
    }

    /**
     * The servers that should get this notice now. ids are the {id, title} pairs from
     * BotManager.connectedBots(); this is the whole rule, kept apart so it can be tested without a
     * real connection.
     */
    static List<String> due(Context c, String noticeId, List<String[]> connected) {
        List<String> out = new ArrayList<>();
        if (noticeId == null || noticeId.trim().isEmpty() || connected == null) return out;
        String id0 = noticeId.trim();
        for (String[] row : connected) {
            if (row == null || row.length == 0) continue;
            String id = row[0];
            if (id == null || id.isEmpty()) continue;
            ServerProfile p = ServerStore.get(c, id);
            if (p == null || !p.noticeToChannel) continue;
            if (id0.equals(sentId(c, id))) continue;
            out.add(id);
        }
        return out;
    }

    /**
     * Writes the notice in every server that is due. Runs off the main thread; the bot queues the
     * line on its own task list. Returns how many servers it was handed to.
     */
    static int post(Context c, String noticeId, String text) {
        if (text == null || text.trim().isEmpty()) return 0;
        String body = text.trim();
        BotManager m;
        try {
            m = BotManager.get(c);
        } catch (Throwable e) {
            return 0;
        }
        List<String> ids = due(c, noticeId, m.connectedBots());
        int sent = 0;
        for (String id : ids) {
            try {
                com.parekoy.bot.ParekoyBot b = m.botFor(id);
                if (b == null || !b.isRunning()) continue;
                b.postNotice(body);
                markSent(c, id, noticeId);
                sent++;
            } catch (Throwable ignored) {
                // one server's problem never stops the others
            }
        }
        return sent;
    }
}
