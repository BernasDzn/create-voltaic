---
part: ANALOG_MUX
summary: A selector switch with eight positions, set by three logic levels.
tags: 4051, multiplexer, demultiplexer, selector, channel, dac
leads:
  COM: The lead that gets joined to one of the eight.
  Y0: Joined to COM when C, B, A read 000. Y1 to Y7 follow in binary.
  A: Counts 1.
  B: Counts 2.
  C: Counts 4.
  INH: High opens every switch. Tie it to ground.
  VEE: Bottom of the signal range: ground, or a negative supply.
  VCC: Supply, up to 18 V above VEE.
  GND: Ground of the logic leads.
---
C, B and A are a number from 0 to 7, and **COM** is joined to the Y lead with that number. It works both ways: eight sensors into one amplifier, or one signal out to eight places.

```demo
supply: 9
part: analog_mux 1,3 right
part: R 1,1 right 10k
part: R 2,2 right 10k
part: R 3,1 right 10k
part: R 8,8 left 100k
part: J 8,2 left 4
part: J 3,7 right 5
trace: 0,6 0,5 7,5 7,3
trace: 0,4 6,4 6,3
trace: 2,2 2,3
trace: 2,1 2,2
trace: 1,0 5,0 5,3
trace: 1,1 1,0
trace: 1,3 1,1
trace: 3,2 3,3
trace: 3,1 3,2
trace: 7,6 6,6
trace: 8,6 7,6
trace: 6,8 6,6
trace: 7,8 6,8
trace: 8,3 8,6
trace: 4,3 4,2
trace: 8,2 8,3
trace: 4,1 4,2
trace: 9,7 8,7
trace: 3,7 3,6
trace: 8,8 8,7
pin: VCC 1,0
pin: GND 6,8
pin: IN 0,4 A
pin: IN 0,6 B
pin: OUT 9,7
read: OUT1 | Output, V
goal: Get 6 V out | OUT1 > 5 and OUT1 < 6.5
solve: B=9 wait=.1
caption: Four voltages from a chain of resistors wait on Y0 to Y3. Click A and B to choose. That makes it a 2-bit converter from digital to analog.
```

## Wiring it

VEE sets how low the signals may go. Put it on ground for signals between 0 V and VCC, or on -5 V and a sound can swing either side of ground while the logic stays between 0 and 5 V.

A closed switch is some tens of ohms, so give COM a light load.
