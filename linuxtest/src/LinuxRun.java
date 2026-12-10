import com.parekoy.bot.BotConfig;
import com.parekoy.bot.ParekoyBot;
import com.parekoy.bot.Platform;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Runs the Android bot core on desktop Linux, with yt-dlp and ffmpeg from PATH. */
public class LinuxRun {
    /** 0.6 tests: run this yt-dlp file (like the phone does) instead of yt-dlp from PATH. */
    static final String YTFILE = System.getProperty("ytdlpfile", "");
    static final String COOKIES = System.getProperty("cookies", "");   // 0.26 tests: -Dcookies=/path/cookies.txt
    static final String RESUME = System.getProperty("resume", "");
    static int resumeWrites;
    static void resumeWrite(String ext, String text) {
        if (RESUME.isEmpty()) return;
        java.io.File f = new java.io.File(RESUME + ext);
        try {
            if (text == null) f.delete();
            else java.nio.file.Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
            resumeWrites++;
            if (ext.startsWith(".queue")) System.out.println("RESUME wrote queue: " + (text == null ? "none" : text.length() + " chars"));
        } catch (IOException e) { System.out.println("RESUME write failed " + e); }
    }
    static String resumeRead(String ext) {
        try { return new String(java.nio.file.Files.readAllBytes(new java.io.File(RESUME + ext).toPath()), StandardCharsets.UTF_8); }
        catch (IOException e) { return ""; }
    }
    public static void main(String[] a) throws Exception {
        BotConfig c0 = new BotConfig();
        BotConfig c = c0;
        c.host = a[0];
        c.tcpPort = c.udpPort = Integer.parseInt(a[1]);
        c.username = a[2];
        c.password = a[3];
        c.nickname = a.length > 4 ? a[4] : "Parekoy";
        c.channel = a.length > 5 ? a[5] : "/";
        // 1.4 tests: MOTD=text, PXY=type,host,port[,user,pass]
        if (System.getenv("MOTD") != null) c.motd = System.getenv("MOTD");
        if (System.getenv("PXY") != null) {
            String[] q = System.getenv("PXY").split(",", -1);
            com.parekoy.bot.ProxyBridge.log = s -> System.out.println("[proxy] " + s);
            com.parekoy.bot.ProxyBridge.configure(new com.parekoy.bot.ProxyBridge.Settings(true, q[0], q[1], Integer.parseInt(q[2]),
                    q.length > 3 ? q[3] : "", q.length > 4 ? q[4] : ""));
            System.out.println("PROXYTEST " + com.parekoy.bot.ProxyBridge.test(com.parekoy.bot.ProxyBridge.settings()));
        }
        if (System.getenv("AHBASE") != null) com.parekoy.bot.Ahangify.base = System.getenv("AHBASE");
        if (System.getenv("AHLOGIN") != null) {
            String[] q = System.getenv("AHLOGIN").split(",", 2);
            for (String[] t : new String[][]{{q[0], "wrong"}, {q[0], q[1]}}) {
                try { System.out.println("AHSIGNIN " + t[1].equals("wrong") + " -> ok: " + com.parekoy.bot.Ahangify.signIn(t[0], t[1])); }
                catch (Exception e) { System.out.println("AHSIGNIN " + t[1].equals("wrong") + " -> " + e.getMessage()); }
            }
        }
        String via = System.getProperty("via", "");
        if (!via.isEmpty()) {
            // Go through the app's own saved-server code, the way the phone does.
            com.parekoy.android.ServerProfile sp;
            if (via.equals("fresh")) {
                // Add New Server: the form starts from a new profile; the user fills in the rest and
                // leaves the Channel box as the form shows it (ServerEditActivity saves it trimmed).
                sp = new com.parekoy.android.ServerProfile();
                System.out.println("PROFILE fresh form Channel box: \"" + sp.channel + "\"");
                sp.host = c.host; sp.tcpPort = sp.udpPort = c.tcpPort;
                sp.username = c.username; sp.password = c.password; sp.nickname = c.nickname;
                sp.channel = sp.channel.trim();
            } else {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("host", c.host); o.put("tcpPort", c.tcpPort); o.put("udpPort", c.tcpPort);
                o.put("username", c.username); o.put("password", c.password); o.put("nickname", c.nickname);
                o.put("channel", via.equals("legacy04") ? "/" : "");   // a server saved by 0.4
                sp = com.parekoy.android.ServerProfile.fromJson(o);
                System.out.println("PROFILE saved by 0.4 with channel \"" + o.getString("channel") + "\" loads as \"" + sp.channel + "\"");
            }
            // saved, loaded again, started
            sp = com.parekoy.android.ServerProfile.fromJson(new org.json.JSONObject(sp.toJson().toString()));
            BotConfig pc = sp.toConfig();
            pc.autoplay = c.autoplay;
            pc.ytm = pc.ytm || c.ytm;
            if (c.motd != null && !c.motd.isEmpty()) pc.motd = c.motd;
            c = pc;
            System.out.println("PROFILE bot gets channel \"" + c.channel + "\"");
        }
        // 0.8: -Dprofile=<file>: the server is a saved ServerProfile (JSON, as the app stores it);
        // v saves its volume there, and the next run starts from it, like Stop/Start on the phone.
        final String profFile = System.getProperty("profile", "");
        final com.parekoy.android.ServerProfile[] prof = new com.parekoy.android.ServerProfile[1];
        if (!profFile.isEmpty()) {
            java.io.File pfile = new java.io.File(profFile);
            com.parekoy.android.ServerProfile sp;
            if (pfile.exists()) {
                sp = com.parekoy.android.ServerProfile.fromJson(new org.json.JSONObject(
                        new String(java.nio.file.Files.readAllBytes(pfile.toPath()), StandardCharsets.UTF_8)));
                System.out.println("PROFILE loaded from " + profFile + ": volume " + sp.volume);
            } else {
                sp = new com.parekoy.android.ServerProfile();
                sp.host = c.host; sp.tcpPort = sp.udpPort = c.tcpPort;
                sp.username = c.username; sp.password = c.password; sp.nickname = c.nickname;
                sp.channel = c.channel;
                java.nio.file.Files.write(pfile.toPath(), sp.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                System.out.println("PROFILE new, volume " + sp.volume);
            }
            prof[0] = sp;
            BotConfig pc = sp.toConfig();
            pc.autoplay = c.autoplay;
            pc.ytm = pc.ytm || c.ytm;
            if (c.motd != null && !c.motd.isEmpty()) pc.motd = c.motd;
            c = pc;
            System.out.println("PROFILE bot starts at volume " + c.volume);
        }
        int seconds = a.length > 6 ? Integer.parseInt(a[6]) : 120;
        c.autoplay = Boolean.getBoolean("autoplay");
        c.ytm = Boolean.getBoolean("ytm");
        // 0.7: Bot admins box, saved status, gender
        for (String ad : System.getProperty("admins", "").split(",")) if (!ad.trim().isEmpty()) c.admins.add(ad.trim());
        c.status = System.getProperty("status", c.status);
        c.language = System.getProperty("lang", "");   // 1.9: -Dlang=fa (else the JVM locale, like the phone)
        c.statusMode = Integer.getInteger("statusMode", c.statusMode);
        final boolean noWorker = Boolean.getBoolean("noworker");
        // 0.12: -Dleveling=false plays without loudnorm (for exact equalizer measurements)
        if (System.getProperty("leveling") != null) c.audioLeveling = Boolean.getBoolean("leveling");
        // 0.12: -Deq=<file>: the equalizer settings, as the app saves them (Python's global_settings keys).
        // Loaded at start like the app does; the file is watched, and every change goes to the bot at once,
        // like moving a slider on the Setup Equalizer screen.
        final String eqFile = System.getProperty("eq", "");
        if (!eqFile.isEmpty()) {
            final java.io.File ef = new java.io.File(eqFile);
            final long[] seen = {-1};
            final Runnable load = () -> {
                try {
                    if (!ef.exists() || ef.lastModified() == seen[0]) return;
                    seen[0] = ef.lastModified();
                    String txt = new String(java.nio.file.Files.readAllBytes(ef.toPath()), StandardCharsets.UTF_8);
                    com.parekoy.bot.Equalizer.Settings es = com.parekoy.bot.Equalizer.Settings.fromJson(txt);
                    com.parekoy.bot.Equalizer.set(es);
                    System.out.println(new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + " EQ set: "
                            + com.parekoy.bot.Equalizer.describe(es));
                } catch (Exception e) { System.out.println("EQ file: " + e); }
            };
            load.run();
            Thread w = new Thread(() -> {
                while (true) {
                    try { Thread.sleep(100); } catch (InterruptedException e) { return; }
                    load.run();
                }
            });
            w.setDaemon(true);
            w.start();
        }
        Platform pf = new Platform() {
            final SimpleDateFormat f = new SimpleDateFormat("HH:mm:ss.SSS");
            public Result runYtDlp(List<String> args) throws Exception {
                List<String> cmd = new ArrayList<>();
                if (!YTFILE.isEmpty()) { cmd.add("python3"); cmd.add(YTFILE); } else cmd.add("yt-dlp");
                cmd.add("--cache-dir");
                cmd.add("/tmp/parekoy-ytcache");
                String px = com.parekoy.bot.ProxyBridge.localUrl();
                if (!px.isEmpty()) { cmd.add("--proxy"); cmd.add(px); }
                cmd.addAll(args);
                Process p = new ProcessBuilder(cmd).start();
                ByteArrayOutputStream err = new ByteArrayOutputStream();
                Thread t = new Thread(() -> copy(p.getErrorStream(), err));
                t.start();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                copy(p.getInputStream(), out);
                int code = p.waitFor();
                t.join();
                return new Result(code, out.toString("UTF-8"), err.toString("UTF-8"));
            }
            public Process startYtWorker(String script) throws IOException {
                if (noWorker) return null;
                java.io.File f = new java.io.File("/tmp/parekoy-ytworker.py");
                java.nio.file.Files.write(f.toPath(), script.getBytes(StandardCharsets.UTF_8));
                List<String> cmd = new ArrayList<>(java.util.Arrays.asList(
                        "python3", f.getPath(), YTFILE.isEmpty() ? "-" : YTFILE, "--cache-dir", "/tmp/parekoy-ytcache"));
                ProcessBuilder wpb = new ProcessBuilder(cmd);
                if (!COOKIES.isEmpty()) wpb.environment().put("PAREKOY_COOKIES", COOKIES);
                wpb.environment().put("PAREKOY_PROXY", com.parekoy.bot.ProxyBridge.localUrl());
                return wpb.start();
            }
            public java.io.File cookiesFile() { return COOKIES.isEmpty() ? null : new java.io.File(COOKIES);
            }
            public void saveAutoplay(boolean on) { log("(saved autoplay=" + on + ")"); }
            // 1.1: -Dresume=<prefix>: the resume point goes to <prefix>.song.json / .queue.json, as BgStore does
            public void saveResume(String st) { resumeWrite(".song.json", st); }
            public void saveResumeQueue(String q) { resumeWrite(".queue.json", q); }
            public void saveYtm(boolean on) { log("(saved ytm=" + on + ")"); }
            public void saveStatus(String st) { log("(saved status=\"" + st + "\")"); }
            public void saveVolume(int v) {
                log("(saved volume=" + v + ")");
                if (prof[0] == null) return;
                try {
                    // the same as BotManager's volume event: load, change, store
                    java.io.File pfile = new java.io.File(profFile);
                    com.parekoy.android.ServerProfile saved = com.parekoy.android.ServerProfile.fromJson(new org.json.JSONObject(
                            new String(java.nio.file.Files.readAllBytes(pfile.toPath()), StandardCharsets.UTF_8)));
                    saved.volume = v;
                    java.nio.file.Files.write(pfile.toPath(), saved.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                } catch (Exception e) { log("(profile save failed " + e + ")"); }
            }
            public void saveCrossfade(double v) {
                log("(saved crossfade=" + v + ")");
                if (prof[0] == null) return;
                try {
                    java.io.File pfile = new java.io.File(profFile);
                    com.parekoy.android.ServerProfile saved = com.parekoy.android.ServerProfile.fromJson(new org.json.JSONObject(
                            new String(java.nio.file.Files.readAllBytes(pfile.toPath()), StandardCharsets.UTF_8)));
                    saved.crossfade = v;
                    java.nio.file.Files.write(pfile.toPath(), saved.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                } catch (Exception e) { log("(profile save failed " + e + ")"); }
            }
            public Process startFfmpeg(List<String> args) throws IOException {
                List<String> cmd = new ArrayList<>();
                cmd.add(System.getProperty("ffmpeg", "ffmpeg")); // 0.23: -Dffmpeg=/tmp/aff.sh runs the phone's ffmpeg
                cmd.addAll(args);
                return new ProcessBuilder(cmd).start();
            }
            public synchronized void log(String line) { System.out.println(f.format(new Date()) + " LOG " + line); }
            public void quitApp() {
                // 0.24 qq: the Android app closes here; the test prints it and ends
                System.out.println(f.format(new Date()) + " QUIT_APP");
                System.out.println("EXIT");
                System.exit(0);
            }
            public synchronized void onState(String s) { System.out.println(f.format(new Date()) + " STATE " + s); }
        };
        if (!RESUME.isEmpty()) {
            c.resumeState = resumeRead(".song.json");
            c.resumeQueue = resumeRead(".queue.json");
            System.out.println("RESUME song " + c.resumeState.length() + " chars, queue " + c.resumeQueue.length() + " chars");
        }
        ParekoyBot bot = new ParekoyBot(c, pf);
        Thread t = new Thread(bot, "bot");
        t.start();
        int updateAt = Integer.getInteger("updateAt", -1);
        if (updateAt >= 0 && !YTFILE.isEmpty()) {
            // 0.6: the Update yt-dlp button, while the bot runs
            new Thread(() -> {
                try {
                    Thread.sleep(updateAt * 1000L);
                    pf.log("TEST pressing Update yt-dlp");
                    com.parekoy.bot.YtDlpUpdater.Outcome o = com.parekoy.bot.YtDlpUpdater.update(new java.io.File(YTFILE), file -> {
                        Process p = new ProcessBuilder("python3", file.getAbsolutePath(), "--version").redirectErrorStream(true).start();
                        String out = new String(p.getInputStream().readAllBytes()).trim();
                        p.waitFor();
                        return out;
                    });
                    pf.log("TEST update: " + o.kind + " | " + o.message());
                    if (o.kind == com.parekoy.bot.YtDlpUpdater.Kind.UPDATED) {
                        pf.log("TEST worker restarted: " + ParekoyBot.restartYtWorker());
                    }
                } catch (Exception e) { pf.log("TEST update error " + e); }
            }).start();
        }
        Thread.sleep(seconds * 1000L);
        bot.shutdown();
        t.join(10000);
        System.out.println("EXIT");
        System.exit(0);
    }

    static void copy(InputStream in, ByteArrayOutputStream out) {
        byte[] b = new byte[8192];
        int n;
        try { while ((n = in.read(b)) > 0) out.write(b, 0, n); } catch (IOException ignored) { }
    }
}
