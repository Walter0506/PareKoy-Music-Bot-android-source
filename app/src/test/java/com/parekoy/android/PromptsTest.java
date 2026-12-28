package com.parekoy.android;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.parekoy.bot.Prompts;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

/**
 * 2.18.7: every question the bot can be waiting on, and whether a command typed while it is open
 * runs as a command (the question stays open) or is kept as its answer.
 *
 * The rule: yes, no, cancel, ok and a bare number belong to the question. Anything else that names
 * a command runs as that command. A question that wants free text (a song name, a reason, a search)
 * still gets it, because free text is not a command word.
 */
public class PromptsTest {

    private static final Set<String> CMDS = new HashSet<>(java.util.Arrays.asList(
            "bingo", "p", "play", "q", "queue", "n", "next", "s", "stop", "v", "volume",
            "pl", "playlist", "ly", "lyrics", "wp", "wattpad", "br", "bring", "dlp", "rs",
            "ded", "dedicate", "h", "help", "ch", "changes", "lc", "ulc", "j", "jail"));

    private static void aCommandRuns(String what) {
        assertTrue(what + ": bingo was swallowed", Prompts.commandWins("bingo", CMDS));
        assertTrue(what + ": p was swallowed", Prompts.commandWins("p some song", CMDS));
        assertTrue(what + ": help was swallowed", Prompts.commandWins("help", CMDS));
    }

    private static void itsOwnAnswersStay(String what) {
        for (String a : new String[]{"y", "yes", "n", "no", "0", "cancel", "ok", "3", "75"}) {
            assertFalse(what + ": " + a + " did not stay with the question", Prompts.commandWins(a, CMDS));
        }
    }

    @Test public void theWattpadQuestion() {          // wpState, ParekoyBot.wattpadAnswer
        aCommandRuns("wattpad"); itsOwnAnswersStay("wattpad");
        assertFalse("a title is not a command", Prompts.commandWins("the little prince", CMDS));
    }

    @Test public void theLyricsQuestion() {           // lyricsState, ParekoyBot.lyricsAnswer
        aCommandRuns("lyrics"); itsOwnAnswersStay("lyrics");
        assertFalse(Prompts.commandWins("kiss me slowly", CMDS));
    }

    @Test public void theBringQuestion() {            // bringState, ParekoyBot.bringAnswer
        aCommandRuns("bring"); itsOwnAnswersStay("bring");
    }

    @Test public void thePlaylistQuestion() {         // plState, ParekoyBot.playlistAnswer
        aCommandRuns("playlist"); itsOwnAnswersStay("playlist");
        assertFalse(Prompts.commandWins("opm love songs", CMDS));
    }

    @Test public void theLinkQuestion() {             // linkState, ParekoyBot.linkAnswer
        aCommandRuns("link"); itsOwnAnswersStay("link");
    }

    @Test public void theRestartQuestion() {          // rsState, ParekoyBot.rsAnswer
        aCommandRuns("restart"); itsOwnAnswersStay("restart");
        assertFalse("a reason is not a command", Prompts.commandWins("stabilization", CMDS));
    }

    @Test public void theMultiSongRequest() {         // multiState, ParekoyBot.multiAnswer
        aCommandRuns("multi"); itsOwnAnswersStay("multi");
        assertFalse("a song name is not a command", Prompts.commandWins("sana", CMDS));
    }

    @Test public void theDedicationQuestion() {       // dedState, ParekoyBot.dedAnswer
        aCommandRuns("dedication"); itsOwnAnswersStay("dedication");
    }

    @Test public void theLockedJoinYesNo() {          // joinRequests, ParekoyBot.lockAnswer
        aCommandRuns("locked join"); itsOwnAnswersStay("locked join");
    }

    @Test public void theBingoSetupItself() {         // Bingo.answer, checked before all of these
        aCommandRuns("bingo setup"); itsOwnAnswersStay("bingo setup");
        assertFalse("a bare number is the menu's own answer", Prompts.commandWins("2", CMDS));
    }

    @Test public void aCommandWithArgumentsStillRuns() {
        assertTrue(Prompts.commandWins("  play  eraserheads  ", CMDS));
        assertTrue(Prompts.commandWins("BINGO stop", CMDS));
        assertFalse(Prompts.commandWins("notacommand", CMDS));
    }
}
