---
title: Grid control room
group: work
order: 9
icon: control_cabinet
summary: Two dynamos, a battery and three streets, run from a chair before a wall that shows all of it.
tags: control room, scada, power station, grid, dispatcher, breaker, mimic board, load sharing, shedding
see: power/control_cabinet, power/outstation, power/mimic_board
---
```machine
file: control_room
yaw: 12
pitch: 8
```

It starts by itself. After a few seconds the board has found all eight outstations and drawn the plant behind the wall.

## Things to try

1. **Darken the room.** Right-click *Homes* on the board, and again. Two more touches bring the lamps back.
2. **Turn a dynamo up.** Hold right-click on *Dynamo 1* and drag. It takes load off the other, and some seconds later the control room has shared it out again.
3. **Lose a dynamo.** Go behind the wall and break a creative motor. The battery jumps in. If it isn't enough, *Workshop* is given up, and *Homes* stays lit.
4. **Make a fault.** String a wire from the load side of the *Street* breaker to a − terminal. The breaker falls, and the board says at how many amps, and that the fault is close by. Take the wire away and touch *Street* twice.

The cabinet under the board opens its window: names, knobs, the log, and who is given up first.

## Making it yours

The board is 8 by 4 blocks and has room for a plant four times this size. Put your own [outstations](guide:power/outstation) on the pair of light wires that runs round behind the wall, and they appear on it. Then take the little plant away, and the control room is yours.

In survival, two water wheels or a steam engine take the place of the creative motors, at 128 RPM.
