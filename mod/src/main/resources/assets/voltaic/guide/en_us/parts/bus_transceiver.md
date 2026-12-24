---
part: BUS_TRANSCEIVER
summary: Eight buffers that work either way, to join two buses.
tags: 4245, 74245, bidirectional, bus, transceiver, buffer, direction
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  DIR: High: A drives B. Low: B drives A.
  /OE: High: neither side drives.
  A1: First line on the A side.
  B1: First line on the B side, opposite A1.
---
Memory both listens and talks on the same wires. This sits between two such buses, and **DIR** says who is talking.

| /OE | DIR |  |
|---|---|---|
| 0 | 1 | A drives B |
| 0 | 0 | B drives A |
| 1 | either | apart |

```demo
supply: 5
part: bus_transceiver 1,4 right
part: R 1,8 right 10k
part: R 2,2 right 10k
part: J 1,3 up 2
trace: 0,2 2,2
trace: 10,9 10,7
trace: 0,7 1,7
trace: 0,5 2,5 2,4
trace: 3,2 3,4
trace: 11,2 3,2
trace: 0,8 1,8
trace: 2,8 2,7
trace: 11,6 2,6 2,7
trace: 1,0 1,1
trace: 1,3 1,4
pin: VCC 1,0
pin: GND 10,9
pin: IN 0,8 A
pin: IN 0,2 B
pin: IN 0,7 DIR
pin: IN 0,5 /OE
pin: OUT 11,6 A1
pin: OUT 11,2 B1
read: A1 | A side, V
read: B1 | B side, V
goal: Carry a high from B to A | A < 1 and A1 > 4
solve: DIR=0 A=0 B=5 wait=.05
caption: Each side has a weak signal of its own, through 10 kΩ. Whichever side is driven has to give way.
```

## Wiring it

Turn DIR only while /OE is high, or both sides push at once for a moment. Whatever else is on the side that is being driven has to have let go.
