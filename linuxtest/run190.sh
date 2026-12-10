#!/bin/bash
# 1.9: one bot + one listener on 10335. S=script D=seconds O=output dir X=extra JVM flags (-Dlang=fa ...)
cd /home/sprite/android/P100/linuxtest
mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb190:../app/libs/TeamTalk5.jar:/tmp/json.jar"
$J -Dadmins=tester $X LinuxRun 127.0.0.1 10335 bot botpass Parekoy / $((D+15)) > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10335 Parekoy $S $D $O/tester.wav tester > $O/tester.log 2>&1 &
wait
