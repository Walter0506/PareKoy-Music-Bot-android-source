#!/bin/bash
# 0.16 pause test: one bot, the tester (admin) sends the script; the tester's WAV has the bot's level per second.
cd /home/sprite/android/Parekoy016/linuxtest
O=t16/pause-b; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=/tmp/cb16
eval "$(grep "^J=" run12.sh)"
$J -Dadmins=Tester LinuxRun 127.0.0.1 10333 bot botpass Parekoy / 190 > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10333 Parekoy t16/pause2.txt 182 $O/tester.wav tester > $O/tester.log 2>&1
wait
