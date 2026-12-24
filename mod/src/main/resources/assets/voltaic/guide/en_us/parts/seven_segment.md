---
part: SEVEN_SEGMENT
summary: Eight LEDs shaped into a digit and a point.
tags: display, digit, number, led, common cathode, readout
leads:
  a: Top bar. b and c follow down the right, d is the bottom, e and f go up the left.
  g: Middle bar.
  DP: Decimal point.
  CC: Common cathode. The two are one piece of metal; ground either.
---
Seven bars make every digit, and an eighth LED is the point. Each has its own [anode](term:anode); they share their cathodes at **CC**.

```demo
supply: 5
part: SS 3,2 right 1
part: R 8,2 down 330
part: R 6,1 right 330
part: R 5,8 right 330
part: R 1,5 down 330
part: R 1,7 right 330
part: R 2,4 up 330
part: R 1,3 up 330
trace: 1,2 3,2
trace: 2,3 4,3 4,2
trace: 7,1 7,2
trace: 6,8 6,7
trace: 5,2 5,7
trace: 8,8 8,6 5,6
trace: 0,2 0,1 6,1
trace: 1,6 4,6 4,7
trace: 0,3 1,3
trace: 0,7 1,7
trace: 0,8 5,8
trace: 0,0 8,0 8,2
trace: 0,4 2,4
trace: 0,5 1,5
trace: 2,7 3,7
trace: 8,3 6,3 6,2
pin: IN 0,0 a
pin: IN 0,2 b
pin: IN 0,8 c
pin: IN 0,5 d
pin: IN 0,7 e
pin: IN 0,4 f
pin: IN 0,3 g
pin: GND 8,8
drive: b = 5
drive: c = 5
goal: Show a 7 | a > 4 and b > 4 and c > 4 and d < 1 and g < 1
solve: a=5 b=5 c=5 d=0 e=0 f=0 g=0 wait=.2
caption: Click the inputs to light the bars. Can you write a 7? A 2?
```

## Wiring it

CC to ground and a resistor of about 330 Ω in front of **every** segment. Its value picks the colour: 1 red, 2 yellow, 3 green, 4 blue, 5 white.

You will seldom drive it by hand. The [segment driver](guide:parts/segment_driver) takes a number in binary and works the seven bars.

| Digit | Bars |
|---|---|
| 0 | a b c d e f |
| 1 | b c |
| 2 | a b d e g |
| 3 | a b c d g |
| 4 | b c f g |
| 5 | a c d f g |
| 6 | a c d e f g |
| 7 | a b c |
| 8 | all seven |
| 9 | a b c d f g |

## What kills it

More than about 50 mA in one bar: a segment straight on 5 V without its resistor is gone in a blink.
