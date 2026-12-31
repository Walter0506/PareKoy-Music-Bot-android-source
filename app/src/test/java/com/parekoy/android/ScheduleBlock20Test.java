package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.parekoy.bot.Blocks;
import com.parekoy.bot.Playlists;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 2.20.13: the scheduled playlist blocks.
 *
 * What has to hold: the blocks are saved and survive a restart, a block starts at its start time
 * and only once a day, it stops at its end time, the latest due block wins, a block whose time
 * passed while the app was closed still starts inside its window, and the leftover songs carry
 * into the next run until the playlist is used up - then the run after that starts at the top.
 */
@RunWith(RobolectricTestRunner.class)
public class ScheduleBlock20Test {

    static Context ctx() { return ApplicationProvider.getApplicationContext(); }
    static File file() { return Blocks.beside(Storage.playlistDir(ctx())); }

    static Blocks.Block block(String id, int sh, int sm, int eh, int em, String playlist, boolean on) {
        Blocks.Block b = new Blocks.Block();
        b.id = id;
        b.kind = Blocks.KIND_FILE;
        b.source = playlist;
        b.startHour = sh; b.startMinute = sm; b.endHour = eh; b.endMinute = em;
        b.on = on;
        return b;
    }

    @Before public void setUp() {
        File f = file();
        if (f != null) f.delete();
        File dir = Storage.playlistDir(ctx());
        if (dir != null && dir.isDirectory()) {
            File[] all = dir.listFiles();
            if (all != null) for (File x : all) if (x.getName().endsWith(".json")) x.delete();
        }
    }

    @Test public void theScheduleIsSavedBesideThePlaylists() {
        File f = file();
        assertNotNull(f);
        assertEquals("schedule.json", f.getName());
        assertEquals("the Parekoy folder", "Parekoy", f.getParentFile().getName());

        Blocks.Block link = block("b", 18, 0, 20, 0, "https://www.youtube.com/playlist?list=PL123", true);
        link.kind = Blocks.KIND_LINK;
        Blocks.save(f, Arrays.asList(block("a", 6, 0, 8, 0, "Gospel", false), link));

        List<Blocks.Block> back = Blocks.load(f);
        assertEquals(2, back.size());
        assertEquals("the earliest first", "06:00", back.get(0).start());
        assertEquals("08:00", back.get(0).end());
        assertEquals("Gospel", back.get(0).source);
        assertFalse("off stays off", back.get(0).on);
        assertEquals("18:00", back.get(1).start());
        assertEquals("20:00", back.get(1).end());
        assertTrue("the kind is kept", back.get(1).isLink());
    }

    @Test public void aBlockStartsAtItsTimeAndOnlyOnceADay() {
        LocalDate day = LocalDate.of(2026, 12, 31);
        List<Blocks.Block> all = new ArrayList<>(Arrays.asList(block("a", 14, 30, 16, 0, "OPM", true)));
        assertNull("not yet", Blocks.due(all, LocalTime.of(14, 29), day));
        assertEquals("a", Blocks.due(all, LocalTime.of(14, 30), day).id);
        assertEquals("still inside the window", "a", Blocks.due(all, LocalTime.of(15, 30), day).id);
        all.get(0).lastDay = day.toString();
        assertNull("it already started today", Blocks.due(all, LocalTime.of(15, 30), day));
        assertEquals("and tomorrow it is due again", "a", Blocks.due(all, LocalTime.of(14, 30), day.plusDays(1)).id);
    }

    @Test public void theEndTimeClosesTheWindow() {
        LocalDate day = LocalDate.of(2026, 12, 31);
        Blocks.Block b = block("a", 14, 30, 16, 0, "OPM", true);
        assertTrue("inside", b.inWindow(15 * 60));
        assertFalse("at the end time it is over", b.inWindow(16 * 60));
        assertFalse(Blocks.over(b, LocalTime.of(15, 0)));
        assertTrue(Blocks.over(b, LocalTime.of(16, 0)));
        assertNull("a window that already closed does not start late",
                Blocks.due(new ArrayList<>(Arrays.asList(b)), LocalTime.of(16, 30), day));
    }

    @Test public void aBlockWhoseTimePassedWhileTheAppWasClosedStillStarts() {
        // closed at 14:00, opened again at 15:20: the 14:30 block has not run today and its window
        // is still open, so it starts now rather than waiting for tomorrow
        LocalDate day = LocalDate.of(2026, 12, 31);
        List<Blocks.Block> all = Arrays.asList(block("a", 14, 30, 16, 0, "OPM", true));
        assertEquals("a", Blocks.due(all, LocalTime.of(15, 20), day).id);
    }

    @Test public void theLatestDueBlockWinsAndOffBlocksAreSkipped() {
        LocalDate day = LocalDate.of(2026, 12, 31);
        List<Blocks.Block> all = new ArrayList<>(Arrays.asList(
                block("morning", 6, 0, 9, 0, "Gospel", true),
                block("noon", 12, 0, 18, 0, "OPM", true),
                block("off", 13, 0, 17, 0, "Chill", false)));
        assertEquals("the newest open one takes over", "noon", Blocks.due(all, LocalTime.of(13, 5), day).id);
        assertEquals("the morning one while noon is not due yet", "morning", Blocks.due(all, LocalTime.of(8, 0), day).id);
        assertNull("an off block never starts",
                Blocks.due(Arrays.asList(block("off", 13, 0, 17, 0, "Chill", false)), LocalTime.of(14, 0), day));
    }

    @Test public void aBlockThatRunsPastMidnightStaysOpen() {
        Blocks.Block night = block("n", 22, 0, 2, 0, "Chill", true);
        assertTrue(night.inWindow(23 * 60));
        assertTrue("after midnight", night.inWindow(60));
        assertFalse("in the afternoon it is closed", night.inWindow(15 * 60));
    }

    @Test public void theLeftoversCarryIntoTheNextRunUntilThePlaylistIsUsedUp() {
        Blocks.save(file(), new ArrayList<>(Arrays.asList(block("a", 14, 30, 16, 0, "OPM", true))));
        Blocks.mark(file(), "a", 7, "2026-12-31");
        Blocks.Block mid = Blocks.load(file()).get(0);
        assertEquals("next run starts where the last one stopped", 7, Blocks.nextIndex(mid, 10));
        assertEquals(3, Blocks.left(mid, 10));
        assertEquals("the day it started", "2026-12-31", mid.lastDay);

        Blocks.mark(file(), "a", 10, null);           // the run played to the end
        Blocks.Block after = Blocks.load(file()).get(0);
        assertEquals("used up", 0, Blocks.nextIndex(after, 10));
        assertEquals("so the next run starts at the top", 10, Blocks.left(after, 10));
        assertEquals("and the day is not lost", "2026-12-31", after.lastDay);
    }

    @Test public void theScreenListsAddsEditsAndDeletes() {
        Playlists pl = new Playlists(Storage.playlistDir(ctx()));
        try {
            pl.create("OPM");
            pl.add("OPM", "Song one", "https://www.youtube.com/watch?v=aaaaaaaaaaa", "youtube", 0);
            pl.add("OPM", "Song two", "https://www.youtube.com/watch?v=bbbbbbbbbbb", "youtube", 0);
        } catch (Exception e) {
            throw new AssertionError(e);
        }

        ScheduleActivity a = Robolectric.buildActivity(ScheduleActivity.class).setup().get();
        assertEquals("nothing set yet", 0, Blocks.load(file()).size());

        Blocks.Block b = a.newBlock();
        b.kind = Blocks.KIND_FILE;
        b.source = "OPM";
        b.startHour = 14; b.startMinute = 30; b.endHour = 16; b.endMinute = 0;
        a.save(b, true);
        List<Blocks.Block> all = Blocks.load(file());
        assertEquals(1, all.size());
        assertEquals("the row reads as one line", "14:30 to 16:00, OPM, 2 of 2 songs left", a.rowText(all.get(0)));

        a.setOn(all.get(0), false);
        assertFalse("the switch is saved", Blocks.load(file()).get(0).on);
        assertTrue("and the row says so", a.rowText(Blocks.load(file()).get(0)).endsWith("off"));

        // Edit: a new end time, saved over the same block
        Blocks.Block e = Blocks.load(file()).get(0);
        e.endHour = 17;
        a.save(e, false);
        assertEquals("still one block", 1, Blocks.load(file()).size());
        assertEquals("17:00", Blocks.load(file()).get(0).end());

        a.delete(Blocks.load(file()).get(0));
        android.app.AlertDialog dlg = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("Delete asks first", dlg);
        dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertEquals("Delete takes it away", 0, Blocks.load(file()).size());
    }
}
