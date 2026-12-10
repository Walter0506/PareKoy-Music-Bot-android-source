import dk.bearware.*;

import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Test client: logs in, sends the bot commands from a script file, prints the replies,
 * and measures the bot's voice stream (level per second) into a WAV file.
 * Script lines: "<seconds> <PM|CH> <text>" sent at that time after login.
 */
public class Listener {
    public static void main(String[] a) throws Exception {
        String host = a[0];
        int port = Integer.parseInt(a[1]);
        String botNick = a[2];
        String script = a[3];
        int total = Integer.parseInt(a[4]);
        String wavPath = a[5];
        String me = a.length > 6 ? a[6] : "tester";
        List<String[]> steps = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(script))) {
            String l;
            while ((l = br.readLine()) != null) {
                l = l.trim();
                if (l.isEmpty() || l.startsWith("#")) continue;
                String[] p = l.split(" ", 3);
                steps.add(p);
            }
        }
        TeamTalk5 tt = new TeamTalk5();
        tt.initSoundOutputDevice(SoundDeviceConstants.TT_SOUNDDEVICE_ID_TEAMTALK_VIRTUAL);
        tt.connect(host, port, port, 0, 0, false);
        TTMessage m = new TTMessage();
        long t0 = 0;
        int botId = 0;
        int stepIdx = 0;
        long start = System.currentTimeMillis();
        FileOutputStream wav = new FileOutputStream(wavPath);
        wav.write(new byte[44]);
        long wavBytes = 0;
        double secSum = 0; long secN = 0; int secPeak = 0; long secStart = 0;
        while (System.currentTimeMillis() - start < total * 1000L) {
            if (tt.getMessage(m, 20)) {
                switch (m.nClientEvent) {
                    case ClientEvent.CLIENTEVENT_CON_SUCCESS:
                        tt.doLogin(me.equals("tester") ? "Tester" : me, me, "testpass");
                        break;
                    case ClientEvent.CLIENTEVENT_CMD_MYSELF_LOGGEDIN:
                        tt.doJoinChannelByID(tt.getRootChannelID(), "");
                        t0 = System.currentTimeMillis();
                        p("logged in");
                        break;
                    case ClientEvent.CLIENTEVENT_CMD_USER_JOINED:
                    case ClientEvent.CLIENTEVENT_CMD_USER_UPDATE:
                    case ClientEvent.CLIENTEVENT_CMD_USER_LOGGEDIN:
                        if (m.user != null && botNick.equals(m.user.szNickname) && botId != m.user.nUserID) {
                            botId = m.user.nUserID;
                            tt.enableAudioBlockEvent(botId, StreamType.STREAMTYPE_VOICE, true);
                            p("bot is user " + botId + ", client \"" + m.user.szClientName + "\" version " + (m.user.uVersion >> 16) + "." + ((m.user.uVersion >> 8) & 0xff) + "." + (m.user.uVersion & 0xff));
                            lastStatus = null;
                        }
                        if (m.user != null && m.user.nUserID == botId
                                && !m.user.szStatusMsg.equals(lastStatus)) {
                            lastStatus = m.user.szStatusMsg;
                            p("bot status: \"" + m.user.szStatusMsg + "\"");
                        }
                        if (m.user != null && m.user.nUserID == tt.getMyUserID() && m.user.nChannelID != myChanLog) {
                            myChanLog = m.user.nChannelID;
                            p("MYCHAN " + (myChanLog > 0 ? tt.getChannelPath(myChanLog) : "(none)"));
                        }
                        if (m.user != null && m.user.nUserID == botId && m.user.nChannelID != botChan) {
                            botChan = m.user.nChannelID;
                            p("BOTCHAN " + (botChan > 0 ? tt.getChannelPath(botChan) : "(none)") + (botChan == tt.getMyChannelID() ? " (with me)" : ""));
                        }
                        break;
                    case ClientEvent.CLIENTEVENT_CMD_MYSELF_KICKED:
                        p("KICKED from the server");
                        break;
                    case ClientEvent.CLIENTEVENT_CMD_USER_LEFT:
                        if (m.user != null && m.user.nUserID == botId) p("bot left " + tt.getChannelPath(m.nSource));
                        break;
                    case ClientEvent.CLIENTEVENT_CMD_FILE_NEW:
                        p("FILE NEW in " + tt.getChannelPath(m.remotefile.nChannelID) + ": " + m.remotefile.szFileName + " (" + m.remotefile.nFileSize + " bytes, by " + m.remotefile.szUsername + ")");
                        break;
                    case ClientEvent.CLIENTEVENT_CMD_FILE_REMOVE:
                        p("FILE REMOVED in " + tt.getChannelPath(m.remotefile.nChannelID) + ": " + m.remotefile.szFileName);
                        break;
                    case ClientEvent.CLIENTEVENT_CMD_ERROR:
                        p("CMD ERROR " + m.clienterrormsg.nErrorNo + ": " + m.clienterrormsg.szErrorMsg);
                        break;
                    case ClientEvent.CLIENTEVENT_CMD_USER_TEXTMSG:
                        p("REPLY " + (m.textmessage.nMsgType == TextMsgType.MSGTYPE_USER ? "PM" : m.textmessage.nMsgType == TextMsgType.MSGTYPE_BROADCAST ? "BROADCAST" : "CH") + " from " + m.textmessage.nFromUserID + ": " + m.textmessage.szMessage.replace("\n", " | "));
                        break;
                    case ClientEvent.CLIENTEVENT_USER_AUDIOBLOCK: {
                        AudioBlock b = tt.acquireUserAudioBlock(StreamType.STREAMTYPE_VOICE, m.nSource);
                        if (b != null && b.lpRawAudio != null) {
                            byte[] raw = b.lpRawAudio;
                            if (wavBytes == 0) p("first audio from bot: " + b.nSampleRate + " Hz, " + b.nChannels + " ch");
                            // keep it stereo 48k in the file (TeamTalk gives the channel's format)
                            wav.write(raw);
                            wavBytes += raw.length;
                            fmt[0] = b.nSampleRate; fmt[1] = b.nChannels;
                            int bPeak = 0;
                            for (int i = 0; i + 1 < raw.length; i += 2) {
                                int s = (short) ((raw[i] & 0xff) | (raw[i + 1] << 8));
                                secSum += (double) s * s; secN++;
                                if (Math.abs(s) > secPeak) secPeak = Math.abs(s);
                                if (Math.abs(s) > bPeak) bPeak = Math.abs(s);
                            }
                            // 1.3 latency tests: the first loud block after 1.5 s of silence
                            long tn = System.currentTimeMillis();
                            if (LVL) {   // 1.4 volume test: the level of every block
                                double bs = 0; int bn = 0;
                                for (int i = 0; i + 1 < raw.length; i += 2) { int s = (short) ((raw[i] & 0xff) | (raw[i + 1] << 8)); bs += (double) s * s; bn++; }
                                p("LVL " + Math.round(Math.sqrt(bs / Math.max(1, bn))) + " pk " + bPeak);
                            }
                            if (FQ) {
                                int ch = Math.max(1, b.nChannels), zc = 0, prev = 0, fr = raw.length / (2 * ch);
                                for (int i = 0; i + 1 < raw.length; i += 2 * ch) {
                                    int s = (short) ((raw[i] & 0xff) | (raw[i + 1] << 8));
                                    if ((s >= 0) != (prev >= 0)) zc++;
                                    prev = s;
                                }
                                p("B " + tn + " " + fr + " " + bPeak + " " + Math.round(zc * b.nSampleRate / 2.0 / Math.max(1, fr)));
                            }
                            if (bPeak > 300) {
                                if (tn - lastLoud > 1500) p("AUDIO ON");
                                lastLoud = tn;
                            }
                        }
                        break;
                    }
                    case ClientEvent.CLIENTEVENT_CON_LOST:
                        p("connection lost");
                        break;
                    default:
                        break;
                }
            }
            long now = System.currentTimeMillis();
            if (secStart == 0) secStart = now;
            if (now - secStart >= 1000) {
                double rms = secN > 0 ? Math.sqrt(secSum / secN) : 0;
                double db = rms > 0 ? 20 * Math.log10(rms / 32768.0) : -999;
                p(String.format("LEVEL samples=%d rms=%.1f dBFS peak=%d", secN, db, secPeak));
                secSum = 0; secN = 0; secPeak = 0; secStart = now;
            }
            if (relogAt > 0 && now >= relogAt) {
                relogAt = 0;
                tt.doLogin(me.equals("tester") ? "Tester" : me, me, "testpass");
                p("LOGIN again");
            }
            if (t0 > 0 && stepIdx < steps.size()) {
                String[] s = steps.get(stepIdx);
                if (now - t0 >= (long) (Double.parseDouble(s[0]) * 1000)) {
                    stepIdx++;
                    if (s[1].equals("JOIN")) {
                        int cid = tt.getChannelIDFromPath(s[2].split(" ")[0]);
                        String pw = s[2].contains(" ") ? s[2].split(" ", 2)[1] : "";
                        tt.doJoinChannelByID(cid, pw);
                        p("JOIN " + s[2] + " (id " + cid + ")");
                        continue;
                    }
                    if (s[1].equals("NICK")) {   // 0.15 jail test: change my nickname
                        tt.doChangeNickname(s[2]);
                        p("NICK " + s[2]);
                        continue;
                    }
                    if (s[1].equals("RELOGIN")) {   // 0.15 jail test: log out and back in
                        tt.doLogout();
                        p("LOGOUT");
                        relogAt = now + 1500;
                        continue;
                    }
                    if (s[1].equals("MOVEBOT")) {
                        int cid = tt.getChannelIDFromPath(s[2]);
                        tt.doMoveUser(botId, cid);
                        p("MOVEBOT " + s[2]);
                        continue;
                    }
                    if (s[1].equals("MKCHAN")) {
                        String[] q = s[2].split(" ");
                        Channel root = new Channel();
                        tt.getChannel(tt.getRootChannelID(), root);
                        Channel c = new Channel();
                        c.nParentID = tt.getRootChannelID();
                        c.szName = q[0];
                        c.szPassword = q.length > 1 ? q[1] : "";
                        c.bPassword = q.length > 1;
                        c.nMaxUsers = 100;
                        c.nDiskQuota = 104857600L;
                        c.uChannelType = ChannelType.CHANNEL_PERMANENT;
                        c.audiocodec = root.audiocodec;
                        c.audiocfg = root.audiocfg;
                        p("MKCHAN " + s[2] + " cmd " + tt.doMakeChannel(c));
                        continue;
                    }
                    if (s[1].equals("RMFILE")) {   // 0.19: remove an old test file from the root channel
                        IntPtr n = new IntPtr();
                        int root = tt.getRootChannelID();
                        if (tt.getChannelFiles(root, null, n) && n.value > 0) {
                            RemoteFile[] fs = new RemoteFile[n.value];
                            for (int i = 0; i < fs.length; i++) fs[i] = new RemoteFile();
                            tt.getChannelFiles(root, fs, n);
                            for (RemoteFile f : fs) if (f != null && s[2].equals(f.szFileName)) p("RMFILE " + s[2] + " cmd " + tt.doDeleteFile(root, f.nFileID));
                        }
                        continue;
                    }
                    if (s[1].equals("RMCHAN")) {   // 0.15 jail test: remove a channel the test made
                        int cid = tt.getChannelIDFromPath(s[2]);
                        p("RMCHAN " + s[2] + " (id " + cid + ") cmd " + (cid > 0 ? tt.doRemoveChannel(cid) : -1));
                        continue;
                    }
                    if (s[1].equals("CHANS")) {   // 0.15 jail test: does a channel exist?
                        p("CHAN " + s[2] + " id " + tt.getChannelIDFromPath(s[2]));
                        continue;
                    }
                    if (s[1].equals("MKUSER")) {
                        String[] q = s[2].split(" ");
                        UserAccount ua = new UserAccount();
                        ua.szUsername = q[0]; ua.szPassword = q[1];
                        ua.uUserType = UserType.USERTYPE_DEFAULT;
                        ua.uUserRights = Integer.parseInt(q[2]);
                        p("MKUSER " + q[0] + " cmd " + tt.doNewUserAccount(ua));
                        continue;
                    }
                    if (s[1].equals("FILES")) {
                        int ch = tt.getMyChannelID();
                        IntPtr n = new IntPtr();
                        tt.getChannelFiles(ch, null, n);
                        RemoteFile[] fs = new RemoteFile[Math.max(n.value, 0)];
                        for (int i = 0; i < fs.length; i++) fs[i] = new RemoteFile();
                        if (fs.length > 0) tt.getChannelFiles(ch, fs, n);
                        StringBuilder b = new StringBuilder();
                        for (RemoteFile f : fs) b.append(f.szFileName).append(" (").append(f.nFileSize).append(") ");
                        p("FILES in " + tt.getChannelPath(ch) + ": " + n.value + " " + b);
                        continue;
                    }
                    if (s[1].equals("TONE")) {   // 0.21: talk into the channel: "TONE <seconds> <hz>"
                        String[] q = s[2].split(" ");
                        final double secs = Double.parseDouble(q[0]);
                        final double hz = Double.parseDouble(q[1]);
                        final TeamTalk5 tt2 = tt;
                        p("TONE start " + secs + "s " + hz + "Hz");
                        new Thread(() -> {
                            int sid = 100 + (int) hz;
                            long st = System.currentTimeMillis();
                            int blocks = (int) (secs * 25);
                            long ph = 0;
                            for (int bI = 0; bI < blocks; bI++) {
                                int fr = 1920;
                                byte[] pcm = new byte[fr * 4];
                                for (int i = 0; i < fr; i++, ph++) {
                                    int v = (int) (8000 * Math.sin(2 * Math.PI * hz * ph / 48000.0));
                                    pcm[4 * i] = (byte) v; pcm[4 * i + 1] = (byte) (v >> 8);
                                    pcm[4 * i + 2] = (byte) v; pcm[4 * i + 3] = (byte) (v >> 8);
                                }
                                AudioBlock ab = new AudioBlock();
                                ab.nStreamID = sid; ab.nSampleRate = 48000; ab.nChannels = 2; ab.lpRawAudio = pcm;
                                ab.nSamples = fr; ab.uSampleIndex = 0; ab.uStreamTypes = StreamType.STREAMTYPE_VOICE;
                                tt2.insertAudioBlock(ab);
                                long due = st + (bI + 1) * 40L - 200;
                                long w = due - System.currentTimeMillis();
                                if (w > 0) try { Thread.sleep(w); } catch (InterruptedException e) { return; }
                            }
                            p("TONE end");
                        }).start();
                        continue;
                    }
                    TextMessage tm = new TextMessage();
                    if (s[1].equals("PM")) { tm.nMsgType = TextMsgType.MSGTYPE_USER; tm.nToUserID = botId; }
                    else { tm.nMsgType = TextMsgType.MSGTYPE_CHANNEL; tm.nChannelID = tt.getMyChannelID(); }
                    tm.szMessage = s[2].equals("<SPACES>") ? "   " : s[2]; // 1.9.4: a message of only spaces
                    tt.doTextMessage(tm);
                    p("SENT " + s[1] + ": " + s[2]);
                }
            }
        }
        wav.close();
        writeHeader(wavPath, wavBytes, fmt[0], fmt[1]);
        p("wav bytes " + wavBytes);
        tt.disconnect();
        tt.closeTeamTalk();
        System.exit(0);
    }

    static int[] fmt = {48000, 2};
    static String lastStatus = "";
    static int botChan = -1;
    static int myChanLog = -1;
    static long relogAt = 0;
    static long lastLoud = 0;
    static long t00 = System.currentTimeMillis();
    static final boolean LVL = System.getenv("LVL") != null;
    /** 1.5 blend test: every block with its arrival time (ms), frames, peak and zero-crossing pitch. */
    static final boolean FQ = System.getenv("FQ") != null;

    static void p(String s) { System.out.println(String.format("%7.2f ", (System.currentTimeMillis() - t00) / 1000.0) + s); }

    static void writeHeader(String path, long dataLen, int rate, int ch) throws Exception {
        java.io.RandomAccessFile f = new java.io.RandomAccessFile(path, "rw");
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()); b.putInt((int) (36 + dataLen)); b.put("WAVE".getBytes());
        b.put("fmt ".getBytes()); b.putInt(16); b.putShort((short) 1); b.putShort((short) ch);
        b.putInt(rate); b.putInt(rate * ch * 2); b.putShort((short) (ch * 2)); b.putShort((short) 16);
        b.put("data".getBytes()); b.putInt((int) dataLen);
        f.seek(0); f.write(b.array()); f.close();
    }
}
