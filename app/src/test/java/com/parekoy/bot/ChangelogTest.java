package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

/**
 * 2.20.22: the bot's ch command prints the newest "New in x:" lines from the bundled en.txt. It
 * used to print a list typed into the code that stopped at 1.9.29.
 */
public class ChangelogTest {

    @Test public void theNewestLineIsTheCurrentRelease() {
        List<String> lines = I18n.changelog(10);
        assertFalse("the bundled changelog is readable", lines.isEmpty());
        assertTrue("the newest line is the newest release, got: " + lines.get(0),
                lines.get(0).startsWith("New in 2.20."));
    }

    @Test public void everyLineIsANewInLine() {
        for (String l : I18n.changelog(10)) assertTrue(l, l.startsWith("New in "));
    }

    @Test public void itStopsAtTheLimitAskedFor() {
        assertEquals(3, I18n.changelog(3).size());
        assertEquals(1, I18n.changelog(1).size());
    }

    @Test public void theBotTextCarriesTheNewestRelease() {
        String text = ParekoyBot.changelogText();
        assertTrue(text.startsWith("Parekoy Android "));
        assertTrue("says what is new in this release: " + text.substring(0, Math.min(200, text.length())),
                text.contains("New in 2.20.21"));
        assertFalse("no stale 1.9.29 header as the first entry", text.contains("What's New\n\nNew in 1.9.29"));
    }
}
