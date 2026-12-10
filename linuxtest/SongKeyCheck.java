import com.parekoy.bot.SongKey;
import java.util.*;

/** 0.9 check: other uploads of a song that played match it by name; different songs don't. */
public class SongKeyCheck {
    public static void main(String[] a) {
        Set<String> played = new HashSet<>();
        played.addAll(SongKey.keys("Eraserheads - Ang Huling El Bimbo (Official Music Video)", "EraserheadsVEVO"));
        played.addAll(SongKey.keys("Walang Iba", "Ezra Band - Topic"));
        String[][] same = {
            {"Ang Huling El Bimbo - Eraserheads (Lyrics)", "Pinoy Lyrics Hub"},
            {"Eraserheads - Ang Huling El Bimbo [Lyric Video] HD", "Eraserheads"},
            {"ANG HULING EL BIMBO | Eraserheads | Audio", "Some Uploader"},
            {"Ezra Band - Walang Iba (Official Lyric Video)", "Ezra Band"},
            {"Walang Iba - Ezra Band (Lyrics)", "Music Lyrics PH"},
        };
        String[][] diff = {
            {"Eraserheads - Pare Ko (Official Music Video)", "EraserheadsVEVO"},
            {"Ezra Band - Sa Susunod Na Habang Buhay (Lyrics)", "Ezra Band"},
            {"Parokya Ni Edgar - Harana (Lyrics)", "Parokya Ni Edgar"},
        };
        int ok = 0, n = 0;
        for (String[] s : same) { n++; String k = SongKey.matchedKey(s[0], s[1], played); System.out.println((k != null ? "PASS skip  " : "FAIL keep  ") + s[0] + "  -> " + k); if (k != null) ok++; }
        for (String[] s : diff) { n++; String k = SongKey.matchedKey(s[0], s[1], played); System.out.println((k == null ? "PASS keep  " : "FAIL skip  ") + s[0] + "  -> " + k); if (k == null) ok++; }
        System.out.println(ok + "/" + n + " passed");
    }
}
