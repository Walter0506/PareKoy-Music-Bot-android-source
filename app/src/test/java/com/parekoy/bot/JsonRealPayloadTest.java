package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.List;
import java.util.Map;

/**
 * Independent check of the JSON hardening, using the shapes the app actually parses and the
 * malformed input a real network answer produces. The one rule under test: whatever is wrong
 * with the text, only IllegalArgumentException may escape, never an Error and never a
 * StringIndexOutOfBounds or NumberFormatException that callers do not expect.
 */
public class JsonRealPayloadTest {

    static final String STATION = "{\"stationuuid\":\"96062a7b-0601-11e8-ae97-52543be04c81\","
            + "\"name\":\"Cool Radio\",\"url\":\"http://example.invalid/stream\","
            + "\"url_resolved\":\"https://example.invalid/stream.mp3\",\"homepage\":\"https://example.invalid\","
            + "\"favicon\":\"https://example.invalid/i.png\",\"tags\":\"pop,opm\",\"country\":\"Philippines\","
            + "\"countrycode\":\"PH\",\"language\":\"tagalog\",\"codec\":\"MP3\",\"bitrate\":128,"
            + "\"hls\":0,\"lastcheckok\":1}";

    static final String YTDLP = "{\"id\":\"abc123\",\"title\":\"Song\",\"duration\":213.5,\"is_live\":false,"
            + "\"formats\":[{\"format_id\":\"251\",\"acodec\":\"opus\",\"abr\":128.0,"
            + "\"url\":\"https://example.invalid/a\"},{\"format_id\":\"140\",\"acodec\":\"aac\","
            + "\"abr\":129.5,\"url\":\"https://example.invalid/b\"}],\"entries\":null}";

    static final String GEMINI = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"line one\\nline two\"}]},"
            + "\"finishReason\":\"STOP\"}],\"usageMetadata\":{\"promptTokenCount\":12,"
            + "\"candidatesTokenCount\":34}}";

    static String preview(String s) {
        String t = s.replace("\n", "\\n");
        return t.length() <= 50 ? "\"" + t + "\"" : "\"" + t.substring(0, 50) + "...\" (" + t.length() + ")";
    }

    /** Parsing may succeed or may be rejected, but nothing except IllegalArgumentException may escape. */
    static void nothingElseEscapes(String text) {
        try {
            Json.parseComplete(text);
        } catch (IllegalArgumentException expected) {
            // the one type every caller already handles
        } catch (Throwable t) {
            fail("unexpected " + t.getClass().getName() + " for " + preview(text));
        }
    }

    /** Known-bad text must be rejected, and rejected as IllegalArgumentException. */
    static void mustBeRejected(String text) {
        Throwable got = null;
        try {
            Json.parseComplete(text);
        } catch (Throwable t) {
            got = t;
        }
        if (got == null) fail("expected a rejection for " + preview(text));
        assertTrue("only IllegalArgumentException may escape, got " + got.getClass().getName()
                + " for " + preview(text), got instanceof IllegalArgumentException);
    }

    static String nest(int n, char open, char close) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(open);
        b.append('1');
        for (int i = 0; i < n; i++) b.append(close);
        return b.toString();
    }

    @Test
    public void realPayloadsStillParse() {
        Map<?, ?> st = (Map<?, ?>) Json.parseComplete(STATION);
        assertEquals("Cool Radio", Json.str(st, "name"));
        assertEquals(128, Json.num(st, "bitrate"), 1e-9);
        assertEquals(1, Json.num(st, "lastcheckok"), 1e-9);
        assertEquals("", Json.str(st, "not_there"));

        Map<?, ?> yt = (Map<?, ?>) Json.parseComplete(YTDLP);
        assertEquals("abc123", Json.str(yt, "id"));
        assertEquals(213.5, Json.num(yt, "duration"), 1e-9);
        List<?> formats = (List<?>) yt.get("formats");
        assertEquals(2, formats.size());
        assertEquals("opus", Json.str(formats.get(0), "acodec"));
        assertEquals(129.5, Json.num(formats.get(1), "abr"), 1e-9);

        Map<?, ?> gm = (Map<?, ?>) Json.parseComplete(GEMINI);
        List<?> cands = (List<?>) gm.get("candidates");
        Map<?, ?> cand = (Map<?, ?>) cands.get(0);
        Map<?, ?> content = (Map<?, ?>) cand.get("content");
        List<?> parts = (List<?>) content.get("parts");
        assertEquals("line one\nline two", Json.str(parts.get(0), "text"));
        assertEquals(12, Json.num(gm.get("usageMetadata"), "promptTokenCount"), 1e-9);
    }

    @Test
    public void realisticDepthsStillParse() {
        for (int d : new int[] {1, 2, 5, 10, 25, 50, 100, 150, 200}) {
            assertTrue("array depth " + d, Json.parseComplete(nest(d, '[', ']')) instanceof List);
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 25; i++) b.append("{\"a\":");
        b.append("1");
        for (int i = 0; i < 25; i++) b.append('}');
        assertTrue(Json.parseComplete(b.toString()) instanceof Map);
    }

    @Test
    public void beyondTheLimitIsRejectedNotFatal() {
        for (int d : new int[] {201, 500, 5000, 10000, 100000}) {
            mustBeRejected(nest(d, '[', ']'));
            mustBeRejected(nest(d, '{', '}'));
        }
    }

    @Test
    public void cuttingARealAnswerShortNeverEscapesAnythingElse() {
        for (String payload : new String[] {STATION, YTDLP, GEMINI}) {
            for (int i = 0; i < payload.length(); i++) nothingElseEscapes(payload.substring(0, i));
        }
    }

    @Test
    public void ordinaryMalformedInputIsRejected() {
        mustBeRejected("{\"a\":1,}");
        mustBeRejected("[1,]");
        mustBeRejected("{\"a\" 1}");
        mustBeRejected("{\"a\":}");
        mustBeRejected("[1e]");
        mustBeRejected("[--1]");
        mustBeRejected("[1.2.3]");
        mustBeRejected("[\"\\uzzzz\"]");
        mustBeRejected("[\"\\u12\"]");
        mustBeRejected(STATION + "junk");
        mustBeRejected("[1,2]trailing");
    }

    @Test
    public void trailingTextIsRejectedOnlyByParseComplete() {
        // parse() stays lenient about what follows, as it always was; parseComplete() is the strict one
        assertEquals(1.0, ((Double) Json.parse("1 xyz")).doubleValue(), 1e-9);
        mustBeRejected("1 xyz");
    }
}
