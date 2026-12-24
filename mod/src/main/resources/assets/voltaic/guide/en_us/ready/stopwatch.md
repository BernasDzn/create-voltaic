---
title: Stopwatch
group: sums
order: 2
icon: timer_chip
summary: Counts to 9 minutes 59.9 seconds, and holds a lap time while it runs on.
tags: stopwatch, clock, time, seconds, lap, counter
see: parts/decade_counter, parts/timer, parts/dual_jk
---
```machine
file: stopwatch
```

1. Lever down. It shows 0:00.0.
2. **START** sets it going, and stops it.
3. **LAP** holds the number while the time runs on underneath. Press it again to catch up.
4. **RESET** clears it, but only while it is stopped.

## Inside

| Board | Does |
|---|---|
| Keys | three keys to 5 V |
| Brain | a [dual JK](guide:parts/dual_jk): one half turns over at each START, the other at each LAP. A [timer](guide:parts/timer) gives ten beats a second while the first is set |
| Seconds, minutes | four [decade counters](guide:parts/decade_counter) in a chain; the tens of seconds go back at six |
| Four digits | a [segment driver](guide:parts/segment_driver) each, whose latch is what LAP closes |

It is as good a clock as its timer's resistor and capacitor: a second or so an hour.
