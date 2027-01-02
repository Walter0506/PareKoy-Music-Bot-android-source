package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;

import com.parekoy.bot.ProxyBridge;

/**
 * 1.4: the Proxy setting, saved once for the whole app (every server uses it), in the app's
 * private settings, which stay through app updates.
 */
final class ProxyStore {
    private ProxyStore() { }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("parekoy_proxy", Context.MODE_PRIVATE);
    }

    static ProxyBridge.Settings load(Context c) {
        SharedPreferences p = prefs(c);
        return new ProxyBridge.Settings(p.getBoolean("on", false), p.getString("type", "http"),
                p.getString("host", ""), p.getInt("port", 0), p.getString("user", ""), p.getString("pass", ""));
    }

    /** 2.20.22: true when the settings really reached the disk. It was apply() with the result
     *  thrown away, and the screen said "saved" either way. */
    static boolean save(Context c, ProxyBridge.Settings s) {
        boolean ok = prefs(c).edit().putBoolean("on", s.on).putString("type", s.type).putString("host", s.host)
                .putInt("port", s.port).putString("user", s.user).putString("pass", s.pass).commit();
        ProxyBridge.configure(s);
        return ok;
    }

    /** At app start: the saved proxy, before anything goes to YouTube. */
    static void apply(Context c, BotManager m) {
        ProxyBridge.log = line -> { try { m.appLog(line); } catch (Throwable ignored) { } };
        ProxyBridge.configure(load(c));
        AhangifyStore.apply(c);
    }
}
