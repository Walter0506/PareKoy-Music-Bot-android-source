package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.parekoy.bot.AppUpdate;

import org.junit.Test;

/** 1.9.1: the updater's only source is the GitHub repo, and the download is said every 10%. */
public class UpdateSpeak191Test {

    @Test
    public void onlyTheGitHubRepo() throws Exception {
        assertEquals("Walter0506/PareKoy-Music-Bot.apk", AppUpdate.GITHUB_REPO);
        for (java.lang.reflect.Field f : AppUpdate.class.getDeclaredFields())
            assertTrue(f.getName(), !f.getName().contains("UPDATE_URL"));
    }

    @Test
    public void saidEveryTenPercent() {
        int last = 0;
        StringBuilder said = new StringBuilder();
        for (int pct = 0; pct <= 100; pct++) {
            int s = Speak.step(pct, last);
            if (s > 0) { last = s; said.append(s).append(' '); }
        }
        assertEquals("10 20 30 40 50 60 70 80 90 ", said.toString());
        // a jump (a fast download) says only the newest step
        assertEquals(70, Speak.step(73, 30));
        assertEquals(-1, Speak.step(75, 70));
    }
}
