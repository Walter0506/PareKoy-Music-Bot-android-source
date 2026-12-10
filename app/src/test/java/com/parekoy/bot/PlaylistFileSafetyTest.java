package com.parekoy.bot;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** 1.9.18: a playlist file that can't be read is never written over, and both known keys are read. */
public class PlaylistFileSafetyTest {

    private static File dir() throws Exception {
        File d = Files.createTempDirectory("pl").toFile();
        return d;
    }

    @Test public void brokenFileIsLeftAloneAndTheReasonIsGiven() throws Exception {
        File d = dir();
        File f = new File(d, "road trip.json");
        String broken = "{\"name\": \"road trip\", \"items\": [ {\"title\": \"one\"";
        Files.write(f.toPath(), broken.getBytes(StandardCharsets.UTF_8));
        Playlists pl = new Playlists(d);

        assertEquals("a broken file reads as empty", 0, pl.load("road trip").size());
        String why = pl.add("road trip", "Song", "https://example/1", "youtube", 1);
        assertNotNull("adding must report a problem, not silently succeed", why);
        assertTrue("the reason names the file: " + why, why.contains("road trip.json"));
        assertEquals("the file must be untouched", broken, new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
    }

    @Test public void playlistWithTheSongsUnderAnotherKeyKeepsThem() throws Exception {
        File d = dir();
        File f = new File(d, "hits.json");
        Files.write(f.toPath(), ("{\"name\": \"hits\", \"songs\": [{\"title\": \"One\", \"url\": \"https://example/1\"},"
                + "{\"title\": \"Two\", \"url\": \"https://example/2\"}]}").getBytes(StandardCharsets.UTF_8));
        Playlists pl = new Playlists(d);

        assertEquals("1.9.22: a songs key must be read too", 2, pl.load("hits").size());
        assertEquals("One", Json.str(pl.load("hits").get(0), "title"));
        assertNull(pl.add("hits", "Three", "https://example/3", "youtube", 3));
        assertEquals("the two songs survive the add", 3, pl.load("hits").size());
    }

    @Test public void playlistCopiedFromThePcWithTheTracksKeyKeepsItsSongs() throws Exception {
        File d = dir();
        File f = new File(d, "opm.json");
        Files.write(f.toPath(), ("{\"name\": \"opm\", \"tracks\": [{\"title\": \"A Song\", \"url\": \"https://example/a\"}]}")
                .getBytes(StandardCharsets.UTF_8));
        Playlists pl = new Playlists(d);

        assertEquals("the tracks key must be read", 1, pl.load("opm").size());
        assertEquals("A Song", Json.str(pl.load("opm").get(0), "title"));
        assertNull(pl.add("opm", "Another Song", "https://example/b", "youtube", 2));
        assertEquals("both songs survive the add", 2, pl.load("opm").size());
    }

    @Test public void unknownOrMixedPlaylistFormatIsNotOverwritten() throws Exception {
        File d = dir();
        File f = new File(d, "mine.json");
        Playlists pl = new Playlists(d);
        for (String body : new String[]{"{\"songs\":[]}", "{\"items\":[{\"title\":\"A Song\"}, null]}"}) {
            byte[] original = body.getBytes(StandardCharsets.UTF_8);
            Files.write(f.toPath(), original);
            assertNotNull(pl.add("mine", "Another Song", "https://example/b", "youtube", 2));
            assertArrayEquals(original, Files.readAllBytes(f.toPath()));
        }
        assertEquals("valid entries can still be read", 1, pl.load("mine").size());
    }

    @Test public void editRefusesToOverwriteAnExternalChangeAfterLoad() throws Exception {
        File d = dir();
        Playlists pl = new Playlists(d);
        assertNull(pl.create("mine"));
        File file = pl.path("mine");
        byte[] replacement = "[{\"title\":\"New from PC\"}]".getBytes(StandardCharsets.UTF_8);
        java.util.List<String[]> items = new java.util.AbstractList<String[]>() {
            @Override public int size() { return 1; }
            @Override public String[] get(int index) {
                try { Files.write(file.toPath(), replacement); }
                catch (java.io.IOException e) { throw new AssertionError(e); }
                return new String[]{"https://example/a", "Imported"};
            }
        };
        try {
            pl.addAll("mine", items, "youtube", "tester");
            fail("The playlist changed after it was read");
        } catch (java.io.IOException e) { assertTrue(e.getMessage().contains("changed while")); }
        assertArrayEquals(replacement, Files.readAllBytes(file.toPath()));
    }

    @Test public void aNormalPlaylistStillRoundTrips() throws Exception {
        File d = dir();
        Playlists pl = new Playlists(d);
        assertNull(pl.create("mine"));
        assertNull(pl.add("mine", "Song One", "https://example/1", "youtube", 1));
        assertNull(pl.add("mine", "Song Two", "https://example/2", "youtube", 1));
        assertEquals(2, pl.load("mine").size());
        assertTrue(pl.add("mine", "Song One", "https://example/1", "youtube", 1).contains("Already in"));
        assertEquals("Song One", Json.str(pl.remove("mine", 0), "title"));
        assertEquals(1, pl.load("mine").size());
    }
}
