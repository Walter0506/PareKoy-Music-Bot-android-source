#!/bin/bash
# 0.15 regression run. usage: run13r.sh tag testerScript seconds [extra java -D opts for the bot]
cd "$(dirname "$0")"
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp ${CB:-/tmp/cb16}:../app/libs/TeamTalk5.jar:/tmp/json.jar"
$J $4 LinuxRun 127.0.0.1 10333 bot botpass Parekoy "/" $(( $3 + 6 )) > /tmp/t19g/$1.bot.log 2>&1 &
BP=$!
sleep 4
$J Listener 127.0.0.1 10333 Parekoy $2 $3 /tmp/t19g/$1.wav tester > /tmp/t19g/$1.A.log 2>&1
wait $BP
