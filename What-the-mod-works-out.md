[How electricity works](How-electricity-works) › The simulation

**How the simulation runs, and what that means for what you build.**

Nothing has a fixed number for how bright, how fast or how hot. Every wire, coil, transistor and valve follows the equations of the real thing, and what you see comes out of that. So circuits from a textbook work here, and so do the mistakes in them.

- **Waveforms are real.** AC is worked out as a swing, at least 48 points for each. Chips are worked out transistor by transistor.
- **Every board is a circuit of its own.** Between boards, and between a board and the wires in the world, voltages are handed over once a game tick, twenty times a second. Inside a board, things can happen a million times faster.
- So a signal takes **two ticks from board to board**, a tenth of a second. A [clock](Glossary#clock) from board to board should stay at a couple of [hertz](Glossary#hertz); put what must be quick on one board.
- **A quiet circuit costs next to nothing.** What changes fast costs most: high frequencies, sparks, motors on AC.
- **A circuit runs while any of its blocks is loaded** and stands still when the last one unloads. Batteries keep their charge, hot things their heat.

If the server can't keep up, a circuit slows down rather than going wrong. Goggles say so. See [It runs slowly](It-runs-slowly).

## See also

| | |
|---|---|
| **[It runs slowly](It-runs-slowly)** | Goggles say a circuit runs behind real time. What costs the most, and what to do about it. |
| **[Circuit Card](Circuit-Card)** | A finished card. Lay it on a floor, wall or ceiling and it runs. |
