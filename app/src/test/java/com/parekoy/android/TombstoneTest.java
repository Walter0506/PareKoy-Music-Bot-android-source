package com.parekoy.android;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** 1.8: a native crash record (tombstone.proto) built the way Android writes it, read back. */
public class TombstoneTest {

    private static void varint(ByteArrayOutputStream o, long v) {
        while ((v & ~0x7fL) != 0) { o.write((int) ((v & 0x7f) | 0x80)); v >>>= 7; }
        o.write((int) v);
    }
    private static void key(ByteArrayOutputStream o, int f, int w) { varint(o, ((long) f << 3) | w); }
    private static void num(ByteArrayOutputStream o, int f, long v) { key(o, f, 0); varint(o, v); }
    private static void bytes(ByteArrayOutputStream o, int f, byte[] b) { key(o, f, 2); varint(o, b.length); o.write(b, 0, b.length); }
    private static void str(ByteArrayOutputStream o, int f, String s) { bytes(o, f, s.getBytes(StandardCharsets.UTF_8)); }

    private static byte[] frame(long pc, String file, String fn, long off) {
        ByteArrayOutputStream f = new ByteArrayOutputStream();
        num(f, 1, pc); num(f, 2, pc + 0x7000000000L); num(f, 3, 0x7fff0000L);
        if (fn != null) { str(f, 4, fn); num(f, 5, off); }
        str(f, 6, file); str(f, 8, "abcdef0123");
        return f.toByteArray();
    }

    @Test
    public void readsSignalThreadBacktraceAndLog() {
        ByteArrayOutputStream t = new ByteArrayOutputStream();
        num(t, 1, 3);   // arch arm64
        str(t, 2, "samsung/a04snnxx/a04s:14/UP1A.231005.007/A047FXXSFEZE2:user/release-keys");
        num(t, 5, 4242); num(t, 6, 4250); num(t, 7, 10234);
        str(t, 9, "com.parekoy.android");
        ByteArrayOutputStream sig = new ByteArrayOutputStream();
        num(sig, 1, 11); str(sig, 2, "SIGSEGV"); num(sig, 3, 1); str(sig, 4, "SEGV_MAPERR"); num(sig, 8, 1); num(sig, 9, 0x18);
        bytes(t, 10, sig.toByteArray());
        ByteArrayOutputStream cause = new ByteArrayOutputStream();
        str(cause, 1, "null pointer dereference");
        bytes(t, 15, cause.toByteArray());
        // the crashing thread
        ByteArrayOutputStream th = new ByteArrayOutputStream();
        num(th, 1, 4250); str(th, 2, "parekoy-out");
        ByteArrayOutputStream reg = new ByteArrayOutputStream(); str(reg, 1, "x0"); num(reg, 2, 0);
        bytes(th, 3, reg.toByteArray());
        bytes(th, 4, frame(0x1a2b3c, "/data/app/~~x==/com.parekoy.android-y==/lib/arm64/libTeamTalk5-jni.so", "Java_dk_bearware_TeamTalkBase_insertAudioBlock", 64));
        bytes(th, 4, frame(0x2b3c, "/apex/com.android.art/lib64/libart.so", "art_quick_generic_jni_trampoline", 148));
        bytes(th, 4, frame(0x99, "/system/lib64/libc.so", null, 0));
        ByteArrayOutputStream entry = new ByteArrayOutputStream();
        num(entry, 1, 4250); bytes(entry, 2, th.toByteArray());
        bytes(t, 16, entry.toByteArray());
        // another thread
        ByteArrayOutputStream th2 = new ByteArrayOutputStream();
        num(th2, 1, 4242); str(th2, 2, "main");
        bytes(th2, 4, frame(0x10, "/system/lib64/libc.so", "__epoll_pwait", 8));
        ByteArrayOutputStream e2 = new ByteArrayOutputStream();
        num(e2, 1, 4242); bytes(e2, 2, th2.toByteArray());
        bytes(t, 16, e2.toByteArray());
        // unknown fields are skipped
        num(t, 20, 999);
        bytes(t, 17, new byte[] {1, 2, 3});
        // the log
        ByteArrayOutputStream lm = new ByteArrayOutputStream();
        str(lm, 1, "11-12 11:40:21.123"); num(lm, 2, 4242); num(lm, 3, 4250); num(lm, 4, 6); str(lm, 5, "libc"); str(lm, 6, "Fatal signal 11 (SIGSEGV)");
        ByteArrayOutputStream lb = new ByteArrayOutputStream();
        str(lb, 1, "main"); bytes(lb, 2, lm.toByteArray());
        bytes(t, 18, lb.toByteArray());

        String out = Tombstone.describe(t.toByteArray(), 24);
        System.out.println(out);
        assertTrue(out, out.contains("Signal: SIGSEGV 11 (SEGV_MAPERR), fault address 0x18"));
        assertTrue(out, out.contains("Cause: null pointer dereference"));
        assertTrue(out, out.contains("Crashing thread: \"parekoy-out\" (tid 4250)"));
        assertTrue(out, out.contains("Crashed in: libTeamTalk5-jni.so (Java_dk_bearware_TeamTalkBase_insertAudioBlock)"));
        assertTrue(out, out.contains("#00 pc 001a2b3c  /data/app/~~x==/com.parekoy.android-y==/lib/arm64/libTeamTalk5-jni.so (Java_dk_bearware_TeamTalkBase_insertAudioBlock+64)"));
        assertTrue(out, out.contains("#02 pc 00000099  /system/lib64/libc.so"));
        assertTrue(out, out.contains("E libc: Fatal signal 11 (SIGSEGV)"));
    }

    @Test
    public void textRecordsPassThroughAndJunkIsSafe() {
        String txt = "*** *** *** *** ***\nsignal 11 (SIGSEGV), code 1 (SEGV_MAPERR)\n";
        assertTrue(Tombstone.describe(txt.getBytes(StandardCharsets.UTF_8), 24).contains("SIGSEGV"));
        String junk = Tombstone.describe(new byte[] {(byte) 0x82, (byte) 0xff, 0x01, 0x07}, 24);
        assertTrue(junk, junk.contains("couldn't be read") || junk.contains("Signal"));
    }
}
