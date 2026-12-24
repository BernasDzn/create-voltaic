---
part: QUAD_BUFFER
summary: Four buffers that can let go of their outputs, so several can share a wire.
tags: 4125, 74125, tri-state, three-state, buffer, bus, driver
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1/OE: Low: 1Y follows 1A. High: 1Y lets go.
  1A: First buffer's input; the others are numbered 2 to 4.
  1Y: First buffer's output.
---
An ordinary output is always either high or low. This one has a third state: **nothing**. With /OE high it lets go, as if it weren't there, and something else can have the wire.

| /OE | A | Y |
|---|---|---|
| 0 | 0 | 0 |
| 0 | 1 | 1 |
| 1 | either | lets go |

```demo
supply: 5
part: quad_buffer 1,2 right
part: R 8,4 down 330
part: E 8,6 left 3
part: R 2,1 right 330
part: E 7,1 right 1
trace: 0,3 0,4 2,4 2,5
trace: 7,6 7,5
trace: 7,7 7,6
trace: 1,0 1,2
trace: 2,1 1,1
trace: 7,1 3,1
trace: 8,4 3,4 3,5
trace: 8,1 8,4
trace: 9,2 8,2
trace: 0,5 1,5
trace: 8,6 8,5
pin: VCC 1,0
pin: GND 7,7
pin: IN 0,3 A
pin: IN 0,5 /OE
pin: OUT 9,2 Y
read: Y | Output, V
goal: Make it let go | Y > 1.5 and Y < 3.5
solve: /OE=5 wait=.05
caption: Green means it pushes up, red that it pulls down. When it lets go, current runs through both and they glow faintly together.
```

## Wiring it

Join the outputs of several buffers to one line and pull **one** /OE low at a time. That is a bus. Two at once, one high and one low, fight each other through nothing but their transistors.

Give the line a [pull-up](guide:parts/resistor_network) if it must read as something while nobody drives it.
