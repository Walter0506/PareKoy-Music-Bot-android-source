package com.parekoy.bot;

import java.nio.file.*;
import java.util.*;

/** 0.9 check on a real YouTube Mix (saved with yt-dlp): after the official uploads of
 *  "Alapaap" and "Magasin" played, autoplay skips their lyric versions in the Mix. */
public class MixSkipCheck {
    public static void main(String[] a) throws Exception {
        List<YouTube.MixEntry> list = new ArrayList<>();
        for (String line : Files.readAllLines(Paths.get(a[0]))) {
            String[] p = line.split("\t", -1);
            if (p.length >= 3) list.add(new YouTube.MixEntry(p[0], p[1], 0, p[2]));
        }
        Set<String> avoid = new HashSet<>(Arrays.asList("lajnSJZpI34", "officialAlapaapID", "officialMagasinID"));
        Set<String> keys = new HashSet<>();
        keys.addAll(SongKey.keys("Eraserheads - Ang Huling El Bimbo", "Eraserheads Official Channel"));
        keys.addAll(SongKey.keys("Eraserheads - Alapaap (Official Music Video)", "Eraserheads Official Channel"));
        keys.addAll(SongKey.keys("Magasin", "Eraserheads - Topic"));
        List<String> same = new ArrayList<>();
        Random rng = new Random(1);
        Set<String> picks = new TreeSet<>();
        for (int i = 0; i < 200; i++) {
            same.clear();
            YouTube.MixEntry e = ParekoyBot.choose(list, avoid, keys, rng, same);
            picks.add(e.title);
        }
        System.out.println("Mix songs: " + list.size());
        System.out.println("Skipped as already played (" + same.size() + "):");
        for (String s : same) System.out.println("  " + s);
        boolean bad = false;
        for (String t : picks) if (t.toLowerCase().contains("magasin") || t.toLowerCase().contains("alapaap") || t.toLowerCase().contains("el bimbo")) bad = true;
        System.out.println("Distinct picks in 200 tries: " + picks.size() + (bad ? "  FAIL: a played song came back" : "  PASS: none of them is a song that already played"));
    }
}
