---
part: COIN_CELL
summary: A 3 V battery on the board, good for a few milliamps for a few days.
tags: battery, lithium, backup, power, cell
leads:
  +: Plus, 3 V.
  -: Minus.
---
Three volts without a wire to the grid. It holds 225 mAh and no more: at 1 mA that is 225 hours, at 10 mA about 22.

```demo
supply: 3
part: BC 6,3 left
part: S 7,3 down
part: R 7,6 left 47
part: E 5,6 left 1
trace: 7,3 6,3
trace: 5,6 6,6
trace: 3,6 3,3
trace: 4,6 3,6
trace: 7,6 7,4
pin: GND 3,6
toggle: S1.set | Switch on
read: BC1.amps | Current, A
read: BC1.glow * 100 | Left in the cell, %
caption: The board has no supply pin at all. The cell does the work.
```

## Wiring it

It is a source like any other: + to what you feed, - to the board's ground. It keeps a small circuit going when the supply fails, through a [Schottky diode](guide:parts/schottky) so that the supply doesn't try to charge it.

## Good to know

- Its own 12 Ω limits it to about 0.25 A into a short, and less as it empties.
- The voltage hardly moves until the last tenth of its charge, then sags quickly. Goggles show what is left.
- It is not rechargeable. When it is flat, right-click it with a fresh one in hand.
