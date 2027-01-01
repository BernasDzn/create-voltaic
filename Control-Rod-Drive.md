[Nuclear power](Nuclear-power) › The plant

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-rod_drive.png" alt="Control Rod Drive" width="320" align="right">

**A motor that draws a bank of control rods, and a magnet that lets go of them the moment the current is gone.**

The lid of the [Reactor Vessel](Reactor-Vessel) has five places for it: the middle, and the middle of each side. Each moves the rods of its own part of the core. Where no drive stands, the rods stay in for good, so a full core wants all five.

Two circuits, and they are quite different:

- **The magnet** holds the rods to the screw. Give it 120 V all the time. As soon as it gets less than 48 V it lets go, and they fall into the core in little more than a second.
- **The motor** turns the screw. 120 V take the rods from one end to the other in 90 seconds, less volts take longer, and turned round it goes the other way. Without current it stays where it is. It never goes out empty: a switch under the magnet stops it there unless it holds the rods.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-rod_drive-22.png" alt="Open the switch and the rods are in. To fetch them, the screw has to come down after them first.">

*Open the switch and the rods are in. To fetch them, the screw has to come down after them first.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Drop the rods
- [ ] **Try:** Fetch them again, to 10 % or a little more

## One lever for all five

A [Field Controller](Field-Controller) makes a fine lever: wire all five motors side by side to its output. Forward draws the rods, back lets them down, and the first three notches give too little to move anything.

## Dropping them by itself

What stops a reactor is a **gap in the magnets' wire**. So put everything that shall be able to stop it in series there: a knife switch by the door, the contact of a [relay](Relay-and-Contactor) that a [gauge](Reactor-Gauge) works, a breaker. Any one of them is enough, and so is a wire that burns through. It fails to the safe side, because it takes current to keep it running and none to stop it.

A comparator at the drive reads how far its rods are out.

## Terminals

| Terminal | What it is for |
|---|---|
| **magnet** | The magnet, 120 V, half an amp. Either way round. |
| **magnet** | The magnet's other end. |
| **motor, + draws the rods out** | The motor. With + here the rods come out. |
| **motor, + lets them down** | With + here they go down. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-rod_drive-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × [Medium Copper Cable](Wires), [DC Motor](DC-Motor), 2 × Iron Sheet, Brass Casing, 3 × Zinc Ingot | Control Rod Drive |

## See also

| | |
|---|---|
| **[Reactor Vessel](Reactor-Vessel)** | Three by three, five high, with room for 45 fuel assemblies. Splits uranium and boils nothing, if all goes well. |
| **[Field Controller](Field-Controller)** | A lever that swings a generator's field from full reverse to full forward. |
| **[When the lights go out](When-the-lights-go-out)** | The rods fall by themselves. The heat does not stop. How long you have, and how to build so that it doesn't matter. |
