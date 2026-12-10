"""Per command: arrival gaps (no audio reaching the listener) over 150 ms and silent blocks, in the
window after it. Usage: gaps.py tester.log [window_s]"""
import re, sys
log = open(sys.argv[1], errors='replace').read().splitlines()
WIN = float(sys.argv[2]) if len(sys.argv) > 2 else 6
t00 = None; bl = []; cm = []
for l in log:
    m = re.match(r'\s*([\d.]+) B (\d+) (\d+) (\d+) (\d+)', l)
    if m:
        if t00 is None: t00 = int(m.group(2)) - float(m.group(1)) * 1000
        bl.append((int(m.group(2)), int(m.group(3)), int(m.group(4))))
    m = re.match(r'\s*([\d.]+) SENT CH: (.*)', l)
    if m: cm.append((float(m.group(1)), m.group(2)))
cm = [(t00 + c * 1000, x) for c, x in cm]
total_gap = 0
for i, (ct, x) in enumerate(cm):
    end = min(ct + WIN * 1000, cm[i + 1][0] if i + 1 < len(cm) else ct + WIN * 1000)
    seq = [b for b in bl if ct - 100 <= b[0] < end]
    gaps = [(seq[j][0] - ct, seq[j + 1][0] - seq[j][0]) for j in range(len(seq) - 1) if seq[j + 1][0] - seq[j][0] > 150]
    sil = sum(b[1] for b in seq if b[2] < 60) * 1000 // 48000
    g = sum(d for _, d in gaps)
    print('%-48s audio gaps: %-28s silent blocks: %d ms' % (x.replace('http://127.0.0.1:8907/', '')[:48],
          ', '.join('%d ms at +%d' % (d, t) for t, d in gaps) or 'none', sil))
