---
part: JFET
summary: A transistor that is on until you pull its gate below its source.
tags: fet, junction, n-channel, depletion, amplifier, high impedance
leads:
  G: Gate. Draws no current as long as it stays at or below the source.
  D: Drain.
  S: Source.
---
Other transistors are off until you drive them. A JFET is **on** with its gate at its source, and pinches off as the gate goes negative. At the **pinch-off voltage**, its value, it is shut.

Its gate is a reversed diode, so it takes nothing from what it listens to. That suits it to the first stage after an aerial, a microphone or a crystal.

```demo
supply: 9
part: R 4,1 down 330
part: JF 2,3 right 2
trace: 5,2 4,2
trace: 2,2 4,2
trace: 2,5 2,4
trace: 4,0 4,1
trace: 0,3 1,3
pin: VCC 4,0
pin: GND 2,5
pin: IN 0,3
pin: OUT 5,2
drive: IN1 = -1
slider: IN1 -3..0 = -1 | Gate, V
read: JF1.amps | Drain current, A
read: OUT1 | Drain, V
goal: Pinch it off | OUT1 > 8.95
solve: IN1=-4 wait=.1
caption: 330 Ω to 9 V on the drain, the source on ground. Pull the gate down.
```

```curve
supply: 9
part: R 4,1 down 330
part: JF 2,3 right 2
trace: 5,2 4,2
trace: 2,2 4,2
trace: 2,5 2,4
trace: 4,0 4,1
trace: 0,3 1,3
pin: VCC 4,0
pin: GND 2,5
pin: IN 0,3
pin: OUT 5,2
drive: IN1 = -1
x: IN1 -3..0 | Gate, V
y: JF1.amps | Drain current, A
series: JF1.value = 1, 2, 3 | Pinch-off %s
caption: At zero volts it passes 5 mA for each volt of pinch-off.
```

## Wiring it

You rarely need a negative supply. Put a resistor between the source and ground: the current lifts the source, and the gate, tied to ground through 1 MΩ, is then negative by comparison.

With the gate tied straight to the source, it is a two-lead part that holds its current steady.
