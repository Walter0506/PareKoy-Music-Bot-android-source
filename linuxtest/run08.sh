#!/bin/bash
# usage: run08.sh tag testerScript seconds [extra java -D opts for the bot]
cd /home/sprite/android/ParekoyAndroid/linuxtest
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp /tmp/cb8:out:/tmp/json.jar"
$J $4 LinuxRun 127.0.0.1 10333 bot botpass Parekoy "/" $(( $3 + 6 )) > /tmp/t08/$1.bot.log 2>&1 &
BP=$!
sleep 4
$J Listener 127.0.0.1 10333 Parekoy $2 $3 /tmp/t08/$1.wav tester > /tmp/t08/$1.A.log 2>&1
wait $BP
