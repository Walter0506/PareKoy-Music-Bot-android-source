package com.parekoy.bot;

import static org.junit.Assert.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;

/** 2.20.24: an IPTV channel that answers with a DASH manifest is a stream, not a web page. */
public class Dash224Test {

    static Platform pf() {
        return new Platform() {
            public Result runYtDlp(List<String> args) { return null; }
            public Process startYtWorker(String script) throws IOException { throw new IOException(); }
            public Process startFfmpeg(List<String> args) throws IOException { throw new IOException(); }
            public void log(String line) { }
            public void onState(String state) { }
        };
    }

    static Track track(String url, boolean radio) {
        Track t = new Track();
        t.title = "Channel"; t.streamUrl = url; t.webpageUrl = url;
        t.radio = radio; t.live = radio;
        return t;
    }

    @Test public void aManifestLinkIsRecognisedWithItsQueryString() {
        assertTrue(Player.looksDash("http://136.239.158.30:6610/001/2/ch00000090990000001254/manifest.mpd?AuthInfo=abc&version=v1.0"));
        assertTrue(Player.looksDash("https://example.com/live/manifest.mpd"));
        assertFalse(Player.looksDash("https://example.com/live/manifest.m3u8?x=1"));
        assertFalse(Player.looksDash("https://example.com/song.mp3"));
        assertFalse(Player.looksDash(null));
    }

    @Test public void theManifestIsOpenedAsDashAndNeverGuessedFromTheExtension() {
        List<String> a = new Player(pf(), null, null).ffmpegArgs(
                track("http://1.2.3.4:6610/a/manifest.mpd?AuthInfo=x&version=v1.0", true), false);
        int f = a.indexOf("-f");
        assertTrue(a.toString(), f >= 0 && a.get(f + 1).equals("dash"));
        assertTrue(a.toString(), a.contains("-vn"));
    }

    @Test public void anHlsLinkKeepsItsOwnFormatAndGetsNoDash() {
        List<String> a = new Player(pf(), null, null).ffmpegArgs(
                track("https://example.com/live/index.m3u8?x=1", true), false);
        int f = a.indexOf("-f");
        assertEquals("hls", a.get(f + 1));
        assertFalse(a.toString(), a.contains("dash"));
    }

    @Test public void anOrdinarySongIsNotGivenAStreamFormat() {
        List<String> a = new Player(pf(), null, null).ffmpegArgs(track("https://example.com/song.mp3", false), false);
        for (int i = 0; i + 1 < a.size(); i++)
            if ("-f".equals(a.get(i)))
                assertFalse(a.toString(), a.get(i + 1).equals("dash") || a.get(i + 1).equals("hls"));
    }

    /** One loopback answer, so the stream check can be asked what it makes of a manifest. */
    static ServerSocket serve(String ctype, String body) throws IOException {
        final ServerSocket server = new ServerSocket(0, 2, java.net.InetAddress.getByName("127.0.0.1"));
        Thread th = new Thread(() -> {
            try (Socket s = server.accept()) {
                InputStream in = s.getInputStream();
                byte[] buf = new byte[1024];
                in.read(buf);
                byte[] b = body.getBytes(StandardCharsets.UTF_8);
                String head = "HTTP/1.1 200 OK\r\nContent-Type: " + ctype + "\r\nContent-Length: " + b.length
                        + "\r\nConnection: close\r\n\r\n";
                OutputStream o = s.getOutputStream();
                o.write(head.getBytes(StandardCharsets.US_ASCII));
                o.write(b);
                o.flush();
            } catch (IOException ignored) { }
        }, "dash-224-http");
        th.setDaemon(true);
        th.start();
        return server;
    }

    static final String MPD = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
            + "<MPD xmlns=\"urn:mpeg:dash:schema:mpd:2011\" type=\"dynamic\" minimumUpdatePeriod=\"PT2S\">"
            + "<Period id=\"1\"><AdaptationSet mimeType=\"audio/mp4\"><Representation id=\"a1\" bandwidth=\"128000\">"
            + "<SegmentTemplate media=\"seg-$Number$.m4s\" initialization=\"init.mp4\"/></Representation>"
            + "</AdaptationSet></Period></MPD>";

    @Test public void aDashContentTypeIsAStream() throws Exception {
        ServerSocket s = serve("application/dash+xml", MPD);
        try {
            Radio.Check c = Radio.checkStream("http://127.0.0.1:" + s.getLocalPort() + "/manifest.mpd?AuthInfo=x", 4000, 0);
            assertTrue(c.reason, c.ok);
            assertEquals("dash", c.kind);
        } finally { s.close(); }
    }

    @Test public void aManifestServedAsPlainXmlIsStillAStream() throws Exception {
        ServerSocket s = serve("text/xml", MPD);
        try {
            Radio.Check c = Radio.checkStream("http://127.0.0.1:" + s.getLocalPort() + "/ch1/manifest.mpd", 4000, 0);
            assertTrue(c.reason, c.ok);
            assertEquals("dash", c.kind);
        } finally { s.close(); }
    }

    @Test public void aWebPageIsStillAWebPage() throws Exception {
        ServerSocket s = serve("text/html", "<html><body>hello</body></html>");
        try {
            Radio.Check c = Radio.checkStream("http://127.0.0.1:" + s.getLocalPort() + "/", 4000, 0);
            assertFalse("a page must not be taken for a stream", c.ok);
        } finally { s.close(); }
    }

    @Test public void aStreamWithNoAudioSaysSoInPlainWords() {
        assertEquals("that channel has video but no audio track",
                Player.plainStreamError("Output file #0 does not contain any stream"));
        assertEquals("that channel has video but no audio track",
                Player.plainStreamError("Stream map '0:a' matches no streams."));
        assertEquals("Server returned 404 Not Found", Player.plainStreamError("Server returned 404 Not Found"));
        assertEquals("Invalid data found when processing input",
                Player.plainStreamError("Invalid data found when processing input"));
    }

    @Test public void anAddressInAChannelLineLosesItsQueryString() {
        String line = "Player: http://136.239.158.30:6610/001/2/ch9/manifest.mpd?AuthInfo=SECRET&NeedJITP=1&JITPMediaType=DASH 17:08";
        String out = Player.safeText(line);
        assertFalse(out, out.contains("SECRET"));
        assertFalse(out, out.contains("AuthInfo"));
        assertFalse(out, out.contains("?"));
        assertTrue(out, out.contains("http://136.239.158.30:6610/001/2/ch9/manifest.mpd"));
        assertTrue(out, out.contains("17:08"));
    }

    @Test public void aChannelNameIsLeftExactlyAsItIs() {
        assertEquals("BBC One HD", Player.safeText("BBC One HD"));
        assertEquals("Now Playing: Song Title", Player.safeText("Now Playing: Song Title"));
        assertEquals("", Player.safeText(null));
    }

    @Test public void twoAddressesInOneLineAreBothCut() {
        String out = Player.safeText("a https://x.test/a.m3u8?token=1 b http://y.test/b.mpd?k=2");
        assertEquals("a https://x.test/a.m3u8 b http://y.test/b.mpd", out);
    }

    @Test public void aManifestThatEndsIsNotOpenedAgain() {
        Track dash = track("http://h/manifest.mpd", true);
        dash.dash = true;
        assertTrue(Player.manifestEnded(dash, 0, ""));
        assertTrue(Player.manifestEnded(dash, 0, null));
        assertFalse("a drop still reconnects", Player.manifestEnded(dash, 1, ""));
        assertFalse("an error still reconnects", Player.manifestEnded(dash, 0, "connection reset"));
        Track radio = track("http://h/live.mp3", true);
        assertFalse("a radio stream is not a manifest", Player.manifestEnded(radio, 0, ""));
    }
}
