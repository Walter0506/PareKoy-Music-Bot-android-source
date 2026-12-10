package com.parekoy.bot;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** Focused tests for XNXX/Pornhub site links, scraper parsing, fallback and stream headers. */
public class AdultVideoTest {
    @Test public void directSiteLinksAreCheckedByHostAndCommand() {
        assertEquals("https://www.pornhub.com/view_video.php?viewkey=abc123", AdultVideo.link(AdultVideo.Site.PORNHUB, "www.pornhub.com/view_video.php?viewkey=abc123"));
        assertNull(AdultVideo.link(AdultVideo.Site.XNXX, "https://www.pornhub.com/view_video.php?viewkey=abc123"));
        assertNull(AdultVideo.link(AdultVideo.Site.PORNHUB, "https://evilpornhub.com/video"));
        assertEquals(AdultVideo.Site.XNXX, AdultVideo.siteFor("https://www.xnxx.com/video-abc/title.html"));
    }

    @Test public void pornhubParseDecodesAndDedupesViewkeysAndCapsTen() {
        StringBuilder html = new StringBuilder();
        html.append("<a href=\"/view_video.php?viewkey=key0\" title=\"A &amp;quot;title&amp;quot; &amp;#39;one&amp;#39;\">");
        html.append("<a href=\"/view_video.php?viewkey=key0\" title=\"duplicate\">");
        for (int i = 1; i < 14; i++) html.append("<a href=\"/view_video.php?viewkey=key").append(i).append("\" title=\"Title ").append(i).append("\">");
        List<AdultVideo.Result> r = AdultVideo.parseHtml(AdultVideo.Site.PORNHUB, html.toString());
        assertEquals(10, r.size());
        assertEquals("A \"title\" 'one'", r.get(0).title);
        assertEquals("https://www.pornhub.com/view_video.php?viewkey=key0", r.get(0).url);
    }

    @Test public void xnxxParseDedupesAndDecodes() {
        String html = "<a href=\"/video-abc/name.html\" title=\"Tom &amp; Jerry&#39;s video\">" +
                "<a href=\"/video-abc/name.html\" title=\"duplicate\">" +
                "<a href=\"/video-def/name.html\" title=\"Other &quot;clip&quot;\">";
        List<AdultVideo.Result> r = AdultVideo.parseHtml(AdultVideo.Site.XNXX, html);
        assertEquals(2, r.size());
        assertEquals("Tom & Jerry's video", r.get(0).title);
        assertEquals("https://www.xnxx.com/video-abc/name.html", r.get(0).url);
        assertEquals("Other \"clip\"", r.get(1).title);
    }

    @Test public void xnxxParseSupportsThumbAndTitleAnchorsInCurrentMarkup() {
        String html = "<div class=\"thumb\"><a href=\"/video-abc/name.html\"><img></a></div>"
                + "<div class=\"thumb-under\"><p><a href=\"/video-abc/name.html\" title=\"Tom &amp; Jerry&#39;s video\">Tom &amp; Jerry&#39;s video</a></p></div>"
                + "<div class=\"thumb-under\"><p><a title=\"Other &quot;clip&quot;\" href=\"/video-def/name.html\">Other &quot;clip&quot;</a></p></div>";
        List<AdultVideo.Result> r = AdultVideo.parseHtml(AdultVideo.Site.XNXX, html);
        assertEquals(2, r.size());
        assertEquals("Tom & Jerry's video", r.get(0).title);
        assertEquals("https://www.xnxx.com/video-abc/name.html", r.get(0).url);
        assertEquals("Other \"clip\"", r.get(1).title);
    }

    @Test public void pornhubParseSupportsSpacingAndAttributeOrderInCurrentMarkup() {
        String html = "<li class=\"pcVideoListItem\" data-video-vkey=\"k123\"><div><a   href=\"/view_video.php?viewkey=k123\" title=\"Scene &amp;quot;one&amp;quot;\" class=\"thumb\"><img></a></div></li>";
        List<AdultVideo.Result> r = AdultVideo.parseHtml(AdultVideo.Site.PORNHUB, html);
        assertEquals(1, r.size());
        assertEquals("Scene \"one\"", r.get(0).title);
        assertEquals("https://www.pornhub.com/view_video.php?viewkey=k123", r.get(0).url);
    }

    @Test public void selectedPlaybackUsesMuxedFormatHeadersAndSiteReferer() {
        List<AdultVideo.SiteFormat> formats = new ArrayList<>();
        formats.add(new AdultVideo.SiteFormat("https://cdn.test/video.m3u8", "aac", "avc1", 1080, "hls", "Referer: https://www.pornhub.com/\r\nOrigin: https://www.pornhub.com\r\n"));
        formats.add(new AdultVideo.SiteFormat("https://cdn.test/video-only.mp4", "none", "avc1", 2160, "mp4", ""));
        formats.add(new AdultVideo.SiteFormat("https://cdn.test/audio-only.m4a", "aac", "none", 0, "m4a", ""));
        formats.add(new AdultVideo.SiteFormat("https://cdn.test/video.mp4", "aac", "avc1", 720, "mp4", "Cookie: session=yes\r\n"));
        AdultVideo.SitePlayback picked = AdultVideo.chooseSitePlayback("https://www.pornhub.com/view_video.php?viewkey=k123", null,
                "Test", "Mozilla/5.0 test", "", "session=yes", formats);
        assertEquals("https://cdn.test/video.m3u8", picked.url);
        assertTrue(picked.headers.toLowerCase().contains("referer: https://www.pornhub.com/"));
        assertTrue(picked.headers.toLowerCase().contains("origin: https://www.pornhub.com"));
        assertTrue(picked.headers.toLowerCase().contains("cookie: session=yes"));
        assertTrue(picked.headers.toLowerCase().contains("user-agent: mozilla/5.0 test"));
        assertEquals("session=yes", picked.cookies);
    }

    @Test public void rejectsHtmlPageAsStreamWhenNoMediaFormatExists() {
        try {
            AdultVideo.chooseSitePlayback("https://www.xnxx.com/video-abc/title", "https://www.xnxx.com/video-abc/title",
                    "Title", "", "", "", new ArrayList<AdultVideo.SiteFormat>());
            fail("should not stream the HTML page URL");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void refererIsAddedOnlyForSiteWithoutExistingReferer() {
        String ph = AdultVideo.ensureReferer("User-Agent: test\r\n", "https://www.pornhub.com/view_video.php?viewkey=x");
        assertTrue(ph.startsWith("Referer: https://www.pornhub.com/\r\n"));
        String xn = AdultVideo.ensureReferer("", "https://www.xnxx.com/video-x");
        assertEquals("Referer: https://www.xnxx.com/\r\n", xn);
        assertEquals("Referer: https://other.example/\r\n", AdultVideo.ensureReferer("Referer: https://other.example/\r\n", "https://www.pornhub.com/v"));
        assertEquals("", AdultVideo.ensureReferer("", "https://example.com/video"));
    }

    @Test public void httpPornhubSearchFallsBackToYtDlpAndLimitsEntries() throws Exception {
        MockHttpServer server = new MockHttpServer();
        server.start();
        String prior = System.getProperty("parekoy.pornhub.searchBase");
        String targetPrior = System.getProperty("parekoy.pornhub.fallbackTarget");
        System.setProperty("parekoy.pornhub.searchBase", server.url() + "/search?q=");
        System.setProperty("parekoy.pornhub.fallbackTarget", "https://www.pornhub.com/video/search?search=");
        try {
            MockPlatform pf = new MockPlatform();
            pf.fallbackUrl = "https://www.pornhub.com/view_video.php?viewkey=fallback1";
            AdultVideo.search(pf, AdultVideo.Site.PORNHUB, "query terms");
            assertEquals(1, pf.calls.size());
            assertTrue(pf.calls.get(0).contains("https://www.pornhub.com/video/search?search=query%20terms"));
            assertTrue(pf.calls.get(0).contains("--playlist-end"));
        } finally {
            if (prior == null) System.clearProperty("parekoy.pornhub.searchBase"); else System.setProperty("parekoy.pornhub.searchBase", prior);
            if (targetPrior == null) System.clearProperty("parekoy.pornhub.fallbackTarget"); else System.setProperty("parekoy.pornhub.fallbackTarget", targetPrior);
            server.stop();
        }
    }

    @Test public void xnxxYtDlpSearchUsesBoundedResultParser() throws Exception {
        MockPlatform pf = new MockPlatform() {
            @Override public Result runYtDlp(List<String> args) {
                calls.add(new ArrayList<>(args));
                return new Result(0, "{\"entries\":[{\"title\":\"first\",\"url\":\"/video-abc/title.html\"},{\"title\":\"wrong site\",\"url\":\"https://example.com/no\"}]}", "");
            }
        };
        List<AdultVideo.Result> r = AdultVideo.search(pf, AdultVideo.Site.XNXX, "query");
        assertEquals(1, r.size());
        assertEquals("https://www.xnxx.com/video-abc/title.html", r.get(0).url);
        assertTrue(pf.calls.get(0).contains("xnxxsearch10:query"));
    }

    private static class MockPlatform implements Platform {
        final List<List<String>> calls = new ArrayList<>();
        String fallbackUrl = "https://www.pornhub.com/view_video.php?viewkey=fallback1";
        public Result runYtDlp(List<String> args) {
            calls.add(new ArrayList<>(args));
            return new Result(0, "{\"entries\":[{\"title\":\"fallback\",\"url\":\"" + fallbackUrl + "\"}]}", "");
        }
        public Process startYtWorker(String script) { return null; }
        public Process startFfmpeg(List<String> args) { return null; }
        public void log(String line) { }
        public void onState(String state) { }
    }
}
