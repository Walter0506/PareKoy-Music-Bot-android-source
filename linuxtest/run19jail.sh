#!/bin/bash
# 0.15 jail test: a "minute" of jail time is 6 s here (-Dparekoy.jail.minutems=6000),
# so 5 minutes = 30 s and 10 minutes = 60 s. Test filter.txt is removed afterwards.
cd /home/sprite/android/Parekoy010/linuxtest
O=/home/sprite/android/Parekoy016/linuxtest/t19/jail; rm -rf $O; mkdir -p $O /tmp/Parekoy
printf '# test list for 0.15\nbadword\n\nvery bad phrase\n' > /tmp/Parekoy/filter.txt
CB=/tmp/cb16
eval "$(grep '^J=' run12.sh | sed 's#/tmp/cb1[0-9]#/tmp/cb16#g')"
L() { $J Listener 127.0.0.1 10333 Parekoy "$3" "$1" /tmp/t15jail.$4.$RANDOM.wav "$4"; }
$J -Dadmins=Tester -Dparekoy.jail.minutems=6000 LinuxRun 127.0.0.1 10333 bot botpass Parekoy "/" 200 > $O/bot.log 2>&1 &
BOT=$!
sleep 8
L 130 / /home/sprite/android/Parekoy010/linuxtest/t15/jail-tester.txt tester > $O/tester.log 2>&1 &
sleep 1
L 75 / /home/sprite/android/Parekoy010/linuxtest/t15/jail-u1.txt u1 > $O/u1.log 2>&1 &
sleep 75
L 15 / /home/sprite/android/Parekoy010/linuxtest/t15/jail-u1b.txt u1 > $O/u1-back.log 2>&1 &
L 12 / /home/sprite/android/Parekoy010/linuxtest/t15/jail-bad.txt xbadwordx > $O/xbadwordx.log 2>&1 &
sleep 2
L 70 / /home/sprite/android/Parekoy010/linuxtest/t15/jail-u2.txt u2 > $O/u2.log 2>&1 &
sleep 10
L 50 / /home/sprite/android/Parekoy010/linuxtest/t15/jail-u2b.txt u2 > $O/u2-back.log 2>&1 &
sleep 48
kill $BOT; sleep 1
rm -f /tmp/Parekoy/filter.txt
echo "filter.txt removed: $(ls /tmp/Parekoy/filter.txt 2>&1)" > $O/cleanup.txt
