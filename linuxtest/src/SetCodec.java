import dk.bearware.*;

/** 1.6 test: show or change the root channel's Opus channel count. java SetCodec host port [1|2] */
public class SetCodec {
    public static void main(String[] a) throws Exception {
        int port = Integer.parseInt(a[1]);
        int want = a.length > 2 ? Integer.parseInt(a[2]) : 0;
        TeamTalk5 tt = new TeamTalk5();
        tt.connect(a[0], port, port, 0, 0, false);
        TTMessage m = new TTMessage();
        long start = System.currentTimeMillis();
        boolean sent = false;
        while (System.currentTimeMillis() - start < 15000) {
            if (!tt.getMessage(m, 100)) continue;
            if (m.nClientEvent == ClientEvent.CLIENTEVENT_CON_SUCCESS) tt.doLogin("CodecTool", "tester", "testpass");
            else if (m.nClientEvent == ClientEvent.CLIENTEVENT_CMD_MYSELF_LOGGEDIN) {
                Thread.sleep(500);
                Channel c = new Channel();
                tt.getChannel(tt.getRootChannelID(), c);
                System.out.println("root codec type " + c.audiocodec.nCodec + " opus ch " + c.audiocodec.opus.nChannels
                        + " rate " + c.audiocodec.opus.nSampleRate + " bps " + c.audiocodec.opus.nBitRate
                        + " app " + c.audiocodec.opus.nApplication + " frame " + c.audiocodec.opus.nFrameSizeMSec);
                if (want == 0) break;
                c.audiocodec.opus.nChannels = want;
                tt.doUpdateChannel(c);
                sent = true;
                start = System.currentTimeMillis() - 12000;
            } else if (m.nClientEvent == ClientEvent.CLIENTEVENT_CMD_ERROR) {
                System.out.println("ERROR " + m.clienterrormsg.szErrorMsg);
            } else if (sent && m.nClientEvent == ClientEvent.CLIENTEVENT_CMD_CHANNEL_UPDATE) {
                System.out.println("updated: opus ch " + m.channel.audiocodec.opus.nChannels);
                break;
            }
        }
        tt.disconnect();
        System.exit(0);
    }
}
