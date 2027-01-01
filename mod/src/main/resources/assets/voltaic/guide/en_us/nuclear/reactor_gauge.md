---
item: reactor_gauge
block: reactor_gauge[face=wall,facing=south]
group: plant
order: 4
summary: A dial on the vessel whose hand slides along a resistance, so that any circuit can read the reactor.
tags: gauge, sensor, potentiometer, temperature, level, period, automation, trip
see: nuclear/reactor_vessel, parts/comparator_dual, nuclear/blackout
terminals:
  low: The low end of the resistance. Wire it to −.
  contact: The hand. Its voltage follows the reading.
  high: The high end. Wire it to your supply.
---
Hang it on the side of a [Reactor Vessel](item:voltaic:reactor_vessel). Hold right-click and drag to choose what it shows.

Inside is nothing but a **resistance of 10 kΩ with a contact that the hand moves along it**. Put any voltage across its ends, and the contact gives the share of it at which the hand stands. With 120 V across it, a [voltmeter](item:voltaic:voltmeter) in the control room shows what the dial shows. With 5 V, a logic board can read it.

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

> [!TIP]
> Whatever hangs on the contact should take little current, or the hand lies: a relay's coil pulls it far down. Let a [comparator](guide:parts/comparator_dual) or a transistor look at the voltage, and that work the relay.

It takes 1.4 W at 120 V, day and night.
