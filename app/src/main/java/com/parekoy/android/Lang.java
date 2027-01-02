package com.parekoy.android;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;

import com.parekoy.bot.I18n;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 1.9: the app's language. 1.9.1: English is built in and is the default; other languages are
 * translation files in the language folder inside the Parekoy folder (Parekoy/language/fa.txt and
 * so on, see I18n.template for the format). The app no longer follows the phone's language.
 *
 * App screens: wrap() gives every screen and the service a context whose Resources look each
 * string up in the chosen file first (app.NAME lines), so getString(R.string.x) needs no change.
 * Text the code builds in English goes through ui(), the same lookup as the bot's messages.
 */
public final class Lang {
    private Lang() { }

    static final String PREF = "app_language";   // "" or "en" = English
    static final String FOLDER = "language";

    /** The language folder: Parekoy/language when Parekoy may use shared storage, else the
     *  app's own Android/data/com.parekoy.android/files/Parekoy/language. */
    static File folder(Context c) {
        if (c != null && Storage.hasAccess(c)) {
            File d = new File(Storage.sharedRoot(), FOLDER);
            if (d.isDirectory() || d.mkdirs()) return d;
        }
        return c == null ? null : new File(Storage.appRoot(c), FOLDER);
    }

    private static volatile boolean templateWritten;

    /** Points I18n at the folder and reads the files again (app start, a language picked). */
    static void loadFolder(Context c) {
        try {
            File d = folder(c);
            if (d != null && !d.equals(I18n.dir())) I18n.setDir(d);
            else I18n.reload();
        } catch (Throwable ignored) { }
        cached = null;
        generation++;
    }

    /** Writes template.txt (every app and bot string in English) into the folder, in the background. */
    static void writeTemplate(final Context c) {
        final Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        new Thread(() -> {
            try {
                File d = folder(app);
                if (d == null) return;
                String ver = "";
                try { ver = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName; } catch (Throwable ignored) { }
                I18n.writeTemplate(d, ver, englishStrings(app));
                templateWritten = true;
            } catch (Throwable ignored) { }
        }, "parekoy-lang-template").start();
    }

    /** Every app string (R.string), by its resource name, in English. */
    static Map<String, String> englishStrings(Context c) {
        Map<String, String> out = new HashMap<>();
        Resources r = c.getResources();
        if (r instanceof LangResources) r = ((LangResources) r).base;
        for (java.lang.reflect.Field f : R.string.class.getFields()) {
            try {
                int id = f.getInt(null);
                out.put(f.getName(), r.getString(id));
            } catch (Throwable ignored) { }
        }
        return out;
    }

    /** Codes in the list: English first, then each file in the folder, by its language's name. */
    static String[] codes() {
        List<String> all = new ArrayList<>();
        all.add("en");
        try { all.addAll(I18n.available()); } catch (Throwable ignored) { }
        return all.toArray(new String[0]);
    }

    /** "fa" -> the name its file gives (language.name), "en" -> English. */
    static String name(String code) {
        return I18n.name(code);
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("parekoy", Context.MODE_PRIVATE);
    }

    /** The owner's choice, "en" for English (also when the choice was 1.9's "phone language"). */
    static String chosen(Context c) {
        String s;
        try { s = prefs(c).getString(PREF, ""); } catch (Exception e) { s = ""; }
        return s == null || s.isEmpty() ? "en" : s;
    }

    /** 2.20.22: true when the choice reached the disk. It used to be thrown away, so a language
     *  that could not be written went back to the old one at the next start with no word. */
    static boolean choose(Context c, String code) {
        boolean ok = prefs(c).edit().putString(PREF, code == null || code.isEmpty() ? "en" : code).commit();
        loadFolder(c);
        return ok;
    }

    private static volatile String cached;

    /** The app's language code now: the owner's choice when its file is there, else English. */
    static String code(Context c) {
        String s = cached;
        if (s != null) return s;
        String ch = c == null ? "en" : chosen(c);
        s = I18n.has(ch) ? ch : "en";
        cached = s;
        return s;
    }

    /** Forget the cached code. */
    static void refresh() { cached = null; generation++; }

    /** The locale used for a code's layout direction and number formats. */
    static Locale locale(String code) {
        if (code == null || code.isEmpty() || "en".equals(code)) return Locale.ENGLISH;
        Locale l = Locale.forLanguageTag(code.replace('_', '-'));
        boolean wantRtl = I18n.rtl(code);
        boolean isRtl = android.text.TextUtils.getLayoutDirectionFromLocale(l) == android.view.View.LAYOUT_DIRECTION_RTL;
        if (wantRtl != isRtl || l.getLanguage().isEmpty()) {
            // a code Android doesn't know, or its file says the other direction
            return wantRtl ? new Locale("ar") : Locale.ENGLISH;
        }
        return l;
    }

    /** For attachBaseContext: a context in the owner's language. 1.9.2: always wrapped, and the
     *  wrapper looks the language up each time, so the app's own context (BotManager, the
     *  service, the yt-dlp and update messages) follows a language picked later too; 1.9.1 kept
     *  the app context in the language it had when the app started, so some lines stayed English. */
    static Context wrap(Context base) {
        loadFolder(base);
        if (!templateWritten) writeTemplate(base);
        String code = code(base);
        Context c = base;
        if (!"en".equals(code)) {
            Locale l = locale(code);
            Locale.setDefault(l);
            Configuration cfg = new Configuration(base.getResources().getConfiguration());
            cfg.setLocales(new LocaleList(l));
            cfg.setLayoutDirection(l);
            c = base.createConfigurationContext(cfg);
        }
        return new LangContext(c);
    }

    /** 1.9.3: the app's own start (ParekoyApp): reads the language folder and writes en.txt and
     *  template.txt, without wrapping the app's base context (see ParekoyApp.attachBaseContext). */
    static void prepare(Context app) {
        loadFolder(app);
        if (!templateWritten) writeTemplate(app);
        String code = code(app);
        if (!"en".equals(code)) Locale.setDefault(locale(code));
    }

    /** 1.9.3: a low-RAM phone is short of memory: drop the translated log lines kept for reuse. */
    static void trimCaches() {
        synchronized (logCache) { logCache.clear(); }
    }

    /** Bumped when the folder is read again, so cached screen text is looked up again. */
    private static volatile int generation;

    /** A context whose Resources read the language file first. */
    static final class LangContext extends ContextWrapper {
        private final LangResources res;
        LangContext(Context base) {
            super(base);
            res = new LangResources(base.getResources());
        }
        @Override public Resources getResources() { return res; }
    }

    /** Resources that give the language file's app.NAME text for a string, else the English. */
    @SuppressWarnings("deprecation")
    static final class LangResources extends Resources {
        final Resources base;
        private final Map<Integer, CharSequence> cache = new java.util.concurrent.ConcurrentHashMap<>();
        private volatile String cacheCode = "";
        private volatile int cacheGen = -1;
        private static final CharSequence NONE = "\u0000none";

        LangResources(Resources base) {
            super(base.getAssets(), base.getDisplayMetrics(), base.getConfiguration());
            this.base = base;
        }

        /** 1.9.3: a change made through these resources (the app's, see ParekoyApp.getResources)
         *  also reaches Android's own, so the two never differ. */
        @Override public void updateConfiguration(Configuration config, android.util.DisplayMetrics metrics) {
            super.updateConfiguration(config, metrics);
            if (base != null && base != this) base.updateConfiguration(config, metrics);
        }

        private CharSequence translated(int id) {
            String code = cached;
            if (code == null) {
                // 1.9.3: the app's own resources can be asked for before the app has started (a
                // provider); then English, without fixing the choice as English for later
                Context ctx = BotManager.appContext();
                if (ctx == null) return null;
                code = code(ctx);
            }
            if (code == null || "en".equals(code)) return null;
            if (!code.equals(cacheCode) || cacheGen != generation) {
                cache.clear();
                cacheCode = code;
                cacheGen = generation;
            }
            CharSequence c = cache.get(id);
            if (c != null) return c == NONE ? null : c;
            String t = null;
            try {
                if ("string".equals(base.getResourceTypeName(id))) {
                    String en = base.getString(id);
                    t = I18n.app(code, base.getResourceEntryName(id), en);
                }
            } catch (Throwable ignored) { }
            // 1.9.2: a miss is not remembered while the file isn't read yet (it's read again soon)
            if (t != null || I18n.has(code)) cache.put(id, t == null ? NONE : t);
            return t;
        }

        @Override public CharSequence getText(int id) throws NotFoundException {
            CharSequence t = translated(id);
            return t != null ? t : base.getText(id);
        }

        @Override public CharSequence getText(int id, CharSequence def) {
            CharSequence t = translated(id);
            return t != null ? t : base.getText(id, def);
        }

        @Override public String getString(int id) throws NotFoundException {
            CharSequence t = translated(id);
            return t != null ? t.toString() : base.getString(id);
        }

        @Override public String getString(int id, Object... args) throws NotFoundException {
            CharSequence t = translated(id);
            if (t == null) return base.getString(id, args);
            try {
                return String.format(getConfiguration().getLocales().get(0), t.toString(), args);
            } catch (Throwable e) {
                return base.getString(id, args);   // a broken placeholder: English
            }
        }
    }

    private static final java.util.regex.Pattern LOG_LINE =
            java.util.regex.Pattern.compile("^(\\d\\d:\\d\\d:\\d\\d )([^:\\n]{1,80}: )(.*)$", java.util.regex.Pattern.DOTALL);
    private static final Map<String, String> logCache = new java.util.LinkedHashMap<String, String>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 1500; }
    };
    private static String logCacheKey = "";

    /**
     * 1.9.2: one Log screen line ("12:01:02 Server: message") in the app's language: the time
     * and the server's name stay, the message is translated where the language file has its
     * line, and what the line carries (song titles, links, error text from yt-dlp or ffmpeg)
     * stays as it is. The log itself keeps English, so a copied log can still be read by Elle.
     */
    static String logLine(String line) {
        String code = cached != null ? cached : code(BotManager.appContext());
        if ("en".equals(code) || line == null) return line;
        synchronized (logCache) {
            String k = code + "/" + generation;
            if (!k.equals(logCacheKey)) { logCache.clear(); logCacheKey = k; }
            String hit = logCache.get(line);
            if (hit != null) return hit;
        }
        String r;
        java.util.regex.Matcher m = LOG_LINE.matcher(line);
        if (m.matches()) {
            String who = m.group(2);
            String name = who.substring(0, who.length() - 2);
            if (BotManager.APP.equals(name)) who = ui(name) + ": ";
            r = m.group(1) + who + ui(m.group(3));
        } else {
            r = ui(line);
        }
        synchronized (logCache) { logCache.put(line, r); }
        return r;
    }

    /** 1.9.2: an R.string text in the language picked now, whatever context is at hand. */
    static String str(Context c, int id, Object... args) {
        Resources r = c.getResources();
        if (r instanceof LangResources) r = ((LangResources) r).base;
        String en = r.getString(id);
        String code = cached != null ? cached : code(c);
        String t = "en".equals(code) ? null : I18n.app(code, r.getResourceEntryName(id), en);
        String f = t != null ? t : en;
        if (args.length == 0) return f;
        try { return String.format(locale(code), f, args); }
        catch (Throwable e) { return String.format(Locale.ROOT, en, args); }
    }

    /**
     * 1.9.2: text the code builds from an English template with {0}, {1} placeholders: the
     * language file's line for that template (its msg.* key, the same key the template lists)
     * with the values put in, else the English. A line whose placeholders aren't the English's
     * is shown in English.
     */
    public static String fmt(String template, Object... args) {
        String c = cached;
        if (c == null) c = code(BotManager.appContext());
        return I18n.fmt(c, template, args);
    }

    /** For text the code still builds in English: the same lookup the bot's messages use. */
    public static String ui(Object text) {
        if (text == null) return null;
        String s = text.toString();
        String c = cached;
        if (c == null) c = code(BotManager.appContext());
        return I18n.tr(s, c, false);
    }

    public static String ui(String text) { return ui((Object) text); }

    public static CharSequence ui(CharSequence text) {
        if (text == null) return null;
        if (!(text instanceof String)) return text;   // styled text stays as it is
        return ui((Object) text);
    }

    /** Each item of a list. */
    public static String[] ui(String[] items) {
        if (items == null) return null;
        String[] out = new String[items.length];
        for (int i = 0; i < items.length; i++) out[i] = ui((Object) items[i]);
        return out;
    }

    public static CharSequence[] ui(CharSequence[] items) {
        if (items == null) return null;
        CharSequence[] out = new CharSequence[items.length];
        for (int i = 0; i < items.length; i++) out[i] = ui(items[i]);
        return out;
    }

    /** The language the bot speaks on a server: the server's choice when its file is there, else the app's. */
    static String bot(Context c, String server) {
        if (server != null && !server.isEmpty() && !"auto".equals(server) && I18n.has(server)) return server;
        return code(c);
    }
}
