#!/usr/bin/env python3
"""Flat item textures for the sensor board parts and the dual op-amp.

Thermistor (glass bead), photocell (CdS disc), photodiode (dark die behind a clear
window), carbon microphone (bakelite capsule with a grille), search coil (a flat ring of
enamelled wire on a former) and the VT358 dual op-amp (an 8-lead DIP). Same palettes and
lighting as gen_radio_parts.py: light from the top left, Create-style rims (create_outline),
opaque texels only, legs below the body.

Run from the repo root:  python3 art/tools/pcb/gen_sensor_parts.py
It also writes art/renders/sensor_parts-sheet.png and art/renders/sensor_parts-gui3x.png.
"""
import json, os, sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, ".."))
from gen_instruments import hexc, ramp, ASSETS, ART  # noqa: E402
from gen_pcb_items import create_outline, blank, outline, TIN, COPPER  # noqa: E402
from gen_pcb_parts2 import put, legs, GLASS, EPOXY, BAKELITE  # noqa: E402
from gen_radio_parts import disc, lit, SILVER  # noqa: E402

CDS = ["#3a120a", "#5a1e10", "#7e2c16", "#a03e1e", "#c25a2a", "#de7c3c"]   # cadmium sulphide track
CERAMIC = ["#6e6658", "#948a78", "#b8ae98", "#d6cdb6", "#ece6d4"]
ENAMEL = ["#3a1206", "#5c200c", "#843414", "#a8481c", "#c86428", "#e2843c"]  # enamelled copper wire
FORMER = ["#2a2018", "#3e3024", "#544232", "#6c5642"]
BEAD = ["#2a1c10", "#46301a", "#6a4a26", "#8e6a3a"]                    # the sintered oxide inside the glass


def thermistor():
    """A glass-bead NTC thermistor: a small dark oxide bead sealed in a clear glass drop on two
    fine leads."""
    im = blank()
    for u, v in disc(7.5, 6.0, 4.2, 1.15):
        im.putpixel((u, v), ramp(GLASS, 0.55 + lit(u, v, 7.5, 6.0, 4.2, 0.1)))
    for u, v in disc(7.5, 6.5, 1.8):
        im.putpixel((u, v), ramp(BEAD, 0.6 + lit(u, v, 7.5, 6.5, 1.8, 0.15)))
    put(im, 5, 3, ramp(GLASS, 1.0))                       # highlight on the glass
    put(im, 6, 2, ramp(GLASS, 0.95))
    outline(im)
    legs(im, (6, 9), 11)
    return im


def photocell():
    """A CdS photocell: a round ceramic disc with the red-brown sulphide track snaking between
    two comb electrodes, under a clear lacquer."""
    im = blank()
    cx, cy, r = 7.5, 6.5, 5.6
    for u, v in disc(cx, cy, r):
        im.putpixel((u, v), ramp(CERAMIC, 0.55 + lit(u, v, cx, cy, r, 0.06)))
    for u, v in disc(cx, cy, r - 1.2):                    # the photosensitive face
        im.putpixel((u, v), ramp(CDS, 0.55 + lit(u, v, cx, cy, r, 0.05)))
    for v in (4, 6, 8):                                   # tinned comb fingers between the track
        for u in range(4, 12):
            if (u, v) in disc(cx, cy, r - 1.2):
                start, end = (4, 10) if v != 6 else (5, 11)
                if start <= u <= end:
                    im.putpixel((u, v), ramp(TIN, 0.75 - (u - 4) * 0.04))
    put(im, 4, 3, ramp(CERAMIC, 1.0))
    outline(im)
    legs(im, (6, 9), 13)
    return im


def photodiode():
    """A silicon photodiode: a black epoxy package with a clear window over the blue-grey die,
    the cathode side marked by a bevel."""
    im = blank()
    x0, x1, y0, y1 = 3, 12, 2, 11
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            if (u, v) in ((x1, y0),):                     # the cathode bevel
                continue
            t = 0.55 - (u - x0) / (x1 - x0) * 0.3 - (v - y0) / (y1 - y0) * 0.15
            t += 0.25 if u == x0 else 0
            t += 0.2 if v == y0 else 0
            im.putpixel((u, v), ramp(EPOXY, t))
    die = ["#1a2440", "#26365e", "#34497c", "#4a64a0", "#7a92c8"]
    for v in range(4, 10):
        for u in range(5, 11):
            t = 0.5 - (u - 5) * 0.05 - (v - 4) * 0.04
            im.putpixel((u, v), ramp(die, t))
    for u in range(5, 11):                                # bond wire / anode finger across the die
        put(im, u, 9, ramp(TIN, 0.8 - (u - 5) * 0.05))
    put(im, 5, 4, ramp(die, 1.0))                         # window glint
    put(im, 6, 4, ramp(die, 0.85))
    outline(im)
    legs(im, (5, 10), 13)
    return im


def carbon_microphone():
    """A carbon microphone capsule: a round bakelite cup, a pierced nickel grille over the
    diaphragm, and the two terminal tags below."""
    im = blank()
    cx, cy, r = 7.5, 6.5, 6.2
    for u, v in disc(cx, cy, r):
        im.putpixel((u, v), ramp(BAKELITE, 0.6 + lit(u, v, cx, cy, r, 0.08)))
    for u, v in disc(cx, cy, r - 1.3):                    # the grille
        im.putpixel((u, v), ramp(SILVER, 0.55 + lit(u, v, cx, cy, r, 0.07)))
    for u, v in disc(cx, cy, r - 1.3):                    # its holes, on a staggered grid
        if (u + (v % 2)) % 2 == 0 and (v % 2 == 0) and (u, v) != (int(cx), int(cy)):
            im.putpixel((u, v), ramp(BAKELITE, 0.15))
    put(im, 4, 3, ramp(SILVER, 1.0))
    outline(im)
    legs(im, (6, 9), 13)
    return im


def search_coil():
    """A search coil: many turns of enamelled copper wound flat on a dark former ring, seen
    tilted, with its two tails brought down to leads."""
    im = blank()
    cx, cy = 7.5, 6.5
    outer = set(disc(cx, cy, 6.6, 0.8))
    inner = set(disc(cx, cy, 3.6, 0.7))
    for u, v in outer - inner:
        t = 0.55 + lit(u, v, cx, cy, 6.6, 0.07)
        # the turns: alternate shades along the ring, brighter on the upper-left
        if (u + v) % 2 == 0:
            t -= 0.15
        im.putpixel((u, v), ramp(ENAMEL, t))
    for u, v in disc(cx, cy, 6.6, 0.8):                   # the former's lower rim shows under the winding
        if (u, v + 1) not in outer and v >= cy:
            im.putpixel((u, v), ramp(FORMER, 0.5))
    put(im, 3, 4, ramp(ENAMEL, 1.0))
    put(im, 4, 3, ramp(ENAMEL, 0.95))
    outline(im)
    legs(im, (5, 10), 12)
    return im


def dual_op_amp():
    """The VT358 dual op-amp: a short 8-lead DIP in black epoxy with a notch, pin-1 dot and a
    copper-coloured type band (the linear ICs' colour, apart from the logic chips')."""
    im = blank()
    x0, x1, y0, y1 = 4, 11, 4, 12
    for k in range(4):
        v = y0 + 1 + 2 * k
        for u, t in ((x0 - 2, 0.35), (x0 - 1, 0.7), (x1 + 1, 0.55), (x1 + 2, 0.25)):
            put(im, u, v, ramp(TIN, t))
    for v in range(y0, y1 + 1):
        for u in range(x0, x1 + 1):
            t = 0.55 - (u - x0) / (x1 - x0) * 0.35 - (v - y0) / (y1 - y0) * 0.15
            t += 0.25 if u == x0 else 0
            t += 0.2 if v == y0 else 0
            im.putpixel((u, v), ramp(EPOXY, t))
    for u in (7, 8):
        put(im, u, y0, ramp(EPOXY, 0.0))
    put(im, x0 + 1, y0 + 2, hexc("#c8c8c0"))
    for u in range(x0 + 1, x1):
        put(im, u, 8, ramp(COPPER, 0.7))
    for u in (x0 + 2, x0 + 4):
        put(im, u, 10, hexc("#8c8c86"))
    outline(im)
    return im


TEXTURES = {
    "thermistor": thermistor(),
    "photocell": photocell(),
    "photodiode": photodiode(),
    "carbon_microphone": carbon_microphone(),
    "search_coil": search_coil(),
    "dual_op_amp": dual_op_amp(),
}


def check():
    bad = 0
    for name, im in TEXTURES.items():
        alpha = {im.getpixel((u, v))[3] for u in range(16) for v in range(16)}
        if im.size != (16, 16) or not alpha <= {0, 255} or 255 not in alpha:
            print("bad texture", name, im.size, alpha)
            bad += 1
    return bad


def renders(out=None):
    out = out or os.path.join(ART, "renders")
    names = list(TEXTURES)
    S, PAD, LAB = 128, 16, 18
    cols = 6
    sheet = Image.new("RGBA", (cols * (S + PAD) + PAD, S + PAD + LAB + PAD), (139, 139, 139, 255))
    d = ImageDraw.Draw(sheet)
    for k, name in enumerate(names):
        x, y = PAD + k * (S + PAD), PAD
        sheet.alpha_composite(TEXTURES[name].resize((S, S), Image.NEAREST), (x, y))
        d.text((x, y + S + 3), name, fill=(40, 40, 40, 255))
    sheet.save(os.path.join(out, "sensor_parts-sheet.png"))
    scale, slot = 3, 54
    strip = Image.new("RGBA", (len(names) * slot + 6, slot + 6), (198, 198, 198, 255))
    for k, name in enumerate(names):
        x, y = scale + k * slot, scale
        ImageDraw.Draw(strip).rectangle([x, y, x + slot - 1, y + slot - 1], fill=(139, 139, 139, 255))
        strip.alpha_composite(TEXTURES[name].resize((48, 48), Image.NEAREST), (x + scale, y + scale))
    strip.save(os.path.join(out, "sensor_parts-gui3x.png"))


def main():
    for name, im in TEXTURES.items():
        create_outline(im).save(os.path.join(ASSETS, "textures", "item", name + ".png"))
        m = {"parent": "minecraft:item/generated", "textures": {"layer0": f"voltaic:item/{name}"}}
        with open(os.path.join(ASSETS, "models", "item", name + ".json"), "w") as fh:
            json.dump(m, fh, indent=2)
            fh.write("\n")
    renders()
    print("wrote", len(TEXTURES), "item textures and models")
    return 1 if check() else 0


if __name__ == "__main__":
    sys.exit(main())
