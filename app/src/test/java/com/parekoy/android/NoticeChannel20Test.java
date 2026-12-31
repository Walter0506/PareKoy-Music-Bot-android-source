package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 2.20.12: the notice written in the channel by the bot.
 *
 * The rules that matter: only servers that are connected and have it switched on, once for each
 * notice and never twice, a server that was away getting it when it is back, and the switch itself
 * surviving a save and a restore.
 */
@RunWith(RobolectricTestRunner.class)
public class NoticeChannel20Test {

    static Context ctx() { return ApplicationProvider.getApplicationContext(); }

    static void server(String id, String name, boolean on) {
        ServerProfile p = new ServerProfile();
        p.id = id;
        p.name = name;
        p.host = name + ".example.net";
        p.noticeToChannel = on;
        ServerStore.put(ctx(), p);
    }

    static List<String[]> connected(String... ids) {
        List<String[]> out = new ArrayList<>();
        for (String id : ids) out.add(new String[]{id, id});
        return out;
    }

    @Before public void setUp() {
        NoticeToChannel.prefs(ctx()).edit().clear().commit();
        for (ServerProfile p : ServerStore.load(ctx())) ServerStore.delete(ctx(), p.id);
    }

    @Test public void onlyTheServersThatAreOnAndConnected() {
        server("a", "alpha", true);
        server("b", "beta", false);
        assertEquals("the switched-on one", Collections.singletonList("a"),
                NoticeToChannel.due(ctx(), "17", connected("a", "b")));
        assertTrue("the one that is off is never touched",
                NoticeToChannel.due(ctx(), "17", connected("b")).isEmpty());
        assertTrue("a server that is not connected has nowhere to write",
                NoticeToChannel.due(ctx(), "17", connected()).isEmpty());
        assertTrue("no notice, nothing to post",
                NoticeToChannel.due(ctx(), "", connected("a")).isEmpty());
        assertTrue("a server that no longer exists is skipped",
                NoticeToChannel.due(ctx(), "17", connected("gone")).isEmpty());
    }

    @Test public void onceForEachNotice() {
        server("a", "alpha", true);
        assertEquals(1, NoticeToChannel.due(ctx(), "17", connected("a")).size());
        NoticeToChannel.markSent(ctx(), "a", "17");
        assertTrue("the same notice never goes twice",
                NoticeToChannel.due(ctx(), "17", connected("a")).isEmpty());
        assertEquals("the next notice does", 1, NoticeToChannel.due(ctx(), "18", connected("a")).size());
    }

    @Test public void aServerThatWasAwayGetsItWhenItIsBack() {
        server("a", "alpha", true);
        NoticeToChannel.markSent(ctx(), "a", "17");
        assertTrue(NoticeToChannel.due(ctx(), "17", connected("a")).isEmpty());
        // nothing was queued for it while it was away; the same notice is due again once it is here
        NoticeToChannel.prefs(ctx()).edit().remove("sent_a").commit();
        assertEquals(1, NoticeToChannel.due(ctx(), "17", connected("a")).size());
    }

    @Test public void theSwitchIsKeptWithTheServer() throws Exception {
        server("a", "alpha", true);
        server("b", "beta", false);
        assertTrue("on survives a save and a restore",
                ServerProfile.fromJson(ServerStore.get(ctx(), "a").toJson()).noticeToChannel);
        assertFalse("and so does off",
                ServerProfile.fromJson(ServerStore.get(ctx(), "b").toJson()).noticeToChannel);
    }

    @Test public void nothingIsPostedWithoutText() {
        server("a", "alpha", true);
        assertEquals(0, NoticeToChannel.post(ctx(), "17", "   "));
        assertEquals(0, NoticeToChannel.post(ctx(), "17", null));
    }
}
