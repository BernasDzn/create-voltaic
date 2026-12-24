---
part: KEY
order: 4
summary: Closed for exactly as long as you hold it. Redstone beside the board keys it too.
tags: telegraph, morse, hold, momentary
see: parts/button, radio/transmitting, radio/tape
---
**Hold right-click** on the placed key and let go when you want. A redstone signal beside the board closes it as well, so a lever, a Redstone Link or a [Tape Transmitter](guide:radio/tape) can work it for you.

```demo
supply: 12
part: KY 1,0 right
part: BZ 5,1 down 12
trace: 1,0 0,0
trace: 3,0 5,0 5,1
trace: 5,3 0,3
pin: VCC 0,0
pin: GND 0,3
toggle: KY1 | Hold the key
read: BZ1.volts | Buzzer, V
caption: A practice buzzer. Short is a dot, three times as long is a dash.
```
