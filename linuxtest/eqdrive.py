#!/usr/bin/env python3
"""0.12: changes the equalizer file over time, like a person moving sliders on the Setup Equalizer screen.

Usage: eqdrive.py <eq file> <plan>. Times are seconds after this starts (the Listener starts at the same moment).
Plans:
  bands  : flat, then each band at +12 dB, then each band at -24 dB, 8 s each, then flat
  live   : the presets/reset/rs plan (see PLANS below)
"""
import json, os, sys, time

FILE, PLAN = sys.argv[1], sys.argv[2]


def custom(levels, amount=0, width=50, atmos=False):
    return {"global_eq": levels, "eq_preset": "Custom", "dolby_atmos_enabled": atmos, "dolby_atmos_level": 50,
            "dolby_atmos_spatial": 50, "dolby_atmos_reverb": 50, "custom_reverb_amount": amount,
            "custom_reverb_width": width}


def preset(name, levels=None):
    d = custom(levels or [0.0] * 10)
    d["eq_preset"] = name
    return d


SEG = 8
PLANS = {}
b = [(0, custom([0.0] * 10))]
for i in range(10):
    lv = [0.0] * 10; lv[i] = 12.0
    b.append((10 + SEG * (1 + i), custom(lv)))
for i in range(10):
    lv = [0.0] * 10; lv[i] = -24.0
    b.append((10 + SEG * (11 + i), custom(lv)))
b.append((10 + SEG * 21, custom([0.0] * 10)))
PLANS["bands"] = b

# presets and Reset All, in the order a person would do it on the screen. The custom levels stay
# [0,0,0,0,0,0,0,+12,0,0] (4kHz) underneath the presets, like Python keeps global_eq while a preset plays.
c4 = [0.0] * 10; c4[7] = 12.0
PLANS["live"] = [
    (0, custom(c4)),                       # Custom, 4kHz +12
    (18, preset("Bass Boost", c4)),         # preset: the Custom levels are kept, Bass Boost plays
    (26, preset("Treble Boost", c4)),
    (34, preset("Custom", c4)),             # back to Custom: 4kHz +12 again
    (42, custom([0.0] * 10)),               # Reset All: every Custom band to 0
    (50, custom(c4)),                       # 4kHz +12 again; then the test sends rs at 60 and checks it stays
]

# radio: 1kHz band at -24 dB on and off while a live station plays
k1 = [0.0] * 10; k1[5] = -24.0
PLANS["radio"] = [(0, custom([0.0] * 10)), (20, custom(k1)), (35, custom([0.0] * 10)), (50, custom(k1)), (65, custom([0.0] * 10))]


def write(st):
    tmp = FILE + ".tmp"
    with open(tmp, "w") as f:
        json.dump(st, f)
    os.replace(tmp, FILE)


t0 = time.time()
for at, st in PLANS[PLAN]:
    d = at - (time.time() - t0)
    if d > 0:
        time.sleep(d)
    write(st)
    print(f"{time.time() - t0:7.2f} wrote {st['eq_preset']} {st['global_eq']}", flush=True)
