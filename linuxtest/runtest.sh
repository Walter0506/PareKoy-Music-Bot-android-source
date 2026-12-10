#!/bin/bash
# usage: runtest.sh script seconds channel tag
cd /home/sprite/android/ParekoyAndroid/linuxtest
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb4:out"
$J $EXTRA LinuxRun 127.0.0.1 10333 bot botpass Parekoy "$3" $(( $2 + 8 )) > /tmp/t04/$4.bot.log 2>&1 &
BP=$!
sleep 4
$J Listener 127.0.0.1 10333 Parekoy "$1" $2 /tmp/t04/$4.wav > /tmp/t04/$4.listen.log 2>&1
wait $BP
