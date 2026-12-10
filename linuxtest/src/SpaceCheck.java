import dk.bearware.*;

/**
 * 1.9.4: does a leading space in a text message survive TeamTalk (client -> server -> client)?
 * Client "tester" sends PM and channel messages that start with spaces to client "bot";
 * the receiver prints each one in [brackets] so leading spaces show.
 */
public class SpaceCheck {
    static final String[] MSGS = {" Bohemian Rhapsody", "   three spaces", "\tTab first", " ", "no space"};

    public static void main(String[] a) throws Exception {
        TeamTalk5 rx = new TeamTalk5(), tx = new TeamTalk5();
        login(rx, "bot", "botpass", "Rx");
        login(tx, "tester", "testpass", "Tx");
        int rxId = rx.getMyUserID();
        TTMessage m = new TTMessage();
        for (String s : MSGS) {
            for (int type : new int[]{TextMsgType.MSGTYPE_USER, TextMsgType.MSGTYPE_CHANNEL}) {
                TextMessage tm = new TextMessage();
                tm.nMsgType = type;
                if (type == TextMsgType.MSGTYPE_USER) tm.nToUserID = rxId; else tm.nChannelID = tx.getMyChannelID();
                tm.szMessage = s;
                tx.doTextMessage(tm);
            }
        }
        long end = System.currentTimeMillis() + 4000;
        int got = 0;
        while (System.currentTimeMillis() < end) {
            if (rx.getMessage(m, 100) && m.nClientEvent == ClientEvent.CLIENTEVENT_CMD_USER_TEXTMSG) {
                got++;
                System.out.println((m.textmessage.nMsgType == TextMsgType.MSGTYPE_USER ? "PM " : "CH ")
                        + "[" + m.textmessage.szMessage.replace("\t", "<TAB>") + "]");
            }
        }
        System.out.println("received " + got + " of " + (MSGS.length * 2));
        System.exit(0);
    }

    static void login(TeamTalk5 tt, String user, String pass, String nick) throws Exception {
        tt.connect("127.0.0.1", 10333, 10333, 0, 0, false);
        TTMessage m = new TTMessage();
        long end = System.currentTimeMillis() + 8000;
        boolean joined = false;
        while (System.currentTimeMillis() < end && !joined) {
            if (!tt.getMessage(m, 100)) continue;
            if (m.nClientEvent == ClientEvent.CLIENTEVENT_CON_SUCCESS) tt.doLogin(nick, user, pass);
            else if (m.nClientEvent == ClientEvent.CLIENTEVENT_CMD_MYSELF_LOGGEDIN) tt.doJoinChannelByID(tt.getRootChannelID(), "");
            else if (m.nClientEvent == ClientEvent.CLIENTEVENT_CMD_USER_JOINED && m.user.nUserID == tt.getMyUserID()) joined = true;
        }
        if (!joined) throw new IllegalStateException(nick + " could not log in");
    }
}
