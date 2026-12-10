#!/bin/bash
# 0.22 (from 0.21): the extras (Listen Mode, Mic Talk-Through, Full Server View, Merge Server) on two
# Linux TeamTalk servers: bot 1 on 10333, bot 2 on 10334 (a copy of the first, for the bridge).
cd /home/sprite/android/Parekoy016/linuxtest
O=t22/premium; rm -rf $O; mkdir -p $O
printf '6 TONE 6 440\n26 PM p ed sheeran perfect\n50 PM ss\n74 TONE 6 440\n97 TONE 4 440\n' > $O/tester.txt
printf '# u1 just sits in the channel\n' > $O/u1.txt
printf '82 TONE 6 1000\n90 TONE 4 1000\n97 TONE 4 1000\n104 TONE 3 1000\n110 TONE 3 1000\n' > $O/u2.txt
CB=/tmp/cb16
eval "$(grep '^J=' run12.sh | sed 's#/tmp/cb1[0-9]#/tmp/cb16#g')"
$J PremiumTest > $O/premium.log 2>&1 &
PT=$!
sleep 8
$J Listener 127.0.0.1 10333 Parekoy $O/tester.txt 122 $O/tester.wav tester > $O/tester.log 2>&1 &
$J Listener 127.0.0.1 10333 Parekoy $O/u1.txt 122 /tmp/t22u1.wav u1 > $O/u1.log 2>&1 &
$J Listener 127.0.0.1 10334 Parekoy $O/u2.txt 122 $O/u2.wav tester > $O/u2.log 2>&1 &
wait $PT
sleep 3
rm -f /tmp/t22u1.wav /tmp/pv-upload-test-*.txt
