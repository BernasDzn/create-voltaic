---
part: RGB_LED
summary: Red, green and blue LEDs under one lens, for any colour you can mix.
tags: led, colour, color, light, mix, common cathode
leads:
  R: Red anode.
  K: The cathode all three share, to ground.
  G: Green anode.
  B: Blue anode.
---
Three LEDs so close together that the eye adds them up. Red and green make yellow, all three make white.

```demo
supply: 5
part: R 0,1 right 150
part: R 0,3 right 100
part: R 1,5 up 100
part: LC 2,1 down
trace: 2,4 1,4
trace: 0,2 0,3
trace: 2,3 1,3
trace: 2,1 1,1
trace: 0,0 0,1
trace: 3,5 3,2 2,2
trace: 0,5 1,5
pin: IN 0,0 RED
pin: IN 0,2 GREEN
pin: IN 0,5 BLUE
pin: GND 3,5
drive: RED = 5
drive: BLUE = 2.5
slider: RED 0..5 = 5 | Red, V
slider: GREEN 0..5 = 0 | Green, V
slider: BLUE 0..5 = 3 | Blue, V
goal: Mix a cyan | RED < 1.5 and GREEN > 4 and BLUE > 4
solve: RED=0 GREEN=5 BLUE=5 wait=.2
caption: Each colour has its own resistor. Slide and mix.
```

## Wiring it

K to ground, and **a resistor for each colour**: 100 to 330 Ω from 5 V. One resistor in the common lead doesn't do, because the red LED needs least voltage and takes all the current.

Red lights from 1.8 V, green and blue need about 3 V, so give red a little more resistance to match.

## What kills it

More than about 50 mA in any one of the three. One burnt LED counts as a burnt part.
