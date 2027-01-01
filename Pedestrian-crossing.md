[Machines to print](Machines-to-print) › Railway and road

**Traffic lights that stay green for the cars until somebody presses the button.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-crossing-10.png" alt="Pedestrian crossing, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-crossing-10-b.png" alt="Pedestrian crossing, opened">

</details>

1. Lever down. The cars have green.
2. **PRESS** the button at the kerb. WAIT lights.
3. The lights go round once: amber, red, a green for walking, then red with amber and the cars' green again.

## Inside

| Board | Does |
|---|---|
| Clock | a [timer](Timer-VT555) beats the seconds; a [JK flip-flop](Dual-J-K-flip-flop-VT14027) remembers the button |
| Steps | a [Johnson counter](Ten-output-counter-VT14017) with ten outputs, of which one is high. [OR gates](Quad-OR-gate-VT4032) gather the steps that belong to one lamp |
| Lamps | a [Darlington array](Darlington-array-VT2003) switches the lamps to ground |
| Button | the key and the WAIT lamp |

To change how long a light lasts, change the resistor at the timer, or which steps go to which gate.

## See also

| | |
|---|---|
| **[Ten-output counter (VT14017)](Ten-output-counter-VT14017)** | Ten outputs that go high one after another. |
| **[Darlington array (VT2003)](Darlington-array-VT2003)** | Seven switches for lamps, relays and steppers, worked straight from logic. |
