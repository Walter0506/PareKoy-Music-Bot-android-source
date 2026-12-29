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
 * 2.19: the Bingo game, matching the PC bot (yt_streamer.pyw 3.92) behaviour for behaviour.
 *
 * Three modes share one setup: pick the game, pick the language, hear the host, choose the scope,
 * choose how many players, pick them, every player types their own numbers, then the caller runs.
 * Original Bingo and Lucky 7 are won by calling bingo; Unlucky Number puts a player out when one of
 * their numbers is called and the last one standing wins. A false bingo costs two warnings and then
 * a kick from the server until the game ends, and a winner who declines can still announce within
 * five minutes.
 *
 * Everything runs on the bot's own thread: the caller and every wait are timers handed back through
 * Host.after, so nothing here needs a lock. Only the audio decode goes to Host.bg.
 */
public final class Bingo {

    static final String[] LETTERS = {"B", "I", "N", "G", "O"};
    static final int[][] RANGES = {{1, 15}, {16, 30}, {31, 45}, {46, 60}, {61, 75}};
    static final int[] DELAYS = {15, 20, 30};

    static final long MODE_MS = 60_000L;      // the mode menu closes itself (Android only)
    static final long ANNOUNCE_MS = 60_000L;  // the winner's answer to "announce it?"
    static final long LATE_MS = 300_000L;     // a declined winner can still announce for 5 minutes
    static final long NP_WARN_MS = 5_000L;    // the same non-player is not warned twice in 5 s

    /** One of the three games, the same table the PC bot keeps. */
    public static final class Mode {
        public final String key, name;
        public final int count;
        public final boolean letters, claim, eliminate;
        Mode(String key, String name, int count, boolean letters, boolean claim, boolean eliminate) {
            this.key = key; this.name = name; this.count = count;
            this.letters = letters; this.claim = claim; this.eliminate = eliminate;
        }
        String intro() { return key.equals("unlucky") ? "bingo_unlucky_intro" : key.equals("lucky7") ? "bingo_lucky7_intro" : "intro"; }
        String host() { return key.equals("unlucky") ? "bingo_unlucky_host" : key.equals("lucky7") ? "bingo_lucky7_host" : "host"; }
    }

    static final Mode ORIGINAL = new Mode("original", "Original Bingo", 5, true, true, false);
    static final Mode UNLUCKY = new Mode("unlucky", "Unlucky Number", 5, true, false, true);
    static final Mode LUCKY7 = new Mode("lucky7", "Lucky 7", 7, false, true, false);

    static Mode modeOf(String key) {
        if ("unlucky".equals(key)) return UNLUCKY;
        if ("lucky7".equals(key)) return LUCKY7;
        return ORIGINAL;
    }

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

    // ---------------------------------------------------------------- the lines (yt_streamer.pyw 3.92)
    public static final String L_MODE_MENU = "\uD83C\uDFB1 Which bingo do you want to play?\n"
            + "1. Original Bingo\n2. Unlucky Number\n3. Lucky 7\n(Reply 1, 2 or 3, or 0 to cancel.)";
    static final String L_LANG_MENU = "\uD83C\uDFB1 Which language?\n1. English\n2. Tagalog\n(Reply 1 or 2, or 0 to cancel.)";
    static final String L_SCOPE = "\uD83C\uDFB1 How do you want to start the bingo?\n1. Channel only\n2. Whole server\n(Reply 0 to cancel.)";
    static final String L_SCOPE_INVALID = "Please reply 1 for channel only or 2 for the whole server, or 0 to cancel.";
    static final String L_CHANNEL_COUNT = "Okay, channel only. How many players do you want to join, including you? (Reply 0 to cancel.)";
    static final String L_SERVER_COUNT = "Okay, the whole server. How many players do you want to join, including you? (Reply 0 to cancel.)";
    static final String L_COUNT_ASK = "Okay. How many players do you want to join, including you?";
    static final String L_COUNT_INVALID = "Please type a number (at least 2, counting yourself), or 0 to cancel.";
    static final String L_CONFIRM_ALL_INVALID = "Reply 1 to confirm or 2 to decline.";
    static final String L_YES_NO = "yes or no.";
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
    static final String L_NO_CLAIM = "There is nothing to claim in Unlucky Number: you are out when one of "
            + "your numbers is called, and the last player left wins.";
    static final String L_SKIP_HINT = "Reply 'skip' to skip the introduction, or 0 to cancel.";

    // ---------------------------------------------------------------- state
    private static final class Setup {
        final int owner;
        final boolean toChannel;
        String step = "MODE";
        String mode = "original";
        String lang = "en";
        String scope = "server";
        String pick = "";              // "all" when everyone was taken in one answer
        int need = 1;
        final List<Integer> chosen = new ArrayList<>();
        List<Integer> queue = new ArrayList<>();
        int idx;
        long gen;
        Setup(int owner, boolean toChannel) { this.owner = owner; this.toChannel = toChannel; }
    }

    private static final class Entry {
        int step;                      // which number is being asked for; count = confirm
        final int[] nums;
        Entry(int count) { nums = new int[count]; }
    }

    private static final class P {
        int uid;                       // changes when the person drops and comes back
        final String name;
        int[] nums;
        P(int uid, String name) { this.uid = uid; this.name = name; }
    }

    private static final class Game {
        final int starter;
        final Mode mode;
        final String lang;
        final long gen;
        final LinkedHashMap<Integer, P> players = new LinkedHashMap<>();
        final List<Integer> called = new ArrayList<>();
        final Set<Integer> calledSet = new HashSet<>();
        final Set<Integer> out = new HashSet<>();
        final Map<Integer, Integer> strikes = new HashMap<>();
        final Set<String> banned = new HashSet<>();
        final Set<Integer> closeSeen = new HashSet<>();
        int delay = 20;
        boolean active, started;
        int winner = -1;
        int closeN, closeLast = -99;
        String lastShake, lastClose;
        Game(int starter, Mode mode, String lang, long gen) {
            this.starter = starter; this.mode = mode; this.lang = lang; this.gen = gen;
        }
        P player(int uid) { return players.get(uid); }
        int alive() { int n = 0; for (int uid : players.keySet()) if (!out.contains(uid)) n++; return n; }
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
    private String lang = "en";

    public Bingo(Host host) { this(host, new Random()); }
    public Bingo(Host host, Random random) { this.host = host; this.random = random; }

    // ---------------------------------------------------------------- small helpers
    public static String letter(int n) { return LETTERS[(n - 1) / 15]; }
    public static String label(int n) { return letter(n) + "-" + n; }

    /** 2.19.1: Lucky 7 has no letters, so its numbers are shown plain (the PC 3.93 fix). */
    static String labelFor(Mode mode, int n) { return mode != null && mode.letters ? label(n) : String.valueOf(n); }

    /** The PC bot's numbers_text: lettered games show one per line, Lucky 7 shows them in a row. */
    static String numbersText(int[] nums, Mode mode) {
        if (!mode.letters) {
            StringBuilder b = new StringBuilder("Your numbers: ");
            for (int i = 0; i < nums.length; i++) { if (i > 0) b.append(", "); b.append(nums[i]); }
            return b.toString();
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < nums.length; i++) { if (i > 0) b.append('\n'); b.append(LETTERS[i]).append(": ").append(nums[i]); }
        return b.toString();
    }

    /** How the numbers are picked, in the game's own words. */
    static String numbersRule(Mode mode) {
        return mode.letters ? "one for each letter" : "any " + mode.count + " numbers from 1 to 75";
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
        if (s.isEmpty() || s.length() > 9) return null;
        for (int i = 0; i < s.length(); i++) if (!Character.isDigit(s.charAt(i))) return null;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return null; }
    }

    /**
     * 2.19.1: the player behind this session id. Someone who drops and comes back gets a new id,
     * so when the id is unknown the name is used to find them, and the game follows them over.
     */
    private P resolve(int uid) {
        Game g = game;
        if (g == null) return null;
        P p = g.players.get(uid);
        if (p != null) return p;
        String name = nickOf(uid).toLowerCase(Locale.ROOT);
        for (P q : new ArrayList<>(g.players.values())) {
            if (q.name == null || !q.name.toLowerCase(Locale.ROOT).equals(name)) continue;
            int old = q.uid;
            g.players.remove(old);
            q.uid = uid;
            g.players.put(uid, q);
            if (g.out.remove(old)) g.out.add(uid);
            if (g.closeSeen.remove(old)) g.closeSeen.add(uid);
            Integer st = g.strikes.remove(old);
            if (st != null) g.strikes.put(uid, st);
            host.log("Bingo: " + q.name + " came back as a new session (" + old + " to " + uid + "), still in the game");
            return q;
        }
        return null;
    }

    private String nickOf(int uid) {
        String n = host.nick(uid);
        return n == null || n.trim().isEmpty() ? ("User " + uid) : n.trim();
    }

    private String modeName() { return setup == null ? "Bingo" : modeOf(setup.mode).name; }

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
            P p = resolve(uid);
            if (p != null && !game.out.contains(uid)) { claim(uid); return true; }
            warnNonPlayer(uid);
            return true;
        }
        if (setup != null && setup.owner != uid) { reply.say(L_BUSY); return true; }
        // the same person typing bingo again starts over at the game menu, as the PC bot does
        startSetup(uid, !priv);
        return true;
    }

    public String helpText() {
        return "\uD83C\uDFB1 Bingo\n"
                + "bingo - start a game: 1 Original Bingo, 2 Unlucky Number, 3 Lucky 7\n"
                + "bingo stop - stop the game (the person who started it, or an admin)\n"
                + "During a game, type bingo when all of your numbers have been called.";
    }

    private void startSetup(int uid, boolean toChannel) {
        if (game != null) return;
        setup = new Setup(uid, toChannel);
        setup.gen = ++gen;
        late = null;
        sayOwner(L_MODE_MENU);
        long g = setup.gen;
        host.after(MODE_MS, () -> {
            if (setup != null && setup.gen == g && setup.step.equals("MODE")) {
                setup = null;
                host.pm(uid, L_CANCELLED);
            }
        });
    }

    /** The question this setup is waiting on, sent again. */
    private void askCurrent() {
        if (setup == null) return;
        switch (setup.step) {
            case "MODE": sayOwner(L_MODE_MENU); break;
            case "LANG": sayOwner(L_LANG_MENU); break;
            case "ASK_SCOPE": sayOwner(L_SCOPE); break;
            case "ASK_COUNT": sayOwner(setup.scope.equals("channel") ? L_CHANNEL_COUNT : L_SERVER_COUNT); break;
            case "ASK_DELAY": sayOwner(L_ASK_DELAY); break;
            default: sayOwner(L_SKIP_HINT);
        }
    }

    /** The starter's answers to the setup questions. Returns true when the message was its answer. */
    private boolean setupAnswer(int uid, String text, Say reply) {
        if (setup == null || setup.owner != uid) return false;
        String low = text.trim().toLowerCase(Locale.ROOT);
        if (low.equals("bingo") || low.startsWith("bingo ")) return false;   // let the command through
        if (setup.step.equals("INTRO")) {
            if (low.equals("skip") || low.equals("s")) { skipIntro(); return true; }
            sayOwner("Toto is introducing the game. " + L_SKIP_HINT);
            return true;
        }
        if (isCancel(low)) { cancelSetup(L_CANCELLED, reply); return true; }
        switch (setup.step) {
            case "MODE": {
                String pick = modePick(low);
                if (pick == null) { sayOwner(L_MODE_MENU); return true; }
                setup.mode = pick;
                setup.step = "LANG";
                sayOwner(L_LANG_MENU);
                return true;
            }
            case "LANG": {
                String l = langPick(low);
                if (l == null) { sayOwner(L_LANG_MENU); return true; }
                setup.lang = l;
                lang = l;
                setup.step = "INTRO";
                sayOwner("\uD83C\uDFB1 " + modeName() + "! Toto will introduce the game first. " + L_SKIP_HINT);
                startIntro();
                return true;
            }
            case "ASK_SCOPE": {
                if (low.equals("1") || low.equals("channel") || low.equals("channel only")) {
                    setup.scope = "channel";
                    setup.step = "ASK_COUNT";
                    sayOwner(L_CHANNEL_COUNT);
                    return true;
                }
                if (low.equals("2") || low.equals("server") || low.equals("whole server") || low.equals("the whole server")) {
                    setup.scope = "server";
                    setup.step = "ASK_COUNT";
                    sayOwner(L_SERVER_COUNT);
                    return true;
                }
                sayOwner(L_SCOPE_INVALID);
                return true;
            }
            case "ASK_COUNT": {
                Integer n = number(low);
                if (n == null || n < 2) { sayOwner(L_COUNT_INVALID); return true; }
                List<Integer> others = candidates(setup.owner, setup.scope);
                int total = others.size() + 1;
                if (total < 2) {
                    cancelSetup((setup.scope.equals("channel") ? "There are no other players in this channel right now."
                            : "There are no other players on the server right now.") + " Bingo cancelled.", reply);
                    return true;
                }
                if (n > total) {
                    setup.step = "CONFIRM_ALL";
                    sayOwner("Only " + total + " players are here (including you). Do you want to include everyone, "
                            + "except me the bot? Reply 1 to confirm or 2 to decline.");
                    return true;
                }
                if (n == total) { includeAll(others, "Okay, that's everyone who is here."); return true; }
                setup.need = n - 1;
                startPicking("Okay, " + n + " players including you, so you will choose " + (n - 1) + " more.");
                return true;
            }
            case "CONFIRM_ALL": {
                if (low.equals("1")) { includeAll(candidates(setup.owner, setup.scope), "Okay."); return true; }
                if (low.equals("2")) { setup.step = "ASK_COUNT"; sayOwner(L_COUNT_ASK); return true; }
                sayOwner(L_CONFIRM_ALL_INVALID);
                return true;
            }
            case "PICK": {
                boolean yes = low.equals("y") || low.equals("yes") || low.equals("1");
                boolean no = low.equals("n") || low.equals("no") || low.equals("2");
                if (!yes && !no) { sayOwner("Please reply yes or no, or 0 to cancel."); return true; }
                if (yes && setup.idx < setup.queue.size()) setup.chosen.add(setup.queue.get(setup.idx));
                setup.idx++;
                if (setup.chosen.size() >= setup.need) { recap(slice(setup.chosen, setup.need), ""); return true; }
                if (askNext()) return true;
                int k = setup.chosen.size();
                if (k == 0) { cancelSetup("You didn't include anyone, so there is no one to play with. Bingo cancelled.", reply); return true; }
                setup.step = "SHORT";
                sayOwner("You only picked " + k + " of the " + setup.need + " players you wanted. Reply 1 to start with the "
                        + (k + 1) + " players you have (including you), or 2 to pick again, or 0 to cancel.");
                return true;
            }
            case "SHORT": {
                if (low.equals("1")) { recap(setup.chosen, ""); return true; }
                if (low.equals("2")) { startPicking("Okay, let's pick again."); return true; }
                sayOwner("Reply 1 to start with the players you picked, or 2 to pick again, or 0 to cancel.");
                return true;
            }
            case "CONFIRM_LIST": {
                if (isYes(low)) { confirmList(reply); return true; }
                if (isNo(low)) {
                    if ("all".equals(setup.pick)) { setup.step = "ASK_COUNT"; sayOwner(L_COUNT_ASK); }
                    else startPicking("Okay, let's pick again.");
                    return true;
                }
                sayOwner(L_YES_NO);
                return true;
            }
            case "CONFIRM_START": {
                if (isYes(low)) { setup.step = "ASK_DELAY"; sayOwner(L_ASK_DELAY); return true; }
                if (isNo(low)) { cancelSetup(L_CANCELLED, reply); return true; }
                sayOwner(L_YES_NO);
                return true;
            }
            case "ASK_DELAY": {
                if (low.equals("1")) { startGame(15); return true; }
                if (low.equals("2")) { startGame(20); return true; }
                if (low.equals("3")) { startGame(30); return true; }
                sayOwner(L_DELAY_INVALID);
                return true;
            }
            default:
                return false;
        }
    }

    public static String modePick(String low) {
        if (low.equals("1") || low.equals("original") || low.equals("original bingo")) return "original";
        if (low.equals("2") || low.equals("unlucky") || low.equals("unlucky number")) return "unlucky";
        if (low.equals("3") || low.equals("lucky") || low.equals("lucky 7") || low.equals("lucky7")) return "lucky7";
        return null;
    }

    public static String langPick(String low) {
        if (low.equals("1") || low.equals("english") || low.equals("en") || low.equals("eng")) return "en";
        if (low.equals("2") || low.equals("tagalog") || low.equals("tl") || low.equals("taglish")) return "tl";
        return null;
    }

    private static List<Integer> slice(List<Integer> in, int n) {
        return new ArrayList<>(in.subList(0, Math.min(n, in.size())));
    }

    // ---------------------------------------------------------------- who plays
    private List<Integer> candidates(int owner, String scope) {
        List<Integer> out = new ArrayList<>();
        int me = host.myUid();
        for (int uid : host.serverUsers()) {
            if (uid <= 0 || uid == me || uid == owner) continue;
            if (scope.equals("channel") && !host.inChannel(uid)) continue;
            if (!out.contains(uid)) out.add(uid);
        }
        return out;
    }

    private void includeAll(List<Integer> others, String header) {
        if (setup == null) return;
        setup.pick = "all";
        List<Integer> players = new ArrayList<>(others);
        recap(players, header);
    }

    private void startPicking(String header) {
        if (setup == null) return;
        List<Integer> others = candidates(setup.owner, setup.scope);
        if (others.isEmpty()) {
            cancelSetup((setup.scope.equals("channel") ? "There are no other players in this channel right now."
                    : "There are no other players on the server right now.") + " Bingo cancelled.", null);
            return;
        }
        if (others.size() <= setup.need) { includeAll(others, header + " Only " + others.size()
                + " other player(s) are here now, so I'm including all of them."); return; }
        others.sort((a, b) -> nickOf(a).compareToIgnoreCase(nickOf(b)));
        setup.pick = "";
        setup.queue = others;
        setup.idx = 0;
        setup.chosen.clear();
        setup.step = "PICK";
        sayOwner(header + " There are " + others.size() + " possible players. I'll ask you about each one until you've picked " + setup.need + ".");
        askNext();
    }

    private boolean askNext() {
        if (setup == null) return false;
        while (setup.idx < setup.queue.size()) {
            int uid = setup.queue.get(setup.idx);
            if (host.online(uid)) {
                sayOwner("Do you want to include " + nickOf(uid) + " in this bingo? (picked " + setup.chosen.size()
                        + " of " + setup.need + " so far) Reply yes or no, or 0 to cancel.");
                return true;
            }
            setup.idx++;
        }
        return false;
    }

    private void recap(List<Integer> players, String prefix) {
        if (setup == null) return;
        setup.step = "CONFIRM_LIST";
        setup.chosen.clear();
        setup.chosen.addAll(players);
        StringBuilder b = new StringBuilder(prefix.isEmpty() ? "" : prefix + " ");
        b.append("Players: ").append(nickOf(setup.owner));
        for (int uid : players) b.append(", ").append(nickOf(uid));
        b.append("\nAre these the players you want to include? yes or no.");
        sayOwner(b.toString());
    }

    /** Yes at the player list: drop anyone who left meanwhile, then ask everyone for their numbers. */
    private void confirmList(Say reply) {
        if (setup == null) return;
        List<Integer> still = new ArrayList<>();
        List<String> left = new ArrayList<>();
        for (int uid : setup.chosen) {
            if (host.online(uid)) still.add(uid); else left.add(nickOf(uid));
        }
        if (!left.isEmpty()) {
            sayOwner("Heads up: " + String.join(", ", left) + " just left, so I removed them from the list.");
            setup.chosen.clear();
            setup.chosen.addAll(still);
        }
        if (still.isEmpty()) { cancelSetup("Everyone you picked has left, so there is no one to play with. Bingo cancelled.", reply); return; }
        deal(still);
    }

    // ---------------------------------------------------------------- numbers in
    private void deal(List<Integer> players) {
        if (setup == null) return;
        setup.step = "ENTRY";
        Mode mode = modeOf(setup.mode);
        String starterName = nickOf(setup.owner);
        game = new Game(setup.owner, mode, setup.lang, ++gen);
        game.players.put(setup.owner, new P(setup.owner, starterName));
        for (int uid : players) game.players.put(uid, new P(uid, nickOf(uid)));
        entries.clear();
        for (int uid : game.players.keySet()) entries.put(uid, new Entry(mode.count));
        String how = numbersRule(mode);
        sayOwner("Okay, " + mode.name + " it is. I'm now asking every player to enter their own numbers ("
                + mode.count + " numbers, " + how + "). I'll tell you when everyone has confirmed.");
        for (int uid : new ArrayList<>(game.players.keySet())) {
            host.pm(uid, "\uD83C\uDFB1 " + starterName + " started " + mode.name
                    + "! You choose your own numbers, " + how + ". Please reply to me here by private message. "
                    + "Type 'cancel' to leave the game.");
            prompt(uid, 0, "");
        }
    }

    private void prompt(int uid, int idx, String prefix) {
        Mode mode = game == null ? ORIGINAL : game.mode;
        int lo = mode.letters ? RANGES[idx][0] : 1, hi = mode.letters ? RANGES[idx][1] : 75;
        String slot = mode.letters ? LETTERS[idx] : ("number " + (idx + 1) + " of " + mode.count);
        host.pm(uid, prefix + (mode.letters ? "What is your " + slot + " number? (" + lo + "-" + hi + ")"
                : "What is your " + slot + "? (" + lo + "-" + hi + ")"));
    }

    /** A player's next number, confirm, redo or leaving. Returns true when it was consumed. */
    private boolean entryAnswer(int uid, String text, Say reply) {
        Entry e = entries.get(uid);
        if (e == null || game == null) return false;
        P p = game.player(uid);
        if (p == null) { entries.remove(uid); return false; }
        Mode mode = game.mode;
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
        if (e.step >= mode.count) {
            if (isYes(low)) {
                p.nums = e.nums.clone();
                entries.remove(uid);
                host.pm(uid, "\u2705 Your numbers are saved:\n" + numbersText(p.nums, mode) + "\nPlease wait for the other players.");
                checkReady(null);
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
        int lo = mode.letters ? RANGES[e.step][0] : 1, hi = mode.letters ? RANGES[e.step][1] : 75;
        if (n == null || n < lo || n > hi) {
            prompt(uid, e.step, "\u274C Invalid. Please enter a number from " + lo + " to " + hi + ". ");
            return true;
        }
        e.nums[e.step] = n;
        e.step++;
        if (e.step >= mode.count) {
            host.pm(uid, "Your Bingo combination:\n" + numbersText(e.nums, mode)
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
        String rules;
        if (g.mode.eliminate) {
            rules = "\uD83C\uDFB1 " + g.mode.name + " starts! Players: " + names + ". A number will be called every "
                    + delay + " seconds. When a number that is one of yours is called, you are out. The last player left wins.";
        } else if (!g.mode.letters) {
            rules = "\uD83C\uDFB1 " + g.mode.name + " starts! Players: " + names + ". A number will be called every "
                    + delay + " seconds. Say 'bingo' when all seven of your numbers have been called.";
        } else {
            rules = "\uD83C\uDFB1 " + g.mode.name + " starts! Players: " + names + ". A number will be called every "
                    + delay + " seconds. Say 'bingo' when all five of your B-I-N-G-O numbers have been called.";
        }
        say(rules);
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
        String label = labelFor(g.mode, n);
        String shake = pickShake(g);
        Runnable after = () -> { hits(g, n, k, label); waitDelay(g); };
        if (shake != null) playClip(shake, () -> numberAudio(g, n, k, label, after));
        else numberAudio(g, n, k, label, after);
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

    /**
     * 2.19.1: a person who drops out and comes back arrives on a new session id. Before the bot
     * acts on a round it looks for a player whose stored session is gone and whose nickname is now
     * on a live session, and moves the player over - numbers, strikes, "out" and "close" state.
     */
    private void rekey(Game g) {
        if (g == null || g.players.isEmpty()) return;
        for (P q : new ArrayList<>(g.players.values())) {
            if (host.online(q.uid) && host.inChannel(q.uid)) continue;
            if (q.name == null) continue;
            int found = -1;
            for (int uid : host.serverUsers()) {
                if (uid == q.uid || g.players.containsKey(uid)) continue;
                String n = host.nick(uid);
                if (n == null || !n.trim().equalsIgnoreCase(q.name)) continue;
                if (!host.inChannel(uid)) continue;
                found = uid;
                break;
            }
            if (found < 0) continue;
            g.players.remove(q.uid);
            if (g.out.remove(q.uid)) g.out.add(found);
            if (g.closeSeen.remove(q.uid)) g.closeSeen.add(found);
            Integer st = g.strikes.remove(q.uid);
            if (st != null) g.strikes.put(found, st);
            int old = q.uid;
            q.uid = found;
            g.players.put(found, q);
            host.log("Bingo: " + q.name + " came back as a new session (" + old + " to " + found + "), still in the game");
        }
    }

    /** The private notes, the Unlucky Number elimination, and the host's "someone is close" line. */
    private void hits(Game g, int n, int k, String label) {
        if (game != g) return;
        rekey(g);
        List<Integer> newlyClose = new ArrayList<>();
        List<P> outNow = new ArrayList<>();
        for (P p : new ArrayList<>(g.players.values())) {
            if (g.mode.eliminate && g.out.contains(p.uid)) continue;
            if (!host.inChannel(p.uid)) host.pm(p.uid, "\uD83C\uDFB1 Number " + k + ": " + label);
            if (p.nums == null) continue;
            boolean mine = false;
            for (int v : p.nums) if (v == n) { mine = true; break; }
            if (!mine) continue;
            if (g.mode.eliminate) { g.out.add(p.uid); outNow.add(p); continue; }
            int have = 0;
            for (int v : p.nums) if (g.calledSet.contains(v)) have++;
            int left = p.nums.length - have;
            if (left == 1 && !g.closeSeen.contains(p.uid)) { g.closeSeen.add(p.uid); newlyClose.add(p.uid); }
            String shown = labelFor(g.mode, n);
            if (left > 0) {
                host.pm(p.uid, "\uD83C\uDFAF " + shown + " is one of your numbers! You now have " + have + " of "
                        + p.nums.length + ". " + left + " more to go.");
            } else {
                host.pm(p.uid, "\uD83C\uDFAF " + shown + " is one of your numbers! You now have all " + p.nums.length
                        + " \u2014 type 'bingo' now!");
            }
        }
        if (!outNow.isEmpty()) {
            for (P p : outNow) {
                say("\uD83C\uDFB1 " + label + " was called. " + p.name + " has that number and is out!");
                host.pm(p.uid, "\uD83C\uDFB1 " + label + " was called. You are out of the game.");
            }
            if (g.alive() <= 1) { endUnlucky(g); return; }
        }
        if (checkAutoWin(g)) return;
        if (!g.mode.eliminate && !newlyClose.isEmpty() && g.active && g.closeN < 3 && k - g.closeLast >= 3) {
            String pick = "close";
            g.lastClose = pick;
            g.closeN++;
            g.closeLast = k;
            playClip(pick, null);
        }
    }

    /**
     * 2.19.1, the PC 3.93 rule: after every call, if a player's numbers have all been called the
     * round ends right there - announced in the channel, broadcast, the win clip, and the caller
     * stops. Two players completing on the same call is a tie and both are named. Typing bingo
     * still works too and still asks whether to announce.
     */
    private boolean checkAutoWin(Game g) {
        if (g == null || game != g || !g.active || !g.mode.claim) return false;
        rekey(g);
        List<P> done = new ArrayList<>();
        for (P p : g.players.values()) {
            if (p.nums == null || p.nums.length == 0) continue;
            boolean all = true;
            for (int v : p.nums) if (!g.calledSet.contains(v)) { all = false; break; }
            if (all) done.add(p);
        }
        if (done.isEmpty()) return false;
        g.active = false;
        g.winner = done.get(0).uid;
        StringBuilder names = new StringBuilder();
        StringBuilder labels = new StringBuilder();
        for (P p : done) {
            if (names.length() > 0) names.append(" and ");
            names.append(p.name);
            for (int v : p.nums) { if (labels.length() > 0) labels.append(", "); labels.append(labelFor(g.mode, v)); }
        }
        if (done.size() > 1) {
            say("\uD83C\uDF89 It's a tie! " + names + " both have every number called. Winning numbers: "
                    + labels + " \u2014 all called \u2714 (verified correct).");
            host.broadcast("BINGO! " + names + " tied in the bingo game!");
        } else {
            say("\uD83C\uDF89 " + names + " says BINGO! Winning numbers: " + labels
                    + " \u2014 all called \u2714 (verified correct).");
            host.broadcast("BINGO! " + names + " got bingo in the bingo game!");
        }
        host.log("Bingo: " + names + " completed every number; the round ended on the call");
        playClip("win", () -> endGame(g));
        return true;
    }

    private void waitDelay(Game g) {
        if (game != g || !g.active) return;
        host.after(g.delay * 1000L, () -> callNext(g));
    }

    /** Unlucky Number ends by itself: the last player left wins. */
    private void endUnlucky(Game g) {
        if (game != g) return;
        g.active = false;
        int winner = -1;
        for (int uid : g.players.keySet()) if (!g.out.contains(uid)) { winner = uid; break; }
        g.winner = winner;
        game = null;
        pending = null;
        entries.clear();
        setup = null;
        if (winner < 0) { say("\uD83C\uDFB1 Everyone is out. Nobody wins this one."); host.music(false, false); return; }
        P who = g.players.get(winner);
        StringBuilder labels = new StringBuilder();
        for (int v : who.nums) { if (labels.length() > 0) labels.append(", "); labels.append(label(v)); }
        say("\uD83C\uDF89 " + who.name + " is the last one standing and wins " + g.mode.name + "! Numbers: " + labels);
        host.broadcast("BINGO! " + who.name + " won Unlucky Number!");
        playClip("win", () -> host.music(false, false));
    }

    // ---------------------------------------------------------------- calling bingo
    private void claim(int uid) {
        Game g = game;
        if (g == null) return;
        if (!g.mode.claim) { host.pm(uid, L_NO_CLAIM); return; }
        if (!g.active) return;
        P p = resolve(uid);
        if (p == null || p.nums == null) return;
        boolean win = true;
        for (int v : p.nums) if (!g.calledSet.contains(v)) { win = false; break; }
        if (!win) { falseCall(g, uid, p); return; }
        g.active = false;
        g.winner = uid;
        StringBuilder labels = new StringBuilder();
        for (int v : p.nums) { if (labels.length() > 0) labels.append(", "); labels.append(labelFor(g.mode, v)); }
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
            if (g.calledSet.contains(v)) { if (have.length() > 0) have.append(", "); have.append(labelFor(g.mode, v)); }
            else { if (missing.length() > 0) missing.append(", "); missing.append(labelFor(g.mode, v)); }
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

    // ---------------------------------------------------------------- stopping
    private void stopCmd(int uid, Say reply) {
        int owner = game != null ? game.starter : (setup != null ? setup.owner : -1);
        if (owner < 0) { reply.say(L_NO_GAME); return; }
        if (uid != owner && !host.admin(uid)) { reply.say(L_NOT_OWNER); return; }
        cancelGame();
        say(L_STOPPED);
    }

    private void cancelSetup(String why, Say reply) {
        host.music(false, false);
        setup = null;
        entries.clear();
        game = null;
        pending = null;
        gen++;
        if (reply != null) reply.say(why); else say(why);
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

    /** True while a game is running. */
    public boolean running() { return game != null; }

    /** A player of the running game may not use other commands by private message. */
    public boolean blocksCommand(int uid, boolean priv) {
        Game g = game;
        if (!priv || g == null || g.winner >= 0) return false;
        P p = resolve(uid);
        return p != null && !g.out.contains(uid);
    }

    /** Someone with a bingo question open: their replies stay private. */
    public boolean openQuestion(int uid) {
        if (entries.containsKey(uid)) return true;
        if (pending != null && pending.uid == uid) return true;
        return setup != null && setup.owner == uid;
    }

    // ---------------------------------------------------------------- answers
    /**
     * Someone's next message while a bingo question is open. Returns true when it was the answer,
     * false when it is an ordinary command and should be handled as one.
     */
    public boolean answer(int uid, String text, Say reply) { return answer(uid, text, true, false, reply); }

    /**
     * The same, told that another question may be open for this person (a half-finished song
     * request, a playlist, a restart menu). A bingo question still wins for the person who owns it;
     * anybody else's message goes to the question they were actually asked.
     */
    public boolean answer(int uid, String text, boolean priv, boolean otherQuestionOpen, Say reply) {
        if (text == null) return false;
        String low = text.trim().toLowerCase(Locale.ROOT);
        boolean bingoWord = low.equals("bingo") || low.startsWith("bingo ");
        // the winner's own answer to "announce it?"
        if (pending != null && pending.uid == uid && !bingoWord) {
            if (low.equals("1") || low.equals("y") || low.equals("yes")) { finishAnnounce(pending, true, false); return true; }
            if (low.equals("n") || low.equals("no") || low.equals("cancel")) { finishAnnounce(pending, false, false); return true; }
            host.pm(uid, "Reply 1 or Y to announce it, or no to cancel.");
            return true;
        }
        // a player typing their own numbers, by private message only (the PC bot never takes them
        // from the channel, and never swallows the word bingo)
        if (priv && entries.containsKey(uid) && !bingoWord) return entryAnswer(uid, text, reply);
        if (setup != null && setup.owner == uid) {
            if (otherQuestionOpen && !ownsQuestion(uid)) return false;
            return setupAnswer(uid, text, reply);
        }
        return false;
    }

    /** Is this person in the middle of a bingo question of their own? */
    public boolean ownsQuestion(int uid) {
        if (entries.containsKey(uid)) return true;
        if (pending != null && pending.uid == uid) return true;
        return setup != null && setup.owner == uid;
    }

    // ---------------------------------------------------------------- the introduction
    private void startIntro() {
        if (setup == null) return;
        final long g = setup.gen;
        final Mode mode = modeOf(setup.mode);
        host.music(true, false);
        host.after(4000, () -> {                      // music first, then the host speaks
            if (setup == null || setup.gen != g || !setup.step.equals("INTRO")) return;
            playClip(mode.intro(), () -> {
                if (setup == null || setup.gen != g || !setup.step.equals("INTRO")) return;
                playClip(mode.host(), () -> {
                    if (setup == null || setup.gen != g || !setup.step.equals("INTRO")) return;
                    setup.step = "ASK_SCOPE";
                    sayOwner(L_SCOPE);
                }, () -> sayOwner(modeExplain(mode)));
            }, () -> sayOwner(modeWelcome(mode)));
        });
    }

    static String modeWelcome(Mode m) {
        return m.key.equals("unlucky") ? "\uD83C\uDFB1 Welcome to Unlucky Number!"
                : m.key.equals("lucky7") ? "\uD83C\uDFB1 Welcome to Lucky Seven!" : "\uD83C\uDFB1 Welcome to Bingo!";
    }

    static String modeExplain(Mode m) {
        if (m.key.equals("unlucky")) return "\uD83C\uDFB1 Here is how it works. Every player picks five numbers, one for "
                + "each letter. When a number is called and it is one of yours, you are out. The last player left wins.";
        if (m.key.equals("lucky7")) return "\uD83C\uDFB1 Here is how it works. Every player picks seven numbers, any seven "
                + "from one to seventy five, and there are no letters. The first player to have all seven of their numbers called wins.";
        return "\uD83C\uDFB1 Here is how it works. Every player picks five numbers, one for each letter: B, I, N, G and O. "
                + "When all five of your numbers have been called, type bingo. Call bingo too early and you get a warning, "
                + "and three false calls and you are out of the server until the game is over.";
    }

    private void skipIntro() {
        if (setup == null) return;
        host.music(false, false);
        sayOwner("Okay, skipping the introduction.");
        setup.step = "ASK_SCOPE";
        sayOwner(L_SCOPE);
    }

    // ---------------------------------------------------------------- audio
    private void playClip(String name, Runnable then) { playClip(name, then, null); }

    /** Plays one clip over the channel; `missing` runs instead when this device has no clip for it. */
    private void playClip(String name, Runnable then, Runnable missing) {
        final String language = game != null ? game.lang : (setup != null ? setup.lang : lang);
        final boolean tagalog = "tl".equals(language);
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
