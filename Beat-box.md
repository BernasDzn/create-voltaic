[Machines to print](Machines-to-print) › Sound and light

**Four note blocks play a pattern of eight steps that you set with switches.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-beats-10.png" alt="Beat box, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-beats-10-b.png" alt="Beat box, opened">

</details>

1. Lever down, then the switch on the middle board to **RUN**.
2. Each instrument has eight switches, one for each step. Up sounds.
3. **TEMPO** goes from one step a second to five.

It comes with a rock beat in it. The note blocks are in the back. Give a track another voice with another block under its note block, and another pitch by clicking the note block.

## Inside

| Board | Does |
|---|---|
| Tempo | a [timer](Timer-VT555) with the knob |
| Steps | a [counter](4-bit-counter-VT4161), and eight lamps for where it is |
| Track, four times | an [analog multiplexer](8-way-analog-selector-VT14051) looks at one of its eight switches after another |

A redstone comparator behind each track reads it and rings the note block. Between two steps every track rests for a moment, or two notes in a row would be one.

## See also

| | |
|---|---|
| **[8-way analog selector (VT14051)](8-way-analog-selector-VT14051)** | A selector switch with eight positions, set by three logic levels. |
| **[4-bit counter (VT4161)](4-bit-counter-VT4161)** | Counts from 0 to 15 in binary, and can be loaded, cleared and chained. |
