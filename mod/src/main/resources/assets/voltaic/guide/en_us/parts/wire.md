---
part: WIRE
order: 1
summary: The copper itself. Joins two neighbouring points of the board.
tags: copper, trace, track, net
see: boards/layers, parts/via, parts/jumper
---
Drag between points to lay it. Everything it touches is one **net**, at one voltage; the table tints each net by that voltage.

It is a foil 0.6 mm wide, so it warms with the square of its current: 2 A for ever, 5 A hot, 8 A for a minute and a half, 20 A for a few seconds. Then it melts open, and stays open.

```demo
supply: 12
part: R 4,2 down 6
trace: 0,0 4,0 4,2
trace: 4,3 4,5 0,5
pin: VCC 0,0
pin: GND 0,5
slider: R1.value 0.4..30 log = 6 | Load, Ω
read: supply.amps | Current, A
caption: Bring the load down until the traces give up. Click a burnt trace to mend the board.
```

Need more? Lay two side by side, use both sides of the board, or pour a [plane](guide:boards/layers#planes).
