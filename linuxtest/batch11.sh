#!/bin/bash
# 0.11: the earlier command tests (the same batch as 0.10's regression, crossfade on), then two crossfade tests.
cd "$(dirname "$0")"
mkdir -p /tmp/t11r
d(){ echo $(( $(tail -1 $1 | cut -d' ' -f1) + 12 )); }
for t in q09b qd09 q09c q09d nr09; do
  ./run11r.sh $t $t.txt $(d $t.txt) "-Dadmins=tester"; echo "done $t"
done
./run11b.sh reg reg07.txt reg07-u1.txt $(d reg07.txt) bot botpass "-Dadmins=tester -Dautoplay=true"; echo "done reg"
./run11b.sh st st07-tester.txt st07-u1.txt $(d st07-tester.txt) bot botpass "-Dadmins=tester"; echo "done st"
./run11b.sh rs rs07-tester.txt rs07-u1.txt $(d rs07-tester.txt) bot botpass "-Dadmins=tester"; echo "done rs"
./run11r.sh u8a u08a.txt $(d u08a.txt) "-Dadmins=tester"; echo "done u8a"
./run11r.sh u8b u08b.txt $(d u08b.txt) "-Dadmins=tester"; echo "done u8b"
./run11.sh xf1 results10/xf1.txt 130 "-Dadmins=tester"; ./xfcheck11.py xf1 > /tmp/t11/xf1.check.txt 2>&1; echo "done xf1"
./run11.sh xf3 results10/xf3.txt 100 "-Dadmins=tester"; ./xfcheck11.py xf3 > /tmp/t11/xf3.check.txt 2>&1; echo "done xf3"
echo ALLDONE
