"""Paints the four board-making fluids (developer, etchant, stripper, spent etchant): the still and
flowing animation strips in textures/block/fluid/, with their .mcmeta files.

Run from the repo root:  python3 art/tools/pcb/gen_fluids.py
"""
import json
import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from gen_instruments import ASSETS, ramp  # noqa: E402

FLUIDS = {
    #             palette (dark .. light)                                       alpha  shimmer
    "developer": (["#6f9fc0", "#86b3d1", "#9cc6e0", "#b3d7ec", "#cbe6f5", "#e4f3fb"], 150, 0.10),
    "etchant": (["#2a1004", "#3c1806", "#552309", "#6e310d", "#8a4313", "#a8581b"], 235, 0.12),
    "stripper": (["#b9a24a", "#c9b45b", "#d7c46e", "#e3d383", "#ede09b", "#f6edbb"], 160, 0.10),
    "spent_etchant": (["#141608", "#1d200b", "#272c0f", "#323814", "#3e4519", "#4c531f"], 240, 0.12),
}
STILL_FRAMES, FLOW_FRAMES = 32, 32


def fluid_frame(pal, alpha, size, frame, frames, flow, seed):
    """Tileable, loop-closed animation from integer-wavenumber sines: periodic in u, v and time."""
    rnd = random.Random(seed)
    waves = [(rnd.randint(1, 3), rnd.randint(1, 3) * (1 if rnd.random() < 0.5 else -1),
              rnd.uniform(0, 2 * math.pi), rnd.choice((1, -1)) * rnd.randint(1, 2), rnd.uniform(0.5, 1.0))
             for _ in range(5)]
    speck = [[rnd.uniform(-0.05, 0.05) for _ in range(size)] for _ in range(size)]
    im = Image.new("RGBA", (size, size))
    t = frame / frames
    for v in range(size):
        for u in range(size):
            if flow:   # scroll the whole pattern down one tile per loop, with stretched streaks
                vv = (v - t * size) % size
                s = sum(a * math.sin(2 * math.pi * (kx * u / size + ky * 2 * vv / size) + ph)
                        for kx, ky, ph, _, a in waves)
                sp = speck[int(vv) % size][u]
            else:      # still: each wave drifts in phase, so the surface shimmers in place
                s = sum(a * math.sin(2 * math.pi * (kx * u / size + ky * v / size + w * t) + ph)
                        for kx, ky, ph, w, a in waves)
                sp = speck[v][u]
            val = 0.5 + s / 7.5 + sp
            im.putpixel((u, v), ramp(pal, val)[:3] + (alpha,))
    return im


def fluid_strip(name, flow):
    pal, alpha, _ = FLUIDS[name]
    size, frames = (32, FLOW_FRAMES) if flow else (16, STILL_FRAMES)
    strip = Image.new("RGBA", (size, size * frames))
    seed = sum(map(ord, name)) * 7 + flow
    for f in range(frames):
        strip.paste(fluid_frame(pal, alpha, size, f, frames, flow, seed), (0, f * size))
    return strip


MCMETA = {"still": {"animation": {"frametime": 3, "interpolate": True}},
          "flow": {"animation": {"frametime": 2}}}

if __name__ == "__main__":
    for name in FLUIDS:
        for kind in MCMETA:
            p = os.path.join(ASSETS, "textures/block/fluid", f"{name}_{kind}.png")
            fluid_strip(name, kind == "flow").save(p)
            with open(p + ".mcmeta", "w") as fh:
                json.dump(MCMETA[kind], fh, indent=2)
                fh.write("\n")
