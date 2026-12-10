#!/bin/bash
cd /home/sprite/android/Parekoy016/linuxtest
while ! grep -q RERUNDONE t19/rerunq.out; do sleep 5; done
export CB=/tmp/cb16
./run19gr.sh lyreal t14/lydel.txt 200 "-Dadmins=tester"; echo LYDONE
