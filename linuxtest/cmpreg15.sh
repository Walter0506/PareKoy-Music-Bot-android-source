#!/bin/bash
# Compares the bot's replies in a 0.15 run with the same test in 0.14 (times left out).
for f in "$@"; do
  a=results14/regression/$f; b=/tmp/t15g/$f
  diff <(grep -E "SENT |REPLY (CH|PM) from" $a | sed -E 's/^ *[0-9.]+ //; s/from [0-9]+:/from X:/') \
       <(grep -E "SENT |REPLY (CH|PM) from" $b | sed -E 's/^ *[0-9.]+ //; s/from [0-9]+:/from X:/') > /tmp/t15g/$f.diff
  echo "$f: $(grep -cE 'SENT |REPLY' $b) lines, $(grep -c '^[<>]' /tmp/t15g/$f.diff) differing"
done
