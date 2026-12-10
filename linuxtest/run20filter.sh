#!/bin/bash
# 0.20 filter test: no file at first, then "Filter.txt.txt" saved as UTF-16 with a BOM and
# Windows line endings (comma list, extra spaces, capitals), picked up without a restart;
# then filter.txt (UTF-8 with a BOM) is added and wins. Test files are removed afterwards.
cd /home/sprite/android/Parekoy016/linuxtest
O=t20/filter; rm -rf $O; mkdir -p $O /tmp/Parekoy
rm -f /tmp/Parekoy/filter.txt /tmp/Parekoy/Filter.txt.txt /tmp/Parekoy/filtermessages.txt
printf '1 CH filter\n14 CH filter\n38 CH filter\n42 CH filter reload\n' > $O/tester.txt
printf '16 PM some OTHER BAD stuff\n' > $O/u1.txt
printf '18 CH this is a BADWORD here\n' > $O/u2.txt
CB=/tmp/cb16
eval "$(grep '^J=' run12.sh | sed 's#/tmp/cb1[0-9]#/tmp/cb16#g')"
L() { $J Listener 127.0.0.1 10333 Parekoy "$3" "$1" /tmp/t20f.$4.$RANDOM.wav "$4"; }
$J -Dadmins=Tester -Dparekoy.jail.minutems=6000 LinuxRun 127.0.0.1 10333 bot botpass Parekoy "/" 70 > $O/bot.log 2>&1 &
BOT=$!
sleep 8
L 50 / $O/tester.txt tester > $O/tester.log 2>&1 &
L 40 / $O/u1.txt u1 > $O/u1.log 2>&1 &
L 40 / $O/u2.txt u2 > $O/u2.log 2>&1 &
sleep 5
python3 -c "open('/tmp/Parekoy/Filter.txt.txt','wb').write('\ufeff# my words\r\nbadword, Other Bad\r\n\r\nVery  Bad Phrase\r\n'.encode('utf-16-le'))"
sleep 23
printf '\xef\xbb\xbfnewword\n' > /tmp/Parekoy/filter.txt
sleep 40
kill $BOT 2>/dev/null; sleep 1
rm -f /tmp/Parekoy/filter.txt /tmp/Parekoy/Filter.txt.txt
echo "test files removed: $(ls /tmp/Parekoy/ 2>&1 | tr '\n' ' ')" > $O/cleanup.txt
