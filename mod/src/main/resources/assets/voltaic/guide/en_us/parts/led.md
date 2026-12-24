---
part: LED
order: 1
summary: Lights when current flows from A to K. Always give it a resistor.
tags: light, indicator, diode, lamp, colour
leads:
  A: Anode, towards the +.
  K: Cathode, towards ground.
see: parts/rgb_led, parts/resistor, learn/first_board
---
It takes about 2 V to light (3 V for blue and white) and after that hardly any more, however much current flows. So something else must set the current: a resistor.

**R = (supply − 2 V) / 10 mA.** From 5 V that is 300 Ω; from 12 V, 1 kΩ.

```demo
supply: 5
part: R 1,0 right 330
part: E 3,1 down 3
trace: 0,0 1,0
trace: 2,0 3,0 3,1
trace: 3,2 3,3 0,3
pin: VCC 0,0
pin: GND 0,3
slider: R1.value 10..10k log = 330 | Resistor, Ω
slider: E1.value 1..5 = 3 | Colour
read: E1.amps | Current, A
read: E1.volts | Across the LED, V
goal: Burn it out | E1.failed > 0
solve: R1.value=10 wait=2
caption: 20 mA is its rating. Click a dead one to replace it.
```

Its value is the colour: 1 red, 2 yellow, 3 green, 4 blue, 5 white.

## What kills it

About two and a half times its 20 mA, for half a second. It fails open and stays dark. Backwards it only stays off.
