---
part: REGULATOR_5V
summary: Turns anything from 7 to 35 V into a steady 5 V.
tags: 7805, regulator, supply, voltage, linear, 5 volts
leads:
  IN: 7 to 35 V in.
  GND: Ground.
  OUT: 5 V, up to about 2 A if it can stay cool.
---
Three leads, and logic chips have their 5 V whatever the battery does. It compares its output with a reference made inside and opens or closes a transistor between IN and OUT until they agree.

```demo
supply: 12
part: regulator_5v 2,3 right
part: EL 4,4 left 10u
part: R 4,5 left 50
trace: 5,3 4,3
trace: 4,4 4,3
trace: 4,5 4,4
trace: 0,3 2,3
trace: 3,4 3,3
trace: 3,5 3,4
trace: 2,5 3,5
pin: IN 0,3
pin: OUT 5,3
pin: GND 2,5
drive: IN1 = 12
slider: IN1 0..30 = 12 | Input, V
slider: R1.value 3..1k log = 50 | Load, Ω
read: OUT1 | Output, V
read: OUT1 / R1.value | Load current, A
read: U78051.glow * 100 | Chip, °C
goal: Overheat it until it cuts back | U78051.glow > 1.5
solve: IN1=20 R1.value=3 wait=20
caption: Raise the input and the load together, and watch the temperature.
```

```curve
supply: 12
part: regulator_5v 2,3 right
part: EL 4,4 left 10u
part: R 4,5 left 50
trace: 5,3 4,3
trace: 4,4 4,3
trace: 4,5 4,4
trace: 0,3 2,3
trace: 3,4 3,3
trace: 3,5 3,4
trace: 2,5 3,5
pin: IN 0,3
pin: OUT 5,3
pin: GND 2,5
drive: IN1 = 12
x: IN1 0..15 | Input, V
y: OUT1 | Output, V
series: R1.value = 10, 1k | Into %s
settle: 0.02
caption: It needs about 2 V more than it gives.
```

## Wiring it

IN and OUT each want a capacitor to ground close by: 10 µF does. Ground is the middle lead.

## Good to know

**It burns off the difference.** 0.5 A from 12 V down to 5 V is 3.5 W of heat, and the chip warms by 15 °C for each watt. At about 165 °C it cuts back until it has cooled, so an overloaded one flickers rather than dies. It also holds a short to about 2 A.

**Two side by side don't share by themselves.** A warm one gives a few hundredths of a volt more than a cold one. So the warmest takes all of the load and gets warmer still. Put a [resistor](guide:parts/resistor) of 0.22 Ω behind each output, and they carry the same.

## What kills it

More than 40 V across it. Then it shorts, and the input arrives at everything behind it.
