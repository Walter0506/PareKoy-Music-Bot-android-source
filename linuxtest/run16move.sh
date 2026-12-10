#!/bin/bash
# 0.16 br / rv test: bot, tester (admin), u1 (not admin), p2 and p3 who sit in other channels.
cd /home/sprite/android/Parekoy016/linuxtest
O=t16/move; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=/tmp/cb16
eval "$(grep "^J=" run12.sh)"
$J -Dadmins=Tester LinuxRun 127.0.0.1 10333 bot botpass Parekoy / 110 > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10333 Parekoy t16/mv-tester.txt 96 /tmp/t16mv.t.wav tester > $O/tester.log 2>&1 &
sleep 0.5
$J Listener 127.0.0.1 10333 Parekoy t16/mv-u1.txt 70 /tmp/t16mv.u1.wav u1 > $O/u1.log 2>&1 &
$J Listener 127.0.0.1 10333 Parekoy t16/mv-p2.txt 84 /tmp/t16mv.p2.wav p2 > $O/p2.log 2>&1 &
$J Listener 127.0.0.1 10333 Parekoy t16/mv-p3.txt 84 /tmp/t16mv.p3.wav p3 > $O/p3.log 2>&1 &
wait
