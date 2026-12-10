#!/bin/bash
cd /home/sprite/android/P100/linuxtest
O=t14/motd; mkdir -p $O; rm -f $O/*
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
CB=/tmp/cb14
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp $CB:../app/libs/TeamTalk5.jar:/tmp/json.jar"
printf '2 CH ah googoosh\n4 CH ahangify\n6 CH p https://ahangify.com/songs/60570e9cc47ca608201b7672\n8 CH h ah\n30 CH s\n' > $O/s_tester.txt
printf '6 JOIN /Lounge\n10 JOIN /\n14 RELOGIN\n' > $O/s_u1.txt
printf '1 CH hi\n' > $O/s_bad.txt
MOTD="Enjoy the music! Type h for help." $J -Dadmins=tester LinuxRun 127.0.0.1 10335 bot botpass Parekoy / 50 > $O/bot.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10335 Parekoy $O/s_tester.txt 36 $O/tester.wav tester > $O/tester.log 2>&1 &
sleep 6
$J Listener 127.0.0.1 10335 Parekoy $O/s_u1.txt 24 $O/u1.wav u1 > $O/u1.log 2>&1 &
sleep 4
$J Listener 127.0.0.1 10335 Parekoy $O/s_bad.txt 10 $O/bad.wav xbadwordx > $O/bad.log 2>&1 &
wait
