package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * 2.20.0: the co-developer addresses, and the admin code that lets this phone change them.
 *
 * The code is made ON THE PHONE, here, and never leaves it: Walter copies it from the Co-developers
 * screen straight into the Apps Script property ADMIN_SECRET, so it never travels through a chat,
 * an email or a build. Only the phone that holds it can change the list.
 *
 * The list itself lives on his Google account (the script's RECIPIENTS property is what the script
 * actually mails). This class keeps the copy the screen shows and pushes changes when the script
 * URL is set up; until then the list is kept locally and the screen says so.
 */
final class CoDevStore {

    private CoDevStore() { }

    static final String PREFS = "feedback_coders";
    private static final String SECRET = "secret";
    private static final String LIST = "list";

    /** No 0/O/1/l/I: this code gets typed by hand, or read out to someone. */
    static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    static final int CODE_LENGTH = 24;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String secret(Context c) {
        String s = prefs(c).getString(SECRET, "");
        return s == null ? "" : s;
    }

    static void saveSecret(Context c, String s) {
        prefs(c).edit().putString(SECRET, s == null ? "" : s.trim()).apply();
    }

    /** A fresh admin code, made on this phone with the phone's own randomness. */
    static String newCode() {
        SecureRandom r = new SecureRandom();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) b.append(ALPHABET.charAt(r.nextInt(ALPHABET.length())));
        return b.toString();
    }

    /** The addresses, in the order they were added. */
    static List<String> list(Context c) {
        List<String> out = new ArrayList<>();
        String raw = prefs(c).getString(LIST, "");
        if (raw == null) return out;
        for (String p : raw.split(",")) {
            String s = p.trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    static void save(Context c, List<String> emails) {
        StringBuilder b = new StringBuilder();
        for (String e : emails) {
            if (e == null || e.trim().isEmpty()) continue;
            if (b.length() > 0) b.append(',');
            b.append(e.trim());
        }
        prefs(c).edit().putString(LIST, b.toString()).apply();
    }

    /** True when it looks like an email address: something@something.tld. */
    static boolean looksLikeEmail(String s) {
        if (s == null) return false;
        String t = s.trim();
        int at = t.indexOf('@');
        if (at <= 0 || at != t.lastIndexOf('@')) return false;
        if (at == t.length() - 1) return false;
        String host = t.substring(at + 1);
        int dot = host.indexOf('.');
        if (dot <= 0 || dot == host.length() - 1) return false;
        if (t.indexOf(' ') >= 0) return false;
        return true;
    }

    /** Adds an address. Returns false when it is not one, or is already there. */
    static boolean add(Context c, String email) {
        if (!looksLikeEmail(email)) return false;
        List<String> all = list(c);
        for (String e : all) if (e.equalsIgnoreCase(email.trim())) return false;
        all.add(email.trim());
        save(c, all);
        return true;
    }

    static boolean remove(Context c, String email) {
        List<String> all = list(c);
        boolean found = false;
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).equalsIgnoreCase(email)) { all.remove(i); found = true; }
        }
        if (found) save(c, all);
        return found;
    }
}
