#!/bin/bash
# 0.10 regression batch: the 0.9 tests again, now with crossfade on (the default, 10 s).
cd "$(dirname "$0")"
mkdir -p /tmp/t10r
rm -f /tmp/t10r/batch.done
d(){ echo $(( $(tail -1 $1 | cut -d' ' -f1) + 12 )); }
for t in q09b qd09 q09c q09d nr09; do
  ./run10r.sh $t $t.txt $(d $t.txt) "-Dadmins=tester"
done
./run10b.sh reg reg07.txt reg07-u1.txt $(d reg07.txt) bot botpass "-Dadmins=tester -Dautoplay=true"
./run10b.sh st st07-tester.txt st07-u1.txt $(d st07-tester.txt) bot botpass "-Dadmins=tester"
./run10b.sh rs rs07-tester.txt rs07-u1.txt $(d rs07-tester.txt) bot botpass "-Dadmins=tester"
./run10r.sh u8a u08a.txt $(d u08a.txt) "-Dadmins=tester"
./run10r.sh u8b u08b.txt $(d u08b.txt) "-Dadmins=tester"
echo ALLDONE > /tmp/t10r/batch.done
