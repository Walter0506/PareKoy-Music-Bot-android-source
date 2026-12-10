#!/bin/bash
# Compares the bot's replies in a 0.23 run with the same test in 0.22 (times left out).
for f in "$@"; do
  a=/tmp/v022snap/t19g/$f; b=/tmp/t19g/$f
  diff <(grep -E "SENT |REPLY (CH|PM) from" $a | sed -E 's/^ *[0-9.]+ //; s/from [0-9]+:/from X:/') \
       <(grep -E "SENT |REPLY (CH|PM) from" $b | sed -E 's/^ *[0-9.]+ //; s/from [0-9]+:/from X:/') > /tmp/t19g/$f.diff
  echo "$f: $(grep -cE 'SENT |REPLY' $b) lines, $(grep -c '^[<>]' /tmp/t19g/$f.diff) differing"
done
