package com.parekoy.bot;

import static org.junit.Assert.*;
import org.junit.Test;

/** DJ mode replaces the public status line and notification text without exposing the track title. */
public class DjStatusTest {
    @Test public void djStatusShowsStationAndOnBoardDjsButNeverTrackTitle() {
        String suffix = ParekoyBot.statusSuffix(true, "DJ Mark", false, "PRIVATE TRACK TITLE", false);
        assertEquals(" - Parekoy radio - DJ Mark", suffix);
        assertFalse(suffix.contains("PRIVATE TRACK TITLE"));
        String display = ParekoyBot.statusDisplay(true, "DJ Mark", false, "PRIVATE TRACK TITLE", false, "custom");
        assertEquals("Parekoy radio - DJ Mark", display);
        assertFalse(display.contains("PRIVATE TRACK TITLE"));
    }

    @Test public void historyGuardSurvivesDjSessionStopAndStart() {
        DjRotation rotation = new DjRotation();
        YouTube.MixEntry first = new YouTube.MixEntry("abcdefghijk", "Pastor Bong - Awit ng Pag-asa", 185, "Pastor Bong Official");
        rotation.remember(first);
        DjSession firstRun = new DjSession();
        firstRun.start(3);
        firstRun.reserve(first);
        firstRun.stop();
        DjSession secondRun = new DjSession();
        secondRun.start(3);
        YouTube.MixEntry duplicateId = new YouTube.MixEntry("abcdefghijk", "Different upload title", 185, "Other Channel");
        YouTube.MixEntry sameSong = new YouTube.MixEntry("lmnopqrstuv", "Awit ng Pag-asa - Pastor Bong", 190, "Pastor Bong");
        YouTube.MixEntry fresh = new YouTube.MixEntry("zyxwvutsrqp", "Bagong Awit ng Pag-asa", 180, "Pastor Bong");
        assertTrue(rotation.contains(duplicateId));
        assertTrue(rotation.contains(sameSong));
        assertFalse(rotation.contains(fresh));
        assertEquals(1, rotation.size());
    }

    @Test public void historyGuardSurvivesProcessRestartAndKeepsVideosAndSongKeys() throws Exception {
        java.io.File dir = java.nio.file.Files.createTempDirectory("dj-rotation-test").toFile();
        java.io.File store = DjRotation.storeFile(dir, "example.test", 10333);
        DjRotation firstProcess = new DjRotation(store);
        YouTube.MixEntry first = new YouTube.MixEntry("abcdefghijk", "Pastor Bong - Awit ng Pag-asa", 185, "Pastor Bong Official");
        firstProcess.remember(first);

        DjRotation afterRestart = new DjRotation(store);
        YouTube.MixEntry duplicateId = new YouTube.MixEntry("abcdefghijk", "Different upload title", 185, "Other Channel");
        YouTube.MixEntry sameSong = new YouTube.MixEntry("lmnopqrstuv", "Awit ng Pag-asa - Pastor Bong", 190, "Pastor Bong");
        YouTube.MixEntry fresh = new YouTube.MixEntry("zyxwvutsrqp", "Bagong Awit ng Pag-asa", 180, "Pastor Bong");
        assertTrue(afterRestart.contains(duplicateId));
        assertTrue(afterRestart.contains(sameSong));
        assertFalse(afterRestart.contains(fresh));
        assertEquals(1, afterRestart.size());
    }

    @Test public void rotationStoreIsScopedToServerIdentity() {
        java.io.File dir = new java.io.File("data");
        assertNotEquals(DjRotation.storeFile(dir, "one.example", 10333), DjRotation.storeFile(dir, "two.example", 10333));
        assertNotEquals(DjRotation.storeFile(dir, "one.example", 10333), DjRotation.storeFile(dir, "one.example", 10334));
        assertEquals(DjRotation.storeFile(dir, "ONE.EXAMPLE", 10333), DjRotation.storeFile(dir, "one.example", 10333));
    }

    @Test public void outsideDjModeExistingStatusBehaviorIsPreserved() {
        assertEquals(" - playing Song", ParekoyBot.statusSuffix(false, "", false, "Song", false));
        assertEquals(" - paused: Song", ParekoyBot.statusSuffix(false, "", false, "Song", true));
        assertEquals(" - playing Guess the Song", ParekoyBot.statusSuffix(false, "", true, "Song", false));
        assertEquals("Guess the Song", ParekoyBot.statusDisplay(false, "", true, "Song", false, "custom"));
        assertEquals("Custom status", ParekoyBot.statusDisplay(false, "", false, "", false, "Custom status"));
    }
}
