#!/bin/bash
# 0.15 jail test, round 2. A "minute" of jail time is 6 s here (-Dparekoy.jail.minutems=6000),
# so 5 minutes = 30 s and 10 minutes = 60 s. The test filter.txt is removed afterwards.
# Part A: bot-made jail, sentences, escapes, admin commands, banned names, third-time kick and ban.
# Part B: no filter file -> nobody jailed.  Part C: an existing "jail" channel is used and kept.
cd /home/sprite/android/Parekoy010/linuxtest
O=t15/j2; rm -f $O/*.log; mkdir -p /tmp/Parekoy
CB=/tmp/cb15
eval "$(grep '^J=' run12.sh)"
L() { $J Listener 127.0.0.1 10333 Parekoy "$2" "$1" /tmp/t15j.$3.$RANDOM.wav "$3"; }
BOTJ="$J -Dadmins=Tester -Dparekoy.jail.minutems=6000 LinuxRun 127.0.0.1 10333 bot botpass Parekoy / 300"
rm -f /tmp/Parekoy/filter.txt /tmp/Parekoy/filtermessages.txt
# ---- A
printf '# test list for 0.15\nbadword\n\nvery bad phrase\n' > /tmp/Parekoy/filter.txt
$BOTJ > $O/A-bot.log 2>&1 & BOT=$!
sleep 8
L 140 $O/tester.txt tester > $O/A-tester.log 2>&1 &
sleep 1
L 140 $O/u1.txt u1 > $O/A-u1.log 2>&1 &
sleep 2
L 100 $O/p2.txt p2 > $O/A-p2.log 2>&1 &
L 15 $O/p3.txt p3 > $O/A-p3.log 2>&1 &
sleep 117
L 10 $O/bad.txt xbadwordx > $O/A-xbadwordx.log 2>&1 &
sleep 4
L 10 $O/u1b.txt u1 > $O/A-u1-back.log 2>&1 &
sleep 18
kill $BOT; sleep 2
# ---- B (no file)
rm -f /tmp/Parekoy/filter.txt
$BOTJ > $O/B-bot.log 2>&1 & BOT=$!
sleep 8
L 14 $O/nf-u1.txt u1 > $O/B-u1.log 2>&1
kill $BOT; sleep 2
# ---- C (existing jail channel; the file under Python's name filtermessages.txt)
printf 'badword\n' > /tmp/Parekoy/filtermessages.txt
$BOTJ > $O/C-bot.log 2>&1 & BOT=$!
sleep 8
L 60 $O/ex-tester.txt tester > $O/C-tester.log 2>&1 &
sleep 1
L 50 $O/ex-u1.txt u1 > $O/C-u1.log 2>&1
sleep 10
kill $BOT; sleep 1
rm -f /tmp/Parekoy/filter.txt /tmp/Parekoy/filtermessages.txt
echo "test filter files removed: $(ls /tmp/Parekoy/ 2>&1 | tr '\n' ' ')" > $O/cleanup.txt
