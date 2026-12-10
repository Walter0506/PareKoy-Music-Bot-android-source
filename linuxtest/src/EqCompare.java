import com.parekoy.bot.Equalizer;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * 0.12 test: runs Parekoy's Java equalizer over a raw file (f32le, stereo, 48 kHz), the way Player does
 * (in blocks of 1920 frames), so the result can be compared with ffmpeg running Python's filter string.
 *
 *   java EqCompare filter <settings.json>            prints Python's filter string for the settings
 *   java EqCompare run <settings.json> <in> <out>    writes the processed audio
 */
public class EqCompare {
    public static void main(String[] a) throws Exception {
        Equalizer.Settings s = Equalizer.Settings.fromJson(new String(Files.readAllBytes(Paths.get(a[1])), "UTF-8"));
        if (a[0].equals("filter")) {
            System.out.println(Equalizer.filterString(s));
            return;
        }
        Equalizer.set(s);
        byte[] raw = Files.readAllBytes(Paths.get(a[2]));
        FloatBufferIO io = new FloatBufferIO(raw);
        Equalizer.Processor p = new Equalizer.Processor(48000);
        int frames = io.frames;
        float[] l = new float[1920], r = new float[1920];
        ByteBuffer out = ByteBuffer.allocate(frames * 8).order(ByteOrder.LITTLE_ENDIAN);
        long t0 = System.nanoTime();
        for (int off = 0; off < frames; off += 1920) {
            int n = Math.min(1920, frames - off);
            for (int i = 0; i < n; i++) { l[i] = io.get(off + i, 0); r[i] = io.get(off + i, 1); }
            p.process(l, r, n);
            for (int i = 0; i < n; i++) { out.putFloat(l[i]); out.putFloat(r[i]); }
        }
        long ns = System.nanoTime() - t0;
        Files.write(Paths.get(a[3]), out.array());
        System.err.printf("processed %.1f s of audio in %.1f ms%n", frames / 48000.0, ns / 1e6);
    }

    static final class FloatBufferIO {
        final ByteBuffer b;
        final int frames;
        FloatBufferIO(byte[] raw) {
            b = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
            frames = raw.length / 8;
        }
        float get(int frame, int ch) { return b.getFloat(frame * 8 + ch * 4); }
    }
}
