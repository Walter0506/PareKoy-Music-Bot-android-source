import com.parekoy.bot.Wattpad;
import java.io.File;

/** 0.13 test: java WpBuild <url> <txt|epub> <images true|false> <outdir> builds one book like wp does. */
public class WpBuild {
    public static void main(String[] a) throws Exception {
        long t = System.currentTimeMillis();
        Wattpad.Result r = Wattpad.build(a[0], a[1], Boolean.parseBoolean(a[2]), new File(a[3]), System.out::println);
        System.out.println("OK " + r.fileName + " parts=" + r.parts + " images=" + r.images + " bytes=" + r.file.length()
                + " ms=" + (System.currentTimeMillis() - t));
    }
}
