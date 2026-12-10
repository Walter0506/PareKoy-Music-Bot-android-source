#!/bin/bash
cd "$(dirname "$0")/.."
T=/tmp/t14r
./run14r.sh rsmid t14/rsmid.txt 95 "-Dadmins=tester"; echo done rsmid
./run14r.sh rsxf t14/rsxf.txt 130 "-Dadmins=tester"; echo done rsxf
./run14r.sh rsradio t14/rsradio.txt 85 "-Dadmins=tester"; echo done rsradio
L="-Dparekoy.lyrics.genius=http://127.0.0.1:8131 -Dparekoy.lyrics.musixmatch=http://127.0.0.1:8131 -Dparekoy.lyrics.ovh=http://127.0.0.1:8131"
./run14r.sh lystand t14/lystand.txt 100 "$L -Dparekoy.globalSettings=$T/gs_ly.json -Dparekoy.telegramApi=http://127.0.0.1:8781 -Djavax.net.ssl.trustStore=/tmp/mt/combo.jks -Djavax.net.ssl.trustStorePassword=changeit"; echo done lystand
./run14r.sh aistand t14/aistand.txt 115 "-Dparekoy.aiUrl=http://127.0.0.1:8132/"; echo done aistand
./run14r.sh aireal t14/aireal.txt 160 ""; echo done aireal
echo ALLDONE
