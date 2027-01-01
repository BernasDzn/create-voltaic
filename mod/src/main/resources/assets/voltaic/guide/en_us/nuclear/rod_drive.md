---
item: rod_drive
block: rod_drive[facing=south]
group: plant
order: 2
summary: A motor that draws a bank of control rods, and a magnet that lets go of them the moment the current is gone.
tags: control rod, scram, trip, magnet, motor, fail safe, shutdown
see: nuclear/reactor_vessel, power/field_controller, nuclear/blackout
terminals:
  magnet_a: The magnet, 120 V, half an amp. Either way round.
  magnet_b: The magnet's other end.
  motor_out: The motor. With + here the rods come out.
  motor_in: With + here they go down.
---
The lid of the [Reactor Vessel](item:voltaic:reactor_vessel) has five places for it: the middle, and the middle of each side. Each moves the rods of its own part of the core. Where no drive stands, the rods stay in for good, so a full core wants all five.

Two circuits, and they are quite different:

- **The magnet** holds the rods to the screw. Give it 120 V all the time. As soon as it gets less than 48 V it lets go, and they fall into the core in little more than a second.
- **The motor** turns the screw. 120 V take the rods from one end to the other in 90 seconds, less volts take longer, and turned round it goes the other way. Without current it stays where it is. It never goes out empty: a switch under the magnet stops it there unless it holds the rods.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=90
block: sw knife_switch[facing=south,open=false] 2 0 0
block: fc field_controller[facing=south] 2 0 2 notch=0
block: d rod_drive[facing=south] 5 0 0 rod=60
wire: bat.+ sw.line
wire: sw.load d.magnet_a
wire: d.magnet_b bat.-
wire: bat.+ fc.supply+
wire: bat.- fc.supply-
wire: fc.field_out+ d.motor_out
wire: fc.field_out- d.motor_in
toggle: sw.closed | Magnet
slider: fc.notch -10..10 = 0 | Lever, notches
read: d.rod | Rods out, %
read: d.carriage | Screw, %
read: d.magnet | Magnet
plot: d.rod 0..100 | Rods out, %
span: 60
speed: 3
warm: 1
goal: Drop the rods | d.rod < 1
goal: Fetch them again, to 10 % or a little more | sw.closed > 0 and d.rod > 10 and d.rod < 40
solve: sw.closed=0 wait=4
solve: sw.closed=1 wait=1
solve: fc.notch=-10 wait=80
solve: fc.notch=10 wait=20
caption: Open the switch and the rods are in. To fetch them, the screw has to come down after them first.
```

## One lever for all five

A [Field Controller](item:voltaic:field_controller) makes a fine lever: wire all five motors side by side to its output. Forward draws the rods, back lets them down, and the first three notches give too little to move anything.

## Dropping them by itself

What stops a reactor is a **gap in the magnets' wire**. So put everything that shall be able to stop it in series there: a knife switch by the door, the contact of a [relay](item:voltaic:relay) that a [gauge](item:voltaic:reactor_gauge) works, a breaker. Any one of them is enough, and so is a wire that burns through. It fails to the safe side, because it takes current to keep it running and none to stop it.

A comparator at the drive reads how far its rods are out.
