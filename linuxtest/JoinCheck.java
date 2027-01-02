package com.parekoy.bot;

import java.io.*;
import java.util.*;

/**
 * 2.20.17: reproduces one join on the real player, with the server's own crossfade and beat match.
 * This is how the "beat matching does nothing" report was pinned down: two 30 s click tracks (120
 * BPM then 118), crossfade 8, beat match on, and the queue path (nearEnd -> crossfadeTo), which is
 * the path a song reaches by playing in order.
 *
 *   javac -encoding UTF-8 -sourcepath linuxtest/stub:core/src/main/java -d /tmp/join/out linuxtest/JoinCheck.java
 *   java -cp /tmp/join/out com.parekoy.bot.JoinCheck /tmp/a120.wav /tmp/c118.wav 8 on 40 30
 *
 * Before 2.20.17 it printed "Tempo match skipped: 100 BPM against 60 BPM ..." - the 120 BPM song was
 * read as 60, so every tempo match gave up. Now it prints "Tempo match: ... at 118 BPM synced to
 * 120 BPM (1.9 percent faster) and stays there, beat-matched join, 1.0 s overlap".
 */
public class JoinCheck {

    static final StringBuffer logs = new StringBuffer();
    static OutputStream pcm;

    public static void main(String[] a) throws Exception {
        final String f1 = a[0], f2 = a[1];
        final double cf = Double.parseDouble(a[2]);
        final boolean bm = a[3].equals("on");
        final int runSeconds = a.length > 4 ? Integer.parseInt(a[4]) : 30;
        final double dur = a.length > 5 ? Double.parseDouble(a[5]) : 14;
        pcm = new BufferedOutputStream(new FileOutputStream("/tmp/join/out.pcm"));

        Platform pf = new Platform() {
            public Platform.Result runYtDlp(List<String> args) { return new Platform.Result(1, "", "no yt-dlp in this check"); }
            public Process startYtWorker(String script) { return null; }
            public Process startFfmpeg(List<String> args) throws IOException {
                List<String> cmd = new ArrayList<>();
                cmd.add(System.getenv().getOrDefault("FFMPEG", "/opt/instinct/media/bin/ffmpeg"));
                cmd.addAll(args);
                return new ProcessBuilder(cmd).redirectErrorStream(false).start();
            }
            public void log(String line) { logs.append(line).append('\n'); System.out.println("LOG " + line); }
            public void onState(String state) { }
            public void ffmpegRun(long pid, String cmd, int exit, List<String> stderr) {
                System.out.println("FFMPEG pid=" + pid + " exit=" + exit + " cmd=" + cmd);
                for (String line : stderr) System.out.println("  ffmpeg: " + line);
            }
        };
        final Player[] pp = new Player[1];
        Player.Sink sink = new Player.Sink() {
            public boolean canTransmit() { return true; }
            public boolean insert(int streamId, byte[] pcmBytes, int frames) {
                try { pcm.write(pcmBytes, 0, frames * 4); } catch (IOException ignored) { }
                return true;
            }
            public void cut(int newStreamId) { }
        };
        final boolean[] asked = {false};
        Player.Listener l = new Player.Listener() {
            public void started(Player.Session s) { System.out.println("STARTED " + s.track.title); }
            public void ended(Player.Session s, String error) { System.out.println("ENDED " + s.track.title + " err=" + error); }
            public void nearEnd(Player.Session s, double remaining) {
                if (asked[0]) return;
                asked[0] = true;
                Player.Session in = pp[0].crossfadeTo(s, track(f2, dur));
                System.out.println("NEAREND remaining=" + String.format(java.util.Locale.ROOT, "%.2f", remaining)
                        + " next opened=" + (in != null));
            }
        };
        Player.noSoxr = true;   // this machine's ffmpeg has no soxr
        Player p = new Player(pf, sink, l);
        pp[0] = p;
        p.setCrossfade(cf);
        p.setBeatMatch(bm);
        System.out.println("server: crossfade=" + cf + " beatMatch=" + bm + " songLength=" + dur);
        p.play(track(f1, dur));
        long end = System.currentTimeMillis() + runSeconds * 1000L;
        while (System.currentTimeMillis() < end) Thread.sleep(500);
        System.out.println("--- player log ---");
        System.out.println(logs);
        try { p.stop(); } catch (Throwable ignored) { }
        pcm.close();
        System.out.println("audio written: " + new File("/tmp/join/out.pcm").length() + " bytes");
        System.exit(0);
    }

    static Track track(String path, double dur) {
        Track t = new Track();
        t.title = new File(path).getName();
        t.streamUrl = path;
        t.webpageUrl = path;
        t.duration = dur;
        return t;
    }
}
