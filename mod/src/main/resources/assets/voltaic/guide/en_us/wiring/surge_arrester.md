---
item: surge_arrester
block: surge_arrester[face=wall,facing=south]
group: earth
order: 4
summary: Stands between your line and the earth, does nothing for years, and swallows a lightning stroke.
tags: lightning, surge, thunder, storm, varistor, protection, spike, overvoltage
see: wiring/lightning, wiring/earthing, parts/varistor
terminals:
  line_a: One wire of the line, on top. Which of the two doesn't matter.
  line_b: The other wire of the line.
  earth: To an earth stake, the same one the machine's frame is on.
---
Each wire of the line gets a stack of varistor discs to earth. At the line's own voltage they pass microamps. When lightning pushes the line to a hundred thousand volts they pass thousands of amps, and the line stays under a thousand.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: _ minecraft:stripped_spruce_log 2 0 0
block: _ minecraft:stripped_spruce_log 2 1 0
block: pole wire_connector[facing=up] 2 2 0
block: heater electric_heater[facing=south] 5 0 0
block: arr surge_arrester[face=floor,facing=south] 5 0 2
block: sw knife_switch[facing=east] 3 0 3
block: stake earth_stake 6 0 3 resistivity=60
floor: minecraft:grass_block
wire: bat.+ pole.+
wire: bat.- pole.-
wire: pole.+ heater.+
wire: pole.- heater.-
wire: heater.+ arr.line_a 1m
wire: heater.- arr.line_b 1m
wire: arr.earth sw.line 2m
wire: sw.load stake.post 2m
wire: heater.earth stake.post 2m
toggle: sw.closed | Arrester earthed
toggle: pole.strike | Lightning
toggle: heater.fault | Heater burnt through
read: arr.surges | Surges counted
read: arr.greatest | Greatest, kA
read: arr.wear | Discs used up, %
warm: 1
goal: Have the line struck and the heater still whole | arr.surges > 0 and heater.fault < 1
solve: sw.closed=1 wait=0.5
solve: pole.strike=1 wait=0.5
caption: Let lightning into the pole with the switch open: it goes through the heater's winding. Mend the heater, close the switch, and strike again.
```

## Putting one up

1. Mount it **right beside what it protects**. In the time a surge takes, ten blocks of wire are a wall: an arrester at the far end of the line comes too late.
2. Wire its two top posts to the machine's + and −.
3. Wire its earth to the stake that the machine's **frame** is on, with two or three blocks of wire at most. Then frame and line go up together, and there is nothing between them to break through.
4. **Hold right-click on it and drag** to the voltage of the line. Set too low, it leaks, runs hot and fails.

A second one where the line comes in, at the generator, protects that end.

## What it tells you

The counter in its foot counts every surge that went to earth. Goggles show the last one and the greatest in amps, and how much is left of its discs. A comparator reads that too: 15 as new, 0 when it is spent.

An ordinary stroke takes a sixth of it or less, the greatest ones all of it. Spent, it is a short to earth until its foot blows off, and the wheels turn red. A [fuse](item:voltaic:fuse_box) before it clears that short sooner. **Right-click with 4 [varistors](guide:parts/varistor)** to put in new discs.
