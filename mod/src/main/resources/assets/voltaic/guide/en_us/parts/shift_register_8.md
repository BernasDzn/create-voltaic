---
part: SHIFT_REGISTER_8
summary: Eight outputs from three wires: send the bits one by one, then show them all at once.
tags: 4595, 74595, shift register, serial, latch, outputs, led, expander
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  SER: The next bit.
  SRCLK: Each rise shifts the bits along by one and takes SER in at QA.
  RCLK: A rise puts the shifted bits on the outputs.
  QA: First output: the newest bit. QB to QH follow.
  QH': Out to the next chip's SER.
  /CLR: Low empties the shift register. Tie it to VCC.
  /OE: High lets go of the outputs. Tie it to ground.
---
Bits march in at **SER**, one for each rise of **SRCLK**, while the outputs stand still. When all are in place, a rise of **RCLK** shows them.

```demo
supply: 5
part: shift_register_8 2,2 right
part: RN 0,8 right 330
part: E 1,6 down 3
part: E 2,6 down 3
part: E 3,6 down 3
part: E 4,6 down 3
part: E 5,6 down 3
part: E 6,6 down 3
part: E 7,6 down 3
part: E 8,6 down 3
part: B 9,1 right
part: R 10,3 down 10k
part: B 7,0 down
part: R 6,1 left 10k
part: J 4,1 left 3
trace: 4,7 4,8
trace: 8,0 8,2
trace: 7,0 8,0
trace: 9,1 8,1
trace: 2,2 2,0 7,0
trace: 10,3 7,3 7,2
trace: 10,1 10,3
trace: 6,7 6,8
trace: 3,6 3,5
trace: 5,6 5,5
trace: 10,4 10,5 9,5
trace: 9,9 9,5
trace: 0,8 0,9 9,9
trace: 5,2 5,4 10,4
trace: 5,1 5,2
trace: 6,1 6,2
trace: 7,1 6,1
trace: 1,7 1,8
trace: 2,7 2,8
trace: 8,7 8,8
trace: 7,6 7,5
trace: 1,6 1,3 3,3 3,2
trace: 6,6 6,5
trace: 2,6 2,5
trace: 7,7 7,8
trace: 5,7 5,8
trace: 8,6 8,5
trace: 0,1 1,1
trace: 4,1 4,2
trace: 3,7 3,8
trace: 4,6 4,5
pin: VCC 8,0
pin: GND 9,9
pin: IN 0,1 SER
goal: Light the first and the third | E1.glow > 0.3 and E2.glow < 0.05 and E3.glow > 0.3
solve: SER=5 wait=.02
solve: B1.set=1 wait=.05
solve: B1.set=0 wait=.05
solve: SER=0 wait=.02
solve: B1.set=1 wait=.05
solve: B1.set=0 wait=.05
solve: SER=5 wait=.02
solve: B1.set=1 wait=.05
solve: B1.set=0 wait=.05
solve: B2.set=1 wait=.05
solve: B2.set=0 wait=.05
caption: Set SER, then press B1 to shift. Press B2 to show what has been shifted. To make 1 0 1: shift a one, a zero and a one.
```

## Wiring it

/CLR to VCC, /OE to ground. For sixteen outputs, take QH' to the SER of another one and join their two clocks: still three wires.

The older [shift register](guide:parts/serial_in_register) shows its bits as they march by. That does for LEDs, but not for relays.
