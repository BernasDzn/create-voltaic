[Machines to print](Machines-to-print) › Reckoning and games

**Counts to 9 minutes 59.9 seconds, and holds a lap time while it runs on.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-stopwatch-10.png" alt="Stopwatch, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-stopwatch-10-b.png" alt="Stopwatch, opened">

</details>

1. Lever down. It shows 0:00.0.
2. **START** sets it going, and stops it.
3. **LAP** holds the number while the time runs on underneath. Press it again to catch up.
4. **RESET** clears it, but only while it is stopped.

## Inside

| Board | Does |
|---|---|
| Keys | three keys to 5 V |
| Brain | a [dual JK](Dual-J-K-flip-flop-VT14027): one half turns over at each START, the other at each LAP. A [timer](Timer-VT555) gives ten beats a second while the first is set |
| Seconds, minutes | four [decade counters](Decade-counter-VT4090) in a chain; the tens of seconds go back at six |
| Four digits | a [segment driver](Seven-segment-driver-VT14511) each, whose latch is what LAP closes |

It is as good a clock as its timer's resistor and capacitor: a second or so an hour.

## See also

| | |
|---|---|
| **[Decade counter (VT4090)](Decade-counter-VT4090)** | Counts from 0 to 9 and starts again. |
| **[Timer (VT555)](Timer-VT555)** | The timer chip: a resistor and a capacitor set how long, and it blinks, delays or pulses. |
| **[Dual J-K flip-flop (VT14027)](Dual-J-K-flip-flop-VT14027)** | Two flip-flops that can set, reset, hold or change over on each clock. |
