[Nuclear power](Nuclear-power) › The plant

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-reactor_gauge.png" alt="Reactor Gauge" width="320" align="right">

**A dial on the vessel whose hand slides along a resistance, so that any circuit can read the reactor.**

Hang it on the side of a [Reactor Vessel](Reactor-Vessel). Hold right-click and drag to choose what it shows.

Inside is nothing but a **resistance of 10 kΩ with a contact that the hand moves along it**. Put any voltage across its ends, and the contact gives the share of it at which the hand stands. With 120 V across it, a [voltmeter](Voltmeter) in the control room shows what the dial shows. With 5 V, a logic board can read it.

| Reading | Low end | High end | At 120 V |
|---|---|---|---|
| Water | 0 °C | 350 °C | 65 V are 190 °C |
| Pressure | 0 | 100 bar | 88 V: the valve opens |
| Heat | 0 | 1250 kW | 32 V are 330 kW |
| Tubes | 0 °C | 1500 °C | over 32 V something is wrong |
| Level | empty | full | under 76 V the fuel comes out |
| Rate | −1 power of ten a minute | +3 | 30 V is steady |
| Rods | all in | all out | it shows the rods, not their drives |
| Chain reaction | 1 mW | 10 MW | every 12 V are ten times more |

> **Tip:** Whatever hangs on the contact should take little current, or the hand lies: a relay's coil pulls it far down. Let a [comparator](Dual-comparator-VT393) or a transistor look at the voltage, and that work the relay.

It takes 1.4 W at 120 V, day and night.

## Terminals

| Terminal | What it is for |
|---|---|
| **low end** | The low end of the resistance. Wire it to −. |
| **contact** | The hand. Its voltage follows the reading. |
| **high end** | The high end. Wire it to your supply. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-reactor_gauge-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Glass Pane, 2 × Brass Ingot, Potentiometer, Iron Sheet | Reactor Gauge |

## See also

| | |
|---|---|
| **[Reactor Vessel](Reactor-Vessel)** | Three by three, five high, with room for 45 fuel assemblies. Splits uranium and boils nothing, if all goes well. |
| **[Dual comparator (VT393)](Dual-comparator-VT393)** | Two comparators that answer one question: which input is higher? |
| **[When the lights go out](When-the-lights-go-out)** | The rods fall by themselves. The heat does not stop. How long you have, and how to build so that it doesn't matter. |
