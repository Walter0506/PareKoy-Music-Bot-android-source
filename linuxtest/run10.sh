#!/bin/bash
# 0.10 tests. usage: run10.sh tag testerScript seconds [extra java -D opts for the bot]
# The bot (LinuxRun) and one tester (Listener) on the local TeamTalk server; logs and the
# tester's recording of the bot's stream go to /tmp/t10/<tag>.*
cd "$(dirname "$0")"
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb10:../app/libs/TeamTalk5.jar:/tmp/json.jar"
mkdir -p /tmp/t10
$J $4 LinuxRun 127.0.0.1 10333 bot botpass Parekoy "/" $(( $3 + 6 )) > /tmp/t10/$1.bot.log 2>&1 &
BP=$!
sleep 4
$J Listener 127.0.0.1 10333 Parekoy $2 $3 /tmp/t10/$1.wav tester > /tmp/t10/$1.A.log 2>&1
wait $BP
