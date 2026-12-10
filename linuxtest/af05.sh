#!/bin/bash
# usage: af5.sh tag via botuser botpass
cd /home/sprite/android/ParekoyAndroid/linuxtest
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp build-classes:json.jar:out"
$J Listener 127.0.0.1 10333 Parekoy af05-tester.txt 170 /tmp/$1.wav tester > /tmp/$1.A.log 2>&1 &
PA=$!
$J Listener 127.0.0.1 10333 Parekoy af05-u1.txt 170 /tmp/$1.B.wav u1 > /tmp/$1.B.log 2>&1 &
PB=$!
sleep 6
$J -Dvia=$2 LinuxRun 127.0.0.1 10333 $3 $4 Parekoy "/IGNORED/" 160 > /tmp/$1.bot.log 2>&1 &
BP=$!
wait $PA $PB $BP
