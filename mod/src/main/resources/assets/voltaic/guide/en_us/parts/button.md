---
part: BUTTON
order: 2
summary: Closed while you press it, for half a second at a click.
tags: push, momentary, press
see: parts/switch, parts/key
---
**Right-click it** on the placed board: it stays down for half a second. To hold something for as long as you like, use a [Telegraph Key](guide:parts/key).

```demo
supply: 5
part: B 1,0 right
part: R 5,1 down 10k
part: C 3,1 down 220u
trace: 0,0 1,0
trace: 2,0 7,0
trace: 3,0 3,1
trace: 5,0 5,1
trace: 3,2 3,4 0,4
trace: 5,2 5,4 3,4
pin: VCC 0,0
pin: GND 0,4
pin: OUT 7,0
read: OUT1 | Output, V
plot: OUT1 | Output, V
span: 12
goal: Press the button | OUT1 > 4
solve: B1=1 wait=0.5
caption: The press fills the capacitor, and the resistor empties it over a few seconds.
```

Real contacts bounce, and so do these: a press can count as several. A capacitor across the button, or a [Schmitt trigger](guide:parts/hex_schmitt) after it, cleans it up.
