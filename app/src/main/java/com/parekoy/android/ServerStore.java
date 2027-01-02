package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

/** Saved servers, kept on the phone in the app's private settings. */
public final class ServerStore {
    private static final String PREFS = "parekoy";
    private static final String KEY = "servers";
    /**
     * 2.20.14: a second copy of the list, so a list that goes missing can be got back. A user on
     * 2.20.13 lost his servers around signing in with Google; whatever took them, the app kept no
     * second copy and had nothing to fall back on.
     *
     * It lives in its own settings file, not in "parekoy": a backup carries every key of "parekoy",
     * and a second copy there would have put the server passwords into a backup as plain text.
     */
    private static final String COPY_PREFS = "parekoy_servers";
    private static final String COPY = "copy";

    private ServerStore() { }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SharedPreferences copyPrefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(COPY_PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized List<ServerProfile> load(Context c) {
        List<ServerProfile> out = read(prefs(c).getString(KEY, "[]"));
        if (out.isEmpty()) {
            // 2.20.14: the main list is gone or unreadable. The second copy is only used when the
            // main one is missing or damaged, never when the owner really deleted every server,
            // because deleting the last one saves "[]" to both copies.
            String raw = prefs(c).getString(KEY, "");
            boolean damaged = raw == null || raw.trim().isEmpty() || read(raw).isEmpty() && !"[]".equals(raw.trim());
            if (damaged) {
                List<ServerProfile> copy = read(copyPrefs(c).getString(COPY, "[]"));
                if (!copy.isEmpty()) {
                    save(c, copy);   // put the main list back, then hand it over
                    return copy;
                }
            }
        }
        return out;
    }

    /** The profiles in this stored JSON, skipping only an entry that cannot be read. */
    private static List<ServerProfile> read(String json) {
        List<ServerProfile> out = new ArrayList<>();
        JSONArray a;
        try {
            a = new JSONArray(json == null || json.trim().isEmpty() ? "[]" : json);
        } catch (JSONException e) {
            // 1.9.17 fix: the whole list used to be thrown away here, and the next put() or delete()
            // then saved the empty list, so one damaged entry wiped every saved server. Nothing is
            // dropped now unless it is really unreadable, and one bad entry never hides the others.
            return out;
        }
        for (int i = 0; i < a.length(); i++) {
            try { out.add(ServerProfile.fromJson(a.getJSONObject(i))); }
            catch (JSONException ignored) { }
        }
        return out;
    }

    /** 2.20.22: true when the list really reached the disk. commit() reports it, and a phone with no
     *  room used to lose the server it had just been told about without a word. */
    private static boolean save(Context c, List<ServerProfile> list) {
        JSONArray a = new JSONArray();
        for (ServerProfile p : list) {
            // 1.9.22: one try around the whole loop meant the first profile that could not be
            // written also dropped every profile after it, silently. Skip only the bad one.
            try { a.put(p.toJson()); } catch (Exception ignored) { }
        }
        // 2.20.14: commit, not apply - the save is on disk before the call returns, so a Google
        // sign-in sheet (or anything else that can end the process) cannot lose a server that was
        // just added. Both copies are written together.
        boolean one = prefs(c).edit().putString(KEY, a.toString()).commit();
        boolean two = copyPrefs(c).edit().putString(COPY, a.toString()).commit();
        return one && two;
    }

    public static synchronized ServerProfile get(Context c, String id) {
        for (ServerProfile p : load(c)) if (p.id.equals(id)) return p;
        return null;
    }

    /** Adds the server, or replaces the saved one with the same id. */
    public static synchronized boolean put(Context c, ServerProfile p) {
        List<ServerProfile> list = load(c);
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(p.id)) { list.set(i, p); replaced = true; break; }
        }
        if (!replaced) list.add(p);
        return save(c, list);
    }

    public static synchronized void delete(Context c, String id) {
        List<ServerProfile> list = load(c);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id.equals(id)) list.remove(i);
        save(c, list);
    }
}
