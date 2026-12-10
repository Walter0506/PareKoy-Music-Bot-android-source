#!/bin/bash
# 0.23 empty-channel pause (Python _autopause_loop). Bot moved into /AP23/ where only u1 is.
cd /home/sprite/android/Parekoy016/linuxtest
O=t23/ap; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=${CB:-/tmp/cb16}
eval "$(grep "^J=" run12.sh)"
$J -Dadmins=Tester LinuxRun 127.0.0.1 10333 bot botpass Parekoy / 250 > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10333 Parekoy t23/ap-t.txt 240 $O/tester.wav tester > $O/tester.log 2>&1 &
sleep 0.4
$J Listener 127.0.0.1 10333 Parekoy t23/ap-u1.txt 240 $O/u1.wav u1 > $O/u1.log 2>&1 &
wait
