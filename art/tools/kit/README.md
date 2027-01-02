# Machine kit

Python that paints and builds every machine model of the mod. Needs numpy and Pillow.

    cd art/tools/kit
    python3 switchgear.py                 # one family
    python3 fittings.py horn_speaker      # one machine
    python3 anchors.py                    # where every wire cap is, and which way it points

then `defight.py` and `center_icons.py` from the folder above. All families take about a minute and a half.

| File | What is in it |
|---|---|
| `paint.py` | materials (nine-tone ramps), the canvas, and skins: `plate`, `casing`, `rivets`, `grille`, `winding`, `glass`, ... |
| `kit.py` | `Machine` and `Model`: boxes with skins, packed into one texture per machine; hidden faces, shading and cullfaces by itself |
| `shapes.py` | drums, rings and other round things |
| `rotating.py` | dynamos, motors, alternator |
| `instruments.py` | meters, synchroscope, watt-hour meter, oscilloscope |
| `switchgear.py` | switches, breakers, fuse box, relays, regulators |
| `power.py` | battery, capacitors, resistors, heater, electrodes, thermopile, magnets |
| `heavy.py` | transformer, arc furnace, rectifier, refinery |
| `workshop.py` | the PCB workshop, and four machines only old worlds still hold |
| `fittings.py` | lamps, connectors, aerials, speaker, telegraph, tape recorder, creative sources, spools, fuse, multimeter, Geiger counter |
| `control.py` | outstation, control cabinet, mimic board |
| `turns.py` | no models of its own: the quarter turns on a wall |

A skin paints one face and skins chain with `+`: `casing(BRASS, DARKWOOD) + rivets() + label(4, 5, 8, 3)`.
A box takes one skin, or a dict of `*`, `sides`, `ends`, `ns`, `ew` and single faces.
`b.terminal(x, y, z, '+', 'up')` makes a wire post whose cap's outer middle is at that point: use the same numbers in the
block's `terminalAnchor`.

`turns.py` writes the blockstate files and the small `_turn1` to `_turn3` models of everything that turns on the spot under a
wrench. Run it after writing such a blockstate file anew (`control.py`, `../pcb/gen_covers.py`) or adding a model to one.

`KIT_ASSETS` names another assets folder to write to, for trying things out.
