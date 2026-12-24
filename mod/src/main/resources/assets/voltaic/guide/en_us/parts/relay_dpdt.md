---
part: RELAY_DPDT
order: 6
summary: One coil, two sets of contacts.
tags: coil, contact, changeover, dpdt, reversing, latch
leads:
  +: The coil.
  -: The coil's other end.
  COM: The moving contact of each set.
  NO: Joined to its COM while the coil pulls.
  NC: Joined to its COM while it doesn't.
see: parts/relay, parts/motor_driver
---
Two switches that move together. Two things it does that a single one can't:

- **Reverse a motor.** Cross the outer contacts of the two sets, supply on the outside, motor on the two COMs.
- **Remember.** Feed the coil through one of its own contacts and it holds itself in after the button is let go, while the other set does the work.

```demo
supply: 12
part: B 1,3 right
part: R2 5,2 right 12
part: S 6,4 left
part: R 8,3 right 470
part: E 10,3 down 3
trace: 0,1 4,1
trace: 0,3 1,3
trace: 2,3 4,3
trace: 9,2 6,2
trace: 6,3 6,4
trace: 5,4 4,4 4,3
trace: 7,3 8,3
trace: 9,3 10,3
trace: 10,4 10,5 11,5 11,0 0,0 0,1
pin: GND 0,1
pin: VCC 0,3
pin: VCC 9,2
toggle: S1 | Let it hold itself
goal: Light the LED and let go of the button | S1 > 0 and B1 < 1 and E1.glow > 0.3
solve: S1=1 B1=1 wait=0.3
solve: B1=0 wait=0.3
caption: The first set feeds the coil, so one press is enough. Open the switch to let it go.
```
