#!/bin/bash
cd /home/sprite/android/Parekoy016/linuxtest
O=t19/clock; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=/tmp/cb16
eval "$(grep "^J=" run12.sh)"
$J -Dadmins=Tester LinuxRun 127.0.0.1 10333 bot botpass Parekoy / 160 > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10333 Parekoy t19/clock-t.txt 150 $O/tester.wav tester > $O/tester.log 2>&1 &
sleep 0.4
$J Listener 127.0.0.1 10333 Parekoy t19/clock-u1.txt 20 /tmp/t19.u1.wav u1 > $O/u1.log 2>&1 &
wait
