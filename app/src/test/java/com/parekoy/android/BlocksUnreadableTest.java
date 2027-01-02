package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.parekoy.bot.Blocks;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * 2.20.21: a schedule file that could not be read used to come back as an empty list, and the
 * next save wrote that emptiness over the file - on Android 7 that meant a schedule wiped itself
 * the first time a block started. A file we cannot read must be left alone.
 */
public class BlocksUnreadableTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private String read(File f) throws Exception {
        byte[] b = new byte[(int) f.length()];
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            int n = in.read(b);
            return new String(b, 0, Math.max(n, 0), StandardCharsets.UTF_8);
        }
    }

    @Test public void aFileThatCannotBeParsedIsNotSavedOver() throws Exception {
        File f = tmp.newFile("schedule.json");
        String broken = "{\"blocks\": [ this is not json";
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(broken.getBytes(StandardCharsets.UTF_8)); }

        List<Blocks.Block> loaded = Blocks.load(f);
        assertTrue("nothing readable comes back", loaded.isEmpty());

        Blocks.mark(f, "some-block", 3, "2026-12-31");
        assertEquals("the broken file is left exactly as it was", broken, read(f));
    }

    @Test public void aFileThatCannotBeParsedIsNotEmptiedByAnEmptySave() throws Exception {
        File f = tmp.newFile("schedule2.json");
        String broken = "not json at all";
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(broken.getBytes(StandardCharsets.UTF_8)); }
        Blocks.load(f);
        assertFalse("the save says it did not happen", Blocks.save(f, new ArrayList<Blocks.Block>()));
        assertEquals(broken, read(f));
    }

    @Test public void aRealScheduleStillRoundTripsAndStillEmptiesWhenAsked() throws Exception {
        File f = new File(tmp.getRoot(), "schedule3.json");
        List<Blocks.Block> all = new ArrayList<>();
        Blocks.Block b = new Blocks.Block();
        b.id = "b1";
        b.kind = Blocks.KIND_FILE;
        b.source = "OPM.json";
        b.startHour = 14; b.startMinute = 30; b.endHour = 16; b.endMinute = 0;
        b.on = true;
        all.add(b);
        assertTrue("a real save says it happened", Blocks.save(f, all));

        List<Blocks.Block> back = Blocks.load(f);
        assertEquals(1, back.size());
        assertEquals("b1", back.get(0).id);
        assertEquals("OPM.json", back.get(0).source);
        assertEquals(14 * 60 + 30, back.get(0).startHour * 60 + back.get(0).startMinute);

        Blocks.save(f, new ArrayList<Blocks.Block>());
        assertTrue("an emptied schedule stays emptied", Blocks.load(f).isEmpty());
    }

    @Test public void markingADayKeepsTheCursorWhereItWas() throws Exception {
        File f = new File(tmp.getRoot(), "schedule4.json");
        List<Blocks.Block> all = new ArrayList<>();
        Blocks.Block b = new Blocks.Block();
        b.id = "b9";
        b.kind = Blocks.KIND_FILE;
        b.source = "OPM.json";
        b.startHour = 9; b.startMinute = 0; b.endHour = 11; b.endMinute = 0;
        b.on = true;
        b.cursor = 7;
        all.add(b);
        assertTrue(Blocks.save(f, all));

        Blocks.mark(f, "b9", 7, "2026-12-31");   // the playlist was empty: same cursor, new day
        List<Blocks.Block> back = Blocks.load(f);
        assertEquals(1, back.size());
        assertEquals("the leftover songs are still there", 7, back.get(0).cursor);
        assertEquals("2026-12-31", back.get(0).lastDay);
    }
}
