#!/bin/bash
cd /home/sprite/android/Parekoy016/linuxtest
O=t18/c; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=/tmp/cb16
eval "$(grep "^J=" run12.sh)"
$J -Dadmins=Tester -Dparekoy.sharedTurnMs=10000 LinuxRun 127.0.0.1 10333 bot botpass Parekoy / 70 > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10333 Parekoy t18/c-t.txt 60 $O/tester.wav tester > $O/tester.log 2>&1 &
sleep 0.4
$J Listener 127.0.0.1 10333 Parekoy t18/c-u1.txt 57 /tmp/t18b.u1.wav u1 > $O/u1.log 2>&1 &
sleep 0.4
$J Listener 127.0.0.1 10333 Parekoy t18/c-u3.txt 57 /tmp/t18b.u3.wav u3 > $O/u3.log 2>&1 &
wait
