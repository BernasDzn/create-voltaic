#!/usr/bin/env python3
"""Makes the little sounds of the telephone and its exchange from nothing: struck metal is a few damped tones and
a click of noise. Needs numpy and ffmpeg.

    python3 art/tools/sounds/telephone.py
"""
import os
import subprocess

import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../../mod/src/main/resources/assets/voltaic/sounds')


def struck(seconds, tones, click=0.5, click_ms=1.5, at=0.0, seed=1):
    """`tones`: (Hz, loudness, ring-down in ms). The click is noise that dies within `click_ms`."""
    t = np.arange(int(seconds * RATE)) / RATE - at
    live = t >= 0
    y = np.zeros_like(t)
    for f, a, ms in tones:
        y += a * np.sin(2 * np.pi * f * t) * np.exp(-np.maximum(t, 0) / ms * 1000)
    noise = np.random.default_rng(seed).normal(size=len(t))
    noise = np.convolve(noise, [0.25, 0.5, 0.25], 'same')
    y += click * noise * np.exp(-np.maximum(t, 0) / click_ms * 1000)
    return y * live


def save(name, y, peak):
    y = y / np.abs(y).max() * peak
    y[-200:] *= np.linspace(1, 0, 200)
    path = os.path.join(OUT, name + '.ogg')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = (y * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                    '-q:a', '4', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', path], input=raw, check=True)


for k, d in enumerate((1, 1.07, 0.94), 1):
    # an armature falls on its core: thin iron, over at once, and its springs after it
    save(f'exchange/relay{k}', struck(0.07, [(2350 * d, 0.5, 5), (3900 * d, 0.35, 3), (1150 * d, 0.3, 7)], seed=k)
         + 0.35 * struck(0.07, [(4700 * d, 0.5, 3)], at=0.007, seed=k + 9), 0.7)
    # a pawl throws the shaft on by a tooth: heavier, with the magnet's thud under it
    save(f'exchange/step{k}', struck(0.12, [(420 * d, 0.7, 16), (980 * d, 0.5, 11), (2100 * d, 0.35, 7)], click=0.6, click_ms=3, seed=k + 20)
         + 0.5 * struck(0.12, [(1600 * d, 0.6, 8)], at=0.018, seed=k + 30), 0.8)
# a tooth of the dial's governor and its contact
save('telephone/dial', struck(0.045, [(1750, 0.4, 5), (3300, 0.3, 3)], click=0.4, seed=50), 0.6)
save('telephone/lift', struck(0.2, [(620, 0.4, 14), (1500, 0.35, 9)], click=0.5, click_ms=4, seed=60)
     + 0.6 * struck(0.2, [(1050, 0.5, 18), (2500, 0.3, 8)], at=0.06, seed=61), 0.7)
save('telephone/hang_up', struck(0.26, [(240, 0.8, 26), (560, 0.6, 18), (1300, 0.3, 9)], click=0.8, click_ms=6, seed=70)
     + 0.45 * struck(0.26, [(330, 0.6, 20), (900, 0.5, 12)], at=0.075, click_ms=4, seed=71), 0.85)
