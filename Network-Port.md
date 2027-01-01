[Computers](Computers) › Building one

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-network_port.png" alt="Network Port" width="320" align="right">

**Joins a computer to others with two wires. It sends, listens and answers by itself.**

Put it on a [backplane or a bus duct](Backplane-and-Bus-Duct), like a board. Then take two wires from its posts to those of the next port, and on from there. **Any wire on any post** will do, and light wire is enough.

1. **Hold right-click on it and drag** to give the station its number, 1 to 99. Each needs its own.
2. Look at it with goggles: they show who else is on the cable, and say so if two have the same number.

The green lamp lights when something comes in, the amber one when it sends. What to do with it in a program is under [Computers on a cable](Computers-on-a-cable).

## Many on one cable

String them like lamps, in one line or in branches. One speaks at a time, 4,800 bits a second. A port that wants to say something waits until the cable is quiet. If two begin together both are spoiled, each notices that no answer came, waits a while and tries again. Your program sees none of that.

> **Warning:** The cable carries three volts or so. Don't join it to anything else. If other current gets on it, goggles say so and nobody understands a word until it is gone.

## What is inside

Between the posts and the chip is a small **transformer**. So the computers have no wire in common but the cable, and each can live on a supply of its own. The chip turns the line over as each bit begins, and once more in the middle of a 1. Which way round the wires are doesn't matter then, and the current never stays the same long enough to fill the transformer's iron. At the end of each message come 16 bits that are worked out from all the others. If they don't fit, the port acts as if it had heard nothing.

## On the bus

It listens at $9B00. Its memory has 32 pages of 64 bytes, and the number written to $9B40 says which of them is at $9B00.

| Address | Write | Read |
|---|---|---|
| $9B80 | whom to send to. Add 128 to be interrupted when something comes in | 128: something came in. 64: still sending. 32: the last one got there. 16: somebody speaks |
| $9B81 | what to send, and this sends it: 64 for page 4, 96 for pages 4 to 7, 128 and a number for "give me that page" | the station's number |
| $9B82 | anything: pages 0 to 3 are read, and the next may come | |

What came in is on pages 0 to 3. A page asked for arrives on page 8. `SHARE` uses page 12.

## Terminals

| Terminal | What it is for |
|---|---|
| **line A** | One wire of the cable. It goes to either post of the next port. |
| **line B** | The other wire. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-network_port-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Board Transformer, 2 × 32 KB RAM (VT62256), Brass Casing, [Bus Duct](Backplane-and-Bus-Duct) | Network Port |

## See also

| | |
|---|---|
| **[Computers on a cable](Computers-on-a-cable)** | Two wires join several Voltaic-65s. They send each other messages, read each other's numbers, and keep their programs on one drum. |
| **[Magnetic Drum](Magnetic-Drum)** | 32 kilobytes that stay without power, on the skin of a drum that a shaft turns. |
| **[The Computer Centre](The-Computer-Centre)** | Three Voltaic-65s on one cable. One watches the grid, one runs the machines, and one keeps the programs of both on a drum. |
