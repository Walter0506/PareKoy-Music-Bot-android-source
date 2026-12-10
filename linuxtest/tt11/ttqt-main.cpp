// Runs TeamTalk's own .tt code (qtTeamTalk utilxml.cpp) on this machine.
// usage: ttqt gen <out.tt>            -> TeamTalk writes a .tt file for a sample server
//        ttqt read <in.tt>            -> TeamTalk reads every <host> in a file and prints it
#include "utilxml.h"
#include "appinfo.h"
#include <QFile>
#include <QCoreApplication>
#include <cstdio>
#include <cstdlib>
int main(int argc, char** argv) {
    QCoreApplication app(argc, argv);
    QString mode = argv[1];
    if (mode == "gen") {
        HostEntry e;
        e.name = argc > 3 ? argv[3] : "TeamTalk Made";
        e.ipaddr = "127.0.0.1";
        e.tcpport = 10333;
        e.udpport = argc > 4 ? atoi(argv[4]) : 10334;
        e.encrypted = false;
        e.username = argc > 5 ? argv[5] : "tester2";
        e.password = argc > 6 ? argv[6] : "pw&<x>";
        e.nickname = argc > 7 ? argv[7] : "Elle TT";
        e.statusmsg = "listening";
        e.gender = GENDER_FEMALE;
        e.channel = argc > 8 ? argv[8] : "/Music/";
        e.chanpasswd = argc > 9 ? argv[9] : "chpw";
        QByteArray b = generateTTFile(e);
        QFile f(argv[2]); f.open(QIODevice::WriteOnly); f.write(b); f.close();
        printf("%s", b.constData());
        return 0;
    }
    QFile f(argv[2]); f.open(QIODevice::ReadOnly);
    QDomDocument doc; 
    if (!doc.setContent(&f)) { printf("PARSE FAILED\n"); return 2; }
    QDomElement root = doc.firstChildElement(TTFILE_ROOT);
    printf("root ok=%d version=%s\n", !root.isNull(), root.attribute("version").toUtf8().constData());
    QDomElement h = root.firstChildElement("host");
    int n = 0;
    while (!h.isNull()) {
        HostEntry e;
        bool ok = getServerEntry(h, e);
        printf("host %d ok=%d name=[%s] addr=[%s] tcp=%d udp=%d enc=%d user=[%s] pass=[%s] nick=[%s] status=[%s] gender=%d channel=[%s] chpass=[%s]\n",
            ++n, ok, e.name.toUtf8().constData(), e.ipaddr.toUtf8().constData(), e.tcpport, e.udpport, e.encrypted,
            e.username.toUtf8().constData(), e.password.toUtf8().constData(), e.nickname.toUtf8().constData(),
            e.statusmsg.toUtf8().constData(), (int)e.gender, e.channel.toUtf8().constData(), e.chanpasswd.toUtf8().constData());
        h = h.nextSiblingElement("host");
    }
    return 0;
}
