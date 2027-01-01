[Machines to print](Machines-to-print) › Railway and road

**Eight levers in the signal box set eight signals up the line, over two wires.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-link-10.png" alt="Railway signal link, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-link-10-b.png" alt="Railway signal link, opened">

</details>

1. Lever down. Every signal shows red, whatever the levers say.
2. Set the eight switches in the signal box. A 1 means the line is clear.
3. **SEND**. After three seconds all eight signals change at once.

The left cabinet is the signal box, the right one stands at the line. Between them go the supply's two wires, a clock and one wire of data.

## Inside

| Board | Does |
|---|---|
| Levers, twice | four switches each |
| Sender | a [parallel-load register](Parallel-in-shift-register-VT4165) takes all eight at once and passes them out one by one; an [oscillator and counter](14-stage-counter-and-oscillator-VT14060) gives eight beats and stops |
| Receiver | a [shift register](8-bit-latched-shift-register-VT4595) takes them in unseen. When the clock pauses, it shows all eight |
| Signal, eight times | two lamps and a transistor |

The signals change together because the register keeps two rows of eight: one that shifts and one that shows. A train never sees a signal flicker through somebody else's.

To set them further apart, run four wires between the cabinets. A gap of a hundred blocks costs a few tenths of a volt.

## See also

| | |
|---|---|
| **[Parallel-in shift register (VT4165)](Parallel-in-shift-register-VT4165)** | Eight inputs down one wire: loads them all at once, then sends them out one by one. |
| **[8-bit latched shift register (VT4595)](8-bit-latched-shift-register-VT4595)** | Eight outputs from three wires: send the bits one by one, then show them all at once. |
| **[Data over the air](Data-over-the-air)** | Send four-bit words from one board to another, by radio. |
