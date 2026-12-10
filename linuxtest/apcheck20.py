#!/usr/bin/env python3
"""Autoplay check: picks, different artists, an artist back within 6 picks, a song twice."""
import re, sys
for path in sys.argv[1:]:
    picks = []
    for line in open(path, errors="replace"):
        m = re.search(r"Autoplay chose [^:]*: (.*) \[artist: (.*)\]", line)
        if m:
            picks.append((m.group(1).strip(), m.group(2).strip().lower()))
    artists = [a for _, a in picks]
    near = sum(1 for i, a in enumerate(artists) if a in artists[max(0, i - 6):i])
    titles = [t.lower() for t, _ in picks]
    twice = len(titles) - len(set(titles))
    print(f"{path}: {len(picks)} picks, {len(set(artists))} artists, "
          f"{near} artist(s) back within 6 picks, {twice} song(s) twice")
