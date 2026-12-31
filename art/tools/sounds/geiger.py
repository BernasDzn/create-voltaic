#!/usr/bin/env python3
"""The clicks of a Geiger counter's earphone: a pulse of a tenth of a millisecond, and the ring of its diaphragm.

Run from the repo root; needs numpy and ffmpeg."""
import os
import subprocess

import numpy as np

RATE = 48000
OUT = 'mod/src/main/resources/assets/voltaic/sounds/geiger'
rnd = np.random.default_rng(4)
os.makedirs(OUT, exist_ok=True)
for i, (f1, f2, d) in enumerate(((2350, 5200, 0.0016), (2280, 4900, 0.0019), (2420, 5600, 0.0014))):
    t = np.arange(int(0.03 * RATE)) / RATE
    y = np.sin(2 * np.pi * f1 * t) * np.exp(-t / d) + 0.5 * np.sin(2 * np.pi * f2 * t) * np.exp(-t / (d * 0.5))
    y += rnd.normal(0, 0.25, len(t)) * np.exp(-t / 0.0004)
    y = y / np.abs(y).max() * 0.8
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '5',
                    f'{OUT}/click{i + 1}.ogg'], input=(y * 32767).astype('<i2').tobytes(), check=True)
