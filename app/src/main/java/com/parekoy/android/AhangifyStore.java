package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;

import com.parekoy.bot.Ahangify;

/**
 * 1.4: the Ahangify account, saved on the phone in the app's private settings (kept through app
 * updates): the username or email, the password (to sign in again by itself when the site's
 * sign-in runs out), the account name, and the site's cookies, which change as the site answers.
 */
final class AhangifyStore {
    private AhangifyStore() { }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("parekoy_ahangify", Context.MODE_PRIVATE);
    }

    static void apply(Context c) {
        final Context app = c.getApplicationContext();
        SharedPreferences p = prefs(app);
        Ahangify.Account a = new Ahangify.Account();
        a.user = p.getString("user", "");
        a.pass = p.getString("pass", "");
        a.name = p.getString("name", "");
        Ahangify.cookiesFromText(a, p.getString("cookies", ""));
        Ahangify.setAccount(a);
        // 2.20.22: commit and check. This runs when the login changes, and an apply() that quietly
        // failed left the account looking signed in until the next start, when it was gone.
        Ahangify.saver = acc -> {
            boolean ok = prefs(app).edit().putString("user", acc.user).putString("pass", acc.pass)
                    .putString("name", acc.name).putString("cookies", Ahangify.cookiesToText(acc)).commit();
            if (!ok) {
                try { botLog(app, "Ahangify: the account could not be saved on the phone; it will have to be signed in again"); }
                catch (Throwable ignored) { }
            }
        };
    }

    private static void botLog(Context c, String line) {
        try { BotManager.get(c).appLog(line); } catch (Throwable ignored) { }
    }
}
