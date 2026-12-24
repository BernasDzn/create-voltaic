---
item: circuit_breaker
block: circuit_breaker[face=wall,facing=south,open=false]
group: protect
order: 2
summary: Trips on overcurrent and closes again at a pull of its lever, or a redstone pulse.
tags: breaker, trip, overload, reset, overcurrent
see: wiring/fuse_box, wiring/earth_leakage_breaker, builds/synchronising
terminals:
  line: The brass post on top. Bring the supply here.
  load: The brass post underneath.
---
- **Right-click with an empty hand** to close or open it. A new one is **open**.
- **Hold right-click on it and drag** to change the trip setting: 10, 20, 40, 60, 100 or 160 A.
- A **rising redstone signal closes it**. Redstone never opens it.
- A comparator reads how close it is to tripping: put a lamp on it for a warning.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: cb circuit_breaker[face=wall,facing=south] 2 1 0 rating=20
block: load creative_electronic_load[face=floor,facing=south] 4 0 0 mode=0 resistance=12
wall:
wire: bat.+ cb.line
wire: cb.load load.+
wire: load.- bat.-
toggle: cb.closed | Breaker
slider: load.resistance 0.5..30 log = 12 | Load, Ω
read: cb.amps | Current
read: cb.heat | Near tripping, %
plot: cb.amps | Current, A
span: 20
goal: Make it trip | cb.tripped > 0
solve: cb.closed=1 wait=1
solve: load.resistance=1 wait=6
caption: Close it, then overload it. Close it again once the load is back to normal.
```

A fuse is cheaper; a breaker is for places you would rather not climb to with a fuse in hand. It is also what you use to [join two alternators](guide:builds/synchronising).
