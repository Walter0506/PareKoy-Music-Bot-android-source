#!/bin/bash
# 0.15 autoplay over a long run on the test server: three bots at once, one per seed song.
# Each song plays for 20 s only (-Dparekoy.test.songSeconds=20, Linux tests only) so a run gets through many picks.
cd /home/sprite/android/Parekoy010/linuxtest
O=/home/sprite/android/Parekoy016/linuxtest/t19/ap; mkdir -p $O; rm -f $O/*.log
CB=/tmp/cb16
eval "$(grep '^J=' run12.sh)"
i=0
for seed in "Ed Sheeran Perfect" "Ben&Ben Kathang Isip" "Linkin Park Numb"; do
  i=$((i+1))
  printf '3 PM p %s\n' "$seed" > $O/seed$i.txt
  $J -Dautoplay=true -Dparekoy.test.songSeconds=20 LinuxRun 127.0.0.1 10333 bot botpass Ap$i / 330 > $O/bot$i.log 2>&1 &
  sleep 6
  $J Listener 127.0.0.1 10333 Ap$i $O/seed$i.txt 310 /tmp/t15ap$i.wav tester > $O/lis$i.log 2>&1 &
  sleep 2
done
wait
