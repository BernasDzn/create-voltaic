---
part: FUSE
order: 2
summary: A wire thin enough to melt first. Its value is the current it carries for ever.
tags: glass fuse, overcurrent, protection, melt
see: parts/polyfuse, wiring/fuse_box
---
The current heats it with its square. A little too much takes a while, far too much takes a moment.

```demo
supply: 12
part: FU 1,0 right 500m
part: R 4,1 down 47
trace: 0,0 1,0
trace: 3,0 4,0 4,1
trace: 4,2 4,4 0,4
pin: VCC 0,0
pin: GND 0,4
slider: R1.value 5..200 log = 47 | Load, Ω
read: FU1.amps | Current, A
plot: FU1.amps | Current, A
span: 10
goal: Blow it | FU1.failed > 0
solve: R1.value=5 wait=5
caption: Lower the load's resistance until it goes. Click the fuse to fit a new one.
```

Put it first after the VCC pin, and rate it at one and a half to twice what the board draws. On a placed board, right-click the blown one with a new one. A [Resettable Fuse](guide:parts/polyfuse) mends itself.
