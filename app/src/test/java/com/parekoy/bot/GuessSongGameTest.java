package com.parekoy.bot;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class GuessSongGameTest {
    private static YouTube.MixEntry song(String id, String title, String channel, int duration) {
        return new YouTube.MixEntry(id, title, duration, channel);
    }

    @Test public void choosesFreshAndNeverRepeatsVideoOrSongAcrossRefills() {
        GuessSongGame game = new GuessSongGame(new Random(1));
        long session = game.start();
        List<YouTube.MixEntry> initial = Arrays.asList(
                song("abcdefghijk", "Artist - Song One (Official Audio)", "Artist - Topic", 210),
                song("lmnopqrstuv", "Song Two", "Artist Two", 190));
        GuessSongGame.Round first = game.choose(initial, session);
        assertNotNull(first);
        assertEquals(1, game.playedCount());
        List<YouTube.MixEntry> refill = Arrays.asList(
                song(first.id, first.title, first.channel, 210),
                song("zyxwvutsrqp", "My Song - Artist", "Other Upload", 180),
                song("0123456789A", "Completely Fresh", "Fresh Artist", 200));
        GuessSongGame.Round second = game.choose(refill, session);
        assertNotNull(second);
        assertNotEquals(first.id, second.id);
        assertFalse("song identity must not repeat", second.id.equals(first.id));
        assertEquals(2, game.playedCount());
        assertNull(game.choose(Arrays.asList(song(first.id, first.title, first.channel, 210)), session));
    }

    @Test public void filtersBadCandidatesAndStaleSession() {
        GuessSongGame game = new GuessSongGame(new Random(1));
        long session = game.start();
        assertNull(game.choose(Arrays.asList(song("short", "Too Short", "", 190)), session));
        assertNull(game.choose(Arrays.asList(song("abcdefghijk", "Clip", "", 20)), session));
        game.stop();
        assertNull(game.choose(Arrays.asList(song("abcdefghijk", "Song", "", 120)), session));
    }

    @Test public void guessAwardsPointsDisplaysScoreAndFindsWinnerAtTen() {
        GuessSongGame game = new GuessSongGame(new Random(1));
        long session = game.start();
        GuessSongGame.Round round = game.choose(Collections.singletonList(song("abcdefghijk", "Artist - My Song", "", 200)), session);
        assertNull(game.correctGuess("no", "Walter", session));
        for (int i=1;i<10;i++) {
            assertEquals("", game.correctGuess(i == 1 ? "My Song" : "Different Song " + (i - 1), "Walter", session));
            round = game.choose(Collections.singletonList(song(String.format("song%07d", i), "Different Song " + i, "", 200)), session);
        }
        assertNotNull(round);
        assertEquals("Walter", game.correctGuess("Different Song 9", "Walter", session));
        assertEquals(Integer.valueOf(10), game.scores().get("Walter"));
        assertTrue(game.scoreboard().contains("Walter: 10"));
    }

    @Test public void channelAndPrivateGuessMatchingAcceptCorrectTitleAndRejectWrongGuess() {
        GuessSongGame game=new GuessSongGame(new Random(2)); long session=game.start();
        GuessSongGame.Round r=game.choose(Collections.singletonList(song("abcdefghijk","Artist - My Song (Official Audio)","Artist - Topic",180)),session);
        assertNotNull(r);
        assertNull(game.correctGuess("wrong answer","ChannelUser",session));
        assertEquals("",game.correctGuess("My Song","ChannelUser",session));
        assertEquals(Integer.valueOf(1),game.scores().get("ChannelUser"));
        assertTrue(GuessSongGame.matchesTitle("My Song","Artist - My Song (Official Audio)"));
    }
    @Test public void eachRoundHasTwentySecondDeadlineAndWinnerThresholdTen() {
        assertEquals(20000L, GuessSongGame.ROUND_MS);
        assertEquals(10, GuessSongGame.WIN_SCORE);
    }

    @Test public void scoreboardPutsEachPlayerOnItsOwnLine() {
        GuessSongGame game=new GuessSongGame(new Random(3)); long session=game.start();
        game.choose(Collections.singletonList(song("abcdefghijk","Artist - Song","",180)),session);
        assertEquals("",game.correctGuess("Song","Walter",session));
        String board=game.scoreboard();
        assertTrue(board.startsWith("Scoreboard:\nWalter: 1"));
        assertFalse("a literal backslash-n must never reach the channel",board.contains("\\n"));
    }
}
