import com.parekoy.bot.YtDlpUpdater;
import java.io.*;

/** Linux check of the Update yt-dlp logic: java UpdaterTest <yt-dlp file> */
public class UpdaterTest {
    public static void main(String[] a) throws Exception {
        File f = new File(a[0]);
        YtDlpUpdater.VersionReader r = file -> {
            Process p = new ProcessBuilder("python3", file.getAbsolutePath(), "--version").redirectErrorStream(true).start();
            String s = new String(p.getInputStream().readAllBytes()).trim();
            if (p.waitFor() != 0) throw new IOException("exit " + p.exitValue() + ": " + s);
            return s;
        };
        long t = System.currentTimeMillis();
        YtDlpUpdater.Outcome o = YtDlpUpdater.update(f, r);
        System.out.println(o.kind + " | " + o.message() + " | " + (System.currentTimeMillis() - t) + " ms");
        File[] left = f.getParentFile().listFiles();
        for (File x : left) System.out.println("  file: " + x.getName() + " " + x.length());
    }
}
