[Computers](Computers) › Building one

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-backplane.png" alt="Backplane and Bus Duct" width="320" align="right">

**Boards plugged into it are one circuit. Pins of the same name are one wire.**

A computer's boards have some thirty wires in common. Nobody wants to string those. Lay the boards against a **Backplane** instead, on any of its sides, and they are plugged in: every pin called `A0` is joined to every other `A0`, and so on for all names that two or more of them have.

- **VCC and GND** go along. Feed one board, and all of them have it.
- A pin whose name nobody else on the bus has is a post like on any board, for wires to the world.
- A post of a wire on the bus can still take a wire, for a meter or an oscilloscope.

Backplanes that touch are one bus. A **Bus Duct** carries it on from there, round corners, under a floor and up the next wall. The [LED Screen](LED-Screen) and the [Keyboard](Keyboard) plug into either.

## Why it is more than tidy

A signal that goes from board to board by wire takes a game tick, a twentieth of a second. On a bus it is there **at once**: all of its boards are solved as one circuit. That is what lets a computer spread over a wall run at thousands of beats a second.

It is good for more than computers. Any machine of many boards can have a bus, with whatever names you like for its wires.

## What to look out for

- Up to 48 boards go on one bus. They must be made for the same voltage.
- A radio board can lie on it, but runs by itself.
- Two outputs of the same name drive against each other, just as if you had wired them. Give each its own name, or let only one speak at a time with [three-state](Octal-bus-buffer-VT4244) outputs.
- Goggles on a board say whether it is on the bus, and how many are.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-backplane-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Gold Nugget, 4 × Bus Duct, Brass Casing | 2 × Backplane |
| Crafting | 4 × Brass Nugget, 5 × [Light Copper Wire](Wires) | 8 × Bus Duct |

## Used to make

[Keyboard](Keyboard), [LED Screen](LED-Screen), [Link Port](Link-Port), [Magnetic Drum](Magnetic-Drum), [Meter Port](Meter-Port), [Network Port](Network-Port), [Stock Port](Stock-Port)

## See also

| | |
|---|---|
| **[Building your own](Building-your-own)** | What a computer needs at the least, where everything is, and how to add a board of your own. |
| **[Circuit Card](Circuit-Card)** | A finished card. Lay it on a floor, wall or ceiling and it runs. |
| **[Wires](Wires)** | Three gauges of copper. Each carries so many amps before it glows and burns through. |
