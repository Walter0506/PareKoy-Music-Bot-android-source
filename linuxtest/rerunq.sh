#!/bin/bash
cd /home/sprite/android/Parekoy016/linuxtest
while ! grep -q ALLDONE t19/batch19.out; do sleep 5; done
export CB=/tmp/cb16
d(){ echo $(( $(tail -1 $1 | cut -d' ' -f1) + 12 )); }
for t in q09b q09c q09d; do ./run19gr.sh $t $t.txt $(d $t.txt) "-Dadmins=tester"; echo "done $t"; done
echo RERUNDONE
