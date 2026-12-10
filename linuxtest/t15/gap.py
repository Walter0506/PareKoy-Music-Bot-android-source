"""1.5 blend test. Reads a Listener log run with FQ=1 (one 'B <abs ms> <frames> <peak> <pitch>' line per
block as the listener's TeamTalk hands it over) and, for every play command sent, reports:
  - silence: ms of blocks that were silent (peak < 60) plus ms the stream ran dry (arrival clock got
    ahead of the audio received: the running max of (wall time - audio time) going up)
  - blend: ms from the command to the first block where the new pitch is present, and how long both
    pitches were mixed
Usage: gap.py tester.log [window_s]"""
import sys, re
log = open(sys.argv[1], errors='replace').read().splitlines()
WIN = float(sys.argv[2]) if len(sys.argv) > 2 else 4.0
blocks = []  # (abs ms, frames, peak, pitch)
t00 = None
cmds = []  # (abs ms, text)
for ln in log:
    m = re.match(r'\s*([\d.]+) B (\d+) (\d+) (\d+) (\d+)', ln)
    if m:
        rel, ab = float(m.group(1)), int(m.group(2))
        if t00 is None: t00 = ab - rel * 1000
        blocks.append((ab, int(m.group(3)), int(m.group(4)), int(m.group(5))))
        continue
    m = re.match(r'\s*([\d.]+) SENT CH: (.*)', ln)
    if m: cmds.append((float(m.group(1)), m.group(2)))
if t00 is None:
    print('no blocks'); sys.exit()
cmds = [(t00 + r * 1000, c) for r, c in cmds]
SR = 48000
# dry time: running max of wall - audio
audio = 0.0
t0 = blocks[0][0]
def_series = []
for (ab, fr, pk, pit) in blocks:
    def_series.append((ab, (ab - t0) - audio))
    audio += fr * 1000.0 / SR

def near(p, f, tol=0.12):
    return abs(p - f) <= f * tol

print('%d blocks, %.1f s of audio' % (len(blocks), audio / 1000))
for ci, (ct, c) in enumerate(cmds):
    end = cmds[ci + 1][0] if ci + 1 < len(cmds) else ct + WIN * 1000
    end = min(end, ct + WIN * 1000)
    win = [b for b in blocks if ct <= b[0] < end]
    if not win:
        print('%-45s no audio in window' % c[:45]); continue
    silent = sum(b[1] for b in win if b[2] < 60) * 1000.0 / SR
    ds = [d for (ab, d) in def_series if ct - 300 <= ab < end]
    # running max rise beyond the jitter seen before the command
    pre = [d for (ab, d) in def_series if ct - 3000 <= ab < ct]
    base = max(pre) if pre else (ds[0] if ds else 0)
    rise = max(0.0, max(ds) - base) if ds else 0
    # pitch before the command
    prev = [b[3] for b in blocks if ct - 2000 <= b[0] < ct and b[2] > 300]
    oldp = sorted(prev)[len(prev) // 2] if prev else None
    # first block (after the command) that isn't the old pitch, and loud
    first = None
    for b in win:
        if b[2] > 300 and (oldp is None or not near(b[3], oldp, 0.06)):
            first = b; break
    pitches = []
    for b in win[-8:]:
        pitches.append(b[3])
    newp = sorted(pitches)[len(pitches) // 2]
    # the blend: from the first changed block to the first block that's the new pitch cleanly
    clean = None
    if first:
        for b in win:
            if b[0] >= first[0] and near(b[3], newp, 0.03) and b[2] > 300:
                clean = b; break
    minpk = min(b[2] for b in win)
    print('%-42s old %5s Hz -> new %5d Hz | change heard %5s ms after | mixed %5s ms | silent blocks %4.0f ms | ran dry %4.0f ms | quietest block peak %d' % (
        c[:42], oldp, newp, '%d' % (first[0] - ct) if first else '-', '%d' % (clean[0] - first[0]) if first and clean else '-',
        silent, rise, minpk))
# silent blocks well away from any command (the line's own dropouts, for comparison)
far = [b for b in blocks if all(not (ct - 500 <= b[0] < ct + WIN * 1000) for ct, _ in cmds)]
fs = sum(1 for b in far if b[2] < 60)
print('away from commands: %d silent blocks in %.1f s of audio' % (fs, sum(b[1] for b in far) / SR))
