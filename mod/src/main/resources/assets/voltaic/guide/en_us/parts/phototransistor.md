---
part: PHOTOTRANSISTOR
summary: A transistor with a window: light is its base current.
tags: light, sensor, photodiode, ambient, beam, dark
leads:
  C: Collector, the more positive side.
  E: Emitter, the longer way to ground.
---
Light frees a little current in the base, and the transistor multiplies it a few hundred times. A [photodiode](guide:parts/photodiode) gives microamps in full light. This gives milliamps, enough to work a logic input with one resistor.

```demo
supply: 5
part: PT 3,1 right
part: R 3,2 down 10k
trace: 4,2 4,1
trace: 3,2 4,2
trace: 3,4 3,3
trace: 3,0 3,1
pin: VCC 3,0
pin: GND 3,4
pin: OUT 4,2
light: 300
slider: light 1..10k log = 300 | Light, lux
read: PT1.amps | Current, A
read: OUT1 | Output, V
goal: Find the light that brings the output to half | OUT1 > 2.3 and OUT1 < 2.7
solve: light=200 wait=.5
caption: 10 kΩ from the emitter to ground turns the current into a voltage.
```

```curve
supply: 5
part: PT 3,1 right
part: R 3,2 down 10k
trace: 4,2 4,1
trace: 3,2 4,2
trace: 3,4 3,3
trace: 3,0 3,1
pin: VCC 3,0
pin: GND 3,4
pin: OUT 4,2
light: 300
x: light 1..10k log | Light, lux
y: OUT1 | Output, V
series: R1.value = 1k, 10k, 100k | With %s
caption: The resistor sets how much light it takes. More ohms, more sensitive.
```

## Wiring it

Collector to VCC and a resistor from emitter to ground gives a voltage that **rises** with light. The other way about, resistor on top and emitter on ground, it falls.

For a clean on and off, follow it with a [comparator](guide:parts/comparator_dual) or a [Schmitt inverter](guide:parts/hex_schmitt). On a placed board it sees the light at the board: sky, lamps and the shadow of whoever leans over it.
