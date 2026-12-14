package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.List;
import java.util.Map;

/**
 * Stabilization: the JSON reader is what every file and answer goes through (playlists, the
 * DJ history, the saved song, the vault, Radio Browser, Ahangify, Aparat, yt-dlp's answers), and it
 * has to fail the same way whatever is wrong with the text.
 *
 * It used to throw three different things: IllegalArgumentException for a few cases,
 * StringIndexOutOfBoundsException for a cut-off string or object, NumberFormatException for a broken
 * number or a backslash-u escape, and a StackOverflowError for deeply nested text. The last one is an Error, so
 * none of the callers' catch (Exception) blocks caught it and it took the thread down with it.
 */
public class JsonRobustnessTest {

    static final String GOOD =
            "{\"items\":[{\"title\":\"x\",\"n\":1.5,\"ok\":true},null],\"k\":\"v\\u00e9\",\"deep\":[[1,[2]]]}";

    static String preview(String s) {
        if (s == null) return "null";
        String t = s.replace("\n", "\\n");
        return t.length() <= 60 ? "\"" + t + "\"" : "\"" + t.substring(0, 60) + "...\" (" + t.length() + " chars)";
    }

    /** Only IllegalArgumentException is allowed: that is what the callers know how to handle. */
    static void assertBadJson(String text) {
        Throwable got = null;
        try {
            Json.parseComplete(text);
        } catch (Throwable t) {
            got = t;
        }
        if (got == null) fail("expected bad JSON, but it parsed: " + preview(text));
        if (!(got instanceof IllegalArgumentException))
            fail("expected IllegalArgumentException, got " + got.getClass().getName() + " for " + preview(text));
    }

    static String nest(int depth, char open, char close) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < depth; i++) b.append(open);
        b.append('1');
        for (int i = 0; i < depth; i++) b.append(close);
        return b.toString();
    }

    @Test
    public void validJsonStillParses() {
        Object o = Json.parseComplete(GOOD);
        assertTrue(o instanceof Map);
        Map<?, ?> m = (Map<?, ?>) o;
        List<?> items = (List<?>) m.get("items");
        assertEquals(2, items.size());
        assertEquals("x", Json.str(items.get(0), "title"));
        assertEquals(1.5, Json.num(items.get(0), "n"), 1e-9);
        assertEquals("v\u00e9", m.get("k"));
        assertNull(items.get(1));
        // the numbers and strings helpers behave as before
        assertEquals("1.5", Json.str(items.get(0), "n"));
        assertEquals(0, Json.num(m, "missing"), 1e-9);
        assertEquals("", Json.str(m, "missing"));
    }

    /** Every way of cutting the text short: one exception type, never one that isn't caught. */
    @Test
    public void everyTruncationIsBadJson() {
        for (int i = 0; i < GOOD.length(); i++) assertBadJson(GOOD.substring(0, i));
    }

    @Test
    public void brokenNumbersAndEscapesAreBadJson() {
        assertBadJson("[1e]");
        assertBadJson("[--1]");
        assertBadJson("[1.2.3]");
        assertBadJson("[-]");
        assertBadJson("[\"\\u12\"]");
        assertBadJson("[\"\\uzzzz\"]");
        assertBadJson("{\"a\" 1}");
        assertBadJson("{\"a\":}");
        assertBadJson("[1,]");
        assertBadJson("{\"a\":1,}");
        assertBadJson(GOOD + "junk");
    }

    /** The one that used to be fatal: a recursive reader and deeply nested text. */
    @Test
    public void deepNestingIsBadJsonNotAStackOverflow() {
        assertBadJson(nest(10000, '[', ']'));
        assertBadJson(nest(100000, '[', ']'));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 10000; i++) b.append("{\"a\":");
        b.append('1');
        for (int i = 0; i < 10000; i++) b.append('}');
        assertBadJson(b.toString());
    }

    /** Real nesting is nowhere near the limit, so nothing that used to parse stops parsing. */
    @Test
    public void saneNestingStillParses() {
        assertTrue(Json.parseComplete(nest(50, '[', ']')) instanceof List);
        assertTrue(Json.parseComplete(nest(Json.MAX_DEPTH, '[', ']')) instanceof List);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 50; i++) b.append("{\"a\":");
        b.append('1');
        for (int i = 0; i < 50; i++) b.append('}');
        assertTrue(Json.parseComplete(b.toString()) instanceof Map);
    }
}
