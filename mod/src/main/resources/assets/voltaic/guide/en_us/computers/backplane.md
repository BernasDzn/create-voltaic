---
title: Backplane and Bus Duct
item: backplane
items: bus_duct
group: build
order: 2
summary: Boards plugged into it are one circuit. Pins of the same name are one wire.
tags: bus, backplane, duct, slot, plug, rack, cabinet, connector, trunk, wires, computer
see: computers/own_cards, boards/circuit_board, wiring/wire
---
A computer's boards have some thirty wires in common. Nobody wants to string those. Lay the boards against a **Backplane** instead, on any of its sides, and they are plugged in: every pin called `A0` is joined to every other `A0`, and so on for all names that two or more of them have.

- **VCC and GND** go along. Feed one board, and all of them have it.
- A pin whose name nobody else on the bus has is a post like on any board, for wires to the world.
- A post of a wire on the bus can still take a wire, for a meter or an oscilloscope.

Backplanes that touch are one bus. A **Bus Duct** carries it on from there, round corners, under a floor and up the next wall. The [LED Screen](guide:computers/led_screen) and the [Keyboard](guide:computers/keyboard) plug into either.

## Why it is more than tidy

A signal that goes from board to board by wire takes a game tick, a twentieth of a second. On a bus it is there **at once**: all of its boards are solved as one circuit. That is what lets a computer spread over a wall run at thousands of beats a second.

It is good for more than computers. Any machine of many boards can have a bus, with whatever names you like for its wires.

## What to look out for

- Up to 48 boards go on one bus. They must be made for the same voltage.
- A radio board can lie on it, but runs by itself.
- Two outputs of the same name drive against each other, just as if you had wired them. Give each its own name, or let only one speak at a time with [three-state](guide:parts/octal_buffer) outputs.
- Goggles on a board say whether it is on the bus, and how many are.
