#!/bin/bash
cd /home/sprite/android/Parekoy016/linuxtest
O=t19/ch; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=/tmp/cb16
eval "$(grep "^J=" run12.sh)"
$J -Dadmins=Tester LinuxRun 127.0.0.1 10333 bot botpass Parekoy / 70 > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10333 Parekoy t19/ch-t.txt 58 /tmp/t19ch.t.wav tester > $O/tester.log 2>&1 &
sleep 0.3
$J Listener 127.0.0.1 10333 Parekoy t19/ch-u1.txt 58 /tmp/t19ch.u1.wav u1 > $O/u1.log 2>&1 &
sleep 30
$J Listener 127.0.0.1 10333 Parekoy t19/ch-u2.txt 25 /tmp/t19ch.u2.wav u2 > $O/u2.log 2>&1 &
wait
