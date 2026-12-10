package com.parekoy.bot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** 1.9.7: p <song> plays now; a leading-space title is ordinary unrecognised text. */
public class SpaceRequest194Test {

    @Test public void pTitleRequestsASongAndPAloneRemainsACommand() {
        assertTrue(ParekoyBot.isSongRequest("p Bohemian Rhapsody"));
        assertEquals("song", ParekoyBot.messageKind("p Bohemian Rhapsody"));
        assertEquals("Bohemian Rhapsody", ParekoyBot.songQuery("p Bohemian Rhapsody"));
        assertEquals("Bohemian Rhapsody", ParekoyBot.songQuery(" p Bohemian Rhapsody  "));
        assertEquals("command", ParekoyBot.messageKind("p"));
        assertFalse(ParekoyBot.isSongRequest("p"));
    }

    @Test public void leadingSpaceTitleDoesNotRequestASong() {
        for (String text : new String[]{" Bohemian Rhapsody", "   Bohemian Rhapsody", "	Bohemian Rhapsody"}) {
            assertFalse(text, ParekoyBot.isSongRequest(text));
            assertEquals(text, "command", ParekoyBot.messageKind(text));
            assertEquals("", ParekoyBot.songQuery(text));
        }
    }

    @Test public void commandsAndChatAreNotSongRequests() {
        for (String c : new String[]{"h", "help", "n", "s", "stop", "v 50", "q despacito", "rf", "gm",
                "gm stop", "st", "cm on", "lock", "x", "3", "+30", "kumusta kayo", "Bohemian Rhapsody", "a frozen"}) {
            assertFalse(c, ParekoyBot.isSongRequest(c));
            assertEquals(c, "command", ParekoyBot.messageKind(c));
        }
    }

    @Test public void emptyAndOnlyWhitespaceAreIgnored() {
        for (String c : new String[]{"", " ", "    ", "\t", "   ", "\n"}) {
            assertFalse(c, ParekoyBot.isSongRequest(c));
            assertEquals("[" + c + "]", "ignore", ParekoyBot.messageKind(c));
        }
        assertFalse(ParekoyBot.isSongRequest(null));
        assertEquals("ignore", ParekoyBot.messageKind(null));
    }

    @Test public void translatorsGetTheRestoredCommand() throws Exception {
        String en;
        try (InputStream in = ParekoyBot.class.getResourceAsStream("/com/parekoy/bot/i18n/en.txt")) {
            en = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(en.contains("p <song or YouTube link> - play it now"));
        assertTrue(en.contains("Use p <song> to play a song now"));
        assertFalse(en.contains("(space) <song or YouTube link>"));
        assertFalse(en.contains("type a space first"));
    }
}
