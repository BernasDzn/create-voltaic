---
item: earth_leakage_breaker
block: earth_leakage_breaker[face=wall,facing=south,open=false]
group: earth
order: 2
summary: Trips in a blink when current goes out and doesn't come back. It saves people.
tags: rcd, gfci, residual current, elcb, shock, safety
see: wiring/earthing, wiring/circuit_breaker
terminals:
  line_in: The supply's line, on top.
  neutral_in: The supply's neutral, on top.
  line_out: The line to the load, underneath.
  neutral_out: The neutral from the load. It must come back through here.
---
Both wires of the circuit go through one iron core. If everything that goes out comes back, the core sees nothing. Whatever leaks away through a wet machine, or through you, is missing on the way back, and at about three quarters of the setting it trips: in 45 ms, and under 20 for a big leak.

```rig
block: ac creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=240
block: s1 earth_stake 0 0 1 resistivity=60
block: el earth_leakage_breaker[face=wall,facing=south] 2 1 0 closed=1
block: m induction_motor[facing=south] 4 0 0 load=0.2
block: s2 earth_stake 5 0 1 resistivity=60
wall:
wire: ac.+ el.line_in
wire: ac.- el.neutral_in
wire: el.line_out m.+
wire: el.neutral_out m.-
wire: ac.- s1.post light
wire: m.earth s2.post light
floor: minecraft:grass_block
toggle: el.closed | Breaker
toggle: el.test | Test button
toggle: m.fault | Broken insulation
read: el.residual | Leakage, mA
read: el.amps | Load current
warm: 1
goal: Trip it with a fault on the motor | el.tripped > 0
solve: m.fault=1 wait=1
caption: The motor's frame has its own stake. A few amps through the soil would never blow a fuse, but they trip this.
```

- **Right-click with an empty hand** throws it on or off. A new one is off.
- **Sneak-right-click while it is on** presses the test button. It must trip; if it doesn't, it is dead or wired wrong.
- **Sneak-right-click while it is off** changes the setting: **30 mA** to protect people, 100 or 300 mA to protect against fire.
- A comparator reads the [leakage](term:leakage) against the setting, so a lamp can warn you about a damp machine.

> [!IMPORTANT]
> It doesn't trip on overload. Keep a fuse or a circuit breaker in the same circuit.
