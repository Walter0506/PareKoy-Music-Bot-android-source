import com.parekoy.bot.BotConfig;
import com.parekoy.bot.LiveMix;
import com.parekoy.bot.ParekoyBot;
import com.parekoy.bot.Platform;
import com.parekoy.bot.Premium;

import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

/**
 * 0.21: the hidden extras on two real servers. Bot 1 on port 10333, bot 2 on 10334.
 * Listen Mode (with a test "speaker" that keeps what it gets), Mic Talk-Through (with a test
 * "microphone" that makes a 660 Hz tone), Full Server View actions and Merge Server.
 * The Listener clients (started by run21premium.sh) talk tones and record the bots.
 */
public class PremiumTest {
    static final SimpleDateFormat F = new SimpleDateFormat("HH:mm:ss.SSS");
    static long T0;

    static synchronized void p(String s) {
        System.out.println(F.format(new Date()) + " P" + String.format("%05.1f", (System.currentTimeMillis() - T0) / 1000.0) + " " + s);
    }

    static void at(double sec) throws InterruptedException {
        long w = T0 + (long) (sec * 1000) - System.currentTimeMillis();
        if (w > 0) Thread.sleep(w);
    }

    static Platform platform(String tag) {
        return new Platform() {
            public Result runYtDlp(List<String> args) throws Exception {
                List<String> cmd = new ArrayList<>(Arrays.asList("yt-dlp", "--cache-dir", "/tmp/parekoy-ytcache"));
                cmd.addAll(args);
                Process pr = new ProcessBuilder(cmd).start();
                ByteArrayOutputStream err = new ByteArrayOutputStream();
                Thread t = new Thread(() -> copy(pr.getErrorStream(), err));
                t.start();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                copy(pr.getInputStream(), out);
                int code = pr.waitFor();
                t.join();
                return new Result(code, out.toString("UTF-8"), err.toString("UTF-8"));
            }
            public Process startYtWorker(String script) throws IOException {
                java.io.File f = new java.io.File("/tmp/parekoy-ytworker-" + tag + ".py");
                java.nio.file.Files.write(f.toPath(), script.getBytes(StandardCharsets.UTF_8));
                return new ProcessBuilder("python3", f.getPath(), "-", "--cache-dir", "/tmp/parekoy-ytcache").start();
            }
            public Process startFfmpeg(List<String> args) throws IOException {
                List<String> cmd = new ArrayList<>();
                cmd.add("ffmpeg");
                cmd.addAll(args);
                return new ProcessBuilder(cmd).start();
            }
            public void log(String line) { p(tag + " LOG " + line); }
            public void onState(String s) { p(tag + " STATE " + s); }
        };
    }

    static void copy(InputStream in, ByteArrayOutputStream out) {
        byte[] b = new byte[8192];
        int n;
        try { while ((n = in.read(b)) > 0) out.write(b, 0, n); } catch (IOException ignored) { }
    }

    static ParekoyBot start(String tag, int port) {
        BotConfig c = new BotConfig();
        c.host = "127.0.0.1";
        c.tcpPort = c.udpPort = port;
        c.username = "bot";
        c.password = "botpass";
        c.nickname = "Parekoy";
        c.channel = "/";
        c.admins.add("Tester");
        ParekoyBot b = new ParekoyBot(c, platform(tag));
        new Thread(b, "bot-" + tag).start();
        return b;
    }

    /** Goertzel power of one frequency, relative to the total (0..1). */
    static double tone(short[] s, int n, int ch, double hz) {
        int frames = n / ch;
        if (frames < 480) return 0;
        double w = 2 * Math.PI * hz / 48000.0, coeff = 2 * Math.cos(w), q1 = 0, q2 = 0, tot = 0;
        for (int i = 0; i < frames; i++) {
            double x = s[i * ch];
            tot += x * x;
            double q0 = coeff * q1 - q2 + x;
            q2 = q1;
            q1 = q0;
        }
        double pw = q1 * q1 + q2 * q2 - q1 * q2 * coeff;
        return tot <= 0 ? 0 : (2 * pw / frames) / tot;
    }

    static int pass, fail;

    static void check(boolean ok, String what) {
        if (ok) pass++; else fail++;
        p((ok ? "PASS " : "FAIL ") + what);
    }

    interface Wait { void run(Premium.Result r); }

    static String[] act(String what, Wait w) throws InterruptedException {
        final String[] res = {null, null};
        final Object lock = new Object();
        w.run((ok, msg) -> { synchronized (lock) { res[0] = String.valueOf(ok); res[1] = msg; lock.notifyAll(); } });
        synchronized (lock) { long end = System.currentTimeMillis() + 8000; while (res[0] == null && System.currentTimeMillis() < end) lock.wait(500); }
        p("ACTION " + what + " -> " + res[0] + " | " + res[1]);
        return res;
    }

    static int findUser(List<Premium.Node> tree, String name) {
        for (Premium.Node n : tree) if (!n.channel && n.name.equalsIgnoreCase(name)) return n.id;
        return 0;
    }

    static String chanOf(List<Premium.Node> tree, int uid) {
        String cur = null;
        for (Premium.Node n : tree) { if (n.channel) cur = n.name; else if (n.id == uid) return cur; }
        return null;
    }

    static void dump(List<Premium.Node> tree) {
        for (Premium.Node n : tree) p("TREE " + "  ".repeat(n.depth) + (n.channel ? "[#" : "(user ") + n.id + (n.channel ? "] " : ") ") + n.label);
    }

    public static void main(String[] a) throws Exception {
        T0 = System.currentTimeMillis();
        ParekoyBot b1 = start("B1", 10333);
        ParekoyBot b2 = start("B2", 10334);
        Premium p1 = b1.premium, p2 = b2.premium;
        Premium.announcer = text -> p("ANNOUNCE " + text);

        // the test speaker: keeps what Listen Mode sends, after the volume (like the phone does)
        final short[] spk = new short[48000 * 2 * 30];
        final int[] spkN = {0};
        final float[] lastGain = {0};
        Premium.PcmSink sink = (le16, ch, rate, gain) -> {
            synchronized (spk) {
                lastGain[0] = gain;
                for (int i = 0; i + 1 < le16.length && spkN[0] < spk.length; i += 2) {
                    float v = (short) ((le16[i] & 0xff) | (le16[i + 1] << 8)) * gain;
                    spk[spkN[0]++] = (short) Math.max(-32768, Math.min(32767, Math.round(v)));
                }
            }
        };

        check(Math.abs(LiveMix.listenGain(50) - 4.0f) < 0.01, "listen volume 50 = SDK 4000 (x4), like Python");
        check(Math.abs(LiveMix.listenGain(20) - 0.256f) < 0.001, "bridge volume 20 = SDK 256, like Python");
        check(Math.abs(LiveMix.micGain(100) - 1f) < 0.001 && Math.abs(LiveMix.micGain(500) - 5f) < 0.01
                && Math.abs(LiveMix.micGain(50) - 0.125f) < 0.001, "mic gain 50/100/500 % = x0.125/x1/x5, like Python");

        at(12);
        check(p1.setListen(true, sink) == null, "Listen Mode on (bot 1)");
        at(17);
        int n17;
        synchronized (spk) { n17 = spkN[0]; }
        p1.setListenVolume(25);
        at(21.5);
        int n21;
        short[] seg;
        synchronized (spk) { n21 = spkN[0]; seg = Arrays.copyOfRange(spk, Math.max(0, n17 - 96000 * 2), n17); }
        double t440 = tone(seg, seg.length, 2, 440), t1000 = tone(seg, seg.length, 2, 1000);
        p("listen: samples " + n21 + ", blocks " + p1.audioBlocks() + ", 440 Hz share " + String.format("%.3f", t440) + ", 1000 Hz " + String.format("%.3f", t1000));
        check(n21 > 48000 * 2 * 4 && t440 > 0.5 && t1000 < 0.05, "the phone speaker got the tester's 440 Hz voice");
        check(Math.abs(lastGain[0] - LiveMix.listenGain(25)) < 0.001, "volume change applied live (25 -> x" + lastGain[0] + ")");
        p1.setListen(false, null);
        at(23);
        long bl = p1.audioBlocks();
        at(26);
        check(p1.audioBlocks() == bl, "Listen Mode off: no more channel audio (" + bl + " blocks)");

        // Mic Talk-Through, nothing playing: the test mic makes 660 Hz for 6 s
        Thread micThread = null;
        final boolean[] micRun = {false};
        Runnable micFeed = () -> {
            long st = System.currentTimeMillis();
            long ph = 0;
            for (int k = 0; micRun[0]; k++) {
                short[] blk = new short[960];   // 20 ms mono, like AudioRecord would give
                for (int i = 0; i < blk.length; i++, ph++) blk[i] = (short) (6000 * Math.sin(2 * Math.PI * 660 * ph / 48000.0));
                p1.micPcm(blk, blk.length, 1);
                long w = st + (k + 1) * 20L - System.currentTimeMillis();
                if (w > 0) try { Thread.sleep(w); } catch (InterruptedException e) { return; }
            }
        };
        p1.setMicGain(100);
        p1.setMic(true);
        micRun[0] = true;
        micThread = new Thread(micFeed);
        micThread.start();
        p("MIC on 660 Hz, gain 100, nothing playing");
        at(32);
        micRun[0] = false;
        p1.setMic(false);
        p("MIC off");

        at(50);
        p1.setMicGain(200);
        p1.setMic(true);
        micRun[0] = true;
        micThread = new Thread(micFeed);
        micThread.start();
        p("MIC on 660 Hz, gain 200, over the music");
        at(56);
        micRun[0] = false;
        p1.setMic(false);
        p("MIC off");

        // Full Server View
        at(60);
        p1.announceEvents = true;
        List<Premium.Node> tree = p1.tree();
        dump(tree);
        int u1 = findUser(tree, "u1"), tester = findUser(tree, "Tester");
        check(!tree.isEmpty() && tree.get(0).channel && u1 > 0 && tester > 0, "server tree lists channels and users (u1=" + u1 + ", Tester=" + tester + ")");
        boolean botMarked = false;
        for (Premium.Node n : tree) if (n.channel && n.label.contains("(bot is here)")) botMarked = true;
        check(botMarked, "the bot's channel is marked \"(bot is here)\"");
        List<String[]> paths = p1.channelPaths();
        int lounge = 0, lobby = 0, root = 0;
        for (String[] pa : paths) {
            p("PATH " + pa[0] + " " + pa[1]);
            if (pa[1].equalsIgnoreCase("/Lounge/")) lounge = Integer.parseInt(pa[0]);
            if (pa[1].equalsIgnoreCase("/Lobby/")) lobby = Integer.parseInt(pa[0]);
            if (pa[1].equals("/")) root = Integer.parseInt(pa[0]);
        }
        final int fu1 = u1, flounge = lounge, froot = root, flobby = lobby, ftester = tester;
        String[] r = act("move u1 to /Lounge/", rr -> p1.move(fu1, flounge, rr));
        Thread.sleep(800);
        tree = p1.tree();
        check("true".equals(r[0]) && "Lounge".equals(chanOf(tree, u1)), "Move to Another Channel: u1 is in Lounge");
        r = act("move u1 back to root", rr -> p1.move(fu1, froot, rr));
        Thread.sleep(800);
        r = act("unsubscribe u1 voice", rr -> p1.toggleVoice(fu1, rr));
        check("true".equals(r[0]) && p1.voiceUnsubscribed(u1), "Unsubscribe Voice");
        r = act("subscribe u1 voice again", rr -> p1.toggleVoice(fu1, rr));
        check("true".equals(r[0]) && !p1.voiceUnsubscribed(u1), "Subscribe Voice again");
        r = act("PM u1", rr -> p1.sendPm("u1", "hello from the server view", rr));
        check("true".equals(r[0]), "PM to u1 sent");
        r = act("PM nobody", rr -> p1.sendPm("nosuchperson", "hi", rr));
        check("false".equals(r[0]) && r[1].startsWith("Could not find"), "PM to an unknown name refused");
        r = act("channel message (blank To)", rr -> p1.sendPm("", "hello channel from the server view", rr));
        check("true".equals(r[0]), "blank To sends to the bot's channel");
        r = act("broadcast", rr -> p1.broadcast("Server view broadcast test", rr));
        check("true".equals(r[0]), "Broadcast Message");
        r = act("jail u1 1 min", rr -> p1.jail(fu1, 1, "server view test", rr));
        Thread.sleep(1500);
        List<String[]> jl = p1.jailed();
        for (String[] j : jl) p("JAILED " + j[0] + " | " + j[1]);
        check(jl.size() == 1 && jl.get(0)[1].startsWith("u1"), "Jail...: u1 is in the jail list");
        final String key = jl.isEmpty() ? "" : jl.get(0)[0];
        r = act("release u1", rr -> p1.release(key, rr));
        Thread.sleep(1500);
        check("true".equals(r[0]) && p1.jailed().isEmpty(), "Release...: jail list empty");
        r = act("join /Lobby/", rr -> p1.join(flobby, "", rr));
        Thread.sleep(1000);
        tree = p1.tree();
        String botIn = null;
        for (Premium.Node n : tree) if (n.channel && n.label.contains("(bot is here)")) botIn = n.name;
        check("true".equals(r[0]) && "Lobby".equals(botIn), "Join This Channel: bot is in Lobby");
        r = act("follow Tester", rr -> p1.toggleFollow(ftester, rr));
        Thread.sleep(2500);
        tree = p1.tree();
        botIn = null;
        for (Premium.Node n : tree) if (n.channel && n.label.contains("(bot is here)")) botIn = n.name;
        check(p1.isFollowing(tester) && chanOf(tree, tester) != null && chanOf(tree, tester).equals(botIn), "Follow This User: bot went back to Tester's channel (" + botIn + ")");
        r = act("stop following Tester", rr -> p1.toggleFollow(ftester, rr));
        check(!p1.isFollowing(tester), "Stop Following");
        java.io.File up = new java.io.File("/tmp/pv-upload-test-" + System.currentTimeMillis() + ".txt");
        java.nio.file.Files.write(up.toPath(), "server view upload test\n".getBytes(StandardCharsets.UTF_8));
        r = act("upload file", rr -> p1.upload(up, rr));
        check("true".equals(r[0]), "Upload File...");
        check(!p1.pmHistory().isEmpty(), "PM history has " + p1.pmHistory().size() + " line(s): " + p1.pmHistory());

        // Merge Server (0.22: Python's messages, per-bridge volume and mute)
        at(80);
        String e1 = Premium.startBridge(b1, b1);
        check("Select TWO different servers.".equals(e1), "bridge to the same server refused: " + e1);
        p1.setListen(true, sink);
        String e2 = Premium.startBridge(b1, b2);
        check(e2 != null && e2.startsWith("One of the servers is in Listen Mode"), "bridge refused while Listen Mode is on: " + e2);
        p1.setListen(false, null);
        String err = Premium.startBridge(b1, b2);
        check(err == null && p1.bridged() && p2.bridged(), "Merge Server started (" + err + "): " + Premium.bridgedMessage(b1, b2));
        check(p1.bridgeVolume() == 20 && p2.bridgeVolume() == 20, "new bridge starts at volume 20 on both sides");
        String e3 = Premium.startBridge(b1, b2);
        check("One of the servers is already bridged to another server. Unbridge that one first.".equals(e3), "same servers bridged twice refused: " + e3);
        String e4 = Premium.startBridge(b2, b1);
        check(e4 != null && !p1.bridgePartnerName().isEmpty(), "B to A while bridged refused: " + e4);
        check(p1.setListen(true, sink) != null, "Listen Mode refused while bridged");
        at(97);
        p1.setBridgeVolume(40);
        check(p1.bridgeVolume() == 40 && p2.bridgeVolume() == 40, "Bridge volume 40 on both sides");
        p("BRIDGE volume 40");
        at(103);
        check(p2.toggleBridgeMute() == null && p1.bridgeMuted() && p2.bridgeMuted() && p1.bridgeVolume() == 1, "Mute Bridge on both sides (volume shows 1, like Python)");
        p("BRIDGE muted");
        at(110);
        check(p1.toggleBridgeMute() == null && !p1.bridgeMuted() && !p2.bridgeMuted() && p2.bridgeVolume() == 40, "Unmute: volume back to 40");
        p("BRIDGE unmuted");
        at(116);
        check(p2.stopBridge() == null, "Stop Bridge from Server B's side");
        check(!p1.bridged() && !p2.bridged(), "Merge Server stopped on both");
        String e5 = p1.stopBridge();
        check("There's no active bridge here.".equals(e5), "Stop Bridge with no bridge: " + e5);
        p("BRIDGE stopped");
        at(122);
        r = act("kick u1 from channel", rr -> p1.kickFromChannel(fu1, rr));
        check("true".equals(r[0]), "Kick From Channel");
        at(125);
        p("RESULT " + pass + " passed, " + fail + " failed (audio checks for mic and bridge are done from the recordings)");
        b1.shutdown();
        b2.shutdown();
        Thread.sleep(1500);
        System.exit(0);
    }
}
