---
item: fuse_box
items: fuse
block: fuse_box[face=wall,facing=south]
group: protect
order: 1
summary: A thin wire that melts before yours do.
tags: fuse, cartridge, overload, short circuit, protection
see: wiring/circuit_breaker, wiring/wire
terminals:
  line: The gland on top. Bring the supply here.
  load: The gland below, towards the load.
---
Put one in the + wire right after every battery and generator, and rate it at or below what the wire behind it can carry.

- **Hold right-click on it and drag** to change the rating: 2, 5, 10, 20, 40 or 100 A.
- Blown? **Right-click with a [Cartridge Fuse](item:voltaic:fuse).** A mechanical arm with a stack of them does it for you.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: fuse fuse_box[face=wall,facing=south] 2 1 0 rating=20
block: load creative_electronic_load[face=floor,facing=south] 4 0 0 mode=0 resistance=12
wall:
wire: bat.+ fuse.line
wire: fuse.load load.+
wire: load.- bat.-
slider: load.resistance 0.5..30 log = 12 | Load, Ω
read: fuse.amps | Current
read: fuse.heat | Fuse heat, %
plot: fuse.amps | Current, A
span: 20
goal: Blow the fuse | fuse.blown > 0
solve: load.resistance=1 wait=6
caption: At 10 A it runs for ever. Turn the load down to a few ohms and watch the fuse's heat climb.
```

It heats with the square of the current, so a motor's starting surge passes but a lasting overload doesn't, and a dead short goes at once.

It is too slow for lightning, which is over before it has melted: that takes a [Surge Arrester](item:voltaic:surge_arrester).

> [!TIP]
> If it blows again straight away, there is a short. Look for a wire from + to − before you fit a bigger fuse.
