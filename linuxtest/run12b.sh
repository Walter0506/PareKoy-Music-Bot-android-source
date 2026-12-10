#!/bin/bash
# 0.12 regression run. usage: run12b.sh tag testerScript u1Script seconds botuser botpass [extra java -D opts for the bot]
cd "$(dirname "$0")"
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb12:../app/libs/TeamTalk5.jar:/tmp/json.jar"
$J Listener 127.0.0.1 10333 Parekoy $2 $4 /tmp/t12r/$1.A.wav tester > /tmp/t12r/$1.A.log 2>&1 &
PA=$!
$J Listener 127.0.0.1 10333 Parekoy $3 $4 /tmp/t12r/$1.B.wav u1 > /tmp/t12r/$1.B.log 2>&1 &
PB=$!
sleep 3
$J $7 LinuxRun 127.0.0.1 10333 $5 $6 Parekoy "/" $(( $4 - 4 )) > /tmp/t12r/$1.bot.log 2>&1 &
BP=$!
wait $PA $PB $BP
