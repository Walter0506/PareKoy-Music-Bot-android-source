#!/bin/bash
# 0.12: like run11.sh, with /tmp/cb12 and /tmp/t12. Args: name script seconds "java options" [driver command]
cd "$(dirname "$0")"
CB=${CB:-/tmp/cb12}
export LD_LIBRARY_PATH=/tmp/tt5src/Library/TeamTalkJNI/libs:/tmp/tt5src/Library/TeamTalk_DLL
J="java --enable-native-access=ALL-UNNAMED -Djava.library.path=/tmp/tt5src/Library/TeamTalkJNI/libs -cp $CB:../app/libs/TeamTalk5.jar:/tmp/json.jar"
mkdir -p /tmp/t12
$J $4 LinuxRun 127.0.0.1 10333 bot botpass Parekoy "/" $(( $3 + 6 )) > /tmp/t12/$1.bot.log 2>&1 &
BP=$!
sleep 4
if [ -n "$5" ]; then bash -c "$5" > /tmp/t12/$1.driver.log 2>&1 & DP=$!; fi
$J Listener 127.0.0.1 10333 Parekoy $2 $3 /tmp/t12/$1.wav tester > /tmp/t12/$1.A.log 2>&1
wait $BP
[ -n "$DP" ] && kill $DP 2>/dev/null
true
