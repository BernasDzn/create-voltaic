---
part: COMPARATOR_DUAL
summary: Two comparators that answer one question: which input is higher?
tags: 393, compare, threshold, sensor, open collector, switch
leads:
  VCC: Supply, 3 to 36 V.
  GND: Ground.
  1IN+: First comparator's + input.
  1IN-: First comparator's - input.
  1OUT: Pulls to ground while IN- is higher than IN+. Otherwise it lets go.
---
An [op-amp](guide:parts/opamp) tries to make its inputs equal. A comparator just says which is higher, and says it in a microsecond or so.

Its output **only pulls down**. With IN+ the higher it lets go, and something else has to pull the line up: a resistor, or the load itself.

```demo
supply: 5
part: comparator_dual 1,1 right
part: T 5,4 up 10k
part: R 0,4 up 330
part: E 0,1 down 3
trace: 5,3 3,3 3,4
trace: 7,3 5,3
trace: 5,4 4,4
trace: 5,6 5,4
trace: 0,5 2,5 2,4
trace: 0,4 1,4
trace: 0,2 0,3
trace: 0,1 1,1
trace: 1,0 1,1
trace: 5,2 5,0 1,0
pin: VCC 1,0
pin: GND 5,6
pin: IN 0,5
pin: OUT 7,3 REF
drive: IN1 = 1
slider: IN1 0..5 = 1 | Input, V
slider: T1.set 0..1 = 0.5 | Threshold
read: REF | Threshold, V
goal: Light the LED with less than 2 V in | IN1 < 2 and E1.glow > 0.3
solve: IN1=1 T1.set=.1 wait=.1
caption: The LED lights while the input is above the threshold.
```

## Wiring it

Put a reference on one input (a divider or a [potentiometer](guide:parts/pot)) and the sensor on the other. For a logic signal, add 10 kΩ from the output to that logic's supply. It need not be the comparator's own, so this is also a way to step from 12 V down to 5 V.

Join outputs freely: any one of them can pull the line down.

## Good to know

A signal that creeps past the threshold makes the output chatter. A resistor of a megohm or so from OUT back to IN+ shifts the threshold a little each time it switches, and that stops it.
