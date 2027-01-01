[Computers](Computers) › Building one

**What a computer needs at the least, where everything is, and how to add a board of your own.**

A computer is a row of boards on one [bus](Backplane-and-Bus-Duct). Where they stand doesn't matter: in a hall like the Voltaic-65's, in a cupboard, or on the back wall of your train depot.

## The least that works

| Board | Has on it |
|---|---|
| Clock | a [clock chip](Clock-oscillator-VT1799) for PHI2, and a resistor, a capacitor and two [Schmitt inverters](Hex-Schmitt-inverter-VT4014) that hold /RES low for the first moment |
| Processor | the [processor](8-Bit-processor-VT65C02), /IRQ and /NMI through 10 kΩ to the supply |
| Memory | a [RAM](32-KB-RAM-VT62256), chosen while A15 is low and PHI2 high |
| Program | an [EPROM](32-KB-EPROM-VT27256) with `BASIC` in it, and a [decoder](3-to-8-decoder-VT4138) that pulls /IO low for $8000 to $8FFF, and /EXT for $9000 to $9FFF |

With a [screen](LED-Screen), a [keyboard](Keyboard) and 5 V it says `READY.` For the 5 V, the **Regulator Card** among the saved layouts takes anything from 8 to 15 V, and gives three amperes. A [dynamo](Dynamo) turning at 12 RPM makes that, with **F+** and **F−** on your 120 V line: so slow, it can't excite itself. The boards for outputs, inputs, tape and lamps are extra. BASIC looks which screen there is, and does without a tape board.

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
| $8300, $8301 | the [serial port](Serial-port-VT6850) for the tape |
| $9000 to $97FF | nothing: this is for you. The [Radio Card](Computers-by-radio) sits here, if there is one |
| $9800, $9900, $9A00 | the [Meter Port](Meter-Port), the [Link Port](Link-Port) and the [Stock Port](Stock-Port), if there are any |
| $9B00, $9C00 | the [Network Port](Network-Port) and the [Magnetic Drum](Magnetic-Drum), the same |
| $A000 to $FFFF | the program memory |

Between $8000 and $8FFF only A8 and A9 are looked at, so the same four things come again at $8400, and so on.

## A board of your own

Draw it for 5 V, and give its pins the names of the bus's wires: `A0` to `A15`, `D0` to `D7`, `PHI2`, `RW`, `/EXT`, `/RES`, `/IRQ`, `/NMI`. Leave out what you don't need. Then it goes into a free slot.

> **Tip:** Begin with **Card of Your Own**, among the drafting table's saved layouts under *Machines*. It has all that is told here on it already: `POKE $9000,5` sets its posts X1 to X8, and `PEEK($9000)` reads Y1 to Y8. Put a speaker, a motor or a sensor in their place.

It has two things to do.

**Know when it is meant.** The program board pulls **/EXT** low from $9000 to $9FFF. For a single board that is all there is to know, or with one of the ports on the bus, that A11 is low too. For more of them, a [3-to-8 decoder](3-to-8-decoder-VT4138) with A8, A9 and A10 on A, B and C tells eight pages apart.

**Keep quiet otherwise.** Only one board may drive D0 to D7 at a time. To give a byte, put an [octal buffer](Octal-bus-buffer-VT4244) between your signals and the bus, and open it only while /EXT is low, and PHI2 and RW are high. To take one, let an [octal flip-flop](Octal-flip-flop-VT4374) catch D0 to D7 as PHI2 falls, while /EXT and RW are low.

A decoder does that part too: PHI2 on its G1, /EXT on /G2A, ground on /G2B, and RW on A, with B and C to ground. Its **/Y0** goes low when a byte is written to you, and up again as PHI2 falls: that is the clock for the flip-flop. Its **/Y1** is low while you are read: that opens the buffer.

> **Tip:** The three lamp boards of the Voltaic-65 show the bus as it stands, a few times a second. With the clock turned down it is the best way to see what a new board does wrong.

## See also

| | |
|---|---|
| **[Backplane and Bus Duct](Backplane-and-Bus-Duct)** | Boards plugged into it are one circuit. Pins of the same name are one wire. |
| **[8-Bit processor (VT65C02)](8-Bit-processor-VT65C02)** | An 8-bit processor with the instructions of the 65C02, the kind that home computers of the eighties had. |
| **[The Voltaic-65 computer](The-Voltaic-65-computer)** | A home computer you can walk into: screen, keyboard, BASIC, tape, and eight wires each way to your factory. |
