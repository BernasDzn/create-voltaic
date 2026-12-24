---
part: BAR_DRIVER
summary: Drives ten LEDs as a level meter, one step for each tenth of its range.
tags: 3914, level meter, vu meter, bar graph, dot, led, indicator
leads:
  V+: Supply, 3 to 25 V.
  V-: Ground.
  SIG: The level to show.
  RLO: Bottom of the range, often ground.
  RHI: Top of the range, often REF.
  REF: 1.25 V above ADJ. The current you draw from it sets the LEDs'.
  ADJ: Foot of the reference, usually ground.
  MODE: Open: one dot. To V+: a whole bar.
  L1: First LED's cathode. L10 is the last.
---
Ten comparators sit on a chain of ten equal resistors between **RLO** and **RHI**. As SIG climbs, it passes them one by one.

```demo
supply: 9
part: bar_driver 2,3 right
part: R 8,7 right 1.2k
part: S 11,2 up
part: E 1,1 down 3
part: E 2,1 down 3
part: E 3,1 down 3
part: E 4,1 down 3
part: E 5,1 down 3
part: E 6,1 down 3
part: E 7,1 down 2
part: E 8,1 down 2
part: E 9,1 down 1
part: E 10,1 down 1
trace: 3,2 3,3
trace: 0,8 6,8 6,6
trace: 8,2 8,3
trace: 2,2 2,3
trace: 7,2 7,3
trace: 5,2 5,3
trace: 9,2 9,3
trace: 0,0 0,7 4,7 4,6
trace: 1,1 0,1
trace: 2,1 1,1
trace: 3,1 2,1
trace: 4,1 3,1
trace: 5,1 4,1
trace: 6,1 5,1
trace: 7,1 6,1
trace: 8,1 7,1
trace: 9,1 8,1
trace: 10,1 9,1
trace: 11,1 10,1
trace: 1,2 1,6 2,6
trace: 8,6 7,6
trace: 8,7 8,6
trace: 5,6 5,5 3,5 3,6
trace: 9,6 9,5 5,5
trace: 9,7 9,6
trace: 9,8 9,7
trace: 6,2 6,3
trace: 11,2 11,6 10,6
trace: 10,2 10,3
trace: 4,2 4,3
pin: VCC 0,0
pin: GND 9,8
pin: IN 0,8
drive: IN1 = 0.6
slider: IN1 0..1.3 = 0.6 | Signal, V
toggle: S1.set | Bar instead of dot
read: supply.amps | Supply, A
goal: Light all ten | E10.glow > 0.3 and E1.glow > 0.3
solve: S1.set=1 IN1=1.3 wait=.2
caption: RHI is on the 1.25 V reference, so each step is 0.125 V.
```

## Wiring it

- **No resistors for the LEDs.** The outputs are current sinks: each LED gets about ten times the current drawn from REF. With 1.2 kΩ from REF to ground that is 10 mA.
- **Another range:** put RHI on whatever voltage should light the last LED, up to 1.5 V below V+.
- For a battery meter, divide the battery's voltage down to SIG and lift RLO to where "empty" should be.

## What kills it

Heat. Ten LEDs in bar mode at 10 mA with 9 V on the chip make 0.6 W; its package sheds 1.4 W. Feed the LEDs from a lower voltage than the chip if you need more.
