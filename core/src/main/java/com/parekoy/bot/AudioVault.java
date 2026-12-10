package com.parekoy.bot;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 1.9.5 (Elle), a &lt;title&gt;: AudioVault (audiovault.net), the free community site with the sound of
 * audio-described movies and TV shows as MP3s. Searching is open to everyone (GET /movies?search=),
 * downloading needs a free account. The phone signs in once in More options, AudioVault, with the
 * site's own login form (Laravel: GET /login for the _token and the session cookies, then POST /login
 * with email, password and remember=on). Only the site's cookies are kept (remember_web_* stays
 * signed in for a long time); the password is never saved, logged or printed. ffmpeg plays
 * /download/&lt;id&gt; with those cookies, the same way the other sources play.
 */
public final class AudioVault {
    private AudioVault() { }

    public static final String SITE = "https://audiovault.net";
    /** A normal browser's name: Cloudflare in front of the site refuses unknown programs (403). */
    static final String UA = Bilibili.UA;

    private static final Pattern TOKEN = Pattern.compile("name=\"_token\"\\s+value=\"([^\"]+)\"");
    private static final Pattern TOKEN2 = Pattern.compile("value=\"([^\"]+)\"\\s+name=\"_token\"");
    private static final Pattern ROW = Pattern.compile(
            "<tr>\\s*<td>\\s*(\\d+)\\s*</td>\\s*<td>\\s*(.*?)\\s*</td>\\s*<td>.*?href=\"[^\"]*/download/(\\d+)\"",
            Pattern.DOTALL);
    private static final Pattern LINK = Pattern.compile("(?i)^(?:https?://)?(?:www\\.)?audiovault\\.net/download/(\\d{1,9})/?$");
    private static final Pattern ERROR = Pattern.compile(
            "(?is)<(?:strong|span|div)[^>]*(?:invalid-feedback|alert|error)[^>]*>(.*?)</(?:strong|span|div)>");
    private static final Pattern FOREIGN = Pattern.compile(
            "(?i)\\[[^\\]]*\\b(french|german|spanish|castilian|latin|italian|portuguese|brazilian|dutch|polish|czech|russian|"
            + "japanese|korean|chinese|mandarin|cantonese|hindi|arabic|turkish|swedish|danish|norwegian|finnish|hungarian|greek|"
            + "hebrew|catalan|flemish|ukrainian|romanian|vietnamese|thai|indonesian|tagalog|filipino)\\b");
    private static final Pattern STRONG = Pattern.compile("(?is)<strong>(.*?)</strong>");

    public static final String NEED_ACCOUNT = "AudioVault isn't signed in. Sign in first on the bot's phone in the Parekoy app: More options, AudioVault.";
    public static final String EXPIRED = "The AudioVault sign-in has run out. Sign in again on the bot's phone: More options, AudioVault.";

    /** The account: the email it signed in with and the site's cookies. Never the password. */
    public static final class Account {
        public String email = "";
        public final Map<String, String> cookies = new LinkedHashMap<>();
        public boolean signedIn() { return !email.isEmpty() && !cookies.isEmpty(); }
    }

    /** One movie in the search results. */
    public static final class Result {
        public final String id, title;
        Result(String id, String title) { this.id = id; this.title = title; }
        public String url() { return SITE + "/download/" + id; }
    }

    private static volatile Account account = new Account();
    /** The app saves the account here (encrypted on the phone); the Linux tests keep it in memory. */
    public static volatile java.util.function.Consumer<Account> saver = a -> { };
    /** Titles of results seen, by id, so the player can name a download link. */
    private static final Map<String, String> TITLES = Collections.synchronizedMap(new LinkedHashMap<String, String>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 500; }
    });
    /** For the tests: another site address (a local mock). */
    static volatile String base = SITE;

    public static Account account() { return account; }
    public static void setAccount(Account a) { account = a == null ? new Account() : a; }
    public static boolean signedIn() { return account.signedIn(); }

    /** The id of an AudioVault download link, or null. */
    public static String id(String q) {
        if (q == null) return null;
        Matcher m = LINK.matcher(q.trim());
        if (m.find()) return m.group(1);
        String b = base.replaceFirst("^https?://", "");
        if (!b.equals("audiovault.net")) {
            Matcher t = Pattern.compile("^(?:https?://)?" + Pattern.quote(b) + "/download/(\\d{1,9})/?$").matcher(q.trim());
            if (t.find()) return t.group(1);
        }
        return null;
    }

    static String link(String id) { return base + "/download/" + id; }

    public static String titleOf(String id) { return TITLES.get(id); }

    // ------------------------------------------------------------------ sign in and out

    /** Signs in with the site's own login form. Returns the email on success; throws with a
     *  clear reason (wrong email or password, too many tries, site blocked) on failure. The
     *  password is only sent to the site and never kept. */
    public static String signIn(String email, String password) throws Exception {
        email = email == null ? "" : email.trim();
        if (email.isEmpty() || password == null || password.isEmpty())
            throw new Exception("enter the AudioVault email and password");
        Map<String, String> jar = new LinkedHashMap<>();
        Resp page = request("GET", base + "/login", null, jar, null);
        if (page.code == 403 || page.body.contains("Just a moment..."))
            throw new Exception("AudioVault's protection (Cloudflare) blocked the sign-in; try again in a few minutes");
        if (page.code != 200) throw new Exception("AudioVault answered " + page.code);
        String token = token(page.body);
        if (token == null) throw new Exception("AudioVault's sign-in page has changed (no form found)");
        String form = "_token=" + enc(token) + "&email=" + enc(email) + "&password=" + enc(password) + "&remember=on";
        Resp r = request("POST", base + "/login", form, jar, base + "/login");
        if (r.code == 419) throw new Exception("AudioVault refused the sign-in (page expired); try again");
        if (r.code == 429) throw new Exception("too many sign-in tries; wait a minute and try again");
        if (r.code == 403) throw new Exception("AudioVault's protection (Cloudflare) blocked the sign-in; try again in a few minutes");
        String loc = r.location == null ? "" : r.location;
        if (r.code / 100 == 3 && isLoginPage(loc)) {
            // Laravel sends a wrong login back to the form with the reason in the session
            Resp back = request("GET", absolute(loc), null, jar, base + "/login");
            String why = errorText(back.body);
            throw new Exception(why != null ? "AudioVault says: " + why : "AudioVault didn't accept that email and password");
        }
        if (r.code == 200 && token(r.body) != null && r.body.contains("name=\"password\"")) {
            String why = errorText(r.body);
            throw new Exception(why != null ? "AudioVault says: " + why : "AudioVault didn't accept that email and password");
        }
        if (r.code / 100 != 3 && r.code != 200) throw new Exception("AudioVault answered " + r.code);
        // check: the site's own pages now show the account as signed in
        Resp home = request("GET", loc.isEmpty() ? base + "/" : absolute(loc), null, jar, base + "/login");
        if (home.code / 100 == 3 && isLoginPage(home.location == null ? "" : home.location))
            throw new Exception("AudioVault didn't accept that email and password");
        if (!looksSignedIn(home.body)) {
            Resp h2 = request("GET", base + "/", null, jar, null);
            if (!looksSignedIn(h2.body)) throw new Exception("signed in, but AudioVault still shows the account as signed out");
        }
        Account a = new Account();
        a.email = email;
        a.cookies.putAll(jar);
        account = a;
        saver.accept(a);
        return email;
    }

    /** Forgets the sign-in (and tells the site, best effort). */
    public static synchronized void signOut() {
        Account a = account;
        if (a.signedIn()) {
            try {
                Map<String, String> jar = new LinkedHashMap<>(a.cookies);
                Resp home = request("GET", base + "/", null, jar, null);
                String token = token(home.body);
                if (token == null) {
                    Matcher m = Pattern.compile("<meta name=\"csrf-token\" content=\"([^\"]+)\"").matcher(home.body);
                    if (m.find()) token = m.group(1);
                }
                if (token != null) request("POST", base + "/logout", "_token=" + enc(token), jar, base + "/");
            } catch (Throwable ignored) { }
        }
        account = new Account();
        saver.accept(account);
    }

    static boolean isLoginPage(String loc) {
        String l = loc.replaceFirst("[?#].*$", "");
        return l.endsWith("/login") || l.equals("login");
    }

    /** The signed-out pages link to the login form; signed in, the site shows Logout instead. */
    static boolean looksSignedIn(String body) {
        if (body == null || body.isEmpty()) return false;
        String b = body.toLowerCase(Locale.ROOT);
        if (b.contains("/logout") || b.contains(">logout<") || b.contains("log out")) return true;
        return !b.contains("/login\"") && !b.contains("name=\"password\"") && b.contains("audiovault");
    }

    static String token(String html) {
        if (html == null) return null;
        Matcher m = TOKEN.matcher(html);
        if (m.find()) return m.group(1);
        m = TOKEN2.matcher(html);
        return m.find() ? m.group(1) : null;
    }

    static String errorText(String html) {
        if (html == null) return null;
        Matcher m = ERROR.matcher(html);
        String t = m.find() ? clean(m.group(1)) : null;
        if (t == null || t.isEmpty()) {
            Matcher s = STRONG.matcher(html);
            if (s.find()) t = clean(s.group(1));
        }
        return t == null || t.isEmpty() || t.length() > 200 ? null : t;
    }

    // ------------------------------------------------------------------ search

    /** AudioVault's movies for the words, best match first (the site lists them A to Z). Open
     *  to everyone: no account is used for searching. */
    public static List<Result> search(String query) throws Exception {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return new ArrayList<>();
        // The site matches the name as one piece of text: % between the words lets
        // "spider man no way home" find "Spider-Man: No Way Home".
        List<Result> out = searchSite(likeWords(q));
        if (out.isEmpty()) {
            // "frozen 2013": the site searches the name only, so try again without a year at the end
            String noYear = q.replaceFirst("\\s*\\(?(19|20)\\d\\d\\)?\\s*$", "").trim();
            if (!noYear.isEmpty() && !noYear.equals(q)) out = searchSite(likeWords(noYear));
        }
        if (out.isEmpty()) {
            // words in another order: search the longest word, keep the names with every word
            String longest = "";
            for (String w : norm(q).split(" ")) if (w.length() > longest.length() && !w.matches("\\(?\\d{4}\\)?")) longest = w;
            if (longest.length() >= 3 && !longest.equals(norm(q))) {
                List<Result> wide = searchSite(longest);
                for (Result r : wide) if (hasAllWords(q, r.title)) out.add(r);
            }
        }
        return rank(q, out);
    }

    static String likeWords(String q) {
        String t = q.replaceAll("[%_]", " ").replaceAll("[^\\p{L}\\p{N}]+", "%");
        t = t.replaceAll("^%+|%+$", "");
        return t.isEmpty() ? q : t;
    }

    static boolean hasAllWords(String query, String title) {
        String full = " " + norm(title.replaceAll("\\[[^\\]]*\\]", "").replaceAll("[()]", " ")) + " ";
        for (String w : norm(query.replaceAll("[()]", " ")).split(" "))
            if (!w.isEmpty() && !full.contains(" " + w + " ")) return false;
        return true;
    }

    private static List<Result> searchSite(String q) throws Exception {
        Map<String, String> jar = new LinkedHashMap<>(account.cookies);
        Resp r = request("GET", base + "/movies?search=" + enc(q), null, jar, null);
        if (r.code == 403) throw new Exception("AudioVault's protection (Cloudflare) refused the search; try again in a few minutes");
        if (r.code != 200) throw new Exception("AudioVault answered " + r.code);
        return parse(r.body);
    }

    /** The rows of a /movies or /shows table. */
    static List<Result> parse(String html) {
        List<Result> out = new ArrayList<>();
        int t = html.indexOf("<tbody");
        Matcher m = ROW.matcher(t >= 0 ? html.substring(t) : html);
        while (m.find()) {
            String id = m.group(3);
            String title = clean(m.group(2));
            if (title.isEmpty()) continue;
            out.add(new Result(id, title));
            TITLES.put(id, title);
        }
        return out;
    }

    /** Best first: the same name (with or without the year), then names that start with the
     *  words, then names with all the words; ties keep the site's order. A copy marked with a
     *  language or [TTS] goes after the plain one. */
    static List<Result> rank(String query, List<Result> in) {
        final String q = norm(query);
        final String qNoYear = norm(query.replaceFirst("\\s*\\(?(19|20)\\d\\d\\)?\\s*$", ""));
        final String[] words = q.split(" ");
        List<Result> out = new ArrayList<>(in);
        final Map<Result, Integer> score = new java.util.HashMap<>();
        for (Result r : out) {
            String full = norm(r.title.replaceAll("\\[[^\\]]*\\]", ""));
            String name = norm(r.title.replaceAll("\\[[^\\]]*\\]", "").replaceAll("\\((19|20)\\d\\d\\)", ""));
            int s;
            if (full.equals(q) || name.equals(q)) s = 100;
            else if (!qNoYear.isEmpty() && name.equals(qNoYear)) s = 90;
            else if (name.endsWith(" " + qNoYear) && !qNoYear.isEmpty()) s = 60;   // "Batman: The Dark Knight"
            else if (name.startsWith(q + " ") || full.startsWith(q)) s = 50;
            else {
                boolean all = true;
                for (String w : words) if (!w.isEmpty() && !(" " + full + " ").contains(" " + w + " ")) { all = false; break; }
                s = all ? 20 : 0;
            }
            if (r.title.contains("[")) s -= 1;
            if (FOREIGN.matcher(r.title).find()) s -= 10;   // another language's description goes after English
            else if (r.title.matches("(?i).*\\[[^\\]]*\\btts\\b.*")) s -= 5;
            score.put(r, s);
        }
        Collections.sort(out, (a, b) -> score.get(b) - score.get(a));   // stable: the site's order on ties
        return out;
    }

    static String norm(String s) {
        String t = s.toLowerCase(Locale.ROOT).replace("&", " and ");
        t = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        t = t.replaceAll("[^\\p{L}\\p{N}()]+", " ").replace("(", " (").replace(")", ") ");
        return t.replaceAll("\\s+", " ").trim();
    }

    // ------------------------------------------------------------------ play

    /** A download link, ready for ffmpeg: the site's cookies go along in the request. Checks the
     *  sign-in first with HEAD (no audio is downloaded), so a run-out sign-in or a ZIP says why. */
    public static Track resolve(Platform pf, String link) throws Exception {
        String id = id(link);
        if (id == null) throw new Exception("not an AudioVault download link");
        Account a = account;
        if (!a.signedIn()) throw new Exception(NEED_ACCOUNT);
        long t0 = System.currentTimeMillis();
        String url = link(id);
        Map<String, String> jar = new LinkedHashMap<>(a.cookies);
        Resp h = request("HEAD", url, null, jar, base + "/movies");
        if (h.code == 405 || h.code == 501) h = request("GET", url, null, jar, base + "/movies", "bytes=0-0");
        absorb(a, jar);
        String loc = h.location == null ? "" : h.location;
        if (h.code / 100 == 3 && isLoginPage(loc)) throw new Exception(EXPIRED);
        if (h.code == 404) throw new Exception("AudioVault has no file for this one any more (404)");
        if (h.code == 429) throw new Exception("AudioVault's download limit for today is reached (429); try again later");
        if (h.code == 403) throw new Exception("AudioVault refused the download (403)");
        String stream = url;
        if (h.code / 100 == 3 && !loc.isEmpty()) stream = absolute(loc);   // sent on to the file itself
        else if (h.code / 100 != 2) throw new Exception("AudioVault answered " + h.code);
        String type = h.type == null ? "" : h.type.toLowerCase(Locale.ROOT);
        String disp = h.disposition == null ? "" : h.disposition.toLowerCase(Locale.ROOT);
        if (type.startsWith("text/html")) throw new Exception(EXPIRED);
        if (type.contains("zip") || disp.contains(".zip"))
            throw new Exception("this one is a ZIP file on AudioVault (usually a whole season), which the bot can't play");
        Track t = new Track();
        t.userAgent = UA;
        t.webpageUrl = url;
        t.query = url;
        t.streamUrl = stream;
        t.source = "AudioVault";
        StringBuilder ck = new StringBuilder();
        for (Map.Entry<String, String> e : a.cookies.entrySet()) {
            if (ck.length() > 0) ck.append("; ");
            ck.append(e.getKey()).append('=').append(e.getValue());
        }
        if (stream.startsWith(base)) t.headers = "Cookie: " + ck + "\r\nReferer: " + base + "/movies\r\n";
        String title = TITLES.get(id);
        if (title == null) title = fileTitle(h.disposition);
        t.title = title == null || title.isEmpty() ? "AudioVault " + id : title;
        t.lookupMs = System.currentTimeMillis() - t0;
        t.resolvedAt = System.currentTimeMillis();
        if (pf != null) pf.log("AudioVault: " + url + " ready (" + (type.isEmpty() ? "no type" : type) + ") in " + t.lookupMs + " ms");
        return t;
    }

    static String fileTitle(String disposition) {
        if (disposition == null) return null;
        Matcher m = Pattern.compile("filename\\*?=(?:UTF-8'')?\"?([^\";]+)\"?").matcher(disposition);
        if (!m.find()) return null;
        String f = m.group(1);
        try { f = java.net.URLDecoder.decode(f, "UTF-8"); } catch (Exception ignored) { }
        return f.replaceFirst("\\.[A-Za-z0-9]{2,4}$", "").replace('_', ' ').trim();
    }

    /** Cookies the site changed while answering are kept (Laravel renews the session each time). */
    private static void absorb(Account a, Map<String, String> jar) {
        if (a != account || jar.equals(a.cookies)) return;
        if (!jar.containsKey("audiovault_session") && a.cookies.containsKey("audiovault_session")) return;
        a.cookies.clear();
        a.cookies.putAll(jar);
        saver.accept(a);
    }

    // ------------------------------------------------------------------ saving

    /** "name=value" lines, for the phone's (encrypted) settings. */
    public static String cookiesToText(Account a) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : a.cookies.entrySet()) b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        return b.toString();
    }

    public static void cookiesFromText(Account a, String s) {
        a.cookies.clear();
        if (s == null) return;
        for (String line : s.split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) a.cookies.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
        }
    }

    // ------------------------------------------------------------------ HTTP

    static final class Resp {
        int code;
        String body = "", location, type, disposition;
    }

    private static Resp request(String method, String url, String form, Map<String, String> jar, String referer) throws IOException {
        return request(method, url, form, jar, referer, null);
    }

    /** One request, without following redirects, with the cookies in jar (updated from the answer). */
    private static Resp request(String method, String url, String form, Map<String, String> jar, String referer, String range) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestMethod(method);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
            c.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
            if (referer != null) c.setRequestProperty("Referer", referer);
            if (range != null) c.setRequestProperty("Range", range);
            if (!jar.isEmpty()) {
                StringBuilder ck = new StringBuilder();
                for (Map.Entry<String, String> e : jar.entrySet()) {
                    if (ck.length() > 0) ck.append("; ");
                    ck.append(e.getKey()).append('=').append(e.getValue());
                }
                c.setRequestProperty("Cookie", ck.toString());
            }
            if (form != null) {
                byte[] data = form.getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                c.setRequestProperty("Origin", base);
                c.setFixedLengthStreamingMode(data.length);
                try (OutputStream o = c.getOutputStream()) { o.write(data); }
            }
            Resp r = new Resp();
            r.code = c.getResponseCode();
            r.location = c.getHeaderField("Location");
            r.type = c.getContentType();
            r.disposition = c.getHeaderField("Content-Disposition");
            for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
                if (e.getKey() == null || !e.getKey().equalsIgnoreCase("Set-Cookie")) continue;
                for (String sc : e.getValue()) setCookie(jar, sc);
            }
            boolean html = r.type == null || r.type.toLowerCase(Locale.ROOT).startsWith("text/");
            if (!method.equals("HEAD") && html && range == null) {
                InputStream in = r.code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in != null) {
                    try (InputStream s = in) {
                        ByteArrayOutputStream b = new ByteArrayOutputStream();
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = s.read(buf)) > 0 && b.size() < 4_000_000) b.write(buf, 0, n);
                        r.body = new String(b.toByteArray(), StandardCharsets.UTF_8);
                    }
                }
            }
            return r;
        } finally {
            c.disconnect();
        }
    }

    static void setCookie(Map<String, String> jar, String sc) {
        if (sc == null) return;
        String first = sc.split(";", 2)[0];
        int eq = first.indexOf('=');
        if (eq <= 0) return;
        String name = first.substring(0, eq).trim(), value = first.substring(eq + 1).trim();
        String low = sc.toLowerCase(Locale.ROOT);
        boolean gone = value.isEmpty() || value.equals("deleted") || low.contains("max-age=0") || low.contains("max-age=-")
                || low.matches(".*expires=[a-z]{3}, \\d\\d[- ][a-z]{3}[- ]19\\d\\d.*");
        if (gone) jar.remove(name); else jar.put(name, value);
    }

    private static String absolute(String loc) {
        if (loc.startsWith("http://") || loc.startsWith("https://")) return loc;
        return base + (loc.startsWith("/") ? "" : "/") + loc;
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    /** Tag-free text with HTML entities turned back into characters. */
    static String clean(String s) {
        String t = s.replaceAll("(?s)<[^>]*>", " ");
        t = t.replace("&amp;", "&").replace("&#039;", "'").replace("&#39;", "'").replace("&quot;", "\"")
             .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ");
        Matcher m = Pattern.compile("&#(\\d+);").matcher(t);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            int cp;
            try { cp = Integer.parseInt(m.group(1)); } catch (NumberFormatException e) { cp = '?'; }
            m.appendReplacement(b, Matcher.quoteReplacement(new String(Character.toChars(cp))));
        }
        m.appendTail(b);
        return b.toString().replaceAll("\\s+", " ").trim();
    }
}
