---
title: Building your own
group: build
order: 1
icon: processor_chip
summary: What a computer needs at the least, where everything is, and how to add a board of your own.
tags: memory map, address, bus, card, expansion, slot, decode, io, peek, poke, machine code, sys, interrupt, computer, design
see: computers/backplane, parts/processor, ready/voltaic65
---
A computer is a row of boards on one [bus](guide:computers/backplane). Where they stand doesn't matter: in a hall like the Voltaic-65's, in a cupboard, or on the back wall of your train depot.

## The least that works

| Board | Has on it |
|---|---|
| Clock | a [clock chip](guide:parts/clock) for PHI2, and a resistor, a capacitor and two [Schmitt inverters](guide:parts/hex_schmitt) that hold /RES low for the first moment |
| Processor | the [processor](guide:parts/processor), /IRQ and /NMI through 10 kΩ to the supply |
| Memory | a [RAM](guide:parts/ram), chosen while A15 is low and PHI2 high |
| Program | an [EPROM](guide:parts/eprom) with `BASIC` in it, and a [decoder](guide:parts/decoder_3to8) that pulls /IO low for $8000 to $8FFF, and /EXT for $9000 to $9FFF |

With a [screen](guide:computers/led_screen), a [keyboard](guide:computers/keyboard) and 5 V it says `READY.` For the 5 V, the **Regulator Card** among the saved layouts takes anything from 8 to 15 V, and gives three amperes. A [dynamo](item:voltaic:dynamo) turning at 12 RPM makes that, with **F+** and **F−** on your 120 V line: so slow, it can't excite itself. The boards for outputs, inputs, tape and lamps are extra. BASIC looks which screen there is, and does without a tape board.

All of the Voltaic-65's boards are in the drafting table's saved layouts, under *Machines*, to use as they are or to change.

## Where everything is

| Address | There is |
|---|---|
| $0000 to $7FFF | memory. BASIC keeps its notes below $1000 |
| $8000 | the screen: the character at the cursor. Write it, and the cursor goes on |
| $8001, $8002 | the cursor: column, row |
| $8003 | the colours, the ground in the high four bits |
| $8101 | the last key, plus 128 if nobody has taken it yet |
| $8103 | the keys that are held |
| $8200 | write the eight outputs, read the eight inputs |
| $8300, $8301 | the [serial port](guide:parts/serial_port) for the tape |
| $9000 to $97FF | nothing: this is for you. The [Radio Card](guide:computers/radio) sits here, if there is one |
| $9800, $9900, $9A00 | the [Meter Port](guide:computers/meter_port), the [Link Port](guide:computers/link_port) and the [Stock Port](guide:computers/stock_port), if there are any |
| $9B00, $9C00 | the [Network Port](guide:computers/network_port) and the [Magnetic Drum](guide:computers/magnetic_drum), the same |
| $A000 to $FFFF | the program memory |

Between $8000 and $8FFF only A8 and A9 are looked at, so the same four things come again at $8400, and so on.

## A board of your own

Draw it for 5 V, and give its pins the names of the bus's wires: `A0` to `A15`, `D0` to `D7`, `PHI2`, `RW`, `/EXT`, `/RES`, `/IRQ`, `/NMI`. Leave out what you don't need. Then it goes into a free slot.

> [!TIP]
> Begin with **Card of Your Own**, among the drafting table's saved layouts under *Machines*. It has all that is told here on it already: `POKE $9000,5` sets its posts X1 to X8, and `PEEK($9000)` reads Y1 to Y8. Put a speaker, a motor or a sensor in their place.

It has two things to do.

**Know when it is meant.** The program board pulls **/EXT** low from $9000 to $9FFF. For a single board that is all there is to know, or with one of the ports on the bus, that A11 is low too. For more of them, a [3-to-8 decoder](guide:parts/decoder_3to8) with A8, A9 and A10 on A, B and C tells eight pages apart.

**Keep quiet otherwise.** Only one board may drive D0 to D7 at a time. To give a byte, put an [octal buffer](guide:parts/octal_buffer) between your signals and the bus, and open it only while /EXT is low, and PHI2 and RW are high. To take one, let an [octal flip-flop](guide:parts/octal_flip_flop) catch D0 to D7 as PHI2 falls, while /EXT and RW are low.

A decoder does that part too: PHI2 on its G1, /EXT on /G2A, ground on /G2B, and RW on A, with B and C to ground. Its **/Y0** goes low when a byte is written to you, and up again as PHI2 falls: that is the clock for the flip-flop. Its **/Y1** is low while you are read: that opens the buffer.

> [!TIP]
> The three lamp boards of the Voltaic-65 show the bus as it stands, a few times a second. With the clock turned down it is the best way to see what a new board does wrong.
