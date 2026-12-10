#!/bin/bash
# Compares the bot's replies in a 0.11 run with the same test in 0.10 (times left out).
norm(){ grep -E "SENT |REPLY (CH|PM) from [0-9]+: " "$1" | grep -v "REPLY .* from [0-9]*: \(.*\)$" -e x 2>/dev/null; }
for f in "$@"; do
  a=results10/regression/$f; b=/tmp/t11r/$f
  diff <(grep -E "SENT |REPLY (CH|PM) from" $a | sed -E 's/^ *[0-9.]+ //; s/from [0-9]+:/from X:/') \
       <(grep -E "SENT |REPLY (CH|PM) from" $b | sed -E 's/^ *[0-9.]+ //; s/from [0-9]+:/from X:/') > /tmp/t11r/$f.diff
  echo "$f: $(grep -cE 'SENT |REPLY' $b) lines, $(grep -c '^[<>]' /tmp/t11r/$f.diff) differing"
done
