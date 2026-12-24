---
part: SERIAL_IN_REGISTER
summary: An eight-bit shift register with every bit on a lead.
tags: 4164, 74164, shift register, serial in, parallel out, delay, running light
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  A: The next bit is A AND B. Join them, or tie one to VCC.
  B: See A.
  CLK: Each rise moves every bit one place along.
  /CLR: Low empties it at once.
  QA: The newest bit. QB to QH hold older ones.
---
On each rise of the [clock](term:clock) QA takes the next bit and every other output takes its neighbour's. A pattern put in at one end walks along to the other.

```demo
supply: 5
part: serial_in_register 0,5 right
part: RN 4,14 right 330
part: E 5,12 down 3
part: E 6,12 down 3
part: E 7,12 down 3
part: E 8,12 down 3
part: E 9,12 down 3
part: E 10,12 down 3
part: E 11,12 down 3
part: E 12,12 down 3
part: B 7,6 up
part: R 8,6 down 10k
part: J 8,8 right 5
trace: 10,13 10,14
trace: 6,12 6,11 3,11 3,8
trace: 9,12 9,4 4,4 4,5
trace: 12,13 12,14
trace: 7,12 7,10 4,10 4,8
trace: 0,5 0,6 1,6 1,8
trace: 0,0 0,5
trace: 5,5 5,6 1,6
trace: 7,6 5,6
trace: 10,12 10,3 3,3 3,5
trace: 8,13 8,14
trace: 7,13 7,14
trace: 8,12 8,9 5,9 5,8
trace: 6,13 6,14
trace: 5,13 5,14
trace: 0,9 0,8
trace: 8,7 8,8 6,8
trace: 13,15 13,8
trace: 4,14 4,15 13,15
trace: 9,13 9,14
trace: 11,13 11,14
trace: 11,12 11,2 2,2 2,5
trace: 5,12 2,12 2,8
trace: 7,5 6,5
trace: 8,6 8,5 7,5
trace: 12,12 12,1 1,1 1,5
pin: VCC 0,0
pin: GND 13,15
pin: IN 0,9 DATA
goal: Get a light to the third LED | E3.glow > 0.3
solve: DATA=5 wait=.02
solve: B1.set=1 wait=.05
solve: B1.set=0 wait=.05
solve: DATA=0 wait=.02
solve: B1.set=1 wait=.05
solve: B1.set=0 wait=.05
solve: B1.set=1 wait=.05
solve: B1.set=0 wait=.05
caption: Click DATA to choose a one or a zero, and press B1 to clock it in.
```

## Wiring it

- **A running light:** a [timer](guide:parts/timer) on CLK, and QH back to A through an [inverter](guide:parts/hex_inverter). It fills up, then empties.
- **A delay:** a signal comes out at QH eight clocks after it went in.
- **A reader for serial data**, when nobody minds that the outputs move while it arrives. If they do, use the [595](guide:parts/shift_register_8).
