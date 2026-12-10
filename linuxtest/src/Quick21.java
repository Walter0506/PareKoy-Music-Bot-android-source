import com.parekoy.bot.ParekoyBot;
import com.parekoy.bot.Premium;

/** 0.21 quick check: Listen Mode on one bot, prints the tone in each second it hears. Args: port hz secs */
public class Quick21 {
    public static void main(String[] a) throws Exception {
        PremiumTest.T0 = System.currentTimeMillis();
        int port = Integer.parseInt(a[0]);
        double hz = Double.parseDouble(a[1]);
        ParekoyBot b = PremiumTest.start("Q", port);
        final short[] buf = new short[48000 * 2 * 2];
        final int[] n = {0};
        Premium.PcmSink sink = (le16, ch, rate, gain) -> {
            synchronized (buf) {
                for (int i = 0; i + 1 < le16.length && n[0] < buf.length; i += 2)
                    buf[n[0]++] = (short) ((le16[i] & 0xff) | (le16[i + 1] << 8));
            }
        };
        Thread.sleep(3000);
        b.premium.setListen(true, sink);
        int secs = Integer.parseInt(a[2]);
        final boolean micTest = a.length > 3;
        if (micTest) {
            b.premium.setMic(true);
            new Thread(() -> {
                long st = System.currentTimeMillis(); long ph = 0;
                int nb = Integer.getInteger("micblocks", 250); long delay = Long.getLong("micdelay", 0); try { Thread.sleep(delay); } catch (InterruptedException e) { return; } st = System.currentTimeMillis(); PremiumTest.p("Q mic start");
                for (int k = 0; k < nb; k++) {
                    short[] blk = new short[960];
                    for (int i = 0; i < blk.length; i++, ph++) blk[i] = (short) (6000 * Math.sin(2 * Math.PI * 660 * ph / 48000.0));
                    b.premium.micPcm(blk, blk.length, 1);
                    long w = st + (k + 1) * 20L - System.currentTimeMillis();
                    if (w > 0) try { Thread.sleep(w); } catch (InterruptedException e) { return; }
                }
                PremiumTest.p("Q mic done");
            }).start();
        }
        for (int s = 0; s < secs; s++) {
            Thread.sleep(1000);
            synchronized (buf) { PremiumTest.p("Q 660 share " + String.format("%.3f", PremiumTest.tone(buf, n[0], 2, 660))); }
            synchronized (buf) {
                double peak = 0;
                for (int i = 0; i < n[0]; i++) peak = Math.max(peak, Math.abs(buf[i]));
                PremiumTest.p("Q second " + s + ": samples " + n[0] + " peak " + (int) peak + " tone " + String.format("%.3f", PremiumTest.tone(buf, n[0], 2, hz)) + " blocks " + b.premium.audioBlocks());
                n[0] = 0;
            }
        }
        b.shutdown();
        Thread.sleep(1000);
        System.exit(0);
    }
}
