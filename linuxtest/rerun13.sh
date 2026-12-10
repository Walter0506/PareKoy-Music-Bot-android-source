#!/bin/bash
# 0.13: the earlier command tests (same batch as 0.11, crossfade on, equalizer at its default), then
# two crossfade checks: xf1 with the default equalizer and xf1eq with Concert Hall + Dolby Atmos on.
cd "$(dirname "$0")"
export CB=/tmp/cb13
mkdir -p /tmp/t13r /tmp/t12
d(){ echo $(( $(tail -1 $1 | cut -d' ' -f1) + 12 )); }
for t in q09b qd09 q09c q09d; do
  ./run13r.sh $t $t.txt $(d $t.txt) "-Dadmins=tester"; echo "done $t"
done
./run13b.sh reg reg07.txt reg07-u1.txt $(d reg07.txt) bot botpass "-Dadmins=tester -Dautoplay=true"; echo "done reg"
./run13b.sh st st07-tester.txt st07-u1.txt $(d st07-tester.txt) bot botpass "-Dadmins=tester"; echo "done st"
./run13b.sh rs rs07-tester.txt rs07-u1.txt $(d rs07-tester.txt) bot botpass "-Dadmins=tester"; echo "done rs"
./run13r.sh u8a u08a.txt $(d u08a.txt) "-Dadmins=tester"; echo "done u8a"
echo ALLDONE
