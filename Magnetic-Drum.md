[Computers](Computers) › Building one

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-magnetic_drum.png" alt="Magnetic Drum" width="320" align="right">

**32 kilobytes that stay without power, on the skin of a drum that a shaft turns.**

Before there were disks there were drums. This one has 32 tracks around it, side by side, and a head over each. Whatever you want has to come round to its head first, so **the faster it turns, the sooner you have it**. From 16 RPM on it can be read. At 256 RPM it answers four times as fast as at 64.

- The shaft goes through it from side to side and takes 2 SU at 1 RPM.
- The bus comes to its back, top or bottom: a [backplane or a duct](Backplane-and-Bus-Duct).
- Picked up, it keeps what is on it. Carry it to another computer, and the programs are there.
- Goggles show the files on it, how much room there is, and whether it turns fast enough.

It belongs to a **store**, a computer that keeps programs for all others on a [cable](Computers-on-a-cable). There is room for 32 files, about thirty thousand letters in all, and 96 lines of text beside them.

> **Note:** A schematic takes along what is on the drum. So a building with computers can come with all of its programs.

## On the bus

It listens at $9C00. The number written to $9C40 says which page of 64 bytes is at $9C00. On page 0:

| Byte | Is |
|---|---|
| 0 | what to do: 1 reads, 2 writes. 0 again when it is done |
| 1, 2 | the sector, 0 to 511, the low byte first. Each has 64 bytes |
| 3 | how many of them, 1 to 4 |
| 4 | how it went: 0 well, 1 it turns too slowly, 2 there is no such sector |
| 5 | its speed, in RPM |

The sectors' bytes are on pages 4 to 7. Any program can use the drum this way, in a computer without a store's program too, with `PEEK` and `POKE`.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-magnetic_drum-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 3 × [Light Copper Wire](Wires), 2 × [Magnetic Tape](Tape-Recorder), Brass Casing, 2 × Shaft, [Bus Duct](Backplane-and-Bus-Duct) | Magnetic Drum |

## See also

| | |
|---|---|
| **[Computers on a cable](Computers-on-a-cable)** | Two wires join several Voltaic-65s. They send each other messages, read each other's numbers, and keep their programs on one drum. |
| **[Network Port](Network-Port)** | Joins a computer to others with two wires. It sends, listens and answers by itself. |
| **[The Computer Centre](The-Computer-Centre)** | Three Voltaic-65s on one cable. One watches the grid, one runs the machines, and one keeps the programs of both on a drum. |
| **[Programs on tape](Programs-on-tape)** | SAVE and LOAD with the Tape Recorder, at sixty letters a second. |
