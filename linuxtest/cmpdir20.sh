#!/bin/bash
# Compares the replies in each listener log of a 0.20 test folder with the 0.19 copy (times and user IDs left out).
# Usage: cmpdir20.sh t16/move  (compares t19-v019/t16/move with t16/move)
for d in "$@"; do
  old=t19-v019/$d; [ -d "$old" ] || old=t19-v019/$(basename $d)
  for f in $d/*.log; do
    b=$(basename $f); [ "$b" = bot.log ] && continue
    [ -f "$old/$b" ] || { echo "$d/$b: no 0.19 copy"; continue; }
    diff <(grep -aE "REPLY|SENT|MOVED|KICK" $old/$b | sed -E 's/^ *[0-9.]+ //; s/(from|by|ID) [0-9]+/\1 X/g') \
         <(grep -aE "REPLY|SENT|MOVED|KICK" $f | sed -E 's/^ *[0-9.]+ //; s/(from|by|ID) [0-9]+/\1 X/g') > /tmp/cd.$(echo $d | tr / _).$b
    echo "$d/$b: $(grep -acE 'REPLY|SENT|MOVED|KICK' $f) lines, $(grep -c '^[<>]' /tmp/cd.$(echo $d | tr / _).$b) differ"
  done
done
