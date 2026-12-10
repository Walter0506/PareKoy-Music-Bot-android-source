#!/bin/bash
cd /home/sprite/android/ParekoyAndroid/linuxtest
d(){ echo $(( $(tail -1 $1 | cut -d' ' -f1) + 10 )); }
./run09b.sh reg reg07.txt reg07-u1.txt $(d reg07.txt) bot botpass "-Dadmins=tester -Dautoplay=true"
./run09b.sh st st07-tester.txt st07-u1.txt $(d st07-tester.txt) bot botpass "-Dadmins=tester"
./run09b.sh rs rs07-tester.txt rs07-u1.txt $(d rs07-tester.txt) bot botpass "-Dadmins=tester"
./run09.sh u8a u08a.txt $(d u08a.txt) "-Dadmins=tester"
./run09.sh u8b u08b.txt $(d u08b.txt) "-Dadmins=tester"
echo ALLDONE > /tmp/t09/batch.done
