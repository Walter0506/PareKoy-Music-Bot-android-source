package com.parekoy.bot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 2.18: the Bingo game, ported from the PC bot (yt_streamer.pyw 3.78).
 *
 * Original Bingo follows the PC version line for line: no cards are dealt, every player types
 * their own five numbers (one per letter), a number is never called twice, a win is all five of
 * a player's numbers having been called, and a false bingo costs two warnings and then a kick
 * from the server until the game ends. Unlucky Number is new: the same caller, but every player
 * picks one number before the game and is named in the channel and put out when it is called.
 *
 * Everything runs on the bot's own thread: the caller and every wait are timers handed back
 * through Host.after, so nothing here needs a lock. Only the audio decode goes to Host.bg.
 */
public final class Bingo {

    static final String[] LETTERS = {"B", "I", "N", "G", "O"};
    static final int[][] RANGES = {{1, 15}, {16, 30}, {31, 45}, {46, 60}, {61, 75}};
    static final int[] DELAYS = {15, 20, 30};

    static final long MODE_MS = 60_000L;      // the mode menu closes itself after this
    static final long COLLECT_MS = 60_000L;   // the Unlucky Number window
    static final long COLLECT_QUIET_MS = 15_000L; // starts this long after the last entry, 2+ in
    static final long ANNOUNCE_MS = 60_000L;  // the winner's answer to "announce it?"
    static final long LATE_MS = 300_000L;     // a declined winner can still announce for 5 minutes
    static final long NP_WARN_MS = 5_000L;    // the same non-player is not warned twice in 5 s

    /** What the game needs from the bot it runs in. */
    public interface Host {
        void pm(int uid, String text);
        void channel(String text);
        void broadcast(String text);
        String nick(int uid);
        boolean online(int uid);
        boolean inChannel(int uid);
        int[] serverUsers();
        int myUid();
        boolean admin(int uid);
        void kick(int uid);
        void say(short[] pcm);
        boolean voiceBusy();
        void log(String line);
        /** A bingo clip as PCM, or null when this device has none (blocking: called from Host.bg). */
        short[] clip(String name);
        void after(long ms, Runnable r);
        void bg(Runnable r);
        /** The background music: on starts it looping, off fades it out. */
        void music(boolean on, boolean duck);
    }

    /** A line the bot says back where the request came from. */
    public interface Say { void say(String s); }

    // ---------------------------------------------------------------- the lines (from bingo_lines.txt)
    static final String L_START_PROMPT = "\uD83C\uDFB1 BINGO! Toto, your host, will introduce the game first. "
            + "Reply 'skip' to skip the introduction, or 0 to cancel.";
    static final String L_INTRO_SKIPPED = "Okay, skipping the introduction.";
    static final String L_NO_AUDIO = "\u26A0\uFE0F No bingo audio files were found, so numbers will be announced as text in the channel.";
    static final String L_SCOPE = "\uD83C\uDFB1 How do you want to start the bingo?\n1. Channel only\n2. Whole server\n(Reply 0 to cancel.)";
    static final String L_SCOPE_INVALID = "Please reply 1 for channel only or 2 for the whole server, or 0 to cancel.";
    static final String L_CHANNEL_COUNT = "Okay, channel only. How many players do you want to join, including you? (Reply 0 to cancel.)";
    static final String L_SERVER_COUNT = "Okay, the whole server. How many players do you want to join, including you? (Reply 0 to cancel.)";
    static final String L_COUNT_INVALID = "Please type a number (at least 2, counting yourself), or 0 to cancel.";
    static final String L_NO_OTHERS_CHANNEL = "There are no other players in this channel right now. Bingo cancelled.";
    static final String L_NO_OTHERS_SERVER = "There are no other players on the server right now. Bingo cancelled.";
    static final String L_CONFIRM_INVALID = "Reply 1 to confirm or 2 to decline.";
    static final String L_YN_INVALID = "Please reply yes or no, or 0 to cancel.";
    static final String L_ASK_DELAY = "How many seconds between each number? Reply 1 for 15 seconds, 2 for 20 seconds, 3 for 30 seconds.";
    static final String L_DELAY_INVALID = "Reply 1 for 15 seconds, 2 for 20 seconds, 3 for 30 seconds.";
    static final String L_CONFIRM_HELP = "Y to confirm your combination, type no to enter your numbers again.";
    static final String L_LEFT_SELF = "You left the bingo game.";
    static final String L_ALL_CONFIRMED = "Okay, all players have confirmed their Bingo numbers. Shall we start? yes or no.";
    static final String L_STOPPED_FEW = "\uD83C\uDFB1 The bingo game was stopped because there are not enough players left.";
    static final String L_ENDED_FEW = "\uD83C\uDFB1 The bingo game ended because there are not enough players left.";
    static final String L_STOPPED = "\uD83C\uDFB1 The bingo game was stopped.";
    static final String L_NO_GAME = "No bingo game is running.";
    static final String L_NOT_OWNER = "Only the person who started the bingo game or an admin can stop it.";
    static final String L_BUSY = "Someone else is setting up a bingo game right now. Please wait.";
    static final String L_CANCELLED = "Bingo cancelled.";
    static final String L_ALL_CALLED = "\uD83C\uDFB1 All 75 numbers have been called. Game over!";
    static final String L_CMD_BLOCKED = "\u26D4 You can't do that right now because the bingo game is still ongoing. "
            + "Please wait until the game is over. (Only bingo commands work during the game.)";
    static final String L_NOT_A_PLAYER = "\u26A0\uFE0F Warning: you are not part of this bingo game, so why are you typing 'bingo'? "
            + "Only the players in the game can call bingo. Please wait until the game is over.";
    static final String L_LUCKY7 = "\uD83C\uDFB1 Lucky 7: seven numbers of your own, any from 1 to 75, no letter ranges. "
            + "The first player with all seven called wins.";

    static final String L_UNLUCKY_INTRO = "\uD83C\uDFB1 Welcome to Unlucky Number!";
    static final String L_UNLUCKY_HOST = "\uD83C\uDFB1 Here is how it works. Every player picks five numbers, one for each "
            + "letter. When a number is called and it is one of yours, you are out. The last player left wins.";
    static final String L_LUCKY7_INTRO = "\uD83C\uDFB1 Welcome to Lucky Seven!";
    static final String L_LUCKY7_HOST = "\uD83C\uDFB1 Here is how it works. Every player picks seven numbers, any seven "
            + "from one to seventy five, and there are no letters. The first player to have all seven of their numbers "
            + "called wins.";

    static final String L_MODE_MENU = "\uD83C\uDFB1 BINGO! Which game do you want to play?\n"
            + "1. Original Bingo (five numbers, one for each letter)\n"
            + "2. Unlucky Number (one number each, and it puts you out)\n"
            + "3. Lucky 7 (seven numbers, any from 1 to 75)\n"
            + "Reply 1, 2 or 3, or 0 to cancel.";

    // ---------------------------------------------------------------- state
    private static final class Setup {
        final int owner;
        final boolean toChannel;
        String step = "MODE";
        String mode = "";
        String scope = "server";
        int need = 2;
        final List<Integer> chosen = new ArrayList<>();
        final Map<Integer, Integer> picks = new LinkedHashMap<>();
        List<Integer> queue = new ArrayList<>();
        int idx;
        long deadline;
        long gen;
        Setup(int owner, boolean toChannel) { this.owner = owner; this.toChannel = toChannel; }
    }

    private static final class Entry {
        int step;              // which number is being asked for; count = confirm
        final int[] nums;
        Entry(int count) { nums = new int[count]; }
    }

    private static final class P {
        final int uid;
        final String name;
        int[] nums;            // Original Bingo: the player's five numbers
        Integer pick;          // Unlucky Number: the one number they chose
        boolean out;
        P(int uid, String name) { this.uid = uid; this.name = name; }
    }

    private static final class Game {
        final int starter;
        final boolean unlucky;
        final long gen;
        /** How many numbers each player has (5 in Original Bingo, 7 in Lucky 7, 1 in Unlucky Number). */
        final int count;
        /** True when a number has to sit inside its letter's range (Original Bingo only). */
        final boolean letters;
        final LinkedHashMap<Integer, P> players = new LinkedHashMap<>();
        final List<Integer> called = new ArrayList<>();
        final Set<Integer> calledSet = new HashSet<>();
        final Map<Integer, Integer> strikes = new HashMap<>();
        final Set<String> banned = new HashSet<>();
        final Set<Integer> closeSeen = new HashSet<>();
        int delay = 20;
        boolean active, started;
        int winner = -1;
        int closeN, closeLast = -99;
        String lastShake, lastClose;
        Game(int starter, boolean unlucky, long gen) { this(starter, unlucky, gen, 5, true); }
        Game(int starter, boolean unlucky, long gen, int count, boolean letters) {
            this.starter = starter; this.unlucky = unlucky; this.gen = gen; this.count = count; this.letters = letters;
        }
        P player(int uid) { return players.get(uid); }
        int left() { int n = 0; for (P p : players.values()) if (!p.out) n++; return n; }
    }

    private static final class Pending {
        final int uid; final String name; final String labels; final Game game;
        Pending(int uid, String name, String labels, Game game) { this.uid = uid; this.name = name; this.labels = labels; this.game = game; }
    }

    private static final class Late {
        final int uid; final String name; final String labels; final long until;
        Late(int uid, String name, String labels, long until) { this.uid = uid; this.name = name; this.labels = labels; this.until = until; }
    }

    private final Host host;
    private final Random random;
    private Setup setup;
    private final Map<Integer, Entry> entries = new HashMap<>();
    private Game game;
    private Pending pending;
    private Late late;
    private final Map<Integer, Long> npWarned = new HashMap<>();
    private long gen;
    /** The last Unlucky Number collection: when it closes, and when it starts on its own. */
    private long collectDeadline, collectQuiet;
    /** "en" or "tl": which set of voice clips the game speaks with. */
    private String lang = "en";

    static final String L_LANG = "\uD83C\uDFB1 Which language for the numbers?\n1. English\n2. Tagalog\n(Reply 0 to cancel.)";

    public Bingo(Host host) { this(host, new Random()); }
    public Bingo(Host host, Random random) { this.host = host; this.random = random; }

    // ---------------------------------------------------------------- small helpers
    public static String letter(int n) { return LETTERS[(n - 1) / 15]; }
    public static String label(int n) { return letter(n) + "-" + n; }

    /** 2.18.8: the name of the game, from the game itself - never a default. */
    static String modeName(boolean unlucky, boolean letters) {
        return unlucky ? "Unlucky Number" : (letters ? "Original Bingo" : "Lucky 7");
    }

    /** How the numbers are picked, in the game's own words. */
    static String numbersRule(int count, boolean letters) {
        if (letters && count == 5) return "one for each letter";
        return count + " numbers, any from 1 to " + 75;
    }

    private String gameName(Game g) { return g == null ? "Bingo" : modeName(g.unlucky, g.letters); }

    static String numbersText(int[] nums) { return numbersText(nums, true); }

    static String numbersText(int[] nums, boolean letters) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < nums.length; i++) {
            if (i > 0) b.append('\n');
            if (letters && i < LETTERS.length) b.append(LETTERS[i]).append(": ").append(nums[i]);
            else b.append(i + 1).append(". ").append(nums[i]);
        }
        return b.toString();
    }

    private static boolean isYes(String s) { return s.equals("y") || s.equals("yes") || s.equals("1"); }
    private static boolean isNo(String s) { return s.equals("n") || s.equals("no") || s.equals("2"); }
    private static boolean isCancel(String s) { return s.equals("0") || s.equals("cancel"); }

    private void say(String text) { host.channel(text); }

    private void sayOwner(String text) {
        if (setup == null) return;
        if (setup.toChannel) host.channel(text); else host.pm(setup.owner, text);
    }

    private static Integer number(String s) {
        if (s.isEmpty() || s.length() > 3) return null;
        for (int i = 0; i < s.length(); i++) if (!Character.isDigit(s.charAt(i))) return null;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return null; }
    }

    private String nickOf(int uid) { String n = host.nick(uid); return n == null || n.trim().isEmpty() ? ("User " + uid) : n.trim(); }

    // ---------------------------------------------------------------- the command
    /** "bingo", "bingo stop": returns true when it was handled (it always is). */
    public boolean command(int uid, String arg, boolean priv, Say reply) {
        String a = arg == null ? "" : arg.trim().toLowerCase(Locale.ROOT);
        if (a.isEmpty() && late != null && late.uid == uid && System.currentTimeMillis() <= late.until) {
            announceLate();
            return true;
        }
        if (a.equals("stop") || a.equals("cancel") || a.equals("end")) { stopCmd(uid, reply); return true; }
        if (a.equals("help") || a.equals("?")) { reply.say(helpText()); return true; }
        if (game != null) {
            if (game.unlucky) return true;            // Unlucky Number has no bingo to call
            if (game.player(uid) != null && !game.player(uid).out) { claim(uid); return true; }
            warnNonPlayer(uid);
            return true;
        }
        if (setup != null && setup.owner != uid) { reply.say(L_BUSY); return true; }
        if (setup != null) {                     // their own setup: show the question again
            askCurrent();
            return true;
        }
        startSetup(uid, !priv);
        return true;
    }

    public String helpText() {
        return "\uD83C\uDFB1 Bingo\n"
                + "bingo - start a game: 1 Original Bingo, 2 Unlucky Number, 3 Lucky 7\n"
                + "bingo stop - stop the game (the person who started it, or an admin)\n"
                + "During a game, type bingo when all five of your numbers have been called.";
    }

    private void startSetup(int uid, boolean toChannel) {
        setup = new Setup(uid, toChannel);
        setup.gen = ++gen;
        setup.deadline = System.currentTimeMillis() + MODE_MS;
        sayOwner(L_MODE_MENU);
        long g = setup.gen;
        host.after(MODE_MS, () -> { if (setup != null && setup.gen == g) { setup = null; host.pm(uid, L_CANCELLED); } });
    }

    /** The question this setup is waiting on, sent again. */
    private void askCurrent() {
        if (setup == null) return;
        switch (setup.step) {
            case "MODE": sayOwner(L_MODE_MENU); break;
            case "LANG": sayOwner(L_LANG); break;
            case "ASK_SCOPE": sayOwner(L_SCOPE); break;
            case "ASK_COUNT": sayOwner(setup.scope.equals("channel") ? L_CHANNEL_COUNT : L_SERVER_COUNT); break;
            case "ASK_DELAY": sayOwner(L_ASK_DELAY); break;
            default: sayOwner("\uD83C\uDFB1 Reply 0 to cancel, or answer the last question.");
        }
    }

    /** The starter's answers to the setup questions. Returns true when the message was its answer. */
    private boolean setupAnswer(int uid, String text, Say reply) {
        if (setup == null || setup.owner != uid) return false;
        String low = text.trim().toLowerCase(Locale.ROOT);
        if (setup.step.equals("INTRO")) {
            if (low.equals("skip")) { skipIntro(); return true; }
            return false;
        }
        if (isCancel(low)) { cancelSetup(L_CANCELLED, reply); return true; }
        switch (setup.step) {
            case "MODE": {
                Integer n = number(low);
                if (n == null || n < 1 || n > 3) { sayOwner(L_MODE_MENU); return true; }
                setup.mode = n == 1 ? "original" : (n == 2 ? "unlucky" : "lucky7");
                setup.step = "LANG";
                sayOwner(L_LANG);
                return true;
            }
            case "LANG": {
                Integer n = number(low);
                if (n == null || (n != 1 && n != 2)) { sayOwner(L_LANG); return true; }
                lang = n == 1 ? "en" : "tl";
                startIntro();
                return true;
            }
            case "ASK_SCOPE": {
                Integer n = number(low);
                if (n == null || (n != 1 && n != 2)) { sayOwner(L_SCOPE_INVALID); return true; }
                setup.scope = n == 1 ? "channel" : "server";
                setup.step = "ASK_COUNT";
                sayOwner(setup.scope.equals("channel") ? L_CHANNEL_COUNT : L_SERVER_COUNT);
                return true;
            }
            case "ASK_COUNT": {
                Integer n = number(low);
                if (n == null || n < 2) { sayOwner(L_COUNT_INVALID); return true; }
                setup.need = n - 1;
                startPicking();
                return true;
            }
            case "PICK": {
                if (isYes(low)) { pickNext(true); return true; }
                if (isNo(low)) { pickNext(false); return true; }
                sayOwner(L_YN_INVALID);
                return true;
            }
            case "CONFIRM_LIST": {
                if (isYes(low)) { deal(); return true; }
                if (isNo(low)) { setup.step = "ASK_COUNT"; sayOwner(L_PICK_AGAIN + " " + (setup.scope.equals("channel") ? L_CHANNEL_COUNT : L_SERVER_COUNT)); return true; }
                sayOwner(L_YN_INVALID);
                return true;
            }
            case "CONFIRM_START": {
                if (isYes(low)) { setup.step = "ASK_DELAY"; sayOwner(L_ASK_DELAY); return true; }
                if (isNo(low)) { cancelSetup(L_CANCELLED, reply); return true; }
                sayOwner(L_YN_INVALID);
                return true;
            }
            case "ASK_DELAY": {
                Integer n = number(low);
                if (n == null || n < 1 || n > 3) { sayOwner(L_DELAY_INVALID); return true; }
                startGame(DELAYS[n - 1]);
                return true;
            }
            default:
                return false;
        }
    }

    static final String L_PICK_AGAIN = "Okay, let's pick again.";

    private void skipIntro() {
        if (setup == null) return;
        host.music(false, false);
        if ("unlucky".equals(setup.mode)) { sayOwner(L_INTRO_SKIPPED); startCollect(); return; }
        setup.step = "ASK_SCOPE";
        sayOwner(L_INTRO_SKIPPED + "\n" + L_SCOPE);
    }

    /** What comes after the host has introduced the game: the setup, or the Unlucky Number window. */
    private void afterIntro() {
        if (setup == null) return;
        if ("unlucky".equals(setup.mode)) { startCollect(); return; }
        setup.step = "ASK_SCOPE";
        sayOwner(L_SCOPE);
    }

    /** The host introduces the game, then the scope question. */
    private void startIntro() {
        if (setup == null) return;
        setup.step = "INTRO";
        final long g = setup.gen;
        sayOwner(L_START_PROMPT);
        host.music(true, false);
        String welcome, welcomeText, hostClip, hostText;
        if ("unlucky".equals(setup.mode)) {
            welcome = "bingo_unlucky_intro"; welcomeText = L_UNLUCKY_INTRO;
            hostClip = "bingo_unlucky_host"; hostText = L_UNLUCKY_HOST;
        } else if ("lucky7".equals(setup.mode)) {
            welcome = "bingo_lucky7_intro"; welcomeText = L_LUCKY7_INTRO;
            hostClip = "bingo_lucky7_host"; hostText = L_LUCKY7_HOST;
        } else {
            welcome = "intro"; welcomeText = null;
            hostClip = "host"; hostText = null;
        }
        playClip(welcome, () -> {
            if (setup == null || setup.gen != g || !setup.step.equals("INTRO")) return;
            playClip(hostClip, () -> {
                if (setup == null || setup.gen != g || !setup.step.equals("INTRO")) return;
                afterIntro();
            }, hostText == null ? null : () -> sayOwner(hostText));
        }, welcomeText == null ? null : () -> sayOwner(welcomeText));
    }

    private void cancelSetup(String why, Say reply) {
        host.music(false, false);
        setup = null;
        entries.clear();
        gen++;
        if (reply != null) reply.say(why); else say(why);
    }

    // ---------------------------------------------------------------- who plays
    private List<Integer> candidates(int owner, String scope) {
        List<Integer> out = new ArrayList<>();
        int[] users = host.serverUsers();
        int me = host.myUid();
        for (int uid : users) {
            if (uid <= 0 || uid == me || uid == owner) continue;
            if (scope.equals("channel") && !host.inChannel(uid)) continue;
            if (!out.contains(uid)) out.add(uid);
        }
        out.sort((a, b) -> nickOf(a).compareToIgnoreCase(nickOf(b)));
        return out;
    }

    private void startPicking() {
        if (setup == null) return;
        List<Integer> others = candidates(setup.owner, setup.scope);
        if (others.isEmpty()) { cancelSetup(setup.scope.equals("channel") ? L_NO_OTHERS_CHANNEL : L_NO_OTHERS_SERVER, null); return; }
        if (others.size() <= setup.need) {
            setup.chosen.clear();
            setup.chosen.addAll(others);
            recap("Only " + others.size() + " other player(s) are here now, so I'm including all of them.");
            return;
        }
        setup.queue = others;
        setup.idx = 0;
        setup.chosen.clear();
        setup.step = "PICK";
        sayOwner("There are " + others.size() + " possible players. I'll ask you about each one until you've picked " + setup.need + ".");
        askNext();
    }

    private void askNext() {
        if (setup == null) return;
        while (setup.idx < setup.queue.size()) {
            int uid = setup.queue.get(setup.idx);
            if (host.online(uid)) {
                sayOwner("Do you want to include " + nickOf(uid) + " in this bingo? (picked "
                        + setup.chosen.size() + " of " + setup.need + " so far) Reply yes or no, or 0 to cancel.");
                return;
            }
            setup.idx++;
        }
        shortPick();
    }

    private void pickNext(boolean include) {
        if (setup == null) return;
        int uid = setup.queue.get(setup.idx);
        setup.idx++;
        if (include && !setup.chosen.contains(uid)) setup.chosen.add(uid);
        if (setup.chosen.size() >= setup.need) { recap(""); return; }
        askNext();
    }

    private void shortPick() {
        if (setup == null) return;
        int k = setup.chosen.size();
        if (k == 0) { cancelSetup("You didn't include anyone, so there is no one to play with. Bingo cancelled.", null); return; }
        setup.step = "SHORT_PICK";
        sayOwner("You only picked " + k + " of the " + setup.need + " players you wanted. Reply 1 to start with the "
                + (k + 1) + " players you have (including you), or 2 to pick again, or 0 to cancel.");
    }

    private void recap(String prefix) {
        if (setup == null) return;
        setup.step = "CONFIRM_LIST";
        StringBuilder b = new StringBuilder(prefix.isEmpty() ? "" : prefix + " ");
        b.append("Players: ").append(nickOf(setup.owner));
        for (int uid : setup.chosen) b.append(", ").append(nickOf(uid));
        b.append("\nAre these the players you want to include? yes or no.");
        sayOwner(b.toString());
    }

    // ---------------------------------------------------------------- numbers in
    /** No numbers are generated: every player types their own B, I, N, G and O numbers. */
    private void deal() {
        if (setup == null) return;
        setup.step = "ENTRY";
        String starterName = nickOf(setup.owner);
        boolean lucky = "lucky7".equals(setup.mode);
        game = new Game(setup.owner, false, ++gen, lucky ? 7 : 5, !lucky);
        game.players.put(setup.owner, new P(setup.owner, starterName));
        for (int uid : setup.chosen) game.players.put(uid, new P(uid, nickOf(uid)));
        entries.clear();
        for (int uid : game.players.keySet()) entries.put(uid, new Entry(game.count));
        sayOwner("Okay, I'm now asking every player to enter their own " + gameName(game)
                + " numbers by private message. I'll tell you when everyone has confirmed.");
        for (int uid : new ArrayList<>(game.players.keySet())) {
            host.pm(uid, "\uD83C\uDFB1 " + starterName + " started a game of " + gameName(game)
                    + "! You choose your own numbers: " + numbersRule(game.count, game.letters)
                    + ". Please reply to me here by private message. Type 'cancel' to leave the game.");
            prompt(uid, 0, "");
        }
    }

    private void prompt(int uid, int idx, String prefix) {
        Game g = game;
        boolean letters = g == null || g.letters;
        int lo = letters ? RANGES[idx][0] : 1, hi = letters ? RANGES[idx][1] : 75;
        if (letters) host.pm(uid, prefix + "What is your " + LETTERS[idx] + " number? (" + lo + "-" + hi + ")");
        else host.pm(uid, prefix + "Number " + (idx + 1) + " of " + (g == null ? 7 : g.count) + ": what is your number? (" + lo + "-" + hi + ")");
    }

    /** A player's next number, confirm, redo or leaving. Returns true when it was consumed. */
    private boolean entryAnswer(int uid, String text, Say reply) {
        Entry e = entries.get(uid);
        if (e == null || game == null) return false;
        P p = game.player(uid);
        if (p == null) { entries.remove(uid); return false; }
        String low = text.trim().toLowerCase(Locale.ROOT);
        if (low.equals("cancel") || low.equals("0")) {
            if (uid == game.starter) {
                cancelGame();
                host.pm(uid, L_CANCELLED);
                say(L_STOPPED);
            } else {
                game.players.remove(uid);
                entries.remove(uid);
                host.pm(uid, L_LEFT_SELF);
                checkReady(p.name + " left the game.");
            }
            return true;
        }
        if (e.step == game.count) {
            if (isYes(low)) {
                p.nums = e.nums.clone();
                entries.remove(uid);
                host.pm(uid, "\u2705 Your numbers are saved:\n" + numbersText(p.nums, game.letters) + "\nPlease wait for the other players.");
                if (game.unlucky) unluckySaved(); else checkReady(null);
            } else if (isNo(low)) {
                e.step = 0;
                java.util.Arrays.fill(e.nums, 0);
                prompt(uid, 0, "Okay, let's start over. ");
            } else {
                host.pm(uid, L_CONFIRM_HELP);
            }
            return true;
        }
        Integer n = number(low);
        boolean letters = game.letters;
        int lo = letters ? RANGES[e.step][0] : 1, hi = letters ? RANGES[e.step][1] : 75;
        if (n == null || n < lo || n > hi) {
            prompt(uid, e.step, "\u274C Invalid. Please enter a number from " + lo + " to " + hi + ". ");
            return true;
        }
        if (!letters) {                      // Lucky 7: any number from 1 to 75, but not twice
            for (int i = 0; i < e.step; i++) {
                if (e.nums[i] == n) {
                    prompt(uid, e.step, "\u274C You already have " + n + ". Please enter a number you don't have yet. ");
                    return true;
                }
            }
        }
        e.nums[e.step] = n;
        e.step++;
        if (e.step == game.count) {
            host.pm(uid, (game.unlucky ? "Your numbers:" : "Your " + gameName(game) + " numbers:") + "\n" + numbersText(e.nums, letters)
                    + "\nIs this correct? Y to confirm, type no to enter your numbers again.");
        } else {
            prompt(uid, e.step, "");
        }
        return true;
    }

    /** Progress to the starter, and the start question once everyone has confirmed. */
    private void checkReady(String note) {
        if (game == null || game.started || setup == null || !setup.step.equals("ENTRY")) return;
        int total = game.players.size();
        if (total < 2) { cancelGame(); say(L_STOPPED_FEW); return; }
        int pendingCount = 0;
        for (int uid : game.players.keySet()) if (entries.containsKey(uid)) pendingCount++;
        if (pendingCount == 0) {
            setup.step = "CONFIRM_START";
            host.pm(setup.owner, L_ALL_CONFIRMED);
            return;
        }
        host.pm(setup.owner, (note == null || note.isEmpty() ? "" : note + " ")
                + "\uD83C\uDFB1 " + (total - pendingCount) + "/" + total + " players have confirmed their numbers.");
    }

    // ---------------------------------------------------------------- the round
    private void startGame(int delay) {
        Game g = game;
        if (g == null) return;
        g.delay = delay;
        g.started = true;
        g.active = true;
        setup = null;
        StringBuilder names = new StringBuilder();
        for (P p : g.players.values()) { if (names.length() > 0) names.append(", "); names.append(p.name); }
        String howMany = g.letters ? "all five of your B-I-N-G-O numbers" : "all " + g.count + " of your numbers";
        say("\uD83C\uDFB1 " + gameName(g) + " starts! Players: " + names + ". A number will be called every " + delay
                + " seconds. Say 'bingo' when " + howMany + " have been called.");
        playClip("start", () -> host.after(1500, () -> callNext(g)));
    }

    private void callNext(Game g) {
        if (g == null || game != g || !g.active) return;
        List<Integer> remaining = new ArrayList<>();
        for (int n = 1; n <= 75; n++) if (!g.calledSet.contains(n)) remaining.add(n);
        if (remaining.isEmpty()) {
            g.active = false;
            say(L_ALL_CALLED);
            endGame(g);
            return;
        }
        int n = remaining.get(random.nextInt(remaining.size()));
        g.called.add(n);
        g.calledSet.add(n);
        int k = g.called.size();
        String label = label(n);
        String shake = pickShake(g);
        Runnable hits = () -> { hits(g, n, k, label); waitDelay(g); };
        if (shake != null) playClip(shake, () -> numberAudio(g, n, k, label, hits));
        else numberAudio(g, n, k, label, hits);
    }

    private void numberAudio(Game g, int n, int k, String label, Runnable then) {
        playClip("n" + n, then, () -> say("\uD83C\uDFB1 Number " + k + ": " + label));
    }

    private String pickShake(Game g) {
        String[] shakes = {"shake", "shake_2", "shake_3"};
        List<String> pool = new ArrayList<>();
        for (String s : shakes) if (!s.equals(g.lastShake)) pool.add(s);
        String pick = pool.get(random.nextInt(pool.size()));
        g.lastShake = pick;
        return pick;
    }

    /** The private progress notes, and the host's "someone is close" line. */
    private void hits(Game g, int n, int k, String label) {
        if (game != g) return;
        List<Integer> newlyClose = new ArrayList<>();
        for (P p : new ArrayList<>(g.players.values())) {
            if (p.out) continue;
            if (g.unlucky) {
                if (p.nums == null) continue;
                boolean mine = false;
                for (int v : p.nums) if (v == n) { mine = true; break; }
                if (mine) {
                    p.out = true;
                    say("\uD83C\uDFB1 " + p.name + " is out! Their number was " + label + ".");
                    host.pm(p.uid, "\uD83C\uDFB1 Your number was " + label + ". You are out of the game. Thanks for playing!");
                }
                continue;
            }
            if (p.nums == null) continue;
            boolean mine = false;
            for (int v : p.nums) if (v == n) { mine = true; break; }
            if (!mine) continue;
            int have = 0;
            for (int v : p.nums) if (g.calledSet.contains(v)) have++;
            int left = p.nums.length - have;
            if (left == 1 && !g.closeSeen.contains(p.uid)) { g.closeSeen.add(p.uid); newlyClose.add(p.uid); }
            if (left > 0) {
                host.pm(p.uid, "\uD83C\uDFAF " + label + " is one of your numbers! You now have " + have + " of "
                        + p.nums.length + ". " + left + " more to go.");
            } else {
                host.pm(p.uid, "\uD83C\uDFAF " + label + " is one of your numbers! You now have all " + p.nums.length
                        + " \u2014 type 'bingo' now!");
            }
        }
        if (g.unlucky) {
            if (g.left() <= 1) { finishUnlucky(g); return; }
        }
        if (!newlyClose.isEmpty() && g.active && g.closeN < 3 && k - g.closeLast >= 3) {
            String[] closes = {"close"};
            List<String> pool = new ArrayList<>();
            for (String c : closes) if (!c.equals(g.lastClose)) pool.add(c);
            String pick = pool.get(random.nextInt(pool.size()));
            g.lastClose = pick;
            g.closeN++;
            g.closeLast = k;
            playClip(pick, null);
        }
    }

    private void waitDelay(Game g) {
        if (game != g || !g.active) return;
        host.after(g.delay * 1000L, () -> callNext(g));
    }

    // ---------------------------------------------------------------- calling bingo
    private void claim(int uid) {
        Game g = game;
        if (g == null || !g.active) return;
        P p = g.player(uid);
        if (p == null || p.nums == null) return;
        boolean win = true;
        for (int v : p.nums) if (!g.calledSet.contains(v)) { win = false; break; }
        if (!win) { falseCall(g, uid, p); return; }
        g.active = false;
        g.winner = uid;
        StringBuilder labels = new StringBuilder();
        for (int v : p.nums) { if (labels.length() > 0) labels.append(", "); labels.append(label(v)); }
        pending = new Pending(uid, p.name, labels.toString(), g);
        host.pm(uid, "\uD83C\uDF89 Hey, you're BINGO now! Your numbers are verified correct: " + labels
                + "\nDo you want to announce it in the channel? Reply 1 or Y to announce, or type no to cancel.");
        Pending pa = pending;
        host.after(ANNOUNCE_MS, () -> { if (pending == pa) finishAnnounce(pa, false, true); });
    }

    private void falseCall(Game g, int uid, P p) {
        int count = g.strikes.getOrDefault(uid, 0) + 1;
        g.strikes.put(uid, count);
        StringBuilder have = new StringBuilder();
        StringBuilder missing = new StringBuilder();
        for (int v : p.nums) {
            if (g.calledSet.contains(v)) { if (have.length() > 0) have.append(", "); have.append(label(v)); }
            else { if (missing.length() > 0) missing.append(", "); missing.append(label(v)); }
        }
        String status = "Numbers called so far: " + g.called.size() + ".\nYour numbers already called: "
                + (have.length() == 0 ? "none" : have) + ".\nYour numbers still NOT called: " + missing + ".";
        if (count == 1) {
            host.pm(uid, "\u26A0\uFE0F First warning: you said bingo but you are not bingo yet. "
                    + "Only say 'bingo' when all five of your numbers have been called.\n" + status);
        } else if (count == 2) {
            host.pm(uid, "\u26A0\uFE0F Second warning: you said bingo again but you are still not bingo. "
                    + "One more false bingo and you will be kicked from the server and can't come back until this "
                    + "bingo game is over.\n" + status);
        } else {
            host.pm(uid, "\u26D4 Third false bingo. You are being kicked from the server, and you can't come back "
                    + "until this bingo game is over.");
            g.banned.add(identity(uid));
            g.players.remove(uid);
            String name = p.name;
            host.after(500, () -> {
                host.kick(uid);
                host.log("Bingo: kicked " + name + " (ID " + uid + ") \u2014 3 false bingo calls. Blocked until the game ends.");
                say("\uD83D\uDEAB " + name + " was kicked from the server for calling a false bingo 3 times. "
                        + "They can't come back until this bingo game is over.");
                if (game == g && g.players.size() < 2) {
                    cancelGame();
                    say(L_ENDED_FEW);
                }
            });
        }
    }

    /** A person who was kicked for false bingo and comes back while the game runs. */
    public boolean checkBanOnLogin(int uid) {
        Game g = game;
        if (g == null || g.banned.isEmpty()) return false;
        if (!g.banned.contains(identity(uid))) return false;
        host.pm(uid, "\u26D4 You were kicked for false bingo calls. You can come back when the bingo game is over.");
        host.after(300, () -> host.kick(uid));
        host.log("Bingo: re-kicked " + identity(uid) + " \u2014 still blocked until the bingo game ends.");
        return true;
    }

    private String identity(int uid) {
        String nick = host.nick(uid);
        return nick == null ? ("uid:" + uid) : nick.toLowerCase(Locale.ROOT);
    }

    private void finishAnnounce(Pending pa, boolean announce, boolean timedOut) {
        if (pending != pa) return;
        pending = null;
        if (announce) {
            announceWin(pa.name, pa.labels);
            playClip("win", () -> endGame(pa.game));
            return;
        }
        late = new Late(pa.uid, pa.name, pa.labels, System.currentTimeMillis() + LATE_MS);
        host.broadcast("BINGO! Someone got bingo in the bingo game!");
        host.pm(pa.uid, (timedOut ? "\u23F0 Time's up, so I didn't announce it. "
                : "Too bad, you're already bingo and you didn't want to announce it. ")
                + "Your numbers have been reset. If you change your mind and want to announce that you're bingo, "
                + "just type 'bingo' within 5 minutes.");
        endGame(pa.game);
    }

    private void announceWin(String name, String labels) {
        say("\uD83C\uDF89 " + name + " says BINGO! Winning numbers: " + labels + " \u2014 all called \u2714 (verified correct).");
        host.broadcast("BINGO! " + name + " got bingo in the bingo game!");
    }

    private void announceLate() {
        Late l = late;
        if (l == null) return;
        late = null;
        announceWin(l.name, l.labels);
        host.pm(l.uid, "\u2705 Done! I announced your bingo.");
        playClip("win", null);
    }

    // ---------------------------------------------------------------- Unlucky Number
    static final String L_COLLECT = "\uD83C\uDFB1 Unlucky Number! Send me your five numbers, one for each letter: "
            + "B 1-15, I 16-30, N 31-45, G 46-60, O 61-75. Type your first number here or in a private message in the "
            + "next 60 seconds. When any one of your five numbers is called, you're out. The last player left wins.\n"
            + "The person who started the game can type 'go' to begin early. Type 0 to cancel.";

    private void startCollect() {
        if (setup == null) return;
        setup.step = "COLLECT";
        game = new Game(setup.owner, true, ++gen, 5, true);   // five numbers, letter ranges apply
        entries.clear();
        collectDeadline = System.currentTimeMillis() + COLLECT_MS;
        collectQuiet = 0;
        long g = setup.gen;
        say(L_COLLECT);
        host.after(COLLECT_MS, () -> { if (setup != null && setup.gen == g && setup.step.equals("COLLECT")) startUnlucky(); });
        host.after(COLLECT_QUIET_MS, this::quietCheck);
    }

    /** How many players have finished their five numbers. */
    private int readyPlayers() {
        int n = 0;
        if (game == null) return 0;
        for (int uid : game.players.keySet()) if (!entries.containsKey(uid)) n++;
        return n;
    }

    private void quietCheck() {
        if (setup == null || !setup.step.equals("COLLECT")) return;
        if (readyPlayers() >= 2 && collectQuiet > 0 && System.currentTimeMillis() >= collectQuiet) { startUnlucky(); return; }
        host.after(2000, this::quietCheck);
    }

    /** One player finished their five numbers: the round may start 15 seconds later. */
    private void unluckySaved() {
        collectQuiet = System.currentTimeMillis() + COLLECT_QUIET_MS;
        if (readyPlayers() >= 2) host.after(COLLECT_QUIET_MS + 200, this::quietCheck);
    }

    private void startUnlucky() {
        if (setup == null) return;
        Game g = game;
        if (g == null || readyPlayers() < 2) {
            cancelGame();
            cancelSetup("Not enough players finished their five numbers, so there is no Unlucky Number game. Bingo cancelled.", null);
            return;
        }
        List<Integer> unfinished = new ArrayList<>();
        for (int uid : g.players.keySet()) if (entries.containsKey(uid)) unfinished.add(uid);
        for (int uid : unfinished) { g.players.remove(uid); entries.remove(uid); }
        setup = null;
        StringBuilder names = new StringBuilder();
        for (P p : g.players.values()) { if (names.length() > 0) names.append(", "); names.append(p.name); }
        g.started = true;
        g.active = true;
        g.delay = 20;
        say("\uD83C\uDFB1 Unlucky Number starts! Players: " + names + ". A number will be called every 20 seconds. "
                + "When any one of your numbers is called, you're out. Last player left wins.");
        playClip("start", () -> host.after(1500, () -> callNext(g)));
    }

    private void finishUnlucky(Game g) {
        P winner = null;
        for (P p : g.players.values()) if (!p.out) winner = p;
        g.active = false;
        if (winner != null) {
            g.winner = winner.uid;
            say("\uD83C\uDF89 " + winner.name + " is the last one left and wins Unlucky Number!");
            host.broadcast("BINGO! " + winner.name + " won Unlucky Number in the bingo game!");
            playClip("win", () -> endGame(g));
        } else {
            say("\uD83C\uDFB1 Everyone is out. That's the end of Unlucky Number.");
            endGame(g);
        }
    }

    // ---------------------------------------------------------------- stopping
    private void stopCmd(int uid, Say reply) {
        int owner = game != null ? game.starter : (setup != null ? setup.owner : -1);
        if (owner < 0) { reply.say(L_NO_GAME); return; }
        if (uid != owner && !host.admin(uid)) { reply.say(L_NOT_OWNER); return; }
        cancelGame();
        say(L_STOPPED);
    }

    private void cancelGame() {
        host.music(false, false);
        if (game != null) game.active = false;
        game = null;
        setup = null;
        entries.clear();
        pending = null;
        gen++;
    }

    private void endGame(Game g) {
        if (game != g) return;
        game = null;
        pending = null;
        entries.clear();
        setup = null;
        host.music(false, false);
    }

    private void warnNonPlayer(int uid) {
        long now = System.currentTimeMillis();
        Long last = npWarned.get(uid);
        if (last != null && now - last < NP_WARN_MS) return;
        npWarned.put(uid, now);
        host.pm(uid, L_NOT_A_PLAYER);
    }

    /** True while a game is running or someone is setting one up (the bot blocks other commands for players). */
    public boolean running() { return game != null; }

    /** A player of the running game may not use other commands by private message. */
    public boolean blocksCommand(int uid, boolean priv) {
        Game g = game;
        return priv && g != null && g.winner < 0 && g.player(uid) != null && !g.player(uid).out;
    }

    /** Someone with a bingo question open: their replies stay private. */
    public boolean openQuestion(int uid) {
        if (entries.containsKey(uid)) return true;
        if (pending != null && pending.uid == uid) return true;
        if (setup != null && setup.owner == uid) return true;
        return false;
    }

    // ---------------------------------------------------------------- answers
    /**
     * 2.18.6: the same, but told that another question may be open for this person (a half-finished
     * song request, a playlist, a restart menu). A bingo question still wins for the person who owns
     * it; anybody else's message goes to the question they were actually asked. The PC bot had a
     * leftover multi-song request eat the bare number that belonged to the bingo setup.
     */
    public boolean answer(int uid, String text, boolean otherQuestionOpen, Say reply) {
        if (otherQuestionOpen && !ownsQuestion(uid)) return false;
        return answer(uid, text, reply);
    }

    /** Is this person in the middle of a bingo question of their own? */
    public boolean ownsQuestion(int uid) {
        if (entries.containsKey(uid)) return true;
        if (pending != null && pending.uid == uid) return true;
        if (setup == null) return false;
        if (setup.owner == uid) return true;
        return setup.step.equals("COLLECT") && game != null && game.player(uid) != null;
    }

    /**
     * Someone's next message while a bingo question is open. Returns true when it was the answer,
     * false when it is an ordinary command and should be handled as one.
     */
    public boolean answer(int uid, String text, Say reply) {
        if (text == null) return false;
        String low = text.trim().toLowerCase(Locale.ROOT);
        // 2.18.5: while the introduction is playing a bare number is not an answer and must never
        // fall through to the bare 2-10 song request (that would queue songs mid-setup)
        if (setup != null && setup.owner == uid && setup.step.equals("INTRO") && number(low) != null) {
            sayOwner("The introduction is playing. Reply 'skip' to skip it, or 0 to cancel.");
            return true;
        }
        // Unlucky Number: the window is open to everyone in the channel
        if (setup != null && setup.step.equals("COLLECT")) {
            if (low.equals("go") && (uid == setup.owner || host.admin(uid))) { startUnlucky(); return true; }
            if (isCancel(low) && uid == setup.owner) { cancelGame(); cancelSetup(L_CANCELLED, reply); return true; }
            Game g = game;
            if (g != null) {
                if (entries.containsKey(uid)) return entryAnswer(uid, text, reply);
                if (g.player(uid) == null) {
                    Integer n = number(low);
                    if (n != null && n >= RANGES[0][0] && n <= RANGES[0][1]) {   // their B number puts them in
                        g.players.put(uid, new P(uid, nickOf(uid)));
                        Entry e = new Entry(g.count);
                        e.nums[0] = n;
                        e.step = 1;
                        entries.put(uid, e);
                        host.pm(uid, "\uD83C\uDFB1 You're in Unlucky Number. When any one of your five numbers is called, you're out.");
                        prompt(uid, 1, "");
                        return true;
                    }
                }
            }
            return false;   // any other message is still an ordinary command
        }
        if (setup != null && setup.step.equals("SHORT_PICK") && setup.owner == uid) {
            if (low.equals("1") || isYes(low)) { recap(""); return true; }
            if (low.equals("2") || isNo(low)) { startPicking(); return true; }
            if (isCancel(low)) { cancelSetup(L_CANCELLED, reply); return true; }
            sayOwner("Reply 1 to start with the players you picked, 2 to pick again, or 0 to cancel.");
            return true;
        }
        if (setupAnswer(uid, text, reply)) return true;
        if (entryAnswer(uid, text, reply)) return true;
        if (pending != null && pending.uid == uid) {
            if (low.equals("1") || low.equals("y") || low.equals("yes")) { finishAnnounce(pending, true, false); return true; }
            if (low.equals("no") || low.equals("n") || low.equals("2")) { finishAnnounce(pending, false, false); return true; }
            host.pm(uid, "Reply 1 or Y to announce it, or no to cancel.");
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- audio
    private void playClip(String name, Runnable then) { playClip(name, then, null); }

    /** Plays one clip over the channel; `missing` runs instead when this device has no clip for it. */
    private void playClip(String name, Runnable then, Runnable missing) {
        final boolean tagalog = "tl".equals(lang);
        host.bg(() -> {
            short[] pcm = tagalog ? host.clip(name + "_tl") : null;
            if (pcm == null || pcm.length == 0) pcm = host.clip(name);   // English is the fallback
            final short[] got = pcm;
            host.after(0, () -> {
                if (got != null && got.length > 0) { host.say(got); waitVoice(then, 0); }
                else { if (missing != null) missing.run(); if (then != null) then.run(); }
            });
        });
    }

    private void waitVoice(Runnable then, int waited) {
        if (then == null) return;
        if (host.voiceBusy() && waited < 20_000) { host.after(80, () -> waitVoice(then, waited + 80)); return; }
        then.run();
    }
}
