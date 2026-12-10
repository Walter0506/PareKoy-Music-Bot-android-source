#!/bin/bash
# 0.25: s side by side with Python. S=script, D=seconds, O=output dir
cd /home/sprite/android/Parekoy016/linuxtest
O=${O:-t25/sA}; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=${CB:-/tmp/cb16}
eval "$(grep "^J=" run12.sh)"
$J -Dadmins=Tester LinuxRun 127.0.0.1 10333 bot botpass Parekoy / $((D+15)) > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10333 Parekoy $S $D $O/tester.wav tester > $O/tester.log 2>&1 &
wait
