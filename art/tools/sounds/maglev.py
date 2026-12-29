#!/usr/bin/env python3
"""Makes the sound of a maglev train under way: the hum of the coils and the air going by, two seconds that run on into
themselves without a seam. Needs numpy and ffmpeg.

    python3 art/tools/sounds/maglev.py
"""
import os
import subprocess

import numpy as np

RATE, SECONDS = 44100, 2
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../mod/src/main/resources/assets/voltaic/sounds/train/maglev.ogg')
n = RATE * SECONDS
t = np.arange(n) / RATE
rng = np.random.default_rng(6)

# the hum: an inverter's notes, each beating slowly with its neighbour (whole numbers of cycles in the loop)
hum = sum(a * np.sin(2 * np.pi * f * t + p) * (1 + d * np.sin(2 * np.pi * b * t + p)) for f, a, b, d, p in (
    (75, 0.5, 0.5, 0.2, 0), (150, 0.6, 1, 0.25, 1), (300, 0.3, 0.5, 0.3, 2), (450, 0.16, 1.5, 0.3, 3), (900, 0.05, 2, 0.4, 4), (1350, 0.02, 1, 0.4, 5)))
# the air: noise made of the loop's own harmonics, so it has no seam either
f = np.fft.rfftfreq(n, 1 / RATE)
shape = 1 / (1 + (f / 500) ** 2) * (f > 60) + 0.12 / (1 + (f / 2500) ** 4)
air = np.fft.irfft(shape * np.exp(2j * np.pi * rng.random(len(f))) * np.sqrt(n), n)
air *= 0.55 / np.sqrt(np.mean(air ** 2))
y = hum + 0.8 * air
y *= 0.6 / np.abs(y).max()
os.makedirs(os.path.dirname(OUT), exist_ok=True)
subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '3',
                '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', OUT], input=(y * 32767).astype('<i2').tobytes(), check=True)
