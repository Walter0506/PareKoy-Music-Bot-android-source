package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 1.9.5 (Elle): AudioVault. A local copy of audiovault.net that answers like the real site (its
 * own login page and search page, saved from audiovault.net on 10 Dec 2026, and Laravel's way of
 * signing in: _token, session cookies, a redirect back to /login with the reason when the
 * password is wrong). The download is a real MP3 that only comes with the signed-in cookies, and
 * ffmpeg plays it straight from the link with those cookies (streaming, no download first).
 */
public class AudioVault195Test {

    static final String EMAIL = "elle@example.com", PASS = "right pass & more";
    MiniHttp server;
    String base;
    final List<String> posted = new ArrayList<>();
    final AtomicInteger downloads = new AtomicInteger(), heads = new AtomicInteger();
    String lastAudioCookie;

    static byte[] res(String name) throws java.io.IOException {
        try (InputStream in = AudioVault195Test.class.getResourceAsStream("/av/" + name)) { return in.readAllBytes(); }
    }

    static String cookie(MiniHttp.Exchange x) {
        String c = x.header("Cookie");
        return c == null ? "" : c;
    }

    static boolean signedIn(MiniHttp.Exchange x) { return cookie(x).contains("remember_web_59ba=good"); }

    void send(MiniHttp.Exchange x, int code, String type, byte[] body) throws java.io.IOException {
        x.send(code, type, body);
    }

    void redirect(MiniHttp.Exchange x, String to) throws java.io.IOException {
        x.addHeader("Location", base + to);
        send(x, 302, "text/html; charset=UTF-8", new byte[0]);
    }

    @Before public void up() throws Exception {
        server = new MiniHttp();
        base = "http://127.0.0.1:" + server.port();
        final String loginPage = new String(res("login.html"), StandardCharsets.UTF_8).replace("https://audiovault.net", base);
        final String token = "AOGbvdN56mMufN6GC6Nx1SrNMEFlTmz6PfzGhIpY";
        final String[] flash = {null};
        server.context("/login", x -> {
            if (x.getRequestMethod().equals("GET")) {
                x.addHeader("Set-Cookie", "XSRF-TOKEN=xs1; expires=Thu, 10 Dec 2026 11:00:00 GMT; Max-Age=7200; path=/; samesite=lax");
                x.addHeader("Set-Cookie", "audiovault_session=s1; expires=Thu, 10 Dec 2026 11:00:00 GMT; Max-Age=7200; path=/; httponly; samesite=lax");
                String page = loginPage;
                if (flash[0] != null) { page = "<span class=\"invalid-feedback\" role=\"alert\"><strong>" + flash[0] + "</strong></span>" + page; flash[0] = null; }
                send(x, 200, "text/html; charset=UTF-8", page.getBytes(StandardCharsets.UTF_8));
                return;
            }
            String body = new String(x.body, StandardCharsets.UTF_8);
            synchronized (posted) { posted.add(body); }
            java.util.Map<String, String> f = new java.util.HashMap<>();
            for (String kv : body.split("&")) { String[] p = kv.split("=", 2); f.put(p[0], URLDecoder.decode(p.length > 1 ? p[1] : "", "UTF-8")); }
            if (!token.equals(f.get("_token")) || !cookie(x).contains("audiovault_session=s1")) { send(x, 419, "text/html", "Page Expired".getBytes()); return; }
            if (EMAIL.equals(f.get("email")) && PASS.equals(f.get("password"))) {
                x.addHeader("Set-Cookie", "audiovault_session=s2; Max-Age=7200; path=/; httponly");
                x.addHeader("Set-Cookie", "remember_web_59ba=good; expires=Mon, 09 Dec 2031 09:00:00 GMT; Max-Age=157680000; path=/; httponly");
                redirect(x, "/home");
            } else {
                flash[0] = "These credentials do not match our records.";
                redirect(x, "/login");
            }
        });
        server.context("/home", x -> {
            if (!signedIn(x)) { redirect(x, "/login"); return; }
            send(x, 200, "text/html; charset=UTF-8", ("<html><title>AudioVault</title><a href=\"" + base + "/movies\">Movies</a>"
                    + "<form action=\"" + base + "/logout\" method=\"POST\"><input type=\"hidden\" name=\"_token\" value=\"" + token + "\"><button>Logout</button></form></html>").getBytes(StandardCharsets.UTF_8));
        });
        server.context("/logout", x -> {
            x.addHeader("Set-Cookie", "remember_web_59ba=deleted; expires=Thu, 01-Jan-1970 00:00:01 GMT; Max-Age=0; path=/");
            redirect(x, "/");
        });
        server.context("/movies", x -> {
            String q = x.getRequestURI().getRawQuery();
            byte[] page = q != null && q.toLowerCase().contains("frozen") ? res("movies-frozen.html") : "<table><tbody></tbody></table>".getBytes();
            send(x, 200, "text/html; charset=UTF-8", page);
        });
        server.context("/download/", x -> {
            if (!signedIn(x)) { redirect(x, "/login"); return; }
            String id = x.getRequestURI().getPath().replaceAll(".*/", "");
            if (x.getRequestMethod().equals("HEAD")) heads.incrementAndGet(); else downloads.incrementAndGet();
            if (id.equals("2")) {
                x.addHeader("Content-Disposition", "attachment; filename=\"Show Season 1.zip\"");
                send(x, 200, "application/zip", new byte[]{'P', 'K', 3, 4});
                return;
            }
            lastAudioCookie = cookie(x);
            x.addHeader("Content-Disposition", "attachment; filename=\"Frozen (2013).mp3\"");
            x.addHeader("Accept-Ranges", "bytes");
            send(x, 200, "audio/mpeg", res("tone.mp3"));
        });
        server.start();
        AudioVault.base = base;
        AudioVault.setAccount(null);
        AudioVault.saver = a -> { };
    }

    @After public void down() {
        server.stop();
        AudioVault.base = AudioVault.SITE;
        AudioVault.setAccount(null);
    }

    @Test public void searchReadsTheRealPageBestMatchFirst() throws Exception {
        List<AudioVault.Result> r = AudioVault.search("frozen");
        assertEquals(15, r.size());
        assertEquals("Frozen (2013)", r.get(0).title);
        assertEquals("4528", r.get(0).id);
        assertEquals("Frozen (2013) [New Description]", r.get(1).title);
        assertEquals(base + "/download/4528", AudioVault.link(r.get(0).id));
        assertEquals("Frozen (2013)", AudioVault.titleOf("4528"));
        assertEquals("Frozen II (2019)", AudioVault.search("frozen ii").get(0).title);
        assertTrue(AudioVault.search("no such movie here").isEmpty());
        // searching needs no account
        assertFalse(AudioVault.signedIn());
    }

    @Test public void rankingAndLinks() {
        List<AudioVault.Result> in = new ArrayList<>();
        in.add(new AudioVault.Result("1", "Batman - The Dark Knight Rises (2012)"));
        in.add(new AudioVault.Result("2", "Batman: The Dark Knight (2008) [UK]"));
        in.add(new AudioVault.Result("3", "Spider-Man No Way Home (2021) [French Description]"));
        in.add(new AudioVault.Result("4", "Spider-Man No Way Home (2021) [US]"));
        assertEquals("2", AudioVault.rank("the dark knight", in).get(0).id);
        assertEquals("4", AudioVault.rank("spider-man no way home", in).get(0).id);
        assertEquals("Spider%Man%No%Way%Home", AudioVault.likeWords("Spider-Man: No Way Home"));
        assertEquals("28089", AudioVault.id("https://audiovault.net/download/28089"));
        assertEquals("28089", AudioVault.id("audiovault.net/download/28089"));
        assertNull(AudioVault.id("https://audiovault.net/movies"));
        assertNull(AudioVault.id("frozen"));
        assertEquals("Amelie & Nino's", AudioVault.clean("<b>Amelie</b> &amp; Nino&#039;s"));
    }

    @Test public void wrongPasswordSaysWhyAndKeepsNothing() throws Exception {
        try {
            AudioVault.signIn(EMAIL, "wrong");
            fail("signed in with a wrong password");
        } catch (Exception e) {
            assertEquals("AudioVault says: These credentials do not match our records.", e.getMessage());
        }
        assertFalse(AudioVault.signedIn());
        try { AudioVault.signIn("", ""); fail(); } catch (Exception e) { assertTrue(e.getMessage().contains("email and password")); }
    }

    @Test public void rightPasswordSignsInAndKeepsOnlyTheCookies() throws Exception {
        final AudioVault.Account[] saved = {null};
        AudioVault.saver = a -> saved[0] = a;
        assertEquals(EMAIL, AudioVault.signIn(" " + EMAIL + " ", PASS));
        assertTrue(AudioVault.signedIn());
        assertEquals(1, posted.size());
        assertTrue(posted.get(0).contains("_token=AOGbvdN56mMufN6GC6Nx1SrNMEFlTmz6PfzGhIpY"));
        assertTrue(posted.get(0).contains("remember=on"));
        assertNotNull(saved[0]);
        String kept = AudioVault.cookiesToText(saved[0]);
        assertTrue(kept, kept.contains("remember_web_59ba=good"));
        assertTrue(kept, kept.contains("audiovault_session=s2"));
        assertFalse("the password must never be kept", kept.contains("right pass"));
        // the saved text gives the same account back (the phone loads it at start)
        AudioVault.Account back = new AudioVault.Account();
        back.email = EMAIL;
        AudioVault.cookiesFromText(back, kept);
        assertEquals(saved[0].cookies, back.cookies);
        // sign out forgets it
        AudioVault.signOut();
        assertFalse(AudioVault.signedIn());
        assertFalse(saved[0].signedIn());
    }

    @Test public void playNeedsTheSignIn() throws Exception {
        try { AudioVault.resolve(null, base + "/download/4528"); fail(); }
        catch (Exception e) { assertEquals(AudioVault.NEED_ACCOUNT, e.getMessage()); }
        AudioVault.Account junk = new AudioVault.Account();
        junk.email = EMAIL;
        junk.cookies.put("audiovault_session", "old");
        AudioVault.setAccount(junk);
        try { AudioVault.resolve(null, base + "/download/4528"); fail(); }
        catch (Exception e) { assertEquals(AudioVault.EXPIRED, e.getMessage()); }
    }

    @Test public void zipIsRefusedWithAReason() throws Exception {
        AudioVault.signIn(EMAIL, PASS);
        try { AudioVault.resolve(null, base + "/download/2"); fail(); }
        catch (Exception e) { assertTrue(e.getMessage(), e.getMessage().contains("ZIP")); }
        assertEquals("the check uses HEAD, nothing is downloaded", 0, downloads.get());
    }

    /** The movie streams: ffmpeg opens the link itself with the signed-in cookies and decodes the
     *  MP3 as it arrives. Nothing is saved first, and the check before it downloads no audio. */
    @Test public void streamsStraightIntoFfmpegWithTheCookies() throws Exception {
        AudioVault.search("frozen");
        AudioVault.signIn(EMAIL, PASS);
        Track t = AudioVault.resolve(null, base + "/download/4528");
        assertEquals("Frozen (2013)", t.title);
        assertEquals("AudioVault", t.source);
        assertEquals(base + "/download/4528", t.streamUrl);
        assertTrue(t.headers.startsWith("Cookie: "));
        assertTrue(t.headers.contains("remember_web_59ba=good"));
        assertEquals(1, heads.get());
        assertEquals(0, downloads.get());
        File ff = new File("/usr/bin/ffmpeg");
        org.junit.Assume.assumeTrue("ffmpeg is on this computer", ff.canExecute());
        Process p = new ProcessBuilder(ff.getPath(), "-hide_banner", "-loglevel", "error", "-user_agent", t.userAgent,
                "-headers", t.headers, "-i", t.streamUrl, "-f", "s16le", "-ac", "2", "-ar", "48000", "-")
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] pcm = p.getInputStream().readAllBytes();
        assertEquals(0, p.waitFor());
        assertTrue("decoded " + pcm.length + " bytes", pcm.length > 48000 * 4 * 2);   // over 2 of the 3 seconds
        assertEquals(1, downloads.get());
        assertTrue(lastAudioCookie.contains("remember_web_59ba=good"));
    }

    @Test public void theBotHasTheCommandAndItsHelp() throws Exception {
        String h = ParekoyBot.helpText();
        // 1.9.22: the help line is "ch or changes - ..." since the aliases were spelled out
        assertTrue(h.contains("ch or changes - show what's new and recent changes"));
        assertFalse(h.contains("New in 1.9.5"));
        assertTrue(ParekoyBot.changelogText().contains("New in 1.9.5"));
        assertTrue(h.contains("a <movie title> - play a movie with audio description from AudioVault"));
        assertTrue(h.startsWith("Parekoy Android " + ParekoyBot.VERSION + "\n"));
        assertEquals("command", ParekoyBot.messageKind("a frozen"));
        String en;
        try (InputStream in = ParekoyBot.class.getResourceAsStream("/com/parekoy/bot/i18n/en.txt")) {
            en = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(en.contains(AudioVault.NEED_ACCOUNT + "\n"));
        assertTrue(en.contains(AudioVault.EXPIRED + "\n"));
        List<AudioVault.Result> l = new ArrayList<>();
        for (int i = 1; i <= 7; i++) l.add(new AudioVault.Result("" + i, "Movie " + i));
        String list = ParekoyBot.avListText(l);
        assertTrue(list, list.startsWith("Found 7 on AudioVault:\n1. Movie 1\n"));
        assertTrue(list, list.contains("5. Movie 5\n...and 2 more (nn/bb)."));
        assertFalse(list, list.contains("6. Movie 6"));
    }
}
