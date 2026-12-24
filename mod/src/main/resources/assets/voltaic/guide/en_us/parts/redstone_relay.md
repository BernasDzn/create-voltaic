---
part: REDSTONE_RELAY
order: 7
summary: A reed that closes when the board gets redstone.
tags: reed, redstone, input, switch
see: parts/key, wiring/solenoid_switch
---
Give the placed board a redstone signal from anywhere beside it, a lever, a button, dust or a Redstone Link, and every reed on it closes. It is the simplest way from redstone into a circuit.

```demo
supply: 5
part: RS 1,0 right
part: R 3,0 right 150
part: E 5,1 down 3
trace: 0,0 1,0
trace: 2,0 3,0
trace: 4,0 5,0 5,1
trace: 5,2 5,3 0,3
pin: VCC 0,0
pin: GND 0,3
toggle: redstone | Redstone at the board
read: E1.amps | LED current, A
caption: Click the reed to give the board a signal.
```

To go the other way, from a circuit to redstone, put a comparator beside the board: it reads the first OUT pin.
