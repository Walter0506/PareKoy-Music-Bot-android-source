package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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

/** 2.18: the bingo game itself, driven with a fake server so every step is checked. */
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
        boolean admin;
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
        boolean tagalog;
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
        int countPm(String s) { int n = 0; for (String x : pm) if (x.contains(s)) n++; return n; }
    }

    static Bingo.Say say() { return s -> { }; }

    /** A reply that is recorded, for the lines the bot says back where the request came from. */
    static final class Rep implements Bingo.Say {
        final List<String> lines = new ArrayList<>();
        @Override public void say(String s) { lines.add(s); }
        String last() { return lines.isEmpty() ? "" : lines.get(lines.size() - 1); }
    }

    /** Owner 2 with player 3, both in the channel, and a fixed number order. */
    static Bingo ready(Fake f, long... order) {
        Bingo b = new Bingo(f, new Random(42) {
            int i;
            @Override public int nextInt(int bound) { return (int) (order.length == 0 ? 0 : order[(i++) % order.length]) % bound; }
        });
        return b;
    }

    @Test
    public void theMenuOffersThreeGames() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        assertTrue(f.lastPm(), f.lastPm().contains("3. Lucky 7"));
        assertTrue(f.lastPm(), f.lastPm().contains("1. Original Bingo"));
    }

    @Test
    public void luckySevenTakesSevenFreeNumbers() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "3", say());
        b.answer(2, "1", say());
        assertTrue(f.pmHas("seven numbers"));
        b.answer(2, "skip", say());
        b.answer(2, "2", say());
        b.answer(2, "2", say());
        b.answer(2, "yes", say());
        b.answer(2, "yes", say());
        // any number from 1 to 75, in any letter order
        int[] seven = {70, 3, 44, 15, 61, 22, 9};
        for (int v : seven) assertTrue("" + v, b.answer(3, "" + v, say()));
        assertTrue(f.lastPm(), f.lastPm().contains("numbers:"));
        assertTrue(f.lastPm(), f.lastPm().contains("7. 9"));
        b.answer(3, "y", say());
        for (int i = 0; i < 7; i++) b.answer(2, "" + (2 + i), say());
        b.answer(2, "y", say());
        assertTrue(f.pmHas("all players have confirmed"));
    }

    @Test
    public void luckySevenRefusesTheSameNumberTwice() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "3", say());
        b.answer(2, "1", say());
        b.answer(2, "skip", say());
        b.answer(2, "2", say());
        b.answer(2, "2", say());
        b.answer(2, "yes", say());
        b.answer(2, "yes", say());
        b.answer(3, "44", say());
        b.answer(3, "44", say());
        assertTrue(f.lastPm(), f.lastPm().contains("You already have 44"));
        b.answer(3, "45", say());
        assertTrue(f.lastPm(), f.lastPm().contains("Number 3 of 7"));
    }

    @Test
    public void aNumberOutsideItsLetterIsRefused() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        startOriginal(f, b, 2, 3);
        b.answer(2, "16", say());          // B is 1-15
        assertTrue(f.lastPm(), f.lastPm().contains("Invalid. Please enter a number from 1 to 15"));
        b.answer(2, "7", say());
        assertTrue(f.lastPm(), f.lastPm().contains("What is your I number? (16-30)"));
    }

    /** Runs the setup up to the point where both players are typing their numbers. */
    static void startOriginal(Fake f, Bingo b, int owner, int... players) {
        b.command(owner, "", true, say());
        b.answer(owner, "1", say());        // Original Bingo
        b.answer(owner, "1", say());        // English
        b.answer(owner, "skip", say());
        b.answer(owner, "2", say());        // whole server
        b.answer(owner, "" + (players.length + 1), say());
        for (int i = 0; i < players.length; i++) b.answer(owner, "yes", say());
        b.answer(owner, "yes", say());      // the recap
    }

    @Test
    public void aPlayerTypesFiveNumbersAndTheGameStarts() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        startOriginal(f, b, 2, 3);
        assertTrue(f.pmHas("2|Okay, I'm now asking every player"));
        int[][] nums = {{3, 20, 33, 47, 70}, {5, 25, 40, 55, 75}};
        int[] who = {2, 3};
        for (int p = 0; p < 2; p++) {
            for (int v : nums[p]) assertTrue(b.answer(who[p], "" + v, say()));
            b.answer(who[p], "y", say());
        }
        assertTrue(f.pmHas("all players have confirmed"));
        b.answer(2, "yes", say());
        assertTrue(f.lastPm(), f.lastPm().contains("How many seconds between each number"));
        b.answer(2, "1", say());
        assertTrue(f.chanHas("Original Bingo starts! Players: nick2, nick3"));
        assertTrue(f.chanHas("every 15 seconds"));
    }

    @Test
    public void aNumberIsNeverCalledTwice() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(7));
        startOriginal(f, b, 2, 3);
        for (int uid : new int[]{2, 3}) { for (int i = 0; i < 5; i++) b.answer(uid, "" + (1 + i * 15), say()); b.answer(uid, "y", say()); }
        b.answer(2, "yes", say());
        b.answer(2, "1", say());
        f.advance(15 * 1000L * 76);
        java.util.Set<Integer> called = new java.util.HashSet<>();
        int total = 0;
        for (String c : f.clips) {
            if (!c.matches("n\\d+")) continue;
            assertTrue("repeat call " + c, called.add(Integer.parseInt(c.substring(1))));
            total++;
        }
        assertTrue("calls " + total, total >= 70);
        assertTrue(f.chanHas("All 75 numbers have been called"));
    }

    @Test
    public void aFalseBingoCostsThreeStrikes() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        startOriginal(f, b, 2, 3);
        for (int uid : new int[]{2, 3}) { for (int i = 0; i < 5; i++) b.answer(uid, "" + (1 + i * 15), say()); b.answer(uid, "y", say()); }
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
    public void onlyTheOwnerOrAnAdminCanStopIt() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        startOriginal(f, b, 2, 3);
        Rep r = new Rep();
        b.command(3, "stop", true, r);
        assertTrue(r.last(), r.last().contains("Only the person who started"));
        f.admin = true;
        b.command(3, "stop", true, r);
        assertTrue(f.chanHas("The bingo game was stopped"));
    }

    /** Enters the five numbers of a player and confirms them. */
    static void fiveNumbers(Bingo b, int uid, int... five) {
        for (int v : five) assertTrue("" + uid + "/" + v, b.answer(uid, "" + v, say()));
        assertTrue(b.answer(uid, "y", say()));
    }

    @Test
    public void unluckyNumberUsesFiveNumbersAndPutsYouOutOnAnyOfThem() {
        Fake f = new Fake().users(2, 3, 4);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "2", say());                 // Unlucky Number
        b.answer(2, "1", say());                 // English
        f.advance(10);                           // the host's introduction, then the window opens
        assertTrue(f.chanHas("your five numbers"));
        // the first number is the B number and puts the player in
        b.answer(3, "3", say());
        assertTrue(f.pmHas("You're in Unlucky Number"));
        assertTrue(f.lastPm(), f.lastPm().contains("What is your I number? (16-30)"));
        b.answer(3, "20", say());
        b.answer(3, "33", say());
        b.answer(3, "47", say());
        b.answer(3, "70", say());
        assertTrue(f.lastPm(), f.lastPm().contains("numbers:"));
        b.answer(3, "y", say());
        b.answer(4, "5", say());
        b.answer(4, "25", say());
        b.answer(4, "40", say());
        b.answer(4, "55", say());
        b.answer(4, "75", say());
        b.answer(4, "y", say());
        b.answer(2, "go", say());                // the starter begins it
        assertTrue(f.chanHas("Unlucky Number starts! Players: nick3, nick4"));
        f.advance(20 * 1000L * 200);
        assertTrue(f.chan.toString(), f.chanHas("is out! Their number was"));
        assertTrue("the nickname, not an id: " + f.chan, f.chanHas("nick3 is out!") || f.chanHas("nick4 is out!"));
    }

    @Test
    public void unluckyNeedsTwoPlayers() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "2", say());
        b.answer(2, "1", say());
        f.advance(10);
        fiveNumbers(b, 3, 12, 22, 33, 44, 66);
        b.answer(2, "go", say());
        assertTrue(f.lastChan(), f.lastChan().contains("Not enough players"));
    }

    @Test
    public void eachModePlaysItsOwnIntro() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "2", say());                 // Unlucky Number
        b.answer(2, "1", say());                 // English
        f.advance(10);
        assertTrue(f.clips.toString(), f.clips.contains("bingo_unlucky_intro"));
        assertTrue(f.clips.toString(), f.clips.contains("bingo_unlucky_host"));
        assertTrue(f.chanHas("Unlucky Number! Send me your five numbers"));

        Fake g = new Fake().users(2, 3);
        Bingo c = new Bingo(g, new Random(1));
        c.command(2, "", true, say());
        c.answer(2, "3", say());                 // Lucky 7
        c.answer(2, "1", say());                 // English
        g.advance(10);
        assertTrue(g.clips.toString(), g.clips.contains("bingo_lucky7_intro"));
        assertTrue(g.clips.toString(), g.clips.contains("bingo_lucky7_host"));
        assertTrue(g.lastPm(), g.lastPm().contains("How do you want to start the bingo?"));
    }

    @Test
    public void tagalogAsksForTheTagalogClipFirstAndFallsBackToEnglish() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "1", say());                 // Original Bingo
        b.answer(2, "2", say());                 // Tagalog
        f.advance(10);
        assertTrue(f.clips.toString(), f.clips.contains("intro_tl"));
        assertTrue(f.clips.toString(), f.clips.contains("intro"));
        assertTrue(f.clips.toString(), f.clips.contains("host_tl"));
    }

    @Test
    public void tagalogUsesTheTagalogClipWhenItIsThere() {
        Fake f = new Fake().users(2, 3);
        f.tagalog = true;
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "1", say());
        b.answer(2, "2", say());
        f.advance(10);
        assertTrue(f.clips.toString(), f.clips.contains("intro_tl"));
        assertFalse(f.clips.toString(), f.clips.contains("intro"));
    }

    @Test
    public void aBareTwoAtTheLanguageStepIsTagalogAndNothingElse() {
        Fake f = new Fake().users(2, 3);
        f.tagalog = true;
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        assertTrue(b.answer(2, "1", say()));                       // Original Bingo
        assertFalse("the menu came back: " + f.lastPm(), f.lastPm().contains("Which game"));
        assertTrue("the language answer was not taken", b.answer(2, "2", say()));
        f.advance(10);                                             // the Tagalog introduction plays
        assertTrue("not Tagalog: " + f.clips, f.clips.contains("intro_tl"));
        assertTrue("no scope question: " + f.lastPm(), f.pmHas("How do you want to start the bingo?"));
        assertTrue(b.answer(2, "1", say()));                       // and the setup carries on
        assertTrue(f.lastPm(), f.lastPm().contains("How many players"));
    }

    @Test
    public void aNumberDuringTheIntroductionIsNotASongRequest() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "1", say());
        b.answer(2, "1", say());                                   // English, the introduction starts
        assertTrue("a bare 2 fell through to the song request", b.answer(2, "2", say()));
        assertTrue(f.lastPm(), f.lastPm().contains("introduction is playing"));
    }

    @Test
    public void aPendingSongRequestDoesNotTakeTheLanguageAnswer() {
        Fake f = new Fake().users(2, 3);
        f.tagalog = true;
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        // the person still has a half-finished multi-song request open the whole way through
        assertTrue("the mode answer was taken by the song request", b.answer(2, "1", true, say()));
        assertFalse("the menu came back: " + f.lastPm(), f.lastPm().contains("Which game"));
        assertTrue("the language answer was taken by the song request", b.answer(2, "2", true, say()));
        f.advance(10);
        assertTrue("not Tagalog: " + f.clips, f.clips.contains("intro_tl"));
        assertTrue(f.pmHas("How do you want to start the bingo?"));
    }

    @Test
    public void someoneElsesOpenQuestionKeepsItsOwnAnswer() {
        Fake f = new Fake().users(2, 3);
        Bingo b = new Bingo(f, new Random(1));
        b.command(2, "", true, say());
        b.answer(2, "1", false, say());
        // player 3 has a song request open and no bingo question: the number stays theirs
        assertFalse(b.answer(3, "2", true, say()));
        assertFalse(b.answer(3, "2", false, say()));   // and with nothing open they are not asked anything either
    }

    /** Every message after the mode was chosen, joined, so a test can look at what was posted. */
    static String postedAfter(Fake f, int pmFrom, int chanFrom) {
        StringBuilder b = new StringBuilder();
        for (int i = pmFrom; i < f.pm.size(); i++) b.append(f.pm.get(i)).append('\n');
        for (int i = chanFrom; i < f.chan.size(); i++) b.append(f.chan.get(i)).append('\n');
        return b.toString();
    }

    @Test
    public void thePostedTextNamesTheGameHeChose() {
        // Original Bingo
        Fake f1 = new Fake().users(2, 3);
        Bingo b1 = new Bingo(f1, new Random(1));
        b1.command(2, "", true, say());
        int pm = f1.pm.size(), ch = f1.chan.size();
        b1.answer(2, "1", say());
        b1.answer(2, "1", say());
        b1.answer(2, "skip", say());
        b1.answer(2, "2", say());
        b1.answer(2, "2", say());
        b1.answer(2, "yes", say());
        b1.answer(2, "yes", say());
        fiveNumbers(b1, 2, 3, 20, 33, 47, 70);
        fiveNumbers(b1, 3, 5, 25, 40, 55, 75);
        String one = postedAfter(f1, pm, ch);
        assertTrue("Original Bingo is not named: " + one, one.contains("Original Bingo"));

        // Lucky 7
        Fake f3 = new Fake().users(2, 3);
        Bingo b3 = new Bingo(f3, new Random(1));
        b3.command(2, "", true, say());
        int pm3 = f3.pm.size(), ch3 = f3.chan.size();
        b3.answer(2, "3", say());
        b3.answer(2, "1", say());
        b3.answer(2, "skip", say());
        b3.answer(2, "2", say());
        b3.answer(2, "2", say());
        b3.answer(2, "yes", say());
        b3.answer(2, "yes", say());
        fiveNumbers(b3, 2, 1, 16, 31, 46, 61, 70, 8);
        fiveNumbers(b3, 3, 2, 17, 32, 47, 62, 71, 9);
        String three = postedAfter(f3, pm3, ch3);
        assertTrue("Lucky 7 is not named: " + three, three.contains("Lucky 7"));
        assertFalse("Lucky 7 was described as Original Bingo: " + three, three.contains("one for each letter"));
        assertFalse(three.contains("Original Bingo"));

        // Unlucky Number
        Fake f2 = new Fake().users(2, 3);
        Bingo b2 = new Bingo(f2, new Random(1));
        b2.command(2, "", true, say());
        int pm2 = f2.pm.size(), ch2 = f2.chan.size();
        b2.answer(2, "2", say());
        b2.answer(2, "1", say());
        f2.advance(10);
        fiveNumbers(b2, 3, 3, 20, 33, 47, 70);
        fiveNumbers(b2, 4, 5, 25, 40, 55, 75);
        String two = postedAfter(f2, pm2, ch2);
        assertTrue("Unlucky Number is not named: " + two, two.contains("Unlucky Number"));
        assertFalse(two.contains("Original Bingo"));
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
