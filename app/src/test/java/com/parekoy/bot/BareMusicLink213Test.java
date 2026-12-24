package com.parekoy.bot;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 2.13: a music link pasted on its own plays with no command in front of it. Bandcamp, Mixcloud
 * and Audiomack have no search in yt-dlp, so the link is the only way in; Twitch cannot be
 * searched either. Everything else keeps the commands it had.
 */
public class BareMusicLink213Test {

    private static void yes(String text) {
        assertTrue(text, StreamSites.isBareMusicLink(text));
    }

    private static void no(String text) {
        assertFalse(text, StreamSites.isBareMusicLink(text));
    }

    @Test
    public void bandcampLinksPlayOnTheirOwn() {
        yes("https://bandcamp.com/track/some-song");
        yes("https://artist.bandcamp.com/album/an-album");
        yes("https://artist.bandcamp.com/track/a-track?from=embed");
        yes("  https://bandcamp.com/album/x  ");
    }

    @Test
    public void mixcloudLinksPlayOnTheirOwn() {
        yes("https://www.mixcloud.com/djname/a-show/");
        yes("https://m.mixcloud.com/djname/a-show/");
    }

    @Test
    public void audiomackLinksPlayOnTheirOwn() {
        yes("https://audiomack.com/artist/song/a-song");
        yes("https://www.audiomack.com/artist/album/an-album");
    }

    @Test
    public void twitchLinksPlayOnTheirOwn() {
        yes("https://www.twitch.tv/somechannel");
        yes("https://twitch.tv/videos/123456789");
        yes("https://clips.twitch.tv/SomeClipSlug");
        yes("https://m.twitch.tv/somechannel");
    }

    @Test
    public void soundcloudAndDailymotionBehaveTheSameWay() {
        yes("https://soundcloud.com/artist/track");
        yes("https://on.soundcloud.com/abc123");
        yes("https://www.dailymotion.com/video/x9rofk8");
        yes("https://dai.ly/x9rofk8");
    }

    @Test
    public void aLinkWithWordsAroundItIsNotABareLink() {
        no("play this https://bandcamp.com/track/x");
        no("https://bandcamp.com/track/x is good");
        no("sc https://soundcloud.com/artist/track");
    }

    @Test
    public void otherSitesKeepTheirCommands() {
        no("https://www.youtube.com/watch?v=abc12345678");
        no("https://example.com/song.mp3");
        no("lofi beats");
        no("");
        no("   ");
        no("not a link at all");
    }
}
