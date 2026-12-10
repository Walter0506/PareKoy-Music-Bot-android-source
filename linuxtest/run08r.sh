#!/bin/bash
# usage: run07.sh tag testerScript u1Script seconds botuser botpass [extra java -D opts for the bot]
cd /home/sprite/android/ParekoyAndroid/linuxtest
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb8:out:/tmp/json.jar"
$J Listener 127.0.0.1 10333 Parekoy $2 $4 /tmp/t08/$1.A.wav tester > /tmp/t08/$1.A.log 2>&1 &
PA=$!
$J Listener 127.0.0.1 10333 Parekoy $3 $4 /tmp/t08/$1.B.wav u1 > /tmp/t08/$1.B.log 2>&1 &
PB=$!
sleep 3
$J $7 LinuxRun 127.0.0.1 10333 $5 $6 Parekoy "/" $(( $4 - 4 )) > /tmp/t08/$1.bot.log 2>&1 &
BP=$!
wait $PA $PB $BP
