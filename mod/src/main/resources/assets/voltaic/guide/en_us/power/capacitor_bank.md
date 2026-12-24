---
item: capacitor_bank
group: control
order: 3
block: capacitor_bank[facing=south,steps=2]
summary: Cancels the lagging current of motors and furnaces on a 2400 V line.
tags: power factor, reactive power, kvar, correction, ac
see: principles/power_factor, power/alternator, machines/arc_furnace
terminals:
  +: Across the 2400 V line, beside the loads.
  -: The other side of the line.
  earth: The steel frame.
---
Motors, transformers and the arc furnace draw a magnetising current that sloshes back and forth and does no work, but still heats every cable and loads the alternator. A capacitor draws the opposite current. Put one on the same line and they feed each other instead.

Four steps of 5 kVAr:

- **Hold right-click on it and drag** to put 0 to 4 steps in.
- A **redstone signal** overrides it: one step for each quarter of the signal.
- Lamps on the front show the steps that are in. A step taken out must drain through its bleeder before it can go back.

```rig
block: ac creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=2400 resistance=5
block: caps capacitor_bank[facing=south] 2 0 0
block: arc arc_furnace[facing=south] 5 0 0 melting=1
wire: ac.+ caps.+
wire: caps.+ arc.+
wire: arc.- caps.-
wire: caps.- ac.-
slider: caps.steps 0..4 = 0 | Steps in
read: ac.amps | From the source
read: -ac.watts | Real power, W
read: ac.pf | Power factor
warm: 1
goal: Bring the source's current down as far as it goes | caps.steps >= 3
solve: caps.steps=1 wait=2
solve: caps.steps=2 wait=2
solve: caps.steps=3 wait=2
solve: caps.steps=4 wait=2
caption: The furnace takes the same power throughout. Watch the current from the source fall as you add steps.
```

[Power factor](guide:principles/power_factor) explains where the extra current comes from.
