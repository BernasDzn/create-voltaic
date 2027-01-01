[Machines to print](Machines-to-print) › Doors and alarms

**A button at the gate and a bell at the house, with nothing but air between them.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-radiobell-10.png" alt="Radio call bell, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-radiobell-10-b.png" alt="Radio call bell, opened">

</details>

It is always on. Press **RING** at the sender, and the bell on the other post rings for a second.

- The two posts are one schematic. Save it, print it, and carry one of them off: [aerials](Aerial-and-earth), [insulator](Aerial-and-earth) and earth stake go with it.
- Further away, tune it: **TUNE** on the sender for the most on its ammeter, then TUNE on the receiver for the lamp. Both come set for each other.

## Inside

| Board | Does |
|---|---|
| Sender | a [quartz](Quartz-crystal) that swings 620,000 times a second between a [JFET](Junction-FET)'s legs, a transistor behind it, and a [coil](Tuning-coil) that makes a short aerial seem long |
| Receiver | a tuned circuit, a [crystal detector](Crystal-detector) and four transistors. The carrier's own strength switches them |

A redstone comparator behind the receiver reads it and rings the bell. Put anything else there: a door, a lamp, a train signal.

## See also

| | |
|---|---|
| **[Quartz crystal](Quartz-crystal)** | A sliver of quartz that rings at one frequency and holds an oscillator to it. |
| **[Radio and telephones](Radio-and-telephones)** | Real carriers, real aerials. Draw a radio on a board and it is one. |
| **[RF ammeter](RF-ammeter)** | Reads the current in an aerial by how warm it makes a wire. |
