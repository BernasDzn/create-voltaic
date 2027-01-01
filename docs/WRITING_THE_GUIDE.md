# Writing the guide

The in-game guide (key H) is the Markdown under `mod/src/main/resources/assets/voltaic/guide/en_us/`.
One file is one page; its folder is its
chapter, and a chapter's `index.md` names it, orders its groups and introduces it. Another
language goes in its own folder (`pt_br/`) with the same paths; a page it lacks shows in English.

Check every page (links, items, terminals, leads, and every live circuit built and run):

```
./gradlew :mod:runGameTestServer -Pvoltaic.gametests=guidePagesHold
```

Mistakes are printed as `guide: parts/resistor.md: line 12: ...`. While you write, add
`-Pvoltaic.guide=power/` to run only the circuits on pages that start so (`power/|wiring/wire` for several), and print what each reads.

## A page

```
---
item: dynamo            # gives the title, picture, 3D view and recipe (or part: RESISTOR, or title:)
summary: One sentence, shown in lists and under the title.
group: generate         # one of the groups in the chapter's index.md
order: 1
tags: words, players, might, search
see: power/battery, wiring/fuse_box
terminals:              # every terminal of the block, by the name the check prints
  +: What it is for.
leads:                  # for a board part, by lead name (Kind.leadNames)
  G: Gate. Its voltage opens the channel.
---
Text.
```

`items:` lists other items that lead to the page. `block:` sets the state its 3D view shows,
from the south, so `facing=south` shows its front; `yaw`, `pitch` and `zoom` turn it, and `height: 2`
makes room for moving parts above the block.

## Text

Headings (`##`; `## ? Show me one` keeps what is under it folded away until it is clicked), lists, tables, `**bold**`, `*italic*`, `` `code` ``, and callouts:

```
> [!TIP]
> Text.
```

(`NOTE`, `TIP`, `IMPORTANT`, `WARNING`, `DANGER`.) Links: `[text](guide:parts/resistor)`,
`[text](guide:parts/resistor#wiring-it)`, `[shunt](term:shunt)` (a glossary entry, shown on hover),
`[Dynamo](item:voltaic:dynamo)` (with its icon), `[](key:key.voltaic.guide)` (the key bound to an action).

## Live circuits

A `demo` is a circuit board and a `rig` is blocks and wires in the world. Both run on the mod's
own simulator. Shared lines:

```
slider: R2.value 1k..100k log = 10k | Lower resistor, Ω
toggle: sw.closed | Knife switch
read: OUT1 | Output, V
plot: OUT1 0..5 | Output, V   # the range is what the plot shows at least; it may be left out
goal: Bring the output to 6 V | OUT1 > 5.9 and OUT1 < 6.1
solve: R2.value=20k wait=1   # how the check reaches the goals: a line a step, seconds after each
speed: 0.01      # circuit seconds per second, to slow down what is too fast to see
span: 0.1        # circuit seconds across the plot
warm: 2          # circuit seconds run before it is shown; "12 quiet" holds its waves still meanwhile
caption: One or two sentences.
```

A reading's unit may be `?` for yes or no (`read: fuse.blown | Blown, ?`). Keep names short: the
panel beside the picture has room for about 17 letters and the value.

A `demo` takes `design: VB2|...` (a layout file's text), `layout: logic/not_gate` (one that
ships with the mod), or draws its board on the drafting table's grid:

```
supply: 9
part: R 7,3 down 10k          # design code or name, first lead's point, direction, value
trace: 1,1 7,1 7,3            # copper through these points
pin: VCC 1,1
pin: IN 1,6 CLK
```

What stands outside its pins: `drive: IN1 = 5`, `clock: IN1 2` (hertz), `wave: IN1 sine 1k 50m offset 2.5 behind 600`,
`load: OUT1 1k`. Its surroundings: `light: 300`, `temperature: 20`, `iron: 0`, and `redstone` to read
or toggle. Pins are read as `OUT1` (volts) or `OUT1.amps`; parts as `R1.amps`, `R1.volts`, `R1.watts`,
`R1.value`, `E1.glow`, `T1.set`.

A board with an `AERIAL` pin gets a wire on a mast. `station: 610k 60m tone 440` puts a station on the
air: its carrier in hertz, the peak volts it induces in that aerial, and a tone on it (or none; `off`
after it for one that isn't sending yet). `station.on`, `station.volts` and `station.frequency` can be
read and set (`station2` is the second), and `VC1.carrier` is the carrier on a part's first lead in
peak volts, `aerial.amps` and `aerial.watts` what the aerial takes and radiates, `carrier` and `tuned`
the frequency the board runs at and the one its tuned circuit is set to.

A `rig` places blocks and joins their terminals:

```
block: dyn dynamo[facing=north] 0 0 0 rpm=128
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 3 0 0
wire: dyn.+ lamp.+ medium
wire: lamp.- dyn.-
```

A position is x, y, z; y is where the block stands, for big machines the lowest of their blocks, and
no two may share a space. The camera looks north, so x grows to the right and a block with
`facing=south` shows its front.
`yaw`, `pitch` and `zoom` move it (-26, 28 and 1), `tall: 160` limits the picture's height,
`wall:` puts a wall behind the blocks at z 0, for those with `face=wall,facing=south`,
`floor: none` or `floor: minecraft:grass_block` changes the ground, and `labels:` keeps the
terminals' names on show. The reader can turn the view, click a block to work it, and point at it
for its goggle readouts.

A `curve` measures instead of drawing: the lines of a demo or a rig, then

```
x: IN1 0..5 | Input, V        # or: time 0..0.02 | Time, s; "log" after the range
y: OUT1 | Output, V           # one line each
series: R1.value = 1k, 10k | R = %s
steps: 60
settle: 0.05                  # circuit seconds at each point
```

Draw a board as small as the circuit allows: it is shown as large as fits, and part names need
free grid beside the part.

## Pictures and lists

```view
block: lead_acid_battery[facing=south], fuse_box      # blocks standing still, side by side
```

```machine
file: voltaic16                                       # structure/machines/voltaic16.nbt: to turn, open and save
room: 5, 3, 4, 7, 7                                   # only for a building: where one walks in it, from x, y, z to x, y. "Look inside"
                                                      # then takes off its roof, its front and the side wall one looks at
```

Its *Circuit diagram* button wants `guide/diagrams/voltaic16.json` beside the pages. Nobody draws that by hand:
`python3 tools/machines/diagram.py voltaic16` lays it out from the lists the boards are made of (it keeps what
it has laid out in `tools/machines/drawn/`, so only what changed takes time; `--seconds 100` gives a big sheet
more of it). What each board does, in a sentence or two, is in `tools/machines/captions.py`. The check reads the
finished lines back and compares them with the machine, wire by wire.

```recipe
item: prepreg, copper_clad_board                      # recipes that make these
```

```cards
pages: power/dynamo, power/battery                    # links to pages
```

```challenge
id: light                                             # a challenge's steps, ticked as the player's own circuits meet them
```

```path
```

shows the whole way through the mod at a glance. Its stages are the `stage` blocks of `start/index.md`:

```stage
id: light
after: board                                          # only for a stage that branches off: the one it builds on
name: First light
icon: incandescent_lamp
gives: What one gets for it, in a sentence.
needs: What one should have by then.
read: learn/first_lamp                                # pages to read first
make: dynamo | What it is for.                        # ticked once the player has made, picked up or used one
do: light                                             # a challenge, which says itself what it is
```

A stage is done when its challenges are, or with everything made if it has none. Every challenge belongs to one stage, or the check complains.

A challenge is a line in `content/challenge/Challenge.java`, a check in `Trials.java` or `RadioTrials.java`, its words and its
advancement (both from `tools/challenges/texts.py`), and the page `challenges/<id>.md`, whose title is its name. Show its answer
under a folded heading.

A page with an `item:` or `part:` shows its recipes and what it is used in by itself, at the end,
unless it has a `recipe` of its own.
