---
item: meter_port
block: meter_port[facing=south]
group: build
order: 5
summary: Display Links write on it, and a program reads it: any number that Create or this mod can show.
tags: display link, meter, sensor, reading, voltage, current, speed, stress, computer, plc, telemetry
see: computers/running_a_factory, create/displays, computers/link_port
---
Put it on a [backplane or a bus duct](guide:computers/backplane), like a board. Then right-click it with a Display Link in your hand, and place the link on what you want to know about: a dynamo, a speedometer, a tank, a battery, a cuckoo clock.

The link's own window says on which of the **32 lines** it writes, and what. From then on a program has it:

| Word | Gives |
|---|---|
| `METER(1)` | the first number on line 1, whole: `118.4 V` is 118, `2.4 kW` is 2400 |
| `METER$(1)` | the line as it stands: `118.4 V` |

A line that nobody has written for a quarter of a minute falls empty, and its number is 0. So a link that broke off can't leave an old reading behind.

- It holds one computer's readings. A bus takes one of these ports.
- Create's own Display Links look every five seconds. On this mod's electrical blocks they look twice a second.
- Goggles show all its lines.

## On the bus

It listens at $9800. Write the number of a line, from 0, to $9840. Then $9800 and $9801 hold its number, the low byte first, $9802 how long its text is, and the text begins at $9803.
