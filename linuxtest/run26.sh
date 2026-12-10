#!/bin/bash
# 0.26: one bot + one listener on the third server (10335). S=script, D=seconds, O=output dir, X=extra JVM flags
cd /home/sprite/android/P026/linuxtest
O=${O:-t26/a}; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=/tmp/cb26
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp $CB:../app/libs/TeamTalk5.jar:/tmp/json.jar"
$J -Dadmins=tester $X LinuxRun 127.0.0.1 10335 bot botpass Parekoy / $((D+15)) > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10335 Parekoy $S $D $O/tester.wav tester > $O/tester.log 2>&1 &
wait
