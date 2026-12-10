#!/bin/bash
# 0.15: the same command tests and crossfade checks as 0.14.
# two crossfade checks: xf1 with the default equalizer and xf1eq with Concert Hall + Dolby Atmos on.
cd "$(dirname "$0")"
export CB=/tmp/cb15
mkdir -p /tmp/t15g /tmp/t12
d(){ echo $(( $(tail -1 $1 | cut -d' ' -f1) + 12 )); }
for t in q09b qd09 q09c q09d nr09; do
  ./run15gr.sh $t $t.txt $(d $t.txt) "-Dadmins=tester"; echo "done $t"
done
./run15gb.sh reg reg07.txt reg07-u1.txt $(d reg07.txt) bot botpass "-Dadmins=tester -Dautoplay=true"; echo "done reg"
./run15gb.sh st st07-tester.txt st07-u1.txt $(d st07-tester.txt) bot botpass "-Dadmins=tester"; echo "done st"
./run15gb.sh rs rs07-tester.txt rs07-u1.txt $(d rs07-tester.txt) bot botpass "-Dadmins=tester"; echo "done rs"
./run15gr.sh u8a u08a.txt $(d u08a.txt) "-Dadmins=tester"; echo "done u8a"
./run15gr.sh u8b u08b.txt $(d u08b.txt) "-Dadmins=tester"; echo "done u8b"
./run12.sh xf1 results10/xf1.txt 130 "-Dadmins=tester"; python3 xfcheck12.py xf1 > /tmp/t12/xf1.check.txt 2>&1; echo "done xf1"
./run12.sh xf1eq results10/xf1.txt 130 "-Dadmins=tester -Deq=$PWD/xfeq12.json"; python3 xfcheck12.py xf1eq > /tmp/t12/xf1eq.check.txt 2>&1; echo "done xf1eq"
./run15gr.sh wp13 wp13.txt $(d wp13.txt) "-Dadmins=tester"; echo "done wp13"
L="-Dparekoy.lyrics.genius=http://127.0.0.1:8131 -Dparekoy.lyrics.musixmatch=http://127.0.0.1:8131 -Dparekoy.lyrics.ovh=http://127.0.0.1:8131"
./run15gr.sh lydel t14/lydel.txt 200 "$L"; echo "done lydel"
echo ALLDONE
