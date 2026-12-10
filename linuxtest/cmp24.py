#!/usr/bin/env python3
"""0.24: compare the bot's replies in every listener log with the 0.23 run kept in /tmp/v023snap.
Times are dropped; user ids are dropped. Prints per log: same / N different lines (first few shown)."""
import os, re, sys, glob

SNAP = '/tmp/v023snap'
def lines(p):
    out = []
    for l in open(p, errors='replace'):
        if 'REPLY' not in l and 'SENT' not in l: continue
        l = re.sub(r'^\s*[\d.]+\s+', '', l.rstrip('\n'))
        l = re.sub(r'from \d+:', 'from X:', l)
        out.append(l)
    return out

tot_same = tot_diff = 0
for old in sorted(glob.glob(SNAP + '/*/*.log')):
    rel = old[len(SNAP) + 1:]
    new = '/tmp/' + rel
    if not os.path.exists(new): continue
    a, b = lines(old), lines(new)
    if not a and not b: continue
    if a == b:
        tot_same += 1; print('same     ', rel, len(a), 'lines'); continue
    tot_diff += 1
    import difflib
    d = [x for x in difflib.unified_diff(a, b, lineterm='', n=0) if x[:1] in '+-' and x[:3] not in ('+++', '---')]
    print('DIFFERENT', rel, len(d), 'changed lines')
    for x in d[:int(sys.argv[1]) if len(sys.argv) > 1 else 6]: print('    ', x[:170])
print('logs same', tot_same, 'different', tot_diff)
