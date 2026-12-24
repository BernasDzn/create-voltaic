---
part: BRIDGE
summary: Four diodes in one block that turn AC into DC.
tags: rectifier, diode, ac, dc, full wave, supply
leads:
  +: The positive output.
  ~: The two AC leads, either way round.
  -: The negative output, usually ground.
---
Whichever AC lead is higher, two of its four diodes steer it to **+** and the other two return through **-**. So both halves of the wave come out the same way up, a hundred humps a second from 50 Hz.

```demo
supply: 12
part: XF 0,1 right 1
part: BR 4,1 right
part: R 7,2 down 1k
part: S 8,3 down
part: EL 7,4 left 100u
trace: 0,0 0,1
trace: 0,6 0,3
trace: 6,4 0,4
trace: 6,3 6,4
trace: 7,3 6,3
trace: 7,2 4,2 4,1
trace: 8,2 7,2
trace: 8,3 8,2
trace: 7,4 8,4
trace: 4,3 3,3
trace: 6,1 6,0 3,0 3,1
pin: IN 0,0
pin: OUT 8,2
pin: GND 0,6
wave: IN1 sine 50 17
toggle: S1.set | Add the 100 µF capacitor
plot: IN1 | AC in, V
plot: OUT1 | DC out, V
speed: 0.04
span: 0.08
goal: Make it smooth | OUT1 > 8 and S1.set > 0.5
solve: S1.set=1 wait=.5
caption: The bare bridge gives humps. An electrolytic fills the gaps between them.
```

## Wiring it

AC to the two **~** leads. **-** is the new ground, so the AC side must not share that ground: feed it from a [transformer](guide:parts/transformer), as here, or from an alternator of its own. Follow it with an [electrolytic](guide:parts/electrolytic), and a [regulator](guide:parts/regulator_5v) if the volts matter.

## Good to know

The current passes two diodes on its way, so you lose about 1.4 V. Past an amp or two the block gets hot: it sheds 4 W, and at half as much again for a few seconds it fails short.
