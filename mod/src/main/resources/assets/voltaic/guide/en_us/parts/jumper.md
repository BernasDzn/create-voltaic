---
part: JUMPER
order: 2
summary: A bare wire link that hops over traces on the same layer.
tags: link, bridge, cross, wire
see: parts/via, boards/layers
---
Two traces can't cross on one layer. A jumper goes over: its two feet are joined, and the points between them are left alone. It spans two to five points.

```demo
supply: 5
part: J 1,2 right 2
part: R 4,2 right 330
part: E 6,2 right 3
trace: 0,2 1,2
trace: 2,0 2,4
trace: 3,2 4,2
trace: 5,2 6,2
trace: 7,2 7,4
pin: VCC 0,2
pin: OUT 2,0 OTHER
pin: GND 7,4
read: E1.amps | Through the link, A
caption: The link carries the LED's current over the vertical trace without touching it.
```
