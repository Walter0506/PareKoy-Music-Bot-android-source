#!/bin/bash
# 0.23: the music must stay at full volume while the time is spoken. A 440 Hz tone is the "song";
# u1 records, and the 440 Hz level is measured every 0.1 s. Run with CB=/tmp/cb22old for 0.22.
cd /home/sprite/android/Parekoy016/linuxtest
O=${O:-t24/clock}; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=${CB:-/tmp/cb16}
eval "$(grep "^J=" run12.sh)"
$J -Dadmins=Tester LinuxRun 127.0.0.1 10333 bot botpass Parekoy / 75 > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10333 Parekoy t23/clock-t.txt 65 $O/tester.wav tester > $O/tester.log 2>&1 &
sleep 0.4
$J Listener 127.0.0.1 10333 Parekoy t23/clock-u1.txt 65 $O/u1.wav u1 > $O/u1.log 2>&1 &
wait
