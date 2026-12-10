#!/bin/bash
# 0.9 (queue + no repeats, crossfade off) test batch
cd /home/sprite/android/ParekoyAndroid/linuxtest
mkdir -p /tmp/t09
rm -f /tmp/t09/batchc.done
d(){ echo $(( $(tail -1 $1 | cut -d' ' -f1) + 12 )); }
for t in q09b qd09 q09c q09d nr09; do
  ./run09.sh $t $t.txt $(d $t.txt) "-Dadmins=tester"
done
./run09b.sh reg reg07.txt reg07-u1.txt $(d reg07.txt) bot botpass "-Dadmins=tester -Dautoplay=true"
./run09b.sh st st07-tester.txt st07-u1.txt $(d st07-tester.txt) bot botpass "-Dadmins=tester"
./run09b.sh rs rs07-tester.txt rs07-u1.txt $(d rs07-tester.txt) bot botpass "-Dadmins=tester"
./run09.sh u8a u08a.txt $(d u08a.txt) "-Dadmins=tester"
./run09.sh u8b u08b.txt $(d u08b.txt) "-Dadmins=tester"
echo ALLDONE > /tmp/t09/batchc.done
