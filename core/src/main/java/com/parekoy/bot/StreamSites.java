package com.parekoy.bot;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.regex.Pattern;

/**
 * 2.12: SoundCloud and Dailymotion as search providers, the same shape as il (Bilibili.tv) and
 * ap (Aparat). Both are found and played by the yt-dlp the app already ships: SoundCloud has its
 * own search key (scsearch) and Dailymotion has a search page yt-dlp reads as a playlist, so the
 * search and the lookup are the calls that were already there, with no new network code.
 *
 * Twitch is not here on purpose: yt-dlp has clips, collections, streams, videos and VODs for it
 * but no search, so there is no query to run. Apple Music is not here because yt-dlp has no
 * extractor for it at all and its catalogue streams are DRM protected.
 */
public final class StreamSites {
    private StreamSites() { }

    public enum Site {
        SOUNDCLOUD("SoundCloud", "sc"),
        DAILYMOTION("Dailymotion", "dm");

        /** What the bot says and logs: "SoundCloud". */
        public final String label;
        /** The command, and the name nn and bb remember: "sc". */
        public final String key;

        Site(String label, String key) { this.label = label; this.key = key; }
    }

    private static final Pattern SC_LINK = Pattern.compile(
            "(?i)^https?://(?:www\\.|m\\.|on\\.)?(?:soundcloud\\.com|snd\\.sc)/\\S+$");
    private static final Pattern DM_LINK = Pattern.compile(
            "(?i)^https?://(?:www\\.)?(?:dai\\.ly|dailymotion\\.com)/\\S+$");

    /** A link the user pasted for this site, or null when the words are a search. */
    public static String link(Site site, String q) {
        String s = q == null ? "" : q.trim();
        if (site == Site.SOUNDCLOUD && SC_LINK.matcher(s).matches()) return s;
        if (site == Site.DAILYMOTION && DM_LINK.matcher(s).matches()) return s;
        return null;
    }

    /** 2.13: the music sites whose links play when they are pasted on their own, with no command
     *  in front of them. Bandcamp, Mixcloud and Audiomack have no search in yt-dlp, so a link is
     *  the only way in; SoundCloud and Dailymotion are here too, so every music link behaves the
     *  same way, and so is Twitch, which cannot be searched either but plays a channel, video or
     *  clip link. A host matches itself and any subdomain (artist.bandcamp.com, clips.twitch.tv). */
    private static final String[] BARE_HOSTS = {
            "soundcloud.com", "snd.sc", "dailymotion.com", "dai.ly",
            "bandcamp.com", "mixcloud.com", "audiomack.com", "twitch.tv"};

    /** True when the whole message is a link from one of those sites. */
    public static boolean isBareMusicLink(String text) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty() || s.indexOf(' ') >= 0 || s.indexOf('\n') >= 0) return false;
        String host;
        try {
            java.net.URI u = new java.net.URI(s);
            host = u.getHost();
        } catch (Exception e) {
            return false;
        }
        if (host == null) return false;
        host = host.toLowerCase(java.util.Locale.ROOT);
        if (host.startsWith("www.")) host = host.substring(4);
        if (host.startsWith("m.")) host = host.substring(2);
        for (String h : BARE_HOSTS) if (host.equals(h) || host.endsWith("." + h)) return true;
        return false;
    }

    /** What yt-dlp is asked for: SoundCloud's own search key, or Dailymotion's search page. */
    public static String searchTarget(Site site, String query) {
        String q = query == null ? "" : query.trim();
        if (site == Site.SOUNDCLOUD) return "scsearch10:" + q;
        try {
            return "https://www.dailymotion.com/search/" + URLEncoder.encode(q, "UTF-8").replace("+", "%20") + "/videos";
        } catch (UnsupportedEncodingException e) {
            return "https://www.dailymotion.com/search/" + q + "/videos";
        }
    }
}
