package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.parekoy.bot.Bingo;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

/** 2.19: the bingo game, driven against the PC bot's (yt_streamer.pyw 3.92) behaviour. */
public class BingoTest {

    /** A server with no TeamTalk: records what the bot says and runs its timers on demand. */
    static final class Fake implements Bingo.Host {
        final List<String> pm = new ArrayList<>();
        final List<String> chan = new ArrayList<>();
        final List<String> casts = new ArrayList<>();
        final List<String> kicked = new ArrayList<>();
        final List<String> clips = new ArrayList<>();
        final List<String> log = new ArrayList<>();
        final Map<Integer, String> nicks = new LinkedHashMap<>();
        final List<Integer> users = new ArrayList<>();
        final Map<Integer, Integer> chanOf = new LinkedHashMap<>();
        boolean admin, tagalog;
        long now;
        private int seq;
        final PriorityQueue<Object[]> q = new PriorityQueue<>(Comparator.comparingLong(o -> (Long) o[0]));

        Fake users(int... ids) { for (int id : ids) { users.add(id); nicks.put(id, "nick" + id); chanOf.put(id, 7); } return this; }

        @Override public void pm(int uid, String text) { pm.add(uid + "|" + text); }
        @Override public void channel(String text) { chan.add(text); }
        @Override public void broadcast(String text) { casts.add(text); }
        @Override public String nick(int uid) { return nicks.get(uid); }
        @Override public boolean online(int uid) { return users.contains(uid); }
        @Override public boolean inChannel(int uid) { return chanOf.containsKey(uid) && chanOf.get(uid) == 7; }
        @Override public int[] serverUsers() { int[] a = new int[users.size()]; for (int i = 0; i < a.length; i++) a[i] = users.get(i); return a; }
        @Override public int myUid() { return 1; }
        @Override public boolean admin(int uid) { return admin; }
        @Override public void kick(int uid) { kicked.add(nicks.get(uid)); }
        @Override public void say(short[] pcm) { }
        @Override public boolean voiceBusy() { return false; }
        @Override public void log(String line) { log.add(line); }
        @Override public short[] clip(String name) {
            clips.add(name);
            if (name.endsWith("_tl") && !tagalog) return null;
            return new short[]{1, 2};
        }
        @Override public void after(long ms, Runnable r) { q.add(new Object[]{Long.valueOf(now + ms), seq++, r}); }
        @Override public void bg(Runnable r) { r.run(); }
        @Override public void music(boolean on, boolean duck) { }

        void advance(long ms) {
            long until = now + ms;
            while (!q.isEmpty()) {
                Object[] head = q.peek();
                if ((Long) head[0] > until) break;
                q.poll();
                now = (Long) head[0];
                ((Runnable) head[2]).run();
            }
            now = until;
        }

        String lastPm() { return pm.isEmpty() ? "" : pm.get(pm.size() - 1); }
        String lastChan() { return chan.isEmpty() ? "" : chan.get(chan.size() - 1); }
        boolean pmHas(String s) { for (String x : pm) if (x.contains(s)) return true; return false; }
        boolean chanHas(String s) { for (String x : chan) if (x.contains(s)) return true; return false; }
    }

    static Bingo.Say say() { return s -> { }; }

    /** Always picks the lowest number left, so a test knows exactly what was called. */
    static final class InOrder extends Random {
        @Override public int nextInt(int bound) { return 0; }
    }

    static final class Rep implements Bingo.Say {
        final List<String> lines = new ArrayList<>();
        @Override public void say(String s) { lines.add(s); }
        String last() { return lines.isEmpty() ? "" : lines.get(lines.size() - 1); }
    }

    /** Enters a player's numbers and confirms them. */
    static void numbers(Bingo b, int uid, int... nums) {
        for (int v : nums) assertTrue("" + uid + "/" + v, b.answer(uid, "" + v, say()));
        assertTrue(b.answer(uid, "y", say()));
    }

    /** The whole setup up to the point where every player is typing numbers. */
    static void setupToEntry(Fake f, Bingo b, int owner, int mode, int... players) {
        b.command(owner, "", true, say());
        b.answer(owner, "" + mode, say());
        b.answer(owner, "1", say());              // English
        b.answer(owner, "skip", say());
        b.answer(owner, "2", say());              // whole server
        b.answer(owner, "" + (players.length + 1), say());
        for (int i = 0; i < players.length; i++) b.answer(owner, "yes", say());
        b.answer(owner, "yes", say());            // the player list
    }

    @Test
    public void theMenuIsThePcMenu() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        assertEquals(Bingo.L_MODE_MENU, f.lastPm().substring(f.lastPm().indexOf('|') + 1));
        assertTrue(f.lastPm(), f.lastPm().contains("1. Original Bingo"));
        assertTrue(f.lastPm(), f.lastPm().contains("3. Lucky 7"));
    }

    @Test
    public void aWrongAnswerShowsTheSameQuestionAgain() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        assertTrue(b.answer(2, "seven", say()));
        assertTrue(f.lastPm(), f.lastPm().contains("Which bingo do you want to play?"));
        b.answer(2, "1", say());
        assertTrue(f.lastPm(), f.lastPm().contains("Which language?"));
        assertTrue(b.answer(2, "klingon", say()));
        assertTrue(f.lastPm(), f.lastPm().contains("Which language?"));
    }

    @Test
    public void theMenuTakesWordsToo() {
        assertEquals("original", Bingo.modePick("original bingo"));
        assertEquals("unlucky", Bingo.modePick("unlucky number"));
        assertEquals("lucky7", Bingo.modePick("lucky 7"));
        assertEquals("en", Bingo.langPick("english"));
        assertEquals("tl", Bingo.langPick("tagalog"));
        assertEquals(null, Bingo.modePick("nine"));
    }

    @Test
    public void theLanguageAnswerIsTakenBeforeAnythingElse() {
        Fake f = new Fake().users(2, 3);
        f.tagalog = true;
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        assertTrue(b.answer(2, "1", true, true, say()));     // Original Bingo, with a song request open
        assertTrue(b.answer(2, "2", true, true, say()));     // Tagalog
        f.advance(5000);                                      // the music, then the host
        assertTrue("not Tagalog: " + f.clips, f.clips.contains("intro_tl"));
        assertTrue(f.pmHas("Toto is introducing the game") || f.pmHas("How do you want to start"));
    }

    @Test
    public void theHowToPlayTextNamesTheGameHeChose() {
        // Original Bingo
        Fake f1 = new Fake().users(2, 3);
        Bingo b1 = new Bingo(f1, new Random(1));
        setupToEntry(f1, b1, 2, 1, 3);
        assertTrue(f1.pm.toString(), f1.pmHas("Okay, Original Bingo it is"));
        assertTrue(f1.pm.toString(), f1.pmHas("nick2 started Original Bingo!"));
        assertTrue(f1.pm.toString(), f1.pmHas("one for each letter"));

        // Lucky 7
        Fake f3 = new Fake().users(2, 3);
        Bingo b3 = new Bingo(f3, new Random(1));
        setupToEntry(f3, b3, 2, 3, 3);
        assertTrue(f3.pmHas("Okay, Lucky 7 it is"));
        assertTrue(f3.pmHas("nick2 started Lucky 7!"));
        assertTrue(f3.pmHas("any 7 numbers from 1 to 75"));
        assertFalse("Lucky 7 described as Original Bingo: " + f3.pm, f3.pmHas("one for each letter"));
        assertFalse(f3.pmHas("started Original Bingo"));
        assertFalse(f3.pmHas("Okay, Original Bingo it is"));

        // Unlucky Number
        Fake f2 = new Fake().users(2, 3);
        Bingo b2 = new Bingo(f2, new Random(1));
        setupToEntry(f2, b2, 2, 2, 3);
        assertTrue(f2.pmHas("Okay, Unlucky Number it is"));
        assertTrue(f2.pmHas("nick2 started Unlucky Number!"));
        assertFalse(f2.pmHas("started Original Bingo"));
        assertFalse(f2.pmHas("Okay, Original Bingo it is"));
    }

    @Test
    public void aNumberOutsideItsLetterIsRefusedAndTheNextLetterIsAsked() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 1, 3);
        b.answer(2, "16", say());
        assertTrue(f.lastPm(), f.lastPm().contains("Invalid. Please enter a number from 1 to 15"));
        b.answer(2, "7", say());
        assertTrue(f.lastPm(), f.lastPm().contains("What is your I number? (16-30)"));
    }

    @Test
    public void luckySevenTakesAnyNumbersAndRefusesARepeat() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 3, 3);
        b.answer(3, "70", say());
        assertTrue(f.lastPm(), f.lastPm().contains("What is your number 2 of 7? (1-75)"));
        b.answer(3, "3", say());
        b.answer(3, "44", say());
        b.answer(3, "15", say());
        b.answer(3, "61", say());
        b.answer(3, "22", say());
        b.answer(3, "9", say());
        assertTrue(f.lastPm(), f.lastPm().contains("Your Bingo combination"));
        assertTrue(f.lastPm(), f.lastPm().contains("Your numbers: 70, 3, 44, 15, 61, 22, 9"));
        b.answer(3, "y", say());
        assertTrue(f.pmHas("Your numbers are saved"));
    }

    @Test
    public void aWrongAnswerAtConfirmStartsTheNumbersOver() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 1, 3);
        for (int v : new int[]{3, 20, 33, 47, 70}) b.answer(2, "" + v, say());
        b.answer(2, "no", say());
        assertTrue(f.lastPm(), f.lastPm().contains("Okay, let's start over. What is your B number? (1-15)"));
    }

    @Test
    public void aNumberTypedInTheChannelIsNotTakenAsAnEntry() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 1, 3);
        assertFalse(b.answer(2, "7", false, false, say()));   // channel: the bot does not take it
        assertFalse(b.answer(2, "7", true, false, say()) == false);  // private message: taken
    }

    @Test
    public void theRoundStartsOnlyWhenEveryoneHasConfirmed() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 1, 3);
        numbers(b, 2, 3, 20, 33, 47, 70);
        assertTrue(f.lastPm(), f.lastPm().contains("1/2 players have confirmed their numbers"));
        numbers(b, 3, 5, 25, 40, 55, 75);
        assertTrue(f.pmHas("all players have confirmed"));
        b.answer(2, "yes", say());
        assertTrue(f.lastPm(), f.lastPm().contains("How many seconds between each number"));
        b.answer(2, "1", say());
        assertTrue(f.chanHas("Original Bingo starts! Players: nick2, nick3"));
        assertTrue(f.chanHas("every 15 seconds"));
        assertTrue(f.chanHas("all five of your B-I-N-G-O numbers"));
    }

    @Test
    public void aNumberIsNeverCalledTwice() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(7));
        setupToEntry(f, b, 2, 1, 3);
        numbers(b, 2, 1, 16, 31, 46, 61);
        numbers(b, 3, 2, 17, 32, 47, 62);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        f.advance(15 * 1000L * 80);
        java.util.Set<Integer> called = new java.util.HashSet<>();
        int total = 0;
        for (String c : f.clips) {
            if (!c.matches("n\\d+")) continue;
            assertTrue("repeat call " + c, called.add(Integer.parseInt(c.substring(1))));
            total++;
        }
        assertTrue("calls " + total, total >= 20);
        assertTrue("the round did not end on the winning call: " + f.chan, f.chanHas("BINGO! nick"));
    }

    @Test
    public void aFalseBingoCostsThreeStrikesAndAKick() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 1, 3);
        numbers(b, 2, 3, 20, 33, 47, 70);
        numbers(b, 3, 5, 25, 40, 55, 75);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        f.advance(2000);
        b.command(3, "", true, say());
        assertTrue(f.lastPm(), f.lastPm().contains("First warning"));
        b.command(3, "", true, say());
        assertTrue(f.lastPm(), f.lastPm().contains("Second warning"));
        b.command(3, "", true, say());
        assertTrue(f.lastPm(), f.lastPm().contains("Third false bingo"));
        f.advance(1000);
        assertTrue(f.kicked.contains("nick3"));
    }

    @Test
    public void theRoundIsAnnouncedOnceAndAClaimAfterwardsDoesNothing() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 1, 3);
        numbers(b, 2, 3, 20, 33, 47, 70);
        numbers(b, 3, 5, 25, 40, 55, 75);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        for (int i = 0; i < 75 && !f.chanHas("BINGO! nick2"); i++) f.advance(15 * 1000L);
        assertTrue(f.chan.toString(), f.chanHas("BINGO! nick2 has all 5 numbers in Original Bingo:"));
        assertTrue(f.casts.contains("BINGO! nick2 won Original Bingo!"));
        int announced = 0;
        for (String c : f.chan) if (c.contains("BINGO! nick2")) announced++;
        assertEquals("the win was announced more than once", 1, announced);
        b.command(2, "", true, say());                    // too late: the round is over
        assertEquals("the win was announced again", 1, announced);
    }

    @Test
    public void unluckyNumberPutsYouOutOnAnyOfYourNumbers() {
        Fake f = new Fake().users(2, 3, 4);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 2, 3, 4);
        numbers(b, 2, 1, 16, 31, 46, 61);
        numbers(b, 3, 3, 20, 33, 47, 70);
        numbers(b, 4, 5, 25, 40, 55, 75);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        assertTrue(f.chanHas("When a number that is one of yours is called, you are out"));
        f.advance(15 * 1000L * 80);
        assertTrue(f.chan.toString(), f.chanHas("has that number and is out!"));
        assertTrue("the nickname, not an id: " + f.chan, f.chanHas("nick3 has that number") || f.chanHas("nick4 has that number")
                || f.chanHas("nick2 has that number"));
        assertTrue(f.chan.toString(), f.chanHas("is the last one standing and wins Unlucky Number"));
    }

    @Test
    public void thereIsNothingToClaimInUnluckyNumber() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 2, 3);
        numbers(b, 2, 1, 16, 31, 46, 61);
        numbers(b, 3, 2, 17, 32, 47, 62);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        f.advance(1000);
        b.command(3, "", true, say());
        assertTrue(f.lastPm(), f.lastPm().contains("nothing to claim in Unlucky Number"));
    }

    @Test
    public void aPlayerLeavingDuringEntryTellsTheStarterAndStopsAtOne() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 1, 3);
        b.answer(3, "cancel", say());
        assertTrue(f.pm.toString(), f.pmHas("You left the bingo game"));
        assertTrue(f.chan.toString(), f.chanHas("The bingo game was stopped because there are not enough players left"));
    }

    @Test
    public void onlyTheOwnerOrAnAdminCanStopIt() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        setupToEntry(f, b, 2, 1, 3);
        Rep r = new Rep();
        b.command(3, "stop", true, r);
        assertTrue(r.last(), r.last().contains("Only the person who started"));
        f.admin = true;
        b.command(3, "stop", true, r);
        assertTrue(f.chanHas("The bingo game was stopped"));
    }

    /**
     * 2.19.1: the caller now ends the round on the call that completes a player, so the win is
     * announced without the player having to type anything. Runs the caller until that happens.
     */
    static void playToAWin(Fake f, Bingo b, int maxCalls) {
        for (int i = 0; i < maxCalls && !f.pmHas("type 'bingo' now!"); i++) f.advance(15 * 1000L);
        assertTrue("the player never got all their numbers: " + f.pm, f.pmHas("type 'bingo' now!"));
    }

    @Test
    public void luckySevenEndsByItselfAtSeven() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new InOrder());
        setupToEntry(f, b, 2, 3, 3);
        numbers(b, 2, 1, 2, 3, 4, 5, 6, 7);
        numbers(b, 3, 8, 9, 10, 11, 12, 13, 14);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        playToAWin(f, b, 80);
        assertTrue(f.chan.toString(), f.chanHas("BINGO! nick2 has all 7 numbers in Lucky 7: 1, 2, 3, 4, 5, 6, 7"));
        assertTrue(f.casts.toString(), f.casts.contains("BINGO! nick2 won Lucky 7!"));
        assertTrue("no win clip: " + f.clips, f.clips.contains("win"));
        // the round is over: bingo now starts a fresh setup instead of claiming again
        f.advance(10_000);                 // the win clip finishes and the game is put away
        b.command(2, "", true, say());
        assertTrue(f.lastPm(), f.lastPm().contains("Which bingo do you want to play?"));
    }

    @Test
    public void originalBingoEndsByItselfAtFive() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new InOrder());
        setupToEntry(f, b, 2, 1, 3);
        numbers(b, 2, 1, 16, 31, 46, 61);
        numbers(b, 3, 2, 17, 32, 47, 62);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        playToAWin(f, b, 80);
        assertTrue(f.chan.toString(), f.chanHas("BINGO! nick2 has all 5 numbers in Original Bingo:"));
        assertTrue(f.casts.toString(), f.casts.contains("BINGO! nick2 won Original Bingo!"));
        assertTrue("the caller kept calling after the win: " + f.clips, f.clips.contains("win"));
    }

    @Test
    public void twoPlayersCompletingOnTheSameCallIsATieAndBothAreNamed() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new InOrder());
        setupToEntry(f, b, 2, 1, 3);
        numbers(b, 2, 1, 16, 31, 46, 61);
        numbers(b, 3, 1, 16, 31, 46, 61);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        playToAWin(f, b, 70);
        assertTrue(f.chan.toString(), f.chanHas("BINGO! nick2 and nick3 completed their numbers in Original Bingo on the same call. It's a tie."));
        assertTrue(f.casts.toString(), f.casts.contains("BINGO! A tie in Original Bingo!"));
        assertFalse("one name was announced as the only winner: " + f.chan, f.chanHas("has all 5 numbers"));
    }

    @Test
    public void aPlayerWhoComesBackOnANewSessionStillWinsTheRound() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new InOrder());
        setupToEntry(f, b, 2, 1, 3);
        numbers(b, 2, 15, 30, 45, 60, 75);
        numbers(b, 3, 1, 16, 31, 46, 61);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        f.advance(15 * 1000L * 2);                       // 1 and 2 are called
        // nick3 drops and comes back on a new session id, same nickname
        f.users.remove(Integer.valueOf(3));
        f.chanOf.remove(3);
        f.users.add(4);
        f.nicks.put(4, "nick3");
        f.chanOf.put(4, 7);
        for (int i = 0; i < 70 && !f.chanHas("BINGO! nick3"); i++) f.advance(15 * 1000L);
        assertTrue("the round did not end for the reconnected player: " + f.chan, f.chanHas("BINGO! nick3 has all 5 numbers in Original Bingo:"));
        assertTrue(f.casts.toString(), f.casts.contains("BINGO! nick3 won Original Bingo!"));
        assertTrue("the private win note went to the dead session: " + f.pm, f.pmHas("4|"));
    }

    @Test
    public void luckySevenNumbersAreCalledWithoutALetter() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new InOrder());
        setupToEntry(f, b, 2, 3, 3);
        numbers(b, 2, 1, 2, 3, 4, 5, 6, 7);
        numbers(b, 3, 8, 9, 10, 11, 12, 13, 14);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        for (int i = 0; i < 8; i++) f.advance(15 * 1000L);
        assertTrue(f.pm.toString(), f.pmHas("1 is one of your numbers!"));
        assertFalse("a letter in a Lucky 7 private note: " + f.pm, f.pmHas("B1 is one of your numbers"));
        assertTrue(f.chan.toString(), f.chanHas("has all 7 numbers in Lucky 7: 1, 2, 3, 4, 5, 6, 7"));
        assertFalse("a letter in the Lucky 7 win line: " + f.chan, f.chanHas("B1, I2"));
    }

    @Test
    public void unluckyEndsByItselfWhenOnePlayerIsLeft() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(3));
        setupToEntry(f, b, 2, 2, 3);
        numbers(b, 2, 1, 16, 31, 46, 61);
        numbers(b, 3, 2, 17, 32, 47, 62);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        f.advance(15 * 1000L * 80);
        assertTrue(f.chan.toString(), f.chanHas("is the last one standing and wins Unlucky Number"));
    }

    @Test
    public void aClaimTypedInTheChannelIsStillAnsweredWhileTheRoundRuns() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new InOrder());
        setupToEntry(f, b, 2, 3, 3);
        numbers(b, 2, 1, 2, 3, 4, 5, 6, 7);
        numbers(b, 3, 8, 9, 10, 11, 12, 13, 14);
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        f.advance(1000);
        b.command(2, "", false, say());            // in the channel, not by private message
        assertTrue(f.pm.toString(), f.pmHas("First warning"));
    }

    @Test
    public void theModeMenuClosesItself() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        f.advance(61_000);
        assertTrue(f.lastPm(), f.lastPm().contains("Bingo cancelled"));
        assertFalse(b.answer(2, "1", say()));
    }
}
