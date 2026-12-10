    // ------------------------------------------------------------------ 0.18 multi-song requests and dedications (Python 3.3)

    /** Python _pending_multi: one person's 2-10 song request while it's being set up. */
    static final class MultiState {
        String step = "mode";
        int count;
        final List<String> songs = new ArrayList<>();
        int changeIdx;
    }
    static final class SharedSong {
        String q; final String by; final int uid;
        SharedSong(String q, String by, int uid) { this.q = q; this.by = by; this.uid = uid; }
    }
    /** Python _shared_multi: the channel takes turns giving songs (one at a time on the server). */
    static final class SharedMulti {
        int owner, total, turn, skips, changeIdx;
        List<Integer> order;
        final List<SharedSong> songs = new ArrayList<>();
        String step = "collect";
        long turnDeadline;
    }
    /** Python _pending_dedicate: the ded questions. */
    static final class DedState {
        String step;
        String recipient = "", song = "", message = "";
    }
    /** Python's "dedication" on a queue item: sent when the song plays. */
    static final class Dedication {
        final String from, to, message, delivery;
        Dedication(String from, String to, String message, String delivery) {
            this.from = from; this.to = to; this.message = message; this.delivery = delivery;
        }
    }
    private final Map<Integer, MultiState> multiState = new HashMap<>();
    private final Map<Integer, DedState> dedState = new HashMap<>();
    private SharedMulti shared;
    /** Python _SHARED_TURN_TIMEOUT (120 s); a property so the Linux test can shorten it. */
    static final long SHARED_TURN_MS = Long.getLong("parekoy.sharedTurnMs", 120_000L);
    private static final String[] MULTI_ORD = {"first", "second", "third", "fourth", "fifth",
            "sixth", "seventh", "eighth", "ninth", "tenth"};
    private static final String DELIVERY_ASK_YOUR = "How would you like your request message to be delivered?\n"
            + "1 - Broadcast message (sent to everyone on the server)\n"
            + "2 - Channel message (sent to this channel only)\n"
            + "Reply 1 or 2, or 0 to cancel.";
    private static final String DELIVERY_ASK_THE = DELIVERY_ASK_YOUR.replace("your request", "the request");
    private static final String DELIVERY_RETRY = "Please reply 1 (Broadcast message), 2 (Channel message), or 0 to cancel.";
    /** Broadcasts whose refusal (no broadcast right) sends the text to the channel instead. */
    private final Map<Integer, String> fallbackBroadcasts = new HashMap<>();

    static String multiName(int count) {
        switch (count) {
            case 2: return "Double";
            case 3: return "Triple";
            case 4: return "Quad";
            case 5: return "Five Song Request";
            default: return count + " Song Request";
        }
    }

    private static String numWord(int n) {
        String[] w = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight",
                "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen",
                "sixteen", "seventeen", "eighteen", "nineteen", "twenty"};
        return n >= 0 && n < w.length ? w[n] : String.valueOf(n);
    }

    /** Python multi_request: a bare 2 to 10. */
    private void multiStart(int uid, int count, Replier reply) {
        MultiState st = new MultiState();
        st.count = count;
        multiState.put(uid, st);
        reply.say("Welcome to " + multiName(count) + ". How would you like to take requests?\n"
                + "1 - Just me\n"
                + "2 - Shared playlist (everyone in this channel takes turns)\n"
                + "Reply 1 or 2, or 0 to cancel.");
    }

    private String multiConfirmText(MultiState st) {
        StringBuilder b = new StringBuilder("Please confirm your " + st.songs.size() + " songs:");
        for (int i = 0; i < st.songs.size(); i++) b.append('\n').append(i + 1).append(". \"").append(st.songs.get(i)).append('"');
        b.append("\nReply 1 to confirm.");
        b.append("\nTo change a song, reply c1 to c").append(st.songs.size()).append(" (for example, c2 changes the second song).");
        b.append("\nReply 0 to cancel.");
        return b.toString();
    }

    private static int changeIndex(String low, int count) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^c(?:hange)?\\s*(\\d{1,2})$").matcher(low);
        if (!m.matches()) return -1;
        int n = Integer.parseInt(m.group(1));
        return n >= 1 && n <= count ? n - 1 : -1;
    }

    /** Python _handle_multi_request (the solo part). */
    private void multiAnswer(int uid, String text, Replier reply) {
        MultiState st = multiState.get(uid);
        if (st == null) return;
        text = text.trim();
        if (text.equals("0")) { multiState.remove(uid); reply.say("\u274C Request cancelled."); return; }
        switch (st.step) {
            case "mode":
                if (text.equals("1")) { st.step = "collect"; reply.say("Please give me your " + MULTI_ORD[0] + " song."); }
                else if (text.equals("2")) sharedStart(uid, st, reply);
                else reply.say("Please reply 1 (Just me), 2 (Shared playlist), or 0 to cancel.");
                return;
            case "collect": {
                st.songs.add(text);
                int n = st.songs.size();
                if (n < st.count) reply.say("Please give me your " + MULTI_ORD[n] + " song.");
                else { st.step = "confirm"; reply.say(multiConfirmText(st)); }
                return;
            }
            case "confirm": {
                if (text.equals("1")) { st.step = "delivery"; reply.say(DELIVERY_ASK_YOUR); return; }
                int idx = changeIndex(text.toLowerCase(Locale.ROOT), st.count);
                if (idx >= 0) {
                    st.step = "change";
                    st.changeIdx = idx;
                    reply.say("Please give me your new " + MULTI_ORD[idx] + " song.");
                    return;
                }
                reply.say("Reply 1 to confirm, c1 to c" + st.count + " to change a song, or 0 to cancel.");
                return;
            }
            case "change":
                st.songs.set(st.changeIdx, text);
                st.step = "confirm";
                reply.say(multiConfirmText(st));
                return;
            case "delivery": {
                String delivery;
                if (text.equals("1")) delivery = "broadcast";
                else if (text.equals("2")) delivery = "channel";
                else { reply.say(DELIVERY_RETRY); return; }
                multiState.remove(uid);
                reply.say("\u23F3 Preparing your " + st.songs.size() + " requests...");
                queueMultiRequests(new ArrayList<>(st.songs), nickOf(uid), uid, reply, delivery, null);
                return;
            }
            default:
                multiState.remove(uid);
        }
    }

    /** The users in the bot's channel (not the bot, and not other music bots like it). */
    private List<Integer> channelPeople() {
        List<Integer> out = new ArrayList<>();
        try {
            User[] users = tt.getChannelUsers(tt.getMyChannelID());
            if (users == null) return out;
            for (User u : users) {
                if (u == null || u.nUserID == tt.getMyUserID()) continue;
                String cn = u.szClientName == null ? "" : u.szClientName.trim();
                if (cn.equals("Parekoy Android") || cn.startsWith("Parekoy Music Bot")) continue; // Python _is_same_kind_bot
                out.add(u.nUserID);
            }
        } catch (Throwable e) {
            pf.log("Shared playlist: can't read the channel's users: " + e);
        }
        return out;
    }

    /** Python _start_shared_multi: whoever asked goes first, then everyone else in the channel. */
    private void sharedStart(int uid, MultiState st, Replier reply) {
        if (shared != null) {
            reply.say("A shared playlist is already in progress. Please wait until it finishes.");
            multiState.remove(uid);
            return;
        }
        List<Integer> order = new ArrayList<>();
        order.add(uid);
        for (int id : channelPeople()) if (id != uid) order.add(id);
        if (order.size() < 2) {
            st.step = "collect";
            reply.say("You are the only user in this channel, so this will be a solo request.\n"
                    + "Please give me your " + MULTI_ORD[0] + " song.");
            return;
        }
        multiState.remove(uid);
        SharedMulti s = new SharedMulti();
        s.owner = uid;
        s.total = st.count;
        s.order = order;
        shared = s;
        String owner = nickOf(uid);
        pf.log("Shared " + multiName(st.count) + " started by " + owner + " with " + order.size() + " users");
        sendChannel("\uD83C\uDFB5 Shared " + multiName(st.count) + ": there are " + numWord(order.size()) + " users in this channel. "
                + "We will collect " + st.count + " songs, taking turns. " + owner + " goes first.\n"
                + owner + ", please give me your " + MULTI_ORD[0] + " song. (Say skip to pass.)");
        s.turnDeadline = System.currentTimeMillis() + SHARED_TURN_MS;
    }

    private int sharedCurrent(SharedMulti s) { return s.order.get(s.turn % s.order.size()); }

    private void sharedEnd(SharedMulti s, String message) {
        if (shared == s) shared = null;
        if (message != null) sendChannel(message);
    }

    private String sharedProgress(SharedMulti s) {
        java.util.LinkedHashMap<String, Integer> counts = new java.util.LinkedHashMap<>();
        for (SharedSong sg : s.songs) counts.put(sg.by, counts.getOrDefault(sg.by, 0) + 1);
        StringBuilder given = new StringBuilder();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (given.length() > 0) given.append(", ");
            given.append(e.getKey()).append(" (").append(e.getValue()).append(')');
        }
        return "Progress: " + s.songs.size() + " of " + s.total + " songs. Given so far: " + given + ".";
    }

    /** Python _shared_next_turn: the next person still in the channel; null when it ended. */
    private String sharedNextTurn(SharedMulti s) {
        java.util.Set<Integer> present = new java.util.HashSet<>(channelPeople());
        if (!present.contains(s.owner)) {
            sharedEnd(s, "\u274C Shared playlist cancelled because the host left the channel.");
            return null;
        }
        int n = s.order.size();
        boolean found = false;
        for (int i = 0; i < n; i++) {
            s.turn = (s.turn + 1) % n;
            if (present.contains(s.order.get(s.turn))) { found = true; break; }
        }
        if (!found) {
            sharedEnd(s, "\u274C Shared playlist cancelled \u2014 no one is left in the channel.");
            return null;
        }
        s.turnDeadline = System.currentTimeMillis() + SHARED_TURN_MS;
        return nickOf(sharedCurrent(s)) + ", please give me your " + MULTI_ORD[s.songs.size()] + " song. (Say skip to pass.)";
    }

    private void sharedSkip(SharedMulti s, String reason) {
        String name = nickOf(sharedCurrent(s));
        s.skips++;
        if (s.skips >= s.order.size()) {
            sharedEnd(s, "\u274C Shared playlist cancelled \u2014 no one is giving songs.");
            return;
        }
        String nxt = sharedNextTurn(s);
        if (nxt != null) sendChannel(name + " " + reason + ". " + nxt);
    }

    /** Python _shared_timeout, checked from the bot loop. */
    private void sharedTick(long now) {
        SharedMulti s = shared;
        if (s != null && s.step.equals("collect") && s.turnDeadline > 0 && now >= s.turnDeadline) {
            s.turnDeadline = 0;
            sharedSkip(s, "did not respond in time");
        }
    }

    private String sharedConfirmText(SharedMulti s) {
        StringBuilder b = new StringBuilder("Please confirm the " + s.songs.size() + " songs:");
        for (int i = 0; i < s.songs.size(); i++)
            b.append('\n').append(i + 1).append(". \"").append(s.songs.get(i).q).append("\" \u2014 ").append(s.songs.get(i).by);
        b.append('\n').append(nickOf(s.owner)).append(", reply 1 to confirm, c1 to c").append(s.songs.size())
                .append(" to change a song, or 0 to cancel.");
        return b.toString();
    }

    /** Python _handle_shared_multi. False: not part of the shared playlist (a normal command). */
    private boolean sharedAnswer(int uid, String text, Replier reply) {
        SharedMulti s = shared;
        if (s == null) return false;
        text = text.trim();
        String low = text.toLowerCase(Locale.ROOT);
        if (s.step.equals("collect")) {
            int cur = sharedCurrent(s);
            if (uid != cur && uid != s.owner) return false;
            if (text.equals("0") && uid == s.owner) { sharedEnd(s, "\u274C Shared playlist cancelled."); return true; }
            if (low.equals("skip") || (text.equals("0") && uid == cur)) { sharedSkip(s, "passed"); return true; }
            if (uid != cur) return false; // the host, but not their turn: a normal command
            if (text.isEmpty()) return true;
            String name = nickOf(uid);
            s.songs.add(new SharedSong(text, name, uid));
            s.skips = 0;
            int n = s.songs.size();
            String msg = name + " has given the " + MULTI_ORD[n - 1] + " song request. The title is: \"" + text + "\".";
            if (n < s.total) {
                String nxt = sharedNextTurn(s);
                if (nxt != null) sendChannel(msg + "\n" + sharedProgress(s) + "\n" + nxt);
            } else {
                s.step = "confirm";
                s.turnDeadline = 0;
                sendChannel(msg + "\nAll " + s.total + " songs are in!\n" + sharedConfirmText(s));
            }
            return true;
        }
        if (uid != s.owner) return false;
        if (text.equals("0")) { sharedEnd(s, null); reply.say("\u274C Shared playlist cancelled."); return true; }
        if (s.step.equals("confirm")) {
            if (text.equals("1")) { s.step = "delivery"; reply.say(DELIVERY_ASK_THE); return true; }
            int idx = changeIndex(low, s.total);
            if (idx >= 0) {
                s.step = "change";
                s.changeIdx = idx;
                reply.say("Please give me the new " + MULTI_ORD[idx] + " song.");
                return true;
            }
            reply.say("Reply 1 to confirm, c1 to c" + s.total + " to change a song, or 0 to cancel.");
            return true;
        }
        if (s.step.equals("change")) {
            if (text.isEmpty()) return true;
            s.songs.get(s.changeIdx).q = text;
            s.step = "confirm";
            reply.say(sharedConfirmText(s));
            return true;
        }
        if (s.step.equals("delivery")) {
            String delivery;
            if (text.equals("1")) delivery = "broadcast";
            else if (text.equals("2")) delivery = "channel";
            else { reply.say(DELIVERY_RETRY); return true; }
            List<String> songs = new ArrayList<>();
            List<String> authors = new ArrayList<>();
            for (SharedSong sg : s.songs) { songs.add(sg.q); authors.add(sg.by); }
            sharedEnd(s, null);
            reply.say("\u23F3 Preparing the " + songs.size() + " requests...");
            queueMultiRequests(songs, nickOf(s.owner), s.owner, reply, delivery, authors);
            return true;
        }
        return false;
    }

    /** Python _resolve_song_entry: one song (words or a link), the way p finds it (ytm included). */
    private Track resolveSong(String q, String by) throws Exception {
        Track req = Track.request(q.trim(), by);
        if (isLink(req.query) && !YouTube.isYouTubeHost(req.query)) { req.link = true; req.source = "Link"; }
        return resolveRequest(req);
    }

    /** A request for the queue, made from a song that was just found. */
    private Track requestFor(Track f, String q, String by, int uid) {
        Track it = Track.request(q, by);
        it.resolved = f;
        it.title = f.title;
        it.requestedUid = uid;
        f.request = it;
        return it;
    }

    /** True when nothing plays or is on its way (Python: not is_playing). */
    private boolean playerIdle() { return current == null && loading == null && player.current() == null; }

    /** Python: the next songs go after the playing one, behind the requests and dedications already there. */
    private int insertPos() {
        int pos = pmIndex >= 0 && pmIndex < queue.size() ? pmIndex + 1 : 0;
        while (pos < queue.size() && (queue.get(pos).dedication != null || queue.get(pos).requestGroup)) pos++;
        return pos;
    }

    /** Python _queue_multi_requests: find every song, announce them, then play the first now (nothing
     *  playing) or put them all next, in order. */
    private void queueMultiRequests(List<String> songs, String requester, int uid, Replier reply, String delivery, List<String> authors) {
        lookups.submit(() -> {
            List<Track> found = new ArrayList<>();
            List<String> foundQ = new ArrayList<>();
            List<String> foundBy = new ArrayList<>();
            List<String> failed = new ArrayList<>();
            for (int i = 0; i < songs.size(); i++) {
                String q = songs.get(i);
                try {
                    Track f = resolveSong(q, requester);
                    found.add(f);
                    foundQ.add(q);
                    foundBy.add(authors != null ? authors.get(i) : requester);
                } catch (Throwable e) {
                    pf.log("Multi-request: resolve error for '" + q + "': " + e.getMessage());
                    failed.add(q);
                }
            }
            post(() -> {
                if (!running) return;
                if (found.isEmpty()) { reply.say("\u274C I couldn't find any of your songs. Please try again."); return; }
                if (!failed.isEmpty()) {
                    StringBuilder b = new StringBuilder("\u26A0 I couldn't find: ");
                    for (int i = 0; i < failed.size(); i++) b.append(i > 0 ? ", " : "").append('"').append(failed.get(i)).append('"');
                    reply.say(b.toString());
                }
                StringBuilder ann = new StringBuilder();
                if (authors != null) {
                    List<String> names = new ArrayList<>();
                    for (String a : foundBy) if (!names.contains(a)) names.add(a);
                    String joined = names.size() == 1 ? names.get(0)
                            : String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
                    ann.append("\uD83C\uDFB5 Shared Playlist \u2014 here are the requests of ").append(joined).append(':');
                    for (int i = 0; i < found.size(); i++)
                        ann.append('\n').append(i + 1).append(". \"").append(found.get(i).title).append("\" (").append(foundBy.get(i)).append(')');
                } else {
                    ann.append("\uD83C\uDFB5 Here are the requests of ").append(requester).append(':');
                    for (int i = 0; i < found.size(); i++) ann.append('\n').append(i + 1).append(". \"").append(found.get(i).title).append('"');
                }
                ann.append("\nEnjoy while listening to your request.");
                announce(ann.toString(), delivery);
                List<Track> items = new ArrayList<>();
                for (int i = 0; i < found.size(); i++) {
                    Track it = requestFor(found.get(i), foundQ.get(i), foundBy.get(i), uid);
                    it.requestGroup = true;
                    items.add(it);
                }
                pf.log("Multi-request by " + requester + ": " + items.size() + " songs, " + (playerIdle() ? "playing now" : "queued next"));
                if (playerIdle()) {
                    List<Track> stash = new ArrayList<>(queue);
                    Track first = items.get(0);
                    int rest = items.size() - 1;
                    first.announce = "\u25B6 Now playing \"" + first.title + "\"."
                            + (rest > 0 ? " The other " + rest + " song" + (rest != 1 ? "s" : "") + " will play next." : "");
                    biliList = null;
                    pmPlayNow(first);
                    for (int i = 1; i < items.size(); i++) queue.add(items.get(i));
                    queue.addAll(stash);
                    pmIndex = 0;
                    playItem(first, reply, false);
                } else {
                    int pos = insertPos();
                    for (int k = 0; k < items.size(); k++) queue.add(pos + k, items.get(k));
                    reply.say("\u2705 Queued your " + items.size() + " song" + (items.size() != 1 ? "s" : "") + " as the next songs, in order.");
                    prefetch();
                }
            });
        });
    }

    /** Python _send_announcement: a broadcast (to the channel instead if the server refuses it) or a channel message. */
    private void announce(String text, String delivery) {
        if ("broadcast".equals(delivery) && inChannel) {
            List<String> parts = split(text, 480);
            for (String part : parts) {
                TextMessage msg = new TextMessage();
                msg.nMsgType = TextMsgType.MSGTYPE_BROADCAST;
                msg.nToUserID = 0;
                msg.nChannelID = 0;
                msg.szMessage = bmp(part);
                msg.bMore = false;
                int id = tt.doTextMessage(msg);
                if (id <= 0) {
                    pf.log("Broadcast failed (could not send) \u2014 using a channel message instead.");
                    sendChannel(text);
                    return;
                }
                if (fallbackBroadcasts.size() > 50) fallbackBroadcasts.clear();
                // Python sends the whole text to the channel when a broadcast is refused
                fallbackBroadcasts.put(id, part == parts.get(0) ? text : null);
            }
            return;
        }
        sendChannel(text);
    }

    /** A refused announcement broadcast (CMD_ERROR): Python sends it as a channel message instead. */
    private boolean broadcastRefused(int cmdId, String error) {
        if (!fallbackBroadcasts.containsKey(cmdId)) return false;
        String text = fallbackBroadcasts.remove(cmdId);
        if (text != null) {
            pf.log("Broadcast failed (" + error + ") \u2014 using a channel message instead.");
            sendChannel(text);
        }
        return true;
    }

    /** Python dedicate (ded, dedicate [name]). */
    private void dedStart(int uid, String arg, Replier reply) {
        DedState st = new DedState();
        String recipient = arg.trim();
        if (!recipient.isEmpty()) {
            st.step = "ask_song";
            st.recipient = recipient;
            reply.say("What song would you like to dedicate to " + recipient + "? (Reply 0 to cancel.)");
        } else {
            st.step = "ask_recipient";
            reply.say("Who would you like to dedicate a song to? (Reply 0 to cancel.)");
        }
        dedState.put(uid, st);
    }

    /** Python _handle_dedicate_confirm. */
    private void dedAnswer(int uid, String text, Replier reply) {
        DedState st = dedState.get(uid);
        if (st == null) return;
        text = text.trim();
        if (text.equals("0")) { dedState.remove(uid); reply.say("\u274C Dedication cancelled."); return; }
        switch (st.step) {
            case "ask_recipient":
                st.recipient = text;
                st.step = "ask_song";
                reply.say("What song would you like to dedicate to " + text + "? (Reply 0 to cancel.)");
                return;
            case "ask_song":
                st.song = text;
                st.step = "ask_reason";
                reply.say("What is your message for " + st.recipient + "? (Reply 0 to cancel.)");
                return;
            case "ask_reason":
                st.message = text;
                st.step = "ask_delivery";
                reply.say("How would you like your dedication message to be delivered?\n"
                        + "1 - Broadcast message (sent to everyone on the server)\n"
                        + "2 - Channel message (sent to this channel only)\n"
                        + "Reply 1 or 2, or 0 to cancel.");
                return;
            case "ask_delivery": {
                String c = text.toLowerCase(Locale.ROOT);
                String delivery;
                if (c.equals("1") || c.equals("broadcast")) delivery = "broadcast";
                else if (c.equals("2") || c.equals("channel")) delivery = "channel";
                else { reply.say(DELIVERY_RETRY); return; }
                dedState.remove(uid);
                String from = nickOf(uid);
                reply.say("\u23F3 Looking up \"" + st.song + "\"... it'll be queued as a dedication to " + st.recipient + ".");
                queueDedication(st.song, st.recipient, st.message, from, uid, reply, delivery);
                return;
            }
            default:
                dedState.remove(uid);
        }
    }

    /** Python _queue_dedication: find the song, then play it now (nothing playing) or put it next. */
    private void queueDedication(String song, String to, String message, String from, int uid, Replier reply, String delivery) {
        lookups.submit(() -> {
            Track found = null;
            String err = null;
            try { found = resolveSong(song, from); } catch (Throwable e) { err = e.getMessage() == null ? e.toString() : e.getMessage(); }
            final Track f = found;
            final String er = err;
            post(() -> {
                if (!running) return;
                if (f == null) {
                    pf.log("Dedication: " + song + ": " + er);
                    reply.say(er == null || er.toLowerCase(Locale.ROOT).contains("no result") || er.toLowerCase(Locale.ROOT).contains("no official song")
                            ? "No results found for: " + song : "Dedicate error: " + er);
                    return;
                }
                Track it = requestFor(f, song, from, uid);
                it.dedication = new Dedication(from, to, message, delivery);
                pf.log("Dedication by " + from + " to " + to + ": " + f.title + ", " + (playerIdle() ? "playing now" : "queued next"));
                if (playerIdle()) {
                    List<Track> stash = new ArrayList<>(queue);
                    dedicationIntro(it);
                    it.announce = "\u25B6 Now playing \"" + it.title + "\" \u2014 dedicated by " + from + " to " + to + ".";
                    biliList = null;
                    pmPlayNow(it);
                    queue.addAll(stash);
                    pmIndex = 0;
                    playItem(it, reply, false);
                } else {
                    queue.add(insertPos(), it);
                    reply.say("\u2705 Queued \"" + it.title + "\" as the next song \u2014 dedicated by " + from + " to " + to + ".");
                    prefetch();
                }
            });
        });
    }

    /** Python _play_dedication_intro_blocking: the dedication, sent when its song plays. */
    private void dedicationIntro(Track item) {
        Dedication d = item == null ? null : item.dedication;
        if (d == null) return;
        StringBuilder b = new StringBuilder("\uD83C\uDFB5 Song Dedication");
        b.append("\nFrom: ").append(d.from == null || d.from.isEmpty() ? "Someone" : d.from);
        b.append("\nTo: ").append(d.to == null || d.to.isEmpty() ? "Someone" : d.to);
        if (d.message != null && !d.message.trim().isEmpty()) b.append("\nMessage: ").append(d.message.trim());
        if (item.title != null && !item.title.trim().isEmpty()) b.append("\nNow playing: ").append(item.title.trim());
        pf.log("Dedication message (" + d.delivery + ") for " + item.title);
        announce(b.toString(), d.delivery);
    }

    // ------------------------------------------------------------------ 0.18 j, +, -, t, ct (Python 3.3)

    static String fmtTime(double seconds) {
        int s = (int) Math.max(0, seconds);
        int h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, sec) : String.format(Locale.ROOT, "%02d:%02d", m, sec);
    }

    /** Where the listeners are in the playing song, in seconds (-1: nothing playing). */
    private double playPosition() {
        Player.Session s = player.current();
        if (s == null || current == null || s.track != current) return -1;
        return s.position();
    }

    /** Python get_time_info (t). */
    private String timeInfo() {
        double pos = playPosition();
        if (pos < 0 || current == null) return "Time: 00:00 / 00:00";
        double total = current.live || current.radio ? 0 : current.duration;
        if (total <= 0) return pos > 0 ? "Time: " + fmtTime(pos) + " (Live)" : "Time: 00:00 / 00:00";
        double rem = Math.max(0, total - pos);
        return "Time: " + fmtTime(pos) + " / " + fmtTime(total) + " (Remaining: " + fmtTime(rem) + ")";
    }

    /** Python seek (j, +, -): the same song from a new point (the stream link it already has). */
    private void seekCmd(String cmd, String val, Replier reply) {
        int secs;
        boolean relative = !cmd.equals("j");
        try {
            if (relative) secs = val.isEmpty() ? 15 : Integer.parseInt(val.trim());
            else secs = Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            reply.say(cmd.equals("+") ? "Usage: + 30 (or +30) \u2014 skips ahead 30 seconds; + alone skips 15"
                    : cmd.equals("-") ? "Usage: - 30 (or -30) \u2014 goes back 30 seconds; - alone goes back 15"
                    : "Usage: j 90 (jumps to 1:30; the number is seconds)");
            return;
        }
        double pos = playPosition();
        if (pos < 0 || current == null) { reply.say("Nothing is playing yet."); return; }
        if (current.live || current.radio || current.duration <= 0) { reply.say("\u26A0 This is a live stream, so it can't jump or skip."); return; }
        double target = cmd.equals("+") ? pos + secs : cmd.equals("-") ? pos - secs : secs;
        if (target < 0) target = 0;
        if (target > current.duration - 1) target = Math.max(0, current.duration - 1); // mpv: past the end, the song ends
        Track t = current;
        boolean paused = player.isPaused();
        pf.log("Seek (" + cmd + " " + val + "): " + t.title + " from " + fmtTime(pos) + " to " + fmtTime(target));
        if (!t.isFresh() && t.webpageUrl != null && !t.webpageUrl.isEmpty()) {
            // the stream link may have run out: look the same video up again by its link
            Track req = Track.request(t.webpageUrl, t.requestedBy);
            req.link = true;
            req.bili = t.bili;
            req.requestedUid = t.requestedUid;
            req.title = t.title;
            req.keepTitle = true;
            req.startAt = target;
            playItem(req, null, false);
        } else {
            xfItem = null;
            xfFrom = null;
            xfStarted = false;
            loadSeq++;
            t.startAt = target;
            loading = t;
            loadingReply = null;
            player.play(t);
            if (paused) player.setPaused(true); // mpv: a seek keeps the pause
        }
        if (cmd.equals("+")) reply.say("\u23E9 +" + secs + "s");
        else if (cmd.equals("-")) reply.say("\u23EA -" + secs + "s");
        else reply.say("\u23E9 Jumped to " + (secs / 60) + ":" + String.format(Locale.ROOT, "%02d", secs % 60));
    }

