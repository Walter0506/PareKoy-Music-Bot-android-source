package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.util.List;

/**
 * 2.20.0: the feedback queue and the co-developer list.
 *
 * The queue is what makes feedback safe on a phone with no signal: an item is written before
 * anything is attempted, and it survives being read back. These tests drive the file itself, with
 * no Android around it, which is also how the sender reads it.
 */
public class FeedbackQueueTest {

    static File dir() {
        File d = new File(System.getProperty("java.io.tmpdir"), "feedback-test-" + System.nanoTime());
        d.mkdirs();
        return d;
    }

    static FeedbackStore.Item item(String text, String email) {
        FeedbackStore.Item i = new FeedbackStore.Item();
        i.kind = "bug";
        i.text = text;
        i.email = email;
        i.app = "2.20.0";
        i.android = "14";
        i.phone = "Google Pixel 6";
        i.lang = "tl";
        return i;
    }

    @Test
    public void anItemSurvivesBeingWrittenAndReadBack() {
        File f = FeedbackStore.file(dir());
        String id = FeedbackStore.add(f, item("The equalizer is silent", "juan@gmail.com"));
        assertFalse(id.isEmpty());
        List<FeedbackStore.Item> all = FeedbackStore.list(f);
        assertEquals(1, all.size());
        FeedbackStore.Item back = all.get(0);
        assertEquals(id, back.id);
        assertEquals("bug", back.kind);
        assertEquals("The equalizer is silent", back.text);
        assertEquals("juan@gmail.com", back.email);
        assertEquals("2.20.0", back.app);
        assertEquals("14", back.android);
        assertEquals("Google Pixel 6", back.phone);
        assertEquals("tl", back.lang);
        assertTrue(back.time > 0);
    }

    @Test
    public void awkwardTextComesBackExactly() {
        File f = FeedbackStore.file(dir());
        String text = "line one\nline two | with a pipe\ntagalog: Wala akong marinig\nemoji 🎱 and 100% + & = ok";
        FeedbackStore.add(f, item(text, "a@b.co"));
        assertEquals(text, FeedbackStore.list(f).get(0).text);
    }

    @Test
    public void itemsWaitInOrderAndLeaveWhenSent() {
        File f = FeedbackStore.file(dir());
        String a = FeedbackStore.add(f, item("first", "a@b.co"));
        String b = FeedbackStore.add(f, item("second", "a@b.co"));
        String c = FeedbackStore.add(f, item("third", "a@b.co"));
        List<FeedbackStore.Item> all = FeedbackStore.list(f);
        assertEquals(3, all.size());
        assertEquals("first", all.get(0).text);
        assertEquals("third", all.get(2).text);

        assertTrue(FeedbackStore.remove(f, b));
        assertEquals(2, FeedbackStore.count(f));
        assertEquals("first", FeedbackStore.list(f).get(0).text);
        assertEquals("third", FeedbackStore.list(f).get(1).text);
        assertFalse("a second remove must say it was not there", FeedbackStore.remove(f, b));
        assertEquals(2, FeedbackStore.count(f));
    }

    @Test
    public void theQueueIsCappedSoItCannotFillThePhone() {
        File f = FeedbackStore.file(dir());
        for (int i = 0; i < FeedbackStore.MAX + 5; i++) FeedbackStore.add(f, item("item " + i, "a@b.co"));
        assertEquals(FeedbackStore.MAX, FeedbackStore.count(f));
        // the newest is kept, the oldest are dropped
        List<FeedbackStore.Item> all = FeedbackStore.list(f);
        assertEquals("item " + (FeedbackStore.MAX + 4), all.get(all.size() - 1).text);
        assertEquals("item 5", all.get(0).text);
    }

    @Test
    public void twoItemsMadeInTheSameMillisecondGetDifferentIds() {
        File f = FeedbackStore.file(dir());
        String a = FeedbackStore.add(f, item("one", "a@b.co"));
        String b = FeedbackStore.add(f, item("two", "a@b.co"));
        assertNotNull(a);
        assertFalse(a.equals(b));
    }

    @Test
    public void aDamagedLineIsSkippedAndTheRestStillReads() {
        File f = FeedbackStore.file(dir());
        FeedbackStore.add(f, item("good", "a@b.co"));
        try (java.io.FileWriter w = new java.io.FileWriter(f, true)) {
            w.write("this line is not an item\n");
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        List<FeedbackStore.Item> all = FeedbackStore.list(f);
        assertEquals(1, all.size());
        assertEquals("good", all.get(0).text);
    }

    @Test
    public void anAddressIsOnlyAcceptedWhenItLooksLikeOne() {
        assertTrue(CoDevStore.looksLikeEmail("juan@gmail.com"));
        assertTrue(CoDevStore.looksLikeEmail("  juan.dela.cruz@parekoy.ph  "));
        assertFalse(CoDevStore.looksLikeEmail("juan"));
        assertFalse(CoDevStore.looksLikeEmail("juan@"));
        assertFalse(CoDevStore.looksLikeEmail("juan@gmail"));
        assertFalse(CoDevStore.looksLikeEmail("@gmail.com"));
        assertFalse(CoDevStore.looksLikeEmail("juan@@gmail.com"));
        assertFalse(CoDevStore.looksLikeEmail("juan garcia@gmail.com"));
        assertFalse(CoDevStore.looksLikeEmail(""));
        assertFalse(CoDevStore.looksLikeEmail(null));
    }

    @Test
    public void theAdminCodeIsMadeOnThePhoneAndHasNoLookalikeCharacters() {
        String a = CoDevStore.newCode();
        String b = CoDevStore.newCode();
        assertEquals(CoDevStore.CODE_LENGTH, a.length());
        assertFalse("two codes must differ", a.equals(b));
        for (char ch : a.toCharArray()) {
            assertFalse("0 and o look alike", ch == '0' || ch == 'o');
            assertFalse("1, l and i look alike", ch == '1' || ch == 'l' || ch == 'i');
            assertTrue(CoDevStore.ALPHABET.indexOf(ch) >= 0);
        }
    }

    @Test
    public void theOneLineSummaryIsShortEnoughForTheQueueList() {
        String longText = "x".repeat(200);
        String one = FeedbackActivity.oneLine(longText);
        assertTrue(one.length() <= 61);
        assertTrue(one.endsWith("…"));
        assertEquals("short", FeedbackActivity.oneLine("short"));
        assertEquals("a b", FeedbackActivity.oneLine("a\nb"));
    }
}
