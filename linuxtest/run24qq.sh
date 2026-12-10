#!/bin/bash
# 0.24 qq test. usage: run24qq.sh tag testerScript u1Script
# The bot runs 60 s unless qq ends it; LinuxRun prints QUIT_APP and exits where the app would close.
cd /home/sprite/android/Parekoy016/linuxtest
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb16:../app/libs/TeamTalk5.jar:/tmp/json.jar"
mkdir -p /tmp/t24
$J -Dadmins=tester LinuxRun 127.0.0.1 10333 bot botpass Parekoy "/" 60 > /tmp/t24/$1.bot.log 2>&1 &
BP=$!
sleep 4
$J Listener 127.0.0.1 10333 Parekoy $2 30 /tmp/t24/$1.A.wav tester > /tmp/t24/$1.A.log 2>&1 &
PA=$!
$J Listener 127.0.0.1 10333 Parekoy $3 30 /tmp/t24/$1.B.wav u1 > /tmp/t24/$1.B.log 2>&1 &
PB=$!
S=$(date +%s.%N)
wait $BP
echo "bot process ended $(echo "$(date +%s.%N) - $S" | bc) s after the listeners started" > /tmp/t24/$1.end.txt
wait $PA $PB
