package com.parekoy.bot;

import static org.junit.Assert.*;
import org.junit.Test;

/** 1.9.14: every DJ slot's fields line up, so the search uses the slot's music, not a stray word. */
public class DjSlotAlignmentTest {

    @Test public void everySlotHasARealQueryAndAVoice() {
        for (DjSchedule.Slot s : DjSchedule.slots()) {
            assertNotNull(s.name + " has no search query", s.searchQuery());
            assertFalse(s.name + " has an empty search query", s.searchQuery().trim().isEmpty());
            assertTrue(s.name + " has a voice of '" + s.voice + "'", "male".equals(s.voice) || "female".equals(s.voice));
            assertTrue(s.name + " has a show title", s.showTitle != null && !s.showTitle.trim().isEmpty());
            assertTrue(s.name + " has an intro", s.intro != null && !s.intro.trim().isEmpty());
            assertTrue(s.name + " has a signoff", s.signoff != null && !s.signoff.trim().isEmpty());
            assertFalse(s.name + " has no break lines", s.breakLines.isEmpty());
        }
    }

    @Test public void theAfternoonSlotSearchesItsOwnGenre() {
        DjSchedule.Slot troy = DjSchedule.forHour(15);
        assertEquals("Troy", troy.name);
        assertEquals("Reggae at Budots Tambayan", troy.showTitle);
        assertEquals("Tagalog English reggae budots remix hits", troy.searchQuery());
        assertEquals("male", troy.voice);
        assertEquals(5, troy.breakLines.size());
        assertTrue("the search words must match the slot's own genre",
                DjSchedule.matchesGenre(troy, "Reggae budots remix", "Reggae"));
    }
}
