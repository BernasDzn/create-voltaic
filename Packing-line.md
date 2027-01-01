[Machines to print](Machines-to-print) › The workshop

**A belt fills a box, stops at the number you set, and a Packager wraps it.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-packing-10.png" alt="Packing line, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-packing-10-b.png" alt="Packing line, opened">

</details>

1. Lever down. Three seconds later the belt is up to speed.
2. Put goods in the **barrel on the right**.
3. Press **+** for how many go in a box, 1 to 9. At 0 it waits.

It counts them into the box at the end of the belt, stops the belt, has the Packager wrap the box, and starts over. The packages land in the lower barrel; **BOXES** counts them, and **CLEAR** sets that back.

## Inside

| Board | Does |
|---|---|
| Counter | a [decade counter](Decade-counter-VT4090) takes a pulse from the Content Observer over the funnel. A [magnitude comparator](4-bit-magnitude-comparator-VT4085) says when it is as many as you set |
| Size, boxes | the keys and their counters |
| Light | green while it runs, red at a full box; a comparator behind it works the clutch and the Packager |
| Drive | an [optocoupler](Optocoupler) and an [IGBT](IGBT) close the motor's contactor |
| Four digits | in the box, to a box, and boxes done |

The [motor](DC-Motor) runs on 120 V and turns the belt through gears and a clutch. The clutch stops the belt at once, which switching the motor would not.

## See also

| | |
|---|---|
| **[4-bit magnitude comparator (VT4085)](4-bit-magnitude-comparator-VT4085)** | Compares two 4-bit numbers: smaller, equal or greater. |
| **[DC Motor](DC-Motor)** | Turns DC into shaft power. 128 RPM at 120 V, and its speed follows the voltage. |
| **[Relay and Contactor](Relay-and-Contactor)** | A small current in the coil switches a big one through the contact. The two never touch. |
