[Something is wrong](Something-is-wrong) › Machines and wires

**Broken machines in villages and ruins. Find the fault with a multimeter, mend it, and take the pay.**

Some villages have street lamps, a well pump or an alarm bell that no longer works. Out in the wild stand an old line on poles, a mill and a beacon. On the wall of each hangs a **Repair Order**. Right-click it: it says what the machine should do, and ticks each box by itself as soon as that is so. With all of them ticked, take the pay.

One thing is wrong with each machine, and never the same. Nothing tells you what: the volts do.

## Find it

Press **Circuit diagram** on the order to see how the machine is wired when it is sound. Then take the [Multimeter](Multimeter).

1. **Is there power?** Measure across the battery, or across the thermopile.
2. **Black lead on the source's −, red lead outwards along the +.** Go from terminal to terminal. Where the volts disappear or fall by more than one or two, the fault lies between this terminal and the last.
3. **All the volts are on the +, and still nothing runs?** Then it is the way back. Put the black lead at the machine and walk the red one along the −: between two ends of a sound wire there is next to nothing.

| What you read | What it is | How to mend it |
|---|---|---|
| full volts at one end of a wire, none at the other | the wire has parted inside its insulation | cut it with the [Wire Cutter](Wire-Cutter), string a new one |
| many volts between a wire's two ends while it works | its ends are corroded | the same |
| volts before a fuse, none behind it | a blown fuse | look for the reason first, then a new cartridge |
| full volts across a lamp that is dark | a burnt-out bulb | a new bulb |
| volts across the coil, and the contacts stay open or shut | the relay | sneak-right-click pulls welded contacts apart |
| all volts right at a board | a part on it | goggles show which. Right-click it with a new one |

Not everything is electrical. A fire may be out, a cogwheel gone, or a wire may sit where it doesn't belong. The barrel beside the order holds the spares that you may need.

## The pay

The higher the grade, the harder it is and the better it pays: emeralds, parts, and experience. A village remembers who helped, and its traders ask less of you. Sometimes the pay holds a map to another broken machine.

> **Note:** They stand only in land that was made after the mod had them. In an old world, go where nobody has been. Operators can set one down with `/voltaic job`, see [commands](Commands-for-operators).

## See also

| | |
|---|---|
| **[Multimeter](Multimeter)** | Hold it and look at any electrical block. The needle shows what is there. |
| **[See what is going on](See-what-is-going-on)** | Goggles, a multimeter, or needles on the wall. |
| **[Nothing happens](Nothing-happens)** | No light, no motion, no current. Seven things to look at, the likeliest first. |
