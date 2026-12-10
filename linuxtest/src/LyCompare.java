import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.14: runs the app's lyrics code (com.parekoy.bot.Lyrics) on a list of queries and writes the
 * same JSON as lyrics_py.py, so the two can be compared. usage: LyCompare outDir query...
 */
public class LyCompare {
    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        Class<?> c = Class.forName("com.parekoy.bot.Lyrics");
        Method parse = c.getDeclaredMethod("parseArtistTitle", String.class);
        Method fetch = c.getDeclaredMethod("fetchAll", String.class, String.class, java.util.function.Consumer.class);
        parse.setAccessible(true);
        fetch.setAccessible(true);
        for (int i = 1; i < a.length; i++) {
            String q = a[i];
            String[] at = (String[]) parse.invoke(null, q);
            List<String> logs = new ArrayList<>();
            @SuppressWarnings("unchecked")
            List<String[]> found = (List<String[]>) fetch.invoke(null, at[0], at[1], (java.util.function.Consumer<String>) logs::add);
            StringBuilder b = new StringBuilder("{\"query\": ").append(js(q)).append(", \"artist\": ").append(js(at[0]))
                    .append(", \"title\": ").append(js(at[1])).append(", \"found\": [");
            for (int k = 0; k < found.size(); k++) {
                if (k > 0) b.append(", ");
                b.append('[').append(js(found.get(k)[0])).append(", ").append(js(found.get(k)[1])).append(']');
            }
            b.append("], \"logs\": [");
            for (int k = 0; k < logs.size(); k++) { if (k > 0) b.append(", "); b.append(js(logs.get(k))); }
            b.append("]}");
            Files.write(new File(out, String.format("java_%02d.json", i - 1)).toPath(), b.toString().getBytes(StandardCharsets.UTF_8));
            System.out.println("== " + q + " -> " + at[0] + " | " + at[1] + " : " + found.size() + " sources");
        }
    }

    static String js(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            if (ch == '"' || ch == '\\') b.append('\\').append(ch);
            else if (ch < 0x20) b.append(String.format("\\u%04x", (int) ch));
            else b.append(ch);
        }
        return b.append('"').toString();
    }
}
