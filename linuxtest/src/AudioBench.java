import com.parekoy.bot.Equalizer;
import com.parekoy.bot.Platform;
import com.parekoy.bot.Player;
import com.parekoy.bot.Track;

import java.io.*;
import java.util.*;

/**
 * 1.6 audio bench: plays one file through the real Player (ffmpeg, EQ, volume, limiter) and writes
 * exactly what would be handed to TeamTalk (the 16-bit blocks given to Sink.insert) to a WAV file.
 * Compiles against any version's classes, so 1.5.1 and 1.6 are measured the same way.
 *
 * java AudioBench <in> <out.wav> <preset|Flat> <atmos 0/1> <volume>
 */
public class AudioBench {
    public static void main(String[] a) throws Exception {
        String in = a[0], out = a[1], preset = a[2];
        boolean atmos = a[3].equals("1");
        int vol = Integer.parseInt(a[4]);
        Equalizer.Settings s = new Equalizer.Settings();
        s.preset = preset;
        s.atmosEnabled = atmos;
        Equalizer.set(s);
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        final Object done = new Object();
        final boolean[] ended = {false};
        Platform pf = new Platform() {
            public Result runYtDlp(List<String> args) { throw new UnsupportedOperationException(); }
            public Process startYtWorker(String script) { throw new UnsupportedOperationException(); }
            public Process startFfmpeg(List<String> args) throws IOException {
                List<String> cmd = new ArrayList<>();
                cmd.add(System.getProperty("ffmpeg", "ffmpeg"));
                cmd.addAll(args);
                if (System.getProperty("showcmd") != null) System.err.println("FFMPEG " + cmd);
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectError(ProcessBuilder.Redirect.DISCARD);
                return pb.start();
            }
            public void log(String line) { if (System.getProperty("verbose") != null) System.err.println("LOG " + line); }
            public void onState(String st) { }
        };
        Player.Sink sink = new Player.Sink() {
            public boolean canTransmit() { return true; }
            public synchronized boolean insert(int id, byte[] b, int frames) { pcm.write(b, 0, frames * 4); return true; }
            public void cut(int id) { }
        };
        Player.Listener l = new Player.Listener() {
            public void started(Player.Session x) { }
            public void ended(Player.Session x, String err) {
                if (err != null) System.err.println("ended: " + err);
                synchronized (done) { ended[0] = true; done.notifyAll(); }
            }
        };
        Player p = new Player(pf, sink, l);
        p.setVolume(vol);
        if (a.length > 5 && a[5].equals("nolevel")) p.setLeveling(false);
        Track t = new Track();
        t.title = new File(in).getName();
        t.streamUrl = in;
        t.webpageUrl = in;
        long t0 = System.nanoTime();
        p.play(t);
        synchronized (done) { while (!ended[0]) done.wait(1000); }
        Thread.sleep(300);
        long cpu = java.lang.management.ManagementFactory.getThreadMXBean().isCurrentThreadCpuTimeSupported()
                ? ((com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean()).getProcessCpuTime() : -1;
        try { System.err.println("STATS " + Player.class.getMethod("limiterStats").invoke(p)); } catch (NoSuchMethodException e) { }
        System.err.println("JVMCPU_MS " + cpu / 1000000 + " WALL_MS " + (System.nanoTime() - t0) / 1000000);
        p.stop();
        writeWav(out, pcm.toByteArray());
        System.exit(0);
    }

    static void writeWav(String path, byte[] d) throws IOException {
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(path)))) {
            o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + d.length)); o.writeBytes("WAVE");
            o.writeBytes("fmt "); o.writeInt(Integer.reverseBytes(16)); o.writeShort(Short.reverseBytes((short) 1));
            o.writeShort(Short.reverseBytes((short) 2)); o.writeInt(Integer.reverseBytes(48000));
            o.writeInt(Integer.reverseBytes(48000 * 4)); o.writeShort(Short.reverseBytes((short) 4));
            o.writeShort(Short.reverseBytes((short) 16));
            o.writeBytes("data"); o.writeInt(Integer.reverseBytes(d.length)); o.write(d);
        }
    }
}
