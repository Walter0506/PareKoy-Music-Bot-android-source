#!/bin/bash
# 0.25 x-then-s: local-song test, then the YouTube s25b script again, both on the 0.25 classes in /tmp/cb16.
cd /home/sprite/android/Parekoy016/linuxtest
O=t25/sC S=t25/s25c.txt D=72 ./run25s.sh
echo "done sC $(date +%T)"
O=t25/sB2 S=t25/s25b.txt D=150 ./run25s.sh
echo "XS DONE $(date +%T)"
