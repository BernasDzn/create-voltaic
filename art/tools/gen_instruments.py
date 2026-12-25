"""Colours and paths shared by the scripts that paint item icons (pcb/). It writes nothing itself:
the machine models come from kit/."""
import os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "mod/src/main/resources/assets/voltaic")
ART = os.path.join(ROOT, "art")

# ----------------------------------------------------------------- palettes
BRASS = ["#4a2e12", "#6e4719", "#93632a", "#b98535", "#d6a645", "#ecc664", "#fbe39a"]
CREAM = {"base": "#ece2c2", "shade": "#d8cba4", "deep": "#c4b48a",
         "ink": "#2a1e14", "arc": "#5b4632", "red": "#a8322a"}
OAK = ["#5a3e22", "#6b4a29", "#7c5731", "#8d6439", "#9c7042", "#a97b4a"]


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def ramp(pal, t):
    t = max(0.0, min(0.999, t))
    return hexc(pal[int(t * len(pal))])
