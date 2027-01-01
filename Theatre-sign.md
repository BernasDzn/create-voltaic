[Machines to print](Machines-to-print) › Sound and light

**Twenty-eight bulbs that chase each other round a name, or sparkle.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-theatre-10.png" alt="Theatre sign, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-theatre-10-b.png" alt="Theatre sign, opened">

</details>

1. Lever down. The lights run round.
2. The switch goes from **RUN** to **SPARKLE**.
3. The knob sets the pace.

## Inside

| Board | Does |
|---|---|
| Control | the knob, the switch and a [timer](Timer-VT555) |
| Sequence | a [shift register](8-bit-shift-register-VT4164). Running, it takes a new light in when the last has left. Sparkling, it takes in whether its last two bits differ ([XOR](Quad-XOR-gate-VT4086)) |
| Lights, behind the name | a [Darlington array](Darlington-array-VT2003): seven channels, four bulbs on each |
| Letters | a letter on a cover each, and nothing else |

The sparkle looks like chance. It repeats after 127 steps.

To write another name, open the *Theatre letter* boards at the drafting table and change the letter in their [label](Label).

## See also

| | |
|---|---|
| **[8-bit shift register (VT4164)](8-bit-shift-register-VT4164)** | An eight-bit shift register with every bit on a lead. |
| **[Quad XOR gate (VT4086)](Quad-XOR-gate-VT4086)** | Four exclusive-OR gates: the output is high when the inputs differ. |
| **[Darlington array (VT2003)](Darlington-array-VT2003)** | Seven switches for lamps, relays and steppers, worked straight from logic. |
