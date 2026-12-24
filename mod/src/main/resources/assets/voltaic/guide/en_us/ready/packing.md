---
title: Packing line
group: work
order: 3
icon: create:packager
summary: A belt fills a box, stops at the number you set, and a Packager wraps it.
tags: packing, belt, box, packager, factory, count, batch, conveyor, motor, clutch
see: parts/magnitude_comparator, machines/dc_motor, wiring/relay
---
```machine
file: packing
```

1. Lever down. Three seconds later the belt is up to speed.
2. Put goods in the **barrel on the right**.
3. Press **+** for how many go in a box, 1 to 9. At 0 it waits.

It counts them into the box at the end of the belt, stops the belt, has the Packager wrap the box, and starts over. The packages land in the lower barrel; **BOXES** counts them, and **CLEAR** sets that back.

## Inside

| Board | Does |
|---|---|
| Counter | a [decade counter](guide:parts/decade_counter) takes a pulse from the Content Observer over the funnel. A [magnitude comparator](guide:parts/magnitude_comparator) says when it is as many as you set |
| Size, boxes | the keys and their counters |
| Light | green while it runs, red at a full box; a comparator behind it works the clutch and the Packager |
| Drive | an [optocoupler](guide:parts/optocoupler) and an [IGBT](guide:parts/igbt) close the motor's contactor |
| Four digits | in the box, to a box, and boxes done |

The [motor](item:voltaic:dc_motor) runs on 120 V and turns the belt through gears and a clutch. The clutch stops the belt at once, which switching the motor would not.
