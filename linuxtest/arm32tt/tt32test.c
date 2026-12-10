/* 32-bit TeamTalk check: connect, log in, join the root channel, answer "ping" in the channel
 * and send 5 seconds of a 440 Hz tone into the voice stream, the way the bot sends music
 * (TT_InsertAudioBlock, 48 kHz stereo, STREAMTYPE_VOICE). */
#include <stdio.h>
#include <string.h>
#include <math.h>
#include <time.h>
#include <stdlib.h>
#include "TeamTalk.h"

static long long ms(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec * 1000LL + t.tv_nsec / 1000000; }

int main(int argc, char **argv) {
    setvbuf(stdout, NULL, _IONBF, 0);
    const char *host = argc > 1 ? argv[1] : "127.0.0.1";
    int port = argc > 2 ? atoi(argv[2]) : 10333;
    printf("pointer size %d bits\n", (int)sizeof(void*) * 8);
    printf("TeamTalk %s\n", TT_GetVersion());
    printf("init...\n");
    TTInstance *tt = TT_InitTeamTalkPoll();
    printf("init done\n");
    if (!tt) { printf("FAIL init\n"); return 1; }
    TT_InitSoundOutputDevice(tt, TT_SOUNDDEVICE_ID_TEAMTALK_VIRTUAL);
    if (!TT_Connect(tt, "127.0.0.1", port, port, 0, 0, FALSE)) { printf("FAIL connect call\n"); return 1; }
    TTMessage m; long long start = ms(), joined = 0; int sent = 0; short pcm[960 * 2]; int idx = 0;
    while (ms() - start < 25000) {
        INT32 wait = 10;
        if (TT_GetMessage(tt, &m, &wait)) {
            switch (m.nClientEvent) {
            case CLIENTEVENT_CON_SUCCESS: printf("connected\n");
                TT_DoLogin(tt, "ARM32", "botnv", "testpass"); break;
            case CLIENTEVENT_CON_FAILED: printf("FAIL connect\n"); return 1;
            case CLIENTEVENT_CMD_ERROR: printf("server error %d\n", m.clienterrormsg.nErrorNo); break;
            case CLIENTEVENT_CMD_MYSELF_LOGGEDIN: printf("logged in, user id %d\n", TT_GetMyUserID(tt));
                TT_DoJoinChannelByID(tt, TT_GetRootChannelID(tt), ""); break;
            case CLIENTEVENT_CMD_USER_JOINED:
                if (m.user.nUserID == TT_GetMyUserID(tt)) { printf("joined channel %d\n", m.user.nChannelID); joined = ms(); }
                break;
            case CLIENTEVENT_CMD_USER_TEXTMSG:
                if (m.textmessage.nFromUserID != TT_GetMyUserID(tt)) {
                    printf("got text: %s\n", m.textmessage.szMessage);
                    if (strstr(m.textmessage.szMessage, "ping")) {
                        TextMessage r; memset(&r, 0, sizeof r);
                        r.nMsgType = MSGTYPE_CHANNEL; r.nFromUserID = TT_GetMyUserID(tt); r.nChannelID = TT_GetMyChannelID(tt);
                        strcpy(r.szMessage, "pong from the 32-bit TeamTalk library");
                        printf("reply sent: %d\n", TT_DoTextMessage(tt, &r) > 0);
                    }
                }
                break;
            }
        }
        if (joined && ms() - joined > 3000 && sent < 250) {
            /* keep about 20 ms per block, paced by the clock */
            while (sent < 250 && ms() - joined - 3000 >= sent * 20) {
                for (int i = 0; i < 960; i++, idx++) { short v = (short)(8000 * sin(2 * M_PI * 440 * idx / 48000.0)); pcm[2*i] = v; pcm[2*i+1] = v; }
                AudioBlock b; memset(&b, 0, sizeof b);
                b.nStreamID = 7; b.nSampleRate = 48000; b.nChannels = 2; b.lpRawAudio = pcm; b.nSamples = 960; b.uStreamTypes = STREAMTYPE_VOICE;
                if (!TT_InsertAudioBlock(tt, &b)) printf("insert refused at block %d\n", sent);
                sent++;
                if (sent == 250) printf("tone sent: %d blocks (5 s)\n", sent);
            }
        }
    }
    TT_Disconnect(tt); TT_CloseTeamTalk(tt);
    printf("DONE\n");
    return 0;
}
