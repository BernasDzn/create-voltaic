---
part: REGULATOR_3V3
summary: Makes 3.3 V from as little as 4.5 V.
tags: 1117, ldo, low dropout, regulator, 3.3 volts, supply
leads:
  GND: Ground. On the left here, not in the middle.
  OUT: 3.3 V. The middle lead.
  IN: 4.5 to 18 V in.
---
An ordinary regulator needs 2 V to spare. This one makes do with about 1 V, so it can work from a 5 V line.

```demo
supply: 5
part: regulator_3v3 2,4 up
part: EL 4,3 down 10u
part: R 3,3 down 33
trace: 3,4 2,4
trace: 4,4 3,4
trace: 4,5 4,4
trace: 3,3 2,3
trace: 4,3 3,3
trace: 5,3 4,3
trace: 0,2 2,2
pin: IN 0,2
pin: OUT 5,3
pin: GND 4,5
drive: IN1 = 5
slider: IN1 0..15 = 5 | Input, V
slider: R1.value 3..1k log = 33 | Load, Ω
read: OUT1 | Output, V
read: U11171.glow * 100 | Chip, °C
goal: Find the lowest input that still gives 3.3 V | IN1 < 4.6 and OUT1 > 3.25
solve: IN1=4.5 wait=.5
caption: Lower the input until the output begins to follow it.
```

## Wiring it

10 µF from OUT to ground, close by; it relies on it to stay steady. Look at the lead order before you lay it: this one's middle lead is the **output**.

The logic chips here all run at 3.3 V, only slower than at 5 V.
