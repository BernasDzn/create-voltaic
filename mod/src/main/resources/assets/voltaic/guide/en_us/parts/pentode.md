---
part: PENTODE
order: 2
summary: A valve whose current hardly depends on the anode voltage. The one for power.
tags: valve, vacuum tube, screen grid, power, output, amplifier
leads:
  A: Anode. To the supply through the load.
  G2: Screen grid. To a steady high voltage.
  G1: Control grid. A few volts below the cathode.
  K: Cathode.
  H: Heater, 6.3 V between the two.
see: parts/triode, parts/transformer, parts/speaker
---
A triode's [anode](term:anode) swings, and by swinging it works against its own grid. The **screen** stands between them at a fixed voltage, so the [cathode](term:cathode) never notices. The anode current then depends on the grid alone.

```curve
supply: 5
part: PE 3,3 right 11
trace: 3,2 3,0
trace: 4,2 5,2
trace: 2,3 0,3
trace: 4,4 3,4
trace: 4,4 4,5 6,5
trace: 6,3 4,3
pin: IN 3,0 A
pin: IN 5,2 SCREEN
pin: IN 0,3 G
pin: IN 6,3 HEATER
pin: GND 6,5
drive: HEATER = 6.3
drive: SCREEN = 150
warm: 12
x: A 0..250 | Anode, V
y: -A.amps*1000 | Anode current, mA
series: G = -2, -5, -8, -11 | Grid %s V
steps: 40
settle: 0.02
caption: Compare the triode's lines: these lie flat.
```

It suits a loudspeaker, through a [transformer](guide:parts/transformer), and the last stage of a transmitter.

> [!WARNING]
> Never leave the screen connected with the anode open. The screen then takes the whole current, and it is only a thin wire.
