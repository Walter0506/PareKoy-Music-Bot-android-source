#!/bin/bash
cd /home/sprite/android/Parekoy016/linuxtest
while ! grep -q "BATCH19ALL DONE" t19/batch19all.out; do sleep 5; done
./batch19.sh
