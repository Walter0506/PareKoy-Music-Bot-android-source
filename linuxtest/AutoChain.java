package com.parekoy.bot;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 0.15: autoplay chains from real YouTube Mixes, without playing anything. For each seed search,
 *  "old" follows 0.14's rule (a random song from the first half of a 25-song Mix, seeded by the
 *  previous pick) and "new" follows 0.15's pickAutoplay (the same steps, in the same order).
 *  Prints the artist of every pick. Usage: AutoChain <picks> <old|new|both> <seed search>... */
public class AutoChain {
    static Platform pf = new Platform() {
        public Result runYtDlp(List<String> args) throws Exception {
            List<String> cmd = new ArrayList<>(); cmd.add("yt-dlp"); cmd.addAll(args);
            Process p = new ProcessBuilder(cmd).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            String err = new String(p.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
            return new Result(p.waitFor(), out, err);
        }
        public Process startYtWorker(String s) throws IOException { throw new IOException("no worker"); }
        public Process startFfmpeg(List<String> a) throws IOException { throw new IOException("no"); }
        public void log(String l) { }
        public void onState(String s) { }
    };

    public static void main(String[] a) throws Exception {
        int picks = Integer.parseInt(a[0]);
        String mode = a[1];
        for (int i = 2; i < a.length; i++) {
            List<YouTube.MixEntry> s = YouTube.searchList(pf, a[i], 1);
            YouTube.MixEntry first = s.get(0);
            if (!mode.equals("new")) run(first, picks, false, a[i]);
            if (!mode.equals("old")) run(first, picks, true, a[i]);
        }
    }

    static void run(YouTube.MixEntry first, int picks, boolean varied, String q) throws Exception {
        Random rng = new Random();
        Set<String> played = new LinkedHashSet<>();
        Set<String> keys = new HashSet<>();
        ArrayDeque<String> recentArtists = new ArrayDeque<>();
        LinkedHashMap<String, List<YouTube.MixEntry>> mixLists = new LinkedHashMap<>();
        YouTube.MixEntry cur = first;
        String fa = SongKey.artist(first.title, first.channel);
        System.out.println("=== " + (varied ? "0.15" : "0.14") + " autoplay, seed search \"" + q + "\"");
        System.out.println(" 0. " + first.title + " [" + first.channel + "]  -> artist: " + fa);
        Map<String, Integer> count = new LinkedHashMap<>();
        count.merge(fa, 1, Integer::sum);
        int longestRun = 1, run = 1; String prevA = fa;
        for (int n = 1; n <= picks; n++) {
            played.add(cur.id);
            keys.addAll(SongKey.keys(cur.title, cur.channel));
            String ca = SongKey.artist(cur.title, cur.channel);
            if (!ca.isEmpty()) { recentArtists.addLast(ca); while (recentArtists.size() > ParekoyBot.AUTO_ARTIST_MEMORY) recentArtists.removeFirst(); }
            Set<String> avoid = new HashSet<>(played);
            YouTube.MixEntry pick = null; String how = "";
            if (!varied) {
                List<YouTube.MixEntry> list = YouTube.mix(pf, cur.id);
                pick = ParekoyBot.choose(list, avoid, keys, rng, null); how = "Mix (first half)";
            } else {
                List<String> recent = new ArrayList<>(recentArtists);
                List<YouTube.MixEntry> list = mixLists.get(cur.id);
                if (list == null) list = YouTube.mix(pf, cur.id, ParekoyBot.AUTO_MIX_SIZE);
                List<List<YouTube.MixEntry>> older = new ArrayList<>();
                for (Map.Entry<String, List<YouTube.MixEntry>> me : mixLists.entrySet()) if (!me.getKey().equals(cur.id)) older.add(0, me.getValue());
                pick = ParekoyBot.chooseVaried(list, avoid, keys, recent, rng, null); how = "Mix";
                for (int i = 0; pick == null && i < older.size(); i++) { pick = ParekoyBot.chooseVaried(older.get(i), avoid, keys, recent, rng, null); how = "earlier Mix"; }
                if (pick == null) {
                    YouTube.MixEntry other = ParekoyBot.otherArtistSeed(list, recent, cur.id, rng);
                    if (other != null) { pick = ParekoyBot.chooseVaried(YouTube.mix(pf, other.id, ParekoyBot.AUTO_MIX_SIZE), avoid, keys, recent, rng, null); how = "Mix of another artist's song"; }
                }
                if (pick == null) { pick = ParekoyBot.choose(list, avoid, keys, rng, null); how = "last resort"; }
                mixLists.remove(cur.id); mixLists.put(cur.id, list);
                while (mixLists.size() > 4) mixLists.remove(mixLists.keySet().iterator().next());
            }
            if (pick == null) { System.out.println(n + ". (nothing left)"); break; }
            String pa = SongKey.artist(pick.title, pick.channel);
            System.out.printf("%2d. %s [%s]  -> artist: %s  (from %s)%n", n, pick.title, pick.channel, pa, how);
            String ck = pa; for (String have : count.keySet()) if (SongKey.sameArtist(have, pa)) { ck = have; break; }
            count.merge(ck, 1, Integer::sum);
            if (SongKey.sameArtist(pa, prevA)) { run++; longestRun = Math.max(longestRun, run); } else run = 1;
            prevA = pa;
            cur = pick;
        }
        int total = count.values().stream().mapToInt(Integer::intValue).sum();
        int max = Collections.max(count.values());
        String top = ""; for (Map.Entry<String,Integer> e : count.entrySet()) if (e.getValue() == max) { top = e.getKey(); break; }
        System.out.println("SUMMARY " + (varied ? "0.15" : "0.14") + " \"" + q + "\": " + total + " songs, " + count.size()
                + " different artists, most from one artist: " + max + " (" + top + "), seed artist " + count.entrySet().stream().filter(e -> SongKey.sameArtist(e.getKey(), fa)).mapToInt(Map.Entry::getValue).sum()
                + " time(s), longest run of one artist: " + longestRun);
        System.out.println();
    }
}
