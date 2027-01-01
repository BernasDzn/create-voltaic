[Computers](Computers) › Building one

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-meter_port.png" alt="Meter Port" width="320" align="right">

**Display Links write on it, and a program reads it: any number that Create or this mod can show.**

Put it on a [backplane or a bus duct](Backplane-and-Bus-Duct), like a board. Then right-click it with a Display Link in your hand, and place the link on what you want to know about: a dynamo, a speedometer, a tank, a battery, a cuckoo clock.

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

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-meter_port-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Display Link, 2 × 32 KB RAM (VT62256), Brass Casing, [Bus Duct](Backplane-and-Bus-Duct) | Meter Port |

## See also

| | |
|---|---|
| **[A factory that runs itself](A-factory-that-runs-itself)** | Three ports with which a program reads every gauge, throws every switch, and orders from your warehouse. What a computer is for. |
| **[Display Links](Display-Links)** | Put any voltage, current, power or charge up on a display board. |
| **[Link Port](Link-Port)** | Sixteen Redstone Links in one block, for a program to send on and to hear. |
