[Power](Power) › Control room

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-control_cabinet.png" alt="Control Cabinet" width="320" align="right">

**The head of a control room. It draws your whole network live, works every breaker in it, shares the load and finds faults.**

Once a base has three generators and ten breakers, a dark street means a walk. With a control room you see it from your chair: what every machine makes, what every street takes, which breaker fell and how many blocks behind it the wire is broken. Then you click it closed again.

It takes three things:

1. An [Outstation](Outstation) on each breaker, generator and battery.
2. A pair of **light wires** from one outstation to the next, in any order, and to this cabinet.
3. A supply for the cabinet, 20 W, and 2 W more for each block of a board. The outstations live off the pair and need none.

A [Mimic Board](Mimic-Board) on the wall is optional: the cabinet has a window of its own.

> **Tip:** There is a [finished control room](Grid-control-room) to print and look at.

## Its window

Right-click the cabinet. It finds the outstations by itself, follows the wires between their machines, and draws the network as one line: generators above the bus, streets below it. Bright pieces run along whatever carries current, in the direction the power goes.

- **Drag** the drawing to move it, **scroll** to go nearer.
- **Click** a breaker or a machine to read it on the right, and to work it: **Open** and **Close**, or its knob.
- Type a **name** there. It is what the board and the log call it from then on.
- Below is the **log**: what tripped, what was switched and by whom, with the time.

An alarm keeps its red ring, and the cabinet its red lamp, until you click **Seen**.

## Sharing the load

Two dynamos on one bus never carry the same by themselves. The one that runs a little faster takes nearly everything, and burns first.

Switch **Share** on, and **Takes its share** at each generator that should join in. The control room then turns their knobs a little at a time until all of them carry the same part of what they can, and the bus stands at the volts under **Hold**. When all of them are full it lets the volts sink by up to 3 %, which stops batteries from charging before anybody goes dark.

| Machine | Knob it turns |
|---|---|
| [Dynamo](Dynamo), [Station Dynamo](Station-Dynamo) | its field |
| [Alternator](Alternator) | its field for volts. For load, the **Rotation Speed Controller** on its shaft |
| any of them with a [Voltage Regulator](Voltage-Regulator) | the regulator's |

For the last two, put an outstation on the speed controller or the regulator too, and name it at the generator, under **Whose knob**.

## When there isn't enough

Switch **Give up** on, and number the streets under **Given up**: 1 goes first, 9 last, and one with **-** never goes. When the volts sink by a tenth, or the generators carry too much, or an almost empty battery is all that is left, the control room opens them one by one until the rest is safe. Each comes back by itself as soon as there is room for what it drew.

So a windless night costs you the workshop, and not the lights.

## Finding a fault

When a breaker trips on a short circuit, its outstation keeps the amps and the volts of that moment. From those two and the wire that leaves the breaker it works out how far the current went, and the log says so: *Street tripped at 289 A, fault 42 blocks away*. Follow the wire that far, and look for what is burnt.

It is as good as the measurement. Several branches behind one breaker, or lamps that were on, put it off by some blocks.

## In a blackout

A battery inside carries the cabinet, its board and all outstations for some minutes: long enough to open what caused it and to start again. Feed the cabinet from the battery side of your bus and it lasts as long as that.

| Lamp | Means |
|---|---|
| green | all well |
| amber | no outstation answers, or the pair is shorted |
| red | something tripped, or is lost |
| dark | no supply, and its battery is empty |

A comparator reads the number of alarms.

## Terminals

| Terminal | What it is for |
|---|---|
| **Control line** | The control line, a pair of light wires to all outstations. Either way round. |
| **Control line** | The other wire of the pair. |
| **supply +** | Supply, 40 to 280 V, DC or AC. |
| **supply −** | The supply's other side. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-control_cabinet-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Signal Relay, Glass Pane, Brass Casing, 2 × Brass Sheet, [Lead-Acid Battery](Lead-Acid-Battery) | Control Cabinet |

## See also

| | |
|---|---|
| **[Outstation](Outstation)** | The control room's eye and hand at one machine. Reads it, switches it, turns its knob. |
| **[Mimic Board](Mimic-Board)** | A wall that shows your network live. Touch a breaker on it, touch it again, and it works. |
| **[Grid control room](Grid-control-room)** | Two dynamos, a battery and three streets, run from a chair before a wall that shows all of it. |
| **[Circuit Breaker](Circuit-Breaker)** | Trips on overcurrent and closes again at a pull of its lever, or a redstone pulse. |
